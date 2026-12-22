# Provjera modularnog rasporeda (SCRUM-206)

Završna provjera koristi postojeće testove popisa, kalendara, odabira prikaza
i proširivosti tjednim modulom. Testovi aplikacije koriste stvarne registrirane
module i testni repozitorij treninga.

## Pokriveni scenariji

| Test | Broj | Što provjerava |
| --- | --- | --- |
| [TrainingGroupingTest](../schedule-list/src/test/java/hr/foi/squadsync/schedule/list/TrainingGroupingTest.kt) | 5 | Kronološki redoslijed, lokalni datum, prazni podaci, filtar dana i njegovo uklanjanje. |
| [WeekTrainingsTest](../schedule-weekly/src/test/java/hr/foi/squadsync/schedule/weekly/WeekTrainingsTest.kt) | 1 | Lokalne granice tjedna i redoslijed treninga. |
| [CalendarScheduleViewTest](../schedule-calendar/src/androidTest/java/hr/foi/squadsync/schedule/calendar/CalendarScheduleViewTest.kt) | 8 | Odabir dana i mjeseca, prazan dan, redoslijed, lokalna vremenska zona, osvježavanje, obnova stanja i odabir treninga. |
| [TrainingScheduleScreenTest](../app/src/androidTest/java/hr/foi/squadsync/trainings/TrainingScheduleScreenTest.kt) | 11 | Raspored momčadi, filtar popisa, sva tri prikaza uz iste podatke, očuvanje filtara bez novog dohvata, prazno stanje, greška i ponovni pokušaj, stvaranje treninga, navigacija i pristup prema ulozi. |
| [ScheduleViewDiscoveryTest](../app/src/androidTest/java/hr/foi/squadsync/trainings/ScheduleViewDiscoveryTest.kt) | 2 | Automatsko otkrivanje tri zapakirana modula s nazivima i njihova dostupnost u `AppContainer`. |
| [ScheduleViewSelectionTest](../app/src/androidTest/java/hr/foi/squadsync/trainings/ScheduleViewSelectionTest.kt) | 2 | Obnova odabranog prikaza i datuma te vraćanje izvornog treninga kroz isti callback svih prikaza. |

Ukupno: 6 jediničnih i 23 Android testa. U debug aplikaciji dostupan je ogledni
tjedni modul uz popis i kalendar. Njegovo uključivanje i razlika između debug
i release izgradnje opisani su u [dokumentaciji modula](SCHEDULE_MODULES.md).

## Pokretanje

Iz korijena projekta, uz JDK 25 i instaliran Android SDK 37:

```powershell
.\gradlew.bat :schedule-list:testDebugUnitTest :schedule-weekly:testDebugUnitTest
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest :schedule-calendar:assembleDebugAndroidTest
```

Nakon toga pokreni emulator ili spoji Android uređaj s API-jem 28 ili novijim:

```powershell
.\gradlew.bat :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=hr.foi.squadsync.trainings.TrainingScheduleScreenTest,hr.foi.squadsync.trainings.ScheduleViewDiscoveryTest,hr.foi.squadsync.trainings.ScheduleViewSelectionTest"
.\gradlew.bat :schedule-calendar:connectedDebugAndroidTest
```

Izvještaji se nalaze u:

- `schedule-list/build/reports/tests/testDebugUnitTest/index.html`
- `schedule-weekly/build/reports/tests/testDebugUnitTest/index.html`
- `app/build/reports/androidTests/connected/debug/index.html`
- `schedule-calendar/build/reports/androidTests/connected/debug/index.html`

CI pokreće jedinične testove popisa i tjednog modula te Android testove aplikacije
i kalendara. Kod pada provjere sprema njihove izvještaje kao artefakte.

## Rezultat završne provjere

Provjereno 21. 12. 2026. na Pixel 8 emulatoru s API-jem 36:

- Uspješne su jedinične provjere: 5 testova popisa i 1 test tjednog modula.
  Gradle je koristio valjane postojeće rezultate tih testova (`UP-TO-DATE`).
- Prošlo je svih 15 Android testova aplikacije: 11 testova ekrana rasporeda,
  2 testa registracije i 2 testa odabira prikaza.
- Prošlo je svih 8 Android testova samostalnog kalendarskog modula.
- Uspjele su debug izgradnja aplikacije i izgradnje oba testna APK-a.

Ukupno je uspješno 29 provjera, bez grešaka i preskočenih testova. Korištene su
postojeće testne funkcije. CI je dopunjen pokretanjem jediničnih testova modula
popisa i spremanjem njegovih izvještaja u slučaju pada.

## Dokumentacija modularnosti

DIP, struktura modula i dodavanje tjednog prikaza opisani su u
[dokumentaciji modularnosti](SCHEDULE_MODULARITY.md) i na
[Confluence stranici](https://student-team-codenova.atlassian.net/wiki/spaces/CodeNova/pages/17989634/Modularni+prikazi+rasporeda+SCRUM-206).

## Provjera nakon usklađivanja s dev granom

Prije otvaranja PR-a grana je usklađena s `origin/dev`. Dinamički prikazi
povezani su s postojećim radnjama dodjele plana i evidencije prisutnosti te
s opcijom uključivanja prošlih treninga.

- Prošla su sva 352 jedinična testa aplikacije, 5 testova popisa i test tjednog modula.
- Prošlo je 18 Android testova aplikacije: 11 testova rasporeda, 2 registracije,
  2 odabira prikaza, 2 dodjele plana i 1 ulaska u evidenciju prisutnosti.
- Prošla su 4 postojeća UI testa modula popisa iz dev grane.
- Uspjele su debug izgradnja aplikacije, izgradnje testnih APK-ova i lint aplikacije.

Postojeći test odabira sada provjerava da dodjela plana i evidencija prisutnosti
dobiju izvorni trening iz sva tri prikaza. Sve provjere prošle su bez grešaka
i preskočenih testova.
