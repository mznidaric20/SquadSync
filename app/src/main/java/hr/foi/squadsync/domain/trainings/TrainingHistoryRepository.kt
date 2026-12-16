package hr.foi.squadsync.domain.trainings

import java.time.Instant

data class TrainingHistoryEntry(
    val id: String,
    val name: String,
    val startsAt: Instant
)

interface TrainingHistoryRepository {
    /** Started trainings with saved results for the current athlete, newest first. */
    suspend fun getTrainingHistory(): List<TrainingHistoryEntry>
}
