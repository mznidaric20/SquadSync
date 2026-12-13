package hr.foi.squadsync.domain.validation

import hr.foi.squadsync.domain.plans.SaveTrainingPlanRequest
import hr.foi.squadsync.domain.plans.TrainingPlanError

object TrainingPlanValidator {
    fun validate(request: SaveTrainingPlanRequest): TrainingPlanError? {
        if (request.name.isBlank()) return TrainingPlanError.NAME_REQUIRED
        if (request.exercises.isEmpty()) return TrainingPlanError.EXERCISES_REQUIRED
        for (exercise in request.exercises) {
            if (exercise.id.isBlank() ||
                (exercise.sets != null && exercise.sets <= 0) ||
                (exercise.repetitions != null && exercise.repetitions <= 0) ||
                (exercise.weightKg != null && (!exercise.weightKg.isFinite() || exercise.weightKg < 0))
            ) {
                return TrainingPlanError.INVALID_PARAMETERS
            }
        }
        return null
    }
}
