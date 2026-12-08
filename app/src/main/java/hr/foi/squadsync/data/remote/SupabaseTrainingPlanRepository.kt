package hr.foi.squadsync.data.remote

import hr.foi.squadsync.domain.auth.AuthRepository
import hr.foi.squadsync.domain.auth.SessionState
import hr.foi.squadsync.domain.auth.UserRole
import hr.foi.squadsync.domain.plans.SaveTrainingPlanRequest
import hr.foi.squadsync.domain.plans.PlanExercise
import hr.foi.squadsync.domain.plans.SavedTrainingPlan
import hr.foi.squadsync.domain.plans.TrainingPlanError
import hr.foi.squadsync.domain.plans.TrainingPlanException
import hr.foi.squadsync.domain.plans.TrainingPlanRepository
import hr.foi.squadsync.domain.validation.TrainingPlanValidator
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class SupabaseTrainingPlanRepository(
    private val client: SupabaseClient,
    private val authRepository: AuthRepository
) : TrainingPlanRepository {
    override suspend fun getPlans(): List<SavedTrainingPlan> = withCoach { coachId ->
        client.from("planovi_treninga").select(columns = Columns.raw(
            "id,naziv,stavke_plana(redni_broj,serije,ponavljanja,opterecenje_kg,vjezbe(id,naziv))"
        )) {
            filter { eq("trener_id", coachId) }
            order("naziv", Order.ASCENDING)
        }.decodeList<SavedTrainingPlanRow>().map { plan ->
            SavedTrainingPlan(plan.id, plan.naziv, plan.stavke_plana.sortedBy { it.redni_broj }.map { item ->
                val exercise = item.vjezbe ?: throw TrainingPlanException(TrainingPlanError.DATA_UNAVAILABLE)
                // Parametri dolaze iz stavke plana, a naziv iz povezane vjezbe.
                PlanExercise(exercise.id, exercise.naziv, item.serije, item.ponavljanja, item.opterecenje_kg)
            })
        }
    }

    override suspend fun savePlan(request: SaveTrainingPlanRequest): String {
        TrainingPlanValidator.validate(request)?.let { throw TrainingPlanException(it) }
        return withCoach {
            // Jedna funkcija u bazi sprema plan i sve stavke u istoj transakciji.
            val savedId = client.postgrest.rpc("spremi_plan_treninga", buildJsonObject {
                put("p_plan_id", request.id)
                put("p_naziv", request.name.trim())
                put("p_vjezbe", JsonArray(request.exercises.map { exercise ->
                    buildJsonObject {
                        put("vjezba_id", exercise.id)
                        put("serije", exercise.sets?.let(::JsonPrimitive) ?: JsonNull)
                        put("ponavljanja", exercise.repetitions?.let(::JsonPrimitive) ?: JsonNull)
                        put("opterecenje_kg", exercise.weightKg?.let(::JsonPrimitive) ?: JsonNull)
                    }
                }))
            }).decodeAs<String>()
            if (savedId != request.id) throw TrainingPlanException(TrainingPlanError.DATA_UNAVAILABLE)
            savedId
        }
    }

    private fun currentCoachId(): String {
        val session = (authRepository.sessionState.value as? SessionState.Authenticated)?.session
            ?: throw TrainingPlanException(TrainingPlanError.SESSION_REQUIRED)
        if (session.accessToken.isBlank() || session.isExpired(System.currentTimeMillis())) {
            throw TrainingPlanException(TrainingPlanError.SESSION_REQUIRED)
        }
        if (session.user.role != UserRole.COACH) throw TrainingPlanException(TrainingPlanError.ACCESS_DENIED)
        return session.user.id
    }

    private fun requireSameCoach(coachId: String) {
        if (currentCoachId() != coachId || client.auth.currentUserOrNull()?.id != coachId) {
            throw TrainingPlanException(TrainingPlanError.SESSION_REQUIRED)
        }
    }

    private suspend fun <T> withCoach(action: suspend (String) -> T): T {
        try {
            val coachId = currentCoachId()
            client.auth.awaitInitialization()
            requireSameCoach(coachId)
            val result = action(coachId)
            requireSameCoach(coachId)
            return result
        } catch (e: CancellationException) {
            throw e
        } catch (e: TrainingPlanException) {
            throw e
        } catch (e: RestException) {
            val error = when (e.statusCode) {
                400, 409 -> TrainingPlanError.INVALID_PARAMETERS
                401 -> TrainingPlanError.SESSION_REQUIRED
                403 -> TrainingPlanError.ACCESS_DENIED
                else -> TrainingPlanError.DATA_UNAVAILABLE
            }
            throw TrainingPlanException(error, e)
        } catch (e: Exception) {
            throw TrainingPlanException(TrainingPlanError.DATA_UNAVAILABLE, e)
        }
    }
}

@Serializable
private data class SavedTrainingPlanRow(
    val id: String,
    val naziv: String,
    val stavke_plana: List<SavedPlanItemRow>
)

@Serializable
private data class SavedPlanItemRow(
    val redni_broj: Int,
    val serije: Int? = null,
    val ponavljanja: Int? = null,
    val opterecenje_kg: Double? = null,
    val vjezbe: SavedPlanExerciseRow? = null
)

@Serializable
private data class SavedPlanExerciseRow(val id: String, val naziv: String)
