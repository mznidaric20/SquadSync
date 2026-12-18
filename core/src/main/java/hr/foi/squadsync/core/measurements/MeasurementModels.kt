package hr.foi.squadsync.core.measurements

import java.time.Instant

enum class MeasurementType(val databaseValue: String) {
    HEART_RATE("puls"),
    STEPS("koraci"),
    CALORIES("kalorije"),
    DISTANCE("udaljenost"),
    SPO2("spo2")
}

data class SensorMeasurement(
    val id: String,
    val participantId: String,
    val type: MeasurementType,
    val value: Double,
    val measuredAt: Instant,
    val trainingSessionId: String? = null
)

data class TrainingMeasurements(
    val participantId: String,
    val durationSeconds: Int,
    val measurements: List<SensorMeasurement>,
    val trainingSessionId: String? = null,
    val startedAt: Instant? = null,
    val finishedAt: Instant? = null,
    val liveHeartRateBpm: Double? = measurements
        .lastOrNull { it.type == MeasurementType.HEART_RATE }
        ?.value
)