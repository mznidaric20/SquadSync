# Kalendarski modul rasporeda

SCRUM-201 dodaje zaseban Android library modul `:schedule-calendar` kao osnovu
za kalendarski prikaz iz priče SCRUM-195. Koristi ugovor iz SCRUM-194.

## Ovisnosti

```text
schedule-calendar -> schedule-core <- schedule-list
```

Jedina projektna ovisnost modula je `:schedule-core`. Compose se koristi za
korisničko sučelje. Modul ima vlastiti namespace, manifest i tekstove.

`CalendarScheduleView` implementira zajedničko sučelje `ScheduleView`:

- `id` je `calendar`, a `nameRes` upućuje na naziv „Kalendar” u resursima modula.
- `Content` prima `List<ScheduleTraining>` i događaj `onTrainingSelected`.
- Model treninga i sučelje dolaze iz `schedule-core`; ne definiraju se ponovno.

Na taj način prikazi ovise o zajedničkom ugovoru, u skladu s DIP-om.
Za izmjenu kalendara nije potrebno mijenjati modul popisa.

## Kalendarski prikaz

SCRUM-202 zamjenjuje početnu poruku ugrađenim Compose kalendarom.
Na početku je odabran današnji datum. Korisnik može mijenjati mjesece i
odabrati drugi dan, a ispod kalendara vidi odabrani datum s hrvatskim nazivom dana.
Odabir pamti `rememberDatePickerState`, uključujući ponovno stvaranje ekrana.

Ispod odabranog datuma prikazuju se samo treninzi toga dana, poredani po vremenu
početka. Datum i vrijeme treninga računaju se u lokalnoj vremenskoj zoni uređaja,
kao i u prikazu popisa. Ako nema treninga, prikazuje se poruka za prazan dan,
a kalendar i dalje ostaje dostupan za odabir drugog datuma.

Pritisak na karticu poziva `onTrainingSelected` s izvornim `ScheduleTraining`
objektom. Aplikacija zatim odlučuje koji ekran otvoriti. Modul koristi samo
primljene podatke i tipove iz ugovora, bez ovisnosti o `app` ili `schedule-list`.

SCRUM-203 uključuje kalendar u aplikaciju i automatski ga prepoznaje preko
`ServiceLoadera`. Način registracije opisan je u [dokumentaciji modula](../docs/SCHEDULE_MODULES.md).
SCRUM-204 dodaje opcije odabira na ekranu rasporeda. Korisnik može
prebacivati popis i kalendar uz iste učitane treninge. Svaki prikaz pamti svoj
odabir datuma, a kalendar i prikazani mjesec.

## Provjera

Iz korijena projekta na Windowsu:

```powershell
.\gradlew.bat :schedule-calendar:assembleDebug :schedule-calendar:assembleRelease :schedule-calendar:lintDebug
.\gradlew.bat :schedule-calendar:dependencies --configuration debugCompileClasspath
.\gradlew.bat :schedule-list:testDebugUnitTest
```

Izgradnja stvara vlastiti AAR u `schedule-calendar/build/outputs/aar/`.
U grafu projektnih ovisnosti treba biti samo `schedule-core`.
Time se provjerava da se kalendar može graditi bez aplikacije i modula popisa.
CI zasebno gradi ovaj modul i provjerava ga lintom i prije povezivanja s aplikacijom.

## UI testovi SCRUM-202

Testovi su u `src/androidTest/java/hr/foi/squadsync/schedule/calendar/CalendarScheduleViewTest.kt`.
Koriste `ScheduleView` i podatke iz `schedule-core`, bez pokretanja aplikacije
ili pristupa bazi. Prikaz je ugrađen u `LazyColumn`, kao na ekranu rasporeda.

Osam testova provjerava:

- početni odabir današnjeg dana, filtriranje treninga i redoslijed po vremenu;
- promjenu odabranog dana, dan bez treninga i povratak na dan s treninzima;
- rad kalendara kada je cijeli ulazni popis prazan;
- jedan poziv `onTrainingSelected` s izvornim objektom treninga nakon klika;
- pripadnost treninga lokalnom danu kada je u UTC-u još prethodni dan;
- pripadnost treninga lokalnom danu kada je u UTC-u već sljedeći dan;
- odabir sljedećeg mjeseca i obnovu odabranog dana i mjeseca iz spremljenog stanja;
- osvježavanje ulaznog popisa bez promjene odabranog dana.

Vremenska zona u testovima je Zagreb, a za provjeru datuma zapadno od UTC-a
Los Angeles. Nakon svakog testa vraća se početna zona. Jezik testnog kalendara
je engleski radi pronalaska dana i strelica; naslov odabranog datuma provjerava
se na hrvatskom. Današnji datum čita se pri pokretanju testa.

Za prevođenje testnog APK-a:

```powershell
.\gradlew.bat :schedule-calendar:assembleDebugAndroidTest
```

Za pokretanje treba biti spojen uređaj ili pokrenut emulator s API-jem 28 ili novijim:

```powershell
.\gradlew.bat :schedule-calendar:connectedDebugAndroidTest
```

Izvještaj je u `schedule-calendar/build/reports/androidTests/connected/debug/index.html`.
CI prevodi i pokreće ove testove uz postojeće Android testove aplikacije te sprema
izvještaje ako provjera padne. Testovi provjeravaju događaj odabira treninga.
Prebacivanje, očuvanje stanja i prosljeđivanje odabira na razini aplikacije opisani
su u [dokumentaciji rasporeda](../docs/SCHEDULE_MODULES.md#provjera).

## Dosadašnje provjere

SCRUM-202 provjeren 16. 12. 2026.:

- Prošlo je svih 8 UI testova na Pixel 8 emulatoru s API-jem 36, bez preskočenih testova.
- Uspjele su izgradnja testnog APK-a i release izgradnja kalendarskog modula.
- Lint je završio bez grešaka, uz postojeće AndroidX upozorenje `ObsoleteLintCustomCheck`.

Osnova SCRUM-201 provjerena 15. 12. 2026.:

- Uspjele su debug i release izgradnja modula te provjera klase u njegovu AAR-u.
- Graf ovisnosti sadrži samo `schedule-core` od projektnih modula.
- Prošla su 4 testa modula popisa, 272 testa aplikacije i 27 Wear testova.
- Uspjele su izgradnja aplikacije i `core` modula te kompilacija Android testova.
  Android testovi nisu pokretani na emulatoru.
- Lint modula završio je bez grešaka, uz jedno upozorenje
  `ObsoleteLintCustomCheck` iz AndroidX biblioteke. Zbog nekompatibilnog lint API-ja
  preskočene su dvije AndroidX provjere životnog ciklusa.
