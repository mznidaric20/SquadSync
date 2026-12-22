package hr.foi.squadsync.records

import hr.foi.squadsync.auth.MainDispatcherRule
import hr.foi.squadsync.domain.records.NewPersonalRecord
import hr.foi.squadsync.domain.records.PersonalRecord
import hr.foi.squadsync.domain.records.PersonalRecordError
import hr.foi.squadsync.domain.records.PersonalRecordException
import hr.foi.squadsync.domain.records.PersonalRecordRepository
import hr.foi.squadsync.domain.records.PersonalRecordType
import hr.foi.squadsync.domain.trainings.ExerciseResultValues
import hr.foi.squadsync.domain.trainings.TrainingExerciseResult
import hr.foi.squadsync.ui.records.PersonalRecordsViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class PersonalRecordsViewModelTest {

    @get:Rule
    val dispatcher = MainDispatcherRule()

    private val record = PersonalRecord(
        exerciseName = "Čučanj",
        type = PersonalRecordType.WEIGHT,
        values = ExerciseResultValues(repetitions = 12, weightKg = 115.0),
        achievedAt = Instant.parse("2026-12-22T16:55:00Z")
    )

    @Test
    fun givenSavedRecords_whenLoaded_thenRecordsAreShown() = runTest {
        val viewModel = PersonalRecordsViewModel(FakeRecordRepository(records = listOf(record)))

        viewModel.loadRecords()
        runCurrent()

        assertEquals(listOf(record), viewModel.uiState.value.records)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun givenUnavailableDatabase_whenLoaded_thenErrorIsShown() = runTest {
        val viewModel = PersonalRecordsViewModel(FakeRecordRepository(error = PersonalRecordError.DATA_UNAVAILABLE))

        viewModel.loadRecords()
        runCurrent()

        assertEquals(PersonalRecordError.DATA_UNAVAILABLE, viewModel.uiState.value.error)
    }

    private class FakeRecordRepository(
        private val records: List<PersonalRecord> = emptyList(),
        private val error: PersonalRecordError? = null
    ) : PersonalRecordRepository {
        override suspend fun saveNewRecords(savedResults: List<TrainingExerciseResult>): List<NewPersonalRecord> {
            return emptyList()
        }

        override suspend fun getPersonalRecords(): List<PersonalRecord> {
            if (error != null) {
                throw PersonalRecordException(error)
            }
            return records
        }
    }
}
