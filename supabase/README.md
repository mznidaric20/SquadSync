# Supabase: termini, planovi i prisutnost

## SCRUM-93: spremanje evidencije prisutnosti

Prije korištenja spremanja u zajedničkom projektu treba u Supabase SQL Editoru
pokrenuti [`migrations/20261210000000_save_training_attendance.sql`](migrations/20261210000000_save_training_attendance.sql).
Aplikacija ne primjenjuje migracije automatski. Skripta dodaje samo funkciju
`spremi_prisutnost`; koristi postojeće tablice, stupce i RLS pravila.

Stupci `sudionici_treninga` i njezina pravila provjereni su prema rezultatu
upita zajedničke baze koji je korisnik dostavio 10. 12. 2026. Prisutnost je
nullable boolean `prisutan`: `true` znači prisutan, `false` odsutan, a `NULL`
ostaje neoznačeno. Tablica ima jedinstveni par `(termin_id, sportas_id)`, koji
već koristi postojeća funkcija `dodijeli_trening`.

Funkcija provjerava prijavu i ulogu trenera, pripadnost termina momčadi te
potpun i jednoznačan popis aktualnih članova. Jedan poziv sprema sve oznake
ili poništava cijeli unos. Ponovni pokušaj ažurira isti par termina i sportaša;
ne briše sudionike, njihove ID-eve, bilješke, trajanje, rezultate ili mjerenja.
Spremanja istog termina serijaliziraju se zaključavanjem termina. Ako dva
uređaja spreme različite oznake, zadnje uspješno spremanje vrijedi za cijeli popis.

