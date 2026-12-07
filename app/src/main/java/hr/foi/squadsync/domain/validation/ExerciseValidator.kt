package hr.foi.squadsync.domain.validation

import hr.foi.squadsync.domain.exercises.CreateExerciseRequest

enum class ExerciseValidationError {
    NAME_REQUIRED,
    INVALID_SETS,
    INVALID_REPETITIONS,
    INVALID_WEIGHT
}

object ExerciseValidator {

    fun validate(
        request: CreateExerciseRequest
    ): ExerciseValidationError? {

        if (request.name.isBlank()) {
            return ExerciseValidationError.NAME_REQUIRED
        }

        if (request.sets != null && request.sets <= 0) {
            return ExerciseValidationError.INVALID_SETS
        }

        if (request.repetitions != null && request.repetitions <= 0) {
            return ExerciseValidationError.INVALID_REPETITIONS
        }

        if (request.weightKg != null &&
            (!request.weightKg.isFinite() || request.weightKg < 0)
        ) {
            return ExerciseValidationError.INVALID_WEIGHT
        }

        return null
    }
}