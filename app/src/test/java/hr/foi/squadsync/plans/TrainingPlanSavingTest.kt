package hr.foi.squadsync.plans

import hr.foi.squadsync.R
import hr.foi.squadsync.auth.MainDispatcherRule
import hr.foi.squadsync.domain.plans.*
import hr.foi.squadsync.ui.plans.TrainingPlanViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.withContext
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TrainingPlanSavingTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()
    private val exercise = PlanExercise("squat", "Čučanj", 3, 10, 40.0)
    private var loadError: PlanExerciseException? = null
    private val bank = object : PlanExerciseRepository {
        override suspend fun getExercises(): List<PlanExercise> {
            loadError?.let { throw it }
            return listOf(exercise)
        }
    }
    private val repository = SavingPlanRepository()
    private val viewModel = TrainingPlanViewModel(bank, repository)

    @Test fun savedPlanContainsTrimmedNameRepeatedExercisesAndParameters() = runTest {
        prepareDraft()
        viewModel.addExercise(exercise.id)
        viewModel.savePlan()
        runCurrent()
        val request = repository.requests.single()
        assertEquals("Moj plan", request.name)
        assertEquals(listOf(exercise, exercise), request.exercises)
        assertEquals(request.id, viewModel.uiState.value.savedPlanId)
        viewModel.savePlan()
        assertEquals(1, repository.requests.size)
    }

    @Test fun invalidDraftIsNotSentToRepository() = runTest {
        viewModel.loadExercises()
        runCurrent()
        viewModel.savePlan()
        assertEquals(R.string.training_plan_name_required, viewModel.uiState.value.saveError)
        viewModel.onNameChange("Plan")
        viewModel.savePlan()
        assertEquals(R.string.training_plan_exercises_required, viewModel.uiState.value.saveError)
        assertTrue(repository.requests.isEmpty())
    }

    @Test fun savingWaitsForSuccessfulExerciseLoadAndRetryKeepsDraft() = runTest {
        viewModel.savePlan()
        assertTrue(repository.requests.isEmpty())
        prepareDraft()
        loadError = PlanExerciseException(PlanExerciseError.DATA_UNAVAILABLE)
        viewModel.loadExercises(force = true)
        viewModel.savePlan()
        runCurrent()
        viewModel.savePlan()
        runCurrent()

        assertTrue(repository.requests.isEmpty())
        assertFalse(viewModel.uiState.value.canSave)
        assertEquals(R.string.training_plan_data_unavailable, viewModel.uiState.value.error)
        assertEquals("  Moj plan  ", viewModel.uiState.value.name)
        assertEquals(listOf(exercise), viewModel.uiState.value.selectedExercises.map { it.exercise })

        loadError = null
        viewModel.loadExercises(force = true)
        runCurrent()
        assertTrue(viewModel.uiState.value.canSave)
        viewModel.savePlan()
        runCurrent()
        assertEquals("Moj plan", repository.requests.single().name)
        assertNotNull(viewModel.uiState.value.savedPlanId)
    }

    @Test fun savingBlocksDuplicateRequestAndDraftChanges() = runTest {
        prepareDraft()
        repository.gate = CompletableDeferred()
        viewModel.savePlan()
        runCurrent()
        viewModel.savePlan()
        viewModel.onNameChange("Drugi naziv")
        viewModel.addExercise(exercise.id)
        viewModel.removeExercise(1)
        assertTrue(viewModel.uiState.value.isSaving)
        assertEquals("  Moj plan  ", viewModel.uiState.value.name)
        assertEquals(1, viewModel.uiState.value.selectedExercises.size)
        assertEquals(1, repository.requests.size)
        repository.gate!!.complete(Unit)
        runCurrent()
        assertFalse(viewModel.uiState.value.isSaving)
        assertNotNull(viewModel.uiState.value.savedPlanId)
    }

    @Test fun failureKeepsDraftAndRetryUsesSameIdUntilDraftIsChanged() = runTest {
        prepareDraft()
        repository.fail = true
        viewModel.savePlan()
        runCurrent()
        assertEquals(R.string.training_plan_request_failed, viewModel.uiState.value.saveError)
        assertEquals(1, viewModel.uiState.value.selectedExercises.size)
        viewModel.savePlan()
        runCurrent()
        assertEquals(repository.requests[0], repository.requests[1])
        viewModel.onNameChange("Promijenjeni plan")
        repository.fail = false
        viewModel.savePlan()
        runCurrent()
        assertNotEquals(repository.requests[0].id, repository.requests[2].id)
        assertNotNull(viewModel.uiState.value.savedPlanId)
        assertNull(viewModel.uiState.value.saveError)
    }

    @Test fun responseAfterLeavingScreenDoesNotAffectNewDraft() = runTest {
        val response = CompletableDeferred<String>()
        val delayed = object : TrainingPlanRepository {
            override suspend fun getPlans() = emptyList<SavedTrainingPlan>()
            override suspend fun savePlan(request: SaveTrainingPlanRequest): String =
                withContext(NonCancellable) { response.await() }
        }
        val model = TrainingPlanViewModel(bank, delayed)
        model.loadExercises()
        runCurrent()
        model.onNameChange("Stari plan")
        model.addExercise(exercise.id)
        model.savePlan()
        runCurrent()
        model.onScreenClosed()
        model.onNameChange("Novi nacrt")
        response.complete("old-id")
        runCurrent()
        assertEquals("Novi nacrt", model.uiState.value.name)
        assertNull(model.uiState.value.savedPlanId)
        assertFalse(model.uiState.value.isSaving)
    }

    private fun TestScope.prepareDraft() {
        viewModel.loadExercises()
        runCurrent()
        viewModel.onNameChange("  Moj plan  ")
        viewModel.addExercise(exercise.id)
    }
}

private class SavingPlanRepository : TrainingPlanRepository {
    override suspend fun getPlans() = emptyList<SavedTrainingPlan>()
    val requests = mutableListOf<SaveTrainingPlanRequest>()
    var fail = false
    var gate: CompletableDeferred<Unit>? = null
    override suspend fun savePlan(request: SaveTrainingPlanRequest): String {
        requests += request
        gate?.await()
        if (fail) throw TrainingPlanException(TrainingPlanError.DATA_UNAVAILABLE)
        return request.id
    }
}
