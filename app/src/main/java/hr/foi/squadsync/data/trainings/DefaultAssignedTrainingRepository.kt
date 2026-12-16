package hr.foi.squadsync.data.trainings

import hr.foi.squadsync.domain.auth.AuthRepository
import hr.foi.squadsync.domain.auth.AuthSession
import hr.foi.squadsync.domain.auth.SessionState
import hr.foi.squadsync.domain.auth.UserRole
import hr.foi.squadsync.domain.trainings.AssignedTraining
import hr.foi.squadsync.domain.trainings.AssignedTrainingError
import hr.foi.squadsync.domain.trainings.AssignedTrainingException
import hr.foi.squadsync.domain.trainings.AssignedTrainingRepository
import kotlinx.coroutines.CancellationException

class DefaultAssignedTrainingRepository(
    private val authRepository: AuthRepository,
    private val dataSource: AssignedTrainingDataSource
) : AssignedTrainingRepository {

    override suspend fun getAssignedTrainings(): List<AssignedTraining> =
        authRepository.withAthleteTrainingSession { session ->
            dataSource.getAssignedTrainings(session).sortedBy { it.startsAt }
        }
}

internal suspend fun <T> AuthRepository.withAthleteTrainingSession(
    load: suspend (AuthSession) -> T
): T {
    try {
        val session = requireAthlete()

        val trainings = load(session)

        val current = requireAthlete()

        if (
            current.user.id != session.user.id ||
            current.accessToken != session.accessToken
        ) {
            throw AssignedTrainingException(
                AssignedTrainingError.SESSION_REQUIRED
            )
        }

        return trainings

    } catch (e: CancellationException) {
        throw e
    } catch (e: AssignedTrainingException) {
        throw e
    } catch (e: Exception) {
        throw AssignedTrainingException(
            AssignedTrainingError.DATA_UNAVAILABLE,
            e
        )
    }
}

private fun AuthRepository.requireAthlete(): AuthSession {
    val session =
        (sessionState.value
                as? SessionState.Authenticated)?.session
            ?: throw AssignedTrainingException(
                AssignedTrainingError.SESSION_REQUIRED
            )

    if (
        session.accessToken.isBlank() ||
        session.isExpired(System.currentTimeMillis())
    ) {
        throw AssignedTrainingException(
            AssignedTrainingError.SESSION_REQUIRED
        )
    }

    if (session.user.role != UserRole.ATHLETE) {
        throw AssignedTrainingException(
            AssignedTrainingError.ACCESS_DENIED
        )
    }

    return session
}
