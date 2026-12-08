package hr.foi.squadsync.domain.exercises

interface ExerciseRepository {

    suspend fun createExercise(
        request: CreateExerciseRequest
    ): Exercise

    suspend fun getExercises(
        trainerId: String
    ): List<Exercise>
}