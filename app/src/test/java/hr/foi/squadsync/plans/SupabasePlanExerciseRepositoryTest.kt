package hr.foi.squadsync.plans

import hr.foi.squadsync.data.remote.SupabasePlanExerciseRepository
import hr.foi.squadsync.domain.auth.SessionState
import hr.foi.squadsync.domain.auth.UserRole
import hr.foi.squadsync.domain.plans.PlanExercise
import hr.foi.squadsync.domain.plans.PlanExerciseError
import hr.foi.squadsync.domain.plans.PlanExerciseException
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
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class SupabasePlanExerciseRepositoryTest {
    private val auth = TestAuthRepository()
    private var status = HttpStatusCode.OK
    private var response = "[]"
    private var offline = false
    private var signOutDuringResponse = false
    private lateinit var client: SupabaseClient
    private lateinit var engine: MockEngine
    private lateinit var repository: SupabasePlanExerciseRepository

    @Before fun setUp() = runBlocking {
        auth.sessionState.value = SessionState.Authenticated(coachSession)
        engine = MockEngine {
            if (offline) throw IOException("Testni prekid veze")
            if (signOutDuringResponse) auth.sessionState.value = SessionState.SignedOut
            respond(response, status, headersOf(HttpHeaders.ContentType, "application/json"))
        }
        client = createSupabaseClient("https://squadsync.example.test", "sb_publishable_test") {
            httpEngine = engine
            install(Auth) { minimalConfig() }
            install(Postgrest)
        }
        client.auth.awaitInitialization()
        signInAs(coachSession.user.id)
        repository = SupabasePlanExerciseRepository(client, auth)
    }

    @After fun tearDown() = runBlocking { client.close() }

    @Test fun readsOnlyCoachExercisesWithTheirDefaultParameters() = runBlocking {
        response = """[{"id":"squat","naziv":"Cucanj","serije":3,"ponavljanja":10,"opterecenje_kg":40.0},
            {"id":"run","naziv":"Trcanje","serije":null,"ponavljanja":null,"opterecenje_kg":null}]"""
        assertEquals(listOf(PlanExercise("squat", "Cucanj", 3, 10, 40.0), PlanExercise("run", "Trcanje")),
            repository.getExercises())
        val request = engine.requestHistory.single()
        assertEquals(HttpMethod.Get, request.method)
        assertEquals("/rest/v1/vjezbe", request.url.encodedPath)
        assertEquals("eq.${coachSession.user.id}", request.url.parameters["trener_id"])
        assertEquals("id,naziv,serije,ponavljanja,opterecenje_kg", request.url.parameters["select"])
        assertTrue(request.url.parameters["order"]!!.startsWith("naziv.asc"))
    }

    @Test fun signedOutUserAndAthleteAreRejectedBeforeHttp() = runBlocking {
        auth.sessionState.value = SessionState.SignedOut
        assertEquals(PlanExerciseError.SESSION_REQUIRED, failure())
        auth.sessionState.value = SessionState.Authenticated(
            coachSession.copy(user = coachSession.user.copy(role = UserRole.ATHLETE))
        )
        assertEquals(PlanExerciseError.ACCESS_DENIED, failure())
        assertTrue(engine.requestHistory.isEmpty())
    }

    @Test fun missingOrDifferentSupabaseUserIsRejectedBeforeHttp() = runBlocking {
        client.auth.clearSession()
        assertEquals(PlanExerciseError.SESSION_REQUIRED, failure())
        signInAs("other-coach")
        assertEquals(PlanExerciseError.SESSION_REQUIRED, failure())
        assertTrue(engine.requestHistory.isEmpty())
    }

    @Test fun apiAndNetworkErrorsAreNotReportedAsAnEmptyBank() = runBlocking {
        response = """{"message":"Testna API pogreska"}"""
        for ((httpStatus, expected) in listOf(
            HttpStatusCode.Unauthorized to PlanExerciseError.SESSION_REQUIRED,
            HttpStatusCode.Forbidden to PlanExerciseError.ACCESS_DENIED,
            HttpStatusCode.InternalServerError to PlanExerciseError.DATA_UNAVAILABLE
        )) {
            status = httpStatus
            assertEquals(expected, failure())
        }
        offline = true
        assertEquals(PlanExerciseError.DATA_UNAVAILABLE, failure())
    }

    @Test fun responseAfterLogoutDoesNotReturnExercises() = runBlocking {
        response = """[{"id":"squat","naziv":"Cucanj"}]"""
        signOutDuringResponse = true
        assertEquals(PlanExerciseError.SESSION_REQUIRED, failure())
    }

    private suspend fun signInAs(userId: String) {
        client.auth.importSession(UserSession(
            accessToken = "test-access-token", refreshToken = "test-refresh", expiresIn = 3600,
            tokenType = "bearer", user = UserInfo(aud = "authenticated", id = userId)
        ))
    }

    private suspend fun failure(): PlanExerciseError {
        try {
            repository.getExercises()
            throw AssertionError("Ocekivana je pogreska dohvata vjezbi")
        } catch (e: PlanExerciseException) {
            return e.error
        }
    }
}
