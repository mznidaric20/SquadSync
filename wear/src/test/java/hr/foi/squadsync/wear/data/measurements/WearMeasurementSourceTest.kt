package hr.foi.squadsync.wear.data.measurements

import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class WearMeasurementSourceTest {

    private var currentTime = 0L

    private lateinit var source: WearMeasurementSource

    private val participantId =
        "11111111-1111-4111-8111-111111111111"

    @Before
    fun setUp() {
        currentTime = 1000L

        source = WearMeasurementSource(
            elapsedRealtime = { currentTime }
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

        currentTime += 60_000L

        val result = source.getMeasurements()

        assertEquals(60, result.durationSeconds)
    }

    @Test
    fun durationUsesWholeSeconds() = runTest {
        source.start(participantId)

        currentTime += 5500L

        val result = source.getMeasurements()

        assertEquals(5, result.durationSeconds)
    }

    @Test
    fun stopFreezesTrainingDuration() = runTest {
        source.start(participantId)

        currentTime += 20_000L

        val stopped = source.stop()

        currentTime += 30_000L

        val later = source.getMeasurements()

        assertEquals(20, later.durationSeconds)
        assertEquals(stopped, later)
    }

    @Test
    fun repeatedStopReturnsSameResult() = runTest {
        source.start(participantId)

        currentTime += 10_000L

        val first = source.stop()

        currentTime += 5000L

        val second = source.stop()

        assertEquals(first, second)
    }

    @Test
    fun newSessionResetsDuration() = runTest {
        source.start(participantId)

        currentTime += 15_000L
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
    fun trainingSessionIdRemainsTheSameDuringTraining() = runTest {
        source.start(participantId)

        val initial = source.getMeasurements()

        currentTime += 5000L

        val active = source.getMeasurements()
        val completed = source.stop()

        assertNotNull(initial.trainingSessionId)

        assertEquals(
            initial.trainingSessionId,
            active.trainingSessionId
        )

        assertEquals(
            initial.trainingSessionId,
            completed.trainingSessionId
        )
    }

    @Test
    fun newTrainingCreatesDifferentSessionId() = runTest {
        source.start(participantId)

        val first = source.stop()

        source.start(participantId)

        val second = source.stop()

        assertNotNull(first.trainingSessionId)
        assertNotNull(second.trainingSessionId)

        assertNotEquals(
            first.trainingSessionId,
            second.trainingSessionId
        )
    }

    @Test
    fun trainingContainsStartAndFinishTime() = runTest {
        source.start(participantId)

        val active = source.getMeasurements()

        assertNotNull(active.startedAt)
        assertNull(active.finishedAt)

        val completed = source.stop()

        assertEquals(
            active.startedAt,
            completed.startedAt
        )

        assertNotNull(completed.finishedAt)
    }
}