package hr.foi.squadsync.domain.trainings

interface AssignedTrainingRepository {

    suspend fun getAssignedTrainings(): List<AssignedTraining>
}