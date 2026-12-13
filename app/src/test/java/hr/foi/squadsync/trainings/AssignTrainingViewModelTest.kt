package hr.foi.squadsync.trainings

import hr.foi.squadsync.auth.MainDispatcherRule
import hr.foi.squadsync.domain.trainings.TrainingAssignment
import hr.foi.squadsync.domain.trainings.TrainingAssignmentError
import hr.foi.squadsync.domain.trainings.TrainingAssignmentException
import hr.foi.squadsync.domain.trainings.TrainingAssignmentRepository
import hr.foi.squadsync.domain.trainings.TrainingParticipant
import hr.foi.squadsync.domain.trainings.TrainingPlan
import hr.foi.squadsync.ui.trainings.AssignTrainingViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AssignTrainingViewModelTest {

    @get:Rule
    val dispatcher = MainDispatcherRule()

    private val repository = FakeAssignmentRepository()

    private fun createViewModel() =
        AssignTrainingViewModel(
            repository = repository,
            trainingId = "training-1",
            teamId = "team-1"
        )

    @Test
    fun loadsPlansAndAthletes() = runTest {
        val viewModel = createViewModel()
        runCurrent()

        val state = viewModel.uiState.value

        assertEquals(repository.plans, state.plans)
        assertEquals(repository.athletes, state.athletes)
        assertFalse(state.isLoading)
        assertNull(state.error)
    }

    @Test
    fun duplicateLoadingIsPrevented() = runTest {
        val gate = CompletableDeferred<Unit>()
        repository.loadGate = gate

        val viewModel = createViewModel()
        runCurrent()

        viewModel.loadData()
        viewModel.loadData()
        runCurrent()

        assertEquals(1, repository.loadCalls)
        assertTrue(viewModel.uiState.value.isLoading)

        gate.complete(Unit)
        runCurrent()

        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals(1, repository.loadCalls)
    }

    @Test
    fun failedLoadingIsDistinguishedFromEmptyData() = runTest {
        repository.loadError = TrainingAssignmentError.DATA_UNAVAILABLE

        val viewModel = createViewModel()
        runCurrent()

        val state = viewModel.uiState.value

        assertFalse(state.hasLoadedData)
        assertFalse(state.isLoading)
        assertFalse(state.canAssign)
        assertEquals(
            TrainingAssignmentError.DATA_UNAVAILABLE,
            state.error
        )

        repository.loadError = null

        viewModel.loadData()
        runCurrent()

        assertTrue(viewModel.uiState.value.hasLoadedData)
        assertNull(viewModel.uiState.value.error)
    }

    @Test
    fun successfullyLoadedEmptyListsAreNotAnError() = runTest {
        repository.plans = emptyList()
        repository.athletes = emptyList()

        val viewModel = createViewModel()
        runCurrent()

        val state = viewModel.uiState.value

        assertTrue(state.hasLoadedData)
        assertFalse(state.isLoading)
        assertTrue(state.plans.isEmpty())
        assertTrue(state.athletes.isEmpty())
        assertFalse(state.canAssign)
        assertNull(state.error)
    }

    @Test
    fun assignmentRequiresPlanAndAthletes() = runTest {
        val viewModel = createViewModel()
        runCurrent()

        assertFalse(viewModel.uiState.value.canAssign)

        viewModel.selectPlan("plan-1")

        assertFalse(viewModel.uiState.value.canAssign)

        viewModel.toggleAthlete("athlete-1")

        assertTrue(viewModel.uiState.value.canAssign)
    }

    @Test
    fun invalidPlanCannotBeSelected() = runTest {
        val viewModel = createViewModel()
        runCurrent()

        viewModel.selectPlan("unknown-plan")

        assertNull(viewModel.uiState.value.selectedPlanId)
    }

    @Test
    fun individualAthleteCanBeSelectedAndDeselected() = runTest {
        val viewModel = createViewModel()
        runCurrent()

        viewModel.toggleAthlete("athlete-1")

        assertEquals(
            setOf("athlete-1"),
            viewModel.uiState.value.selectedAthleteIds
        )

        viewModel.toggleAthlete("athlete-1")

        assertTrue(
            viewModel.uiState.value.selectedAthleteIds.isEmpty()
        )
    }

    @Test
    fun unknownAthleteCannotBeSelected() = runTest {
        val viewModel = createViewModel()
        runCurrent()

        viewModel.toggleAthlete("unknown-athlete")

        assertTrue(
            viewModel.uiState.value.selectedAthleteIds.isEmpty()
        )
    }

    @Test
    fun entireTeamCanBeSelectedAndDeselected() = runTest {
        val viewModel = createViewModel()
        runCurrent()

        viewModel.toggleAllAthletes()

        assertEquals(
            setOf("athlete-1", "athlete-2", "athlete-3"),
            viewModel.uiState.value.selectedAthleteIds
        )

        assertTrue(
            viewModel.uiState.value.allAthletesSelected
        )

        viewModel.toggleAllAthletes()

        assertTrue(
            viewModel.uiState.value.selectedAthleteIds.isEmpty()
        )
    }

    @Test
    fun alreadyAssignedAthletesCannotBeSelectedAgain() = runTest {
        repository.assignedIds = listOf("athlete-1")

        val viewModel = createViewModel()
        runCurrent()

        viewModel.toggleAthlete("athlete-1")

        assertTrue(
            viewModel.uiState.value.selectedAthleteIds.isEmpty()
        )
    }

    @Test
    fun selectAllExcludesAlreadyAssignedAthletes() = runTest {
        repository.assignedIds = listOf("athlete-1")

        val viewModel = createViewModel()
        runCurrent()

        viewModel.toggleAllAthletes()

        assertEquals(
            setOf("athlete-2", "athlete-3"),
            viewModel.uiState.value.selectedAthleteIds
        )
    }

    @Test
    fun existingPlanIsAutomaticallySelected() = runTest {
        repository.assignedPlanId = "plan-1"

        val viewModel = createViewModel()
        runCurrent()

        assertEquals(
            "plan-1",
            viewModel.uiState.value.selectedPlanId
        )

        assertEquals(
            "plan-1",
            viewModel.uiState.value.assignedPlanId
        )
    }

    @Test
    fun existingPlanCannotBeChanged() = runTest {
        repository.assignedPlanId = "plan-1"

        val viewModel = createViewModel()
        runCurrent()

        viewModel.selectPlan("plan-2")

        assertEquals(
            "plan-1",
            viewModel.uiState.value.selectedPlanId
        )
    }

    @Test
    fun validAssignmentSendsCorrectData() = runTest {
        val viewModel = createViewModel()
        runCurrent()

        viewModel.selectPlan("plan-1")
        viewModel.toggleAthlete("athlete-2")
        viewModel.assignTraining()

        runCurrent()

        assertEquals(
            TrainingAssignment(
                trainingId = "training-1",
                teamId = "team-1",
                planId = "plan-1",
                athleteIds = listOf("athlete-2")
            ),
            repository.savedAssignments.single()
        )

        assertTrue(viewModel.uiState.value.isSuccess)
        assertFalse(viewModel.uiState.value.isSaving)

        assertTrue(
            "athlete-2" in
                    viewModel.uiState.value.assignedAthleteIds
        )
    }

    @Test
    fun invalidAssignmentIsNotSaved() = runTest {
        val viewModel = createViewModel()
        runCurrent()

        viewModel.assignTraining()
        runCurrent()

        assertTrue(repository.savedAssignments.isEmpty())
        assertFalse(viewModel.uiState.value.isSuccess)
    }

    @Test
    fun repeatedClicksDoNotCreateDuplicateAssignments() = runTest {
        repository.saveGate = CompletableDeferred()

        val viewModel = createViewModel()
        runCurrent()

        viewModel.selectPlan("plan-1")
        viewModel.toggleAthlete("athlete-1")

        viewModel.assignTraining()
        viewModel.assignTraining()
        runCurrent()

        assertEquals(1, repository.saveCalls)
        assertTrue(viewModel.uiState.value.isSaving)

        repository.saveGate!!.complete(Unit)
        runCurrent()

        viewModel.assignTraining()
        runCurrent()

        assertEquals(1, repository.saveCalls)
        assertTrue(viewModel.uiState.value.isSuccess)
    }

    @Test
    fun selectionCannotChangeWhileSaving() = runTest {
        repository.saveGate = CompletableDeferred()

        val viewModel = createViewModel()
        runCurrent()

        viewModel.selectPlan("plan-1")
        viewModel.toggleAthlete("athlete-1")
        viewModel.assignTraining()
        runCurrent()

        viewModel.selectPlan("plan-2")
        viewModel.toggleAthlete("athlete-2")
        viewModel.toggleAllAthletes()

        assertEquals(
            "plan-1",
            viewModel.uiState.value.selectedPlanId
        )

        assertEquals(
            setOf("athlete-1"),
            viewModel.uiState.value.selectedAthleteIds
        )

        repository.saveGate!!.complete(Unit)
        runCurrent()
    }

    @Test
    fun failedLoadingCanBeRetried() = runTest {
        repository.loadError =
            TrainingAssignmentError.DATA_UNAVAILABLE

        val viewModel = createViewModel()
        runCurrent()

        assertEquals(
            TrainingAssignmentError.DATA_UNAVAILABLE,
            viewModel.uiState.value.error
        )

        assertFalse(viewModel.uiState.value.isLoading)

        repository.loadError = null

        viewModel.loadData()
        runCurrent()

        assertNull(viewModel.uiState.value.error)

        assertEquals(
            repository.plans,
            viewModel.uiState.value.plans
        )
    }

    @Test
    fun failedSavePreservesSelectionAndAllowsRetry() = runTest {
        repository.saveError =
            TrainingAssignmentError.DATA_UNAVAILABLE

        val viewModel = createViewModel()
        runCurrent()

        viewModel.selectPlan("plan-1")
        viewModel.toggleAthlete("athlete-1")
        viewModel.assignTraining()
        runCurrent()

        assertFalse(viewModel.uiState.value.isSuccess)
        assertFalse(viewModel.uiState.value.isSaving)

        assertEquals(
            "plan-1",
            viewModel.uiState.value.selectedPlanId
        )

        assertEquals(
            setOf("athlete-1"),
            viewModel.uiState.value.selectedAthleteIds
        )

        repository.saveError = null

        viewModel.assignTraining()
        runCurrent()

        assertTrue(viewModel.uiState.value.isSuccess)
        assertNull(viewModel.uiState.value.error)
        assertEquals(1, repository.savedAssignments.size)
    }
}

