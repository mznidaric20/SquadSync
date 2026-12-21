package hr.foi.squadsync.trainings

import android.graphics.Bitmap
import android.view.View
import android.widget.DatePicker
import android.widget.TimePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.UiController
import androidx.test.espresso.ViewAction
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import hr.foi.squadsync.data.local.LocalConsentRepository
import hr.foi.squadsync.schedule.core.ScheduleViewLoader
import hr.foi.squadsync.data.local.LocalTeamJoinRepository
import hr.foi.squadsync.domain.auth.SessionState
import hr.foi.squadsync.domain.trainings.Training
import hr.foi.squadsync.domain.trainings.TrainingError
import hr.foi.squadsync.domain.trainings.TrainingException
import hr.foi.squadsync.domain.trainings.TrainingRepository
import hr.foi.squadsync.teams.TeamStoryScenario
import hr.foi.squadsync.ui.auth.SquadSyncApp
import hr.foi.squadsync.ui.theme.SquadSyncTheme
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TrainingScheduleScreenTest {
    @get:Rule val compose = createComposeRule()
    private val scenario = TeamStoryScenario()
    private val repository = ScheduleScreenRepository()
    private val date = LocalDate.now().plusDays(1)
    private val first = training("first", scenario.first.id, date, 18)
    private val later = training("later", scenario.first.id, date.plusDays(1), 19)
    private val other = training("other", scenario.second.id, date, 20)

    @Test fun selectedTeamShowsItsScheduleAndSwitchingTeamsChangesTheList() {
        repository.trainings.addAll(listOf(later, other, first))
        showApp()
        openSchedule(scenario.first.id)
        waitFor("scheduled_first")
        compose.onNodeWithTag("schedule_team_name").assertTextEquals(scenario.first.name)
        compose.onNodeWithTag("scheduled_other").assertDoesNotExist()
        captureScreen()
        clickSchedule("schedule_back")

        waitFor("show_schedule_${scenario.second.id}")
        compose.onNodeWithTag("show_schedule_${scenario.second.id}").performScrollTo().performClick()
        waitFor("scheduled_other")
        compose.onNodeWithTag("schedule_team_name").assertTextEquals(scenario.second.name)
        compose.onNodeWithTag("scheduled_first").assertDoesNotExist()
        pressBack()
        waitFor("my_teams")
    }

    @Test fun listDateFilterShowsOneDayAndAllDatesRestoresTheList() {
        repository.trainings.addAll(listOf(first, later))
        showApp()
        openSchedule(scenario.first.id)
        waitFor("scheduled_first")
        clickSchedule("schedule_date")
        selectDate(date)
        compose.onNodeWithTag("scheduled_first").assertExists()
        compose.onNodeWithTag("scheduled_later").assertDoesNotExist()

        clickSchedule("schedule_date")
        selectDate(date.plusDays(5))
        compose.onNodeWithTag("schedule_empty")
            .assertTextEquals("Nema planiranih treninga.")
        clickSchedule("schedule_all_dates")
        compose.onNodeWithTag("training_schedule").performScrollToNode(hasTestTag("scheduled_later"))
        compose.onNodeWithTag("scheduled_later").assertIsDisplayed()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test fun switchingViewsKeepsTheirDatesAndDoesNotReloadTrainings() {
        val today = LocalDate.now()
        val calendarDate = today.withDayOfMonth(if (today.dayOfMonth == 1) 2 else 1)
        val todayTraining = training("today", scenario.first.id, today, 9)
        val calendarTraining = training("calendar_other", scenario.first.id, calendarDate, 9)
        repository.trainings.addAll(listOf(first, later, todayTraining, calendarTraining))
        showApp()
        openSchedule(scenario.first.id)
        waitFor("scheduled_first")
        compose.onNodeWithTag("schedule_view_list").assertIsSelected()
        clickSchedule("schedule_date")
        selectDate(date)
        compose.onNodeWithTag("scheduled_today").assertDoesNotExist()
        val loadsBeforeSwitch = repository.loads

        clickSchedule("schedule_view_calendar")
        compose.onNodeWithTag("schedule_view_calendar").assertIsSelected()
        compose.onNodeWithTag("schedule_calendar").assertExists()
        // Filtar popisa ne smije sakriti danasnji trening u kalendaru.
        compose.onNodeWithTag("scheduled_today").assertExists()

        val locale = InstrumentationRegistry.getInstrumentation().targetContext.resources.configuration.locales[0]
        val millis = calendarDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val description = DatePickerDefaults.dateFormatter().formatDate(millis, locale, true)!!
        compose.onNode(hasText(description, substring = true) and hasClickAction())
            .performScrollTo().performClick()
        compose.onNodeWithTag("scheduled_calendar_other").assertExists()
        compose.onNodeWithTag("scheduled_today").assertDoesNotExist()

        clickSchedule("schedule_view_list")
        compose.onNodeWithTag("schedule_view_list").assertIsSelected()
        compose.onNodeWithTag("scheduled_first").assertExists()
        compose.onNodeWithTag("scheduled_later").assertDoesNotExist()
        compose.onNodeWithTag("scheduled_today").assertDoesNotExist()
        compose.onNodeWithTag("schedule_all_dates").assertExists()

        clickSchedule("schedule_view_calendar")
        compose.onNodeWithTag("scheduled_calendar_other").assertExists()
        compose.onNodeWithTag("scheduled_today").assertDoesNotExist()

        clickSchedule("schedule_view_weekly")
        compose.onNodeWithTag("schedule_view_weekly").assertIsSelected()
        compose.onNodeWithTag("schedule_weekly").assertExists()
        compose.onNodeWithTag("scheduled_today").assertExists()

        clickSchedule("schedule_view_list")
        compose.onNodeWithTag("scheduled_first").assertExists()
        compose.onNodeWithTag("scheduled_later").assertDoesNotExist()
        compose.onNodeWithTag("scheduled_today").assertDoesNotExist()
        assertEquals(loadsBeforeSwitch, repository.loads)
    }

    @Test fun emptyScheduleShowsAnExplicitMessage() {
        showApp()
        openSchedule(scenario.first.id)
        waitFor("schedule_empty")
        compose.onNodeWithTag("schedule_empty")
            .assertTextEquals("Nema planiranih treninga.")
    }

    @Test fun unavailableStorageShowsErrorInsteadOfAnEmptySchedule() {
        showApp(null)
        openSchedule(scenario.first.id)
        waitFor("schedule_error")
        compose.onNodeWithTag("schedule_empty").assertDoesNotExist()
    }

    @Test fun failedLoadCanBeRetriedAndDeniedAccessBlocksCreation() {
        repository.error = TrainingError.DATA_UNAVAILABLE
        repository.trainings.add(first)
        showApp()
        openSchedule(scenario.first.id)
        waitFor("schedule_error")
        compose.runOnIdle { repository.error = null }
        clickSchedule("schedule_reload")
        waitFor("scheduled_first")

        compose.runOnIdle { repository.error = TrainingError.ACCESS_DENIED }
        clickSchedule("schedule_reload")
        waitFor("schedule_error")
        compose.onNodeWithTag("scheduled_first").assertDoesNotExist()
        compose.onNodeWithTag("schedule_create").assertIsNotEnabled()
    }

    @Test fun newTrainingReturnsToScheduleAndRefreshesItsList() {
        showApp()
        openSchedule(scenario.first.id)
        waitFor("schedule_empty")
        clickSchedule("schedule_create")
        waitFor("create_training_form")
        compose.onNodeWithTag("training_cancel").performScrollTo().performClick()
        waitFor("schedule_empty")
        clickSchedule("schedule_create")
        waitFor("create_training_form")

        compose.onNodeWithTag("training_date").performScrollTo().performClick()
        selectDate(date)
        compose.onNodeWithTag("training_time").performScrollTo().performClick()
        updatePicker(TimePicker::class.java) { (it as TimePicker).hour = 18; it.minute = 30 }
        compose.onNodeWithTag("training_save").performScrollTo().performClick()
        waitFor("scheduled_new")

        assertEquals(scenario.first.id, repository.trainings.single().teamId)
        assertEquals(1, repository.creates)
    }

    @Test fun signingOutDuringLoadingDoesNotRevealThePendingSchedule() {
        repository.gate = CompletableDeferred()
        repository.trainings.add(first)
        showApp()
        openSchedule(scenario.first.id)
        waitFor("schedule_loading")
        compose.runOnIdle { scenario.auth.sessionState.value = SessionState.SignedOut }
        waitFor("login_email")
        compose.runOnIdle { repository.gate!!.complete(Unit) }

        compose.onNodeWithTag("training_schedule").assertDoesNotExist()
        compose.onNodeWithTag("scheduled_first").assertDoesNotExist()
    }

    @Test fun roleOverviewOpensSelectedTeamScheduleAndReturnsThroughButtons() {
        showApp()
        compose.onNodeWithText("Moja uloga").performClick()
        compose.onNodeWithText("Planiranje treninga").performScrollTo().performClick()
        compose.onNodeWithText("Izrada rasporeda treninga").performScrollTo().assertIsDisplayed()
        captureScreen("coach-role-overview.png")
        compose.onNodeWithText("Izrada rasporeda treninga").performClick()
        waitFor("show_schedule_${scenario.first.id}")
        compose.onNodeWithTag("schedule_team_selection").assertExists()
        compose.onNodeWithTag("show_members_${scenario.first.id}").assertDoesNotExist()
        compose.onNodeWithTag("create_training_${scenario.first.id}").assertDoesNotExist()
        compose.onNodeWithTag("show_schedule_${scenario.foreign.id}").assertDoesNotExist()

        compose.onNodeWithTag("show_schedule_${scenario.first.id}").performScrollTo().performClick()
        waitFor("schedule_empty")
        compose.onNodeWithTag("schedule_team_name").assertTextEquals(scenario.first.name)
        clickSchedule("schedule_create")
        waitFor("create_training_form")
        compose.onNodeWithTag("training_team_name").assertTextEquals(scenario.first.name)
        compose.onNodeWithTag("training_cancel").performScrollTo().performClick()
        waitFor("schedule_empty")
        clickSchedule("schedule_back")
        waitFor("schedule_team_selection")
        compose.onNodeWithText("Natrag").performScrollTo().performClick()
        compose.onNodeWithText("Planiranje treninga").performScrollTo().assertIsDisplayed()
    }

    @Test fun systemBackRestoresScheduleThenTeamSelectionThenRoleOverview() {
        showApp()
        compose.onNodeWithText("Moja uloga").performClick()
        compose.onNodeWithText("Planiranje treninga").performScrollTo().performClick()
        compose.onNodeWithText("Izrada rasporeda treninga").performScrollTo().performClick()
        waitFor("show_schedule_${scenario.second.id}")
        compose.onNodeWithTag("show_schedule_${scenario.second.id}").performScrollTo().performClick()
        waitFor("schedule_empty")
        compose.onNodeWithTag("schedule_team_name").assertTextEquals(scenario.second.name)
        clickSchedule("schedule_create")
        waitFor("create_training_form")

        pressBack()
        waitFor("training_schedule")
        pressBack()
        waitFor("schedule_team_selection")
        pressBack()
        compose.onNodeWithText("Planiranje treninga").performScrollTo().assertIsDisplayed()
    }

    @Test fun athleteRoleOverviewDoesNotOfferTrainingSchedule() {
        scenario.auth.signInAs(scenario.athleteUser)
        showApp()
        compose.onNodeWithText("Moja uloga").performClick()
        compose.onNodeWithText("Funkcionalnosti sportaša").assertIsDisplayed()
        compose.onNodeWithText("Izrada rasporeda treninga").assertDoesNotExist()
        compose.onNodeWithText("Planiranje treninga").assertDoesNotExist()
        compose.onNodeWithTag("schedule_team_selection").assertDoesNotExist()
        compose.onNodeWithTag("training_schedule").assertDoesNotExist()
    }

    private fun showApp(source: TrainingRepository? = repository) {
        val scheduleViews = ScheduleViewLoader.load()
        compose.setContent {
            SquadSyncTheme(darkTheme = false) {
                SquadSyncApp(scenario.auth, LocalTeamJoinRepository(), LocalConsentRepository(), scheduleViews,
                    teamRepository = scenario.repository, trainingRepository = source)
            }
        }
    }

    private fun openSchedule(teamId: String) {
        compose.onNodeWithTag("open_teams").performScrollTo().performClick()
        waitFor("show_schedule_$teamId")
        compose.onNodeWithTag("show_schedule_$teamId").performScrollTo().performClick()
        waitFor("training_schedule")
    }

    private fun clickSchedule(tag: String) {
        compose.onNodeWithTag("training_schedule").performScrollToNode(hasTestTag(tag))
        compose.onNodeWithTag(tag).performClick()
    }

    private fun selectDate(day: LocalDate) {
        updatePicker(DatePicker::class.java) {
            (it as DatePicker).updateDate(day.year, day.monthValue - 1, day.dayOfMonth)
        }
    }

    private fun updatePicker(type: Class<out View>, update: (View) -> Unit) {
        // Ciljamo prozor dijaloga jer forma ostaje otvorena ispod njega.
        onView(isAssignableFrom(type)).inRoot(isDialog()).perform(object : ViewAction {
            override fun getConstraints() = isAssignableFrom(type)
            override fun getDescription() = "Odabir termina treninga"
            override fun perform(uiController: UiController, view: View) {
                update(view)
                uiController.loopMainThreadUntilIdle()
            }
        })
        onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(click())
    }

    private fun waitFor(tag: String) {
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun captureScreen(fileName: String = "training-schedule.png") {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val outputPath = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")
        val directory = outputPath?.let(::File)
            ?: File(context.getExternalFilesDir(null), "training-schedule-evidence")
        check(directory.exists() || directory.mkdirs())
        File(directory, fileName).outputStream().use {
            check(compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }

    private fun training(id: String, teamId: String, day: LocalDate, hour: Int) =
        Training(id, teamId, day.atTime(hour, 30).atZone(ZoneId.systemDefault()).toInstant())
}

private class ScheduleScreenRepository : TrainingRepository {
    val trainings = mutableListOf<Training>()
    var error: TrainingError? = null
    var gate: CompletableDeferred<Unit>? = null
    var creates = 0
    var loads = 0

    override suspend fun getTrainings(teamId: String, includePast: Boolean): List<Training> {
        loads++
        gate?.await()
        error?.let { throw TrainingException(it) }
        // Testni repozitorij postuje isti ugovor kao stvarni repozitorij.
        return trainings.filter { it.teamId == teamId }.sortedBy { it.startsAt }
    }

    override suspend fun createTraining(teamId: String, startsAt: LocalDateTime): Training {
        creates++
        val training = Training("new", teamId, startsAt.atZone(ZoneId.systemDefault()).toInstant())
        trainings.add(training)
        return training
    }
}
