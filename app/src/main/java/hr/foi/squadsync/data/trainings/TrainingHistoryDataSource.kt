package hr.foi.squadsync.data.trainings

import hr.foi.squadsync.domain.auth.AuthSession
import hr.foi.squadsync.domain.trainings.TrainingHistoryEntry
import hr.foi.squadsync.domain.trainings.TrainingHistoryExercise

interface TrainingHistoryDataSource {
    suspend fun getTrainingHistory(session: AuthSession): List<TrainingHistoryEntry>
    suspend fun getHistoryExercises(session: AuthSession, trainingId: String): List<TrainingHistoryExercise>
}
