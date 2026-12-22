# Registracija i odabir prikaza rasporeda

SCRUM-203 koristi `ServiceLoader` za dohvat implementacija sučelja `ScheduleView`.
Svaki modul registrira vlastitu klasu. `AppContainer` traži dostupne prikaze
preko `ScheduleViewLoader` iz modula `schedule-core`.

Primjena DIP-a i struktura modula opisane su u
[dokumentaciji modularnosti](SCHEDULE_MODULARITY.md), objavljenoj i u
[Confluenceu](https://student-team-codenova.atlassian.net/wiki/spaces/CodeNova/pages/17989634/Modularni+prikazi+rasporeda+SCRUM-206).

```text
app -> schedule-core
app -> schedule-list -> schedule-core
app -> schedule-calendar -> schedule-core
app (debug) -> schedule-weekly -> schedule-core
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

Klasa mora biti javna i imati javni konstruktor bez argumenata, što sve
postojeće Kotlin klase već imaju. `ServiceLoader` stvara objekte, a aplikacija
ih koristi kroz zajedničko sučelje.

`app/build.gradle.kts` uključuje module i spaja njihove registracijske
datoteke pomoću `packaging.resources.merges`. Tako svi dostupni retci završe u APK-u.
`schedule-core/consumer-rules.pro` čuva nazive implementacija i njihove
konstruktore pri R8 optimizaciji.

## Korištenje u aplikaciji

`AppContainer.scheduleViews` sadrži otkrivene prikaze, poredane po `id`.
Svaki `id` mora biti jedinstven; ponovljena oznaka prijavljuje grešku.

SCRUM-204 prosljeđuje cijeli popis iz `AppContainer` kroz `MainActivity`,
`SquadSyncApp` i `TrainingScheduleRoute` do ekrana `TrainingScheduleScreen`.
Ekran uzima učitani prikaz s oznakom `list` kao početni prikaz.
Ako popis nije uključen, uzima prvi dostupni prikaz. Ako nijedan modul nije
registriran, `AppContainer` prijavljuje jasnu grešku konfiguracije.
U aplikacijskom Kotlin kodu nema popisa klasa prikaza niti poziva njihovih konstruktora.

Ekran prikazuje opcije „Način prikaza” iz `id` i `nameRes` pronađenih
implementacija. Odabrana oznaka sprema se pomoću `rememberSaveable`. Ako spremljeni
prikaz više nije dostupan, ekran koristi početni dostupni prikaz.

Svi moduli dobivaju isti cijeli popis učitanih treninga. Prebacivanje ne poziva
repozitorij. Filtar datuma pripada modulu popisa, a kalendar sam bira svoj dan.
`rememberSaveableStateHolder` čuva stanje svakog prikaza prema njegovu `id`, pa
povratak vraća prethodni odabir dana i mjeseca. Stanje ekrana vezano je uz korisnika
i momčad. Svi prikazi koriste isti događaj odabira treninga za postojeću navigaciju.

## Kako isprobati odabir prikaza

1. Kao trener otvori raspored odabrane momčadi. Početno je odabran „Popis”.
2. U popisu odaberi datum i zatim pritisni „Kalendar”. Kalendar ima svoj odabir
   dana i pristup svim učitanim treninzima te momčadi.
3. Vrati se na „Popis”. Prethodni filtar datuma ostaje odabran. Isto vrijedi za
   odabrani dan i mjesec pri povratku na „Kalendar”.
4. U debug aplikaciji odaberi i „Tjedni”. Njegovi gumbi mijenjaju tjedan, a povratak
   na druge prikaze zadržava njihove filtre.
5. Odaberi trening pa radnju dodjele plana ili evidencije prisutnosti, ako je dostupna.
   Svaki prikaz koristi postojeću navigaciju za odabrani trening.
   Opcija „Osvježi raspored” zasebno ponovno dohvaća podatke.

## Dodavanje novog prikaza

1. U novom Android library modulu implementiraj `ScheduleView` s jedinstvenim
   `id`, vlastitim `nameRes` i javnim konstruktorom bez argumenata.
2. U modul dodaj registracijsku datoteku s gore navedenom putanjom. U nju upiši
   puni naziv nove klase, u zasebnom retku s prijelazom u novi red na kraju.
3. Uključi modul u `settings.gradle.kts` i ovisnosti aplikacije u `app/build.gradle.kts`.

`ScheduleViewLoader` i aplikacijske Kotlin datoteke ne treba mijenjati.

## Provjera proširivosti tjednim modulom (SCRUM-205)

[Ogledni tjedni modul](../schedule-weekly/README.md) ovisi samo o `schedule-core`
i registrira klasu `hr.foi.squadsync.schedule.weekly.WeeklyScheduleView`.
U `settings.gradle.kts` dodan je `include(":schedule-weekly")`, a u ovisnosti
aplikacije:

```kotlin
debugImplementation(project(":schedule-weekly"))
```

Debug APK sadrži tri registracije: `calendar`, `list` i `weekly`. Release APK
sadrži `calendar` i `list`, jer je treći modul ogledni primjer. Za uključivanje
modula u sve varijante aplikacije koristi se `implementation`.

Postojeća postavka `packaging.resources.merges` i R8 pravila ne mijenjaju se.
Nije mijenjan postojeći aplikacijski Kotlin kod, učitavač ni moduli popisa i
kalendara. Novi izbor na ekranu nastaje iz registracije modula.

## Provjera

Završna provjera za SCRUM-206, pokriveni scenariji i naredbe opisani su u
[uputama za testiranje rasporeda](SCHEDULE_TESTING.md).

`ScheduleViewDiscoveryTest` na uređaju provjerava da zapakirana aplikacija
otkriva popis, kalendar i tjedni prikaz s ispravnim nazivima te da `AppContainer` zadržava
sve otkrivene prikaze dostupnima za prosljeđivanje ekranu.

Postojeći `TrainingScheduleScreenTest` provjerava prebacivanje bez dodatnog dohvata
i očuvanje zasebnih filtara datuma, uključujući prelazak na tjedni prikaz.
`ScheduleViewSelectionTest` provjerava obnovu odabranog prikaza i datuma iz
spremljenog stanja te vraćanje izvornog treninga iz svih pronađenih prikaza
kroz isti callback ekrana. SCRUM-205 proširuje te postojeće provjere.

```powershell
.\gradlew.bat :app:testDebugUnitTest :schedule-list:testDebugUnitTest :schedule-weekly:testDebugUnitTest
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest :app:assembleRelease :app:lintDebug :schedule-weekly:lintDebug
.\gradlew.bat :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=hr.foi.squadsync.trainings.ScheduleViewDiscoveryTest"
.\gradlew.bat :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=hr.foi.squadsync.trainings.ScheduleViewSelectionTest#allViewsReturnTheOriginalTrainingToTheScreenCallback,hr.foi.squadsync.trainings.TrainingScheduleScreenTest#switchingViewsKeepsTheirDatesAndDoesNotReloadTrainings"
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

Završni dio SCRUM-204 provjeren 18. 12. 2026.:

- Dodana su samo dva nova UI testa: obnova prikaza i datuma te ispravan callback
  iz oba prikaza. Na Pixel 8 emulatoru s API-jem 36 prošla su oba nova testa i
  postojeći test prebacivanja, ukupno 3 ciljane provjere bez preskočenih testova.
- Uspjele su izgradnja testnog APK-a, optimizirana release izgradnja aplikacije
  i lint. Release APK sadrži registracije popisa i kalendara.

Završni dio SCRUM-205 provjeren 19. 12. 2026.:

- Prošao je 271 jedinični test aplikacije i 1 test tjednog modula.
- Na Pixel 8 emulatoru s API-jem 36 prošle su 4 ciljane Android provjere bez
  preskočenih testova: 2 testa registracije, callback svih prikaza i prebacivanje
  bez ponovnog dohvata uz očuvanje filtra popisa. Prošireni su postojeći testovi.
- Uspjele su debug izgradnja aplikacije, izgradnja testnog APK-a, optimizirana
  release izgradnja te lint aplikacije i tjednog modula.
- Pregled APK-ova potvrdio je tri registracije u debug verziji i dvije u release
  verziji. Postojeći aplikacijski Kotlin kod nije mijenjan za dodavanje trećeg prikaza.
