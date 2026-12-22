package hr.foi.squadsync.schedule.list

import hr.foi.squadsync.schedule.core.ScheduleTraining
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class TrainingGroupingTest {

    private val zone = ZoneId.of("Europe/Zagreb")

    @Test
    fun givenUnsortedTrainings_whenGrouped_thenDatesAreInChronologicalOrder() {
        val later = ScheduleTraining("training-2", Instant.parse("2026-12-17T17:00:00Z"))
        val earlier = ScheduleTraining("training-1", Instant.parse("2026-12-15T17:00:00Z"))

        val result = TrainingGrouping.groupByDate(listOf(later, earlier), zone)

        assertEquals(listOf(LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 17)), result.keys.toList())
    }

    @Test
    fun givenTwoTrainingsOnSameDay_whenGrouped_thenTheyAreSortedByTime() {
        val evening = ScheduleTraining("training-2", Instant.parse("2026-12-15T18:00:00Z"))
        val morning = ScheduleTraining("training-1", Instant.parse("2026-12-15T08:00:00Z"))

        val result = TrainingGrouping.groupByDate(listOf(evening, morning), zone)

        assertEquals(listOf(morning, evening), result[LocalDate.of(2026, 12, 15)])
    }

    @Test
    fun givenTrainingLateInUtcEvening_whenGrouped_thenLocalDateIsUsed() {
        // 23:30 UTC je u Zagrebu vec iduci dan
        val training = ScheduleTraining("training-1", Instant.parse("2026-12-15T23:30:00Z"))

        val selectedDate = LocalDate.of(2026, 12, 16)
        val result = TrainingGrouping.groupByDate(listOf(training), zone, selectedDate)

        assertEquals(listOf(selectedDate), result.keys.toList())
        assertTrue(TrainingGrouping.groupByDate(listOf(training), zone, selectedDate.minusDays(1)).isEmpty())
    }

    @Test
    fun givenNoTrainings_whenGrouped_thenResultIsEmpty() {
        val result = TrainingGrouping.groupByDate(emptyList(), zone)

        assertTrue(result.isEmpty())
    }

    @Test
    fun givenSelectedDate_whenGrouped_thenOnlyThatDayIsShownAndClearingRestoresAllDates() {
        val first = ScheduleTraining("first", Instant.parse("2026-12-15T08:00:00Z"))
        val second = ScheduleTraining("second", Instant.parse("2026-12-16T17:00:00Z"))
        val trainings = listOf(second, first)
        val selectedDate = LocalDate.of(2026, 12, 15)

        val filtered = TrainingGrouping.groupByDate(trainings, zone, selectedDate)
        val allDates = TrainingGrouping.groupByDate(trainings, zone, null)

        assertEquals(listOf(first), filtered.values.flatten())
        assertEquals(listOf(first, second), allDates.values.flatten())
        assertTrue(TrainingGrouping.groupByDate(trainings, zone, selectedDate.plusDays(5)).isEmpty())
    }
}