private class FakeAssignmentRepository :
    TrainingAssignmentRepository {

    var plans = listOf(
        TrainingPlan("plan-1", "Trening snage"),
        TrainingPlan("plan-2", "Kondicijski trening")
    )

    var athletes = listOf(
        TrainingParticipant("athlete-1", "Luka", "Horvat"),
        TrainingParticipant("athlete-2", "Ivan", "Kovač"),
        TrainingParticipant("athlete-3", "Marko", "Novak")
    )

    var assignedPlanId: String? = null
    var assignedIds: List<String> = emptyList()

    var loadError: TrainingAssignmentError? = null
    var loadGate: CompletableDeferred<Unit>? = null
    var loadCalls = 0
    var saveError: TrainingAssignmentError? = null
    var saveGate: CompletableDeferred<Unit>? = null

    var saveCalls = 0

    val savedAssignments =
        mutableListOf<TrainingAssignment>()

    override suspend fun getAvailablePlans(): List<TrainingPlan> {
        loadCalls++
        loadGate?.await()
        loadError?.let {
            throw TrainingAssignmentException(it)
        }

        return plans
    }

    override suspend fun getTeamAthletes(
        teamId: String
    ): List<TrainingParticipant> = athletes

    override suspend fun getAssignedAthleteIds(
        trainingId: String
    ): List<String> = assignedIds

    override suspend fun getAssignedPlanId(
        trainingId: String,
        teamId: String
    ): String? = assignedPlanId

    override suspend fun assignTraining(
        assignment: TrainingAssignment
    ) {
        saveCalls++

        saveGate?.await()

        saveError?.let {
            throw TrainingAssignmentException(it)
        }

        savedAssignments.add(assignment)
    }
}
