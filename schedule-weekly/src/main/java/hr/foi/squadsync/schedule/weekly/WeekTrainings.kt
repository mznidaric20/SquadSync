package hr.foi.squadsync.schedule.weekly

import hr.foi.squadsync.schedule.core.ScheduleTraining
import java.time.LocalDate
import java.time.ZoneId

internal object WeekTrainings {
    fun forWeek(
        trainings: List<ScheduleTraining>,
        weekStart: LocalDate,
        zone: ZoneId
    ): List<ScheduleTraining> {
        val nextWeekStart = weekStart.plusWeeks(1)
        return trainings.filter {
            val date = it.startsAt.atZone(zone).toLocalDate()
            date >= weekStart && date < nextWeekStart
        }.sortedBy { it.startsAt }
    }
}
