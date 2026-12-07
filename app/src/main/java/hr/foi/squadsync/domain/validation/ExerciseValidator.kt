package hr.foi.squadsync.domain.validation

import hr.foi.squadsync.domain.exercises.CreateExerciseRequest

object ExerciseValidator {

    fun validate(request: CreateExerciseRequest): String? {

        if (request.name.isBlank()) {
            return "Naziv vježbe je obavezan."
        }

        if (request.sets != null && request.sets <= 0) {
            return "Broj serija mora biti veći od 0."
        }

        if (request.repetitions != null && request.repetitions <= 0) {
            return "Broj ponavljanja mora biti veći od 0."
        }

        if (request.weightKg != null &&
            (!request.weightKg.isFinite() || request.weightKg < 0)
        ) {
            return "Opterećenje mora biti valjan nenegativan broj."
        }

        return null
    }
}