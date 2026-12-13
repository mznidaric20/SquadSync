package hr.foi.squadsync.data.attendance

import hr.foi.squadsync.domain.attendance.AttendanceError
import hr.foi.squadsync.domain.attendance.AttendanceException
import hr.foi.squadsync.domain.attendance.AttendanceRepository
import hr.foi.squadsync.domain.attendance.AttendanceStatus
import hr.foi.squadsync.domain.attendance.SaveAttendanceRequest
import hr.foi.squadsync.domain.auth.AuthError
import hr.foi.squadsync.domain.auth.AuthException
import hr.foi.squadsync.domain.auth.AuthRepository
import hr.foi.squadsync.domain.auth.AuthSession
import hr.foi.squadsync.domain.auth.SessionState
import hr.foi.squadsync.domain.auth.UserRole
import hr.foi.squadsync.domain.teams.TeamError
import hr.foi.squadsync.domain.teams.TeamException
import hr.foi.squadsync.domain.teams.TeamRepository
import kotlinx.coroutines.CancellationException

class DefaultAttendanceRepository(
    private val authRepository: AuthRepository,
    private val teamRepository: TeamRepository,
    private val dataSource: AttendanceDataSource,
    private val now: () -> Long = System::currentTimeMillis
) : AttendanceRepository {
    override suspend fun getAttendance(teamId: String, trainingId: String): Map<String, AttendanceStatus> =
        withCoach {
            validateIds(teamId, trainingId)
            val initial = requireCoach()
            val teams = teamRepository.getMyTeams()
            val session = requireCoach()
            if (session.user.id != initial.user.id) throw AttendanceException(AttendanceError.SESSION_REQUIRED)
            if (teams.none { it.id == teamId && it.coachId == session.user.id }) {
                throw AttendanceException(AttendanceError.ACCESS_DENIED)
            }
            dataSource.getAttendance(session, teamId, trainingId).also { requireSameSession(session) }
        }

    override suspend fun saveAttendance(request: SaveAttendanceRequest) = withCoach {
        val marks = request.marks.toMap()
        validateIds(request.teamId, request.trainingId)
        if (marks.isEmpty()) throw AttendanceException(AttendanceError.INVALID_SELECTION)
        val initial = requireCoach()
        val roster = teamRepository.getRoster(request.teamId)
        val session = requireCoach()
        if (session.user.id != initial.user.id) throw AttendanceException(AttendanceError.SESSION_REQUIRED)
        if (roster.team.id != request.teamId || roster.team.coachId != session.user.id) {
            throw AttendanceException(AttendanceError.ACCESS_DENIED)
        }
        if (marks.keys != roster.members.map { it.id }.toSet()) {
            throw AttendanceException(AttendanceError.INVALID_SELECTION)
        }
        requireSameSession(session)
        dataSource.saveAttendance(session, request.copy(marks = marks))
        requireSameSession(session)
    }

    private fun validateIds(teamId: String, trainingId: String) {
        if (teamId.isBlank() || trainingId.isBlank()) throw AttendanceException(AttendanceError.INVALID_SELECTION)
    }

    private fun requireCoach(): AuthSession {
        val session = (authRepository.sessionState.value as? SessionState.Authenticated)?.session
            ?: throw AttendanceException(AttendanceError.SESSION_REQUIRED)
        if (session.accessToken.isBlank() || session.isExpired(now())) {
            throw AttendanceException(AttendanceError.SESSION_REQUIRED)
        }
        if (session.user.role != UserRole.COACH) throw AttendanceException(AttendanceError.ACCESS_DENIED)
        return session
    }

    private fun requireSameSession(expected: AuthSession) {
        val current = requireCoach()
        if (current.user.id != expected.user.id || current.accessToken != expected.accessToken) {
            throw AttendanceException(AttendanceError.SESSION_REQUIRED)
        }
    }

    private suspend fun <T> withCoach(action: suspend () -> T): T {
        try {
            requireCoach()
            return action()
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: AttendanceException) {
            throw exception
        } catch (exception: TeamException) {
            throw AttendanceException(when (exception.error) {
                TeamError.SESSION_REQUIRED -> AttendanceError.SESSION_REQUIRED
                TeamError.ACCESS_DENIED, TeamError.NOT_FOUND -> AttendanceError.ACCESS_DENIED
                TeamError.DATA_UNAVAILABLE -> AttendanceError.DATA_UNAVAILABLE
            }, exception)
        } catch (exception: AuthException) {
            throw AttendanceException(if (exception.error == AuthError.SESSION_EXPIRED) {
                AttendanceError.SESSION_REQUIRED
            } else AttendanceError.DATA_UNAVAILABLE, exception)
        } catch (exception: Exception) {
            throw AttendanceException(AttendanceError.DATA_UNAVAILABLE, exception)
        }
    }
}
