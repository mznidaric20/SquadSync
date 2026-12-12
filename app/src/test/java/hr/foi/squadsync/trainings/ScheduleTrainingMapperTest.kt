package hr.foi.squadsync.trainings

import hr.foi.squadsync.domain.trainings.Training
import hr.foi.squadsync.ui.trainings.ScheduleTrainingMapper
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class ScheduleTrainingMapperTest {

    @Test
    fun givenTraining_whenMapped_thenIdAndStartsAtAreKept() {
        val startsAt = Instant.parse("2026-12-15T17:30:00Z")
        val training = Training(id = "training-1", teamId = "team-1", startsAt = startsAt)

        val result = ScheduleTrainingMapper.fromTraining(training)

        assertEquals("training-1", result.id)
        assertEquals(startsAt, result.startsAt)
    }
}
