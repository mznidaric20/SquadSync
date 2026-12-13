package hr.foi.squadsync.data.remote

import kotlinx.serialization.Serializable

// Podaci koje saljemo u Supabase. id i vrijeme baza upisuje sama.
@Serializable
data class NovaPrivolaRow(
    val sportas_id: String,
    val dana: Boolean
)

// Jedan red iz tablice privole.
@Serializable
data class PrivolaRow(
    val dana: Boolean,
    val vrijeme: String
)
