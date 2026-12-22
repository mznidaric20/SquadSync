package hr.foi.squadsync.trainings

import android.graphics.Bitmap
import android.view.View
import android.widget.DatePicker
import android.widget.TimePicker
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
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
import hr.foi.squadsync.schedule.list.ListScheduleView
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
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CreateTrainingScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val scenario = TeamStoryScenario()
    private val repository = FormTestRepository()
    private val date = LocalDate.now().plusDays(1)
    private val time = LocalTime.of(18, 30)

    @Test fun formOpensForSelectedTeamAndRequiresBothFields() {
        showApp()
        openForm(scenario.first.id)

        compose.onNodeWithTag("training_team_name").assertTextEquals(scenario.first.name)
        compose.onNodeWithTag("training_save").performScrollTo().performClick()
        compose.onNodeWithTag("training_form_error")
            .assertTextEquals("Odaberi datum i vrijeme početka treninga.")
    }

    @Test fun dateAndTimeAreKeptWhenStorageIsUnavailable() {
        showApp()
        openForm(scenario.first.id)
        chooseDateAndTime()
        compose.onNodeWithTag("training_save").performScrollTo().performClick()

        compose.onNodeWithTag("training_form_error")
            .assertTextEquals("Spremanje termina trenutačno nije dostupno.")
        compose.onNodeWithText(date.format(DateTimeFormatter.ofPattern("dd.MM.yyyy."))).assertExists()
        compose.onNodeWithText("18:30").assertExists()
        captureForm()
    }

    @Test fun cancelAndSystemBackReturnToTeamsAndReopeningClearsTheForm() {
        showApp()
        openForm(scenario.first.id)
        chooseDateAndTime()
        compose.onNodeWithTag("training_cancel").performScrollTo().performClick()
        waitFor("my_teams")

        compose.onNodeWithTag("create_training_${scenario.second.id}").performScrollTo().performClick()
        waitFor("create_training_form")
        compose.onNodeWithTag("training_team_name").assertTextEquals(scenario.second.name)
        pressBack()
        waitFor("my_teams")

        compose.onNodeWithTag("create_training_${scenario.first.id}").performScrollTo().performClick()
        waitFor("create_training_form")
        compose.onNodeWithText("Odaberi datum").assertExists()
        compose.onNodeWithText("Odaberi vrijeme").assertExists()
        compose.onNodeWithTag("training_form_error").assertDoesNotExist()
    }

    @Test fun validFormPassesSelectedTeamDateAndTimeToRepository() {
        showApp(repository)
        openForm(scenario.second.id)
        chooseDateAndTime()
        compose.onNodeWithTag("training_save").performScrollTo().performClick()
        waitFor("my_teams")

        assertEquals(scenario.second.id, repository.savedTeamId)
        assertEquals(LocalDateTime.of(date, time), repository.savedStart)
    }

    @Test fun pendingSaveDisablesInputsAndPreventsLeavingTheForm() {
        repository.gate = CompletableDeferred()
        showApp(repository)
        openForm(scenario.first.id)
        chooseDateAndTime()
        compose.onNodeWithTag("training_save").performScrollTo().performClick()
        waitFor("training_saving")

        listOf("training_date", "training_time", "training_save", "training_cancel").forEach {
            compose.onNodeWithTag(it).assertIsNotEnabled()
        }
        pressBack()
        compose.onNodeWithTag("create_training_form").assertExists()

        compose.runOnIdle { repository.gate!!.complete(Unit) }
        waitFor("my_teams")
        assertEquals(1, repository.calls)
    }

    @Test fun athleteCannotOpenTheCoachTrainingForm() {
        scenario.auth.signInAs(scenario.athleteUser)
        showApp()

        compose.onNodeWithTag("open_teams").assertDoesNotExist()
        compose.onNodeWithTag("create_training_form").assertDoesNotExist()
    }

    @Test fun failedSaveKeepsInputsAndAllowsRetryWithoutEnteringThemAgain() {
        repository.error = TrainingError.DATA_UNAVAILABLE
        showApp(repository)
        openForm(scenario.first.id)
        chooseDateAndTime()
        compose.onNodeWithTag("training_save").performScrollTo().performClick()
        waitFor("training_form_error")

        compose.onNodeWithText(date.format(DateTimeFormatter.ofPattern("dd.MM.yyyy."))).assertExists()
        compose.onNodeWithText("18:30").assertExists()
        compose.onNodeWithTag("training_save").assertIsEnabled()
        compose.onNodeWithTag("training_cancel").assertIsEnabled()
        assertEquals(1, repository.calls)
        assertNull(repository.savedTeamId)

        compose.runOnIdle { repository.error = null }
        compose.onNodeWithTag("training_save").performScrollTo().performClick()
        waitFor("my_teams")

        assertEquals(2, repository.calls)
        assertEquals(scenario.first.id, repository.savedTeamId)
        assertEquals(LocalDateTime.of(date, time), repository.savedStart)
    }

    @Test fun signingOutDuringSaveClosesFormAndCancelsPendingRequest() {
        repository.gate = CompletableDeferred()
        showApp(repository)
        openForm(scenario.first.id)
        chooseDateAndTime()
        compose.onNodeWithTag("training_save").performScrollTo().performClick()
        waitFor("training_saving")

        compose.runOnIdle { scenario.auth.sessionState.value = SessionState.SignedOut }
        waitFor("login_email")
        compose.runOnIdle { repository.gate!!.complete(Unit) }

        compose.onNodeWithTag("create_training_form").assertDoesNotExist()
        compose.onNodeWithTag("login_email").assertExists()
        assertEquals(1, repository.calls)
        assertNull(repository.savedTeamId)
    }

    @Test fun activityRecreationKeepsSelectedDateAndTime() {
        showApp(repository)
        openForm(scenario.first.id)
        chooseDateAndTime()

        compose.activityRule.scenario.recreate()
        showApp(repository)
        waitFor("create_training_form")

        compose.onNodeWithTag("training_team_name").assertTextEquals(scenario.first.name)
        compose.onNodeWithText(date.format(DateTimeFormatter.ofPattern("dd.MM.yyyy."))).assertExists()
        compose.onNodeWithText("18:30").assertExists()
        assertEquals(0, repository.calls)
        compose.onNodeWithTag("training_save").performScrollTo().performClick()
        waitFor("my_teams")
        assertEquals(1, repository.calls)
        assertEquals(LocalDateTime.of(date, time), repository.savedStart)
    }

    @Test fun activityRecreationKeepsPendingSaveWithoutSendingItAgain() {
        repository.gate = CompletableDeferred()
        showApp(repository)
        openForm(scenario.first.id)
        chooseDateAndTime()
        compose.onNodeWithTag("training_save").performScrollTo().performClick()
        waitFor("training_saving")

        compose.activityRule.scenario.recreate()
        showApp(repository)
        waitFor("training_saving")
        compose.onNodeWithTag("training_save").assertIsNotEnabled()
        assertEquals(1, repository.calls)

        compose.runOnIdle { repository.gate!!.complete(Unit) }
        waitFor("my_teams")
        assertEquals(1, repository.calls)
        assertEquals(scenario.first.id, repository.savedTeamId)
    }

    private fun showApp(trainingRepository: TrainingRepository? = null) {
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                SquadSyncTheme(darkTheme = false) {
                    SquadSyncApp(
                        repository = scenario.auth,
                        teamJoinRepository = LocalTeamJoinRepository(),
                        consentRepository = LocalConsentRepository(),
                        scheduleViews = listOf(ListScheduleView()),
                        teamRepository = scenario.repository,
                        trainingRepository = trainingRepository
                    )
                }
            }
        }
    }

    private fun openForm(teamId: String) {
        compose.onNodeWithTag("open_teams").performScrollTo().performClick()
        waitFor("create_training_$teamId")
        compose.onNodeWithTag("create_training_$teamId").performScrollTo().performClick()
        waitFor("create_training_form")
    }

    private fun chooseDateAndTime() {
        compose.onNodeWithTag("training_date").performScrollTo().performClick()
        changePicker(DatePicker::class.java) {
            (it as DatePicker).updateDate(date.year, date.monthValue - 1, date.dayOfMonth)
        }
        compose.onNodeWithTag("training_time").performScrollTo().performClick()
        changePicker(TimePicker::class.java) {
            (it as TimePicker).hour = time.hour
            it.minute = time.minute
        }
    }

    private fun changePicker(type: Class<out View>, update: (View) -> Unit) {
        // Ciljamo prozor dijaloga jer forma ostaje otvorena ispod njega.
        onView(isAssignableFrom(type)).inRoot(isDialog()).perform(object : ViewAction {
            override fun getConstraints() = isAssignableFrom(type)
            override fun getDescription() = "Odabir datuma ili vremena treninga"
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

    private fun captureForm() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val outputPath = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")
        val directory = outputPath?.let(::File)
            ?: File(context.getExternalFilesDir(null), "training-form-evidence")
        check(directory.exists() || directory.mkdirs())
        File(directory, "training-form.png").outputStream().use {
            check(compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }
}

private class FormTestRepository : TrainingRepository {
    var gate: CompletableDeferred<Unit>? = null
    var calls = 0
    var savedTeamId: String? = null
    var savedStart: LocalDateTime? = null
    var error: TrainingError? = null

    override suspend fun createTraining(teamId: String, startsAt: LocalDateTime): Training {
        calls++
        gate?.await()
        error?.let { throw TrainingException(it) }
        savedTeamId = teamId
        savedStart = startsAt
        return Training("form-test-training", teamId, startsAt.atZone(ZoneId.systemDefault()).toInstant())
    }

    override suspend fun getTrainings(teamId: String, includePast: Boolean): List<Training> = emptyList()
}
