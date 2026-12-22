package hr.foi.squadsync.domain.records

import hr.foi.squadsync.domain.trainings.ExerciseResultValues
import hr.foi.squadsync.domain.trainings.TrainingExerciseResult
import java.time.Instant

// Osobni rekord za prikaz sportasu: vjezba, vrsta rekorda i rezultat kojim je postignut.
data class PersonalRecord(
    val exerciseName: String,
    val type: PersonalRecordType,
    val values: ExerciseResultValues,
    val achievedAt: Instant
)

interface PersonalRecordRepository {
    // Usporeduje upravo spremljene rezultate s prijasnjima, sprema nove rekorde i vraca ih.
    suspend fun saveNewRecords(savedResults: List<TrainingExerciseResult>): List<NewPersonalRecord>

    // Vraca sve osobne rekorde prijavljenog sportasa.
    suspend fun getPersonalRecords(): List<PersonalRecord>
}

enum class PersonalRecordError {
    SESSION_REQUIRED, DATA_UNAVAILABLE
}

class PersonalRecordException(val error: PersonalRecordError, cause: Throwable? = null) :
    Exception(error.name, cause)
