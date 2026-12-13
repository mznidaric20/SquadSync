package hr.foi.squadsync.domain.exercises

data class Exercise(
    val id: String,
    val trainerId: String,
    val name: String,
    val sets: Int? = null,
    val repetitions: Int? = null,
    val weightKg: Double? = null
)

data class CreateExerciseRequest(
    val trainerId: String,
    val name: String,
    val sets: Int? = null,
    val repetitions: Int? = null,
    val weightKg: Double? = null
)