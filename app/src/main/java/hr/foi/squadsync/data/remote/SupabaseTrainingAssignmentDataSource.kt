package hr.foi.squadsync.data.remote

import hr.foi.squadsync.data.trainings.TrainingAssignmentDataSource
import hr.foi.squadsync.domain.auth.AuthSession
import hr.foi.squadsync.domain.trainings.TrainingAssignment
import hr.foi.squadsync.domain.trainings.TrainingAssignmentError
import hr.foi.squadsync.domain.trainings.TrainingAssignmentException
import hr.foi.squadsync.domain.trainings.TrainingPlan
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class SupabaseTrainingAssignmentDataSource(
    private val client: SupabaseClient
) : TrainingAssignmentDataSource {

    override suspend fun getPlans(
        session: AuthSession
    ): List<TrainingPlan> = withSession(session) {

        client.from("planovi_treninga")
            .select(
                columns = Columns.list("id", "naziv")
            ) {
                filter {
                    eq("trener_id", session.user.id)
                }
                order("naziv", Order.ASCENDING)
            }
            .decodeList<TrainingPlanRow>()
            .map {
                TrainingPlan(
                    id = it.id,
                    name = it.naziv
                )
            }
    }

    override suspend fun getAssignedAthleteIds(
        session: AuthSession,
        trainingId: String
    ): List<String> = withSession(session) {

        client.from("sudionici_treninga")
            .select(
                columns = Columns.list("sportas_id")
            ) {
                filter {
                    eq("termin_id", trainingId)
                }
            }
            .decodeList<TrainingParticipantRow>()
            .map { it.sportas_id }
    }

    override suspend fun getAssignedPlanId(
        session: AuthSession,
        trainingId: String,
        teamId: String
    ): String? = withSession(session) {

        val training = client.from("termini_treninga")
            .select(
                columns = Columns.list("plan_id")
            ) {
                filter {
                    eq("id", trainingId)
                    eq("momcad_id", teamId)
                }
            }
            .decodeList<AssignedTrainingPlanRow>()
            .singleOrNull()
            ?: throw TrainingAssignmentException(
                TrainingAssignmentError.ACCESS_DENIED
            )

        training.plan_id
    }

    override suspend fun assignTraining(
        session: AuthSession,
        assignment: TrainingAssignment
    ) {
        withSession(session) {

            client.postgrest.rpc(
                "dodijeli_trening",
                buildJsonObject {
                    put("p_termin_id", assignment.trainingId)
                    put("p_momcad_id", assignment.teamId)
                    put("p_plan_id", assignment.planId)

                    put(
                        "p_sportas_ids",
                        JsonArray(
                            assignment.athleteIds.map {
                                JsonPrimitive(it)
                            }
                        )
                    )
                }
            )
        }
    }

    private suspend fun <T> withSession(
        session: AuthSession,
        action: suspend () -> T
    ): T {
        try {
            client.auth.awaitInitialization()

            if (
                client.auth.currentUserOrNull()?.id !=
                session.user.id
            ) {
                throw TrainingAssignmentException(
                    TrainingAssignmentError.SESSION_REQUIRED
                )
            }

            return action()

        } catch (e: RestException) {
            val error = when (e.statusCode) {
                400 -> TrainingAssignmentError.INVALID_SELECTION
                401 -> TrainingAssignmentError.SESSION_REQUIRED
                403 -> TrainingAssignmentError.ACCESS_DENIED
                else -> TrainingAssignmentError.DATA_UNAVAILABLE
            }

            throw TrainingAssignmentException(error, e)
        }
    }
}

@Serializable
private data class TrainingPlanRow(
    val id: String,
    val naziv: String
)

@Serializable
private data class TrainingParticipantRow(
    val sportas_id: String
)

@Serializable
private data class AssignedTrainingPlanRow(
    val plan_id: String? = null
)