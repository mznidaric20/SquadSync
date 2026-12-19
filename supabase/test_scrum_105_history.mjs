// SCRUM-109. Read-only PostgREST contract test. See README.md for the required fixtures.
import assert from 'node:assert/strict';

function required(name) {
    const value = process.env[`SCRUM105_${name}`]?.trim();
    assert.ok(value, `Missing SCRUM105_${name}`);
    return value;
}

async function run() {
    assert.ok(required('ISOLATED') === 'yes', 'An isolated test project must be confirmed');
    const url = new URL(required('URL'));
    const local = ['localhost', '127.0.0.1'].includes(url.hostname);
    assert.ok((url.protocol === 'https:' || (local && url.protocol === 'http:')) &&
        !url.username && !url.password && url.href === url.origin + '/', 'Expected a trusted root URL');
    const apikey = required('PUBLISHABLE_KEY');
    assert.ok(apikey.startsWith('sb_publishable_'), 'Use a Supabase publishable key');
    const slots = ['SHARED', 'ONLY_A', 'EMPTY', 'FUTURE'].map(name => required(name));
    const [shared, onlyA, empty, future] = slots;
    const uuid = /^[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}$/;
    assert.ok(slots.every(id => uuid.test(id)) && new Set(slots).size === 4, 'Invalid fixture IDs');
    const scope = 'in.(' + slots.join(',') + ')';
    const now = new Date().toISOString();
    const fk = 'rezultati_vjezbi!rezultati_vjezbi_termin_plan_fkey!inner';
    const metrics = ['serije', 'ponavljanja', 'opterecenje_kg', 'rpe'];

    // Local checks only prevent configuration mistakes. PostgREST validates the JWT signature.
    function identity(name) {
        const token = required('TOKEN_' + name);
        const parts = token.split('.');
        assert.ok(parts.length === 3 && parts.every(Boolean), 'Expected an access JWT');
        const { sub: id, role, exp, iss } = JSON.parse(Buffer.from(parts[1], 'base64url'));
        assert.ok(uuid.test(id) && role === 'authenticated' && Number.isFinite(exp) &&
            exp * 1000 > Date.now() && iss === url.origin + '/auth/v1', 'Check token role, expiry and project');
        return { name, token, id };
    }

    async function athlete({ name, token, id }) {
        async function get(path, params = {}) {
            const endpoint = new URL(path, url.origin);
            endpoint.search = new URLSearchParams(params);
            const response = await fetch(endpoint, {
                method: 'GET', redirect: 'error', signal: AbortSignal.timeout(15000),
                headers: { apikey, Authorization: 'Bearer ' + token }
            });
            assert.ok(response.status === 200, `${name}: ${path} HTTP ${response.status}`);
            const rows = await response.json();
            assert.ok(Array.isArray(rows), 'Expected a PostgREST array');
            return rows;
        }
        const profile = await get('/rest/v1/korisnici', { select: 'uloga', id: 'eq.' + id });
        assert.ok(profile.length === 1 && profile[0].uloga === 'Sportaš', 'Expected athlete role');
        function history(slot, owner = id) {
            const plan = slot ? 'naziv,stavke_plana(id,redni_broj,vjezbe(naziv))' : 'naziv';
            const fields = slot ? 'sportas_id,stavka_plana_id,serije,ponavljanja,opterecenje_kg,rpe' : 'sportas_id';
            return get('/rest/v1/termini_treninga', {
                select: `id,naziv,pocetak,planovi_treninga(${plan}),${fk}(${fields})`,
                ...(slot ? { id: 'eq.' + slot } : {}), pocetak: 'lte.' + now,
                'rezultati_vjezbi.sportas_id': 'eq.' + owner, order: 'pocetak.desc,id.asc'
            });
        }
        return { id, get, history };
    }

    const identities = ['A', 'B'].map(identity);
    assert.notEqual(identities[0].id, identities[1].id, 'Two different accounts required');
    const [a, b] = await Promise.all(identities.map(athlete));
    const sharedResults = [];
    for (const user of [a, b]) {
        const other = user === a ? b : a;
        const expected = user === a ? [shared, onlyA] : [shared];
        const assigned = await user.get('/rest/v1/termini_treninga', {
            select: 'id,pocetak,sudionici_treninga!inner(sportas_id)', id: scope,
            'sudionici_treninga.sportas_id': 'eq.' + user.id
        });
        const dates = new Map(assigned.map(row => [row.id, Date.parse(row.pocetak)]));
        assert.ok(assigned.length === 4 && slots.every(slot => dates.has(slot)) &&
            dates.get(onlyA) < dates.get(shared) && dates.get(shared) < Date.parse(now) &&
            dates.get(empty) < Date.parse(now) && dates.get(future) > Date.parse(now),
            'Check assignments and dates of all four slots');

        // Deliberately omit the client owner filter to test the effective SELECT policies.
        const direct = await user.get('/rest/v1/rezultati_vjezbi', {
            select: 'sportas_id,termin_id,stavka_plana_id,serije,ponavljanja,opterecenje_kg,rpe', termin_id: scope
        });
        assert.ok(direct.every(row => row.sportas_id === user.id), 'RLS exposed foreign results');
        assert.deepEqual(new Set(direct.map(row => row.termin_id)), new Set([...expected, future]),
            'Missing or unexpected fixture results');
        assert.ok(direct.every(row => uuid.test(row.stavka_plana_id) &&
            metrics.some(key => Number.isFinite(row[key]))), 'Invalid result fixture');
        sharedResults.push(direct.filter(row => row.termin_id === shared));
        const foreign = await user.get('/rest/v1/rezultati_vjezbi', {
            select: 'sportas_id', termin_id: scope, sportas_id: 'eq.' + other.id
        });
        assert.equal(foreign.length, 0, 'Foreign results visible by explicit owner filter');
        assert.equal((await user.history(shared, other.id)).length, 0, 'Foreign embedded results visible');

        const history = await user.history();
        assert.deepEqual(history.filter(row => slots.includes(row.id)).map(row => row.id),
            expected, 'Unexpected history membership or order');
        for (const row of history) {
            assert.ok(Date.parse(row.pocetak) <= Date.parse(now) && row.rezultati_vjezbi.length &&
                row.rezultati_vjezbi.every(r => r.sportas_id === user.id), 'Unexpected history row');
        }
        for (const slot of [future, empty, ...(user === b ? [onlyA] : [])]) {
            assert.equal((await user.history(slot)).length, 0, 'Ineligible details visible');
        }
        for (const slot of expected) {
            const rows = await user.history(slot);
            assert.ok(rows.length === 1 && rows[0].id === slot, 'Expected one detail row');
            const items = rows[0].planovi_treninga?.stavke_plana;
            assert.ok(items?.length && items.every(i => i.vjezbe?.naziv && Number.isInteger(i.redni_broj)),
                'Plan, plan items or exercises unavailable');
            const ids = new Set(items.map(item => item.id));
            assert.equal(ids.size, items.length);
            const results = rows[0].rezultati_vjezbi;
            const own = direct.filter(r => r.termin_id === slot);
            assert.equal(results.length, own.length);
            assert.equal(new Set(results.map(r => r.stavka_plana_id)).size, own.length);
            for (const result of results) {
                const match = own.find(r => r.stavka_plana_id === result.stavka_plana_id);
                assert.ok(ids.has(result.stavka_plana_id) && match && result.sportas_id === user.id &&
                    metrics.every(k => result[k] === match[k]),
                    'Incorrect plan item or saved values');
            }
        }
    }
    const [first, second] = sharedResults;
    assert.ok(first.some(x => second.some(y => x.stavka_plana_id === y.stavka_plana_id &&
        metrics.some(k => x[k] !== y[k]))), 'Need different results on the same shared plan item');
    console.log('PASS: both athletes, history, details, exclusions and SELECT isolation');
}

await run().catch(error => {
    // Never log headers, response bodies, URLs or token values.
    console.error(error.code === 'ERR_ASSERTION' ? error.message.split('\n')[0] : 'Request or configuration failed');
    process.exitCode = 1;
});
