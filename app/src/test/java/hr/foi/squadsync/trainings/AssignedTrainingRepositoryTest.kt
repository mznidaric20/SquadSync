package hr.foi.squadsync.trainings

import hr.foi.squadsync.data.trainings.AssignedTrainingDataSource
import hr.foi.squadsync.data.trainings.DefaultAssignedTrainingRepository
import hr.foi.squadsync.domain.auth.AuthSession
import hr.foi.squadsync.domain.auth.SessionState
import hr.foi.squadsync.domain.auth.UserRole
import hr.foi.squadsync.domain.trainings.AssignedTraining
import hr.foi.squadsync.domain.trainings.AssignedTrainingError
import hr.foi.squadsync.domain.trainings.AssignedTrainingException
import hr.foi.squadsync.teams.TestAuthRepository
import hr.foi.squadsync.teams.coachSession
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

class AssignedTrainingRepositoryTest {

    private val session = coachSession.copy(
        user = coachSession.user.copy(
            role = UserRole.ATHLETE
        ),
        expiresAtEpochMillis = Long.MAX_VALUE
    )

    private val auth = TestAuthRepository().apply {
        sessionState.value = SessionState.Authenticated(session)
    }

    private val source = FakeAssignedTrainingDataSource()

    private val repository = DefaultAssignedTrainingRepository(
        authRepository = auth,
        dataSource = source
    )

    private val first = AssignedTraining(
        id = "training-1",
        name = "Trening snage",
        teamId = "team-1",
        planId = "plan-1",
        startsAt = Instant.parse("2026-12-10T16:00:00Z")
    )

    private val second = first.copy(
        id = "training-2",
        name = "Kondicijski trening",
        startsAt = Instant.parse("2026-12-12T16:00:00Z")
    )

    @Test
    fun athleteCanReadAssignedTrainings() = runTest {
        source.trainings = listOf(first, second)

        assertEquals(
            listOf(first, second),
            repository.getAssignedTrainings()
        )

        assertEquals(session, source.requestedSession)
    }

    @Test
    fun trainingsAreSortedChronologically() = runTest {
        source.trainings = listOf(second, first)

        assertEquals(
            listOf(first, second),
            repository.getAssignedTrainings()
        )
    }

    @Test
    fun athleteWithoutAssignmentsReceivesEmptyList() = runTest {
        assertTrue(
            repository.getAssignedTrainings().isEmpty()
        )
    }

    @Test
    fun coachCannotAccessAthleteTrainings() = runTest {
        auth.sessionState.value = SessionState.Authenticated(
            session.copy(
                user = session.user.copy(role = UserRole.COACH)
            )
        )

        assertEquals(
            AssignedTrainingError.ACCESS_DENIED,
            failure { repository.getAssignedTrainings() }
        )

        assertEquals(0, source.calls)
    }

    @Test
    fun signedOutUserCannotAccessTrainings() = runTest {
        auth.sessionState.value = SessionState.SignedOut

        assertEquals(
            AssignedTrainingError.SESSION_REQUIRED,
            failure { repository.getAssignedTrainings() }
        )

        assertEquals(0, source.calls)
    }

    @Test
    fun expiredSessionCannotAccessTrainings() = runTest {
        auth.sessionState.value = SessionState.Authenticated(
            session.copy(expiresAtEpochMillis = 0L)
        )

        assertEquals(
            AssignedTrainingError.SESSION_REQUIRED,
            failure { repository.getAssignedTrainings() }
        )

        assertEquals(0, source.calls)
    }

    @Test
    fun dataSourceFailureIsHandled() = runTest {
        source.failOnLoad = true

        assertEquals(
            AssignedTrainingError.DATA_UNAVAILABLE,
            failure { repository.getAssignedTrainings() }
        )
    }

    @Test
    fun signingOutDuringLoadingRejectsResult() = runTest {
        source.trainings = listOf(first)

        val gate = CompletableDeferred<Unit>()
        source.gate = gate

        val result = async {
            failure { repository.getAssignedTrainings() }
        }

        testScheduler.runCurrent()

        auth.signOut()
        gate.complete(Unit)

        assertEquals(
            AssignedTrainingError.SESSION_REQUIRED,
            result.await()
        )
    }

    private suspend fun failure(
        action: suspend () -> Any?
    ): AssignedTrainingError {
        try {
            action()
            throw AssertionError("Expected training error")
        } catch (e: AssignedTrainingException) {
            return e.error
        }
    }

    private class FakeAssignedTrainingDataSource :
        AssignedTrainingDataSource {

        var trainings = emptyList<AssignedTraining>()
        var failOnLoad = false
        var gate: CompletableDeferred<Unit>? = null
        var requestedSession: AuthSession? = null
        var calls = 0

        override suspend fun getAssignedTrainings(
            session: AuthSession
        ): List<AssignedTraining> {

            calls++
            requestedSession = session
            gate?.await()

            if (failOnLoad) {
                throw IllegalStateException("Data source error")
            }

            return trainings
        }
    }
}
