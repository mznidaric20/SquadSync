package hr.foi.squadsync.ui.trainings

import hr.foi.squadsync.domain.trainings.Training
import hr.foi.squadsync.schedule.core.ScheduleTraining

// Pretvara trening iz aplikacije u model koji razumiju prikazi rasporeda
object ScheduleTrainingMapper {

    fun fromTraining(training: Training): ScheduleTraining {
        return ScheduleTraining(
            id = training.id,
            startsAt = training.startsAt
        )
    }
}
