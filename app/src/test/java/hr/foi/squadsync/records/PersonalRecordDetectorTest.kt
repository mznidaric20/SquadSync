package hr.foi.squadsync.records

import hr.foi.squadsync.domain.records.NewPersonalRecord
import hr.foi.squadsync.domain.records.PersonalRecordDetector
import hr.foi.squadsync.domain.records.PersonalRecordType
import hr.foi.squadsync.domain.trainings.ExerciseResultValues
import hr.foi.squadsync.domain.trainings.TrainingExerciseResult
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class PersonalRecordDetectorTest {

    @Test
    fun givenNoPreviousResults_whenResultIsSaved_thenBothRecordsAreDetected() {
        val squat = result("r1", "training-1", "squat", weightKg = 80.0, repetitions = 10)

        val records = PersonalRecordDetector.detect(listOf(squat), emptyList())

        assertEquals(
            listOf(
                NewPersonalRecord("r1", PersonalRecordType.WEIGHT),
                NewPersonalRecord("r1", PersonalRecordType.REPETITIONS)
            ),
            records
        )
    }

    @Test
    fun givenPreviousResults_whenOnlyWeightIsHigher_thenOnlyWeightRecordIsDetected() {
        val previousSquat = result("r1", "training-1", "squat", weightKg = 80.0, repetitions = 10)
        val previousBench = result("r2", "training-1", "bench", weightKg = 100.0, repetitions = 5)
        val squat = result("r3", "training-2", "squat", weightKg = 85.0, repetitions = 8)

        val records = PersonalRecordDetector.detect(listOf(squat), listOf(previousSquat, previousBench))

        assertEquals(listOf(NewPersonalRecord("r3", PersonalRecordType.WEIGHT)), records)
    }

    @Test
    fun givenResultFromSameTraining_whenTrainingIsSavedAgain_thenItIsNotComparedWithItself() {
        val saved = result("r1", "training-1", "squat", weightKg = 80.0, repetitions = 10)

        val records = PersonalRecordDetector.detect(listOf(saved), listOf(saved))

        assertEquals(2, records.size)
    }

    private fun result(
        id: String,
        trainingId: String,
        exerciseId: String,
        weightKg: Double?,
        repetitions: Int?
    ) = TrainingExerciseResult(
        id = id,
        participantId = "participant",
        trainingId = trainingId,
        athleteId = "athlete",
        planId = "plan",
        planItemId = "item-$id",
        exerciseId = exerciseId,
        values = ExerciseResultValues(repetitions = repetitions, weightKg = weightKg),
        createdAt = Instant.parse("2026-12-21T10:00:00Z")
    )
}
