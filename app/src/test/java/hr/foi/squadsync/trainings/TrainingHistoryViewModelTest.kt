package hr.foi.squadsync.trainings

import hr.foi.squadsync.auth.MainDispatcherRule
import hr.foi.squadsync.domain.trainings.AssignedTrainingError
import hr.foi.squadsync.domain.trainings.AssignedTrainingException
import hr.foi.squadsync.domain.trainings.TrainingHistoryEntry
import hr.foi.squadsync.domain.trainings.TrainingHistoryExercise
import hr.foi.squadsync.domain.trainings.ExerciseResultValues
import hr.foi.squadsync.domain.trainings.TrainingHistoryRepository
import hr.foi.squadsync.ui.trainings.TrainingHistoryUiState
import hr.foi.squadsync.ui.trainings.TrainingHistoryViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class TrainingHistoryViewModelTest {
    @get:Rule val dispatcher = MainDispatcherRule()

    private val newest = TrainingHistoryEntry("a", "Snaga", Instant.parse("2026-12-10T12:00:00Z"))
    private val entries = listOf(newest, newest.copy(id = "b", startsAt = newest.startsAt.minusSeconds(3600)))
    private var calls = 0
    private val exercises = listOf(TrainingHistoryExercise("item", "Squat", ExerciseResultValues(rpe = 7)))
    private val requestedIds = mutableListOf<String>()
    private var loadDetails: suspend () -> List<TrainingHistoryExercise> = { exercises }
    private var load: suspend () -> List<TrainingHistoryEntry> = { entries }
    private val model = TrainingHistoryViewModel(object : TrainingHistoryRepository {
        override suspend fun getTrainingHistory(): List<TrainingHistoryEntry> {
            calls++
            return load()
        }

        override suspend fun getHistoryExercises(trainingId: String): List<TrainingHistoryExercise> {
            requestedIds += trainingId
            return loadDetails()
        }
    })

    private val content get() = model.uiState.value as TrainingHistoryUiState.Content

    @Test
    fun detailsSurviveReopeningAndBackRestoresListWithoutReloading() = runTest {
        model.onScreenOpened()
        runCurrent()
        model.openDetails("unknown")
        val gate = CompletableDeferred<Unit>()
        loadDetails = { gate.await(); exercises }
        model.openDetails("b")
        model.openDetails("b")
        model.onScreenOpened()
        runCurrent()
        assertEquals(entries.last(), content.details?.entry)
        assertEquals(null, content.details?.exercises)
        gate.complete(Unit)
        runCurrent()
        model.onScreenOpened()
        runCurrent()
        assertEquals(exercises, content.details?.exercises)
        model.closeDetails()
        assertEquals(TrainingHistoryUiState.Content(entries), model.uiState.value)
        assertEquals(listOf("b"), requestedIds)
        assertEquals(1, calls)
    }

    @Test
    fun failedDetailsCanRetryWithoutReloadingHistory() = runTest {
        model.onScreenOpened()
        runCurrent()
        loadDetails = { throw AssignedTrainingException(AssignedTrainingError.ACCESS_DENIED) }
        model.openDetails("a")
        runCurrent()
        assertEquals(AssignedTrainingError.ACCESS_DENIED, content.details?.error)
        loadDetails = { exercises }
        model.openDetails("a")
        runCurrent()
        assertEquals(exercises, content.details?.exercises)
        assertEquals(null, content.details?.error)
        assertEquals(1, calls)
    }

    @Test
    fun detailsTimeoutAllowsRetryWithoutReloadingTheList() = runTest {
        model.onScreenOpened()
        runCurrent()
        loadDetails = { withTimeout(0L) { exercises } }
        model.openDetails("a")
        runCurrent()
        assertEquals(AssignedTrainingError.DATA_UNAVAILABLE, content.details?.error)
        loadDetails = { exercises }
        model.openDetails("a")
        runCurrent()
        assertEquals(exercises, content.details?.exercises)
        assertEquals(1, calls)
    }

    @Test
    fun closingDuringLoadPreventsLateDetailsFromReplacingNextSelection() = runTest {
        model.onScreenOpened()
        runCurrent()
        val gate = CompletableDeferred<Unit>()
        loadDetails = { gate.await(); emptyList() }
        model.openDetails("a")
        runCurrent()
        model.closeDetails()
        loadDetails = { exercises }
        model.openDetails("b")
        gate.complete(Unit)
        runCurrent()
        assertEquals("b", content.details?.entry?.id)
        assertEquals(exercises, content.details?.exercises)
    }

    @Test
    fun reopeningDuringAndAfterLoadingKeepsOneRequestAndRepositoryOrder() = runTest {
        val gate = CompletableDeferred<Unit>()
        load = { gate.await(); entries }
        model.onScreenOpened()
        runCurrent()
        model.onScreenOpened()
        model.reload()
        assertEquals(TrainingHistoryUiState.Loading, model.uiState.value)
        gate.complete(Unit)
        runCurrent()
        model.onScreenOpened()
        runCurrent()
        assertEquals(1, calls)
        assertEquals(TrainingHistoryUiState.Content(entries), model.uiState.value)
    }

    @Test
    fun emptyHistoryCanBeRefreshed() = runTest {
        load = { emptyList() }
        model.onScreenOpened()
        runCurrent()
        assertEquals(TrainingHistoryUiState.Content(emptyList()), model.uiState.value)
        load = { entries }
        model.reload()
        runCurrent()
        assertEquals(TrainingHistoryUiState.Content(entries), model.uiState.value)
    }

    @Test
    fun preservesRepositoryErrorAndAllowsRetry() = runTest {
        load = { throw AssignedTrainingException(AssignedTrainingError.SESSION_REQUIRED) }
        model.onScreenOpened()
        runCurrent()
        assertEquals(TrainingHistoryUiState.Error(AssignedTrainingError.SESSION_REQUIRED), model.uiState.value)
        load = { entries }
        model.reload()
        runCurrent()
        assertEquals(TrainingHistoryUiState.Content(entries), model.uiState.value)
    }

    @Test
    fun unexpectedFailureShowsUnavailable() = runTest {
        load = { error("Offline") }
        model.onScreenOpened()
        runCurrent()
        assertEquals(TrainingHistoryUiState.Error(AssignedTrainingError.DATA_UNAVAILABLE), model.uiState.value)
    }

    @Test
    fun repositoryTimeoutAllowsRetryWhileScreenRemainsOpen() = runTest {
        load = { withTimeout(0L) { entries } }
        model.onScreenOpened()
        runCurrent()
        assertEquals(TrainingHistoryUiState.Error(AssignedTrainingError.DATA_UNAVAILABLE), model.uiState.value)
        load = { entries }
        model.reload()
        runCurrent()
        assertEquals(TrainingHistoryUiState.Content(entries), model.uiState.value)
    }

    @Test
    fun leavingCancelsLoadAndNextVisitFetchesFreshData() = runTest {
        val gate = CompletableDeferred<Unit>()
        load = { gate.await(); entries }
        model.onScreenOpened()
        runCurrent()
        model.clear()
        gate.complete(Unit)
        runCurrent()
        assertEquals(TrainingHistoryUiState.Loading, model.uiState.value)
        load = { emptyList() }
        model.onScreenOpened()
        runCurrent()
        assertEquals(2, calls)
        assertEquals(TrainingHistoryUiState.Content(emptyList()), model.uiState.value)
    }
}
