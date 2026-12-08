package hr.foi.squadsync.core.measurements

interface MeasurementSource {

    suspend fun start(participantId: String)

    suspend fun getMeasurements(): TrainingMeasurements

    suspend fun stop(): TrainingMeasurements
}