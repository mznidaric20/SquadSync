package hr.foi.squadsync.domain.trainings

interface TrainingResultRepository {
    suspend fun getResults(trainingId: String): List<TrainingExerciseResult>

    suspend fun saveResults(
        trainingId: String,
        resultsByPlanItemId: Map<String, ExerciseResultValues>
    ): List<TrainingExerciseResult>
}

enum class TrainingResultError {
    SESSION_REQUIRED,
    ACCESS_DENIED,
    INVALID_PARAMETERS,
    DATA_UNAVAILABLE
}

class TrainingResultException(
    val error: TrainingResultError,
    cause: Throwable? = null
) : Exception(error.name, cause)
