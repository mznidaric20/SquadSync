package hr.foi.squadsync.trainings

import hr.foi.squadsync.data.remote.SupabaseTrainingDataSource
import hr.foi.squadsync.data.trainings.DefaultTrainingRepository
import hr.foi.squadsync.domain.auth.SessionState
import hr.foi.squadsync.domain.trainings.Training
import hr.foi.squadsync.domain.trainings.TrainingError
import hr.foi.squadsync.domain.trainings.TrainingException
import hr.foi.squadsync.teams.TestAuthRepository
import hr.foi.squadsync.teams.TestTeamRepository
import hr.foi.squadsync.teams.coachSession
import hr.foi.squadsync.teams.ownTeam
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
import java.io.IOException
import java.time.Instant
import java.time.LocalDateTime
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class SupabaseTrainingDataSourceTest {
    private val session = coachSession.copy(expiresAtEpochMillis = System.currentTimeMillis() + 3_600_000)
    private val training = Training("20000000-0000-0000-0000-000000000001", ownTeam.id,
        Instant.parse("2030-07-12T16:30:00Z"))
    private var status = HttpStatusCode.OK
    private var response = "[]"
    private var offline = false
    private lateinit var engine: MockEngine
    private lateinit var client: SupabaseClient
    private lateinit var source: SupabaseTrainingDataSource
    private lateinit var repository: DefaultTrainingRepository

    @Before fun setUp() = runBlocking {
        // Pravi Supabase klijent, ali svi HTTP odgovori ostaju unutar testa.
        engine = MockEngine {
            if (offline) throw IOException("Simulirani prekid veze")
            respond(response, status, headersOf(HttpHeaders.ContentType, "application/json"))
        }
        client = createSupabaseClient("https://squadsync.example.test", "sb_publishable_test") {
            httpEngine = engine
            install(Auth) { minimalConfig() }
            install(Postgrest)
        }
        client.auth.awaitInitialization()
        signInAs(session.user.id)
        source = SupabaseTrainingDataSource(client)
        val auth = TestAuthRepository().apply { sessionState.value = SessionState.Authenticated(session) }
        repository = DefaultTrainingRepository(auth, TestTeamRepository(), source)
    }

    @After fun tearDown() = runBlocking { client.close() }

    @Test fun sendsSelectedTeamAndUtcStartWithAuthenticatedRequest() = runBlocking {
        status = HttpStatusCode.Created
        response = ""
        source.save(session, training)

        val request = engine.requestHistory.single()
        assertEquals(HttpMethod.Post, request.method)
        assertEquals("/rest/v1/termini_treninga", request.url.encodedPath)
        assertEquals("Bearer ${session.accessToken}", request.headers[HttpHeaders.Authorization])
        val row = sentRow(0)
        assertEquals(setOf("id", "momcad_id", "pocetak"), row.keys)
        assertEquals(training.id, row["id"]!!.jsonPrimitive.content)
        assertEquals(ownTeam.id, row["momcad_id"]!!.jsonPrimitive.content)
        assertEquals(training.startsAt, Instant.parse(row["pocetak"]!!.jsonPrimitive.content))
    }

    @Test fun filtersSelectedTeamAndFutureDatesAndReadsOffsetTime() = runBlocking {
        response = """[{"id":"${training.id}","momcad_id":"${ownTeam.id}","pocetak":"2030-07-12T18:30:00+02:00"}]"""
        val before = Instant.now()
        assertEquals(listOf(training), source.getByTeam(session, ownTeam.id))

        val request = engine.requestHistory.single()
        assertEquals(HttpMethod.Get, request.method)
        assertEquals("eq.${ownTeam.id}", request.url.parameters["momcad_id"])
        assertTrue(request.url.parameters["order"]!!.startsWith("pocetak.asc"))
        val filter = request.url.parameters["pocetak"]!!
        assertTrue(filter.startsWith("gte."))
        val cutoff = Instant.parse(filter.removePrefix("gte."))
        assertFalse(cutoff.isBefore(before))
        assertFalse(cutoff.isAfter(Instant.now()))
    }

    @Test fun attendanceHistoryOmitsTheFutureCutoffButKeepsTheTeamFilter() = runBlocking {
        response = """[{"id":"${training.id}","momcad_id":"${ownTeam.id}","pocetak":"2020-07-12T16:30:00Z"}]"""
        val result = source.getByTeam(session, ownTeam.id, includePast = true)
        assertEquals(Instant.parse("2020-07-12T16:30:00Z"), result.single().startsAt)
        val request = engine.requestHistory.single()
        assertEquals("eq.${ownTeam.id}", request.url.parameters["momcad_id"])
        assertNull(request.url.parameters["pocetak"])
    }

    @Test fun mapsApiErrorsToSessionAccessAndAvailabilityErrors() = runBlocking {
        val cases = listOf(
            HttpStatusCode.Unauthorized to TrainingError.SESSION_REQUIRED,
            HttpStatusCode.Forbidden to TrainingError.ACCESS_DENIED,
            HttpStatusCode.NotFound to TrainingError.DATA_UNAVAILABLE,
            HttpStatusCode.InternalServerError to TrainingError.DATA_UNAVAILABLE
        )
        response = """{"message":"Simulirana API pogreska","code":"42501","details":null,"hint":null}"""
        for ((httpStatus, expected) in cases) {
            status = httpStatus
            assertEquals(expected, failure { source.getByTeam(session, ownTeam.id) })
        }
    }

    @Test fun additionalNullableNameAndPlanDoNotBreakScheduleReading() = runBlocking {
        response = """[{"id":"${training.id}","momcad_id":"${ownTeam.id}","pocetak":"2030-07-12T16:30:00Z","naziv":null,"plan_id":null}]"""

        assertEquals(listOf(training), source.getByTeam(session, ownTeam.id))
        assertEquals("id,momcad_id,pocetak", engine.requestHistory.single().url.parameters["select"])
    }

    @Test fun failedSaveCanBeRetriedWithTheSameTeamAndTime() = runBlocking {
        val start = LocalDateTime.now().plusDays(1).withSecond(0).withNano(0)
        status = HttpStatusCode.InternalServerError
        response = """{"message":"Spremanje nije uspjelo"}"""
        assertEquals(TrainingError.DATA_UNAVAILABLE, failure { repository.createTraining(ownTeam.id, start) })

        status = HttpStatusCode.Created
        response = ""
        val saved = repository.createTraining(ownTeam.id, start)
        assertEquals(2, engine.requestHistory.size)
        assertEquals(sentRow(0)["momcad_id"], sentRow(1)["momcad_id"])
        assertEquals(sentRow(0)["pocetak"], sentRow(1)["pocetak"])
        assertEquals(saved.id, sentRow(1)["id"]!!.jsonPrimitive.content)
    }

    @Test fun networkFailureDoesNotReturnSuccessOrAnEmptySchedule() = runBlocking {
        offline = true
        assertEquals(TrainingError.DATA_UNAVAILABLE, failure {
            repository.createTraining(ownTeam.id, LocalDateTime.now().plusDays(1))
        })
        assertEquals(TrainingError.DATA_UNAVAILABLE, failure { repository.getTrainings(ownTeam.id) })
    }

    @Test fun missingOrDifferentSupabaseUserIsRejectedBeforeHttp() = runBlocking {
        client.auth.clearSession()
        assertEquals(TrainingError.SESSION_REQUIRED, failure { source.getByTeam(session, ownTeam.id) })
        signInAs("other-coach")
        assertEquals(TrainingError.SESSION_REQUIRED, failure { source.save(session, training) })
        assertTrue(engine.requestHistory.isEmpty())
    }

    @Test fun invalidApiTimeIsReportedInsteadOfAnEmptySchedule() = runBlocking {
        response = """[{"id":"${training.id}","momcad_id":"${ownTeam.id}","pocetak":"invalid-time"}]"""
        assertEquals(TrainingError.DATA_UNAVAILABLE, failure { repository.getTrainings(ownTeam.id) })
    }

    private suspend fun signInAs(userId: String) {
        client.auth.importSession(UserSession(
            accessToken = session.accessToken, refreshToken = "test-refresh", expiresIn = 3600,
            tokenType = "bearer", user = UserInfo(aud = "authenticated", id = userId)
        ))
    }

    private suspend fun sentRow(index: Int): JsonObject {
        val body = Json.parseToJsonElement(engine.requestHistory[index].body.toByteArray().decodeToString())
        return if (body is JsonArray) body.single().jsonObject else body.jsonObject
    }

    private suspend fun failure(action: suspend () -> Any?): TrainingError {
        try {
            action()
            throw AssertionError("Ocekivana je pogreska rasporeda")
        } catch (e: TrainingException) {
            return e.error
        }
    }
}
