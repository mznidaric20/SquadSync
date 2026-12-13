BEGIN;

CREATE FUNCTION public.je_trener_plana(plan uuid)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $$
    SELECT EXISTS (
        SELECT 1
        FROM public.planovi_treninga p
        WHERE p.id = plan
          AND p.trener_id = auth.uid()
    );
$$;

REVOKE ALL ON FUNCTION public.je_trener_plana(uuid)
FROM PUBLIC, anon, authenticated;

GRANT EXECUTE ON FUNCTION public.je_trener_plana(uuid)
TO authenticated;

ALTER POLICY "Trener mijenja termine svoje momcadi"
ON public.termini_treninga
WITH CHECK (
    EXISTS (
        SELECT 1
        FROM public.momcadi m
        WHERE m.id = termini_treninga.momcad_id
          AND m.trener_id = auth.uid()
    )
    AND (
        plan_id IS NULL
        OR public.je_trener_plana(plan_id)
    )
);

COMMIT;
