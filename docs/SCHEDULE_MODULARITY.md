# Modularni prikazi rasporeda i DIP

Raspored koristi zajednički ugovor iz modula `schedule-core`. Korisnik bira
popis ili kalendar, a debug aplikacija sadrži i ogledni tjedni prikaz.
Dokumentacija pokriva SCRUM-195 i završni dio SCRUM-206.

Objavljena je i u [Confluenceu](https://student-team-codenova.atlassian.net/wiki/spaces/CodeNova/pages/17989634/Modularni+prikazi+rasporeda+SCRUM-206).

## Primjena DIP-a

Dependency Inversion Principle (DIP) ovdje znači da ekran rasporeda i prikazi
koriste zajedničko sučelje. `TrainingScheduleScreen` prima `List<ScheduleView>`
i poziva `Content` odabranog prikaza. Svaki prikaz implementira taj ugovor
u vlastitom Android library modulu.

Sučelje `ScheduleView` i model `ScheduleTraining` nalaze se u `schedule-core`.
Moduli prikaza ovise o njemu. Podatke dobivaju od aplikacije, a odabrani trening
vraćaju kroz `onTrainingSelected`.

Gradle ovisnosti aplikacije određuju koje se implementacije pakiraju u APK.
Aplikacijski Kotlin kod dohvaća te implementacije preko zajedničkog sučelja.
Zato se novi prikaz može uključiti dodavanjem modula i build ovisnosti.

## Struktura modula

| Modul | Odgovornost | Projektne ovisnosti rasporeda |
| --- | --- | --- |
| `schedule-core` | Sučelje, zajednički model, učitavač i R8 pravila. | Nema drugih projektnih ovisnosti. |
| `schedule-list` | Kronološki popis, grupiranje po danu i filtar datuma. | `schedule-core` |
| `schedule-calendar` | Kalendar, odabir dana i treninzi odabranog dana. | `schedule-core` |
| `schedule-weekly` | Ogledni prikaz treninga od ponedjeljka do nedjelje. | `schedule-core` |
| `app` | Dohvat treninga, odabir prikaza i navigacija. | `schedule-core`, `schedule-list`, `schedule-calendar`; `schedule-weekly` samo u debug verziji. |

Svaki prikaz ima vlastiti namespace, resurse i korisničko sučelje. Model
`Training` pripada aplikaciji. `ScheduleTrainingMapper` pretvara ga u zajednički
model, pa prikazi koriste samo podatke potrebne za crtanje rasporeda.

## Zajednički ulaz i izlaz

```kotlin
import androidx.compose.runtime.Composable
import java.time.Instant

data class ScheduleTraining(
    val id: String,
    val startsAt: Instant
)

interface ScheduleView {
    val id: String
    val nameRes: Int

    @Composable
    fun Content(
        trainings: List<ScheduleTraining>,
        onTrainingSelected: (ScheduleTraining) -> Unit
    )
}
```

`id` mora biti jedinstven, a `nameRes` upućuje na naziv prikaza u resursima
njegova modula. Svi prikazi primaju cijeli učitani raspored iste momčadi.
Svaki prikaz sam filtrira podatke. Nakon odabira aplikacija prema `id` pronalazi
izvorni `Training` i nudi dostupne radnje. Dodjela plana i evidencija prisutnosti
otvaraju postojeće ekrane za odabrani trening.

## Automatsko učitavanje i odabir

1. Svaki modul prijavljuje javnu klasu s konstruktorom bez argumenata u datoteci
   `src/main/resources/META-INF/services/hr.foi.squadsync.schedule.core.ScheduleView`.
2. `ScheduleViewLoader` preko `ServiceLoadera` učitava registrirane klase,
   provjerava jedinstvene oznake i sortira prikaze prema `id`.
3. `AppContainer` čuva pronađeni popis i provjerava da postoji barem jedan prikaz.
4. Popis se prosljeđuje do `TrainingScheduleScreen`, koji iz `id` i `nameRes`
   gradi opcije odabira. Početni izbor je `list`, odnosno prvi dostupan prikaz
   ako popis nije uključen.
5. Ekran poziva `Content` odabrane implementacije s istim učitanim podacima.
   Prebacivanje prikaza ne dohvaća treninge ponovno.

Odabrana oznaka sprema se pomoću `rememberSaveable`.
`rememberSaveableStateHolder` čuva zasebno stanje svakog prikaza prema njegovu
`id`. Popis pamti filtar datuma, kalendar dan i mjesec, a tjedni prikaz odabrani
tjedan. Stanje ekrana vezano je uz korisnika i momčad.

## Dodavanje tjednog prikaza

Postojeći `schedule-weekly` pokazuje kako se dodaje treća implementacija.
Modul koristi Android library i Compose postavke kao ostali prikazi:
compile SDK 37, minimalni API 28 i Java 11. Jedina projektna ovisnost je
`implementation(project(":schedule-core"))`.

Klasa `hr.foi.squadsync.schedule.weekly.WeeklyScheduleView` implementira
`ScheduleView`, ima javni konstruktor bez argumenata, oznaku `weekly` i naziv
„Tjedni”. Odabrani tjedan počinje ponedjeljkom. Gumbi mijenjaju početak tjedna
za sedam dana, a `WeekTrainings.forWeek` uzima treninge čiji je lokalni datum
od početka tog tjedna do početka sljedećeg, isključujući sljedeći ponedjeljak.
Rezultat je poredan po vremenu početka. Tjedan bez treninga ima svoju poruku.

Za registraciju i uključivanje modula potrebni su sljedeći koraci:

1. U njegovu `META-INF/services` datoteku upisati puni naziv klase, s prijelazom
   u novi red na kraju:

```text
hr.foi.squadsync.schedule.weekly.WeeklyScheduleView
```

2. Uključiti modul u `settings.gradle.kts`:

```kotlin
include(":schedule-weekly")
```

3. Dodati ovisnost unutar `dependencies` u `app/build.gradle.kts`:

```kotlin
debugImplementation(project(":schedule-weekly"))
```

Debug APK zato sadrži popis, kalendar i tjedni prikaz. Release APK sadrži popis
i kalendar. Za uključivanje trećeg prikaza u sve varijante aplikacije koristio
bi se `implementation`.

Postojeća postavka u aplikaciji spaja registracije svih uključenih modula:

```kotlin
packaging {
    resources.merges += "META-INF/services/hr.foi.squadsync.schedule.core.ScheduleView"
}
```

`schedule-core/consumer-rules.pro` čuva registrirane klase i njihove javne
konstruktore pri R8 optimizaciji. Ta pravila i spajanje resursa vrijede i za
novi modul. Pri dodavanju `schedule-weekly` promijenjene su build postavke,
a postojeći aplikacijski Kotlin kod koristio je isti učitavač i isti ekran.

## Provjera

Završna provjera provedena je 21. 12. 2026. na Pixel 8 emulatoru s API-jem 36.
Prošlo je 15 Android testova aplikacije i 8 testova kalendara, bez grešaka ili
preskakanja. Uspješno je i 6 jediničnih provjera popisa i tjednog modula;
Gradle je za njih koristio valjane postojeće rezultate (`UP-TO-DATE`).

Provjereni su filtriranje i redoslijed, prazni podaci, odabir treninga,
učitavanje tri implementacije, prebacivanje bez novog dohvata i očuvanje
stanja prikaza. Testovi aplikacije koriste stvarne registrirane module i
testni repozitorij treninga.

Testovi i CI dopuna nalaze se u commitu `edc3d8d`. Ogledni modul dodan je u
`9c66496`, a povezan s debug aplikacijom u `ede39f5`.

Detalji i naredbe nalaze se u [zapisu testiranja](SCHEDULE_TESTING.md),
[dokumentaciji registracije](SCHEDULE_MODULES.md) i
[uputama tjednog modula](../schedule-weekly/README.md).
