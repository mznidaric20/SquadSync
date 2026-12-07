package hr.foi.squadsync.domain.trainings

interface TrainingAssignmentRepository {

    suspend fun getAvailablePlans(): List<TrainingPlan>

    suspend fun getTeamAthletes(
        teamId: String
    ): List<TrainingParticipant>

    suspend fun getAssignedAthleteIds(
        trainingId: String
    ): List<String>

    suspend fun assignTraining(
        assignment: TrainingAssignment
    )
}