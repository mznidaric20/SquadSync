package hr.foi.squadsync.domain.plans

interface PlanExerciseRepository {
    // Vraca postojece vjezbe prijavljenog trenera, poredane po nazivu.
    suspend fun getExercises(): List<PlanExercise>
}

enum class PlanExerciseError {
    SESSION_REQUIRED, ACCESS_DENIED, DATA_UNAVAILABLE
}

class PlanExerciseException(val error: PlanExerciseError, cause: Throwable? = null) : Exception(error.name, cause)
