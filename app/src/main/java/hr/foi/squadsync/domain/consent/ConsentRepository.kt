package hr.foi.squadsync.domain.consent

// Jedan zapis privole. Svako davanje ili povlacenje je novi zapis, a vrijedi zadnji.
data class Consent(
    val isGiven: Boolean,
    val time: String
)

interface ConsentRepository {
    // Vraca zadnju privolu prijavljenog sportasa ili null ako je jos nikad nije dao.
    suspend fun getLatestConsent(): Consent?

    // Sprema da je prijavljeni sportas dao privolu i vraca spremljeni zapis.
    suspend fun giveConsent(): Consent

    // Sprema da je prijavljeni sportas povukao privolu i vraca spremljeni zapis.
    suspend fun withdrawConsent(): Consent
}

enum class ConsentError {
    SESSION_REQUIRED, SERVICE_UNAVAILABLE
}

class ConsentException(val error: ConsentError, cause: Throwable? = null) : Exception(error.name, cause)
