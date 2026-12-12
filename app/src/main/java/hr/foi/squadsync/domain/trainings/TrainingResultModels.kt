package hr.foi.squadsync.domain.trainings

import java.time.Instant

data class ExerciseResultValues(
    val sets: Int? = null,
    val repetitions: Int? = null,
    val weightKg: Double? = null,
    val rpe: Int? = null
)

data class TrainingExerciseResult(
    val id: String,
    val participantId: String,
    val trainingId: String,
    val athleteId: String,
    val planId: String,
    val planItemId: String,
    val exerciseId: String,
    val values: ExerciseResultValues,
    val createdAt: Instant
)

enum class TrainingResultValidationError {
    INVALID_SETS,
    INVALID_REPETITIONS,
    INVALID_WEIGHT,
    INVALID_RPE
}
