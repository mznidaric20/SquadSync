package hr.foi.squadsync.wear.data.measurements

import hr.foi.squadsync.core.measurements.MeasurementType
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID
import kotlin.random.Random

class SimulatedMeasurementSourceTest {

    private lateinit var clock: MutableClock
    private lateinit var source: SimulatedMeasurementSource

    private val participantId =
        "11111111-1111-4111-8111-111111111111"

    private val initialTime =
        Instant.parse("2026-12-08T12:00:00Z")

    @Before
    fun setUp() {
        clock = MutableClock(initialTime)

        source = SimulatedMeasurementSource(
            clock = clock,
            random = Random(42)
        )
    }

    @Test
    fun startCreatesEmptySession() = runTest {
        source.start(participantId)

        val result = source.getMeasurements()

        assertEquals(participantId, result.participantId)
        assertEquals(0, result.durationSeconds)
        assertTrue(result.measurements.isEmpty())
    }

    @Test
    fun durationMatchesElapsedTime() = runTest {
        source.start(participantId)
        clock.advanceSeconds(60)

        val result = source.getMeasurements()

        assertEquals(60, result.durationSeconds)
    }

    @Test
    fun generatesOneMeasurementPerSecond() = runTest {
        source.start(participantId)
        clock.advanceSeconds(30)

        val result = source.getMeasurements()

        assertEquals(30, result.measurements.size)
    }

    @Test
    fun heartRateRemainsWithinSimulationRange() = runTest {
        source.start(participantId)
        clock.advanceSeconds(600)

        val result = source.getMeasurements()

        assertTrue(
            result.measurements.all {
                it.value in 60.0..180.0
            }
        )
    }

    @Test
    fun measurementsHaveCorrectType() = runTest {
        source.start(participantId)
        clock.advanceSeconds(10)

        val result = source.getMeasurements()

        assertTrue(
            result.measurements.all {
                it.type == MeasurementType.HEART_RATE
            }
        )
    }

    @Test
    fun measurementsBelongToCorrectParticipant() = runTest {
        source.start(participantId)
        clock.advanceSeconds(10)

        val result = source.getMeasurements()

        assertTrue(
            result.measurements.all {
                it.participantId == participantId
            }
        )
    }

    @Test
    fun measurementsHaveCorrectTimestamps() = runTest {
        source.start(participantId)
        clock.advanceSeconds(10)

        val result = source.getMeasurements()

        result.measurements.forEachIndexed { index, measurement ->
            assertEquals(
                initialTime.plusSeconds(index.toLong() + 1),
                measurement.measuredAt
            )
        }
    }

    @Test
    fun measurementIdsAreUniqueAndValid() = runTest {
        source.start(participantId)
        clock.advanceSeconds(100)

        val result = source.getMeasurements()
        val ids = result.measurements.map { it.id }

        assertEquals(ids.size, ids.toSet().size)

        ids.forEach {
            assertEquals(it, UUID.fromString(it).toString())
        }
    }

    @Test
    fun repeatedReadingDoesNotDuplicateMeasurements() = runTest {
        source.start(participantId)
        clock.advanceSeconds(10)

        val first = source.getMeasurements()
        val second = source.getMeasurements()

        assertEquals(first, second)
    }

    @Test
    fun existingMeasurementsRemainUnchanged() = runTest {
        source.start(participantId)
        clock.advanceSeconds(10)

        val first = source.getMeasurements()

        clock.advanceSeconds(5)

        val second = source.getMeasurements()

        assertEquals(15, second.measurements.size)

        assertEquals(
            first.measurements,
            second.measurements.take(10)
        )
    }

    @Test
    fun stopFreezesMeasurementsAndDuration() = runTest {
        source.start(participantId)
        clock.advanceSeconds(20)

        val stopped = source.stop()

        clock.advanceSeconds(30)

        val later = source.getMeasurements()

        assertEquals(20, later.durationSeconds)
        assertEquals(stopped, later)
    }

    @Test
    fun repeatedStopReturnsSameResult() = runTest {
        source.start(participantId)
        clock.advanceSeconds(10)

        val first = source.stop()

        clock.advanceSeconds(10)

        val second = source.stop()

        assertEquals(first, second)
    }

