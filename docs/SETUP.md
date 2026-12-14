
# SquadSync – postavljanje razvojne okoline

Ovaj dokument sadrži upute za preuzimanje projekta SquadSync, postavljanje razvojne okoline, povezivanje sa Supabase bazom podataka te pokretanje Android i Wear OS aplikacije.

## 1. Potrebni programi

Instaliraj sljedeće programe:

- **Android Studio:** [službena stranica za preuzimanje](https://developer.android.com/studio)
- **Git:** [službena stranica za preuzimanje](https://git-scm.com/downloads)

Kroz Android Studio potrebno je instalirati **Android SDK 37** i **Android Emulator**.

Projekt koristi sljedeće verzije:

- **Gradle:** 9.6.0
- **Android Gradle Plugin:** 9.5.1
- **Kotlin:** 2.4.21
- **Jetpack Compose BOM:** 2026.02.01
- **Gradle Daemon JDK:** 25
- **Android SDK za izgradnju:** 37
- **Minimalni Android API:** 28
- **Minimalni Wear OS API:** 30

Gradle nije potrebno posebno instalirati jer projekt sadrži Gradle Wrapper.

Za prvo preuzimanje potrebnih alata i ovisnosti potrebna je internetska veza.

## 2. Preuzimanje projekta

Otvori terminal u mapi u koju želiš spremiti projekt i pokreni:

```bash
git clone https://github.com/mznidaric20/SquadSync.git
cd SquadSync
```

Projekt za drugu provjeru nalazi se na grani `main`.

## 3. Otvaranje projekta u Android Studiju

1. Pokreni **Android Studio**.
2. Klikni **Open**.
3. Odaberi mapu **SquadSync**.
4. Pričekaj da završi početni Gradle Sync.
5. Ako Android Studio traži dodatne SDK komponente, instaliraj ih.

Ako nedostaje Android SDK 37, otvori **Tools > SDK Manager**, pronađi Android API 37 i instaliraj ga.

## 4. Konfiguracija Supabasea

Aplikacija podržava dva načina rada:

- **Lokalni način rada** – omogućuje prijavu, registraciju i isprobavanje osnovnih funkcionalnosti bez povezivanja sa Supabaseom.
- **Supabase način rada** – omogućuje korištenje funkcionalnosti koje zahtijevaju pristup bazi podataka, uključujući upravljanje momčadima, planiranje treninga i evidenciju rezultata.

Za potpuno testiranje funkcionalnosti aplikacije potrebno je konfigurirati Supabase.

### 4.1. Postavljanje datoteke local.properties

U glavnoj mapi projekta pronađi datoteku `local.properties`.

Android Studio obično automatski kreira ovu datoteku s putanjom do Android SDK-a.

Na kraj datoteke dodaj:

```properties
SUPABASE_URL=<Project URL>
SUPABASE_KEY=<Publishable key>
```

Stvarne vrijednosti dostupne su u blueprint dokumentu za drugu provjeru projekta.

Postojeće postavke, uključujući `sdk.dir`, potrebno je zadržati.

### 4.2. Sinkronizacija projekta

Nakon unosa podataka odaberi:

**File > Sync Project with Gradle Files**

Pričekaj da završi sinkronizacija projekta.

### 4.3. Sigurnost

Aplikacija koristi javni (publishable) ključ Supabase projekta.

Pristup podacima kontrolira se putem RLS (Row Level Security) pravila i pristupnih ovlasti u bazi podataka.

- Koristi isključivo javni (publishable) ili odgovarajući anon ključ.
- Nemoj koristiti `service_role` ili secret ključ.
- Nemoj dodavati datoteku `local.properties` u Git repozitorij.
- Za testiranje koristi izmišljene podatke i zasebne testne korisničke račune.

Bez konfiguracije Supabasea aplikacija koristi lokalni način rada s ograničenim funkcionalnostima.

## 5. Provjera JDK-a

U datoteci `gradle/gradle-daemon-jvm.properties` projekt ima zadanu verziju **JDK 25** za Gradle Daemon.

Za provjeru u Android Studiju otvori:

**File > Settings > Build, Execution, Deployment > Build Tools > Gradle**

Na macOS-u postavke se nalaze pod **Android Studio > Settings**.

Verziju možeš dodatno provjeriti iz terminala u glavnoj mapi projekta.

**Windows:**

```powershell
.\gradlew.bat --version
```

**Linux i macOS:**

```bash
./gradlew --version
```

Provjeri koristi li projekt Gradle 9.6.0 i je li za Gradle Daemon zadana verzija JDK 25.

Ako projekt ne može pronaći odgovarajući JDK, Gradle ga može automatski preuzeti ako je to omogućeno i postoji internetska veza.

## 6. Postavljanje Android emulatora

1. Otvori **Tools > Device Manager**.
2. Klikni **Create Device**.
3. Odaberi mobilni uređaj, primjerice Google Pixel.
4. Odaberi Android sistemsku sliku s API-jem 28 ili novijim.
5. Ako sistemska slika nije instalirana, preuzmi je.
6. Dovrši postavljanje i pokreni emulator.

**Napomena:** Za izgradnju projekta potreban je Android SDK 37, ali emulator ne mora koristiti API 37. Dovoljna je kompatibilna verzija od API-ja 28 nadalje.

## 7. Pokretanje Android aplikacije

1. U Android Studiju odaberi konfiguraciju **app**.
2. Odaberi pokrenuti Android emulator.
3. Klikni **Run**.
4. Pričekaj da se aplikacija instalira i otvori.

Ako se prikaže ekran za prijavu, aplikacija je uspješno pokrenuta.

### 7.1. Prijava uz Supabase

Ako je Supabase konfiguriran, potrebno je registrirati korisničke račune za isprobavanje aplikacije.

Preporučuje se registrirati:

- Jedan račun s ulogom **Trener**.
- Jedan račun s ulogom **Sportaš**.

Nakon registracije prijavi se odgovarajućim računom i isprobaj dostupne funkcionalnosti.

### 7.2. Lokalna prijava

Ako Supabase nije konfiguriran, moguće je koristiti sljedeće lokalne testne račune:

| Uloga | E-pošta | Lozinka |
| --- | --- | --- |
| Sportaš | `sportas@squadsync.hr` | `Sportas123!` |
| Trener | `trener@squadsync.hr` | `Trener123!` |

Moguće je i registrirati novi lokalni račun.

Navedeni testni računi namijenjeni su lokalnom načinu rada i nisu automatski dostupni u Supabase bazi.

## 8. Testiranje funkcionalnosti aplikacije

Za isprobavanje funkcionalnosti uz konfiguriran Supabase preporučuje se sljedeći scenarij.

### 8.1. Trener

1. Registriraj račun s ulogom trenera.
2. Prijavi se u aplikaciju.
3. Kreiraj novu momčad.
4. Pronađi pristupni kod momčadi.

### 8.2. Sportaš

1. Registriraj račun s ulogom sportaša.
2. Prijavi se u aplikaciju.
3. Pridruži se momčadi pomoću pristupnog koda.

### 8.3. Planiranje i dodjela treninga

1. Ponovno se prijavi kao trener.
2. Kreiraj vježbe.
3. Kreiraj plan treninga i dodaj vježbe.
4. Zakazuj termin treninga i dodijeli plan.
5. Dodijeli trening sportašu.

### 8.4. Evidencija rezultata treninga

1. Prijavi se kao sportaš.
2. Otvori dodijeljene treninge.
3. Odaberi trening.
4. Otvori evidenciju vježbi.
5. Unesi broj serija, ponavljanja, opterećenje i RPE.
6. Spremi rezultate.
7. Zatvori i ponovno otvori trening.
8. Provjeri jesu li uneseni rezultati ostali spremljeni.

Za sve navedene provjere koristi izmišljene podatke.

## 9. Postavljanje Wear OS emulatora

1. Otvori **Tools > Device Manager**.
2. Klikni **Create Device**.
3. Odaberi kategoriju **Wear OS**.
4. Odaberi model pametnog sata.
5. Odaberi kompatibilnu Wear OS sistemsku sliku s API-jem 30 ili novijim.
6. Preuzmi sistemsku sliku ako nije instalirana.
7. Dovrši postavljanje i pokreni emulator.

## 10. Pokretanje Wear OS aplikacije

1. U Android Studiju odaberi konfiguraciju **wear**.
2. Odaberi pokrenuti Wear OS emulator.
3. Klikni **Run**.
4. Pričekaj da se aplikacija instalira i otvori.

Za isprobavanje simuliranih mjerenja moguće je koristiti Wear OS emulator bez fizičkog pametnog sata.

Za provjeru komunikacije između mobilne aplikacije i pametnog sata potrebno je pokrenuti obje aplikacije i povezati kompatibilne emulatore ili fizičke uređaje.

## 11. Provjera izgradnje projekta

Projekt je moguće izgraditi iz terminala u glavnoj mapi.

### Windows

Izgradnja Android aplikacije:

```powershell
.\gradlew.bat :app:assembleDebug
```

Izgradnja Wear OS aplikacije:

```powershell
.\gradlew.bat :wear:assembleDebug
```

### Linux i macOS

Izgradnja Android aplikacije:

```bash
./gradlew :app:assembleDebug
```

Izgradnja Wear OS aplikacije:

```bash
./gradlew :wear:assembleDebug
```

Ako se pojavi poruka **BUILD SUCCESSFUL**, izgradnja je uspješno završena.

## 12. Pokretanje jediničnih testova

Za provjeru core modula i pokretanje jediničnih testova Android i Wear OS aplikacije koristi sljedeće naredbe.

**Windows:**

```powershell
.\gradlew.bat :core:build :app:testDebugUnitTest :wear:testDebugUnitTest
```

**Linux i macOS:**

```bash
./gradlew :core:build :app:testDebugUnitTest :wear:testDebugUnitTest
```

## 13. Najčešći problemi

### Android SDK nije pronađen

Provjeri SDK Manager i putanju do Android SDK-a u datoteci `local.properties`.

### Nedostaje Android SDK 37

Instaliraj Android SDK 37 kroz SDK Manager.

### Gradle Sync ne uspijeva

Provjeri internetsku vezu, verziju JDK-a i prikazanu poruku pogreške.

### Pogreška vezana uz Javu

Provjeri zahtjev za JDK 25 i postavke Gradle Daemona.

### Emulator se ne pokreće

Provjeri je li instalirana odgovarajuća sistemska slika i je li omogućena virtualizacija.

### Supabase funkcionalnosti nisu dostupne

Provjeri jesu li u datoteci `local.properties` ispravno unesene vrijednosti `SUPABASE_URL` i `SUPABASE_KEY`.

Nakon svake izmjene konfiguracije napravi Gradle Sync i ponovno pokreni aplikaciju.

### Prijava lokalnim testnim računom ne radi

Provjeri je li konfiguriran Supabase. Lokalni testni računi namijenjeni su lokalnom načinu rada.

Ako je konfiguriran Supabase, koristi račun registriran u aplikaciji uz aktivnu Supabase vezu.

### Wear OS aplikacija ne može se instalirati

Provjeri koristi li Wear OS emulator API 30 ili noviji te je li odabrana konfiguracija `wear`.

## 14. Završna provjera

Razvojna okolina ispravno je postavljena kada:

- Gradle Sync uspješno završava.
- Android emulator se uspješno pokreće.
- Android aplikacija se uspješno instalira.
- Supabase veza omogućuje registraciju i prijavu korisnika.
- Trener može kreirati momčad, planirati i dodijeliti trening.
- Sportaš može pregledati trening i spremiti rezultate.
- Spremljeni rezultati dostupni su nakon ponovnog otvaranja treninga.
- Wear OS aplikacija se uspješno pokreće na odgovarajućem emulatoru.
- Jedinični testovi uspješno prolaze.

## 15. Dodatna dokumentacija i podrška

- [README](../README.md)
- [Autentifikacija](AUTHENTICATION.md)
- [Upravljanje momčadima](TEAMS.md)
- [GitHub](https://github.com/mznidaric20/SquadSync)
- [Jira](https://student-team-codenova.atlassian.net/jira/software/projects/SCRUM/boards/1)
- [Confluence](https://student-team-codenova.atlassian.net/wiki/spaces/CodeNova/overview)

U slučaju poteškoća tijekom druge provjere projekta moguće je kontaktirati članove tima CodeNova putem Discorda i u terminima navedenima u blueprint dokumentu.
