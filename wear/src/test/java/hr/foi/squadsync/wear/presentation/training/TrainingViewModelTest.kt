package hr.foi.squadsync.wear.presentation.training

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import hr.foi.squadsync.core.measurements.MeasurementSource
import hr.foi.squadsync.core.measurements.MeasurementType
import hr.foi.squadsync.core.measurements.SensorMeasurement
import hr.foi.squadsync.core.measurements.TrainingMeasurements
import hr.foi.squadsync.wear.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class TrainingViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    private lateinit var source: FakeMeasurementSource
    private lateinit var viewModel: TrainingViewModel
    private lateinit var viewModelStore: ViewModelStore

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)

        source = FakeMeasurementSource()
        viewModelStore = ViewModelStore()

        viewModel = ViewModelProvider(
            viewModelStore,
            TrainingViewModel.Factory(source)
        )[TrainingViewModel::class.java]
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        Dispatchers.resetMain()
    }

    @Test
    fun initialStateIsEmpty() = runTest {
        val state = viewModel.uiState.value

        assertFalse(state.isRunning)
        assertFalse(state.isCompleted)
        assertEquals(0, state.durationSeconds)
        assertNull(state.errorMessage)
    }

    @Test
    fun startTrainingUpdatesRunningState() = runTest {
        viewModel.startTraining()
        runCurrent()

        assertTrue(viewModel.uiState.value.isRunning)
        assertFalse(viewModel.uiState.value.isCompleted)
        assertEquals(1, source.startCalls)

        viewModel.stopTraining()
        runCurrent()
    }

    @Test
    fun trainingUpdatesDuration() = runTest {
        viewModel.startTraining()
        runCurrent()

        source.durationSeconds = 5

        advanceTimeBy(1000)
        runCurrent()

        assertTrue(viewModel.uiState.value.isRunning)
        assertEquals(5, viewModel.uiState.value.durationSeconds)

        viewModel.stopTraining()
        runCurrent()
    }

    @Test
    fun stopTrainingUpdatesCompletedState() = runTest {
        viewModel.startTraining()
        runCurrent()

        viewModel.stopTraining()
        runCurrent()

        val state = viewModel.uiState.value

        assertFalse(state.isRunning)
        assertTrue(state.isCompleted)
        assertEquals(1, source.stopCalls)
    }

    @Test
    fun stoppedTrainingPreservesFinalDuration() = runTest {
        viewModel.startTraining()
        runCurrent()

        source.durationSeconds = 30

        viewModel.stopTraining()
        runCurrent()

        val stoppedState = viewModel.uiState.value

        assertEquals(30, stoppedState.durationSeconds)
        assertTrue(stoppedState.isCompleted)

        source.durationSeconds = 60

        advanceTimeBy(5000)
        runCurrent()

        assertEquals(stoppedState, viewModel.uiState.value)
    }

    @Test
    fun repeatedStartDoesNotCreateAnotherSession() = runTest {
        viewModel.startTraining()
        runCurrent()

        viewModel.startTraining()
        runCurrent()

        assertEquals(1, source.startCalls)

        viewModel.stopTraining()
        runCurrent()
    }

    @Test
    fun restartResetsPreviousTraining() = runTest {
        viewModel.startTraining()
        runCurrent()

        source.durationSeconds = 15

        viewModel.stopTraining()
        runCurrent()

        viewModel.startTraining()
        runCurrent()

        val state = viewModel.uiState.value

        assertTrue(state.isRunning)
        assertFalse(state.isCompleted)
        assertEquals(0, state.durationSeconds)
        assertEquals(2, source.startCalls)

        viewModel.stopTraining()
        runCurrent()
    }

    @Test
    fun startFailureUpdatesErrorState() = runTest {
        source.failOnStart = true

        viewModel.startTraining()
        runCurrent()

        val state = viewModel.uiState.value

        assertFalse(state.isRunning)
        assertFalse(state.isCompleted)
        assertEquals(
            R.string.training_error,
            state.errorMessage
        )
    }

    @Test
    fun measurementFailureUpdatesErrorState() = runTest {
        viewModel.startTraining()
        runCurrent()

        source.failOnRead = true

        advanceTimeBy(1000)
        runCurrent()

        val state = viewModel.uiState.value

        assertFalse(state.isRunning)
        assertFalse(state.isCompleted)
        assertEquals(
            R.string.training_error,
            state.errorMessage
        )
        assertEquals(1, source.stopCalls)
    }

    @Test
    fun stopFailureUpdatesErrorState() = runTest {
        viewModel.startTraining()
        runCurrent()

        source.failOnStop = true

        viewModel.stopTraining()
        runCurrent()

        val state = viewModel.uiState.value

        assertFalse(state.isRunning)
        assertFalse(state.isCompleted)
        assertEquals(
            R.string.training_error,
            state.errorMessage
        )
    }

    @Test
    fun stopWithoutActiveSessionDoesNothing() = runTest {
        viewModel.stopTraining()
        runCurrent()

        assertEquals(0, source.stopCalls)
        assertFalse(viewModel.uiState.value.isRunning)
        assertFalse(viewModel.uiState.value.isCompleted)
    }

    @Test
    fun heartRateIsInitiallyUnavailable() = runTest {
        assertNull(viewModel.uiState.value.heartRateBpm)
    }

    @Test
    fun trainingUpdatesHeartRate() = runTest {
        viewModel.startTraining()
        runCurrent()

        source.heartRateBpm = 95.0

        advanceTimeBy(1000)
        runCurrent()

        assertEquals(
            95,
            viewModel.uiState.value.heartRateBpm
        )

        source.heartRateBpm = 110.0

        advanceTimeBy(1000)
        runCurrent()

        assertEquals(
            110,
            viewModel.uiState.value.heartRateBpm
        )

        viewModel.stopTraining()
        runCurrent()
    }

    @Test
    fun stoppedTrainingPreservesFinalHeartRate() = runTest {
        viewModel.startTraining()
        runCurrent()

        source.heartRateBpm = 120.0

        viewModel.stopTraining()
        runCurrent()

        assertEquals(
            120,
            viewModel.uiState.value.heartRateBpm
        )

        assertTrue(viewModel.uiState.value.isCompleted)
    }

    @Test
    fun newTrainingResetsPreviousHeartRate() = runTest {
        viewModel.startTraining()
        runCurrent()

        source.heartRateBpm = 100.0

        viewModel.stopTraining()
        runCurrent()

        viewModel.startTraining()
        runCurrent()

        assertNull(viewModel.uiState.value.heartRateBpm)

        viewModel.stopTraining()
        runCurrent()
    }

    @Test
    fun completedTrainingRetainsMeasurementData() = runTest {
        viewModel.startTraining()
        runCurrent()

        source.durationSeconds = 120
        source.heartRateBpm = 105.0

        assertTrue(viewModel.completedTrainings.value.isEmpty())

        viewModel.stopTraining()
        runCurrent()

        val completed = viewModel.completedTrainings.value

        assertEquals(1, completed.size)
        assertEquals(120, completed.first().durationSeconds)
        assertEquals(1, completed.first().measurements.size)

        assertEquals(
            105.0,
            completed.first().measurements.first().value,
            0.001
        )
    }

    @Test
    fun newTrainingPreservesPreviousCompletedTraining() = runTest {
        viewModel.startTraining()
        runCurrent()

        source.durationSeconds = 30
        source.heartRateBpm = 95.0

        viewModel.stopTraining()
        runCurrent()

        val firstTraining =
            viewModel.completedTrainings.value.first()

        viewModel.startTraining()
        runCurrent()

        assertEquals(
            firstTraining,
            viewModel.completedTrainings.value.first()
        )

        source.durationSeconds = 60
        source.heartRateBpm = 115.0

        viewModel.stopTraining()
        runCurrent()

        val completed = viewModel.completedTrainings.value

        assertEquals(2, completed.size)
        assertEquals(30, completed[0].durationSeconds)
        assertEquals(60, completed[1].durationSeconds)
    }

    @Test
    fun repeatedStopDoesNotDuplicateCompletedTraining() = runTest {
        viewModel.startTraining()
        runCurrent()

        viewModel.stopTraining()
        runCurrent()

        viewModel.stopTraining()
        runCurrent()

        assertEquals(
            1,
            viewModel.completedTrainings.value.size
        )
    }

    @Test
    fun trainingCanCompleteWithoutHeartRateMeasurements() = runTest {
        viewModel.startTraining()
        runCurrent()

        source.durationSeconds = 60

        viewModel.stopTraining()
        runCurrent()

        val state = viewModel.uiState.value
        val completed = viewModel.completedTrainings.value

        assertTrue(state.isCompleted)
        assertNull(state.heartRateBpm)
        assertEquals(60, state.durationSeconds)

        assertEquals(1, completed.size)
        assertTrue(completed.first().measurements.isEmpty())
    }

    @Test
    fun failedStopDoesNotStoreCompletedTraining() = runTest {
        viewModel.startTraining()
        runCurrent()

        source.failOnStop = true

        viewModel.stopTraining()
        runCurrent()

        assertFalse(viewModel.uiState.value.isCompleted)
        assertNotNull(viewModel.uiState.value.errorMessage)
        assertTrue(viewModel.completedTrainings.value.isEmpty())
    }

    @Test
    fun failedTrainingPreservesPreviouslyCompletedTraining() = runTest {
        viewModel.startTraining()
        runCurrent()

        source.durationSeconds = 60

        viewModel.stopTraining()
        runCurrent()

        val previousTraining =
            viewModel.completedTrainings.value.first()

        viewModel.startTraining()
        runCurrent()

        source.failOnRead = true

        advanceTimeBy(1000)
        runCurrent()

        assertFalse(viewModel.uiState.value.isRunning)
        assertNotNull(viewModel.uiState.value.errorMessage)

        assertEquals(
            listOf(previousTraining),
            viewModel.completedTrainings.value
        )
    }

    @Test
    fun rapidStartRequestsCreateOnlyOneTraining() = runTest {
        viewModel.startTraining()
        viewModel.startTraining()
        viewModel.startTraining()

        runCurrent()

        assertEquals(1, source.startCalls)
        assertTrue(viewModel.uiState.value.isRunning)

        viewModel.stopTraining()
        runCurrent()
    }

    private class FakeMeasurementSource : MeasurementSource {

        var durationSeconds = 0

        var heartRateBpm: Double? = null

        var startCalls = 0
        var stopCalls = 0

        var failOnStart = false
        var failOnRead = false
        var failOnStop = false

        private var participantId = ""

        override suspend fun start(participantId: String) {
            startCalls++

            if (failOnStart) {
                throw IllegalStateException("Start failed")
            }

            this.participantId = participantId
            durationSeconds = 0
            heartRateBpm = null
        }

        override suspend fun getMeasurements(): TrainingMeasurements {
            if (failOnRead) {
                throw IllegalStateException("Reading failed")
            }

            return createMeasurements()
        }

        override suspend fun stop(): TrainingMeasurements {
            stopCalls++

            if (failOnStop) {
                throw IllegalStateException("Stop failed")
            }

            return createMeasurements()
        }

        private fun createMeasurements(): TrainingMeasurements {
            return TrainingMeasurements(
                participantId = participantId,
                durationSeconds = durationSeconds,
                measurements = heartRateBpm?.let { value ->
                    listOf(
                        SensorMeasurement(
                            id = UUID.randomUUID().toString(),
                            participantId = participantId,
                            type = MeasurementType.HEART_RATE,
                            value = value,
                            measuredAt = Instant.now()
                        )
                    )
                } ?: emptyList()
            )
        }
    }
}