package hr.foi.squadsync.consent

import hr.foi.squadsync.auth.MainDispatcherRule
import hr.foi.squadsync.domain.consent.Consent
import hr.foi.squadsync.domain.consent.ConsentError
import hr.foi.squadsync.domain.consent.ConsentException
import hr.foi.squadsync.domain.consent.ConsentRepository
import hr.foi.squadsync.ui.consent.ConsentViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

// Lazna izvedba umjesto Supabasea: pamti privolu u varijabli ili baca zadanu gresku.
private class FakeConsentRepository : ConsentRepository {
    var latestConsent: Consent? = null
    var error: ConsentError? = null
    var giveCalls = 0
    var withdrawCalls = 0

    override suspend fun getLatestConsent(): Consent? {
        val currentError = error
        if (currentError != null) {
            throw ConsentException(currentError)
        }
        return latestConsent
    }

    override suspend fun giveConsent(): Consent {
        giveCalls++
        val currentError = error
        if (currentError != null) {
            throw ConsentException(currentError)
        }
        val consent = Consent(isGiven = true, time = "2026-12-06T10:00:00+00:00")
        latestConsent = consent
        return consent
    }

    override suspend fun withdrawConsent(): Consent {
        withdrawCalls++
        val currentError = error
        if (currentError != null) {
            throw ConsentException(currentError)
        }
        val consent = Consent(isGiven = false, time = "2026-12-06T12:00:00+00:00")
        latestConsent = consent
        return consent
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class ConsentViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()
    private val repository = FakeConsentRepository()

    @Test
    fun givenNoConsent_whenLoaded_thenConsentIsNull() = runTest {
        val viewModel = ConsentViewModel(repository)

        viewModel.loadConsent()
        runCurrent()

        assertNull(viewModel.uiState.value.consent)
        assertNull(viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun givenSavedConsent_whenLoaded_thenConsentShown() = runTest {
        repository.latestConsent = Consent(isGiven = true, time = "2026-12-01T08:30:00+00:00")
        val viewModel = ConsentViewModel(repository)

        viewModel.loadConsent()
        runCurrent()

        assertEquals(repository.latestConsent, viewModel.uiState.value.consent)
    }

    @Test
    fun givenServiceUnavailable_whenLoaded_thenErrorShown() = runTest {
        repository.error = ConsentError.SERVICE_UNAVAILABLE
        val viewModel = ConsentViewModel(repository)

        viewModel.loadConsent()
        runCurrent()

        assertEquals(ConsentError.SERVICE_UNAVAILABLE, viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun givenNoConsent_whenConsentGiven_thenSavedConsentShown() = runTest {
        val viewModel = ConsentViewModel(repository)

        viewModel.giveConsent()
        runCurrent()

        assertTrue(viewModel.uiState.value.consent!!.isGiven)
        assertEquals("2026-12-06T10:00:00+00:00", viewModel.uiState.value.consent!!.time)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun givenServiceUnavailable_whenConsentGiven_thenErrorShownAndNoConsent() = runTest {
        repository.error = ConsentError.SERVICE_UNAVAILABLE
        val viewModel = ConsentViewModel(repository)

        viewModel.giveConsent()
        runCurrent()

        assertEquals(ConsentError.SERVICE_UNAVAILABLE, viewModel.uiState.value.error)
        assertNull(viewModel.uiState.value.consent)
    }

    @Test
    fun givenSavingInProgress_whenConsentGivenAgain_thenSavedOnlyOnce() = runTest {
        val viewModel = ConsentViewModel(repository)

        viewModel.giveConsent()
        viewModel.giveConsent()
        runCurrent()

        assertEquals(1, repository.giveCalls)
    }

    @Test
    fun givenGivenConsent_whenConsentWithdrawn_thenWithdrawnConsentShown() = runTest {
        repository.latestConsent = Consent(isGiven = true, time = "2026-12-06T10:00:00+00:00")
        val viewModel = ConsentViewModel(repository)
        viewModel.loadConsent()
        runCurrent()

        viewModel.withdrawConsent()
        runCurrent()

        assertFalse(viewModel.uiState.value.consent!!.isGiven)
        assertEquals("2026-12-06T12:00:00+00:00", viewModel.uiState.value.consent!!.time)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun givenServiceUnavailable_whenConsentWithdrawn_thenErrorShownAndConsentStaysGiven() = runTest {
        repository.latestConsent = Consent(isGiven = true, time = "2026-12-06T10:00:00+00:00")
        val viewModel = ConsentViewModel(repository)
        viewModel.loadConsent()
        runCurrent()
        repository.error = ConsentError.SERVICE_UNAVAILABLE

        viewModel.withdrawConsent()
        runCurrent()

        assertEquals(ConsentError.SERVICE_UNAVAILABLE, viewModel.uiState.value.error)
        assertTrue(viewModel.uiState.value.consent!!.isGiven)
    }

    @Test
    fun givenWithdrawingInProgress_whenConsentWithdrawnAgain_thenSavedOnlyOnce() = runTest {
        val viewModel = ConsentViewModel(repository)

        viewModel.withdrawConsent()
        viewModel.withdrawConsent()
        runCurrent()

        assertEquals(1, repository.withdrawCalls)
    }
}
