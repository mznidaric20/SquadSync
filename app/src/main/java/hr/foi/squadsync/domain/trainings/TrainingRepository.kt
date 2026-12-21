package hr.foi.squadsync.domain.trainings

import java.time.Instant
import java.time.LocalDateTime

data class Training(
    val id: String,
    val teamId: String,
    val startsAt: Instant
)

interface TrainingRepository {
    suspend fun createTraining(teamId: String, startsAt: LocalDateTime): Training
    /** Returns the team's schedule; attendance can also include past trainings. */
    suspend fun getTrainings(teamId: String, includePast: Boolean = false): List<Training>
}

enum class TrainingError { SESSION_REQUIRED, ACCESS_DENIED, INVALID_TIME, DATA_UNAVAILABLE }

class TrainingException(val error: TrainingError, cause: Throwable? = null) : Exception(error.name, cause)
