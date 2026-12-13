package hr.foi.squadsync.wear.presentation.simulator

import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelProvider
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
class SimulatorViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    private lateinit var source: FakeMeasurementSource
    private lateinit var viewModel: SimulatorViewModel
    private lateinit var viewModelStore: ViewModelStore

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)

        source = FakeMeasurementSource()
        viewModelStore = ViewModelStore()

        viewModel = ViewModelProvider(
            viewModelStore,
            SimulatorViewModel.Factory(source)
        )[SimulatorViewModel::class.java]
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
        assertEquals(0, state.durationSeconds)
        assertEquals(0, state.measurementCount)
        assertNull(state.heartRate)
        assertNull(state.errorMessage)
    }

    @Test
    fun startSimulationUpdatesRunningState() = runTest {
        viewModel.startSimulation()
        runCurrent()

        assertTrue(viewModel.uiState.value.isRunning)
        assertEquals(1, source.startCalls)

        viewModel.stopSimulation()
        runCurrent()
    }

    @Test
    fun simulationUpdatesMeasurementValues() = runTest {
        viewModel.startSimulation()
        runCurrent()

        source.durationSeconds = 5
        source.heartRate = 95.0

        advanceTimeBy(1000)
        runCurrent()

        val state = viewModel.uiState.value

        assertTrue(state.isRunning)
        assertEquals(5, state.durationSeconds)
        assertEquals(5, state.measurementCount)
        assertEquals(95.0, state.heartRate!!, 0.001)

        viewModel.stopSimulation()
        runCurrent()
    }

    @Test
    fun stopSimulationUpdatesRunningState() = runTest {
        viewModel.startSimulation()
        runCurrent()

        viewModel.stopSimulation()
        runCurrent()

        assertFalse(viewModel.uiState.value.isRunning)
        assertEquals(1, source.stopCalls)
    }

    @Test
    fun stoppedSimulationPreservesFinalValues() = runTest {
        viewModel.startSimulation()
        runCurrent()

        source.durationSeconds = 10
        source.heartRate = 110.0

        viewModel.stopSimulation()
        runCurrent()

        val stoppedState = viewModel.uiState.value

        assertFalse(stoppedState.isRunning)
        assertEquals(10, stoppedState.durationSeconds)
        assertEquals(10, stoppedState.measurementCount)
        assertEquals(110.0, stoppedState.heartRate!!, 0.001)

        advanceTimeBy(5000)
        runCurrent()

        assertEquals(stoppedState, viewModel.uiState.value)
    }

    @Test
    fun repeatedStartDoesNotCreateAnotherSession() = runTest {
        viewModel.startSimulation()
        runCurrent()

        viewModel.startSimulation()
        runCurrent()

        assertEquals(1, source.startCalls)

        viewModel.stopSimulation()
        runCurrent()
    }

    @Test
    fun restartResetsPreviousMeasurements() = runTest {
        viewModel.startSimulation()
        runCurrent()

        source.durationSeconds = 15

        viewModel.stopSimulation()
        runCurrent()

        viewModel.startSimulation()
        runCurrent()

        val state = viewModel.uiState.value

        assertTrue(state.isRunning)
        assertEquals(0, state.durationSeconds)
        assertEquals(0, state.measurementCount)
        assertNull(state.heartRate)
        assertEquals(2, source.startCalls)

        viewModel.stopSimulation()
        runCurrent()
    }

    @Test
    fun startFailureUpdatesErrorState() = runTest {
        source.failOnStart = true

        viewModel.startSimulation()
        runCurrent()

        val state = viewModel.uiState.value

        assertFalse(state.isRunning)
        assertEquals(
            R.string.simulator_error,
            state.errorMessage
        )
    }

    @Test
    fun measurementFailureUpdatesErrorState() = runTest {
        viewModel.startSimulation()
        runCurrent()

        source.failOnRead = true

        advanceTimeBy(1000)
        runCurrent()

        val state = viewModel.uiState.value

        assertFalse(state.isRunning)
        assertEquals(
            R.string.simulator_error,
            state.errorMessage
        )
    }

    @Test
    fun stopWithoutActiveSessionDoesNothing() = runTest {
        viewModel.stopSimulation()
        runCurrent()

        assertEquals(0, source.stopCalls)
        assertFalse(viewModel.uiState.value.isRunning)
    }

    private class FakeMeasurementSource : MeasurementSource {

        var durationSeconds = 0
        var heartRate = 80.0

        var startCalls = 0
        var stopCalls = 0

        var failOnStart = false
        var failOnRead = false

        private var participantId = ""

        override suspend fun start(participantId: String) {
            startCalls++

            if (failOnStart) {
                throw IllegalStateException("Start failed")
            }

            this.participantId = participantId
            durationSeconds = 0
            heartRate = 80.0
        }

        override suspend fun getMeasurements(): TrainingMeasurements {
            if (failOnRead) {
                throw IllegalStateException("Reading failed")
            }

            return createMeasurements()
        }

        override suspend fun stop(): TrainingMeasurements {
            stopCalls++
            return createMeasurements()
        }

        private fun createMeasurements(): TrainingMeasurements {
            return TrainingMeasurements(
                participantId = participantId,
                durationSeconds = durationSeconds,
                measurements = List(durationSeconds) { index ->
                    SensorMeasurement(
                        id = UUID.randomUUID().toString(),
                        participantId = participantId,
                        type = MeasurementType.HEART_RATE,
                        value = heartRate,
                        measuredAt = Instant.EPOCH
                            .plusSeconds(index.toLong() + 1)
                    )
                }
            )
        }
    }
}