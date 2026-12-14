
# SquadSync

**SquadSync** je mobilna aplikacija za **trenere i sportaše** koja olakšava organizaciju momčadi, planiranje treninga i praćenje sportskih aktivnosti.

Treneri na jednom mjestu mogu upravljati momčadima, kreirati vježbe i planove treninga, dodjeljivati treninge te pratiti aktivnosti sportaša. Sportaši mogu pregledavati dodijeljene treninge, evidentirati rezultate vježbi i pratiti aktivnosti putem Wear OS aplikacije.

Projekt razvija tim **CodeNova** u sklopu kolegija **Analiza i razvoj programa (AIR)** na Fakultetu organizacije i informatike (FOI).

## Trenutačno stanje

Implementirane su sljedeće funkcionalnosti:

- Registracija i prijava korisnika
- Odabir uloge trenera ili sportaša
- Upravljanje korisničkim profilom
- Kreiranje i upravljanje momčadima
- Pridruživanje momčadi putem pristupnog koda
- Kreiranje vježbi i planova treninga
- Zakazivanje i dodjela treninga sportašima
- Pregled dodijeljenih treninga
- Evidencija prisutnosti
- Unos i spremanje rezultata vježbi
- Prikaz rasporeda u obliku popisa i kalendara
- Simulacija mjerenja putem Wear OS aplikacije

### Načini rada aplikacije

Aplikacija podržava dva načina rada:

- **Lokalni način rada** – omogućuje isprobavanje prijave, registracije, korisničkog profila i osnovnih funkcionalnosti bez povezivanja sa Supabaseom.
- **Supabase način rada** – omogućuje korištenje funkcionalnosti koje zahtijevaju pristup bazi podataka, uključujući upravljanje momčadima, planiranje treninga i evidenciju rezultata.

Za potpuno testiranje funkcionalnosti aplikacije potrebno je konfigurirati Supabase prema uputama u nastavku.

### Lokalni testni računi

Za isprobavanje lokalne prijave dostupni su sljedeći testni računi:

| Uloga | E-pošta | Lozinka |
| --- | --- | --- |
| Sportaš | `sportas@squadsync.hr` | `Sportas123!` |
| Trener | `trener@squadsync.hr` | `Trener123!` |

Početna lista definirana je u `data/local/DemoAccounts.kt`. Testni računi automatski se dodaju ako njihova e-pošta još ne postoji, bez prepisivanja registriranih korisnika.

Navedeni testni računi namijenjeni su lokalnom načinu rada. Za korištenje Supabasea potrebno je registrirati korisničke račune.

## Arhitektura aplikacije

Kod je organiziran prema MVVM arhitekturi uz razdvajanje na slojeve (`ui`, `domain`, `data`) i ručno povezivanje ovisnosti (`di`).

Aplikacija koristi modularni pristup razvoju, uz primjenu SOLID principa. Prikaz rasporeda treninga u obliku popisa i kalendara primjer je modularne funkcionalnosti.

Dodatna dokumentacija:

- [Autentifikacija](docs/AUTHENTICATION.md)
- [Upravljanje momčadima](docs/TEAMS.md)
- [Postavljanje razvojne okoline](docs/SETUP.md)

## Tehnologije

- **Android Studio** – razvoj aplikacije
- **Kotlin 2.4.21** – programski jezik
- **Jetpack Compose** – izrada korisničkog sučelja
- **Android Gradle Plugin 9.5.1** i **Gradle 9.6.0** – izgradnja projekta
- **Android SDK 37** – verzija za izgradnju aplikacije
- **JDK 25** – verzija zadana za Gradle
- **Supabase** – autentifikacija korisnika i pohrana podataka u PostgreSQL bazi
- **Wear OS** – aplikacija za pametne satove
- **Android Health Services** – rad s podacima o sportskim aktivnostima
- **Git i GitHub** – zajednički rad na kodu
- **Jira** – upravljanje projektnim zadacima
- **Confluence** – projektna dokumentacija

