-- SCRUM-93: save attendance together without replacing participant records.
BEGIN;

CREATE OR REPLACE FUNCTION public.spremi_prisutnost(
    p_termin_id uuid,
    p_momcad_id uuid,
    p_evidencija jsonb
)
RETURNS void
LANGUAGE plpgsql
SECURITY INVOKER
SET search_path = ''
AS $$
BEGIN
    IF auth.uid() IS NULL OR NOT public.je_prijavljeni_korisnik_trener() THEN
        RAISE EXCEPTION 'Pristup odbijen' USING ERRCODE = '42501';
    END IF;

    IF p_termin_id IS NULL OR p_momcad_id IS NULL OR p_evidencija IS NULL
       OR jsonb_typeof(p_evidencija) <> 'array' THEN
        RAISE EXCEPTION 'Neispravna evidencija' USING ERRCODE = '22023';
    END IF;
    IF jsonb_array_length(p_evidencija) = 0 OR EXISTS (
        SELECT 1 FROM jsonb_array_elements(p_evidencija) AS e(value)
        WHERE jsonb_typeof(e.value) <> 'object'
           OR jsonb_typeof(e.value -> 'sportas_id') IS DISTINCT FROM 'string'
           OR jsonb_typeof(e.value -> 'prisutan') IS DISTINCT FROM 'boolean'
    ) THEN
        RAISE EXCEPTION 'Oznaci prisutnost svih sportasa' USING ERRCODE = '22023';
    END IF;

    -- Lock the owned training so simultaneous saves cannot interleave their rows.
    PERFORM 1 FROM public.termini_treninga t
    WHERE t.id = p_termin_id AND t.momcad_id = p_momcad_id
      AND public.je_trener_termina(t.id)
    FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Termin treninga nije dostupan' USING ERRCODE = '42501';
    END IF;

    IF EXISTS (
        SELECT 1 FROM jsonb_to_recordset(p_evidencija) AS e(sportas_id uuid, prisutan boolean)
        GROUP BY e.sportas_id HAVING e.sportas_id IS NULL OR count(*) > 1
    ) THEN
        RAISE EXCEPTION 'Sportas je naveden vise puta' USING ERRCODE = '22023';
    END IF;

    IF EXISTS (
        SELECT 1 FROM jsonb_to_recordset(p_evidencija) AS e(sportas_id uuid, prisutan boolean)
        WHERE NOT EXISTS (
            SELECT 1 FROM public.clanovi_momcadi c
            WHERE c.momcad_id = p_momcad_id AND c.sportas_id = e.sportas_id
        )
    ) THEN
        RAISE EXCEPTION 'Sportas nije clan momcadi' USING ERRCODE = '42501';
    END IF;
    IF EXISTS (
        SELECT 1 FROM public.clanovi_momcadi c
        WHERE c.momcad_id = p_momcad_id AND NOT EXISTS (
            SELECT 1 FROM jsonb_to_recordset(p_evidencija) AS e(sportas_id uuid, prisutan boolean)
            WHERE e.sportas_id = c.sportas_id
        )
    ) THEN
        RAISE EXCEPTION 'Popis clanova se promijenio; osvjezi evidenciju' USING ERRCODE = '22023';
    END IF;

    INSERT INTO public.sudionici_treninga (termin_id, sportas_id, prisutan)
    SELECT p_termin_id, e.sportas_id, e.prisutan
    FROM jsonb_to_recordset(p_evidencija) AS e(sportas_id uuid, prisutan boolean)
    ORDER BY e.sportas_id
    ON CONFLICT (termin_id, sportas_id) DO UPDATE
    SET prisutan = EXCLUDED.prisutan;
END;
$$;

REVOKE ALL ON FUNCTION public.spremi_prisutnost(uuid, uuid, jsonb) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.spremi_prisutnost(uuid, uuid, jsonb) TO authenticated;

COMMIT;
