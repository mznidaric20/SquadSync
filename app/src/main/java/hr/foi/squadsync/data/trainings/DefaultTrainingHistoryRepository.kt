package hr.foi.squadsync.data.trainings

import hr.foi.squadsync.domain.auth.AuthRepository
import hr.foi.squadsync.domain.trainings.TrainingHistoryEntry
import hr.foi.squadsync.domain.trainings.TrainingHistoryExercise
import hr.foi.squadsync.domain.trainings.TrainingHistoryRepository

class DefaultTrainingHistoryRepository(
    private val authRepository: AuthRepository,
    private val dataSource: TrainingHistoryDataSource
) : TrainingHistoryRepository {
    override suspend fun getTrainingHistory(): List<TrainingHistoryEntry> =
        authRepository.withAthleteTrainingSession { session ->
            dataSource.getTrainingHistory(session).sortedByDescending { it.startsAt }
        }

    override suspend fun getHistoryExercises(trainingId: String): List<TrainingHistoryExercise> =
        authRepository.withAthleteTrainingSession { session ->
            require(trainingId.isNotBlank())
            dataSource.getHistoryExercises(session, trainingId)
        }
}
