package hr.foi.squadsync.domain.validation

import hr.foi.squadsync.domain.exercises.CreateExerciseRequest
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ExerciseValidatorTest {

    private val validRequest = CreateExerciseRequest(
        trainerId = "trainer-1",
        name = "Čučanj",
        sets = 3,
        repetitions = 12,
        weightKg = 25.5
    )

    @Test
    fun validExerciseIsAccepted() {
        assertNull(ExerciseValidator.validate(validRequest))
    }

    @Test
    fun emptyNameIsRejected() {
        assertNotNull(
            ExerciseValidator.validate(
                validRequest.copy(name = "")
            )
        )
    }

    @Test
    fun blankNameIsRejected() {
        assertNotNull(
            ExerciseValidator.validate(
                validRequest.copy(name = "   ")
            )
        )
    }

    @Test
    fun zeroSetsAreRejected() {
        assertNotNull(
            ExerciseValidator.validate(
                validRequest.copy(sets = 0)
            )
        )
    }

    @Test
    fun negativeSetsAreRejected() {
        assertNotNull(
            ExerciseValidator.validate(
                validRequest.copy(sets = -1)
            )
        )
    }

    @Test
    fun zeroRepetitionsAreRejected() {
        assertNotNull(
            ExerciseValidator.validate(
                validRequest.copy(repetitions = 0)
            )
        )
    }

    @Test
    fun negativeRepetitionsAreRejected() {
        assertNotNull(
            ExerciseValidator.validate(
                validRequest.copy(repetitions = -5)
            )
        )
    }

    @Test
    fun negativeWeightIsRejected() {
        assertNotNull(
            ExerciseValidator.validate(
                validRequest.copy(weightKg = -10.0)
            )
        )
    }

    @Test
    fun zeroWeightIsAccepted() {
        assertNull(
            ExerciseValidator.validate(
                validRequest.copy(weightKg = 0.0)
            )
        )
    }

    @Test
    fun optionalValuesCanBeOmitted() {
        assertNull(
            ExerciseValidator.validate(
                validRequest.copy(
                    sets = null,
                    repetitions = null,
                    weightKg = null
                )
            )
        )
    }

    @Test
    fun nanWeightIsRejected() {
        assertNotNull(
            ExerciseValidator.validate(
                validRequest.copy(weightKg = Double.NaN)
            )
        )
    }

    @Test
    fun infiniteWeightIsRejected() {
        assertNotNull(
            ExerciseValidator.validate(
                validRequest.copy(
                    weightKg = Double.POSITIVE_INFINITY
                )
            )
        )
    }
}