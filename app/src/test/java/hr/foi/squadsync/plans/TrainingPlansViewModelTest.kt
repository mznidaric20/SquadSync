package hr.foi.squadsync.plans

import hr.foi.squadsync.R
import hr.foi.squadsync.auth.MainDispatcherRule
import hr.foi.squadsync.domain.plans.*
import hr.foi.squadsync.ui.plans.TrainingPlansUiState
import hr.foi.squadsync.ui.plans.TrainingPlansViewModel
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
class TrainingPlansViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()
    private val plan = SavedTrainingPlan("plan-a", "Snaga", listOf(PlanExercise("squat", "Čučanj", 3, 10, 40.0)))
    private val repository = ReadingPlanRepository(listOf(plan))
    private val viewModel = TrainingPlansViewModel(repository)

    @Test fun listAndDetailsUseRepositoryResultAndRejectUnknownId() = runTest {
        viewModel.loadPlans()
        runCurrent()
        assertEquals(listOf(plan), viewModel.uiState.value.plans)
        viewModel.openPlan("foreign-plan")
        assertNull(viewModel.uiState.value.selectedPlan)
        viewModel.openPlan(plan.id)
        assertEquals(plan, viewModel.uiState.value.selectedPlan)
        viewModel.closePlan()
        assertNull(viewModel.uiState.value.selectedPlan)
    }

    @Test fun repeatedLoadKeepsSelectionAndRefreshReadsUpdatedStoredData() = runTest {
        viewModel.loadPlans()
        runCurrent()
        viewModel.openPlan(plan.id)
        viewModel.loadPlans()
        runCurrent()
        assertEquals(1, repository.calls)
        repository.plans = listOf(plan.copy(name = "Osvježeni plan"))
        viewModel.loadPlans(force = true)
        runCurrent()
        assertEquals(2, repository.calls)
        assertEquals("Osvježeni plan", viewModel.uiState.value.selectedPlan!!.name)
        repository.plans = emptyList()
        viewModel.loadPlans(force = true)
        runCurrent()
        assertNull(viewModel.uiState.value.selectedPlanId)
        assertTrue(viewModel.uiState.value.hasLoaded)
        assertTrue(viewModel.uiState.value.plans.isEmpty())
    }

    @Test fun failureIsNotAnEmptyListAndCanBeRetried() = runTest {
        repository.fail = true
        viewModel.loadPlans()
        runCurrent()
        assertEquals(R.string.training_plan_request_failed, viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.hasLoaded)
        repository.fail = false
        viewModel.loadPlans(force = true)
        runCurrent()
        assertNull(viewModel.uiState.value.error)
        assertEquals(listOf(plan), viewModel.uiState.value.plans)
    }

    @Test fun lateResponseAfterClosingCannotExposePreviousPlans() = runTest {
        val response = CompletableDeferred<List<SavedTrainingPlan>>()
        val delayed = object : TrainingPlanRepository {
            override suspend fun savePlan(request: SaveTrainingPlanRequest) = request.id
            override suspend fun getPlans() = withContext(NonCancellable) { response.await() }
        }
        val model = TrainingPlansViewModel(delayed)
        model.loadPlans()
        model.loadPlans()
        runCurrent()
        model.onScreenClosed()
        response.complete(listOf(plan))
        runCurrent()
        assertEquals(TrainingPlansUiState(), model.uiState.value)
    }

    @Test fun missingBackendShowsError() {
        val model = TrainingPlansViewModel(null)
        model.loadPlans()
        assertEquals(R.string.training_plan_request_failed, model.uiState.value.error)
        assertFalse(model.uiState.value.hasLoaded)
    }

    @Test fun sessionAndAccessErrorsClearCachedPlansAndSelectionBeforeRetry() = runTest {
        for ((error, message) in listOf(
            TrainingPlanError.SESSION_REQUIRED to R.string.training_plan_session_required,
            TrainingPlanError.ACCESS_DENIED to R.string.training_plan_access_denied
        )) {
            val source = ReadingPlanRepository(listOf(plan))
            val model = TrainingPlansViewModel(source)
            model.loadPlans()
            runCurrent()
            model.openPlan(plan.id)
            assertEquals(plan, model.uiState.value.selectedPlan)
            source.fail = true
            source.error = error
            model.loadPlans(force = true)
            runCurrent()

            val state = model.uiState.value
            assertTrue(state.plans.isEmpty())
            assertNull(state.selectedPlanId)
            assertNull(state.selectedPlan)
            assertFalse(state.hasLoaded)
            assertFalse(state.isLoading)
            assertEquals(message, state.error)

            source.fail = false
            model.loadPlans(force = true)
            runCurrent()
            assertEquals(listOf(plan), model.uiState.value.plans)
            assertNull(model.uiState.value.selectedPlanId)
            assertNull(model.uiState.value.error)
        }
    }

    @Test fun networkErrorKeepsCachedPlanWhileShowingFailedRefresh() = runTest {
        viewModel.loadPlans()
        runCurrent()
        viewModel.openPlan(plan.id)
        repository.fail = true
        viewModel.loadPlans(force = true)
        runCurrent()
        assertEquals(plan, viewModel.uiState.value.selectedPlan)
        assertEquals(listOf(plan), viewModel.uiState.value.plans)
        assertEquals(R.string.training_plan_request_failed, viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.hasLoaded)
    }
}

private class ReadingPlanRepository(var plans: List<SavedTrainingPlan>) : TrainingPlanRepository {
    var calls = 0
    var fail = false
    var error = TrainingPlanError.DATA_UNAVAILABLE
    override suspend fun savePlan(request: SaveTrainingPlanRequest) = request.id
    override suspend fun getPlans(): List<SavedTrainingPlan> {
        calls++
        if (fail) throw TrainingPlanException(error)
        return plans
    }
}
