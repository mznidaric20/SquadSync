package hr.foi.squadsync.trainings

import hr.foi.squadsync.domain.trainings.ExerciseResultValues
import hr.foi.squadsync.domain.trainings.TrainingResultValidationError
import hr.foi.squadsync.domain.validation.TrainingResultValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TrainingResultValidatorTest {

    @Test
    fun validResultIsAccepted() {
        val values = ExerciseResultValues(
            sets = 3,
            repetitions = 12,
            weightKg = 25.5,
            rpe = 7
        )

        assertNull(TrainingResultValidator.validate(values))
    }

    @Test
    fun optionalValuesAreAccepted() {
        assertNull(
            TrainingResultValidator.validate(ExerciseResultValues())
        )
    }

    @Test
    fun invalidSetsAreRejected() {
        for (sets in listOf(0, -1)) {
            assertEquals(
                TrainingResultValidationError.INVALID_SETS,
                TrainingResultValidator.validate(
                    ExerciseResultValues(sets = sets)
                )
            )
        }
    }

    @Test
    fun invalidRepetitionsAreRejected() {
        for (repetitions in listOf(0, -1)) {
            assertEquals(
                TrainingResultValidationError.INVALID_REPETITIONS,
                TrainingResultValidator.validate(
                    ExerciseResultValues(repetitions = repetitions)
                )
            )
        }
    }

    @Test
    fun invalidWeightIsRejected() {
        for (weight in listOf(
            -1.0,
            Double.NaN,
            Double.POSITIVE_INFINITY,
            Double.NEGATIVE_INFINITY
        )) {
            assertEquals(
                TrainingResultValidationError.INVALID_WEIGHT,
                TrainingResultValidator.validate(
                    ExerciseResultValues(weightKg = weight)
                )
            )
        }
    }

    @Test
    fun zeroWeightIsAccepted() {
        assertNull(
            TrainingResultValidator.validate(
                ExerciseResultValues(weightKg = 0.0)
            )
        )
    }

    @Test
    fun invalidRpeIsRejected() {
        for (rpe in listOf(-1, 0, 11)) {
            assertEquals(
                TrainingResultValidationError.INVALID_RPE,
                TrainingResultValidator.validate(
                    ExerciseResultValues(rpe = rpe)
                )
            )
        }
    }

    @Test
    fun rpeBoundaryValuesAreAccepted() {
        for (rpe in listOf(1, 10)) {
            assertNull(
                TrainingResultValidator.validate(
                    ExerciseResultValues(rpe = rpe)
                )
            )
        }
    }
}
