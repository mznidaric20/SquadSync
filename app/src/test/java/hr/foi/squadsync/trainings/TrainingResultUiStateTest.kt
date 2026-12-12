package hr.foi.squadsync.trainings

import hr.foi.squadsync.domain.plans.PlanExercise
import hr.foi.squadsync.domain.trainings.TrainingResultValidationError
import hr.foi.squadsync.ui.trainings.ExerciseResultDraft
import hr.foi.squadsync.ui.trainings.TrainingResultUiState
import org.junit.Assert.*
import org.junit.Test

class TrainingResultUiStateTest {

    private val draft = ExerciseResultDraft(
        planItemId = "item-1",
        exercise = PlanExercise(
            id = "exercise-1",
            name = "Bench press"
        )
    )

    @Test
    fun emptyDraftCannotBeSaved() {
        val state = TrainingResultUiState(
            exercises = listOf(draft)
        )

        assertFalse(draft.hasInput)
        assertFalse(state.canSave)
        assertNull(draft.toValuesOrNull())
    }

    @Test
    fun validDraftCanBeSaved() {
        val validDraft = draft.copy(
            sets = "3",
            repetitions = "12",
            weightKg = "25.5",
            rpe = "7"
        )

        val state = TrainingResultUiState(
            exercises = listOf(validDraft)
        )

        assertTrue(state.canSave)
        assertNotNull(validDraft.toValuesOrNull())
    }

    @Test
    fun decimalCommaIsAccepted() {
        val values = draft.copy(
            weightKg = "25,5"
        ).toValuesOrNull()

        assertNotNull(values)
        assertEquals(25.5, values!!.weightKg!!, 0.001)
    }

    @Test
    fun decimalPointIsAccepted() {
        val values = draft.copy(
            weightKg = "25.5"
        ).toValuesOrNull()

        assertNotNull(values)
        assertEquals(25.5, values!!.weightKg!!, 0.001)
    }

    @Test
    fun invalidSetsAreRejected() {
        val invalid = draft.copy(sets = "0")

        assertEquals(
            TrainingResultValidationError.INVALID_SETS,
            invalid.validationError()
        )

        assertNull(invalid.toValuesOrNull())
    }

    @Test
    fun invalidRepetitionsAreRejected() {
        val invalid = draft.copy(repetitions = "-1")

        assertEquals(
            TrainingResultValidationError.INVALID_REPETITIONS,
            invalid.validationError()
        )
    }

    @Test
    fun invalidWeightIsRejected() {
        val invalid = draft.copy(weightKg = "-5")

        assertEquals(
            TrainingResultValidationError.INVALID_WEIGHT,
            invalid.validationError()
        )
    }

    @Test
    fun invalidRpeIsRejected() {
        val invalid = draft.copy(rpe = "11")

        assertEquals(
            TrainingResultValidationError.INVALID_RPE,
            invalid.validationError()
        )
    }

    @Test
    fun nonNumericInputIsRejected() {
        val invalid = draft.copy(sets = "abc")

        assertEquals(
            TrainingResultValidationError.INVALID_SETS,
            invalid.validationError()
        )
    }

    @Test
    fun invalidExercisePreventsSaving() {
        val state = TrainingResultUiState(
            exercises = listOf(
                draft.copy(sets = "3"),
                draft.copy(
                    planItemId = "item-2",
                    rpe = "11"
                )
            )
        )

        assertFalse(state.canSave)
    }

    @Test
    fun emptyExerciseDoesNotPreventSavingValidExercise() {
        val state = TrainingResultUiState(
            exercises = listOf(
                draft.copy(sets = "3"),
                draft.copy(planItemId = "item-2")
            )
        )

        assertTrue(state.canSave)
    }

    @Test
    fun emptyTrainingCannotBeSaved() {
        assertFalse(TrainingResultUiState().canSave)
    }
}
