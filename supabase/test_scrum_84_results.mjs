// node supabase/test_scrum_84_results.mjs <path to @electric-sql/pglite directory>
import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import { createRequire } from 'node:module';

const require = createRequire(import.meta.url);
const { PGlite } = require(process.argv[2]);
const migration = await readFile(
    new URL('./migrations/20261211000000_save_exercise_results.sql', import.meta.url),
    'utf8',
);
const verification = await readFile(new URL('./verify_scrum_84_results.sql', import.meta.url), 'utf8');
assert.ok(migration.includes("'Sportaš'"));
assert.ok(!migration.includes('\uFFFD'));

const db = new PGlite();
const id = (number) => `00000000-0000-0000-0000-${String(number).padStart(12, '0')}`;

async function asUser(number) {
    await db.exec(`RESET ROLE; SET request.jwt.claim.sub = '${id(number)}'; SET ROLE authenticated;`);
}

async function save(termin, ...results) {
    return (await db.query('SELECT * FROM public.spremi_rezultate_vjezbi($1, $2)', [
        id(termin), JSON.stringify(results),
    ])).rows;
}

async function count(table) {
    return (await db.query(`SELECT count(*)::int AS total FROM public.${table}`)).rows[0].total;
}

async function verify() {
    return JSON.parse((await db.query(verification)).rows[0].scrum_84_verification);
}

