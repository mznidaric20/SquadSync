package hr.foi.squadsync.records

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.foi.squadsync.domain.records.PersonalRecord
import hr.foi.squadsync.domain.records.PersonalRecordType
import hr.foi.squadsync.domain.trainings.ExerciseResultValues
import hr.foi.squadsync.ui.records.PersonalRecordsScreen
import hr.foi.squadsync.ui.records.PersonalRecordsUiState
import hr.foi.squadsync.ui.theme.SquadSyncTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant

@RunWith(AndroidJUnit4::class)
class PersonalRecordsScreenTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun givenRecords_whenScreenIsShown_thenEveryRecordHasCardWithValue() {
        val values = ExerciseResultValues(repetitions = 12, weightKg = 115.0)
        val achievedAt = Instant.parse("2026-12-22T12:00:00Z")
        val records = listOf(
            PersonalRecord("Čučanj", PersonalRecordType.WEIGHT, values, achievedAt),
            PersonalRecord("Čučanj", PersonalRecordType.REPETITIONS, values, achievedAt)
        )

        showScreen(PersonalRecordsUiState(records = records))

        assertEquals(2, compose.onAllNodesWithTag("personal_record").fetchSemanticsNodes().size)
        compose.onNodeWithText("Najveći teret: 115,0 kg").assertIsDisplayed()
        compose.onNodeWithText("Najviše ponavljanja: 12").assertIsDisplayed()
    }

    @Test
    fun givenNoRecords_whenScreenIsShown_thenEmptyMessageIsShown() {
        showScreen(PersonalRecordsUiState())

        compose.onNodeWithTag("personal_records_empty").assertIsDisplayed()
    }

    private fun showScreen(state: PersonalRecordsUiState) {
        compose.setContent {
            SquadSyncTheme(darkTheme = false) {
                PersonalRecordsScreen(state = state, onReload = {}, onBack = {})
            }
        }
    }
}
