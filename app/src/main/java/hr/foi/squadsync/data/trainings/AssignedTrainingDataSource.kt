package hr.foi.squadsync.data.trainings

import hr.foi.squadsync.domain.auth.AuthSession
import hr.foi.squadsync.domain.trainings.AssignedTraining

interface AssignedTrainingDataSource {

    suspend fun getAssignedTrainings(
        session: AuthSession
    ): List<AssignedTraining>
}