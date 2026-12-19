# Ogledni tjedni prikaz rasporeda

Prvi dio SCRUM-205 dodaje zaseban Android library modul `:schedule-weekly`
za provjeru proširivosti rasporeda trećim prikazom.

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

## Sljedeći dio

Modul je uključen u `settings.gradle.kts`, ali još nije ovisnost aplikacije.
Drugi commit povezat će ga kroz `debugImplementation` i provjeriti automatsko
prepoznavanje i odabir, bez izmjene postojećeg aplikacijskog Kotlin koda.
Potrebne build postavke i rezultat provjere bit će opisani u
[dokumentaciji rasporeda](../docs/SCHEDULE_MODULES.md).
