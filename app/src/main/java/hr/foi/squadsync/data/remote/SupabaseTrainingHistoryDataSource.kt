package hr.foi.squadsync.data.remote

import hr.foi.squadsync.data.trainings.TrainingHistoryDataSource
import hr.foi.squadsync.domain.auth.AuthSession
import hr.foi.squadsync.domain.trainings.AssignedTrainingError
import hr.foi.squadsync.domain.trainings.AssignedTrainingException
import hr.foi.squadsync.domain.trainings.ExerciseResultValues
import hr.foi.squadsync.domain.trainings.TrainingHistoryEntry
import hr.foi.squadsync.domain.trainings.TrainingHistoryExercise
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.Serializable
import java.time.Clock
import java.time.Instant

class SupabaseTrainingHistoryDataSource(
    private val client: SupabaseClient,
    private val clock: Clock = Clock.systemUTC()
) : TrainingHistoryDataSource {
    override suspend fun getTrainingHistory(session: AuthSession): List<TrainingHistoryEntry> =
        fetchHistory(session).map { row ->
            TrainingHistoryEntry(
                id = row.id,
                name = row.naziv?.takeIf { it.isNotBlank() }
                    ?: row.planovi_treninga?.naziv?.takeIf { it.isNotBlank() }
                    ?: "Trening",
                startsAt = Instant.parse(row.pocetak)
            )
        }

    override suspend fun getHistoryExercises(
        session: AuthSession,
        trainingId: String
    ): List<TrainingHistoryExercise> {
        val row = fetchHistory(session, trainingId).single()
        check(row.id == trainingId)
        val items = checkNotNull(row.planovi_treninga).stavke_plana
        val results = row.rezultati_vjezbi.associateBy { checkNotNull(it.stavka_plana_id) }
        check(results.size == row.rezultati_vjezbi.size)
        val itemIds = items.mapTo(mutableSetOf()) { it.id }
        check(itemIds.size == items.size && itemIds.containsAll(results.keys))
        return items.sortedBy { it.redni_broj }.map { item ->
            TrainingHistoryExercise(
                planItemId = item.id,
                name = checkNotNull(item.vjezbe).naziv,
                result = results[item.id]?.let {
                    check(it.serije != null || it.ponavljanja != null || it.opterecenje_kg != null || it.rpe != null)
                    ExerciseResultValues(it.serije, it.ponavljanja, it.opterecenje_kg, it.rpe)
                }
            )
        }
    }

    private suspend fun fetchHistory(session: AuthSession, trainingId: String? = null): List<HistoryRow> {
        client.auth.awaitInitialization()
        requireSameUser(session)
        val now = clock.instant()
        try {
            // The SCRUM-84 foreign key links each result to the slot and its plan.
            val planFields = if (trainingId == null) "naziv"
                else "naziv,stavke_plana(id,redni_broj,vjezbe(naziv))"
            val resultFields = if (trainingId == null) "sportas_id"
                else "sportas_id,stavka_plana_id,serije,ponavljanja,opterecenje_kg,rpe"
            val rows = client.from("termini_treninga").select(
                columns = Columns.raw(
                    "id,naziv,pocetak,planovi_treninga($planFields)," +
                        "rezultati_vjezbi!rezultati_vjezbi_termin_plan_fkey!inner($resultFields)"
                )
            ) {
                filter {
                    if (trainingId != null) eq("id", trainingId)
                    eq("rezultati_vjezbi.sportas_id", session.user.id)
                    lte("pocetak", now.toString())
                }
                order("pocetak", Order.DESCENDING)
                order("id", Order.ASCENDING)
            }.decodeList<HistoryRow>()
            requireSameUser(session)
            return rows.filter { row ->
                check(row.rezultati_vjezbi.isNotEmpty() &&
                    row.rezultati_vjezbi.all { it.sportas_id == session.user.id })
                Instant.parse(row.pocetak) <= now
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

    private fun requireSameUser(session: AuthSession) {
        if (client.auth.currentUserOrNull()?.id != session.user.id) {
            throw AssignedTrainingException(AssignedTrainingError.SESSION_REQUIRED)
        }
    }
}

@Serializable
private data class HistoryRow(
    val id: String,
    val naziv: String? = null,
    val pocetak: String,
    val planovi_treninga: HistoryPlanRow? = null,
    val rezultati_vjezbi: List<HistoryResultRow>
)

@Serializable
private data class HistoryPlanRow(
    val naziv: String,
    val stavke_plana: List<HistoryPlanItemRow> = emptyList()
)

@Serializable
private data class HistoryPlanItemRow(val id: String, val redni_broj: Int, val vjezbe: HistoryExerciseRow?)

@Serializable
private data class HistoryExerciseRow(val naziv: String)

@Serializable
private data class HistoryResultRow(
    val sportas_id: String,
    val stavka_plana_id: String? = null,
    val serije: Int? = null,
    val ponavljanja: Int? = null,
    val opterecenje_kg: Double? = null,
    val rpe: Int? = null
)
