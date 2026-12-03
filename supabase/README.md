# Supabase: termini treninga (SCRUM-185)

Skripta `migrations/20261203000000_create_training_slots.sql` dodaje tablicu
`termini_treninga`. Koristi postojeće tablice
[Momčadi](https://student-team-codenova.atlassian.net/wiki/spaces/CodeNova/pages/7897128)
i [Korisnici](https://student-team-codenova.atlassian.net/wiki/spaces/CodeNova/pages/7798813).

## Primjena na zajedničku bazu

Prije pokretanja u Supabase SQL Editoru provjeri postojeće stupce:

```sql
select table_name, column_name, udt_name
from information_schema.columns
where table_schema = 'public'
  and table_name in ('momcadi', 'korisnici', 'termini_treninga')
order by table_name, ordinal_position;
```

Ako tablica za termine već postoji, prvo usporedi njezinu namjenu i stupce.
Skripta ne prepisuje postojeću tablicu istog naziva. Za novu tablicu pokreni
cijelu migracijsku datoteku u SQL Editoru.

Primjena na zajedničku bazu još nije potvrđena. Provjera API-ja 3. 12. 2026.
potvrdila je dostupnost stupaca `momcadi.id`, `momcadi.trener_id`, `korisnici.id`
i `korisnici.uloga`. Za `termini_treninga` API je vratio `PGRST205` (tablica
nije pronađena u API shemi). Javni ključ aplikacije radi; za primjenu SQL-a
potreban je pristup projektnom SQL Editoru.

## Spremanje iz aplikacije

`SupabaseTrainingDataSource` upisuje ID termina, `momcad_id` i `pocetak`.
`pocetak` je `timestamptz`; aplikacija šalje UTC zapis iz modela `Training`.
Dohvat filtrira buduće termine odabrane momčadi i sortira ih po početku.
Podaci se pri ponovnom otvaranju rasporeda ponovno dohvaćaju iz baze.

`AppContainer` povezuje taj izvor s postojećim `DefaultTrainingRepository`,
koji provjerava prijavu, ulogu, vlasništvo momčadi i valjanost vremena.
SQL koristi [RLS pravila](https://supabase.com/docs/guides/database/postgres/row-level-security)
za čitanje i unos samo treneru vlastite momčadi. Novi termin mora biti u budućnosti.
Izmjena i brisanje termina nisu dio SCRUM-185.

## Provjera implementacije

Provjera 3. 12. 2026.: izgradnja, lint i svih 132 postojećih jediničnih testova
prolaze. Migracija je provjerena na zasebnom PostgreSQL-u 18 s dokumentiranim
tablicama i RLS pravilima za korisnike i momčadi. Prošla je 21 provjera unosa,
ovlasti, obaveznih podataka, vremenskih zona i trajnosti nakon ponovnog
pokretanja baze. Stvarno spremanje kroz aplikaciju treba potvrditi nakon
primjene migracije na zajedničkom Supabase projektu.