Aplikacija podržava Android uređaje od **API-ja 28** nadalje.

## Pokretanje aplikacije

### 1. Instalacija potrebnih alata

Instaliraj:

- [Android Studio](https://developer.android.com/studio)
- [Git](https://git-scm.com/downloads)

U Android Studiju potrebno je instalirati **Android SDK 37** i **Android Emulator**.

### 2. Preuzimanje projekta

Preuzmi projekt naredbama:

```bash
git clone https://github.com/mznidaric20/SquadSync.git
cd SquadSync
```

### 3. Otvaranje projekta

U Android Studiju odaberi **Open** i otvori mapu **SquadSync**.

### 4. Konfiguracija Supabasea

Za potpuno testiranje aplikacije potrebno je u datoteku `local.properties`, koja se nalazi u glavnoj mapi projekta, dodati sljedeće postavke:

```properties
SUPABASE_URL=<Project URL>
SUPABASE_KEY=<Publishable key>
```

Stvarne vrijednosti potrebne za povezivanje dostupne su u blueprint dokumentu za drugu provjeru projekta.

Postojeće postavke u datoteci `local.properties`, uključujući putanju do Android SDK-a, potrebno je zadržati.

Aplikacija koristi javni (publishable) ključ Supabase projekta. Pristup podacima kontrolira se putem RLS (Row Level Security) pravila u bazi podataka.

Datoteku `local.properties` nemoj dodavati u Git repozitorij.

**Napomena:** Bez konfiguracije Supabasea aplikacija koristi lokalni način rada s ograničenim funkcionalnostima.

### 5. Gradle Sync

Nakon konfiguracije Supabasea u Android Studiju odaberi:

**File > Sync Project with Gradle Files**

Pričekaj da se završi sinkronizacija projekta.

### 6. Pokretanje aplikacije

1. Pokreni Android emulator s API-jem 28 ili novijim.
2. Odaberi konfiguraciju **app**.
3. Klikni **Run**.

Pri prvom pokretanju prikazuje se ekran za prijavu.

Ako je konfiguriran Supabase, potrebno je registrirati račun s ulogom **Trener** i račun s ulogom **Sportaš** za isprobavanje funkcionalnosti aplikacije.

U lokalnom načinu rada moguće je koristiti prethodno navedene testne račune.

Detaljnije upute nalaze se u datoteci [docs/SETUP.md](docs/SETUP.md).

## Testiranje funkcionalnosti

Za isprobavanje osnovnih funkcionalnosti aplikacije preporučuje se sljedeći scenarij:

1. Registrirati račun trenera i račun sportaša.
2. Prijaviti se kao trener.
3. Kreirati momčad.
4. Pridružiti sportaša momčadi putem pristupnog koda.
5. Kreirati vježbe i plan treninga.
6. Zakazati i dodijeliti trening.
7. Prijaviti se kao sportaš.
8. Pregledati dodijeljeni trening.
9. Evidentirati i spremiti rezultate vježbi.
10. Ponovno otvoriti trening i provjeriti jesu li rezultati spremljeni.

Za testiranje koristiti izmišljene podatke.

## Pokretanje jediničnih testova

Za pokretanje jediničnih testova i provjeru core modula na Windowsu:

```powershell
.\gradlew.bat :core:build :app:testDebugUnitTest :wear:testDebugUnitTest
```

Na Linuxu i macOS-u:

```bash
./gradlew :core:build :app:testDebugUnitTest :wear:testDebugUnitTest
```

## Projektni resursi

- [GitHub](https://github.com/mznidaric20/SquadSync)
- [Jira](https://student-team-codenova.atlassian.net/jira/software/projects/SCRUM/boards/1)
- [Confluence](https://student-team-codenova.atlassian.net/wiki/spaces/CodeNova/overview)

## Članovi tima

- **Filip Drvoderić**
- **Maksim Kos**
- **Roberto Šandro**
- **Matija Žnidarić**
