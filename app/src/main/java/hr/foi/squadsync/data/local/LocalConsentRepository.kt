package hr.foi.squadsync.data.local

import hr.foi.squadsync.domain.consent.Consent
import hr.foi.squadsync.domain.consent.ConsentError
import hr.foi.squadsync.domain.consent.ConsentException
import hr.foi.squadsync.domain.consent.ConsentRepository

// Koristi se kad Supabase nije postavljen. Privole se spremaju samo u Supabase,
// pa bez njega privolu nije moguce ni procitati ni dati.
class LocalConsentRepository : ConsentRepository {

    override suspend fun getLatestConsent(): Consent? {
        throw ConsentException(ConsentError.SERVICE_UNAVAILABLE)
    }

    override suspend fun giveConsent(): Consent {
        throw ConsentException(ConsentError.SERVICE_UNAVAILABLE)
    }

    override suspend fun withdrawConsent(): Consent {
        throw ConsentException(ConsentError.SERVICE_UNAVAILABLE)
    }
}
