package hr.foi.squadsync.domain.plans

data class SaveTrainingPlanRequest(
    val id: String,
    val name: String,
    val exercises: List<PlanExercise>
)

interface TrainingPlanRepository {
    suspend fun savePlan(request: SaveTrainingPlanRequest): String
    suspend fun getPlans(): List<SavedTrainingPlan>
}

data class SavedTrainingPlan(
    val id: String,
    val name: String,
    val exercises: List<PlanExercise>
)

enum class TrainingPlanError {
    NAME_REQUIRED,
    EXERCISES_REQUIRED,
    INVALID_PARAMETERS,
    SESSION_REQUIRED,
    ACCESS_DENIED,
    DATA_UNAVAILABLE
}

class TrainingPlanException(val error: TrainingPlanError, cause: Throwable? = null) : Exception(cause)
