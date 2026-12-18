package hr.foi.squadsync.schedule.list

import hr.foi.squadsync.schedule.core.ScheduleTraining
import java.time.LocalDate
import java.time.ZoneId

object TrainingGrouping {

    // Prikaz sam poreda termine jer ne smije ovisiti o tome kojim ih redom salje izvor podataka
    fun groupByDate(
        trainings: List<ScheduleTraining>,
        zone: ZoneId,
        selectedDate: LocalDate? = null
    ): Map<LocalDate, List<ScheduleTraining>> {
        val sortedTrainings = trainings
            .filter { selectedDate == null || it.startsAt.atZone(zone).toLocalDate() == selectedDate }
            .sortedBy { it.startsAt }
        return sortedTrainings.groupBy { it.startsAt.atZone(zone).toLocalDate() }
    }
}
