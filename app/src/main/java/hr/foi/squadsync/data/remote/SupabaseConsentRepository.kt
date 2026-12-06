package hr.foi.squadsync.data.remote

import hr.foi.squadsync.domain.consent.Consent
import hr.foi.squadsync.domain.consent.ConsentError
import hr.foi.squadsync.domain.consent.ConsentException
import hr.foi.squadsync.domain.consent.ConsentRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CancellationException

class SupabaseConsentRepository(private val client: SupabaseClient) : ConsentRepository {

    override suspend fun getLatestConsent(): Consent? {
        val userId = currentUserId()
        try {
            val rows = client.from("privole").select {
                filter { eq("sportas_id", userId) }
                // Vrijedi zadnja privola, zato uzimamo samo najnoviji red.
                order("vrijeme", Order.DESCENDING)
                limit(1)
            }.decodeList<PrivolaRow>()

            if (rows.isEmpty()) {
                return null
            }
            return Consent(isGiven = rows[0].dana, time = rows[0].vrijeme)
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            throw ConsentException(ConsentError.SERVICE_UNAVAILABLE, exception)
        }
    }

    override suspend fun giveConsent(): Consent {
        return saveConsent(isGiven = true)
    }

    override suspend fun withdrawConsent(): Consent {
        return saveConsent(isGiven = false)
    }

    // Davanje i povlacenje su oboje novi red u tablici, razlikuju se samo po stupcu dana.
    private suspend fun saveConsent(isGiven: Boolean): Consent {
        val userId = currentUserId()
        try {
            val savedRow = client.from("privole")
                .insert(NovaPrivolaRow(sportas_id = userId, dana = isGiven)) {
                    select()
                }
                .decodeSingle<PrivolaRow>()

            return Consent(isGiven = savedRow.dana, time = savedRow.vrijeme)
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            throw ConsentException(ConsentError.SERVICE_UNAVAILABLE, exception)
        }
    }

    // Baza nema zadanu vrijednost za sportas_id, pa id prijavljenog korisnika saljemo sami.
    private suspend fun currentUserId(): String {
        client.auth.awaitInitialization()
        val user = client.auth.currentUserOrNull()
            ?: throw ConsentException(ConsentError.SESSION_REQUIRED)
        return user.id
    }
}
