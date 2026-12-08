package hr.foi.squadsync.trainings

import hr.foi.squadsync.auth.MainDispatcherRule
import hr.foi.squadsync.domain.trainings.AssignedTraining
import hr.foi.squadsync.domain.trainings.AssignedTrainingError
import hr.foi.squadsync.domain.trainings.AssignedTrainingException
import hr.foi.squadsync.domain.trainings.AssignedTrainingRepository
import hr.foi.squadsync.ui.trainings.AssignedTrainingViewModel
import hr.foi.squadsync.ui.trainings.AssignedTrainingUiState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class AssignedTrainingViewModelTest {

    @get:Rule
    val dispatcher = MainDispatcherRule()

    private val first = AssignedTraining(
        id = "training-1",
        name = "Trening snage",
        teamId = "team-1",
        planId = "plan-1",
        startsAt = Instant.parse("2026-12-10T16:00:00Z")
    )

    private val second = first.copy(
        id = "training-2",
        name = "Kondicijski trening",
        startsAt = Instant.parse("2026-12-12T16:00:00Z")
    )

    private val repository = FakeAssignedTrainingRepository()

    @Test
    fun assignedTrainingsAreLoaded() = runTest {
        repository.trainings = listOf(first, second)
        val viewModel = AssignedTrainingViewModel(repository)
        viewModel.onScreenOpened()

        runCurrent()

        assertEquals(
            listOf(first, second),
            viewModel.uiState.value.trainings
        )
        assertFalse(viewModel.uiState.value.isLoading)
        assertNull(viewModel.uiState.value.error)
    }

    @Test
    fun emptyTrainingListIsHandled() = runTest {
        val viewModel = AssignedTrainingViewModel(repository)
        viewModel.onScreenOpened()

        runCurrent()

        assertTrue(viewModel.uiState.value.trainings.isEmpty())
        assertFalse(viewModel.uiState.value.isLoading)
        assertNull(viewModel.uiState.value.error)
    }

    @Test
    fun trainingDetailsCanBeOpened() = runTest {
        repository.trainings = listOf(first, second)
        val viewModel = AssignedTrainingViewModel(repository)
        viewModel.onScreenOpened()

        runCurrent()
        viewModel.openTraining(first.id)

        assertEquals(
            first,
            viewModel.uiState.value.selectedTraining
        )
    }

    @Test
    fun trainingDetailsCanBeClosed() = runTest {
        repository.trainings = listOf(first)
        val viewModel = AssignedTrainingViewModel(repository)
        viewModel.onScreenOpened()

        runCurrent()
        viewModel.openTraining(first.id)
        viewModel.closeTraining()

        assertNull(viewModel.uiState.value.selectedTraining)
    }

    @Test
    fun unknownTrainingCannotBeOpened() = runTest {
        repository.trainings = listOf(first)
        val viewModel = AssignedTrainingViewModel(repository)
        viewModel.onScreenOpened()

        runCurrent()
        viewModel.openTraining("unknown")

        assertNull(viewModel.uiState.value.selectedTraining)
    }

    @Test
    fun loadingErrorIsHandled() = runTest {
        repository.error = AssignedTrainingError.DATA_UNAVAILABLE
        val viewModel = AssignedTrainingViewModel(repository)
        viewModel.onScreenOpened()

        runCurrent()

        assertEquals(
            AssignedTrainingError.DATA_UNAVAILABLE,
            viewModel.uiState.value.error
        )
        assertFalse(viewModel.uiState.value.isLoading)
        assertTrue(viewModel.uiState.value.trainings.isEmpty())
    }

    @Test
    fun successfulReloadClearsError() = runTest {
        repository.error = AssignedTrainingError.DATA_UNAVAILABLE
        val viewModel = AssignedTrainingViewModel(repository)
        viewModel.onScreenOpened()

        runCurrent()

        repository.error = null
        repository.trainings = listOf(first)

        viewModel.loadTrainings()
        runCurrent()

        assertNull(viewModel.uiState.value.error)
        assertEquals(
            listOf(first),
            viewModel.uiState.value.trainings
        )
    }

    @Test
    fun reloadRemovesUnavailableSelectedTraining() = runTest {
        repository.trainings = listOf(first)
        val viewModel = AssignedTrainingViewModel(repository)
        viewModel.onScreenOpened()

        runCurrent()
        viewModel.openTraining(first.id)

        repository.trainings = emptyList()
        viewModel.loadTrainings()
        runCurrent()

        assertNull(viewModel.uiState.value.selectedTrainingId)
    }

    @Test
    fun duplicateLoadingRequestsArePrevented() = runTest {
        repository.gate = CompletableDeferred()
        val viewModel = AssignedTrainingViewModel(repository)
        viewModel.onScreenOpened()

        runCurrent()
        viewModel.loadTrainings()
        viewModel.loadTrainings()

        assertEquals(1, repository.calls)

        repository.gate?.complete(Unit)
        runCurrent()
    }

    @Test
    fun clearResetsStateAndCancelsLoading() = runTest {
        repository.trainings = listOf(first)
        repository.gate = CompletableDeferred()

        val viewModel = AssignedTrainingViewModel(repository)
        viewModel.onScreenOpened()

        runCurrent()
        viewModel.clear()

        repository.gate?.complete(Unit)
        runCurrent()

        assertEquals(
            AssignedTrainingUiState(),
            viewModel.uiState.value
        )
    }

    @Test
    fun trainingLoadingStartsOnlyWhenScreenIsOpened() = runTest {
        val viewModel = AssignedTrainingViewModel(repository)

        runCurrent()

        assertEquals(0, repository.calls)

        viewModel.onScreenOpened()
        runCurrent()

        assertEquals(1, repository.calls)
    }

    @Test
    fun repeatedScreenOpeningDoesNotDuplicateRequests() = runTest {
        val viewModel = AssignedTrainingViewModel(repository)

        viewModel.onScreenOpened()
        runCurrent()

        viewModel.onScreenOpened()
        runCurrent()

        assertEquals(1, repository.calls)
    }

    @Test
    fun reopeningScreenAfterClearLoadsFreshTrainings() = runTest {
        repository.trainings = listOf(first)

        val viewModel = AssignedTrainingViewModel(repository)

        viewModel.onScreenOpened()
        runCurrent()

        viewModel.clear()

        repository.trainings = listOf(second)

        viewModel.onScreenOpened()
        runCurrent()

        assertEquals(2, repository.calls)
        assertEquals(
            listOf(second),
            viewModel.uiState.value.trainings
        )
    }



    private class FakeAssignedTrainingRepository :
        AssignedTrainingRepository {

        var trainings = emptyList<AssignedTraining>()
        var error: AssignedTrainingError? = null
        var gate: CompletableDeferred<Unit>? = null
        var calls = 0

        override suspend fun getAssignedTrainings():
                List<AssignedTraining> {

            calls++
            gate?.await()

            error?.let {
                throw AssignedTrainingException(it)
            }

            return trainings
        }
    }
}
