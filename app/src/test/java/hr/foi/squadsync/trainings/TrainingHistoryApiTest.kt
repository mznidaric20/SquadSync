package hr.foi.squadsync.trainings

import hr.foi.squadsync.data.remote.SupabaseTrainingHistoryDataSource
import hr.foi.squadsync.data.trainings.DefaultTrainingHistoryRepository
import hr.foi.squadsync.domain.auth.SessionState
import hr.foi.squadsync.domain.auth.UserRole
import hr.foi.squadsync.domain.trainings.AssignedTrainingError
import hr.foi.squadsync.domain.trainings.AssignedTrainingException
import hr.foi.squadsync.domain.trainings.ExerciseResultValues
import hr.foi.squadsync.teams.TestAuthRepository
import hr.foi.squadsync.teams.coachSession
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.minimalConfig
import io.github.jan.supabase.auth.user.UserInfo
import io.github.jan.supabase.auth.user.UserSession
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class TrainingHistoryApiTest {
    private val session = coachSession.copy(
        user = coachSession.user.copy(role = UserRole.ATHLETE),
        expiresAtEpochMillis = Long.MAX_VALUE
    )
    private val auth = TestAuthRepository()
    private var response = "[]"
    private var status = HttpStatusCode.OK
    private var offline = false
    private var signOutDuringResponse = false
    private lateinit var client: SupabaseClient
    private lateinit var engine: MockEngine
    private lateinit var repository: DefaultTrainingHistoryRepository

    @Before
    fun setUp() = runBlocking {
        auth.sessionState.value = SessionState.Authenticated(session)
        engine = MockEngine {
            if (offline) throw IOException("Offline")
            if (signOutDuringResponse) auth.sessionState.value = SessionState.SignedOut
            respond(response, status, headersOf(HttpHeaders.ContentType, "application/json"))
        }
        client = createSupabaseClient("https://squadsync.example.test", "sb_publishable_test") {
            httpEngine = engine
            install(Auth) { minimalConfig() }
            install(Postgrest)
        }
        client.auth.awaitInitialization()
        signInAs(session.user.id)
        val clock = Clock.fixed(Instant.parse("2026-12-16T12:00:00Z"), ZoneOffset.UTC)
        repository = DefaultTrainingHistoryRepository(auth, SupabaseTrainingHistoryDataSource(client, clock))
    }

    @After
    fun tearDown() = runBlocking { client.close() }

    @Test
    fun emptyHistoryUsesOnlyCurrentAthletesResults() = runBlocking {
        assertTrue(repository.getTrainingHistory().isEmpty())
        val url = engine.requestHistory.single().url
        assertEquals("/rest/v1/termini_treninga", url.encodedPath)
        assertEquals("lte.2026-12-16T12:00:00Z", url.parameters["pocetak"])
        assertEquals("eq.${session.user.id}", url.parameters["rezultati_vjezbi.sportas_id"])
        assertTrue(url.parameters["select"]!!.contains("rezultati_vjezbi!rezultati_vjezbi_termin_plan_fkey!inner"))
        assertTrue(url.parameters["order"]!!.startsWith("pocetak.desc"))
    }

    @Test
    fun includesPastSlotAndExactStartAcrossTimeZones() = runBlocking {
        val result = """{"sportas_id":"${session.user.id}"}"""
        response = """[
            {"id":"past","pocetak":"2026-12-16T12:59:59+01:00","rezultati_vjezbi":[$result]},
            {"id":"now","pocetak":"2026-12-16T07:00:00-05:00","rezultati_vjezbi":[$result]}
        ]"""
        assertEquals(listOf("now", "past"), repository.getTrainingHistory().map { it.id })
    }

    @Test
    fun excludesFutureSlotEvenWithSavedResult() = runBlocking {
        response = """[{"id":"future","pocetak":"2026-12-16T07:00:01-05:00",
            "rezultati_vjezbi":[{"sportas_id":"${session.user.id}"}]}]"""
        assertTrue(repository.getTrainingHistory().isEmpty())
    }

    @Test
    fun multipleResultsInOneSlotProduceOneEntryAndNewestSlotComesFirst() = runBlocking {
        val result = """{"sportas_id":"${session.user.id}"}"""
        response = """[
            {"id":"a","pocetak":"2026-12-10T12:00:00Z","naziv":" ",
             "planovi_treninga":{"naziv":"Plan"},"rezultati_vjezbi":[$result,$result]},
            {"id":"b","pocetak":"2026-12-12T13:00:00+01:00","naziv":"Trening B",
             "rezultati_vjezbi":[$result]}
        ]"""
        val entries = repository.getTrainingHistory()
        assertEquals(listOf("b", "a"), entries.map { it.id })
        assertEquals(listOf("Trening B", "Plan"), entries.map { it.name })
        assertEquals(Instant.parse("2026-12-12T12:00:00Z"), entries.first().startsAt)
    }

    @Test
    fun rejectsMissingOrForeignResults() = runBlocking {
        for (results in listOf("[]", """[{"sportas_id":"other"}]""")) {
            response = """[{"id":"a","pocetak":"2026-12-10T12:00:00Z","rezultati_vjezbi":$results}]"""
            assertEquals(AssignedTrainingError.DATA_UNAVAILABLE, failure { repository.getTrainingHistory() })
        }
    }

    @Test
    fun rejectsCoachAndMismatchedUserBeforeRequest() = runBlocking {
        auth.sessionState.value = SessionState.Authenticated(
            session.copy(user = session.user.copy(role = UserRole.COACH))
        )
        assertEquals(AssignedTrainingError.ACCESS_DENIED, failure { repository.getTrainingHistory() })
        auth.sessionState.value = SessionState.Authenticated(session)
        signInAs("other")
        assertEquals(AssignedTrainingError.SESSION_REQUIRED, failure { repository.getTrainingHistory() })
        assertTrue(engine.requestHistory.isEmpty())
    }

    @Test
    fun mapsErrorsAndRejectsLateResponse() = runBlocking {
        response = """{"message":"Test error"}"""
        status = HttpStatusCode.Forbidden
        assertEquals(AssignedTrainingError.ACCESS_DENIED, failure { repository.getTrainingHistory() })
        offline = true
        assertEquals(AssignedTrainingError.DATA_UNAVAILABLE, failure { repository.getTrainingHistory() })
        offline = false
        status = HttpStatusCode.OK
        response = "[]"
        signOutDuringResponse = true
        assertEquals(AssignedTrainingError.SESSION_REQUIRED, failure { repository.getTrainingHistory() })
    }

    private fun detailsResponse(athleteId: String = session.user.id) = """[{
        "id":"a","pocetak":"2026-12-10T12:00:00Z",
        "planovi_treninga":{"naziv":"Plan","stavke_plana":[
            {"id":"third","redni_broj":3,"vjezbe":{"naziv":"Squat"}},
            {"id":"first","redni_broj":1,"vjezbe":{"naziv":"Squat"}},
            {"id":"second","redni_broj":2,"vjezbe":{"naziv":"Press"}}
        ]},
        "rezultati_vjezbi":[
            {"sportas_id":"$athleteId","stavka_plana_id":"third","rpe":8},
            {"sportas_id":"${session.user.id}","stavka_plana_id":"first",
             "serije":3,"ponavljanja":10,"opterecenje_kg":12.5,"rpe":6}
        ]
    }]"""

    @Test
    fun detailsMatchRepeatedExercisesByPlanItemAndPreservePartialAndMissingValues() = runBlocking {
        response = detailsResponse()
        val items = repository.getHistoryExercises("a")
        assertEquals(listOf("first", "second", "third"), items.map { it.planItemId })
        assertEquals(listOf("Squat", "Press", "Squat"), items.map { it.name })
        assertEquals(ExerciseResultValues(3, 10, 12.5, 6), items[0].result)
        assertEquals(null, items[1].result)
        assertEquals(ExerciseResultValues(rpe = 8), items[2].result)
        val params = engine.requestHistory.single().url.parameters
        assertEquals("eq.a", params["id"])
        assertEquals("eq.${session.user.id}", params["rezultati_vjezbi.sportas_id"])
        assertEquals("lte.2026-12-16T12:00:00Z", params["pocetak"])
        assertTrue(params["select"]!!.contains("stavka_plana_id,serije,ponavljanja,opterecenje_kg,rpe"))
    }

    @Test
    fun zeroWeightAloneIsARecordedResult() = runBlocking {
        response = detailsResponse().replace("\"rpe\":8", "\"opterecenje_kg\":0")
        val third = repository.getHistoryExercises("a").single { it.planItemId == "third" }
        assertEquals(ExerciseResultValues(weightKg = 0.0), third.result)
    }

    @Test
    fun detailsRejectDuplicateItemsOrResultsAndInvalidResultMappings() = runBlocking {
        val valid = detailsResponse()
        for (invalid in listOf(
            valid.replace("\"id\":\"second\"", "\"id\":\"first\""),
            valid.replace("\"stavka_plana_id\":\"third\"", "\"stavka_plana_id\":\"first\""),
            valid.replace("\"stavka_plana_id\":\"third\"", "\"stavka_plana_id\":\"unknown\""),
            valid.replace("\"rpe\":8", "\"rpe\":null")
        )) {
            response = invalid
            assertEquals(AssignedTrainingError.DATA_UNAVAILABLE, failure { repository.getHistoryExercises("a") })
        }
    }

    @Test
    fun signOutWhileReadingDetailsRejectsLateResponse() = runBlocking {
        response = detailsResponse()
        signOutDuringResponse = true
        assertEquals(AssignedTrainingError.SESSION_REQUIRED, failure { repository.getHistoryExercises("a") })
    }

    @Test
    fun detailsRejectForeignResultsWrongSlotFutureSlotAndMissingRows() = runBlocking {
        for (invalid in listOf(
            detailsResponse("other"), detailsResponse().replace("2026-", "2027-"),
            detailsResponse().replace("\"a\"", "\"b\""), "[]"
        )) {
            response = invalid
            assertEquals(AssignedTrainingError.DATA_UNAVAILABLE, failure { repository.getHistoryExercises("a") })
        }
    }

    @Test
    fun detailsRequireAthleteAndRespectForbiddenResponse() = runBlocking {
        auth.sessionState.value = SessionState.Authenticated(
            session.copy(user = session.user.copy(role = UserRole.COACH))
        )
        assertEquals(AssignedTrainingError.ACCESS_DENIED, failure { repository.getHistoryExercises("a") })
        auth.sessionState.value = SessionState.SignedOut
        assertEquals(AssignedTrainingError.SESSION_REQUIRED, failure { repository.getHistoryExercises("a") })
        assertTrue(engine.requestHistory.isEmpty())
        auth.sessionState.value = SessionState.Authenticated(session)
        response = """{"message":"Forbidden"}"""
        status = HttpStatusCode.Forbidden
        assertEquals(AssignedTrainingError.ACCESS_DENIED, failure { repository.getHistoryExercises("a") })
    }

    private suspend fun failure(action: suspend () -> Any?): AssignedTrainingError {
        try {
            action()
            error("Expected training history error")
        } catch (e: AssignedTrainingException) {
            return e.error
        }
    }

    private suspend fun signInAs(id: String) {
        client.auth.importSession(UserSession(
            accessToken = "test-access-token", refreshToken = "test-refresh", expiresIn = 3600,
            tokenType = "bearer", user = UserInfo(aud = "authenticated", id = id)
        ))
    }
}
