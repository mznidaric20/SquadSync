package hr.foi.squadsync.trainings

import hr.foi.squadsync.data.trainings.DefaultTrainingResultRepository
import hr.foi.squadsync.data.trainings.TrainingResultDataSource
import hr.foi.squadsync.domain.auth.AuthSession
import hr.foi.squadsync.domain.auth.SessionState
import hr.foi.squadsync.domain.auth.UserRole
import hr.foi.squadsync.domain.trainings.ExerciseResultValues
import hr.foi.squadsync.domain.trainings.TrainingExerciseResult
import hr.foi.squadsync.domain.trainings.TrainingResultError
import hr.foi.squadsync.domain.trainings.TrainingResultException
import hr.foi.squadsync.teams.TestAuthRepository
import hr.foi.squadsync.teams.coachSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class TrainingResultRepositoryTest {
    private val session = coachSession.copy(
        user = coachSession.user.copy(role = UserRole.ATHLETE),
        expiresAtEpochMillis = Long.MAX_VALUE
    )
    private val auth = TestAuthRepository().apply {
        sessionState.value = SessionState.Authenticated(session)
    }
    private val first = TrainingExerciseResult(
        "result-1", "participant", "training", session.user.id,
        "plan", "item-1", "squat", ExerciseResultValues(rpe = 6), Instant.EPOCH
    )
    private val second = first.copy(id = "result-2", planItemId = "item-2", values = ExerciseResultValues(sets = 3))
    private val source = FakeDataSource()
    private val repository = DefaultTrainingResultRepository(auth, source)

    @Test
    fun keepsResultsForBothOccurrencesOfAnExercise() = runTest {
        val saved = listOf(first, second)
        val entries = saved.associate { it.planItemId to it.values }
        source.response = saved

        assertEquals(saved, repository.getResults("training"))
        assertEquals(saved, repository.saveResults("training", entries))
        assertEquals(session, source.requestedSession)
        assertEquals("training", source.requestedTraining)
        assertEquals(entries, source.requestedValues)
    }

    @Test
    fun rejectsBlankIdsEmptyResultsAndInvalidMetricsBeforeCallingDataSource() = runTest {
        assertEquals(TrainingResultError.INVALID_PARAMETERS, failure { repository.getResults(" ") })
        val invalid = listOf(
            emptyMap(),
            mapOf("" to first.values),
            mapOf(first.planItemId to ExerciseResultValues()),
            mapOf(first.planItemId to ExerciseResultValues(weightKg = Double.POSITIVE_INFINITY)),
            mapOf(first.planItemId to ExerciseResultValues(rpe = 11))
        )
        for (entries in invalid) {
            assertEquals(TrainingResultError.INVALID_PARAMETERS, failure {
                repository.saveResults("training", entries)
            })
        }
        assertNull(source.requestedSession)
    }

    @Test
    fun rejectsSignedOutExpiredAndCoachSessionsBeforeCallingDataSource() = runTest {
        auth.sessionState.value = SessionState.SignedOut
        assertEquals(TrainingResultError.SESSION_REQUIRED, failure { repository.getResults("training") })
        auth.sessionState.value = SessionState.Authenticated(session.copy(expiresAtEpochMillis = 0))
        assertEquals(TrainingResultError.SESSION_REQUIRED, failure { repository.getResults("training") })
        auth.sessionState.value = SessionState.Authenticated(coachSession.copy(expiresAtEpochMillis = Long.MAX_VALUE))
        assertEquals(TrainingResultError.ACCESS_DENIED, failure { repository.getResults("training") })
        assertNull(source.requestedSession)
    }

    @Test
    fun rejectsIncompleteDuplicateAndOutOfScopeResponses() = runTest {
        source.response = listOf(first)
        assertEquals(TrainingResultError.DATA_UNAVAILABLE, failure {
            repository.saveResults("training", mapOf(first.planItemId to first.values, second.planItemId to second.values))
        })
        for (unexpected in listOf(
            listOf(first, first),
            listOf(first.copy(trainingId = "other")),
            listOf(first.copy(athleteId = "other"))
        )) {
            source.response = unexpected
            assertEquals(TrainingResultError.DATA_UNAVAILABLE, failure { repository.getResults("training") })
        }
    }

    @Test
    fun rejectsResponseWhenSessionChangesDuringRequest() = runTest {
        source.response = listOf(first)
        source.onRequest = { auth.sessionState.value = SessionState.SignedOut }
        assertEquals(TrainingResultError.SESSION_REQUIRED, failure { repository.getResults("training") })
    }

    @Test
    fun preservesCoroutineCancellation() = runTest {
        val cancellation = CancellationException("Test")
        source.onRequest = { throw cancellation }
        try {
            repository.getResults("training")
            error("Expected cancellation")
        } catch (e: CancellationException) {
            assertEquals(cancellation, e)
        }
    }

    private suspend fun failure(action: suspend () -> Any?): TrainingResultError {
        try {
            action()
            error("Expected training result error")
        } catch (e: TrainingResultException) {
            return e.error
        }
    }

    private class FakeDataSource : TrainingResultDataSource {
        var response = emptyList<TrainingExerciseResult>()
        var requestedSession: AuthSession? = null
        var requestedTraining: String? = null
        var requestedValues: Map<String, ExerciseResultValues>? = null
        var onRequest: () -> Unit = {}

        override suspend fun getResults(session: AuthSession, trainingId: String): List<TrainingExerciseResult> {
            requestedSession = session
            requestedTraining = trainingId
            onRequest()
            return response
        }

        override suspend fun saveResults(
            session: AuthSession,
            trainingId: String,
            resultsByPlanItemId: Map<String, ExerciseResultValues>
        ): List<TrainingExerciseResult> {
            requestedValues = resultsByPlanItemId
            return getResults(session, trainingId)
        }
    }
}
