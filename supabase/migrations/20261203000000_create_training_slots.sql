-- SCRUM-185: termini treninga za postojece momcadi.
-- Povijesna pocetna migracija od 3. 12. 2026., nije puna aktualna shema.
-- Naziv, plan_id i kasnija RLS pravila dodani su kroz SCRUM-207.
-- Aktualnu shemu i nacin rada s bazom opisuje supabase/README.md.
begin;

create table public.termini_treninga (
  id         uuid primary key default gen_random_uuid(),
  momcad_id  uuid not null references public.momcadi(id) on delete cascade,
  pocetak    timestamptz not null,
  created_at timestamptz not null default now()
);

create index termini_treninga_momcad_pocetak_idx
  on public.termini_treninga (momcad_id, pocetak);

alter table public.termini_treninga enable row level security;

revoke all on public.termini_treninga from public, anon, authenticated;
grant select, insert on public.termini_treninga to authenticated;

create policy "Trener vidi termine svoje momcadi"
  on public.termini_treninga for select
  to authenticated
  using (
    exists (
      select 1
      from public.momcadi m
      join public.korisnici k on k.id = m.trener_id
      where m.id = termini_treninga.momcad_id
        and m.trener_id = (select auth.uid())
        and k.uloga = 'Trener'
    )
  );

create policy "Trener kreira termin svoje momcadi"
  on public.termini_treninga for insert
  to authenticated
  with check (
    pocetak > now()
    and exists (
      select 1
      from public.momcadi m
      join public.korisnici k on k.id = m.trener_id
      where m.id = termini_treninga.momcad_id
        and m.trener_id = (select auth.uid())
        and k.uloga = 'Trener'
    )
  );

commit;
