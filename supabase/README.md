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

Primjena migracije i rad aplikacije potvrđeni su ručno 3. 12. 2026.
Naknadna provjera zajedničkog API-ja potvrdila je da tablica
`termini_treninga` postoji i odbija anonimno čitanje: HTTP 401 s PostgreSQL
kodom `42501` (nedovoljne ovlasti). Provjera nije čitala niti upisivala termine.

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

Pri implementaciji SCRUM-185 (3. 12. 2026.) prošli su izgradnja, lint i svih 132
tadašnjih jediničnih testova. Migracija je provjerena na zasebnom PostgreSQL-u 18 s dokumentiranim
tablicama i RLS pravilima za korisnike i momčadi. Prošla je 21 provjera unosa,
ovlasti, obaveznih podataka, vremenskih zona i trajnosti nakon ponovnog
pokretanja baze.

## SCRUM-187: testovi Supabase povezivanja

`SupabaseTrainingDataSourceTest` koristi pravi Supabase klijent i
[Ktor MockEngine](https://ktor.io/docs/client-testing.html) za simulirane HTTP
odgovore. Testovi imaju zasebnu sesiju u memoriji i testnu adresu; ne koriste
ključeve iz `local.properties` niti mijenjaju zajedničku bazu.

Sedam testova provjerava:

- slanje odabrane momčadi, identifikatora i UTC vremena uz prijavu
- filtriranje budućih termina po momčadi i pretvaranje vremenskog pomaka
- prevođenje odgovora 401, 403, 404 i 500 u pogreške aplikacije
- ponovni pokušaj spremanja s istom momčadi i vremenom
- prijavu prekida veze bez lažnog uspjeha ili praznog rasporeda
- odbijanje zahtjeva kad Supabase sesija nedostaje ili pripada drugom korisniku
- prijavu neispravnog datuma iz API-ja

Poslužiteljska pravila pristupa zasebno su provjerena u prethodno navedenoj
lokalnoj PostgreSQL bazi. Simulirani HTTP odgovori ne provjeravaju stvarne RLS
politike zajedničkog projekta.

Završna provjera SCRUM-187, 3. 12. 2026.:

- 139 jediničnih testova prolazi, uključujući sedam novih API testova
- 37 Android testova cijele aplikacije prolazi na emulatoru Pixel 8 (Android 16)
- izgradnja i lint prolaze

Android testovi također koriste izolirane korisnike i podatke. Pokrivaju odabir
momčadi, obrazac, prikaz i filtriranje rasporeda, povratak kroz ekrane i odjavu
tijekom zahtjeva, uz postojeće scenarije prijave i pregleda članova.

Ponovno pokretanje provjera:

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:assembleDebugAndroidTest
# Uz pokrenut emulator:
.\gradlew.bat :app:connectedDebugAndroidTest
```
