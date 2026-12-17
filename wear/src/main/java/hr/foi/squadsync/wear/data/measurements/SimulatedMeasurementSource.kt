package hr.foi.squadsync.wear.data.measurements

import hr.foi.squadsync.core.measurements.MeasurementSource
import hr.foi.squadsync.core.measurements.MeasurementType
import hr.foi.squadsync.core.measurements.SensorMeasurement
import hr.foi.squadsync.core.measurements.TrainingMeasurements
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.UUID
import kotlin.random.Random

class SimulatedMeasurementSource(
    private val clock: Clock = Clock.systemUTC(),
    private val random: Random = Random.Default
) : MeasurementSource {

    private var participantId: String? = null
    private var trainingSessionId: String? = null
    private var startedAt: Instant? = null
    private var finishedAt: Instant? = null

    private val measurements = mutableListOf<SensorMeasurement>()

    override suspend fun start(participantId: String) {
        require(participantId.isNotBlank()) {
            "Participant ID must not be blank."
        }

        check(startedAt == null || finishedAt != null) {
            "Measurement session is already active."
        }

        this.participantId = participantId
        trainingSessionId = UUID.randomUUID().toString()
        startedAt = clock.instant()
        finishedAt = null
        measurements.clear()
    }

    override suspend fun getMeasurements(): TrainingMeasurements {
        val start = checkNotNull(startedAt) {
            "Measurement session has not started."
        }

        val participant = checkNotNull(participantId)
        val sessionId = checkNotNull(trainingSessionId)
        val currentTime = finishedAt ?: clock.instant()

        val durationSeconds = Duration
            .between(start, currentTime)
            .seconds
            .coerceIn(0L, Int.MAX_VALUE.toLong())
            .toInt()

        generateMeasurements(
            participantId = participant,
            trainingSessionId = sessionId,
            startedAt = start,
            durationSeconds = durationSeconds
        )

        return TrainingMeasurements(
            participantId = participant,
            durationSeconds = durationSeconds,
            measurements = measurements.toList(),
            trainingSessionId = sessionId,
            startedAt = start,
            finishedAt = finishedAt
        )
    }

    override suspend fun stop(): TrainingMeasurements {
        checkNotNull(startedAt) {
            "Measurement session has not started."
        }

        if (finishedAt == null) {
            finishedAt = clock.instant()
        }

        return getMeasurements()
    }

    private fun generateMeasurements(
        participantId: String,
        trainingSessionId: String,
        startedAt: Instant,
        durationSeconds: Int
    ) {
        while (measurements.size < durationSeconds) {
            val measurementSecond = measurements.size.toLong() + 1

            val previousHeartRate =
                measurements.lastOrNull()?.value ?: 80.0

            val heartRate = (
                    previousHeartRate + random.nextInt(-3, 5)
                    ).coerceIn(60.0, 180.0)

            measurements.add(
                SensorMeasurement(
                    id = UUID.randomUUID().toString(),
                    participantId = participantId,
                    type = MeasurementType.HEART_RATE,
                    value = heartRate,
                    measuredAt = startedAt.plusSeconds(measurementSecond),
                    trainingSessionId = trainingSessionId
                )
            )
        }
    }
}