    @Test
    fun newSessionResetsPreviousMeasurements() = runTest {
        source.start(participantId)
        clock.advanceSeconds(20)
        source.stop()

        val newParticipantId =
            "22222222-2222-4222-8222-222222222222"

        source.start(newParticipantId)

        val result = source.getMeasurements()

        assertEquals(newParticipantId, result.participantId)
        assertEquals(0, result.durationSeconds)
        assertTrue(result.measurements.isEmpty())
    }

    @Test
    fun blankParticipantIdIsRejected() = runTest {
        try {
            source.start(" ")
            fail("Expected IllegalArgumentException")
        } catch (_: IllegalArgumentException) {
            // Expected result.
        }
    }

    @Test
    fun readingBeforeStartIsRejected() = runTest {
        try {
            source.getMeasurements()
            fail("Expected IllegalStateException")
        } catch (_: IllegalStateException) {
            // Expected result.
        }
    }

    @Test
    fun stoppingBeforeStartIsRejected() = runTest {
        try {
            source.stop()
            fail("Expected IllegalStateException")
        } catch (_: IllegalStateException) {
            // Expected result.
        }
    }

    @Test
    fun startingActiveSessionIsRejected() = runTest {
        source.start(participantId)

        try {
            source.start(participantId)
            fail("Expected IllegalStateException")
        } catch (_: IllegalStateException) {
            // Expected result.
        }
    }

    @Test
    fun simulatedMeasurementsBelongToTrainingSession() = runTest {
        source.start(participantId)
        clock.advanceSeconds(20)

        val result = source.stop()

        assertNotNull(result.trainingSessionId)
        assertEquals(20, result.measurements.size)

        assertTrue(
            result.measurements.all {
                it.trainingSessionId == result.trainingSessionId
            }
        )
    }

    @Test
    fun sessionIdRemainsUnchangedDuringSimulation() = runTest {
        source.start(participantId)

        val initial = source.getMeasurements()

        clock.advanceSeconds(10)

        val active = source.getMeasurements()
        val completed = source.stop()

        assertNotNull(initial.trainingSessionId)
        assertEquals(initial.trainingSessionId, active.trainingSessionId)
        assertEquals(initial.trainingSessionId, completed.trainingSessionId)
    }

    @Test
    fun simulatedTrainingContainsCorrectStartAndFinishTime() = runTest {
        source.start(participantId)

        val active = source.getMeasurements()

        assertEquals(initialTime, active.startedAt)
        assertNull(active.finishedAt)

        clock.advanceSeconds(120)

        val completed = source.stop()

        assertEquals(initialTime, completed.startedAt)
        assertEquals(initialTime.plusSeconds(120), completed.finishedAt)
        assertEquals(120, completed.durationSeconds)
    }

    @Test
    fun multipleTrainingSessionsRemainIndependent() = runTest {
        source.start(participantId)
        clock.advanceSeconds(30)

        val first = source.stop()

        source.start(participantId)
        clock.advanceSeconds(15)

        val second = source.stop()

        assertNotNull(first.trainingSessionId)
        assertNotNull(second.trainingSessionId)

        assertNotEquals(
            first.trainingSessionId,
            second.trainingSessionId
        )

        assertEquals(30, first.measurements.size)
        assertEquals(15, second.measurements.size)

        assertTrue(
            first.measurements.all {
                it.trainingSessionId == first.trainingSessionId
            }
        )

        assertTrue(
            second.measurements.all {
                it.trainingSessionId == second.trainingSessionId
            }
        )

        val firstIds = first.measurements.map { it.id }.toSet()
        val secondIds = second.measurements.map { it.id }.toSet()

        assertTrue(firstIds.intersect(secondIds).isEmpty())
    }

    private class MutableClock(
        private var currentTime: Instant,
        private val clockZone: ZoneId = ZoneOffset.UTC
    ) : Clock() {

        override fun instant(): Instant = currentTime

        override fun getZone(): ZoneId = clockZone

        override fun withZone(zone: ZoneId): Clock {
            return MutableClock(currentTime, zone)
        }

        fun advanceSeconds(seconds: Long) {
            currentTime = currentTime.plusSeconds(seconds)
        }
    }
}