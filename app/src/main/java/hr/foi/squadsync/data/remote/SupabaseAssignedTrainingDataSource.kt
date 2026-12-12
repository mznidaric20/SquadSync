package hr.foi.squadsync.data.remote

import hr.foi.squadsync.data.trainings.AssignedTrainingDataSource
import hr.foi.squadsync.domain.auth.AuthSession
import hr.foi.squadsync.domain.trainings.AssignedTraining
import hr.foi.squadsync.domain.trainings.AssignedTrainingError
import hr.foi.squadsync.domain.trainings.AssignedTrainingException
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.Serializable
import java.time.Instant
import hr.foi.squadsync.domain.plans.PlanExercise
import hr.foi.squadsync.domain.trainings.AssignedTrainingExercise

class SupabaseAssignedTrainingDataSource(
    private val client: SupabaseClient
) : AssignedTrainingDataSource {

    override suspend fun getAssignedTrainings(
        session: AuthSession
    ): List<AssignedTraining> {

        try {
            client.auth.awaitInitialization()

            if (
                client.auth.currentUserOrNull()?.id !=
                session.user.id
            ) {
                throw AssignedTrainingException(
                    AssignedTrainingError.SESSION_REQUIRED
                )
            }

            return client.from("termini_treninga")
                .select(
                    columns = Columns.raw(
                        "id,momcad_id,pocetak,naziv,plan_id," +
                                "planovi_treninga(naziv,stavke_plana(" +
                                "id,redni_broj,serije,ponavljanja,opterecenje_kg," +
                                "vjezbe(id,naziv)))," +
                                "sudionici_treninga!inner(sportas_id)"
                    )
                ) {
                    filter {
                        eq(
                            "sudionici_treninga.sportas_id",
                            session.user.id
                        )
                    }

                    order("pocetak", Order.ASCENDING)
                }
                .decodeList<AssignedTrainingRow>()
                .map { row ->
                    AssignedTraining(
                        id = row.id,
                        name = row.naziv
                            ?.takeIf { it.isNotBlank() }
                            ?: row.planovi_treninga?.naziv
                                ?.takeIf { it.isNotBlank() }
                            ?: "Trening",
                        teamId = row.momcad_id,
                        planId = row.plan_id,
                        startsAt = Instant.parse(row.pocetak),
                        exercises = row.planovi_treninga
                            ?.stavke_plana
                            .orEmpty()
                            .sortedBy { it.redni_broj }
                            .map { item ->
                                val exercise = item.vjezbe
                                    ?: throw AssignedTrainingException(
                                        AssignedTrainingError.DATA_UNAVAILABLE
                                    )

                                AssignedTrainingExercise(
                                    planItemId = item.id,
                                    exercise = PlanExercise(
                                        id = exercise.id,
                                        name = exercise.naziv,
                                        sets = item.serije,
                                        repetitions = item.ponavljanja,
                                        weightKg = item.opterecenje_kg
                                    )
                                )
                            }
                    )
                }

        } catch (e: RestException) {
            val error = when (e.statusCode) {
                401 -> AssignedTrainingError.SESSION_REQUIRED
                403 -> AssignedTrainingError.ACCESS_DENIED
                else -> AssignedTrainingError.DATA_UNAVAILABLE
            }

            throw AssignedTrainingException(error, e)
        }
    }
}

@Serializable
private data class AssignedTrainingRow(
    val id: String,
    val momcad_id: String,
    val pocetak: String,
    val naziv: String? = null,
    val plan_id: String? = null,
    val planovi_treninga: AthleteTrainingPlanRow? = null,
    val sudionici_treninga: List<AssignedTrainingParticipantRow> =
        emptyList()
)

@Serializable
private data class AthleteTrainingPlanRow(
    val naziv: String,
    val stavke_plana: List<AthletePlanItemRow> = emptyList()
)

@Serializable
private data class AthletePlanItemRow(
    val id: String,
    val redni_broj: Int,
    val serije: Int? = null,
    val ponavljanja: Int? = null,
    val opterecenje_kg: Double? = null,
    val vjezbe: AthletePlanExerciseRow? = null
)

@Serializable
private data class AthletePlanExerciseRow(
    val id: String,
    val naziv: String
)

@Serializable
private data class AssignedTrainingParticipantRow(
    val sportas_id: String
)
