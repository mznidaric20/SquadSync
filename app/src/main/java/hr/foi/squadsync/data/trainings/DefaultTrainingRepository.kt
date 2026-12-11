package hr.foi.squadsync.data.trainings

import hr.foi.squadsync.domain.auth.AuthRepository
import hr.foi.squadsync.domain.auth.AuthSession
import hr.foi.squadsync.domain.auth.SessionState
import hr.foi.squadsync.domain.auth.UserRole
import hr.foi.squadsync.domain.teams.TeamError
import hr.foi.squadsync.domain.teams.TeamException
import hr.foi.squadsync.domain.teams.TeamRepository
import hr.foi.squadsync.domain.trainings.Training
import hr.foi.squadsync.domain.trainings.TrainingError
import hr.foi.squadsync.domain.trainings.TrainingException
import hr.foi.squadsync.domain.trainings.TrainingRepository
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.CancellationException

class DefaultTrainingRepository(
    private val authRepository: AuthRepository,
    private val teamRepository: TeamRepository,
    private val dataSource: TrainingDataSource,
    private val now: () -> Instant = Instant::now,
    private val zone: ZoneId = ZoneId.systemDefault()
) : TrainingRepository {
    override suspend fun createTraining(teamId: String, startsAt: LocalDateTime): Training =
        withOwnTeam(teamId) { session ->
            val instant = startsAt.atZone(zone).toInstant()
            if (!instant.isAfter(now()) || instant.atZone(zone).toLocalDateTime() != startsAt) {
                throw TrainingException(TrainingError.INVALID_TIME)
            }
            val training = Training(UUID.randomUUID().toString(), teamId, instant)
            dataSource.save(session, training)
            training
        }

    override suspend fun getTrainings(teamId: String, includePast: Boolean): List<Training> =
        withOwnTeam(teamId) { session ->
            dataSource.getByTeam(session, teamId, includePast)
                .filter { it.teamId == teamId && (includePast || !it.startsAt.isBefore(now())) }
                .sortedBy { it.startsAt }
        }

    private suspend fun <T> withOwnTeam(teamId: String, action: suspend (AuthSession) -> T): T {
        try {
            val initial = requireCoach()
            // Koristimo postojeći dohvat vlastitih momčadi, bez učitavanja članova.
            val teams = teamRepository.getMyTeams()
            val session = requireCoach()
            if (session.user.id != initial.user.id) {
                throw TrainingException(TrainingError.SESSION_REQUIRED)
            }
            if (teams.none { it.id == teamId && it.coachId == session.user.id }) {
                throw TrainingException(TrainingError.ACCESS_DENIED)
            }
            val result = action(session)
            val current = requireCoach()
            if (current.user.id != session.user.id || current.accessToken != session.accessToken) {
                throw TrainingException(TrainingError.SESSION_REQUIRED)
            }
            return result
        } catch (e: CancellationException) {
            throw e
        } catch (e: TrainingException) {
            throw e
        } catch (e: TeamException) {
            val error = when (e.error) {
                TeamError.SESSION_REQUIRED -> TrainingError.SESSION_REQUIRED
                TeamError.ACCESS_DENIED, TeamError.NOT_FOUND -> TrainingError.ACCESS_DENIED
                TeamError.DATA_UNAVAILABLE -> TrainingError.DATA_UNAVAILABLE
            }
            throw TrainingException(error, e)
        } catch (e: Exception) {
            throw TrainingException(TrainingError.DATA_UNAVAILABLE, e)
        }
    }

    private fun requireCoach(): AuthSession {
        val session = (authRepository.sessionState.value as? SessionState.Authenticated)?.session
            ?: throw TrainingException(TrainingError.SESSION_REQUIRED)
        if (session.accessToken.isBlank() || session.isExpired(now().toEpochMilli())) {
            throw TrainingException(TrainingError.SESSION_REQUIRED)
        }
        if (session.user.role != UserRole.COACH) {
            throw TrainingException(TrainingError.ACCESS_DENIED)
        }
        return session
    }
}
