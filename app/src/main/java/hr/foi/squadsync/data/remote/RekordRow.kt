package hr.foi.squadsync.data.remote

import kotlinx.serialization.Serializable

// Podaci koje saljemo u tablicu osobni_rekordi. id baza upisuje sama.
@Serializable
data class NoviRekordRow(
    val rezultat_id: String,
    val vrsta: String
)

// Jedan rekord zajedno s rezultatom i nazivom vjezbe.
@Serializable
data class RekordRow(
    val vrsta: String,
    val rezultati_vjezbi: RekordRezultatRow
)

@Serializable
data class RekordRezultatRow(
    val serije: Int? = null,
    val ponavljanja: Int? = null,
    val opterecenje_kg: Double? = null,
    val rpe: Int? = null,
    val created_at: String,
    val vjezbe: RekordVjezbaRow
)

@Serializable
data class RekordVjezbaRow(
    val naziv: String
)

// Prijasnji rezultat sportasa iz tablice rezultati_vjezbi.
@Serializable
data class PrijasnjiRezultatRow(
    val id: String,
    val sudionik_id: String,
    val termin_id: String,
    val sportas_id: String,
    val plan_id: String,
    val stavka_plana_id: String,
    val vjezba_id: String,
    val serije: Int? = null,
    val ponavljanja: Int? = null,
    val opterecenje_kg: Double? = null,
    val rpe: Int? = null,
    val created_at: String
)
