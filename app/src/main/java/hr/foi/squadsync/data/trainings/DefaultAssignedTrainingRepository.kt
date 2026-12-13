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

    override suspend fun getAssignedTrainings(): List<AssignedTraining> {
        try {
            val session = requireAthlete()

            val trainings = dataSource.getAssignedTrainings(session)

            val current = requireAthlete()

            if (
                current.user.id != session.user.id ||
                current.accessToken != session.accessToken
            ) {
                throw AssignedTrainingException(
                    AssignedTrainingError.SESSION_REQUIRED
                )
            }

            return trainings.sortedBy { it.startsAt }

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

    private fun requireAthlete(): AuthSession {
        val session =
            (authRepository.sessionState.value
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
}
