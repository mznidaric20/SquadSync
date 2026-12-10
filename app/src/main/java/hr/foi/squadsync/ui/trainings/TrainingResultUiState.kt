package hr.foi.squadsync.ui.trainings

import hr.foi.squadsync.domain.plans.PlanExercise
import hr.foi.squadsync.domain.trainings.ExerciseResultValues
import hr.foi.squadsync.domain.trainings.TrainingResultValidationError
import hr.foi.squadsync.domain.validation.TrainingResultValidator

data class ExerciseResultDraft(
    val planItemId: String,
    val exercise: PlanExercise,
    val sets: String = "",
    val repetitions: String = "",
    val weightKg: String = "",
    val rpe: String = ""
) {
    val hasInput: Boolean
        get() = listOf(
            sets, repetitions, weightKg, rpe
        ).any { it.isNotBlank() }

    private fun parsedValues(): ExerciseResultValues {
        return ExerciseResultValues(
            sets = sets.trim().toIntOrNull(),
            repetitions = repetitions.trim().toIntOrNull(),
            weightKg = weightKg.trim()
                .replace(',', '.').toDoubleOrNull(),
            rpe = rpe.trim().toIntOrNull()
        )
    }

    fun validationError(): TrainingResultValidationError? {
        val values = parsedValues()

        if (sets.isNotBlank() && values.sets == null) {
            return TrainingResultValidationError.INVALID_SETS
        }

        if (repetitions.isNotBlank() && values.repetitions == null) {
            return TrainingResultValidationError.INVALID_REPETITIONS
        }

        if (weightKg.isNotBlank() && values.weightKg == null) {
            return TrainingResultValidationError.INVALID_WEIGHT
        }

        if (rpe.isNotBlank() && values.rpe == null) {
            return TrainingResultValidationError.INVALID_RPE
        }

        return TrainingResultValidator.validate(values)
    }

    fun toValuesOrNull(): ExerciseResultValues? {
        if (!hasInput || validationError() != null) {
            return null
        }

        return parsedValues()
    }
}

data class TrainingResultUiState(
    val exercises: List<ExerciseResultDraft> = emptyList()
) {
    val canSave: Boolean
        get() = exercises.any { it.hasInput } &&
                exercises.all { it.validationError() == null }
}
