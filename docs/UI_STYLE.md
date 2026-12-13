# Zajednički stil sučelja

Mobilni ekrani koriste komponente iz `ui/components`. Boje i tipografija su u
`ui/theme`, a oblici, razmaci i dimenzije u `SquadStyle`.

- `SquadFormScreen`: zaglavlje i obrazac koji se može pomicati.
- `SquadListScreen`: isto zaglavlje i lijeni popis. Sadržaj se dodaje kroz `item` i `items`.
- `SquadScreen`: isto zaglavlje za poseban raspored, primjerice prisutnost s fiksnim akcijama.
- `SquadButton`: glavna akcija, primjerice spremanje ili kreiranje.
- `SquadOutlinedButton`: sporedna akcija, primjerice osvježavanje ili povratak.
- `SquadTextButton`: poveznica ili manje istaknuta akcija.
- `SquadTextField`, `SquadCard` i `SquadFilterChip`: unos, kartice i odabir statusa.

Gumbi su visoki najmanje 56 dp i imaju zaobljenje 14 dp. Kartice imaju zaobljenje
20 dp. Vanjski razmak je 24 dp, razmak između blokova 16 dp, a sadržaj je na većim
zaslonima centriran i širok najviše 720 dp. Visina gumba može rasti kada tekst
zahtijeva više prostora. Tekstualne akcije i odabiri imaju dodirnu površinu od
najmanje 48 dp.

Zajedničko zaglavlje obrađuje sistemske rubove i smanjuje se kada nema dovoljno
visine, primjerice na malom ekranu ili uz otvorenu tipkovnicu. Sadržaju unutar tih
komponenti ne treba ponovno dodavati `safeDrawingPadding` ili `imePadding`.
Prijava i registracija zadržavaju svoj
raspored za autentifikaciju, uz iste komponente za unos i akcije.

Kod više elemenata unutar jednog `item` bloka koristi `Column` s razmakom.
Zadrži postojeće `testTag` oznake i prosljeđuj postojeće uvjete za `enabled`,
osobito tijekom spremanja. Povratak iz obrasca s nespremljenim promjenama mora
koristiti isti handler u zaglavlju i na dnu ekrana.

```kotlin
SquadFormScreen(title = "Nova momčad", onBack = onBack) {
    SquadTextField(
        value = name,
        onValueChange = onNameChange,
        label = { Text("Naziv momčadi") },
        modifier = Modifier.fillMaxWidth()
    )
    SquadButton(onClick = onSave, modifier = Modifier.fillMaxWidth()) {
        Text("Spremi")
    }
}
```
