package hr.foi.squadsync

import hr.foi.squadsync.data.local.LocalConsentRepository
import hr.foi.squadsync.domain.consent.ConsentError
import hr.foi.squadsync.domain.consent.ConsentException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class LocalConsentRepositoryTest {

    @Test
    fun givenLocalRepository_whenGettingLatestConsent_thenServiceUnavailableError() = runTest {
        val repository = LocalConsentRepository()
        var error: ConsentError? = null

        try {
            repository.getLatestConsent()
        } catch (exception: ConsentException) {
            error = exception.error
        }

        assertEquals(ConsentError.SERVICE_UNAVAILABLE, error)
    }

    @Test
    fun givenLocalRepository_whenGivingConsent_thenServiceUnavailableError() = runTest {
        val repository = LocalConsentRepository()
        var error: ConsentError? = null

        try {
            repository.giveConsent()
        } catch (exception: ConsentException) {
            error = exception.error
        }

        assertEquals(ConsentError.SERVICE_UNAVAILABLE, error)
    }

    @Test
    fun givenLocalRepository_whenWithdrawingConsent_thenServiceUnavailableError() = runTest {
        val repository = LocalConsentRepository()
        var error: ConsentError? = null

        try {
            repository.withdrawConsent()
        } catch (exception: ConsentException) {
            error = exception.error
        }

        assertEquals(ConsentError.SERVICE_UNAVAILABLE, error)
    }
}
