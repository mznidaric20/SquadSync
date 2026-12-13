package hr.foi.squadsync.trainings

import hr.foi.squadsync.auth.MainDispatcherRule
import hr.foi.squadsync.R
import hr.foi.squadsync.domain.trainings.Training
import hr.foi.squadsync.domain.trainings.TrainingError
import hr.foi.squadsync.domain.trainings.TrainingException
import hr.foi.squadsync.domain.trainings.TrainingRepository
import hr.foi.squadsync.ui.trainings.CreateTrainingViewModel
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CreateTrainingViewModelTest {
    @get:Rule val dispatcher = MainDispatcherRule()
    private val repository = FakeTrainingRepository()
    private val now = LocalDateTime.of(2026, 11, 28, 12, 0)
    private val date = LocalDate.of(2026, 11, 29)
    private val time = LocalTime.of(18, 30)
    private val viewModel = CreateTrainingViewModel(repository, "seniori", { now })

    @Test fun missingDateOrTimeShowsErrorWithoutSaving() = runTest {
        viewModel.createTraining()
        assertEquals(R.string.training_date_time_required, viewModel.uiState.value.error)

        viewModel.onDateChange(date)
        viewModel.createTraining()
        runCurrent()

        assertEquals(R.string.training_date_time_required, viewModel.uiState.value.error)
        assertEquals(0, repository.calls)
    }

    @Test fun validFormSendsSelectedTeamDateAndTime() = runTest {
        fillForm()
        viewModel.createTraining()
        runCurrent()

        assertEquals("seniori", repository.savedTeamId)
        assertEquals(LocalDateTime.of(date, time), repository.savedStart)
        assertTrue(viewModel.uiState.value.isCreated)
        assertFalse(viewModel.uiState.value.isSaving)
    }

    @Test fun pastTimeIsRejectedBeforeCallingRepository() = runTest {
        fillForm()
        viewModel.onDateChange(date.minusDays(2))
        viewModel.createTraining()
        runCurrent()

        assertEquals(R.string.training_invalid_time, viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.isCreated)
        assertEquals(0, repository.calls)
    }

    @Test fun repeatedClicksWhileSavingOrAfterSuccessDoNotCreateAnotherTraining() = runTest {
        repository.gate = CompletableDeferred()
        fillForm()
        viewModel.createTraining()
        viewModel.createTraining()
        runCurrent()
        assertTrue(viewModel.uiState.value.isSaving)
        assertEquals(1, repository.calls)

        repository.gate!!.complete(Unit)
        runCurrent()
        viewModel.createTraining()
        runCurrent()

        assertEquals(1, repository.calls)
        assertTrue(viewModel.uiState.value.isCreated)
    }

    @Test fun failedSaveKeepsFormAndAllowsRetry() = runTest {
        repository.error = TrainingError.DATA_UNAVAILABLE
        fillForm()
        viewModel.createTraining()
        runCurrent()

        assertEquals(date, viewModel.uiState.value.date)
        assertEquals(time, viewModel.uiState.value.time)
        assertEquals(R.string.training_data_unavailable, viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.isSaving)
        assertFalse(viewModel.uiState.value.isCreated)

        repository.error = null
        viewModel.createTraining()
        runCurrent()

        assertEquals(2, repository.calls)
        assertNull(viewModel.uiState.value.error)
        assertTrue(viewModel.uiState.value.isCreated)
    }

    private fun fillForm() {
        viewModel.onDateChange(date)
        viewModel.onTimeChange(time)
    }

    @Test fun unavailableStorageKeepsFormAndDoesNotReportSuccess() = runTest {
        val withoutStorage = CreateTrainingViewModel(null, "seniori", { now })
        withoutStorage.onDateChange(date)
        withoutStorage.onTimeChange(time)
        withoutStorage.createTraining()
        runCurrent()

        assertEquals(date, withoutStorage.uiState.value.date)
        assertEquals(time, withoutStorage.uiState.value.time)
        assertEquals(R.string.training_storage_unavailable, withoutStorage.uiState.value.error)
        assertFalse(withoutStorage.uiState.value.isCreated)
        assertFalse(withoutStorage.uiState.value.isSaving)
    }

    @Test fun closingCompletedFormClearsItAndAllowsAnotherTraining() = runTest {
        fillForm()
        viewModel.createTraining()
        runCurrent()
        assertTrue(viewModel.uiState.value.isCreated)

        viewModel.onScreenClosed()
        assertNull(viewModel.uiState.value.date)
        assertNull(viewModel.uiState.value.time)
        assertFalse(viewModel.uiState.value.isCreated)

        fillForm()
        viewModel.createTraining()
        runCurrent()
        assertEquals(2, repository.calls)
    }

    @Test fun closingFormCancelsPendingSaveAndClearsItsState() = runTest {
        repository.gate = CompletableDeferred()
        fillForm()
        viewModel.createTraining()
        runCurrent()

        viewModel.onScreenClosed()
        repository.gate!!.complete(Unit)
        runCurrent()

        assertNull(viewModel.uiState.value.date)
        assertNull(viewModel.uiState.value.time)
        assertFalse(viewModel.uiState.value.isSaving)
        assertFalse(viewModel.uiState.value.isCreated)
        assertNull(repository.savedTeamId)
    }

    @Test fun choicesCannotChangeWhileSaving() = runTest {
        repository.gate = CompletableDeferred()
        fillForm()
        viewModel.createTraining()
        runCurrent()

        viewModel.onDateChange(date.plusDays(1))
        viewModel.onTimeChange(time.plusHours(1))
        assertEquals(date, viewModel.uiState.value.date)
        assertEquals(time, viewModel.uiState.value.time)

        viewModel.onScreenClosed()
        runCurrent()
    }

    @Test fun lateResponseFromClosedFormDoesNotChangeTheNextFormsInputs() = runTest {
        // Simuliramo zahtjev koji se dovrši i nakon što smo napustili obrazac.
        repository.gate = CompletableDeferred()
        repository.ignoreCancellation = true
        fillForm()
        viewModel.createTraining()
        runCurrent()

        viewModel.onScreenClosed()
        val nextDate = date.plusDays(1)
        val nextTime = time.plusHours(1)
        viewModel.onDateChange(nextDate)
        viewModel.onTimeChange(nextTime)

        repository.gate!!.complete(Unit)
        runCurrent()

        assertEquals("seniori", repository.savedTeamId)
        assertEquals(nextDate, viewModel.uiState.value.date)
        assertEquals(nextTime, viewModel.uiState.value.time)
        assertFalse(viewModel.uiState.value.isCreated)
        assertFalse(viewModel.uiState.value.isSaving)
        assertNull(viewModel.uiState.value.error)
    }
}

private class FakeTrainingRepository : TrainingRepository {
    var calls = 0
    var savedTeamId: String? = null
    var savedStart: LocalDateTime? = null
    var error: TrainingError? = null
    var gate: CompletableDeferred<Unit>? = null
    var ignoreCancellation = false

    override suspend fun createTraining(teamId: String, startsAt: LocalDateTime): Training {
        calls++
        if (ignoreCancellation) {
            try {
                withContext(NonCancellable) { gate?.await() }
            } catch (_: CancellationException) {
                // Samo testni izvor namjerno vraća zakašnjeli rezultat.
            }
        } else {
            gate?.await()
        }
        error?.let { throw TrainingException(it) }
        savedTeamId = teamId
        savedStart = startsAt
        return Training("test-training", teamId, startsAt.toInstant(ZoneOffset.UTC))
    }

    override suspend fun getTrainings(teamId: String, includePast: Boolean): List<Training> = emptyList()
}
