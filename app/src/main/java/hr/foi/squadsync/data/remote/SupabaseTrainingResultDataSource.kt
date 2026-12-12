package hr.foi.squadsync.data.remote

import hr.foi.squadsync.data.trainings.TrainingResultDataSource
import hr.foi.squadsync.domain.auth.AuthSession
import hr.foi.squadsync.domain.trainings.ExerciseResultValues
import hr.foi.squadsync.domain.trainings.TrainingExerciseResult
import hr.foi.squadsync.domain.trainings.TrainingResultError
import hr.foi.squadsync.domain.trainings.TrainingResultException
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.Instant

class SupabaseTrainingResultDataSource(
    private val client: SupabaseClient
) : TrainingResultDataSource {
    override suspend fun getResults(
        session: AuthSession,
        trainingId: String
    ): List<TrainingExerciseResult> = withSession(session) {
        client.from("rezultati_vjezbi").select {
            filter {
                eq("termin_id", trainingId)
                eq("sportas_id", session.user.id)
            }
        }.decodeList<TrainingResultRow>().map(TrainingResultRow::toDomain)
    }

    override suspend fun saveResults(
        session: AuthSession,
        trainingId: String,
        resultsByPlanItemId: Map<String, ExerciseResultValues>
    ): List<TrainingExerciseResult> = withSession(session) {
        client.postgrest.rpc("spremi_rezultate_vjezbi", buildJsonObject {
            put("p_termin_id", trainingId)
            put("p_rezultati", JsonArray(resultsByPlanItemId.map { (planItemId, values) ->
                buildJsonObject {
                    put("stavka_plana_id", planItemId)
                    put("serije", values.sets?.let(::JsonPrimitive) ?: JsonNull)
                    put("ponavljanja", values.repetitions?.let(::JsonPrimitive) ?: JsonNull)
                    put("opterecenje_kg", values.weightKg?.let(::JsonPrimitive) ?: JsonNull)
                    put("rpe", values.rpe?.let(::JsonPrimitive) ?: JsonNull)
                }
            }))
        }).decodeList<TrainingResultRow>().map(TrainingResultRow::toDomain)
    }

    private suspend fun <T> withSession(session: AuthSession, action: suspend () -> T): T {
        client.auth.awaitInitialization()
        requireSameUser(session)
        try {
            val result = action()
            requireSameUser(session)
            return result
        } catch (e: RestException) {
            val error = when (e.statusCode) {
                400, 409 -> TrainingResultError.INVALID_PARAMETERS
                401 -> TrainingResultError.SESSION_REQUIRED
                403 -> TrainingResultError.ACCESS_DENIED
                else -> TrainingResultError.DATA_UNAVAILABLE
            }
            throw TrainingResultException(error, e)
        }
    }

    private fun requireSameUser(session: AuthSession) {
        if (client.auth.currentUserOrNull()?.id != session.user.id) {
            throw TrainingResultException(TrainingResultError.SESSION_REQUIRED)
        }
    }
}

@Serializable
private data class TrainingResultRow(
    val id: String,
    val sudionik_id: String,
    val termin_id: String,
    val sportas_id: String,
    val plan_id: String,
    val stavka_plana_id: String,
    val vjezba_id: String,
    val serije: Int? = null,
    val ponavljanja: Int? = null,
    val opterecenje_kg: Double? = null,
    val rpe: Int? = null,
    val created_at: String
) {
    fun toDomain() = TrainingExerciseResult(
        id = id,
        participantId = sudionik_id,
        trainingId = termin_id,
        athleteId = sportas_id,
        planId = plan_id,
        planItemId = stavka_plana_id,
        exerciseId = vjezba_id,
        values = ExerciseResultValues(serije, ponavljanja, opterecenje_kg, rpe),
        createdAt = Instant.parse(created_at)
    )
}
