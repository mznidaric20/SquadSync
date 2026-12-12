package hr.foi.squadsync.trainings

import hr.foi.squadsync.data.remote.SupabaseTrainingResultDataSource
import hr.foi.squadsync.data.trainings.DefaultTrainingResultRepository
import hr.foi.squadsync.domain.auth.SessionState
import hr.foi.squadsync.domain.auth.UserRole
import hr.foi.squadsync.domain.trainings.ExerciseResultValues
import hr.foi.squadsync.domain.trainings.TrainingResultError
import hr.foi.squadsync.domain.trainings.TrainingResultException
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
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.time.Instant

class TrainingResultApiTest {
    private val session = coachSession.copy(
        user = coachSession.user.copy(role = UserRole.ATHLETE),
        expiresAtEpochMillis = Long.MAX_VALUE
    )
    private val auth = TestAuthRepository()
    private val entries = linkedMapOf(
        "item-1" to ExerciseResultValues(rpe = 6),
        "item-2" to ExerciseResultValues(sets = 3, repetitions = 10, weightKg = 0.0)
    )
    private val rows = """[
        {"id":"result-1","sudionik_id":"participant","termin_id":"training","sportas_id":"${session.user.id}",
         "plan_id":"plan","stavka_plana_id":"item-1","vjezba_id":"squat","serije":null,"rpe":6,
         "created_at":"2026-12-11T12:00:00+00:00"},
        {"id":"result-2","sudionik_id":"participant","termin_id":"training","sportas_id":"${session.user.id}",
         "plan_id":"plan","stavka_plana_id":"item-2","vjezba_id":"squat","serije":3,"ponavljanja":10,
         "opterecenje_kg":0,"created_at":"2026-12-11T12:00:00+00:00"}
    ]"""
    private var response = rows
    private var status = HttpStatusCode.OK
    private var offline = false
    private var signOutDuringResponse = false
    private lateinit var client: SupabaseClient
    private lateinit var engine: MockEngine
    private lateinit var repository: DefaultTrainingResultRepository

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
        repository = DefaultTrainingResultRepository(auth, SupabaseTrainingResultDataSource(client))
    }

    @After
    fun tearDown() = runBlocking { client.close() }

    @Test
    fun fetchesResultsByTrainingAndAthleteAndMapsBothOccurrences() = runBlocking {
        val results = repository.getResults("training")
        assertEquals(entries, results.associate { it.planItemId to it.values })
        assertEquals(listOf("squat", "squat"), results.map { it.exerciseId })
        assertEquals("participant", results.first().participantId)
        assertEquals("plan", results.first().planId)
        assertEquals(Instant.parse("2026-12-11T12:00:00Z"), results.first().createdAt)

        val http = engine.requestHistory.single()
        assertEquals(HttpMethod.Get, http.method)
        assertEquals("/rest/v1/rezultati_vjezbi", http.url.encodedPath)
        assertEquals("eq.training", http.url.parameters["termin_id"])
        assertEquals("eq.${session.user.id}", http.url.parameters["sportas_id"])
        response = "[]"
        assertTrue(repository.getResults("training").isEmpty())
    }

    @Test
    fun savesBothItemsWithOneRpcAndUsesSameKeysForRetryAndUpdate() = runBlocking {
        status = HttpStatusCode.InternalServerError
        response = """{"message":"Unavailable"}"""
        assertEquals(TrainingResultError.DATA_UNAVAILABLE, failure { repository.saveResults("training", entries) })
        status = HttpStatusCode.OK
        response = rows
        val saved = repository.saveResults("training", entries)
        assertEquals(listOf("result-1", "result-2"), saved.map { it.id })
        val (attempt, retry) = engine.requestHistory
        assertEquals(2, engine.requestHistory.size)
        assertEquals(HttpMethod.Post, retry.method)
        assertEquals("/rest/v1/rpc/spremi_rezultate_vjezbi", retry.url.encodedPath)
        val body = retry.body.toByteArray().decodeToString()
        assertEquals(attempt.body.toByteArray().decodeToString(), body)
        val payload = Json.parseToJsonElement(body).jsonObject
        assertEquals(setOf("p_termin_id", "p_rezultati"), payload.keys)
        assertEquals(JsonPrimitive("training"), payload["p_termin_id"])
        val items = payload.getValue("p_rezultati").jsonArray.map { it.jsonObject }
        assertEquals(listOf(JsonPrimitive("item-1"), JsonPrimitive("item-2")), items.map { it["stavka_plana_id"] })
        assertEquals(JsonNull, items[0]["serije"])
        assertEquals(JsonNull, items[1]["rpe"])
        assertEquals(JsonPrimitive(0.0), items[1]["opterecenje_kg"])

        response = rows.replace("\"rpe\":6", "\"rpe\":7")
        val updated = repository.saveResults("training", entries + ("item-1" to ExerciseResultValues(rpe = 7)))
        assertEquals(saved.map { it.id }, updated.map { it.id })
        assertEquals(7, updated.single { it.planItemId == "item-1" }.values.rpe)
    }

    @Test
    fun rejectsWrongSupabaseUserBeforeAnyHttpRequest() = runBlocking {
        client.auth.clearSession()
        assertEquals(TrainingResultError.SESSION_REQUIRED, failure { repository.getResults("training") })
        signInAs("other-athlete")
        assertEquals(TrainingResultError.SESSION_REQUIRED, failure { repository.saveResults("training", entries) })
        assertTrue(engine.requestHistory.isEmpty())
    }

    @Test
    fun mapsHttpAndNetworkErrorsAndRejectsLateResponseAfterSignOut() = runBlocking {
        response = """{"message":"Test error"}"""
        for ((httpStatus, expected) in listOf(
            HttpStatusCode.BadRequest to TrainingResultError.INVALID_PARAMETERS,
            HttpStatusCode.Conflict to TrainingResultError.INVALID_PARAMETERS,
            HttpStatusCode.Unauthorized to TrainingResultError.SESSION_REQUIRED,
            HttpStatusCode.Forbidden to TrainingResultError.ACCESS_DENIED
        )) {
            status = httpStatus
            assertEquals(expected, failure { repository.saveResults("training", entries) })
        }
        offline = true
        assertEquals(TrainingResultError.DATA_UNAVAILABLE, failure { repository.getResults("training") })
        offline = false
        status = HttpStatusCode.OK
        response = rows
        signOutDuringResponse = true
        assertEquals(TrainingResultError.SESSION_REQUIRED, failure { repository.getResults("training") })
    }

    private suspend fun failure(action: suspend () -> Any?): TrainingResultError {
        try {
            action()
            error("Expected training result error")
        } catch (e: TrainingResultException) {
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
