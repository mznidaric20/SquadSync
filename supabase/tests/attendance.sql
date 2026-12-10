-- Run only against an empty, isolated PostgreSQL database named attendance_test.
-- Uses the participant columns and policies supplied from the shared project.
\set ON_ERROR_STOP on
\pset tuples_only on
\pset format unaligned
DO $$ BEGIN
    IF current_database() <> 'attendance_test' OR to_regclass('public.korisnici') IS NOT NULL THEN
        RAISE EXCEPTION 'This fixture requires an empty attendance_test database';
    END IF;
END $$;

DO $$ BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'authenticated') THEN CREATE ROLE authenticated NOLOGIN; END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'anon') THEN CREATE ROLE anon NOLOGIN; END IF;
END $$;
CREATE SCHEMA auth;
CREATE FUNCTION auth.uid() RETURNS uuid LANGUAGE sql STABLE AS $$
    SELECT nullif(current_setting('request.jwt.claim.sub', true), '')::uuid
$$;
CREATE TABLE public.korisnici (id uuid PRIMARY KEY, uloga text NOT NULL);
CREATE TABLE public.momcadi (id uuid PRIMARY KEY, trener_id uuid NOT NULL REFERENCES public.korisnici);
CREATE TABLE public.clanovi_momcadi (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    momcad_id uuid NOT NULL REFERENCES public.momcadi,
    sportas_id uuid NOT NULL REFERENCES public.korisnici,
    UNIQUE (momcad_id, sportas_id)
);
CREATE TABLE public.termini_treninga (
    id uuid PRIMARY KEY, momcad_id uuid NOT NULL REFERENCES public.momcadi,
    pocetak timestamptz NOT NULL DEFAULT now()
);
CREATE TABLE public.sudionici_treninga (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    termin_id uuid NOT NULL REFERENCES public.termini_treninga,
    sportas_id uuid NOT NULL REFERENCES public.korisnici,
    prisutan boolean, biljeska text, trajanje_sekundi integer,
    UNIQUE (termin_id, sportas_id)
);
CREATE TABLE public.attendance_test_results (name text PRIMARY KEY);
CREATE TABLE public.attendance_test_exercise_results (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    sudionik_id uuid NOT NULL REFERENCES public.sudionici_treninga ON DELETE CASCADE
);
CREATE FUNCTION public.je_prijavljeni_korisnik_trener() RETURNS boolean
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = '' AS $$
    SELECT EXISTS (SELECT 1 FROM public.korisnici WHERE id = auth.uid() AND uloga = 'Trener')
$$;
CREATE FUNCTION public.je_trener_termina(termin uuid) RETURNS boolean
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = '' AS $$
    SELECT EXISTS (SELECT 1 FROM public.termini_treninga t JOIN public.momcadi m ON m.id = t.momcad_id
        WHERE t.id = termin AND m.trener_id = auth.uid())
$$;
CREATE FUNCTION public.attendance_test_check(condition boolean, label text) RETURNS void
LANGUAGE plpgsql AS $$ BEGIN
    IF condition IS DISTINCT FROM true THEN RAISE EXCEPTION 'FAIL: %', label; END IF;
    INSERT INTO public.attendance_test_results VALUES (label);
    RAISE NOTICE 'PASS: %', label;
END $$;
CREATE FUNCTION public.attendance_test_error(statement text, expected text, label text) RETURNS void
LANGUAGE plpgsql AS $$ BEGIN
    BEGIN
        EXECUTE statement;
    EXCEPTION WHEN OTHERS THEN
        IF SQLSTATE <> expected THEN RAISE EXCEPTION 'FAIL: %, expected %, got %: %', label, expected, SQLSTATE, SQLERRM; END IF;
        PERFORM public.attendance_test_check(true, label);
        RETURN;
    END;
    RAISE EXCEPTION 'FAIL: %, expected an error', label;
END $$;
CREATE FUNCTION public.attendance_test_reject_row() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN
    IF current_setting('attendance_test.reject', true) = 'on'
       AND NEW.sportas_id = '00000000-0000-0000-0000-000000000022'::uuid THEN
        RAISE EXCEPTION 'Test row failure' USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER attendance_test_failure BEFORE INSERT OR UPDATE ON public.sudionici_treninga
FOR EACH ROW EXECUTE FUNCTION public.attendance_test_reject_row();

