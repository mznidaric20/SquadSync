package hr.foi.squadsync.data.remote

import kotlinx.serialization.Serializable

// Podaci koje šaljemo u Supabase.
@Serializable
data class NovaVjezbaRow(
    val trener_id: String,
    val naziv: String,
    val serije: Int?,
    val ponavljanja: Int?,
    val opterecenje_kg: Double?
)

// Podaci koje dohvaćamo iz Supabasea.
@Serializable
data class VjezbaRow(
    val id: String,
    val trener_id: String,
    val naziv: String,
    val serije: Int?,
    val ponavljanja: Int?,
    val opterecenje_kg: Double?
)