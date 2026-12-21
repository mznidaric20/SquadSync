package hr.foi.squadsync.schedule.list

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.foi.squadsync.schedule.core.ScheduleTraining
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant

@RunWith(AndroidJUnit4::class)
class ListScheduleViewTest {

    @get:Rule
    val compose = createComposeRule()

    private val first = ScheduleTraining("first", Instant.parse("2026-12-16T17:00:00Z"))
    private val second = ScheduleTraining("second", Instant.parse("2026-12-17T17:00:00Z"))

    @Test
    fun givenTrainings_whenShown_thenEveryTrainingHasCard() {
        compose.setContent {
            ListScheduleView().Content(trainings = listOf(first, second), onTrainingSelected = {})
        }

        compose.onNodeWithTag("scheduled_first").assertIsDisplayed()
        compose.onNodeWithTag("scheduled_second").assertIsDisplayed()
    }

    @Test
    fun givenTrainings_whenCardClicked_thenSameTrainingIsSelected() {
        var selected: ScheduleTraining? = null
        compose.setContent {
            ListScheduleView().Content(
                trainings = listOf(first, second),
                onTrainingSelected = { selected = it }
            )
        }

        compose.onNodeWithTag("scheduled_second").performClick()

        assertEquals(second, selected)
    }

    @Test
    fun givenTraining_whenShown_thenDateHeadingHasCroatianWeekday() {
        compose.setContent {
            ListScheduleView().Content(trainings = listOf(first), onTrainingSelected = {})
        }


        compose.onNodeWithText("srijeda, 16.12.2026.").assertIsDisplayed()
    }

    @Test
    fun givenNoTrainings_whenShown_thenEmptyMessageIsShown() {
        compose.setContent {
            ListScheduleView().Content(trainings = emptyList(), onTrainingSelected = {})
        }

        compose.onNodeWithTag("schedule_empty").assertTextEquals("Nema planiranih treninga.")
    }
}
