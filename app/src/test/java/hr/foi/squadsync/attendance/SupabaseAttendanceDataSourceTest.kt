package hr.foi.squadsync.attendance

import hr.foi.squadsync.data.remote.SupabaseAttendanceDataSource
import hr.foi.squadsync.domain.attendance.*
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

class SupabaseAttendanceDataSourceTest {
    private val session = coachSession.copy(expiresAtEpochMillis = Long.MAX_VALUE)
    private val teamId = "10000000-0000-0000-0000-000000000093"
    private val trainingId = "20000000-0000-0000-0000-000000000093"
    private var status = HttpStatusCode.OK
    private var response = """[{"id":"$trainingId","momcad_id":"$teamId","sudionici_treninga":[{"sportas_id":"ana","prisutan":true},{"sportas_id":"ivan","prisutan":false},{"sportas_id":"luka","prisutan":null}]}]"""
    private var offline = false
    private lateinit var client: SupabaseClient
    private lateinit var engine: MockEngine
    private lateinit var source: SupabaseAttendanceDataSource
    private val request = SaveAttendanceRequest(teamId, trainingId,
        mapOf("ivan" to AttendanceStatus.ABSENT, "ana" to AttendanceStatus.PRESENT))

    @Before fun setUp() = runBlocking {
        engine = MockEngine {
            if (offline) throw IOException("Offline")
            respond(response, status, headersOf(HttpHeaders.ContentType, "application/json"))
        }
        client = createSupabaseClient("https://squadsync.example.test", "sb_publishable_test") {
            httpEngine = engine
            install(Auth) { minimalConfig() }
            install(Postgrest)
        }
        client.auth.awaitInitialization()
        signInAs(session.user.id)
        source = SupabaseAttendanceDataSource(client)
    }
    @After fun tearDown() = runBlocking { client.close() }

    @Test fun readsOnlyTheRequestedTrainingAndKeepsNullPresenceUnmarked() = runBlocking {
        assertEquals(mapOf("ana" to AttendanceStatus.PRESENT, "ivan" to AttendanceStatus.ABSENT),
            source.getAttendance(session, teamId, trainingId))
        val sent = engine.requestHistory.single()
        assertEquals(HttpMethod.Get, sent.method)
        assertEquals("eq.$trainingId", sent.url.parameters["id"])
        assertEquals("eq.$teamId", sent.url.parameters["momcad_id"])
        assertEquals("id,momcad_id,sudionici_treninga(sportas_id,prisutan)", sent.url.parameters["select"])
    }

    @Test fun savesAllMarksInOneAuthenticatedRpcWithoutSendingNotesOrDuration() = runBlocking {
        response = ""
        status = HttpStatusCode.NoContent
        source.saveAttendance(session, request)
        val sent = engine.requestHistory.single()
        assertEquals(HttpMethod.Post, sent.method)
        assertEquals("/rest/v1/rpc/spremi_prisutnost", sent.url.encodedPath)
        assertEquals("Bearer ${session.accessToken}", sent.headers[HttpHeaders.Authorization])
        val body = Json.parseToJsonElement(sent.body.toByteArray().decodeToString()).jsonObject
        assertEquals(setOf("p_termin_id", "p_momcad_id", "p_evidencija"), body.keys)
        assertEquals(trainingId, body.getValue("p_termin_id").jsonPrimitive.content)
        assertEquals(teamId, body.getValue("p_momcad_id").jsonPrimitive.content)
        val marks = body.getValue("p_evidencija").jsonArray.map { it.jsonObject }
        assertEquals(listOf("ana", "ivan"), marks.map { it.getValue("sportas_id").jsonPrimitive.content })
        assertEquals(listOf(true, false), marks.map { it.getValue("prisutan").jsonPrimitive.boolean })
        marks.forEach { assertEquals(setOf("sportas_id", "prisutan"), it.keys) }
    }

    @Test fun savedAttendanceCanBeReadUsingAFreshDataSource() = runBlocking {
        response = ""
        status = HttpStatusCode.NoContent
        source.saveAttendance(session, request)
        val body = Json.parseToJsonElement(engine.requestHistory.single().body.toByteArray().decodeToString()).jsonObject
        response = """[{"id":"$trainingId","momcad_id":"$teamId","sudionici_treninga":${body.getValue("p_evidencija")}}]"""
        status = HttpStatusCode.OK
        assertEquals(request.marks, SupabaseAttendanceDataSource(client).getAttendance(session, teamId, trainingId))
    }

    @Test fun apiFailuresIncludeMissingMigrationWithoutReturningFalseSuccess() = runBlocking {
        response = """{"message":"Test failure","code":"test","details":null,"hint":null}"""
        for ((httpStatus, error) in listOf(
            HttpStatusCode.BadRequest to AttendanceError.INVALID_SELECTION,
            HttpStatusCode.Conflict to AttendanceError.INVALID_SELECTION,
            HttpStatusCode.Unauthorized to AttendanceError.SESSION_REQUIRED,
            HttpStatusCode.Forbidden to AttendanceError.ACCESS_DENIED,
            HttpStatusCode.NotFound to AttendanceError.DATA_UNAVAILABLE,
            HttpStatusCode.InternalServerError to AttendanceError.DATA_UNAVAILABLE
        )) {
            status = httpStatus
            assertEquals(error, failure { source.saveAttendance(session, request) })
        }
    }

    @Test fun missingOrDifferentSupabaseUserNeverSendsARequest() = runBlocking {
        client.auth.clearSession()
        assertEquals(AttendanceError.SESSION_REQUIRED, failure { source.getAttendance(session, teamId, trainingId) })
        signInAs("other-coach")
        assertEquals(AttendanceError.SESSION_REQUIRED, failure { source.saveAttendance(session, request) })
        assertTrue(engine.requestHistory.isEmpty())
    }

    @Test fun transportFailuresKeepReadAndSaveUnavailable() = runBlocking {
        offline = true
        assertEquals(AttendanceError.DATA_UNAVAILABLE, failure { source.getAttendance(session, teamId, trainingId) })
        assertEquals(AttendanceError.DATA_UNAVAILABLE, failure { source.saveAttendance(session, request) })
    }

    @Test fun inaccessibleTrainingAndMalformedPresenceAreNotAnEmptyRecord() = runBlocking {
        response = "[]"
        assertEquals(AttendanceError.ACCESS_DENIED, failure { source.getAttendance(session, teamId, trainingId) })
        response = """[{"id":"$trainingId","momcad_id":"$teamId","sudionici_treninga":[{"sportas_id":"ana","prisutan":"unknown"}]}]"""
        assertEquals(AttendanceError.DATA_UNAVAILABLE, failure { source.getAttendance(session, teamId, trainingId) })
    }

    private suspend fun signInAs(userId: String) {
        client.auth.importSession(UserSession(accessToken = session.accessToken, refreshToken = "test-refresh",
            expiresIn = 3600, tokenType = "bearer", user = UserInfo(aud = "authenticated", id = userId)))
    }
    private suspend fun failure(action: suspend () -> Any?): AttendanceError {
        try { action(); throw AssertionError("Expected attendance failure") }
        catch (exception: AttendanceException) { return exception.error }
    }
}
