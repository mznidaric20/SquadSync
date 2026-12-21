package hr.foi.squadsync.data.remote

import hr.foi.squadsync.data.trainings.TrainingDataSource
import hr.foi.squadsync.domain.auth.AuthSession
import hr.foi.squadsync.domain.trainings.Training
import hr.foi.squadsync.domain.trainings.TrainingError
import hr.foi.squadsync.domain.trainings.TrainingException
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import java.time.Instant
import kotlinx.serialization.Serializable

class SupabaseTrainingDataSource(private val client: SupabaseClient) : TrainingDataSource {
    override suspend fun save(session: AuthSession, training: Training) {
        withSession(session) {
            client.from("termini_treninga").insert(
                TerminTreningaRow(training.id, training.teamId, training.startsAt.toString())
            )
        }
    }

    override suspend fun getByTeam(session: AuthSession, teamId: String, includePast: Boolean): List<Training> =
        withSession(session) {
            client.from("termini_treninga").select(
                columns = Columns.list("id", "momcad_id", "pocetak")
            ) {
                filter {
                    eq("momcad_id", teamId)
                    if (!includePast) gte("pocetak", Instant.now().toString())
                }
                order("pocetak", Order.ASCENDING)
            }.decodeList<TerminTreningaRow>().map { row ->
                Training(row.id, row.momcad_id, Instant.parse(row.pocetak))
            }
        }

    private suspend fun <T> withSession(session: AuthSession, action: suspend () -> T): T {
        try {
            client.auth.awaitInitialization()
            if (client.auth.currentUserOrNull()?.id != session.user.id) {
                throw TrainingException(TrainingError.SESSION_REQUIRED)
            }
            return action()
        } catch (e: RestException) {
            val error = when (e.statusCode) {
                401 -> TrainingError.SESSION_REQUIRED
                403 -> TrainingError.ACCESS_DENIED
                else -> TrainingError.DATA_UNAVAILABLE
            }
            throw TrainingException(error, e)
        }
    }
}

// Datum i vrijeme saljemo kao ISO zapis s vremenskom zonom.
@Serializable
private data class TerminTreningaRow(
    val id: String,
    val momcad_id: String,
    val pocetak: String
)
