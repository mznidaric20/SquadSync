package hr.foi.squadsync.wear.data.measurements

import android.os.SystemClock
import hr.foi.squadsync.core.measurements.MeasurementSource
import hr.foi.squadsync.core.measurements.MeasurementType
import hr.foi.squadsync.core.measurements.SensorMeasurement
import hr.foi.squadsync.core.measurements.TrainingMeasurements
import java.time.Clock
import java.time.Instant
import java.util.UUID

class WearMeasurementSource(
    private val heartRateSensor: HeartRateSensor? = null,
    private val elapsedRealtime: () -> Long = {
        SystemClock.elapsedRealtime()
    },
    private val clock: Clock = Clock.systemUTC()
) : MeasurementSource {

    private var participantId: String? = null
    private var trainingSessionId: String? = null

    private var startedAt: Long? = null
    private var finishedAt: Long? = null

    private var startedAtInstant: Instant? = null
    private var finishedAtInstant: Instant? = null

    private val measurementLock = Any()
    private val measurements = mutableListOf<SensorMeasurement>()
    private var activeSessionId: String? = null

    override suspend fun start(participantId: String) {
        require(participantId.isNotBlank())

        check(startedAt == null || finishedAt != null) {
            "Trening je već pokrenut."
        }

        val sessionId = UUID.randomUUID().toString()

        this.participantId = participantId
        trainingSessionId = sessionId

        startedAt = elapsedRealtime()
        finishedAt = null

        startedAtInstant = clock.instant()
        finishedAtInstant = null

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
                                measuredAt = clock.instant(),
                                trainingSessionId = sessionId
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
            startedAtInstant = null
            finishedAtInstant = null
            trainingSessionId = null
            this.participantId = null

            throw exception
        }
    }

    override suspend fun getMeasurements(): TrainingMeasurements {
        val start = checkNotNull(startedAt) {
            "Trening nije pokrenut."
        }

        val participant = checkNotNull(participantId)
        val sessionId = checkNotNull(trainingSessionId)
        val currentTime = finishedAt ?: elapsedRealtime()

        val durationSeconds = ((currentTime - start) / 1000L)
            .coerceIn(0L, Int.MAX_VALUE.toLong())
            .toInt()

        return TrainingMeasurements(
            participantId = participant,
            durationSeconds = durationSeconds,
            measurements = synchronized(measurementLock) {
                measurements.toList()
            },
            trainingSessionId = sessionId,
            startedAt = startedAtInstant,
            finishedAt = finishedAtInstant
        )
    }

    override suspend fun stop(): TrainingMeasurements {
        checkNotNull(startedAt) {
            "Trening nije pokrenut."
        }

        if (finishedAt == null) {
            synchronized(measurementLock) {
                finishedAt = elapsedRealtime()
                finishedAtInstant = clock.instant()
                activeSessionId = null
            }
        }

        heartRateSensor?.stop()

        return getMeasurements()
    }
}