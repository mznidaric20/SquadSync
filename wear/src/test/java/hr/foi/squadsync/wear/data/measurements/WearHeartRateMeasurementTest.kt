package hr.foi.squadsync.wear.data.measurements

import hr.foi.squadsync.core.measurements.MeasurementType
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class WearHeartRateMeasurementTest {

    private lateinit var sensor: FakeHeartRateSensor
    private lateinit var source: WearMeasurementSource

    private val participantId =
        "11111111-1111-4111-8111-111111111111"

    @Before
    fun setUp() {
        sensor = FakeHeartRateSensor()

        source = WearMeasurementSource(
            heartRateSensor = sensor,
            elapsedRealtime = { 1000L }
        )
    }

    @Test
    fun startTrainingStartsHeartRateSensor() = runTest {
        source.start(participantId)

        assertEquals(1, sensor.startCalls)
    }

    @Test
    fun heartRateMeasurementsAreRecorded() = runTest {
        source.start(participantId)

        sensor.emit(80.0)
        sensor.emit(95.0)
        sensor.emit(110.0)

        val result = source.getMeasurements()

        assertEquals(3, result.measurements.size)

        assertEquals(
            listOf(80.0, 95.0, 110.0),
            result.measurements.map { it.value }
        )

        assertTrue(
            result.measurements.all {
                it.type == MeasurementType.HEART_RATE
            }
        )

        assertTrue(
            result.measurements.all {
                it.participantId == participantId
            }
        )
    }

    @Test
    fun invalidHeartRateValuesAreIgnored() = runTest {
        source.start(participantId)

        sensor.emit(0.0)
        sensor.emit(-10.0)
        sensor.emit(Double.NaN)
        sensor.emit(Double.POSITIVE_INFINITY)
        sensor.emit(85.0)

        val result = source.getMeasurements()

        assertEquals(1, result.measurements.size)
        assertEquals(
            85.0,
            result.measurements.first().value,
            0.001
        )
    }

    @Test
    fun stoppingTrainingStopsHeartRateSensor() = runTest {
        source.start(participantId)
        sensor.emit(90.0)

        val result = source.stop()

        assertEquals(1, sensor.stopCalls)
        assertEquals(1, result.measurements.size)
    }

    @Test
    fun measurementsAfterStopAreIgnored() = runTest {
        source.start(participantId)

        sensor.emit(90.0)

        val stopped = source.stop()

        sensor.emit(120.0)

        assertEquals(
            stopped,
            source.getMeasurements()
        )
    }

    @Test
    fun newTrainingClearsPreviousMeasurements() = runTest {
        source.start(participantId)

        sensor.emit(95.0)
        source.stop()

        source.start("new-participant")

        assertTrue(
            source.getMeasurements().measurements.isEmpty()
        )

        sensor.emit(105.0)

        val result = source.getMeasurements()

        assertEquals(1, result.measurements.size)

        assertEquals(
            "new-participant",
            result.measurements.first().participantId
        )
    }

    @Test
    fun heartRateMeasurementsBelongToTrainingSession() = runTest {
        source.start(participantId)

        sensor.emit(80.0)
        sensor.emit(95.0)
        sensor.emit(110.0)

        val result = source.stop()

        assertNotNull(result.trainingSessionId)
        assertEquals(3, result.measurements.size)

        assertTrue(
            result.measurements.all {
                it.trainingSessionId == result.trainingSessionId
            }
        )
    }

    @Test
    fun measurementSnapshotIsNotModifiedByNewReadings() = runTest {
        source.start(participantId)

        sensor.emit(80.0)

        val firstSnapshot = source.getMeasurements()

        sensor.emit(100.0)
        sensor.emit(120.0)

        val finalSnapshot = source.stop()

        assertEquals(1, firstSnapshot.measurements.size)
        assertEquals(3, finalSnapshot.measurements.size)

        assertEquals(
            80.0,
            firstSnapshot.measurements.first().value,
            0.001
        )
    }

    @Test
    fun unavailableSensorClearsLiveHeartRate() = runTest {
        source.start(participantId)

        sensor.setAvailability(true)
        sensor.emit(85.0)

        assertEquals(
            85.0,
            source.getMeasurements().liveHeartRateBpm ?: -1.0,
            0.001
        )

        sensor.setAvailability(false)

        assertNull(source.getMeasurements().liveHeartRateBpm)
        assertEquals(1, source.getMeasurements().measurements.size)

        sensor.setAvailability(true)

        assertNull(source.getMeasurements().liveHeartRateBpm)

        sensor.emit(90.0)

        assertEquals(
            90.0,
            source.getMeasurements().liveHeartRateBpm ?: -1.0,
            0.001
        )
    }

    private class FakeHeartRateSensor : HeartRateSensor {

        var startCalls = 0
        var stopCalls = 0

        private var callback: ((Double) -> Unit)? = null

        override suspend fun isSupported(): Boolean = true

        private var availabilityCallback: ((Boolean) -> Unit)? = null

        override suspend fun start(
            onAvailabilityChanged: (Boolean) -> Unit,
            onHeartRate: (Double) -> Unit
        ) {
            startCalls++
            callback = onHeartRate
            availabilityCallback = onAvailabilityChanged
        }

        fun setAvailability(available: Boolean) {
            availabilityCallback?.invoke(available)
        }

        override suspend fun stop() {
            stopCalls++
        }

        fun emit(value: Double) {
            callback?.invoke(value)
        }
    }
}