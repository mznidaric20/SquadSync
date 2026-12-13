package hr.foi.squadsync.plans

import hr.foi.squadsync.data.remote.SupabaseTrainingAssignmentDataSource
import hr.foi.squadsync.data.remote.SupabaseTrainingPlanRepository
import hr.foi.squadsync.data.trainings.DefaultTrainingAssignmentRepository
import hr.foi.squadsync.domain.auth.SessionState
import hr.foi.squadsync.domain.plans.PlanExercise
import hr.foi.squadsync.domain.plans.SaveTrainingPlanRequest
import hr.foi.squadsync.domain.trainings.TrainingAssignment
import hr.foi.squadsync.teams.TestAuthRepository
import hr.foi.squadsync.teams.TestTeamRepository
import hr.foi.squadsync.teams.athlete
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
import io.ktor.http.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class TrainingPlanAssignmentApiTest {
    private val session = coachSession.copy(expiresAtEpochMillis = Long.MAX_VALUE)
    private val auth = TestAuthRepository()
    private val teams = TestTeamRepository()
    private lateinit var client: SupabaseClient
    private lateinit var engine: MockEngine
    private var savedPlan: JsonObject? = null
    private var assignment: JsonObject? = null

    @Before fun setUp() = runBlocking {
        auth.sessionState.value = SessionState.Authenticated(session)
        // Oba Supabase dijela koriste iste simulirane zapise, bez zajednicke baze.
        engine = MockEngine { request ->
            val response = when (request.method to request.url.encodedPath) {
                HttpMethod.Post to "/rest/v1/rpc/spremi_plan_treninga" -> {
                    savedPlan = Json.parseToJsonElement(request.body.toByteArray().decodeToString()).jsonObject
                    savedPlan!!["p_plan_id"].toString()
                }
                HttpMethod.Get to "/rest/v1/planovi_treninga" -> buildJsonArray {
                    savedPlan?.let { plan ->
                        add(buildJsonObject {
                            put("id", plan.getValue("p_plan_id"))
                            put("naziv", plan.getValue("p_naziv"))
                        })
                    }
                }.toString()
                HttpMethod.Post to "/rest/v1/rpc/dodijeli_trening" -> {
                    assignment = Json.parseToJsonElement(request.body.toByteArray().decodeToString()).jsonObject
                    ""
                }
                HttpMethod.Get to "/rest/v1/termini_treninga" -> buildJsonArray {
                    add(buildJsonObject { put("plan_id", assignment?.get("p_plan_id") ?: JsonNull) })
                }.toString()
                HttpMethod.Get to "/rest/v1/sudionici_treninga" -> buildJsonArray {
                    assignment?.get("p_sportas_ids")?.jsonArray?.forEach { id ->
                        add(buildJsonObject { put("sportas_id", id) })
                    }
                }.toString()
                else -> error("Neocekivan zahtjev: ${request.method} ${request.url.encodedPath}")
            }
            respond(response, if (response.isEmpty()) HttpStatusCode.NoContent else HttpStatusCode.OK,
                headersOf(HttpHeaders.ContentType, "application/json"))
        }
        client = createSupabaseClient("https://squadsync.example.test", "sb_publishable_test") {
            httpEngine = engine
            install(Auth) { minimalConfig() }
            install(Postgrest)
        }
        client.auth.awaitInitialization()
        client.auth.importSession(UserSession(
            accessToken = "test-access-token", refreshToken = "test-refresh", expiresIn = 3600,
            tokenType = "bearer", user = UserInfo(aud = "authenticated", id = session.user.id)
        ))
    }

    @After fun tearDown() = runBlocking { client.close() }

    @Test fun newlySavedPlanCanBeSelectedAssignedAndReadThroughFreshRepository() = runBlocking {
        val plans = SupabaseTrainingPlanRepository(client, auth)
        val assignments = assignmentRepository()
        val request = SaveTrainingPlanRequest(
            id = "30000000-0000-0000-0000-000000000193", name = "  Novi plan snage  ",
            exercises = listOf(PlanExercise("20000000-0000-0000-0000-000000000193", "Čučanj", 3, 10, 40.0))
        )
        val planId = plans.savePlan(request)
        val available = assignments.getAvailablePlans().single()
        assertEquals(planId, available.id)
        assertEquals("Novi plan snage", available.name)

        val selected = TrainingAssignment("training-193", ownTeam.id, available.id, listOf(athlete.id))
        assignments.assignTraining(selected)
        assertEquals(planId, assignment!!["p_plan_id"]!!.jsonPrimitive.content)
        assertEquals(selected.trainingId, assignment!!["p_termin_id"]!!.jsonPrimitive.content)
        assertEquals(ownTeam.id, assignment!!["p_momcad_id"]!!.jsonPrimitive.content)

        // Novi repozitorij mora procitati spremljenu dodjelu kroz API.
        val reopened = assignmentRepository()
        assertEquals(planId, reopened.getAssignedPlanId(selected.trainingId, ownTeam.id))
        assertEquals(listOf(athlete.id), reopened.getAssignedAthleteIds(selected.trainingId))
        assertEquals(3, savedPlan!!["p_vjezbe"]!!.jsonArray.single().jsonObject["serije"]!!.jsonPrimitive.int)

        val planReads = engine.requestHistory.filter { it.url.encodedPath == "/rest/v1/planovi_treninga" }
        assertTrue(planReads.isNotEmpty())
        planReads.forEach { assertEquals("eq.${session.user.id}", it.url.parameters["trener_id"]) }
        val trainingRead = engine.requestHistory.single { it.url.encodedPath == "/rest/v1/termini_treninga" }
        assertEquals("eq.${selected.trainingId}", trainingRead.url.parameters["id"])
        assertEquals("eq.${ownTeam.id}", trainingRead.url.parameters["momcad_id"])
    }

    private fun assignmentRepository() = DefaultTrainingAssignmentRepository(
        auth, teams, SupabaseTrainingAssignmentDataSource(client)
    )
}
