-- SCRUM-84: run before and after migration. Read-only counts and metadata.
-- Run as the SQL Editor owner to include all historical results.
WITH result_counts AS (
    SELECT count(*) AS total,
           count(*) FILTER (WHERE to_jsonb(r)->>'stavka_plana_id' IS NOT NULL) AS linked
    FROM public.rezultati_vjezbi r
)
SELECT jsonb_pretty(jsonb_build_object(
    'ukupno_rezultata', (SELECT total FROM result_counts),
    'povezani_rezultati', (SELECT linked FROM result_counts),
    'ukupno_osobnih_rekorda', (SELECT count(*) FROM public.osobni_rekordi),
    'ogranicenja', (
        SELECT jsonb_agg(jsonb_build_object(
            'naziv', c.conname,
            'definicija', pg_catalog.pg_get_constraintdef(c.oid),
            'validirano', c.convalidated
        ) ORDER BY c.conname)
        FROM pg_catalog.pg_constraint c
        WHERE c.conrelid = 'public.rezultati_vjezbi'::regclass
           OR c.confrelid = 'public.rezultati_vjezbi'::regclass
    ),
    'rls_politike', (
        SELECT jsonb_agg(to_jsonb(p) ORDER BY p.policyname)
        FROM pg_catalog.pg_policies p
        WHERE p.schemaname = 'public' AND p.tablename = 'rezultati_vjezbi'
    ),
    'rpc', to_regprocedure('public.spremi_rezultate_vjezbi(uuid,jsonb)')::text
)) AS scrum_84_verification;
