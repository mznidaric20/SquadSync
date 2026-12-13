package hr.foi.squadsync.plans

import hr.foi.squadsync.domain.plans.PlanExercise
import hr.foi.squadsync.domain.plans.SaveTrainingPlanRequest
import hr.foi.squadsync.domain.plans.TrainingPlanError
import hr.foi.squadsync.domain.validation.TrainingPlanValidator
import org.junit.Assert.*
import org.junit.Test

class TrainingPlanValidatorTest {
    private val exercise = PlanExercise("squat", "Čučanj", 3, 10, 40.0)
    private val request = SaveTrainingPlanRequest("plan", "Trening snage", listOf(exercise))

    @Test fun nameAndAtLeastOneExerciseAreRequired() {
        assertEquals(TrainingPlanError.NAME_REQUIRED, TrainingPlanValidator.validate(request.copy(name = "  ")))
        assertEquals(TrainingPlanError.EXERCISES_REQUIRED,
            TrainingPlanValidator.validate(request.copy(exercises = emptyList())))
    }

    @Test fun optionalParametersZeroWeightAndRepeatedExercisesAreAccepted() {
        assertNull(TrainingPlanValidator.validate(request.copy(exercises = listOf(
            exercise, exercise, PlanExercise("pushup", "Sklekovi", weightKg = 0.0)
        ))))
    }

    @Test fun invalidExerciseParametersAreRejected() {
        for (invalid in listOf(
            exercise.copy(id = ""), exercise.copy(sets = 0), exercise.copy(repetitions = -1),
            exercise.copy(weightKg = -1.0), exercise.copy(weightKg = Double.NaN),
            exercise.copy(weightKg = Double.POSITIVE_INFINITY)
        )) {
            assertEquals(TrainingPlanError.INVALID_PARAMETERS,
                TrainingPlanValidator.validate(request.copy(exercises = listOf(invalid))))
        }
    }
}
