package hr.foi.squadsync.data.trainings

import hr.foi.squadsync.domain.auth.AuthSession
import hr.foi.squadsync.domain.trainings.ExerciseResultValues
import hr.foi.squadsync.domain.trainings.TrainingExerciseResult

interface TrainingResultDataSource {
    suspend fun getResults(session: AuthSession, trainingId: String): List<TrainingExerciseResult>

    suspend fun saveResults(
        session: AuthSession,
        trainingId: String,
        resultsByPlanItemId: Map<String, ExerciseResultValues>
    ): List<TrainingExerciseResult>
}
