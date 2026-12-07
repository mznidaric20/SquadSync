package hr.foi.squadsync.plans

import hr.foi.squadsync.R
import hr.foi.squadsync.auth.MainDispatcherRule
import hr.foi.squadsync.domain.plans.PlanExercise
import hr.foi.squadsync.domain.plans.PlanExerciseError
import hr.foi.squadsync.domain.plans.PlanExerciseException
import hr.foi.squadsync.domain.plans.PlanExerciseRepository
import hr.foi.squadsync.ui.plans.TrainingPlanUiState
import hr.foi.squadsync.ui.plans.TrainingPlanViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TrainingPlanViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()
    private val first = PlanExercise("squat", "Čučanj", 3, 10, 40.0)
    private val second = PlanExercise("pushup", "Sklekovi", 4, 12)
    private val repository = FakePlanExerciseRepository(listOf(first, second))

    @Test fun selectedExercisesKeepTheirParametersAndAdditionOrder() = runTest {
        val viewModel = TrainingPlanViewModel(repository)
        viewModel.loadExercises()
        runCurrent()
        viewModel.onNameChange("Trening snage")
        viewModel.addExercise(second.id)
        viewModel.addExercise(first.id)

        val state = viewModel.uiState.value
        assertEquals("Trening snage", state.name)
        assertEquals(listOf(second, first), state.selectedExercises.map { it.exercise })
        assertEquals(40.0, state.selectedExercises.last().exercise.weightKg!!, 0.001)
        assertTrue(state.hasLoaded)
        assertNull(state.error)
    }

    @Test fun repeatedExerciseHasSeparateItemsAndRemovingOneKeepsTheOther() = runTest {
        val viewModel = TrainingPlanViewModel(repository)
        viewModel.loadExercises()
        runCurrent()
        viewModel.addExercise(first.id)
        viewModel.addExercise(first.id)
        val items = viewModel.uiState.value.selectedExercises

        assertNotEquals(items[0].itemId, items[1].itemId)
        viewModel.removeExercise(items[0].itemId)
        assertEquals(listOf(items[1]), viewModel.uiState.value.selectedExercises)
        assertEquals(listOf(first, second), viewModel.uiState.value.availableExercises)
    }

    @Test fun exerciseOutsideTheLoadedBankCannotBeAdded() = runTest {
        val viewModel = TrainingPlanViewModel(repository)
        viewModel.addExercise("foreign-exercise")
        viewModel.loadExercises()
        runCurrent()
        viewModel.addExercise("foreign-exercise")
        assertTrue(viewModel.uiState.value.selectedExercises.isEmpty())
    }

    @Test fun rotationAndRepeatedLoadDoNotSendAnotherRequest() = runTest {
        repository.gate = CompletableDeferred()
        val viewModel = TrainingPlanViewModel(repository)
        viewModel.loadExercises()
        viewModel.loadExercises()
        runCurrent()
        assertEquals(1, repository.calls)
        assertTrue(viewModel.uiState.value.isLoading)
        repository.gate!!.complete(Unit)
        runCurrent()
        viewModel.onNameChange("Sačuvani unos")
        viewModel.addExercise(first.id)
        viewModel.loadExercises()
        runCurrent()
        assertEquals(1, repository.calls)
        assertEquals("Sačuvani unos", viewModel.uiState.value.name)
        assertEquals(1, viewModel.uiState.value.selectedExercises.size)
    }

    @Test fun failedRefreshAndRetryKeepTheDraft() = runTest {
        val viewModel = TrainingPlanViewModel(repository)
        viewModel.loadExercises()
        runCurrent()
        viewModel.onNameChange("Moj plan")
        viewModel.addExercise(first.id)
        repository.error = PlanExerciseException(PlanExerciseError.DATA_UNAVAILABLE)
        viewModel.loadExercises(force = true)
        runCurrent()
        assertEquals(R.string.training_plan_data_unavailable, viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.hasLoaded)
        assertEquals(1, viewModel.uiState.value.selectedExercises.size)
        repository.error = null
        viewModel.loadExercises(force = true)
        runCurrent()
        assertNull(viewModel.uiState.value.error)
        assertEquals("Moj plan", viewModel.uiState.value.name)
        assertEquals(1, viewModel.uiState.value.selectedExercises.size)
        assertEquals(3, repository.calls)
    }

    @Test fun closingTheScreenClearsTheDraft() = runTest {
        val viewModel = TrainingPlanViewModel(repository)
        viewModel.loadExercises()
        runCurrent()
        viewModel.onNameChange("Moj plan")
        viewModel.addExercise(first.id)
        viewModel.onScreenClosed()
        assertEquals(TrainingPlanUiState(), viewModel.uiState.value)
    }

    @Test fun lateResponseFromClosedScreenCannotReplaceNewDraft() = runTest {
        val lateResponse = CompletableDeferred<List<PlanExercise>>()
        var calls = 0
        val source = object : PlanExerciseRepository {
            override suspend fun getExercises(): List<PlanExercise> {
                calls++
                return if (calls == 1) withContext(NonCancellable) { lateResponse.await() } else listOf(second)
            }
        }
        val viewModel = TrainingPlanViewModel(source)
        viewModel.loadExercises()
        runCurrent()
        viewModel.onScreenClosed()
        viewModel.onNameChange("Novi nacrt")
        viewModel.loadExercises()
        runCurrent()
        lateResponse.complete(listOf(first))
        runCurrent()
        assertEquals(listOf(second), viewModel.uiState.value.availableExercises)
        assertEquals("Novi nacrt", viewModel.uiState.value.name)
    }

    @Test fun unavailableBackendIsShownAsErrorInsteadOfEmptyBank() = runTest {
        val viewModel = TrainingPlanViewModel(null)
        viewModel.loadExercises()
        runCurrent()
        assertEquals(R.string.training_plan_data_unavailable, viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.hasLoaded)
        assertFalse(viewModel.uiState.value.isLoading)
    }
}

private class FakePlanExerciseRepository(private val exercises: List<PlanExercise>) : PlanExerciseRepository {
    var calls = 0
    var error: Exception? = null
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun getExercises(): List<PlanExercise> {
        calls++
        gate?.await()
        error?.let { throw it }
        return exercises
    }
}
