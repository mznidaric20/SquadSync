package hr.foi.squadsync.attendance

import hr.foi.squadsync.data.attendance.AttendanceDataSource
import hr.foi.squadsync.data.attendance.DefaultAttendanceRepository
import hr.foi.squadsync.domain.attendance.*
import hr.foi.squadsync.domain.auth.AuthSession
import hr.foi.squadsync.domain.auth.SessionState
import hr.foi.squadsync.domain.auth.UserRole
import hr.foi.squadsync.teams.*
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class AttendanceRepositoryTest {
    private val auth = TestAuthRepository()
    private val teams = TestTeamRepository()
    private val source = RepositoryAttendanceSource()
    private val repository = DefaultAttendanceRepository(auth, teams, source, now = { 1_000L })
    private val request = SaveAttendanceRequest(ownTeam.id, "training-a", mapOf(athlete.id to AttendanceStatus.PRESENT))

    @Test fun savesAllMembersAndReadsUpdatesThroughANewRepository() = runTest {
        repository.saveAttendance(request)
        repository.saveAttendance(request)
        repository.saveAttendance(request.copy(marks = mapOf(athlete.id to AttendanceStatus.ABSENT)))
        val reopened = DefaultAttendanceRepository(auth, teams, source, now = { 1_000L })
        assertEquals(mapOf(athlete.id to AttendanceStatus.ABSENT), reopened.getAttendance(ownTeam.id, request.trainingId))
        assertTrue(reopened.getAttendance(ownTeam.id, "another-training").isEmpty())
        assertEquals(1, source.records.size)
        assertEquals(coach.id, source.lastSession?.user?.id)
    }

    @Test fun rejectsEmptyIncompleteAndForeignSelectionsBeforeWriting() = runTest {
        for (invalid in listOf(
            request.copy(teamId = ""), request.copy(trainingId = ""), request.copy(marks = emptyMap()),
            request.copy(marks = mapOf("foreign-athlete" to AttendanceStatus.PRESENT)),
            request.copy(marks = request.marks + ("foreign-athlete" to AttendanceStatus.ABSENT))
        )) assertEquals(AttendanceError.INVALID_SELECTION, failure { repository.saveAttendance(invalid) })
        assertEquals(0, source.writes)
    }

    @Test fun aDifferentCoachsTeamIsRejectedBeforeDataAccess() = runTest {
        teams.teams = listOf(foreignTeam)
        assertEquals(AttendanceError.ACCESS_DENIED, failure { repository.getAttendance(foreignTeam.id, request.trainingId) })
        assertEquals(AttendanceError.ACCESS_DENIED, failure { repository.saveAttendance(request.copy(teamId = foreignTeam.id)) })
        assertEquals(0, source.reads)
        assertEquals(0, source.writes)
    }

    @Test fun anAthleteCannotReadOrSaveAttendance() = runTest {
        auth.sessionState.value = SessionState.Authenticated(
            coachSession.copy(user = coach.copy(role = UserRole.ATHLETE))
        )

        assertEquals(AttendanceError.ACCESS_DENIED, failure {
            repository.getAttendance(ownTeam.id, request.trainingId)
        })
        assertEquals(AttendanceError.ACCESS_DENIED, failure {
            repository.saveAttendance(request)
        })
        assertEquals(0, source.reads)
        assertEquals(0, source.writes)
    }

    private suspend fun failure(action: suspend () -> Any?): AttendanceError {
        try { action(); throw AssertionError("Expected attendance failure") }
        catch (exception: AttendanceException) { return exception.error }
    }
}

private class RepositoryAttendanceSource : AttendanceDataSource {
    val records = mutableMapOf<Pair<String, String>, Map<String, AttendanceStatus>>()
    var reads = 0
    var writes = 0
    var lastSession: AuthSession? = null
    override suspend fun getAttendance(session: AuthSession, teamId: String, trainingId: String): Map<String, AttendanceStatus> {
        reads++
        return records[teamId to trainingId].orEmpty()
    }
    override suspend fun saveAttendance(session: AuthSession, request: SaveAttendanceRequest) {
        writes++
        lastSession = session
        records[request.teamId to request.trainingId] = request.marks.toMap()
    }
}