Funkcija radi kao `SECURITY INVOKER`, s praznim `search_path`, i dostupna je
samo ulozi `authenticated`. Postojeći RLS ostaje odgovoran za ovlasti nad
retcima. Sportaš može čitati svoje sudjelovanje i ne može spremati prisutnost.
Pravila su opisana na [Pravilima baze](https://student-team-codenova.atlassian.net/wiki/spaces/CodeNova/pages/10977307).

Na ekranu **Raspored treninga → Evidencija prisutnosti** označi sve članove i
odaberi **Spremi evidenciju**. Uspjeh se prikazuje tek nakon odgovora baze.
Ponovni ulazak čita spremljene oznake; njihov pregled ne upozorava na
nespremljene promjene. Pogreška veze čuva nacrt za ponovni pokušaj. Tijekom
spremanja onemogućeni su izmjene, izlazak i ponovljeno slanje. Povratak iz
pozadine ponovno provjerava ovlasti, a lokalne izmjene spaja sa svježim
vrijednostima neizmijenjenih članova. Ako se članstvo promijeni, evidencija se
može osvježiti prije novog pokušaja.

**Uključi prošle treninge** omogućuje ponovno otvaranje evidencije nakon
termina. Zadani raspored i dalje prikazuje buduće termine. Bez Supabase
konfiguracije spremanje ostaje nedostupno; aplikacija ne prikazuje lažni uspjeh.

SQL je provjeren na zasebnom PostgreSQL-u 18 s dostavljenim stupcima i RLS
pravilima: 8 provjera unosa, izmjene, ovlasti, ponovnog slanja i poništavanja
djelomičnog unosa te dodatna provjera trajnosti nakon ponovnog pokretanja baze.
To ne potvrđuje da je migracija primijenjena u zajedničkom projektu.

Ponovna lokalna SQL provjera zahtijeva praznu, izoliranu bazu `attendance_test`:

```powershell
psql -X -h 127.0.0.1 -p 55493 -U attendance_test -d attendance_test -f supabase/tests/attendance.sql
# Nakon ponovnog pokretanja te testne baze:
psql -X -h 127.0.0.1 -p 55493 -U attendance_test -d attendance_test -f supabase/tests/attendance_persistence.sql
```

API testovi koriste pravi Supabase klijent i Ktor MockEngine. Android testovi
koriste stvarne repozitorije s izoliranim izvorom podataka te provjeravaju
spremanje, ponovni pokušaj, ponovno otvaranje i izmjenu. Pregled prošlih
treninga pokrivaju jedinični testovi. Testovi ne upisuju podatke u zajednički Supabase.

Za SCRUM-93 zadržano je 11 novih jediničnih testova, 2 Android testa i 9 SQL
provjera, uključujući trajnost nakon ponovnog pokretanja baze. Ostali testovi
projekta ostaju nepromijenjeni.

## SCRUM-109 – Povijest treninga (SCRUM-105)

Iz korijena projekta pokreni `node supabase/test_scrum_105_history.mjs` (Node.js 20+)
nakon pripreme varijabli ispod. Skripta šalje samo GET zahtjeve na `/rest/v1/`.
Pokreći ga samo na potvrđenom izoliranom Supabase projektu s već pripremljenim
podacima. Skripta ne izvršava migracije i ne stvara korisnike, termine ni rezultate.
PGlite iz SCRUM-84 ne pokriva PostgREST relacije ni aktivna pravila projekta.

Oba testna sportaša moraju biti sudionici sva četiri termina s dostupnim planom
i vježbama. Koristi različite rezultate za isti termin i stavku plana kod A i B.
Potrebna je barem jedna zajednička stavka s različitim vrijednostima.
Oba računa moraju moći čitati vlastiti profil, sudjelovanja i planove.
Odaberi termine koji su unutar prvog odgovora API-ja za povijest.
Skripta, kao i aplikacija, traži popis bez ograničenja na četiri ID-a, a za
usporedbu očekivanog redoslijeda izdvaja testne termine lokalno.

Koristi postojeće sesije testnih sportaša. Skripta ne prijavljuje korisnike niti
osvježava tokene. Učitaj vrijednosti iz upravitelja tajni u okruženje procesa.
Ne spremaj ih u projekt, naredbeni redak, snimke zaslona ili izvještaje.
Nakon testa ukloni varijable ili zatvori privremenu sesiju terminala.

| Varijabla | Vrijednost |
|---|---|
| `SCRUM105_ISOLATED` | `yes` tek nakon provjere izolacije projekta |
| `SCRUM105_URL` | Provjereni korijenski HTTPS URL testnog projekta (HTTP samo za localhost ili 127.0.0.1) |
| `SCRUM105_PUBLISHABLE_KEY` | Ključ s prefiksom `sb_publishable_` iz istog projekta. Administratorski i stari JWT ključevi nisu podržani. |
| `SCRUM105_TOKEN_A`, `SCRUM105_TOKEN_B` | Važeći pristupni JWT-ovi dvaju sportaša bez prefiksa Bearer, s ulogom authenticated i izdavateljem `<korijenski URL>/auth/v1` |
| `SCRUM105_SHARED` | UUID novijeg prošlog termina s rezultatima obaju sportaša |
| `SCRUM105_ONLY_A` | UUID starijeg prošlog termina s rezultatima samo sportaša A |
| `SCRUM105_EMPTY` | UUID prošlog termina bez rezultata |
| `SCRUM105_FUTURE` | UUID budućeg termina s rezultatima obaju sportaša |

UUID-ove zapiši malim slovima. Potvrda izolacije je ručna. Provjeri projekt
prije postavljanja varijable ISOLATED. Lokalno čitanje JWT polja služi za
provjeru konfiguracije, dok potpis tokena provjerava poslužitelj.

Očekuje se jedna završna poruka PASS i izlazni kod 0. Kod 1 označava grešku
konfiguracije, zahtjeva ili provjere. Test provjerava redoslijed i
članstvo u povijesti, povezivanje stavki plana s rezultatima te izolaciju u
oba smjera, uključujući izravan dohvat rezultata bez filtra vlasnika.
Provjerava učinak SELECT pravila za testne račune. Ne pregledava katalog SQL
pravila i ne provjerava pisanje. Prazan termin znači da za ta dva sportaša
nema vidljivih rezultata. Podatke ostalih korisnika skripta ne može potvrditi.

## SCRUM-84: izolirani SQL testovi

Iz korijena repozitorija u PowerShellu instaliraj PGlite 0.6.3 u privremenu mapu i pokreni test:

```powershell
$scrum84TestDir = Join-Path $env:TEMP 'squadsync-scrum84-pglite'
npm.cmd install --prefix "$scrum84TestDir" --no-save --no-audit --no-fund @electric-sql/pglite@0.6.3
node supabase/test_scrum_84_results.mjs "$scrum84TestDir/node_modules/@electric-sql/pglite"
```

Test koristi bazu u memoriji i ispisuje `PASS` za svaku skupinu provjera.
Pokriva prekid migracije nad nepraznom tablicom, RLS, atomski upis, ponovljeno
spremanje, dvije stavke iste vježbe i vezu s osobnim rekordima.

## SCRUM-190: spremanje plana treninga

U SQL Editoru projekta jednom treba pokrenuti
[`migrations/20261208000000_save_training_plan.sql`](migrations/20261208000000_save_training_plan.sql).
Skripta dodaje funkciju `spremi_plan_treninga`; ne mijenja postojeće tablice ni RLS pravila.
Za poziv je potrebna prijava trenera i postojeća prava unosa u njegove planove i stavke.

Funkcija zajedno sprema naziv u `planovi_treninga` i vježbe u `stavke_plana`.
Redoslijed se čuva u `redni_broj`, a serije, ponavljanja i opterećenje kopiraju
se u stavke. Kasnija promjena zadane vježbe zato ne mijenja spremljene parametre
plana. Opcionalni `trajanje_min` ostaje `NULL` jer ga obrazac ne unosi.

Ako unos jedne stavke ne uspije, poništava se i unos plana. Ponovni pokušaj
istog nacrta koristi isti UUID; funkcija vraća postojeći zapis samo ako mu se
podudaraju vlasnik, naziv i stavke. Izmjena nacrta dobiva novi UUID.

Stupci i ograničenja provjereni su prema rezultatima upita zajedničke baze
8. 12. 2026. SQL je prošao 18 provjera na izoliranom PostgreSQL-u 18 s tom
shemom i testnim pravilima pristupa, uključujući poništavanje djelomičnog
unosa i istodobne ponovne pokušaje. Plan i njegovi parametri ostali su
spremljeni i nakon ponovnog pokretanja testne baze. To ne potvrđuje RLS pravila zajedničkog
projekta; nakon primjene treba u aplikaciji provjeriti spremanje s prijavom trenera.

API testovi koriste Supabase klijent i Ktor MockEngine. Provjeravaju sadržaj
poziva, parametre, ponovni pokušaj, nevažeću prijavu, ovlasti i mrežne pogreške.

## SCRUM-191: pregled spremljenih planova

`SupabaseTrainingPlanRepository.getPlans()` čita trenerove planove i povezane
stavke jednim upitom. Planove sortira baza po nazivu, a stavke repozitorij po
`redni_broj`. Parametri se čitaju iz `stavke_plana`, a naziv vježbe iz `vjezbe`.
ViewModel prikazuje dobivene podatke bez dodatnog filtriranja i sortiranja.

Izbornik **Moja uloga → Planiranje treninga → Izrada plana treninga** otvara
popis. **Novi plan treninga** otvara obrazac, a **Otvori plan** prikazuje vježbe
i parametre spremljenog plana. Nakon spremanja popis se ponovno dohvaća iz
baze. Novi ulazak u popis također šalje novi upit; rotacija čuva postojeći
prikaz i odabrani plan. Pogreška dohvata ima zaseban prikaz i ponovni pokušaj.

Ručna provjera sa stvarnim Supabaseom:

1. Pokreni aplikaciju i prijavi se kao trener.
2. Otvori navedeni izbornik i odaberi **Novi plan treninga**.
3. Upiši naziv, dodaj postojeće vježbe i odaberi **Spremi plan**.
4. Na popisu otvori spremljeni plan i usporedi redoslijed i parametre.
5. Zatvori i ponovno pokreni aplikaciju te ponovno otvori isti plan.

Automatizirani Android testovi koriste izolirane repozitorije. Provjeravaju
spremanje i ponovni pokušaj, svježi dohvat, povratak kroz ekrane, pogreške,
rotaciju tijekom spremanja i zadržavanje otvorenog plana nakon rotacije.

## SCRUM-193: provjera plana i dodjele treninga

`TrainingPlanAssignmentApiTest` povezuje stvarni `SupabaseTrainingPlanRepository`
sa `SupabaseTrainingAssignmentDataSource` i `DefaultTrainingAssignmentRepository`.
Plan spremljen pozivom `spremi_plan_treninga` mora biti dostupan pri odabiru za
dodjelu. Test zatim šalje njegov ID u `dodijeli_trening` i kroz novi repozitorij
ponovno čita povezani plan i sportaša. HTTP odgovori su simulirani Ktor MockEngineom;
ovaj test ne izvršava SQL funkcije niti provjerava RLS zajedničkog projekta.

`TrainingPlanAssignmentScreenTest` provjerava dva toka kroz aplikaciju:

- Izrada plana s dvije vježbe, odabir tog plana i jednog sportaša u rasporedu,
  spremanje dodjele te ponovno otvaranje dodjele sa sačuvanim odabirom.
- Neuspjela dodjela čuva odabrani plan i sportaša, a ponovni pokušaj sprema iste podatke.

Android test koristi stvarne ekrane, ViewModele i repozitorije za raspored i
dodjelu, uz zajedničke testne izvore podataka u memoriji.

Automatizirana provjera 8. 12. 2026.: prolaze build, lint, svih 233 jedinična
testa (uključujući novi API test) i dva nova Android testa na Pixelu 8 (API 36).
Android provjera bila je usmjerena na novu klasu `TrainingPlanAssignmentScreenTest`;
postojeći Android testovi prethodno su provjereni pri izradi SCRUM-190 i SCRUM-191.

Postojeći testovi dodatno pokrivaju obavezan naziv, barem jednu vježbu,
neispravne parametre, redoslijed i ponavljanje vježbi, nevažeću prijavu,
nedostupan Supabase te očuvanje unosa tijekom rotacije.

Ponovno pokretanje novih testova:

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests hr.foi.squadsync.plans.TrainingPlanAssignmentApiTest
# Uz pokrenut emulator:
.\gradlew.bat :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=hr.foi.squadsync.plans.TrainingPlanAssignmentScreenTest"
```

### Ručna provjera zajedničkog Supabasea

Potrebni su prijava trenera, postojeća vježba, njegova testna momčad s članom
i budući termin bez dodijeljenog plana.

1. Izradi plan **Provjera plana SCRUM-51**, dodaj vježbe i spremi ga.
2. Otvori spremljeni plan i usporedi naziv, redoslijed i parametre.
3. Potpuno zatvori aplikaciju, ponovno je pokreni i otvori isti plan.
4. U rasporedu svoje momčadi uz termin odaberi **Dodijeli trening**.
5. Odaberi novi plan i jednog člana pa spremi dodjelu.
6. Ponovno otvori dodjelu. Plan i član moraju ostati odabrani.

Ručna provjera zajedničkog Supabasea prošla je 8. 12. 2026., prema potvrdi
korisnika: plan se sprema i ponovno otvara nakon zatvaranja aplikacije,
a odabrani plan i član ostaju spremljeni nakon ponovnog otvaranja dodjele.

## Dorade nakon pregleda SCRUM-51

Kod pogrešaka `SESSION_REQUIRED` i `ACCESS_DENIED` pregled planova uklanja
učitani popis i odabrani plan. Zaglavlje zato više ne prikazuje naziv plana
kojem korisnik nema pristup. Obična pogreška veze zadržava podatke prethodnog
dohvata uz poruku pogreške i mogućnost ponovnog pokušaja.

`TrainingPlanUiState.canSave` dopušta spremanje tek nakon uspješnog dohvata
vježbi. Isto pravilo koriste gumb i ViewModel. Neuspjeli ponovni dohvat čuva
naziv i odabrane vježbe u nacrtu, a spremanje se omogućuje kad ponovni pokušaj
uspije.

Jedinični testovi provjeravaju brisanje podataka za obje pogreške pristupa,
ponašanje kod pogreške veze i spremanje nakon uspješnog ponovnog dohvata.
Android testovi provjeravaju da stari naziv nestaje sa zaslona te da je gumb
za spremanje onemogućen do uspješnog ponovnog pokušaja.
Tok spremanja provjerava povratak gumbima aplikacije. Sistemski Back provjerava
se zasebno nad već spremljenim planom, bez prethodnog unosa teksta.

Pri spajanju aktualnog `dev` zadržani su planovi treninga, privole i pregled
dodijeljenih treninga za sportaše. Testni ekrani planova dobili su i obavezni
repozitorij privola koji je dodan na `dev` grani.

## Aktualna baza

Tablica `termini_treninga` proširena je u sklopu SCRUM-207. Aktualno stanje
provjerava se u Supabaseu, a model i pravila opisani su na Confluenceu:

- [ERA model](https://student-team-codenova.atlassian.net/wiki/spaces/CodeNova/pages/10715165)
- [Pravila baze](https://student-team-codenova.atlassian.net/wiki/spaces/CodeNova/pages/10977307)

Uz `id`, `momcad_id`, `pocetak` i `created_at`, tablica sada ima `naziv` i
`plan_id`. Provjera sheme 7. 12. 2026. potvrdila je da oba nova stupca dopuštaju
`NULL` i nemaju zadanu vrijednost. Aplikacija ih zato može izostaviti pri unosu.
Naziv i povezivanje plana nisu dio obrasca iz SCRUM-67.

Upit za provjeru stupaca u SQL Editoru:

```sql
select column_name, is_nullable, column_default
from information_schema.columns
where table_schema = 'public'
  and table_name = 'termini_treninga'
order by ordinal_position;
```

Prema aktualnim pravilima trener kreira i pregledava termine svoje momčadi te
ih može mijenjati i povezati sa svojim planom. Sportaš vidi samo termine na
koje je dodijeljen. Neprijavljeni korisnik nema pristup.

## Početna migracija iz SCRUM-185

`migrations/20261203000000_create_training_slots.sql` čuva početnu verziju od
3. 12. 2026. Ona nije potpuna aktualna shema: ne sadrži kasnije dodane stupce
ni pravila za sportaša i izmjenu termina. Ne pokreće se ponovno nad postojećom
bazom i aplikacija je ne izvršava automatski.

SQL datoteka ostaje povijesni zapis; za postavljanje nove baze potrebna je i
aktualna shema s promjenama iz SCRUM-207. Ova dorada ne mijenja zajedničku bazu.

## Spremanje iz aplikacije

`SupabaseTrainingDataSource` upisuje ID termina, `momcad_id` i `pocetak`.
`pocetak` je `timestamptz`; aplikacija šalje UTC zapis iz modela `Training`.
Dohvat izričito čita samo `id`, `momcad_id` i `pocetak`, pa dodatni stupci ne
mijenjaju model koji koristi ekran. Podaci se pri ponovnom otvaranju rasporeda
ponovno dohvaćaju iz baze.

`AppContainer` povezuje taj izvor s postojećim `DefaultTrainingRepository`,
koji provjerava prijavu, ulogu, vlasništvo momčadi i valjanost vremena.
Repozitorij jamči buduće termine odabrane momčadi poredane po početku. SQL
sužava i sortira dohvat prije prijenosa podataka. ViewModel prikazuje rezultat
repozitorija; na ekranu ostaje samo filter prema datumu koji korisnik odabere.

`trainingRepository` je bez Supabase konfiguracije `null`: lokalni način rada
namjerno nema pohranu termina i prikazuje poruku da spremanje nije dostupno.
Lokalna pohrana, izmjena termina i prikaz za sportaša nisu dodani u SCRUM-67.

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

API testovi provjeravaju:

- slanje odabrane momčadi, identifikatora i UTC vremena uz prijavu
- filtriranje budućih termina po momčadi i pretvaranje vremenskog pomaka
- prevođenje odgovora 401, 403, 404 i 500 u pogreške aplikacije
- ponovni pokušaj spremanja s istom momčadi i vremenom
- prijavu prekida veze bez lažnog uspjeha ili praznog rasporeda
- odbijanje zahtjeva kad Supabase sesija nedostaje ili pripada drugom korisniku
- prijavu neispravnog datuma iz API-ja
- čitanje termina kada API odgovor sadrži i opcionalne stupce `naziv` i `plan_id`

RLS pravila početne verzije zasebno su provjerena u prethodno navedenoj lokalnoj
PostgreSQL bazi. Ta provjera ne obuhvaća kasnije promjene iz SCRUM-207.
Simulirani HTTP odgovori također ne provjeravaju stvarne RLS politike zajedničkog
projekta.

Završna provjera SCRUM-187, 3. 12. 2026.:

- 139 jediničnih testova prolazi, uključujući sedam novih API testova
- 37 Android testova cijele aplikacije prolazi na emulatoru Pixel 8 (Android 16)
- izgradnja i lint prolaze

Android testovi također koriste izolirane korisnike i podatke. Pokrivaju odabir
momčadi, obrazac, prikaz i filtriranje rasporeda, povratak kroz ekrane i odjavu
tijekom zahtjeva, uz postojeće scenarije prijave i pregleda članova.

## Dorade nakon pregleda PR-a, 7. 12. 2026.

ViewModel više ne ponavlja filtriranje i sortiranje repozitorija. Poruke
pogrešaka nalaze se u `strings.xml`, a UI stanje čuva njihov resursni ID.

Dodani su API test za opcionalne stupce i dva Android testa ponovnog stvaranja
Activityja. Oni potvrđuju da odabrani datum i vrijeme ostaju sačuvani te da se
spremanje u tijeku ne otkazuje niti šalje ponovno. Testovi koriste
`ActivityScenario.recreate()` i izolirani repozitorij.

Prolazi svih 140 jediničnih i 39 Android testova na Pixelu 8 (Android 16),
uz uspješnu izgradnju i lint. Kompatibilnost novih stupaca provjerena je prema
stvarnom rezultatu upita sheme i simuliranim API odgovorima; testovi ne
upisuju termine u zajedničku bazu.

Ponovno pokretanje provjera:

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:assembleDebugAndroidTest
# Uz pokrenut emulator:
.\gradlew.bat :app:connectedDebugAndroidTest
```
