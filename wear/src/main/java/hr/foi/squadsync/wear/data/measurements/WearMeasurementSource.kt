package hr.foi.squadsync.wear.data.measurements

import hr.foi.squadsync.core.measurements.MeasurementSource
import hr.foi.squadsync.core.measurements.TrainingMeasurements
import android.os.SystemClock

class WearMeasurementSource(
    private val elapsedRealtime: () -> Long = {
        SystemClock.elapsedRealtime()
    }
) : MeasurementSource {

    private var participantId: String? = null
    private var startedAt: Long? = null
    private var finishedAt: Long? = null

    override suspend fun start(participantId: String) {
        require(participantId.isNotBlank())

        check(startedAt == null || finishedAt != null) {
            "Trening je već pokrenut."
        }

        this.participantId = participantId
        startedAt = elapsedRealtime()
        finishedAt = null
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
            measurements = emptyList()
        )
    }

    override suspend fun stop(): TrainingMeasurements {
        checkNotNull(startedAt) {
            "Trening nije pokrenut."
        }

        if (finishedAt == null) {
            finishedAt = elapsedRealtime()
        }

        return getMeasurements()
    }
}