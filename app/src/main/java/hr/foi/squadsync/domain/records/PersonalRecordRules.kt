package hr.foi.squadsync.domain.records

enum class PersonalRecordType {
    WEIGHT,
    REPETITIONS
}

// Pravila za osobne rekorde (SCRUM-112):
// - prvi upisani rezultat vjezbe je rekord
// - kasnije je rekord samo strogo bolji rezultat, jednak nije novi rekord
// - ponavljanja se gledaju neovisno o kilazi
// - ako vrijednost nije upisana, ta vrsta rekorda se ne provjerava
object PersonalRecordRules {

    fun isWeightRecord(newWeightKg: Double?, bestWeightKg: Double?): Boolean {
        if (newWeightKg == null) {
            return false
        }
        if (bestWeightKg == null) {
            return true
        }
        return newWeightKg > bestWeightKg
    }

    fun isRepetitionsRecord(newRepetitions: Int?, bestRepetitions: Int?): Boolean {
        if (newRepetitions == null) {
            return false
        }
        if (bestRepetitions == null) {
            return true
        }
        return newRepetitions > bestRepetitions
    }
}
