package hr.foi.squadsync.domain.trainings

import java.time.Instant
import hr.foi.squadsync.domain.plans.PlanExercise

data class AssignedTraining(
    val id: String,
    val name: String,
    val teamId: String,
    val planId: String?,
    val startsAt: Instant,
    val exercises: List<AssignedTrainingExercise> = emptyList()
)

enum class AssignedTrainingError {
    SESSION_REQUIRED,
    ACCESS_DENIED,
    DATA_UNAVAILABLE
}

class AssignedTrainingException(
    val error: AssignedTrainingError,
    cause: Throwable? = null
) : Exception(error.name, cause)

data class AssignedTrainingExercise(
    val planItemId: String,
    val exercise: PlanExercise
)