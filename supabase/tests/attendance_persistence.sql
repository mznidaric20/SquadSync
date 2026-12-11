-- Run after restarting the isolated cluster initialized with attendance.sql.
\set ON_ERROR_STOP on
DO $$ BEGIN
    IF current_database() <> 'attendance_test' THEN RAISE EXCEPTION 'Requires attendance_test'; END IF;
END $$;
SELECT public.attendance_test_check(
    (SELECT count(*) = 2 AND count(*) FILTER (WHERE prisutan) = 1 FROM public.sudionici_treninga)
    AND (SELECT biljeska = 'Existing note' AND trajanje_sekundi = 123 AND NOT prisutan
         FROM public.sudionici_treninga WHERE id = '00000000-0000-0000-0000-000000000051')
    AND (SELECT count(*) = 1 FROM public.attendance_test_exercise_results),
    'attendance and linked records persist after PostgreSQL restart'
);
