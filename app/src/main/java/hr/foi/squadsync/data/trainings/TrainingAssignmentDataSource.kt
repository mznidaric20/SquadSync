package hr.foi.squadsync.data.trainings

import hr.foi.squadsync.domain.auth.AuthSession
import hr.foi.squadsync.domain.trainings.TrainingAssignment
import hr.foi.squadsync.domain.trainings.TrainingPlan

interface TrainingAssignmentDataSource {

    suspend fun getPlans(
        session: AuthSession
    ): List<TrainingPlan>

    suspend fun getAssignedAthleteIds(
        session: AuthSession,
        trainingId: String
    ): List<String>

    suspend fun getAssignedPlanId(
        session: AuthSession,
        trainingId: String,
        teamId: String
    ): String?

    suspend fun assignTraining(
        session: AuthSession,
        assignment: TrainingAssignment
    )
}