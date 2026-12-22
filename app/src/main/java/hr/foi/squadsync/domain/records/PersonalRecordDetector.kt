package hr.foi.squadsync.domain.records

import hr.foi.squadsync.domain.trainings.TrainingExerciseResult

// Jedan red za tablicu osobni_rekordi: koji rezultat je rekord i koje vrste.
data class NewPersonalRecord(
    val resultId: String,
    val type: PersonalRecordType
)

object PersonalRecordDetector {

    fun detect(
        newResults: List<TrainingExerciseResult>,
        previousResults: List<TrainingExerciseResult>
    ): List<NewPersonalRecord> {
        val records = mutableListOf<NewPersonalRecord>()

        for ((index, result) in newResults.withIndex()) {
            // Rezultati istog treninga ne broje se kao prijasnji, jer sportas moze ponovno spremiti isti trening.
            // Ista vjezba moze biti dvaput u planu, pa se gledaju i novi rezultati upisani prije ovoga.
            val earlierResults = previousResults.filter { it.trainingId != result.trainingId } +
                newResults.take(index)
            val sameExercise = earlierResults.filter { it.exerciseId == result.exerciseId }

            val bestWeightKg = sameExercise.mapNotNull { it.values.weightKg }.maxOrNull()
            val bestRepetitions = sameExercise.mapNotNull { it.values.repetitions }.maxOrNull()

            if (PersonalRecordRules.isWeightRecord(result.values.weightKg, bestWeightKg)) {
                records.add(NewPersonalRecord(result.id, PersonalRecordType.WEIGHT))
            }
            if (PersonalRecordRules.isRepetitionsRecord(result.values.repetitions, bestRepetitions)) {
                records.add(NewPersonalRecord(result.id, PersonalRecordType.REPETITIONS))
            }
        }
        return records
    }
}
