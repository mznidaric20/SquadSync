package hr.foi.squadsync.data.trainings

import hr.foi.squadsync.domain.auth.AuthSession
import hr.foi.squadsync.domain.trainings.Training

interface TrainingDataSource {
    suspend fun save(session: AuthSession, training: Training)
    suspend fun getByTeam(session: AuthSession, teamId: String, includePast: Boolean = false): List<Training>
}
