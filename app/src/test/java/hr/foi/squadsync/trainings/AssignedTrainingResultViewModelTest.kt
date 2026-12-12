package hr.foi.squadsync.trainings

import hr.foi.squadsync.auth.MainDispatcherRule
import hr.foi.squadsync.domain.plans.PlanExercise
import hr.foi.squadsync.domain.trainings.AssignedTraining
import hr.foi.squadsync.domain.trainings.AssignedTrainingExercise
import hr.foi.squadsync.domain.trainings.AssignedTrainingRepository
import hr.foi.squadsync.domain.trainings.ExerciseResultValues
import hr.foi.squadsync.domain.trainings.TrainingExerciseResult
import hr.foi.squadsync.domain.trainings.TrainingResultError
import hr.foi.squadsync.domain.trainings.TrainingResultException
import hr.foi.squadsync.domain.trainings.TrainingResultRepository
import hr.foi.squadsync.ui.trainings.AssignedTrainingUiState
import hr.foi.squadsync.ui.trainings.AssignedTrainingViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class AssignedTrainingResultViewModelTest {
    @get:Rule
    val dispatcher = MainDispatcherRule()

    private val exercise = PlanExercise("squat", "Čučanj", 3, 10, 40.0)
    private val training = AssignedTraining(
        "training-1", "Snaga", "team", "plan", Instant.EPOCH,
        listOf(AssignedTrainingExercise("item-1", exercise), AssignedTrainingExercise("item-2", exercise))
    )
    private val other = training.copy(id = "training-2")
    private val results = FakeResultRepository()
    private val viewModel = AssignedTrainingViewModel(object : AssignedTrainingRepository {
        override suspend fun getAssignedTrainings() = listOf(training, other)
    }, results)
    private val form get() = checkNotNull(viewModel.uiState.value.trainingResult)

    @Test
    fun opensWithSavedValuesByPlanItemAndFetchesAgainAfterClosing() = runTest {
        results.stored[training.id] = mapOf("item-2" to ExerciseResultValues(weightKg = 21.5, rpe = 7))
        openResult()
        assertTrue(form.isLoading)
        assertFalse(form.canSave)
        runCurrent()
        assertEquals("", form.exercises[0].sets)
        assertEquals("", form.exercises[0].rpe)
        assertEquals("21,5", form.exercises[1].weightKg)
        assertEquals("7", form.exercises[1].rpe)
        assertTrue(form.exercises[1].isSaved)

        viewModel.closeTrainingResult()
        results.stored[training.id] = mapOf("item-1" to ExerciseResultValues(rpe = 9))
        viewModel.openTrainingResult()
        runCurrent()
        assertEquals(listOf(training.id, training.id), results.loads)
        assertEquals(listOf("9", ""), form.exercises.map { it.rpe })
    }

    @Test
    fun blocksSavingAfterLoadErrorUntilRetrySucceeds() = runTest {
        results.loadError = TrainingResultError.DATA_UNAVAILABLE
        openResult()
        runCurrent()
        assertEquals(TrainingResultError.DATA_UNAVAILABLE, form.loadError)
        assertFalse(form.canEdit)
        assertFalse(form.canSave)
        viewModel.saveTrainingResult()
        runCurrent()
        assertTrue(results.saves.isEmpty())

        results.loadError = null
        viewModel.retryTrainingResultLoad()
        assertTrue(form.isLoading)
        runCurrent()
        assertNull(form.loadError)
        assertTrue(form.canEdit)
        assertEquals(2, form.exercises.size)
    }

    @Test
    fun keepsInputAfterFailedSaveAndPreventsRepeatedClickWhileSaving() = runTest {
        openResult()
        runCurrent()
        viewModel.updateExerciseResult(form.exercises.first().copy(weightKg = "21,5", rpe = "7"))
        results.saveError = TrainingResultError.DATA_UNAVAILABLE
        viewModel.saveTrainingResult()
        viewModel.saveTrainingResult()
        assertTrue(form.isSaving)
        assertFalse(form.canEdit)
        assertFalse(form.canSave)
        runCurrent()
        assertEquals(1, results.saves.size)
        assertEquals(TrainingResultError.DATA_UNAVAILABLE, form.saveError)
        assertEquals("21,5", form.exercises.first().weightKg)
        assertEquals("7", form.exercises.first().rpe)
        assertTrue(form.canSave)

        results.saveError = null
        viewModel.saveTrainingResult()
        runCurrent()
        assertEquals(2, results.saves.size)
        assertEquals(results.saves[0], results.saves[1])
        assertEquals(training.id to mapOf("item-1" to ExerciseResultValues(weightKg = 21.5, rpe = 7)),
            results.saves.last())
        assertTrue(form.savedSuccessfully)
        assertTrue(form.exercises[0].isSaved)
        assertFalse(form.exercises[1].isSaved)
        assertNull(form.saveError)
    }

    @Test
    fun blocksClearingSavedResultEvenWhenAnotherCardHasInput() = runTest {
        results.stored[training.id] = mapOf("item-1" to ExerciseResultValues(sets = 3, rpe = 5))
        openResult()
        runCurrent()
        viewModel.updateExerciseResult(form.exercises[0].copy(sets = "", rpe = ""))
        viewModel.updateExerciseResult(form.exercises[1].copy(rpe = "7"))
        assertTrue(form.exercises[0].isClearedSavedResult)
        assertFalse(form.canSave)
        viewModel.saveTrainingResult()
        runCurrent()
        assertTrue(results.saves.isEmpty())

        viewModel.updateExerciseResult(form.exercises[0].copy(rpe = "6"))
        assertFalse(form.exercises[0].isClearedSavedResult)
        viewModel.saveTrainingResult()
        runCurrent()
        assertEquals(
            mapOf("item-1" to ExerciseResultValues(rpe = 6), "item-2" to ExerciseResultValues(rpe = 7)),
            results.saves.single().second
        )
    }

    @Test
    fun ignoresLateLoadWhenSwitchingTrainingsWithTheSamePlanItems() = runTest {
        val gate = CompletableDeferred<Unit>()
        results.loadGate = gate
        results.stored[training.id] = mapOf("item-1" to ExerciseResultValues(rpe = 9))
        results.stored[other.id] = mapOf("item-1" to ExerciseResultValues(rpe = 4))
        openResult()
        runCurrent()
        results.loadGate = null
        viewModel.openTraining(other.id)
        viewModel.openTrainingResult()
        runCurrent()
        assertEquals("4", form.exercises[0].rpe)
        gate.complete(Unit)
        runCurrent()
        assertEquals(other.id, viewModel.uiState.value.selectedTrainingId)
        assertEquals("4", form.exercises[0].rpe)
    }

    @Test
    fun clearingOnRouteExitDiscardsAnInFlightSaveAndItsConfirmation() = runTest {
        openResult()
        runCurrent()
        viewModel.updateExerciseResult(form.exercises[0].copy(rpe = "8"))
        val gate = CompletableDeferred<Unit>()
        results.saveGate = gate
        viewModel.saveTrainingResult()
        runCurrent()
        assertTrue(form.isSaving)
        viewModel.clear()
        gate.complete(Unit)
        runCurrent()
        assertEquals(AssignedTrainingUiState(), viewModel.uiState.value)
    }

    private fun TestScope.openResult() {
        viewModel.onScreenOpened()
        runCurrent()
        viewModel.openTraining(training.id)
        viewModel.openTrainingResult()
    }

    private class FakeResultRepository : TrainingResultRepository {
        val stored = mutableMapOf<String, Map<String, ExerciseResultValues>>()
        val loads = mutableListOf<String>()
        val saves = mutableListOf<Pair<String, Map<String, ExerciseResultValues>>>()
        var loadError: TrainingResultError? = null
        var saveError: TrainingResultError? = null
        var loadGate: CompletableDeferred<Unit>? = null
        var saveGate: CompletableDeferred<Unit>? = null

        override suspend fun getResults(trainingId: String): List<TrainingExerciseResult> {
            loads += trainingId
            loadGate?.let { gate -> withContext(NonCancellable) { gate.await() } }
            loadError?.let { throw TrainingResultException(it) }
            return rows(trainingId)
        }

        override suspend fun saveResults(
            trainingId: String,
            resultsByPlanItemId: Map<String, ExerciseResultValues>
        ): List<TrainingExerciseResult> {
            saves += trainingId to resultsByPlanItemId
            saveGate?.let { gate -> withContext(NonCancellable) { gate.await() } }
            saveError?.let { throw TrainingResultException(it) }
            stored[trainingId] = stored[trainingId].orEmpty() + resultsByPlanItemId
            return rows(trainingId)
        }

        private fun rows(trainingId: String) = stored[trainingId].orEmpty().map { (itemId, values) ->
            TrainingExerciseResult(
                itemId, "participant", trainingId, "athlete", "plan", itemId, "squat", values, Instant.EPOCH
            )
        }
    }
}
