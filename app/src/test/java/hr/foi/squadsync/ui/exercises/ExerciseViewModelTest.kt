package hr.foi.squadsync.ui.exercises

import hr.foi.squadsync.domain.exercises.CreateExerciseRequest
import hr.foi.squadsync.domain.exercises.Exercise
import hr.foi.squadsync.domain.exercises.ExerciseRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.Assert.*

@OptIn(ExperimentalCoroutinesApi::class)
class ExerciseViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private lateinit var repository: FakeExerciseRepository
    private lateinit var viewModel: ExerciseViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        repository = FakeExerciseRepository()
        viewModel = ExerciseViewModel(
            repository = repository,
            trainerId = "trainer-1"
        )
    }

    @After
    fun tearDown() {
        viewModel.clear()
        Dispatchers.resetMain()
    }

    @Test
    fun initialExercisesAreLoaded() = runTest(dispatcher) {
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isLoading)
        assertTrue(viewModel.uiState.value.exercises.isEmpty())
        assertNull(viewModel.uiState.value.error)
    }

    @Test
    fun validExerciseIsSaved() = runTest(dispatcher) {
        advanceUntilIdle()

        viewModel.onNameChange("Čučanj")
        viewModel.onSetsChange("3")
        viewModel.onRepetitionsChange("12")
        viewModel.onWeightChange("25.5")
        viewModel.saveExercise()

        advanceUntilIdle()

        val state = viewModel.uiState.value

        assertEquals(1, state.exercises.size)
        assertEquals("Čučanj", state.exercises.first().name)
        assertEquals("trainer-1", state.exercises.first().trainerId)
        assertNotNull(state.success)
        assertNull(state.error)
        assertFalse(state.isSaving)
        assertEquals("", state.name)
        assertEquals("", state.sets)
        assertEquals("", state.repetitions)
        assertEquals("", state.weightKg)
    }

    @Test
    fun emptyNameIsRejected() = runTest(dispatcher) {
        advanceUntilIdle()

        viewModel.saveExercise()

        advanceUntilIdle()

        assertNotNull(viewModel.uiState.value.error)
        assertTrue(repository.exercises.isEmpty())
    }

    @Test
    fun invalidSetsAreRejected() = runTest(dispatcher) {
        advanceUntilIdle()

        viewModel.onNameChange("Čučanj")
        viewModel.onSetsChange("abc")
        viewModel.saveExercise()

        advanceUntilIdle()

        assertNotNull(viewModel.uiState.value.error)
        assertTrue(repository.exercises.isEmpty())
    }

    @Test
    fun decimalCommaIsAccepted() = runTest(dispatcher) {
        advanceUntilIdle()

        viewModel.onNameChange("Čučanj")
        viewModel.onWeightChange("25,5")
        viewModel.saveExercise()

        advanceUntilIdle()

        assertEquals(
            25.5,
            repository.exercises.first().weightKg!!,
            0.001
        )
    }

    @Test
    fun optionalFieldsCanBeEmpty() = runTest(dispatcher) {
        advanceUntilIdle()

        viewModel.onNameChange("Sklekovi")
        viewModel.saveExercise()

        advanceUntilIdle()

        val exercise = repository.exercises.first()

        assertNull(exercise.sets)
        assertNull(exercise.repetitions)
        assertNull(exercise.weightKg)
        assertNotNull(viewModel.uiState.value.success)
    }

    @Test
    fun savingFailureIsHandled() = runTest(dispatcher) {
        advanceUntilIdle()

        repository.failOnSave = true

        viewModel.onNameChange("Čučanj")
        viewModel.saveExercise()

        advanceUntilIdle()

        assertNotNull(viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.isSaving)
        assertNull(viewModel.uiState.value.success)
    }

    @Test
    fun loadingFailureIsHandled() = runTest(dispatcher) {
        advanceUntilIdle()

        repository.failOnLoad = true
        viewModel.loadExercises()

        advanceUntilIdle()

        assertNotNull(viewModel.uiState.value.loadError)
        assertNull(viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun successfulReloadClearsLoadingError() = runTest(dispatcher) {
        advanceUntilIdle()

        repository.failOnLoad = true
        viewModel.loadExercises()

        advanceUntilIdle()

        assertNotNull(viewModel.uiState.value.loadError)

        repository.failOnLoad = false
        viewModel.loadExercises()

        advanceUntilIdle()

        assertNull(viewModel.uiState.value.loadError)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun clearResetsState() = runTest(dispatcher) {
        advanceUntilIdle()

        viewModel.onNameChange("Test")
        viewModel.onSetsChange("3")
        viewModel.clear()

        assertEquals(
            ExerciseUiState(),
            viewModel.uiState.value
        )
    }

    @Test
    fun savedExercisesCanBeReloaded() = runTest(dispatcher) {
        advanceUntilIdle()

        viewModel.onNameChange("Čučanj")
        viewModel.saveExercise()

        advanceUntilIdle()

        viewModel.clear()
        viewModel.loadExercises()

        advanceUntilIdle()

        assertEquals(1, viewModel.uiState.value.exercises.size)
        assertEquals(
            "Čučanj",
            viewModel.uiState.value.exercises.first().name
        )
    }

    private class FakeExerciseRepository : ExerciseRepository {

        val exercises = mutableListOf<Exercise>()

        var failOnSave = false
        var failOnLoad = false

        override suspend fun createExercise(
            request: CreateExerciseRequest
        ): Exercise {

            if (failOnSave) {
                throw IllegalStateException("Test saving error")
            }

            val exercise = Exercise(
                id = "exercise-${exercises.size + 1}",
                trainerId = request.trainerId,
                name = request.name,
                sets = request.sets,
                repetitions = request.repetitions,
                weightKg = request.weightKg
            )

            exercises.add(exercise)
            return exercise
        }

        override suspend fun getExercises(
            trainerId: String
        ): List<Exercise> {

            if (failOnLoad) {
                throw IllegalStateException("Test loading error")
            }

            return exercises.filter {
                it.trainerId == trainerId
            }
        }
    }
}