package hr.foi.squadsync.domain.validation

import hr.foi.squadsync.domain.trainings.ExerciseResultValues
import hr.foi.squadsync.domain.trainings.TrainingResultValidationError

object TrainingResultValidator {

    fun validate(
        values: ExerciseResultValues
    ): TrainingResultValidationError? {

        if (values.sets != null && values.sets <= 0) {
            return TrainingResultValidationError.INVALID_SETS
        }

        if (values.repetitions != null && values.repetitions <= 0) {
            return TrainingResultValidationError.INVALID_REPETITIONS
        }

        if (values.weightKg != null &&
            (!values.weightKg.isFinite() || values.weightKg < 0)
        ) {
            return TrainingResultValidationError.INVALID_WEIGHT
        }

        if (values.rpe != null && values.rpe !in 1..10) {
            return TrainingResultValidationError.INVALID_RPE
        }

        return null
    }
}
