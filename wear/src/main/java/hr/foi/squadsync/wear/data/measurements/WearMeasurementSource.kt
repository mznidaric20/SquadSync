package hr.foi.squadsync.wear.data.measurements

import android.os.SystemClock
import hr.foi.squadsync.core.measurements.MeasurementSource
import hr.foi.squadsync.core.measurements.MeasurementType
import hr.foi.squadsync.core.measurements.SensorMeasurement
import hr.foi.squadsync.core.measurements.TrainingMeasurements
import java.time.Instant
import java.util.UUID

class WearMeasurementSource(
    private val heartRateSensor: HeartRateSensor? = null,
    private val elapsedRealtime: () -> Long = {
        SystemClock.elapsedRealtime()
    }
) : MeasurementSource {

    private var participantId: String? = null
    private var startedAt: Long? = null
    private var finishedAt: Long? = null

    private val measurementLock = Any()
    private val measurements = mutableListOf<SensorMeasurement>()
    private var activeSessionId: String? = null

    override suspend fun start(participantId: String) {
        require(participantId.isNotBlank())

        check(startedAt == null || finishedAt != null) {
            "Trening je već pokrenut."
        }

        this.participantId = participantId
        startedAt = elapsedRealtime()
        finishedAt = null

        val sessionId = UUID.randomUUID().toString()

        synchronized(measurementLock) {
            measurements.clear()
            activeSessionId = sessionId
        }

        try {
            heartRateSensor?.start { heartRate ->
                synchronized(measurementLock) {
                    if (
                        activeSessionId == sessionId &&
                        heartRate.isFinite() &&
                        heartRate > 0
                    ) {
                        measurements.add(
                            SensorMeasurement(
                                id = UUID.randomUUID().toString(),
                                participantId = participantId,
                                type = MeasurementType.HEART_RATE,
                                value = heartRate,
                                measuredAt = Instant.now()
                            )
                        )
                    }
                }
            }
        } catch (exception: Exception) {
            synchronized(measurementLock) {
                activeSessionId = null
                measurements.clear()
            }

            startedAt = null
            finishedAt = null
            this.participantId = null

            throw exception
        }
    }

    override suspend fun getMeasurements(): TrainingMeasurements {
        val start = checkNotNull(startedAt) {
            "Trening nije pokrenut."
        }

        val participant = checkNotNull(participantId)
        val currentTime = finishedAt ?: elapsedRealtime()

        val durationSeconds = ((currentTime - start) / 1000L)
            .coerceIn(0L, Int.MAX_VALUE.toLong())
            .toInt()

        return TrainingMeasurements(
            participantId = participant,
            durationSeconds = durationSeconds,
            measurements = synchronized(measurementLock) {
                measurements.toList()
            }
        )
    }

    override suspend fun stop(): TrainingMeasurements {
        checkNotNull(startedAt) {
            "Trening nije pokrenut."
        }

        if (finishedAt == null) {
            finishedAt = elapsedRealtime()

            synchronized(measurementLock) {
                activeSessionId = null
            }
        }

        heartRateSensor?.stop()

        return getMeasurements()
    }
}