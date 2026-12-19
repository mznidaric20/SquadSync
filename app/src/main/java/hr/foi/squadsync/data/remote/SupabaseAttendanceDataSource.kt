package hr.foi.squadsync.data.remote

import hr.foi.squadsync.data.attendance.AttendanceDataSource
import hr.foi.squadsync.domain.attendance.*
import hr.foi.squadsync.domain.auth.AuthSession
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class SupabaseAttendanceDataSource(private val client: SupabaseClient) : AttendanceDataSource {
    override suspend fun getAttendance(session: AuthSession, teamId: String, trainingId: String): Map<String, AttendanceStatus> =
        withSession(session) {
            val training = client.from("termini_treninga").select(columns = Columns.raw(
                "id,momcad_id,sudionici_treninga(sportas_id,prisutan)"
            )) {
                filter {
                    eq("id", trainingId)
                    eq("momcad_id", teamId)
                }
            }.decodeList<AttendanceTrainingRow>().singleOrNull()
                ?: throw AttendanceException(AttendanceError.ACCESS_DENIED)
            if (training.id != trainingId || training.momcad_id != teamId) {
                throw AttendanceException(AttendanceError.ACCESS_DENIED)
            }
            val participants = training.sudionici_treninga
            if (participants.map { it.sportas_id }.distinct().size != participants.size) {
                throw AttendanceException(AttendanceError.DATA_UNAVAILABLE)
            }
            participants.mapNotNull { participant ->
                participant.prisutan?.let {
                    participant.sportas_id to if (it) AttendanceStatus.PRESENT else AttendanceStatus.ABSENT
                }
            }.toMap()
        }

    override suspend fun saveAttendance(session: AuthSession, request: SaveAttendanceRequest) {
        withSession(session) {
            client.postgrest.rpc("spremi_prisutnost", buildJsonObject {
                put("p_termin_id", request.trainingId)
                put("p_momcad_id", request.teamId)
                put("p_evidencija", JsonArray(request.marks.toSortedMap().map { (id, status) ->
                    buildJsonObject {
                        put("sportas_id", id)
                        put("prisutan", status == AttendanceStatus.PRESENT)
                    }
                }))
            })
        }
    }

    private suspend fun <T> withSession(session: AuthSession, action: suspend () -> T): T {
        try {
            client.auth.awaitInitialization()
            requireSameUser(session)
            return action().also { requireSameUser(session) }
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: AttendanceException) {
            throw exception
        } catch (exception: RestException) {
            throw AttendanceException(when (exception.statusCode) {
                400, 409 -> AttendanceError.INVALID_SELECTION
                401 -> AttendanceError.SESSION_REQUIRED
                403 -> AttendanceError.ACCESS_DENIED
                else -> AttendanceError.DATA_UNAVAILABLE
            }, exception)
        } catch (exception: Exception) {
            throw AttendanceException(AttendanceError.DATA_UNAVAILABLE, exception)
        }
    }

    private fun requireSameUser(session: AuthSession) {
        if (client.auth.currentUserOrNull()?.id != session.user.id) {
            throw AttendanceException(AttendanceError.SESSION_REQUIRED)
        }
    }
}

@Serializable
private data class AttendanceTrainingRow(
    val id: String,
    val momcad_id: String,
    val sudionici_treninga: List<AttendanceParticipantRow>
)

@Serializable
private data class AttendanceParticipantRow(val sportas_id: String, val prisutan: Boolean?)
