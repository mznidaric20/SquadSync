package hr.foi.squadsync.trainings

import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import hr.foi.squadsync.domain.trainings.Training
import hr.foi.squadsync.schedule.core.ScheduleViewLoader
import hr.foi.squadsync.ui.theme.SquadSyncTheme
import hr.foi.squadsync.ui.trainings.TrainingScheduleScreen
import hr.foi.squadsync.ui.trainings.TrainingScheduleUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class ScheduleViewSelectionTest {
    @get:Rule val compose = createComposeRule()
    private val views = ScheduleViewLoader.load()
    private val today = LocalDate.now()
    private val otherDate = today.withDayOfMonth(if (today.dayOfMonth == 1) 2 else 1)
    private val todayTraining = training("today", today)
    private val otherTraining = training("other", otherDate)

    @Test
    fun selectedViewAndCalendarDateSurviveSavedStateRestore() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { ScheduleContent() }
        click("schedule_view_calendar")
        selectCalendarDate(otherDate)
        compose.onNodeWithTag("scheduled_other").assertExists()

        restoration.emulateSavedInstanceStateRestore()

        compose.onNodeWithTag("training_schedule").performScrollToNode(hasTestTag("schedule_view_calendar"))
        compose.onNodeWithTag("schedule_view_calendar").assertIsSelected()
        compose.onNodeWithTag("scheduled_other").assertExists()
        compose.onNodeWithTag("scheduled_today").assertDoesNotExist()
    }

    @Test
    fun allViewsReturnTheOriginalTrainingToTheScreenCallback() {
        val selected = mutableListOf<Training>()
        val attendance = mutableListOf<Training>()
        compose.setContent {
            ScheduleContent(onSelected = { selected.add(it) }, onAttendance = { attendance.add(it) })
        }

        views.forEach { view ->
            click("schedule_view_${view.id}")
            click("scheduled_today")
            click("assign_training_today")
            click("record_attendance_today")
        }

        compose.runOnIdle {
            assertEquals(views.size, selected.size)
            selected.forEach { assertSame(todayTraining, it) }
            assertEquals(views.size, attendance.size)
            attendance.forEach { assertSame(todayTraining, it) }
        }
    }

    @Composable
    private fun ScheduleContent(
        onSelected: (Training) -> Unit = {},
        onAttendance: ((Training) -> Unit)? = null
    ) {
        SquadSyncTheme(darkTheme = false) {
            TrainingScheduleScreen(
                teamName = "Testna momčad",
                state = TrainingScheduleUiState(
                    trainings = listOf(todayTraining, otherTraining),
                    isLoading = false
                ),
                onReload = {},
                onCreateTraining = {},
                onBack = {},
                scheduleViews = views,
                onAssignTraining = onSelected,
                onRecordAttendance = onAttendance
            )
        }
    }

    private fun click(tag: String) {
        compose.onNodeWithTag("training_schedule").performScrollToNode(hasTestTag(tag))
        compose.onNodeWithTag(tag).performClick()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    private fun selectCalendarDate(date: LocalDate) {
        val locale = InstrumentationRegistry.getInstrumentation().targetContext.resources.configuration.locales[0]
        val millis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val description = DatePickerDefaults.dateFormatter().formatDate(millis, locale, true)!!
        compose.onNode(hasText(description, substring = true) and hasClickAction())
            .performScrollTo().performClick()
    }

    private fun training(id: String, date: LocalDate) =
        Training(id, "test-team", date.atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant())
}
