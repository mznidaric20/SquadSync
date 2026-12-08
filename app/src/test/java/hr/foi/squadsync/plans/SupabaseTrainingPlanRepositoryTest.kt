package hr.foi.squadsync.plans

import hr.foi.squadsync.data.remote.SupabaseTrainingPlanRepository
import hr.foi.squadsync.domain.auth.SessionState
import hr.foi.squadsync.domain.auth.UserRole
import hr.foi.squadsync.domain.plans.*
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
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.*
import java.io.IOException
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class SupabaseTrainingPlanRepositoryTest {
    private val session = coachSession.copy(expiresAtEpochMillis = Long.MAX_VALUE)
    private val auth = TestAuthRepository()
    private val request = SaveTrainingPlanRequest(
        "30000000-0000-0000-0000-000000000001", "  Trening snage  ", listOf(
            PlanExercise("squat", "Čučanj", 3, 10, 40.0),
            PlanExercise("pushup", "Sklekovi"), PlanExercise("squat", "Čučanj", 3, 10, 40.0)
        )
    )
    private var response = "\"${request.id}\""
    private var status = HttpStatusCode.OK
    private var offline = false
    private var signOutDuringResponse = false
    private lateinit var client: SupabaseClient
    private lateinit var engine: MockEngine
    private lateinit var repository: SupabaseTrainingPlanRepository

    @Before fun setUp() = runBlocking {
        auth.sessionState.value = SessionState.Authenticated(session)
        engine = MockEngine {
            if (offline) throw IOException("Prekid veze")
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
        repository = SupabaseTrainingPlanRepository(client, auth)
    }

    @After fun tearDown() = runBlocking { client.close() }

    @Test fun savesNameAndOrderedParameterSnapshotsThroughOneRpc() = runBlocking {
        assertEquals(request.id, repository.savePlan(request))
        val http = engine.requestHistory.single()
        assertEquals(HttpMethod.Post, http.method)
        assertEquals("/rest/v1/rpc/spremi_plan_treninga", http.url.encodedPath)
        val body = Json.parseToJsonElement(http.body.toByteArray().decodeToString()).jsonObject
        assertEquals(request.id, body["p_plan_id"]!!.jsonPrimitive.content)
        assertEquals("Trening snage", body["p_naziv"]!!.jsonPrimitive.content)
        val items = body["p_vjezbe"]!!.jsonArray
        assertEquals(listOf("squat", "pushup", "squat"), items.map { it.jsonObject["vjezba_id"]!!.jsonPrimitive.content })
        assertEquals(40.0, items[0].jsonObject["opterecenje_kg"]!!.jsonPrimitive.double, 0.001)
        assertEquals(JsonNull, items[1].jsonObject["serije"])
        assertFalse(body.containsKey("trener_id")) // Vlasnika odreduje prijava u bazi.
    }

    @Test fun retrySendsTheSamePlanIdAndContent() = runBlocking {
        status = HttpStatusCode.InternalServerError
        response = """{"message":"Prekid"}"""
        assertEquals(TrainingPlanError.DATA_UNAVAILABLE, failure())
        status = HttpStatusCode.OK
        response = "\"${request.id}\""
        assertEquals(request.id, repository.savePlan(request))
        assertEquals(engine.requestHistory[0].body.toByteArray().decodeToString(),
            engine.requestHistory[1].body.toByteArray().decodeToString())
    }

    @Test fun invalidDraftSignedOutAthleteAndExpiredSessionAreRejectedBeforeHttp() = runBlocking {
        assertEquals(TrainingPlanError.NAME_REQUIRED, failure(request.copy(name = " ")))
        auth.sessionState.value = SessionState.SignedOut
        assertEquals(TrainingPlanError.SESSION_REQUIRED, failure())
        auth.sessionState.value = SessionState.Authenticated(session.copy(user = session.user.copy(role = UserRole.ATHLETE)))
        assertEquals(TrainingPlanError.ACCESS_DENIED, failure())
        auth.sessionState.value = SessionState.Authenticated(session.copy(expiresAtEpochMillis = 0))
        assertEquals(TrainingPlanError.SESSION_REQUIRED, failure())
        assertTrue(engine.requestHistory.isEmpty())
    }

    @Test fun missingOrDifferentSupabaseSessionIsRejectedBeforeHttp() = runBlocking {
        client.auth.clearSession()
        assertEquals(TrainingPlanError.SESSION_REQUIRED, failure())
        signInAs("other-coach")
        assertEquals(TrainingPlanError.SESSION_REQUIRED, failure())
        assertTrue(engine.requestHistory.isEmpty())
    }

    @Test fun apiAndNetworkFailuresDoNotReportSuccessfulSaving() = runBlocking {
        response = """{"message":"Testna pogreska"}"""
        for ((httpStatus, expected) in listOf(
            HttpStatusCode.BadRequest to TrainingPlanError.INVALID_PARAMETERS,
            HttpStatusCode.Unauthorized to TrainingPlanError.SESSION_REQUIRED,
            HttpStatusCode.Forbidden to TrainingPlanError.ACCESS_DENIED,
            HttpStatusCode.InternalServerError to TrainingPlanError.DATA_UNAVAILABLE
        )) {
            status = httpStatus
            assertEquals(expected, failure())
        }
        offline = true
        assertEquals(TrainingPlanError.DATA_UNAVAILABLE, failure())
    }

    @Test fun logoutDuringSavingAndUnexpectedResultAreNotShownAsSuccess() = runBlocking {
        response = "\"other-id\""
        assertEquals(TrainingPlanError.DATA_UNAVAILABLE, failure())
        response = "\"${request.id}\""
        signOutDuringResponse = true
        assertEquals(TrainingPlanError.SESSION_REQUIRED, failure())
    }

    @Test fun readsOnlyOwnedPlansAndUsesOrderedStoredParametersInsteadOfExerciseDefaults() = runBlocking {
        response = """[{"id":"plan-a","naziv":"Snaga","stavke_plana":[
            {"redni_broj":2,"serije":4,"ponavljanja":12,"opterecenje_kg":null,"vjezbe":{"id":"pushup","naziv":"Sklekovi"}},
            {"redni_broj":1,"serije":3,"ponavljanja":10,"opterecenje_kg":40,"vjezbe":{"id":"squat","naziv":"Čučanj","serije":8,"opterecenje_kg":90}},
            {"redni_broj":3,"serije":null,"ponavljanja":null,"opterecenje_kg":null,"vjezbe":{"id":"squat","naziv":"Čučanj"}}
        ]}]"""
        val plan = repository.getPlans().single()
        assertEquals("Snaga", plan.name)
        assertEquals(listOf("squat", "pushup", "squat"), plan.exercises.map { it.id })
        assertEquals(3, plan.exercises[0].sets)
        assertEquals(40.0, plan.exercises[0].weightKg!!, 0.001)
        assertNull(plan.exercises[2].sets)
        val http = engine.requestHistory.single()
        assertEquals(HttpMethod.Get, http.method)
        assertEquals("/rest/v1/planovi_treninga", http.url.encodedPath)
        assertEquals("eq.${session.user.id}", http.url.parameters["trener_id"])
        assertTrue(http.url.parameters["select"]!!.contains("stavke_plana(redni_broj,serije,ponavljanja,opterecenje_kg,vjezbe(id,naziv))"))
        assertTrue(http.url.parameters["order"]!!.startsWith("naziv.asc"))
    }

    @Test fun emptyResponseIsAcceptedButHttpFailureOrMissingExerciseDoesNotBecomeEmptyList() = runBlocking {
        response = "[]"
        assertTrue(repository.getPlans().isEmpty())
        response = """[{"id":"plan-a","naziv":"Snaga","stavke_plana":[{"redni_broj":1,"vjezbe":null}]}]"""
        assertEquals(TrainingPlanError.DATA_UNAVAILABLE, readFailure())
        status = HttpStatusCode.Forbidden
        response = """{"message":"Pristup odbijen"}"""
        assertEquals(TrainingPlanError.ACCESS_DENIED, readFailure())
    }

    @Test fun listResponseAfterLogoutIsRejected() = runBlocking {
        response = "[]"
        signOutDuringResponse = true
        assertEquals(TrainingPlanError.SESSION_REQUIRED, readFailure())
    }

    private suspend fun readFailure(): TrainingPlanError {
        try {
            repository.getPlans()
            throw AssertionError("Ocekivana je pogreska dohvata")
        } catch (e: TrainingPlanException) {
            return e.error
        }
    }

    private suspend fun failure(value: SaveTrainingPlanRequest = request): TrainingPlanError {
        try {
            repository.savePlan(value)
            throw AssertionError("Ocekivana je pogreska spremanja")
        } catch (e: TrainingPlanException) {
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
