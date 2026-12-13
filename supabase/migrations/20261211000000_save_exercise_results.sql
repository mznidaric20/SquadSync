-- SCRUM-84: preserve result IDs and link results to individual plan items.
BEGIN;

-- Block concurrent writes until the empty-table check and migration complete.
LOCK TABLE public.rezultati_vjezbi IN ACCESS EXCLUSIVE MODE;
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM public.rezultati_vjezbi) THEN
        RAISE EXCEPTION 'Migracija zahtijeva praznu tablicu rezultati_vjezbi'
            USING ERRCODE = '55000';
    END IF;
END;
$$;

-- These keys let the foreign keys enforce the same assignment, plan and
-- exercise after changes to the parent rows, including concurrent changes.
ALTER TABLE public.sudionici_treninga
    ADD CONSTRAINT sudionici_treninga_id_termin_sportas_key
    UNIQUE (id, termin_id, sportas_id);

ALTER TABLE public.termini_treninga
    ADD CONSTRAINT termini_treninga_id_plan_key UNIQUE (id, plan_id);

ALTER TABLE public.stavke_plana
    ADD CONSTRAINT stavke_plana_id_plan_vjezba_key UNIQUE (id, plan_id, vjezba_id);

ALTER TABLE public.rezultati_vjezbi
    ADD COLUMN termin_id uuid NOT NULL,
    ADD COLUMN sportas_id uuid NOT NULL,
    ADD COLUMN plan_id uuid NOT NULL,
    ADD COLUMN stavka_plana_id uuid NOT NULL,
    ADD CONSTRAINT rezultati_vjezbi_sudionik_stavka_key
        UNIQUE (sudionik_id, stavka_plana_id),
    ADD CONSTRAINT rezultati_vjezbi_dodjela_fkey
        FOREIGN KEY (sudionik_id, termin_id, sportas_id)
        REFERENCES public.sudionici_treninga (id, termin_id, sportas_id),
    ADD CONSTRAINT rezultati_vjezbi_termin_plan_fkey
        FOREIGN KEY (termin_id, plan_id)
        REFERENCES public.termini_treninga (id, plan_id),
    ADD CONSTRAINT rezultati_vjezbi_stavka_plan_vjezba_fkey
        FOREIGN KEY (stavka_plana_id, plan_id, vjezba_id)
        REFERENCES public.stavke_plana (id, plan_id, vjezba_id),
    ADD CONSTRAINT rezultati_vjezbi_potpuni_unos_check CHECK (
        num_nonnulls(serije, ponavljanja, opterecenje_kg, rpe) > 0
        AND (opterecenje_kg IS NULL OR opterecenje_kg < 'Infinity'::numeric)
    );

CREATE INDEX rezultati_vjezbi_termin_plan_idx
    ON public.rezultati_vjezbi (termin_id, plan_id);

CREATE INDEX rezultati_vjezbi_stavka_plana_idx
    ON public.rezultati_vjezbi (stavka_plana_id);

ALTER TABLE public.rezultati_vjezbi ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON public.rezultati_vjezbi FROM PUBLIC, anon, authenticated;
GRANT SELECT ON public.rezultati_vjezbi TO authenticated;
GRANT INSERT (
    sudionik_id, termin_id, sportas_id, plan_id, stavka_plana_id, vjezba_id,
    serije, ponavljanja, opterecenje_kg, rpe
) ON public.rezultati_vjezbi TO authenticated;
GRANT UPDATE (serije, ponavljanja, opterecenje_kg, rpe)
    ON public.rezultati_vjezbi TO authenticated;

DROP POLICY "Sportas upravlja svojim rezultatima" ON public.rezultati_vjezbi;

CREATE POLICY "Sportas vidi svoje rezultate" ON public.rezultati_vjezbi
    FOR SELECT TO authenticated
    USING (sportas_id = (SELECT auth.uid()));

CREATE POLICY "Sportas upisuje svoje rezultate" ON public.rezultati_vjezbi
    FOR INSERT TO authenticated
    WITH CHECK (
        sportas_id = (SELECT auth.uid())
        AND EXISTS (
            SELECT 1 FROM public.korisnici k
            WHERE k.id = (SELECT auth.uid()) AND k.uloga = 'Sportaš'
        )
    );

CREATE POLICY "Sportas mijenja svoje rezultate" ON public.rezultati_vjezbi
    FOR UPDATE TO authenticated
    USING (
        sportas_id = (SELECT auth.uid())
        AND EXISTS (
            SELECT 1 FROM public.korisnici k
            WHERE k.id = (SELECT auth.uid()) AND k.uloga = 'Sportaš'
        )
    )
    WITH CHECK (sportas_id = (SELECT auth.uid()));

-- The existing trainer SELECT policy also keeps access to personal records
-- whose SELECT policy refers to this table.
CREATE FUNCTION public.spremi_rezultate_vjezbi(p_termin_id uuid, p_rezultati jsonb)
RETURNS SETOF public.rezultati_vjezbi
LANGUAGE plpgsql
SECURITY INVOKER
SET search_path = ''
AS $$
DECLARE
    sportas uuid := auth.uid();
    sudionik uuid;
    plan uuid;
BEGIN
    IF p_termin_id IS NULL OR jsonb_typeof(p_rezultati) IS DISTINCT FROM 'array' THEN
        RAISE EXCEPTION 'Neispravan unos rezultata' USING ERRCODE = '22023';
    END IF;
    IF jsonb_array_length(p_rezultati) = 0 THEN
        RAISE EXCEPTION 'Potreban je barem jedan rezultat' USING ERRCODE = '22023';
    END IF;

    SELECT s.id, t.plan_id INTO sudionik, plan
    FROM public.sudionici_treninga s
    JOIN public.termini_treninga t ON t.id = s.termin_id
    WHERE s.termin_id = p_termin_id AND s.sportas_id = sportas;

    IF sudionik IS NULL OR plan IS NULL THEN
        RAISE EXCEPTION 'Dodijeljeni trening s planom nije dostupan' USING ERRCODE = '42501';
    END IF;

    -- An unknown or mismatched item produces a NULL exercise ID, causing
    -- the entire statement to fail rather than silently skipping that row.
    RETURN QUERY
    INSERT INTO public.rezultati_vjezbi (
        sudionik_id, termin_id, sportas_id, plan_id, stavka_plana_id, vjezba_id,
        serije, ponavljanja, opterecenje_kg, rpe
    )
    SELECT sudionik, p_termin_id, sportas, plan, r.stavka_plana_id, p.vjezba_id,
           r.serije, r.ponavljanja, r.opterecenje_kg, r.rpe
    FROM jsonb_to_recordset(p_rezultati) AS r(
        stavka_plana_id uuid, serije integer, ponavljanja integer,
        opterecenje_kg numeric, rpe integer
    )
    LEFT JOIN public.stavke_plana p ON p.id = r.stavka_plana_id AND p.plan_id = plan
    ORDER BY r.stavka_plana_id
    ON CONFLICT ON CONSTRAINT rezultati_vjezbi_sudionik_stavka_key DO UPDATE
    SET serije = EXCLUDED.serije,
        ponavljanja = EXCLUDED.ponavljanja,
        opterecenje_kg = EXCLUDED.opterecenje_kg,
        rpe = EXCLUDED.rpe
    RETURNING rezultati_vjezbi.*;
END;
$$;

REVOKE ALL ON FUNCTION public.spremi_rezultate_vjezbi(uuid, jsonb)
    FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.spremi_rezultate_vjezbi(uuid, jsonb) TO authenticated;

COMMIT;
