package hr.foi.squadsync.data.trainings

import hr.foi.squadsync.domain.auth.AuthSession
import hr.foi.squadsync.domain.trainings.TrainingHistoryEntry

fun interface TrainingHistoryDataSource {
    suspend fun getTrainingHistory(session: AuthSession): List<TrainingHistoryEntry>
}