\set coach_a 00000000-0000-0000-0000-000000000011
\set coach_b 00000000-0000-0000-0000-000000000012
\set ana 00000000-0000-0000-0000-000000000021
\set ivan 00000000-0000-0000-0000-000000000022
\set petar 00000000-0000-0000-0000-000000000023
\set team_a 00000000-0000-0000-0000-000000000031
\set team_b 00000000-0000-0000-0000-000000000032
\set training_a 00000000-0000-0000-0000-000000000041
\set training_b 00000000-0000-0000-0000-000000000042
\set participant 00000000-0000-0000-0000-000000000051
\set marks '[{"sportas_id":"00000000-0000-0000-0000-000000000021","prisutan":true},{"sportas_id":"00000000-0000-0000-0000-000000000022","prisutan":false}]'
\set changed '[{"sportas_id":"00000000-0000-0000-0000-000000000021","prisutan":false},{"sportas_id":"00000000-0000-0000-0000-000000000022","prisutan":true}]'
INSERT INTO public.korisnici VALUES (:'coach_a','Trener'),(:'coach_b','Trener'),(:'ana','Sportas'),(:'ivan','Sportas'),(:'petar','Sportas');
INSERT INTO public.momcadi VALUES (:'team_a',:'coach_a'),(:'team_b',:'coach_b');
INSERT INTO public.clanovi_momcadi (momcad_id,sportas_id) VALUES (:'team_a',:'ana'),(:'team_a',:'ivan'),(:'team_b',:'petar');
INSERT INTO public.termini_treninga (id,momcad_id,pocetak) VALUES (:'training_a',:'team_a',now()-interval '1 day'),(:'training_b',:'team_b',now());
INSERT INTO public.sudionici_treninga (id,termin_id,sportas_id,biljeska,trajanje_sekundi)
VALUES (:'participant',:'training_a',:'ana','Existing note',123);
INSERT INTO public.attendance_test_exercise_results (sudionik_id) VALUES (:'participant');

ALTER TABLE public.sudionici_treninga ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.termini_treninga ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.clanovi_momcadi ENABLE ROW LEVEL SECURITY;
CREATE POLICY "Sportas vidi svoja sudjelovanja" ON public.sudionici_treninga FOR SELECT TO authenticated
USING (auth.uid() = sportas_id);
CREATE POLICY "Trener upravlja sudionicima svojih termina" ON public.sudionici_treninga FOR ALL TO authenticated
USING (public.je_trener_termina(termin_id)) WITH CHECK (
    public.je_trener_termina(termin_id) AND EXISTS (
        SELECT 1 FROM public.termini_treninga JOIN public.clanovi_momcadi ON clanovi_momcadi.momcad_id = termini_treninga.momcad_id
        WHERE termini_treninga.id = sudionici_treninga.termin_id AND clanovi_momcadi.sportas_id = sudionici_treninga.sportas_id
    )
);
CREATE POLICY coach_training ON public.termini_treninga FOR ALL TO authenticated
USING (public.je_trener_termina(id)) WITH CHECK (public.je_trener_termina(id));
CREATE POLICY coach_membership ON public.clanovi_momcadi FOR SELECT TO authenticated
USING (EXISTS (SELECT 1 FROM public.momcadi m WHERE m.id = momcad_id AND m.trener_id = auth.uid()));
GRANT USAGE ON SCHEMA public, auth TO authenticated, anon;
GRANT SELECT ON public.korisnici, public.momcadi, public.clanovi_momcadi TO authenticated;
GRANT SELECT, INSERT, UPDATE ON public.termini_treninga, public.sudionici_treninga TO authenticated;
GRANT SELECT, INSERT ON public.attendance_test_results TO authenticated, anon;

\ir ../migrations/20261210000000_save_training_attendance.sql

