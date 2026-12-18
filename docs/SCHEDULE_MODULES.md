# Automatsko prepoznavanje prikaza rasporeda

SCRUM-203 koristi `ServiceLoader` za dohvat implementacija sučelja `ScheduleView`.
Svaki modul registrira vlastitu klasu. `AppContainer` traži dostupne prikaze
preko `ScheduleViewLoader` iz modula `schedule-core`.

```text
app -> schedule-core
app -> schedule-list -> schedule-core
app -> schedule-calendar -> schedule-core
```

## Kako radi registracija

Svaki modul ima datoteku:

```text
src/main/resources/META-INF/services/hr.foi.squadsync.schedule.core.ScheduleView
```

U modulu popisa ona sadrži:

```text
hr.foi.squadsync.schedule.list.ListScheduleView
```

U kalendarskom modulu sadrži:

```text
hr.foi.squadsync.schedule.calendar.CalendarScheduleView
```

Klasa mora biti javna i imati javni konstruktor bez argumenata, što obje
postojeće Kotlin klase već imaju. `ServiceLoader` stvara objekte, a aplikacija
ih koristi kroz zajedničko sučelje.

`app/build.gradle.kts` uključuje oba modula i spaja njihove registracijske
datoteke pomoću `packaging.resources.merges`. Tako oba retka završe u APK-u.
`schedule-core/consumer-rules.pro` čuva nazive implementacija i njihove
konstruktore pri R8 optimizaciji.

## Korištenje u aplikaciji

`AppContainer.scheduleViews` sadrži otkrivene prikaze, poredane po `id`.
Svaki `id` mora biti jedinstven; ponovljena oznaka prijavljuje grešku.

Prvi dio SCRUM-204 prosljeđuje cijeli popis iz `AppContainer` kroz `MainActivity`,
`SquadSyncApp` i `TrainingScheduleRoute` do ekrana `TrainingScheduleScreen`.
Ekran uzima učitani prikaz s oznakom `list` kao početni prikaz.
Ako popis nije uključen, uzima prvi dostupni prikaz. Ako nijedan modul nije
registriran, `AppContainer` prijavljuje jasnu grešku konfiguracije.
U aplikacijskom Kotlin kodu nema popisa klasa prikaza niti poziva njihovih konstruktora.

Drugi dio SCRUM-204 dodaje opcije „Način prikaza” iz `id` i `nameRes` pronađenih
implementacija. Odabrana oznaka sprema se pomoću `rememberSaveable`. Ako spremljeni
prikaz više nije dostupan, ekran koristi početni dostupni prikaz.

Oba modula dobivaju isti cijeli popis učitanih treninga. Prebacivanje ne poziva
repozitorij. Filtar datuma pripada modulu popisa, a kalendar sam bira svoj dan.
`rememberSaveableStateHolder` čuva stanje svakog prikaza prema njegovu `id`, pa
povratak vraća prethodni odabir dana i mjeseca. Stanje ekrana vezano je uz korisnika
i momčad. Oba prikaza koriste isti događaj odabira treninga za postojeću navigaciju.

Završni dio SCRUM-204 dodaje šire testove prebacivanja i dokumentira rezultate.

## Dodavanje novog prikaza

1. U novom Android library modulu implementiraj `ScheduleView` s jedinstvenim
   `id`, vlastitim `nameRes` i javnim konstruktorom bez argumenata.
2. U modul dodaj registracijsku datoteku s gore navedenom putanjom. U nju upiši
   puni naziv nove klase, u zasebnom retku s prijelazom u novi red na kraju.
3. Uključi modul u `settings.gradle.kts` i ovisnosti aplikacije u `app/build.gradle.kts`.

`ScheduleViewLoader` i aplikacijske Kotlin datoteke ne treba mijenjati.
Provjera proširivosti zasebnim trećim modulom pripada SCRUM-205.

## Provjera

`ScheduleViewDiscoveryTest` na uređaju provjerava da zapakirana aplikacija
otkriva popis i kalendar s ispravnim nazivima te da `AppContainer` zadržava
sve otkrivene prikaze dostupnima za prosljeđivanje ekranu.

```powershell
.\gradlew.bat :app:testDebugUnitTest :schedule-list:testDebugUnitTest
.\gradlew.bat :app:assembleDebug :app:assembleRelease :app:lintDebug :schedule-core:lintDebug
.\gradlew.bat :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=hr.foi.squadsync.trainings.ScheduleViewDiscoveryTest"
```

Za posljednju naredbu treba pokrenut emulator ili spojen Android uređaj.
CI automatski uključuje nove testove u postojeću provjeru Android testova aplikacije.

Provjereno 18. 12. 2026.:

- Prošla su sva 272 jedinična testa aplikacije i 4 testa modula popisa.
- Oba instrumentacijska testa registracije prošla su na Pixel 8 emulatoru s API-jem 36.
- Uspjele su debug izgradnja, izgradnja testnog APK-a i optimizirana release izgradnja aplikacije.
- Registracijska datoteka u debug i release APK-u sadrži obje implementacije.
- Lint aplikacije i `schedule-core` modula završio je bez grešaka.

Prvi dio SCRUM-204 provjeren 18. 12. 2026.:

- Prošla su sva 272 jedinična testa aplikacije.
- Na Pixel 8 emulatoru s API-jem 36 prošlo je 10 postojećih testova ekrana rasporeda
  uz oba pronađena prikaza i 2 testa registracije, bez preskočenih testova.
- Uspjele su debug izgradnja aplikacije, izgradnja testnog APK-a i lint aplikacije.

Drugi dio SCRUM-204 provjeren 18. 12. 2026.:

- Prošao je 271 jedinični test aplikacije i 5 testova modula popisa. Test filtriranja
  datuma premješten je iz aplikacije u modul koji sada upravlja filtrom.
- Na Pixel 8 emulatoru s API-jem 36 prošlo je svih 13 ciljanih Android testova,
  uključujući prebacivanje prikaza, očuvanje njihovih datuma i provjeru broja dohvata.
- Uspjele su debug izgradnja aplikacije, izgradnja testnog APK-a i lint aplikacije
  i modula popisa.
