package hr.foi.squadsync.domain.trainings

data class TrainingPlan(
    val id: String,
    val name: String
)

data class TrainingParticipant(
    val id: String,
    val firstName: String,
    val lastName: String
) {
    val fullName: String
        get() = "$firstName $lastName"
}

data class TrainingAssignment(
    val trainingId: String,
    val teamId: String,
    val planId: String,
    val athleteIds: List<String>
)

enum class TrainingAssignmentError {
    SESSION_REQUIRED,
    ACCESS_DENIED,
    INVALID_SELECTION,
    DATA_UNAVAILABLE
}

class TrainingAssignmentException(
    val error: TrainingAssignmentError,
    cause: Throwable? = null
) : Exception(error.name, cause)