SET ROLE authenticated;
SELECT set_config('request.jwt.claim.sub', :'coach_a', false);
SELECT public.attendance_test_check((SELECT prisutan IS NULL FROM public.sudionici_treninga WHERE id = :'participant'), 'null is initially unmarked');
SELECT public.spremi_prisutnost(:'training_a', :'team_a', :'marks'::jsonb);
SELECT public.attendance_test_check((SELECT count(*) = 2 AND count(*) FILTER (WHERE prisutan) = 1 FROM public.sudionici_treninga), 'saves present and absent atomically for a past training');
SELECT public.attendance_test_check((SELECT biljeska = 'Existing note' AND trajanje_sekundi = 123 FROM public.sudionici_treninga WHERE id = :'participant'), 'preserves participant ID note and duration');
SELECT public.spremi_prisutnost(:'training_a', :'team_a', :'marks'::jsonb);
SELECT public.attendance_test_check((SELECT count(*) = 2 FROM public.sudionici_treninga), 'retry does not duplicate participants');
SELECT public.spremi_prisutnost(:'training_a', :'team_a', :'changed'::jsonb);
SELECT public.attendance_test_check((SELECT NOT prisutan FROM public.sudionici_treninga WHERE id = :'participant'), 'saved attendance can be edited');
SELECT public.attendance_test_error(format('select public.spremi_prisutnost(%L,%L,%L::jsonb)', :'training_a', :'team_a', '[]'), '22023', 'empty attendance is rejected');
SELECT public.attendance_test_error(format('select public.spremi_prisutnost(%L,%L,%L::jsonb)', :'training_a', :'team_a', '{}'), '22023', 'non-array attendance is rejected');
SELECT public.attendance_test_error(format('select public.spremi_prisutnost(%L,%L,%L::jsonb)', :'training_a', :'team_a', '[{"sportas_id":"00000000-0000-0000-0000-000000000021","prisutan":null}]'), '22023', 'null marks cannot be saved');
SELECT public.attendance_test_error(format('select public.spremi_prisutnost(%L,%L,%L::jsonb)', :'training_a', :'team_a', '[{"sportas_id":"00000000-0000-0000-0000-000000000021","prisutan":"false"}]'), '22023', 'string marks cannot be saved');
SELECT public.attendance_test_error(format('select public.spremi_prisutnost(%L,%L,%L::jsonb)', :'training_a', :'team_a', '[{"sportas_id":"00000000-0000-0000-0000-000000000021","prisutan":true}]'), '22023', 'missing current members are rejected');
SELECT public.attendance_test_error(format('select public.spremi_prisutnost(%L,%L,%L::jsonb)', :'training_a', :'team_a', '[{"sportas_id":"00000000-0000-0000-0000-000000000021","prisutan":true},{"sportas_id":"00000000-0000-0000-0000-000000000021","prisutan":false}]'), '22023', 'duplicate athlete is rejected');
SELECT public.attendance_test_error(format('select public.spremi_prisutnost(%L,%L,%L::jsonb)', :'training_a', :'team_a', '[{"sportas_id":"00000000-0000-0000-0000-000000000023","prisutan":true}]'), '42501', 'foreign member is rejected');
SELECT public.attendance_test_error(format('select public.spremi_prisutnost(%L,%L,%L::jsonb)', :'training_a', :'team_b', :'marks'), '42501', 'training cannot be bound to a different team');
SELECT set_config('attendance_test.reject', 'on', false);
SELECT public.attendance_test_error(format('select public.spremi_prisutnost(%L,%L,%L::jsonb)', :'training_a', :'team_a', :'marks'), '23514', 'one failed row rolls back the entire save');
SELECT set_config('attendance_test.reject', 'off', false);
SELECT public.attendance_test_check((SELECT NOT prisutan FROM public.sudionici_treninga WHERE id = :'participant'), 'rollback leaves the previous attendance intact');
SELECT set_config('request.jwt.claim.sub', :'coach_b', false);
SELECT public.attendance_test_error(format('select public.spremi_prisutnost(%L,%L,%L::jsonb)', :'training_a', :'team_a', :'marks'), '42501', 'another coach cannot save attendance');
SELECT public.attendance_test_check((SELECT count(*) = 0 FROM public.sudionici_treninga), 'another coach cannot read the records');
SELECT set_config('request.jwt.claim.sub', :'ana', false);
SELECT public.attendance_test_check((SELECT count(*) = 1 FROM public.sudionici_treninga), 'athlete sees only their own record');
SELECT public.attendance_test_error(format('select public.spremi_prisutnost(%L,%L,%L::jsonb)', :'training_a', :'team_a', :'marks'), '42501', 'athlete cannot save attendance');
SELECT set_config('request.jwt.claim.sub', '', false);
SELECT public.attendance_test_error(format('select public.spremi_prisutnost(%L,%L,%L::jsonb)', :'training_a', :'team_a', :'marks'), '42501', 'missing session cannot save attendance');
RESET ROLE;
SET ROLE anon;
SELECT public.attendance_test_error(format('select public.spremi_prisutnost(%L,%L,%L::jsonb)', :'training_a', :'team_a', :'marks'), '42501', 'anonymous role cannot execute the function');
RESET ROLE;
SELECT public.attendance_test_check((SELECT count(*) = 1 FROM public.attendance_test_exercise_results WHERE sudionik_id = :'participant'), 'linked exercise results are preserved');
SELECT count(*) AS passed_checks FROM public.attendance_test_results;
