package hr.foi.squadsync.data.remote

import hr.foi.squadsync.domain.records.NewPersonalRecord
import hr.foi.squadsync.domain.records.PersonalRecord
import hr.foi.squadsync.domain.records.PersonalRecordDetector
import hr.foi.squadsync.domain.records.PersonalRecordError
import hr.foi.squadsync.domain.records.PersonalRecordException
import hr.foi.squadsync.domain.records.PersonalRecordRepository
import hr.foi.squadsync.domain.records.PersonalRecordType
import hr.foi.squadsync.domain.trainings.ExerciseResultValues
import hr.foi.squadsync.domain.trainings.TrainingExerciseResult
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import kotlinx.coroutines.CancellationException
import java.time.Instant

class SupabasePersonalRecordRepository(private val client: SupabaseClient) : PersonalRecordRepository {

    override suspend fun saveNewRecords(savedResults: List<TrainingExerciseResult>): List<NewPersonalRecord> {
        if (savedResults.isEmpty()) {
            return emptyList()
        }
        val userId = currentUserId()
        try {
            val previousResults = client.from("rezultati_vjezbi").select {
                filter {
                    eq("sportas_id", userId)
                    isIn("vjezba_id", savedResults.map { it.exerciseId })
                }
            }.decodeList<PrijasnjiRezultatRow>().map { toResult(it) }

            val newRecords = PersonalRecordDetector.detect(savedResults, previousResults)

            // Ako sportas ponovno sprema isti trening, stari rekordi tih rezultata se brisu i upisuju iznova.
            // Brise se tek nakon izracuna, da greska pri citanju ne obrise rekorde bez potrebe.
            client.from("osobni_rekordi").delete {
                filter { isIn("rezultat_id", savedResults.map { it.id }) }
            }
            if (newRecords.isNotEmpty()) {
                client.from("osobni_rekordi").insert(
                    newRecords.map { NoviRekordRow(rezultat_id = it.resultId, vrsta = toDatabaseType(it.type)) }
                )
            }
            return newRecords
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            throw PersonalRecordException(PersonalRecordError.DATA_UNAVAILABLE, exception)
        }
    }

    override suspend fun getPersonalRecords(): List<PersonalRecord> {
        val userId = currentUserId()
        try {
            val rows = client.from("osobni_rekordi").select(
                columns = Columns.raw(
                    "vrsta,rezultati_vjezbi!inner(serije,ponavljanja,opterecenje_kg,rpe,created_at,vjezbe(naziv))"
                )
            ) {
                // Trener smije citati tude rekorde, zato trazimo samo rekorde prijavljenog sportasa.
                filter { eq("rezultati_vjezbi.sportas_id", userId) }
            }.decodeList<RekordRow>()

            val records = rows.map { row ->
                val result = row.rezultati_vjezbi
                PersonalRecord(
                    exerciseName = result.vjezbe.naziv,
                    type = toRecordType(row.vrsta),
                    values = ExerciseResultValues(result.serije, result.ponavljanja, result.opterecenje_kg, result.rpe),
                    achievedAt = Instant.parse(result.created_at)
                )
            }
            // Najnoviji rekordi prvi, da sportas odmah vidi zadnji napredak.
            return records.sortedByDescending { it.achievedAt }
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            throw PersonalRecordException(PersonalRecordError.DATA_UNAVAILABLE, exception)
        }
    }

    private fun toResult(row: PrijasnjiRezultatRow) = TrainingExerciseResult(
        id = row.id,
        participantId = row.sudionik_id,
        trainingId = row.termin_id,
        athleteId = row.sportas_id,
        planId = row.plan_id,
        planItemId = row.stavka_plana_id,
        exerciseId = row.vjezba_id,
        values = ExerciseResultValues(row.serije, row.ponavljanja, row.opterecenje_kg, row.rpe),
        createdAt = Instant.parse(row.created_at)
    )

    // Vrste rekorda u bazi su enum vrsta_rekorda: 'teret' i 'ponavljanja'.
    private fun toDatabaseType(type: PersonalRecordType): String {
        return when (type) {
            PersonalRecordType.WEIGHT -> "teret"
            PersonalRecordType.REPETITIONS -> "ponavljanja"
        }
    }

    private fun toRecordType(databaseType: String): PersonalRecordType {
        return when (databaseType) {
            "teret" -> PersonalRecordType.WEIGHT
            else -> PersonalRecordType.REPETITIONS
        }
    }

    private suspend fun currentUserId(): String {
        client.auth.awaitInitialization()
        val user = client.auth.currentUserOrNull()
            ?: throw PersonalRecordException(PersonalRecordError.SESSION_REQUIRED)
        return user.id
    }
}
