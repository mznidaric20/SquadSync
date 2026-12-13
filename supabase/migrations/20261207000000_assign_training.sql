BEGIN;

CREATE FUNCTION public.dodijeli_trening(
    p_termin_id uuid,
    p_momcad_id uuid,
    p_plan_id uuid,
    p_sportas_ids uuid[]
)
RETURNS void
LANGUAGE plpgsql
SECURITY INVOKER
SET search_path = ''
AS $$
BEGIN
    -- Provjera uloge trenera
    IF auth.uid() IS NULL
       OR NOT public.je_prijavljeni_korisnik_trener()
    THEN
        RAISE EXCEPTION 'Pristup odbijen'
            USING ERRCODE = '42501';
    END IF;

    -- Provjera odabranih podataka
    IF p_termin_id IS NULL
       OR p_momcad_id IS NULL
       OR p_plan_id IS NULL
       OR COALESCE(cardinality(p_sportas_ids), 0) = 0
    THEN
        RAISE EXCEPTION 'Neispravan odabir'
            USING ERRCODE = '22023';
    END IF;

    -- Provjera vlasnistva nad planom
    IF NOT EXISTS (
        SELECT 1
        FROM public.planovi_treninga
        WHERE id = p_plan_id
          AND trener_id = auth.uid()
    ) THEN
        RAISE EXCEPTION 'Plan treninga nije dostupan'
            USING ERRCODE = '42501';
    END IF;

    -- Provjera pripadnosti sportasa momcadi
    IF EXISTS (
        SELECT 1
        FROM unnest(p_sportas_ids) AS s(sportas_id)
        WHERE NOT EXISTS (
            SELECT 1
            FROM public.clanovi_momcadi c
            WHERE c.momcad_id = p_momcad_id
              AND c.sportas_id = s.sportas_id
        )
    ) THEN
        RAISE EXCEPTION 'Sportas nije clan momcadi'
            USING ERRCODE = '42501';
    END IF;

    -- Povezivanje termina s planom treninga
    UPDATE public.termini_treninga
    SET plan_id = p_plan_id
    WHERE id = p_termin_id
      AND momcad_id = p_momcad_id
      AND public.je_trener_termina(id)
      AND (plan_id IS NULL OR plan_id = p_plan_id);

    IF NOT FOUND THEN
        IF EXISTS (
                SELECT 1
                FROM public.termini_treninga
                WHERE id = p_termin_id
                  AND momcad_id = p_momcad_id
                  AND public.je_trener_termina(id)
                  AND plan_id IS NOT NULL
                  AND plan_id <> p_plan_id
            ) THEN
                RAISE EXCEPTION 'Termin vec ima dodijeljen drugi plan'
                    USING ERRCODE = '22023';
            END IF;

            RAISE EXCEPTION 'Termin treninga nije dostupan'
                USING ERRCODE = '42501';
        END IF;

    -- Dodjeljivanje treninga sportasima
    INSERT INTO public.sudionici_treninga (
        termin_id,
        sportas_id
    )
    SELECT DISTINCT
        p_termin_id,
        s.sportas_id
    FROM unnest(p_sportas_ids) AS s(sportas_id)
    ON CONFLICT (termin_id, sportas_id)
    DO NOTHING;

END;
$$;

REVOKE ALL ON FUNCTION public.dodijeli_trening(
    uuid, uuid, uuid, uuid[]
) FROM PUBLIC, anon, authenticated;

GRANT EXECUTE ON FUNCTION public.dodijeli_trening(
    uuid, uuid, uuid, uuid[]
) TO authenticated;

COMMIT;