try {
    // Relevant columns, constraints and access rules from the supplied schema.
    await db.exec(`
        CREATE ROLE anon;
        CREATE ROLE authenticated;
        CREATE SCHEMA auth;
        CREATE FUNCTION auth.uid() RETURNS uuid LANGUAGE sql AS
            'SELECT nullif(current_setting(''request.jwt.claim.sub'', true), '''')::uuid';
        GRANT USAGE ON SCHEMA auth TO authenticated;
        CREATE TYPE korisnicka_uloga AS ENUM ('Trener', 'Sportaš');
        CREATE TABLE korisnici (id uuid PRIMARY KEY, uloga korisnicka_uloga NOT NULL);
        CREATE TABLE momcadi (id uuid PRIMARY KEY, trener_id uuid NOT NULL REFERENCES korisnici);
        CREATE TABLE planovi_treninga (id uuid PRIMARY KEY, trener_id uuid NOT NULL REFERENCES korisnici);
        CREATE TABLE vjezbe (id uuid PRIMARY KEY);
        CREATE TABLE termini_treninga (
            id uuid PRIMARY KEY, momcad_id uuid NOT NULL REFERENCES momcadi,
            plan_id uuid REFERENCES planovi_treninga ON DELETE SET NULL, naziv text
        );
        CREATE TABLE sudionici_treninga (
            id uuid PRIMARY KEY, termin_id uuid NOT NULL REFERENCES termini_treninga ON DELETE CASCADE,
            sportas_id uuid NOT NULL REFERENCES korisnici, prisutan boolean,
            UNIQUE (termin_id, sportas_id)
        );
        CREATE TABLE stavke_plana (
            id uuid PRIMARY KEY, plan_id uuid NOT NULL REFERENCES planovi_treninga ON DELETE CASCADE,
            vjezba_id uuid NOT NULL REFERENCES vjezbe ON DELETE CASCADE
        );
        CREATE TABLE rezultati_vjezbi (
            id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
            sudionik_id uuid NOT NULL REFERENCES sudionici_treninga ON DELETE CASCADE,
            vjezba_id uuid NOT NULL REFERENCES vjezbe ON DELETE CASCADE,
            serije integer CHECK (serije > 0),
            ponavljanja integer CHECK (ponavljanja > 0),
            opterecenje_kg numeric CHECK (opterecenje_kg >= 0),
            rpe integer CHECK (rpe BETWEEN 1 AND 10),
            created_at timestamptz NOT NULL DEFAULT now()
        );
        CREATE TABLE osobni_rekordi (
            id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
            rezultat_id uuid NOT NULL REFERENCES rezultati_vjezbi ON DELETE CASCADE
        );
        CREATE FUNCTION je_sudionik_termina(termin uuid) RETURNS boolean
        LANGUAGE sql SECURITY DEFINER SET search_path = '' AS $$
            SELECT EXISTS (SELECT 1 FROM public.sudionici_treninga
                           WHERE termin_id = termin AND sportas_id = auth.uid())
        $$;
        CREATE FUNCTION je_trener_termina(termin uuid) RETURNS boolean
        LANGUAGE sql SECURITY DEFINER SET search_path = '' AS $$
            SELECT EXISTS (SELECT 1 FROM public.termini_treninga t JOIN public.momcadi m ON m.id = t.momcad_id
                           WHERE t.id = termin AND m.trener_id = auth.uid())
        $$;
        GRANT SELECT ON ALL TABLES IN SCHEMA public TO authenticated;
        GRANT ALL ON rezultati_vjezbi TO anon, authenticated;
        ALTER TABLE korisnici ENABLE ROW LEVEL SECURITY;
        ALTER TABLE termini_treninga ENABLE ROW LEVEL SECURITY;
        ALTER TABLE sudionici_treninga ENABLE ROW LEVEL SECURITY;
        ALTER TABLE planovi_treninga ENABLE ROW LEVEL SECURITY;
        ALTER TABLE stavke_plana ENABLE ROW LEVEL SECURITY;
        ALTER TABLE rezultati_vjezbi ENABLE ROW LEVEL SECURITY;
        ALTER TABLE osobni_rekordi ENABLE ROW LEVEL SECURITY;
        CREATE POLICY profile ON korisnici FOR SELECT TO authenticated USING (auth.uid() = id);
        CREATE POLICY term ON termini_treninga FOR SELECT TO authenticated
            USING (je_sudionik_termina(id) OR je_trener_termina(id));
        CREATE POLICY participant ON sudionici_treninga FOR SELECT TO authenticated
            USING (sportas_id = auth.uid() OR je_trener_termina(termin_id));
        CREATE POLICY plan ON planovi_treninga FOR SELECT TO authenticated USING (
            trener_id = auth.uid() OR EXISTS (
                SELECT 1 FROM termini_treninga t WHERE t.plan_id = planovi_treninga.id
                    AND je_sudionik_termina(t.id)
            )
        );
        CREATE POLICY item ON stavke_plana FOR SELECT TO authenticated
            USING (EXISTS (SELECT 1 FROM planovi_treninga p WHERE p.id = plan_id));
        CREATE POLICY "Sportas upravlja svojim rezultatima" ON rezultati_vjezbi
            FOR ALL TO authenticated USING (EXISTS (
                SELECT 1 FROM sudionici_treninga s WHERE s.id = sudionik_id AND s.sportas_id = auth.uid()
            ));
        CREATE POLICY "Trener vidi rezultate svojih termina" ON rezultati_vjezbi
            FOR SELECT TO authenticated USING (EXISTS (
                SELECT 1 FROM sudionici_treninga s WHERE s.id = sudionik_id AND je_trener_termina(s.termin_id)
            ));
        CREATE POLICY records ON osobni_rekordi FOR SELECT TO authenticated
            USING (EXISTS (SELECT 1 FROM rezultati_vjezbi r WHERE r.id = rezultat_id));

        INSERT INTO korisnici VALUES
            ('${id(1)}', 'Sportaš'), ('${id(2)}', 'Sportaš'),
            ('${id(3)}', 'Trener'), ('${id(4)}', 'Trener');
        INSERT INTO momcadi VALUES ('${id(10)}', '${id(3)}'), ('${id(11)}', '${id(4)}');
        INSERT INTO planovi_treninga VALUES ('${id(20)}', '${id(3)}'), ('${id(21)}', '${id(4)}');
        INSERT INTO termini_treninga VALUES
            ('${id(30)}', '${id(10)}', '${id(20)}', 'Trening'),
            ('${id(31)}', '${id(11)}', '${id(21)}', 'Drugi trening');
        INSERT INTO sudionici_treninga VALUES
            ('${id(40)}', '${id(30)}', '${id(1)}', NULL),
            ('${id(41)}', '${id(30)}', '${id(2)}', NULL),
            ('${id(42)}', '${id(31)}', '${id(2)}', NULL);
        INSERT INTO vjezbe VALUES ('${id(50)}');
        INSERT INTO stavke_plana VALUES
            ('${id(60)}', '${id(20)}', '${id(50)}'),
            ('${id(61)}', '${id(20)}', '${id(50)}'),
            ('${id(62)}', '${id(21)}', '${id(50)}');
        INSERT INTO rezultati_vjezbi (sudionik_id, vjezba_id, rpe)
            VALUES ('${id(40)}', '${id(50)}', 5);
        INSERT INTO osobni_rekordi (rezultat_id) SELECT id FROM rezultati_vjezbi;
    `);

    await assert.rejects(db.exec(migration), { code: '55000' });
    await db.exec('ROLLBACK');
    assert.equal(await count('rezultati_vjezbi'), 1);
    assert.equal(await count('osobni_rekordi'), 1);
    await db.exec('DELETE FROM rezultati_vjezbi');
    const before = await verify();
    assert.equal(before.ukupno_rezultata, 0);
    assert.equal(before.rpc, null);
    await db.exec(migration);
    const after = await verify();
    assert.equal(after.ukupno_rezultata, before.ukupno_rezultata);
    assert.equal(after.ukupno_osobnih_rekorda, before.ukupno_osobnih_rekorda);
    assert.ok(after.rpc);
    assert.ok(after.ogranicenja.every((constraint) => constraint.validirano));
    console.log('PASS: nonempty guard preserves result and record; empty migration succeeds');

    await db.exec('SET ROLE anon');
    await assert.rejects(db.query('SELECT * FROM rezultati_vjezbi'), { code: '42501' });
    await assert.rejects(save(30, { stavka_plana_id: id(60), rpe: 4 }), { code: '42501' });
    await asUser(1);
    await assert.rejects(save(31, { stavka_plana_id: id(62), rpe: 4 }), { code: '42501' });
    await assert.rejects(save(30, { stavka_plana_id: id(60) }), { code: '23514' });
    await assert.rejects(save(30, { stavka_plana_id: id(60), opterecenje_kg: 'NaN' }), { code: '23514' });
    await assert.rejects(save(30,
        { stavka_plana_id: id(60), rpe: 4 },
        { stavka_plana_id: id(62), rpe: 4 },
    ), { code: '23502' });
    assert.equal(await count('rezultati_vjezbi'), 0);
    console.log('PASS: anonymous and unassigned access, invalid metrics, wrong plan and atomic rollback');

    await asUser(2);
    const directInsert = `INSERT INTO rezultati_vjezbi
        (sudionik_id, termin_id, sportas_id, plan_id, stavka_plana_id, vjezba_id, rpe)
        VALUES ($1, $2, $3, $4, $5, $6, 6)`;
    await assert.rejects(db.query(directInsert, [id(40), id(30), id(1), id(20), id(60), id(50)]),
        { code: '42501' });
    await assert.rejects(db.query(directInsert, [id(40), id(30), id(2), id(20), id(60), id(50)]),
        { code: '23503' });
    await asUser(1);

    const first = await save(30,
        { stavka_plana_id: id(60), rpe: 4 },
        { stavka_plana_id: id(61), serije: 3 },
    );
    assert.equal(first.length, 2);
    assert.equal(first[0].vjezba_id, first[1].vjezba_id);
    assert.notEqual(first[0].id, first[1].id);
    await db.exec('RESET ROLE');
    await db.query('INSERT INTO osobni_rekordi (rezultat_id) VALUES ($1)', [first[0].id]);
    await asUser(1);
    const [updated] = await save(30, { stavka_plana_id: id(60), opterecenje_kg: 0 });
    assert.equal(updated.id, first[0].id);
    assert.equal(updated.rpe, null);
    assert.equal(await count('rezultati_vjezbi'), 2);
    assert.equal(await count('osobni_rekordi'), 1);
    await assert.rejects(save(30,
        { stavka_plana_id: id(60), rpe: 9 },
        { stavka_plana_id: id(61), rpe: 11 },
    ), { code: '23514' });
    const unchanged = (await db.query('SELECT rpe, opterecenje_kg FROM rezultati_vjezbi WHERE id = $1', [updated.id])).rows[0];
    assert.equal(unchanged.rpe, null);
    assert.notEqual(unchanged.opterecenje_kg, null);
    assert.equal(Number(unchanged.opterecenje_kg), 0);
    await assert.rejects(save(30,
        { stavka_plana_id: id(60), rpe: 5 },
        { stavka_plana_id: id(60), rpe: 6 },
    ), { code: '21000' });
    console.log('PASS: repeated exercise has independent results; upsert preserves ID and personal record');

    await asUser(2);
    assert.equal(await count('rezultati_vjezbi'), 0);
    const spoof = await db.query('UPDATE rezultati_vjezbi SET rpe = 7 WHERE id = $1 RETURNING id', [first[0].id]);
    assert.equal(spoof.rows.length, 0);
    const [own] = await save(30, { stavka_plana_id: id(60), rpe: 8 });
    assert.notEqual(own.id, first[0].id);
    await assert.rejects(db.query('UPDATE rezultati_vjezbi SET stavka_plana_id = $1 WHERE id = $2',
        [id(61), own.id]), { code: '42501' });
    await asUser(3);
    assert.equal(await count('rezultati_vjezbi'), 3);
    assert.equal(await count('osobni_rekordi'), 1);
    assert.equal((await db.query('UPDATE rezultati_vjezbi SET rpe = 7 RETURNING id')).rows.length, 0);
    await assert.rejects(save(30, { stavka_plana_id: id(60), rpe: 7 }), { code: '42501' });
    await asUser(4);
    assert.equal(await count('rezultati_vjezbi'), 0);
    assert.equal(await count('osobni_rekordi'), 0);
    console.log('PASS: athlete isolation and trainer read-only access including records');

    await db.exec('RESET ROLE');
    await db.query('UPDATE termini_treninga SET plan_id = $1, naziv = $2 WHERE id = $3', [id(20), 'Novi naziv', id(30)]);
    await db.query('UPDATE sudionici_treninga SET prisutan = true WHERE id = $1', [id(40)]);
    await db.query('INSERT INTO sudionici_treninga (id, termin_id, sportas_id) VALUES ($1, $2, $3) ON CONFLICT (termin_id, sportas_id) DO NOTHING', [
        id(43), id(30), id(1),
    ]);
    await assert.rejects(db.query('UPDATE termini_treninga SET plan_id = $1 WHERE id = $2', [id(21), id(30)]), { code: '23503' });
    await assert.rejects(db.query('UPDATE sudionici_treninga SET termin_id = $1 WHERE id = $2', [id(31), id(40)]), { code: '23503' });
    await assert.rejects(db.query('DELETE FROM stavke_plana WHERE id = $1', [id(60)]), { code: '23503' });
    await assert.rejects(db.query('DELETE FROM planovi_treninga WHERE id = $1', [id(20)]), { code: '23503' });
    assert.equal(await count('osobni_rekordi'), 1);
    await db.query('DELETE FROM vjezbe WHERE id = $1', [id(50)]);
    assert.equal(await count('rezultati_vjezbi'), 0);
    assert.equal(await count('osobni_rekordi'), 0);
    console.log('PASS: ordinary assignment and attendance writes succeed; linked identifiers are protected');
} finally {
    await db.close();
}
