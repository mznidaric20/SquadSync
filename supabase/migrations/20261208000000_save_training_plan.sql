-- SCRUM-190: plan i njegove stavke spremaju se zajedno ili se ne sprema nista.
BEGIN;

CREATE OR REPLACE FUNCTION public.spremi_plan_treninga(
    p_plan_id uuid,
    p_naziv text,
    p_vjezbe jsonb
)
RETURNS uuid
LANGUAGE plpgsql
SECURITY INVOKER
SET search_path = ''
AS $$
DECLARE
    novi_plan_id uuid;
    spremljeni_naziv text;
    ocekivane_stavke jsonb;
    spremljene_stavke jsonb;
BEGIN
    IF auth.uid() IS NULL OR NOT public.je_prijavljeni_korisnik_trener() THEN
        RAISE EXCEPTION 'Pristup odbijen' USING ERRCODE = '42501';
    END IF;

    IF p_plan_id IS NULL OR p_naziv IS NULL OR btrim(p_naziv) = ''
       OR p_vjezbe IS NULL OR jsonb_typeof(p_vjezbe) <> 'array' THEN
        RAISE EXCEPTION 'Neispravan plan' USING ERRCODE = '22023';
    END IF;
    IF jsonb_array_length(p_vjezbe) = 0 THEN
        RAISE EXCEPTION 'Plan mora imati vjezbu' USING ERRCODE = '22023';
    END IF;

    -- Parametri su kopija vrijednosti u trenutku izrade plana. Redni broj odreduje popis.
    SELECT jsonb_agg(jsonb_build_object(
        'vjezba_id', (vjezba ->> 'vjezba_id')::uuid,
        'redni_broj', redni_broj,
        'serije', (vjezba ->> 'serije')::integer,
        'ponavljanja', (vjezba ->> 'ponavljanja')::integer,
        'opterecenje_kg', (vjezba ->> 'opterecenje_kg')::numeric
    ) ORDER BY redni_broj)
    INTO ocekivane_stavke
    FROM jsonb_array_elements(p_vjezbe) WITH ORDINALITY AS stavka(vjezba, redni_broj);

    IF EXISTS (
        SELECT 1 FROM jsonb_to_recordset(ocekivane_stavke) AS s(
            vjezba_id uuid, serije integer, ponavljanja integer, opterecenje_kg numeric
        )
        WHERE s.vjezba_id IS NULL OR s.serije <= 0 OR s.ponavljanja <= 0
           OR s.opterecenje_kg < 0 OR s.opterecenje_kg::text IN ('NaN', 'Infinity', '-Infinity')
    ) THEN
        RAISE EXCEPTION 'Neispravni parametri vjezbe' USING ERRCODE = '22023';
    END IF;

    IF EXISTS (
        SELECT 1 FROM jsonb_to_recordset(ocekivane_stavke) AS s(vjezba_id uuid)
        WHERE NOT EXISTS (
            SELECT 1 FROM public.vjezbe v
            WHERE v.id = s.vjezba_id AND v.trener_id = auth.uid()
        )
    ) THEN
        RAISE EXCEPTION 'Vjezba nije dostupna treneru' USING ERRCODE = '42501';
    END IF;

    INSERT INTO public.planovi_treninga (id, trener_id, naziv)
    VALUES (p_plan_id, auth.uid(), btrim(p_naziv))
    ON CONFLICT (id) DO NOTHING
    RETURNING id INTO novi_plan_id;

    -- Isti ID pri ponovnom pokusaju ne stvara drugi plan.
    IF novi_plan_id IS NULL THEN
        SELECT naziv INTO spremljeni_naziv FROM public.planovi_treninga
        WHERE id = p_plan_id AND trener_id = auth.uid();
        IF NOT FOUND THEN
            RAISE EXCEPTION 'Plan nije dostupan treneru' USING ERRCODE = '42501';
        END IF;
        SELECT coalesce(jsonb_agg(jsonb_build_object(
            'vjezba_id', vjezba_id, 'redni_broj', redni_broj,
            'serije', serije, 'ponavljanja', ponavljanja, 'opterecenje_kg', opterecenje_kg
        ) ORDER BY redni_broj), '[]'::jsonb)
        INTO spremljene_stavke FROM public.stavke_plana WHERE plan_id = p_plan_id;
        IF spremljeni_naziv <> btrim(p_naziv) OR spremljene_stavke <> ocekivane_stavke THEN
            RAISE EXCEPTION 'ID vec pripada drugom sadrzaju plana' USING ERRCODE = '22023';
        END IF;
        RETURN p_plan_id;
    END IF;

    INSERT INTO public.stavke_plana (
        plan_id, vjezba_id, redni_broj, serije, ponavljanja, opterecenje_kg
    )
    SELECT p_plan_id, s.vjezba_id, s.redni_broj, s.serije, s.ponavljanja, s.opterecenje_kg
    FROM jsonb_to_recordset(ocekivane_stavke) AS s(
        vjezba_id uuid, redni_broj integer, serije integer, ponavljanja integer, opterecenje_kg numeric
    );
    RETURN p_plan_id;
END;
$$;

REVOKE ALL ON FUNCTION public.spremi_plan_treninga(uuid, text, jsonb) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.spremi_plan_treninga(uuid, text, jsonb) TO authenticated;

COMMIT;
