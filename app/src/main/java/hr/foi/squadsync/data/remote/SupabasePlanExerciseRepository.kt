package hr.foi.squadsync.data.remote

import hr.foi.squadsync.domain.auth.AuthRepository
import hr.foi.squadsync.domain.auth.SessionState
import hr.foi.squadsync.domain.auth.UserRole
import hr.foi.squadsync.domain.plans.PlanExercise
import hr.foi.squadsync.domain.plans.PlanExerciseError
import hr.foi.squadsync.domain.plans.PlanExerciseException
import hr.foi.squadsync.domain.plans.PlanExerciseRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable

// Ovdje samo citamo vjezbe za odabir. Pohrana plana dolazi u zasebnom podzadatku.
class SupabasePlanExerciseRepository(
    private val client: SupabaseClient,
    private val authRepository: AuthRepository
) : PlanExerciseRepository {
    override suspend fun getExercises(): List<PlanExercise> {
        try {
            val coachId = currentCoachId()
            client.auth.awaitInitialization()
            if (client.auth.currentUserOrNull()?.id != coachId) {
                throw PlanExerciseException(PlanExerciseError.SESSION_REQUIRED)
            }
            val rows = client.from("vjezbe").select(
                columns = Columns.list("id", "naziv", "serije", "ponavljanja", "opterecenje_kg")
            ) {
                filter { eq("trener_id", coachId) }
                order("naziv", Order.ASCENDING)
            }.decodeList<PlanExerciseRow>()

            // Korisnik se mogao odjaviti dok je zahtjev bio u tijeku.
            if (currentCoachId() != coachId || client.auth.currentUserOrNull()?.id != coachId) {
                throw PlanExerciseException(PlanExerciseError.SESSION_REQUIRED)
            }
            return rows.map { PlanExercise(it.id, it.naziv, it.serije, it.ponavljanja, it.opterecenje_kg) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: PlanExerciseException) {
            throw e
        } catch (e: RestException) {
            val error = when (e.statusCode) {
                401 -> PlanExerciseError.SESSION_REQUIRED
                403 -> PlanExerciseError.ACCESS_DENIED
                else -> PlanExerciseError.DATA_UNAVAILABLE
            }
            throw PlanExerciseException(error, e)
        } catch (e: Exception) {
            throw PlanExerciseException(PlanExerciseError.DATA_UNAVAILABLE, e)
        }
    }

    private fun currentCoachId(): String {
        val user = (authRepository.sessionState.value as? SessionState.Authenticated)?.session?.user
            ?: throw PlanExerciseException(PlanExerciseError.SESSION_REQUIRED)
        if (user.role != UserRole.COACH) {
            throw PlanExerciseException(PlanExerciseError.ACCESS_DENIED)
        }
        return user.id
    }
}

@Serializable
private data class PlanExerciseRow(
    val id: String,
    val naziv: String,
    val serije: Int? = null,
    val ponavljanja: Int? = null,
    val opterecenje_kg: Double? = null
)
