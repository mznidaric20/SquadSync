package hr.foi.squadsync.trainings

import hr.foi.squadsync.data.trainings.DefaultTrainingRepository
import hr.foi.squadsync.data.trainings.TrainingDataSource
import hr.foi.squadsync.domain.auth.AuthSession
import hr.foi.squadsync.domain.auth.SessionState
import hr.foi.squadsync.domain.auth.UserRole
import hr.foi.squadsync.domain.trainings.Training
import hr.foi.squadsync.domain.trainings.TrainingError
import hr.foi.squadsync.domain.trainings.TrainingException
import hr.foi.squadsync.teams.TestAuthRepository
import hr.foi.squadsync.teams.TestTeamRepository
import hr.foi.squadsync.teams.coachSession
import hr.foi.squadsync.teams.foreignTeam
import hr.foi.squadsync.teams.ownTeam
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class TrainingRepositoryTest {
    private val now = Instant.parse("2026-11-28T10:00:00Z")
    private val start = LocalDateTime.of(2026, 11, 29, 18, 30)
    private val session = coachSession.copy(expiresAtEpochMillis = now.plusSeconds(3600).toEpochMilli())
    private val auth = TestAuthRepository().apply {
        sessionState.value = SessionState.Authenticated(session)
    }
    private val teams = TestTeamRepository()
    private val source = MemoryTrainingDataSource()
    private val repository = DefaultTrainingRepository(auth, teams, source, { now }, ZoneId.of("Europe/Zagreb"))

    @Test fun createsTrainingForSelectedTeamAndConvertsLocalTime() = runTest {
        val training = repository.createTraining(ownTeam.id, start)

        assertEquals(ownTeam.id, training.teamId)
        assertEquals(Instant.parse("2026-11-29T17:30:00Z"), training.startsAt)
        assertEquals(listOf(training), source.trainings)
        assertTrue(training.id.isNotBlank())
    }

    @Test fun rejectsPastTimeWithoutSaving() = runTest {
        assertEquals(TrainingError.INVALID_TIME, failure {
            repository.createTraining(ownTeam.id, start.minusDays(2))
        })
        assertTrue(source.trainings.isEmpty())
    }

    @Test fun rejectsTimeThatDoesNotExistDuringDaylightSavingChange() = runTest {
        assertEquals(TrainingError.INVALID_TIME, failure {
            repository.createTraining(ownTeam.id, LocalDateTime.of(2027, 3, 28, 2, 30))
        })
        assertTrue(source.trainings.isEmpty())
    }

    @Test fun athleteCannotCreateOrReadTrainings() = runTest {
        auth.sessionState.value = SessionState.Authenticated(
            session.copy(user = session.user.copy(role = UserRole.ATHLETE))
        )
        assertEquals(TrainingError.ACCESS_DENIED, failure { repository.createTraining(ownTeam.id, start) })
        assertEquals(TrainingError.ACCESS_DENIED, failure { repository.getTrainings(ownTeam.id) })
        assertEquals(0, source.reads)
        assertTrue(source.trainings.isEmpty())
    }

    @Test fun coachCannotCreateOrReadAnotherTeamsTrainings() = runTest {
        assertEquals(TrainingError.ACCESS_DENIED, failure { repository.createTraining(foreignTeam.id, start) })
        assertEquals(TrainingError.ACCESS_DENIED, failure { repository.getTrainings(foreignTeam.id) })
        assertEquals(0, source.reads)
        assertTrue(source.trainings.isEmpty())
    }

    @Test fun signedOutAndExpiredSessionsCannotReadTrainings() = runTest {
        auth.sessionState.value = SessionState.SignedOut
        assertEquals(TrainingError.SESSION_REQUIRED, failure { repository.getTrainings(ownTeam.id) })
        auth.sessionState.value = SessionState.Authenticated(session.copy(expiresAtEpochMillis = now.toEpochMilli()))
        assertEquals(TrainingError.SESSION_REQUIRED, failure { repository.getTrainings(ownTeam.id) })
        assertEquals(0, source.reads)
    }

    @Test fun scheduleContainsOnlyFutureTrainingsOfSelectedTeamInDateOrder() = runTest {
        val earlier = Training("early", ownTeam.id, now.plusSeconds(3600))
        val later = Training("late", ownTeam.id, now.plusSeconds(7200))
        source.trainings.addAll(listOf(
            later,
            Training("foreign", foreignTeam.id, now.plusSeconds(3600)),
            Training("past", ownTeam.id, now.minusSeconds(60)),
            earlier
        ))

        assertEquals(listOf(earlier, later), repository.getTrainings(ownTeam.id))
    }

    @Test fun attendanceCanIncludePastTrainingsWithoutIncludingAnotherTeamsData() = runTest {
        val past = Training("past", ownTeam.id, now.minusSeconds(3600))
        val future = Training("future", ownTeam.id, now.plusSeconds(3600))
        source.trainings.addAll(listOf(future, Training("foreign", foreignTeam.id, now.minusSeconds(7200)), past))
        assertEquals(listOf(past, future), repository.getTrainings(ownTeam.id, includePast = true))
        assertEquals(listOf(future), repository.getTrainings(ownTeam.id))
    }

    @Test fun signingOutDuringLoadingDoesNotReturnThePreviousUsersSchedule() = runTest {
        source.readGate = CompletableDeferred()
        val result = async { failure { repository.getTrainings(ownTeam.id) } }
        testScheduler.runCurrent()
        auth.signOut()
        source.readGate!!.complete(Unit)

        assertEquals(TrainingError.SESSION_REQUIRED, result.await())
    }

    private suspend fun failure(action: suspend () -> Any?): TrainingError {
        try {
            action()
            throw AssertionError("Očekivana je pogreška rasporeda")
        } catch (e: TrainingException) {
            return e.error
        }
    }
}

private class MemoryTrainingDataSource : TrainingDataSource {
    val trainings = mutableListOf<Training>()
    var reads = 0
    var readGate: CompletableDeferred<Unit>? = null

    override suspend fun save(session: AuthSession, training: Training) {
        trainings.add(training)
    }

    override suspend fun getByTeam(session: AuthSession, teamId: String, includePast: Boolean): List<Training> {
        reads++
        readGate?.await()
        return trainings.toList()
    }
}
