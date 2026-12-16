package hr.foi.squadsync.data.trainings

import hr.foi.squadsync.domain.auth.AuthRepository
import hr.foi.squadsync.domain.trainings.TrainingHistoryEntry
import hr.foi.squadsync.domain.trainings.TrainingHistoryRepository

class DefaultTrainingHistoryRepository(
    private val authRepository: AuthRepository,
    private val dataSource: TrainingHistoryDataSource
) : TrainingHistoryRepository {
    override suspend fun getTrainingHistory(): List<TrainingHistoryEntry> =
        authRepository.withAthleteTrainingSession { session ->
            dataSource.getTrainingHistory(session).sortedByDescending { it.startsAt }
        }
}
