package hr.foi.squadsync.schedule.weekly

import hr.foi.squadsync.schedule.core.ScheduleTraining
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class WeekTrainingsTest {
    @Test
    fun filtersLocalWeekBoundariesAndSortsTrainings() {
        val zone = ZoneId.of("Europe/Zagreb")
        val weekStart = LocalDate.of(2026, 12, 14)
        // U Zagrebu je pocetak ponedjeljka u 23:00 UTC prethodnog dana.
        val before = ScheduleTraining("before", Instant.parse("2026-12-13T22:59:59Z"))
        val first = ScheduleTraining("first", Instant.parse("2026-12-13T23:00:00Z"))
        val last = ScheduleTraining("last", Instant.parse("2026-12-20T22:59:59Z"))
        val after = ScheduleTraining("after", Instant.parse("2026-12-20T23:00:00Z"))

        val result = WeekTrainings.forWeek(listOf(last, after, before, first), weekStart, zone)

        assertEquals(listOf(first, last), result)
    }
}
