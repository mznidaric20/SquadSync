package hr.foi.squadsync.trainings

import hr.foi.squadsync.auth.MainDispatcherRule
import hr.foi.squadsync.domain.trainings.Training
import hr.foi.squadsync.domain.trainings.TrainingError
import hr.foi.squadsync.domain.trainings.TrainingException
import hr.foi.squadsync.domain.trainings.TrainingRepository
import hr.foi.squadsync.ui.trainings.TrainingScheduleViewModel
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TrainingScheduleViewModelTest {
    @get:Rule val dispatcher = MainDispatcherRule()
    private val now = Instant.parse("2026-11-29T10:00:00Z")
    private val first = Training("first", "seniori", now.plusSeconds(3600))
    private val second = Training("second", "seniori", now.plusSeconds(172800))
    private val repository = ScheduleTestRepository()
    private val viewModel = TrainingScheduleViewModel(repository, "seniori")

    @Test fun displaysTheScheduleProvidedByRepository() = runTest {
        repository.trainings = listOf(first, second)
        viewModel.refresh()
        runCurrent()

        assertEquals("seniori", repository.requestedTeamId)
        assertEquals(listOf(first, second), viewModel.uiState.value.trainings)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test fun selectedDateFiltersLoadedTrainingsAndCanBeCleared() = runTest {
        repository.trainings = listOf(first, second)
        viewModel.refresh()
        runCurrent()
        viewModel.selectDate(first.startsAt.atZone(ZoneId.systemDefault()).toLocalDate())

        assertEquals(listOf(first), viewModel.uiState.value.visibleTrainings)
        viewModel.selectDate(null)
        assertEquals(listOf(first, second), viewModel.uiState.value.visibleTrainings)
        assertEquals(1, repository.calls)
    }

    @Test fun failedRefreshRemovesOldTrainingsAndAllowsRetry() = runTest {
        repository.trainings = listOf(first)
        viewModel.refresh()
        runCurrent()
        repository.error = TrainingError.DATA_UNAVAILABLE
        viewModel.refresh()
        runCurrent()

        assertTrue(viewModel.uiState.value.trainings.isEmpty())
        assertEquals(TrainingError.DATA_UNAVAILABLE, viewModel.uiState.value.error)
        repository.error = null
        viewModel.refresh()
        runCurrent()
        assertEquals(listOf(first), viewModel.uiState.value.trainings)
        assertNull(viewModel.uiState.value.error)
    }

    @Test fun missingRepositoryIsReportedAsUnavailable() = runTest {
        val unavailable = TrainingScheduleViewModel(null, "seniori")
        unavailable.refresh()

        assertEquals(TrainingError.DATA_UNAVAILABLE, unavailable.uiState.value.error)
        assertFalse(unavailable.uiState.value.isLoading)
    }

    @Test fun closingScreenCancelsPendingLoadAndDoesNotShowLateTrainings() = runTest {
        repository.trainings = listOf(first)
        repository.gate = CompletableDeferred()
        viewModel.refresh()
        runCurrent()
        assertTrue(viewModel.uiState.value.isLoading)

        viewModel.onScreenClosed()
        repository.gate!!.complete(Unit)
        runCurrent()

        assertTrue(viewModel.uiState.value.trainings.isEmpty())
        assertNull(viewModel.uiState.value.error)
    }

    @Test fun historyFilterReloadsAndSurvivesReturningFromAttendance() = runTest {
        viewModel.selectDate(first.startsAt.atZone(ZoneId.systemDefault()).toLocalDate())
        viewModel.includePastTrainings(true)
        runCurrent()
        assertTrue(repository.requestedIncludePast)
        assertNull(viewModel.uiState.value.selectedDate)
        viewModel.onScreenClosed()
        viewModel.refresh()
        runCurrent()
        assertTrue(repository.requestedIncludePast)
        viewModel.includePastTrainings(false)
        runCurrent()
        assertFalse(repository.requestedIncludePast)
    }

    @Test fun deniedAccessClearsPreviouslyLoadedTrainings() = runTest {
        repository.trainings = listOf(first)
        viewModel.refresh()
        runCurrent()
        repository.error = TrainingError.ACCESS_DENIED
        viewModel.refresh()
        runCurrent()

        assertTrue(viewModel.uiState.value.visibleTrainings.isEmpty())
        assertEquals(TrainingError.ACCESS_DENIED, viewModel.uiState.value.error)
    }
}

private class ScheduleTestRepository : TrainingRepository {
    var trainings = emptyList<Training>()
    var error: TrainingError? = null
    var gate: CompletableDeferred<Unit>? = null
    var requestedTeamId: String? = null
    var calls = 0
    var requestedIncludePast = false

    override suspend fun getTrainings(teamId: String, includePast: Boolean): List<Training> {
        requestedIncludePast = includePast
        requestedTeamId = teamId
        calls++
        gate?.await()
        error?.let { throw TrainingException(it) }
        return trainings
    }

    override suspend fun createTraining(teamId: String, startsAt: LocalDateTime): Training =
        error("Kreiranje nije dio ovog testa")
}
