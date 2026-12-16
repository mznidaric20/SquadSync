package hr.foi.squadsync.data.remote

import hr.foi.squadsync.data.trainings.TrainingHistoryDataSource
import hr.foi.squadsync.domain.auth.AuthSession
import hr.foi.squadsync.domain.trainings.AssignedTrainingError
import hr.foi.squadsync.domain.trainings.AssignedTrainingException
import hr.foi.squadsync.domain.trainings.TrainingHistoryEntry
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
    override suspend fun getTrainingHistory(session: AuthSession): List<TrainingHistoryEntry> {
        client.auth.awaitInitialization()
        requireSameUser(session)
        val now = clock.instant()
        try {
            // The SCRUM-84 foreign key links each result to the slot and its plan.
            val rows = client.from("termini_treninga").select(
                columns = Columns.raw(
                    "id,naziv,pocetak,planovi_treninga(naziv)," +
                        "rezultati_vjezbi!rezultati_vjezbi_termin_plan_fkey!inner(sportas_id)"
                )
            ) {
                filter {
                    eq("rezultati_vjezbi.sportas_id", session.user.id)
                    lte("pocetak", now.toString())
                }
                order("pocetak", Order.DESCENDING)
                order("id", Order.ASCENDING)
            }.decodeList<HistoryRow>()
            requireSameUser(session)
            return rows.mapNotNull { row ->
                check(row.rezultati_vjezbi.isNotEmpty() &&
                    row.rezultati_vjezbi.all { it.sportas_id == session.user.id })
                val startsAt = Instant.parse(row.pocetak)
                if (startsAt > now) return@mapNotNull null
                TrainingHistoryEntry(
                    id = row.id,
                    name = row.naziv?.takeIf { it.isNotBlank() }
                        ?: row.planovi_treninga?.naziv?.takeIf { it.isNotBlank() }
                        ?: "Trening",
                    startsAt = startsAt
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
private data class HistoryPlanRow(val naziv: String)

@Serializable
private data class HistoryResultRow(val sportas_id: String)
