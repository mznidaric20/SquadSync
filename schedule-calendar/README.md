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

Prepoznavanje modula i odabir prikaza u aplikaciji pripadaju podzadacima
SCRUM-203 i SCRUM-204. Trenutačno aplikacija i dalje koristi postojeći popis;
kalendar se još ne nudi korisniku.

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

Provjereno 15. 12. 2026.:

- Uspjele su debug i release izgradnja modula te provjera klase u njegovu AAR-u.
- Graf ovisnosti sadrži samo `schedule-core` od projektnih modula.
- Prošla su 4 testa modula popisa, 272 testa aplikacije i 27 Wear testova.
- Uspjele su izgradnja aplikacije i `core` modula te kompilacija Android testova.
  Android testovi nisu pokretani na emulatoru.
- Lint modula završio je bez grešaka, uz jedno upozorenje
  `ObsoleteLintCustomCheck` iz AndroidX biblioteke. Zbog nekompatibilnog lint API-ja
  preskočene su dvije AndroidX provjere životnog ciklusa.
