package hr.foi.squadsync.domain.trainings

import java.time.Instant

data class TrainingHistoryEntry(
    val id: String,
    val name: String,
    val startsAt: Instant
)

data class TrainingHistoryExercise(
    val planItemId: String,
    val name: String,
    val result: ExerciseResultValues?
)

interface TrainingHistoryRepository {
    /** Started trainings with saved results for the current athlete, newest first. */
    suspend fun getTrainingHistory(): List<TrainingHistoryEntry>
    suspend fun getHistoryExercises(trainingId: String): List<TrainingHistoryExercise>
}
