# Ogledni tjedni prikaz rasporeda

SCRUM-205 provjerava proširivost rasporeda zasebnim Android library modulom
`:schedule-weekly`, koji dodaje treći prikaz.

Jedina projektna ovisnost je `:schedule-core`. Modul koristi zajedničke tipove
`ScheduleView` i `ScheduleTraining` te se sam registrira u datoteci:

```text
src/main/resources/META-INF/services/hr.foi.squadsync.schedule.core.ScheduleView
```

Registrirana klasa je `hr.foi.squadsync.schedule.weekly.WeeklyScheduleView`.
Njezina oznaka je `weekly`, a naziv prikaza „Tjedni”.

Prikaz počinje trenutačnim tjednom, od ponedjeljka do nedjelje. Gumbi mijenjaju
tjedan, treninzi su poredani po vremenu početka, a tjedan bez treninga ima poruku.
Datumi se računaju u lokalnoj vremenskoj zoni uređaja. Klik na karticu vraća
izvorni trening kroz `onTrainingSelected`. Odabrani tjedan sprema se pomoću
`rememberSaveable`, kao datum u ostalim prikazima.

## Provjera samostalnog modula

```powershell
.\gradlew.bat :schedule-weekly:testDebugUnitTest :schedule-weekly:assembleDebug :schedule-weekly:assembleRelease :schedule-weekly:lintDebug
.\gradlew.bat :schedule-weekly:dependencies --configuration debugCompileClasspath
```

Jedan jedinični test provjerava lokalne granice tjedna oko ponoći i vremenski
redoslijed treninga. Modul se gradi bez ovisnosti o `app`, `schedule-list`
ili `schedule-calendar`.

Provjereno 19. 12. 2026.:

- Prošao je jedini test granica tjedna i redoslijeda treninga.
- Uspjele su debug i release izgradnja; oba AAR-a sadrže klasu i registraciju prikaza.
- Graf ovisnosti sadrži samo `schedule-core` od projektnih modula.
- Lint je prošao bez grešaka, uz postojeće AndroidX upozorenje `ObsoleteLintCustomCheck`.

## Uključivanje u aplikaciju

U `settings.gradle.kts` dodan je `include(":schedule-weekly")`, a u
`app/build.gradle.kts` samo debug ovisnost:

```kotlin
debugImplementation(project(":schedule-weekly"))
```

Debug aplikacija zato otkriva „Kalendar”, „Popis” i „Tjedni”. Release aplikacija
zadržava popis i kalendar. Za uključivanje tjednog prikaza i u release verziju
koristio bi se `implementation` umjesto `debugImplementation`.

Postojeće spajanje `META-INF/services` datoteka i R8 pravila iz `schedule-core`
vrijede i za novi modul. Nisu potrebne izmjene `ScheduleViewLoader`,
`AppContainer` ni ostalog aplikacijskog Kotlin koda.

Postojeći Android testovi provjeravaju tri registrirana prikaza, automatski
ponuđeni tjedni prikaz, prebacivanje bez ponovnog dohvata i povratak izvornog
treninga kroz zajednički callback. Nisu dodane nove testne funkcije. CI pokreće
i jedinični test tjednog modula te njegov lint.

Naredbe za provjeru integracije i potrebne build postavke nalaze se u
[dokumentaciji rasporeda](../docs/SCHEDULE_MODULES.md).

Integracija je provjerena 19. 12. 2026.: prošle su sve 4 ciljane Android provjere
na Pixel 8 emulatoru s API-jem 36, 271 jedinični test aplikacije i test tjednog
modula. Izgradnje debug, testnog i release APK-a te lint prošli su bez grešaka.
Pregled registracijskih datoteka u APK-ovima potvrdio je tri debug i dva release prikaza.
