package hr.foi.squadsync.records

import hr.foi.squadsync.domain.records.PersonalRecordRules
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PersonalRecordRulesTest {

    @Test
    fun givenNoPreviousWeight_whenWeightIsEntered_thenItIsRecord() {
        assertTrue(PersonalRecordRules.isWeightRecord(80.0, null))
    }

    @Test
    fun givenPreviousBestWeight_whenNewWeightIsHigher_thenItIsRecord() {
        assertTrue(PersonalRecordRules.isWeightRecord(82.5, 80.0))
    }

    @Test
    fun givenPreviousBestWeight_whenNewWeightIsEqual_thenItIsNotRecord() {
        assertFalse(PersonalRecordRules.isWeightRecord(80.0, 80.0))
    }

    @Test
    fun givenPreviousBestWeight_whenNewWeightIsLower_thenItIsNotRecord() {
        assertFalse(PersonalRecordRules.isWeightRecord(75.0, 80.0))
    }

    @Test
    fun givenNoNewWeight_whenChecked_thenItIsNotRecord() {
        assertFalse(PersonalRecordRules.isWeightRecord(null, null))
        assertFalse(PersonalRecordRules.isWeightRecord(null, 80.0))
    }

    @Test
    fun givenNoPreviousRepetitions_whenRepetitionsAreEntered_thenItIsRecord() {
        assertTrue(PersonalRecordRules.isRepetitionsRecord(10, null))
    }

    @Test
    fun givenPreviousBestRepetitions_whenNewRepetitionsAreHigher_thenItIsRecord() {
        assertTrue(PersonalRecordRules.isRepetitionsRecord(12, 10))
    }

    @Test
    fun givenPreviousBestRepetitions_whenNewRepetitionsAreEqual_thenItIsNotRecord() {
        assertFalse(PersonalRecordRules.isRepetitionsRecord(10, 10))
    }

    @Test
    fun givenPreviousBestRepetitions_whenNewRepetitionsAreLower_thenItIsNotRecord() {
        assertFalse(PersonalRecordRules.isRepetitionsRecord(8, 10))
    }

    @Test
    fun givenNoNewRepetitions_whenChecked_thenItIsNotRecord() {
        assertFalse(PersonalRecordRules.isRepetitionsRecord(null, null))
        assertFalse(PersonalRecordRules.isRepetitionsRecord(null, 10))
    }
}
