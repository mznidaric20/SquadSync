package hr.foi.squadsync.attendance

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import hr.foi.squadsync.data.local.LocalConsentRepository
import hr.foi.squadsync.data.local.LocalTeamJoinRepository
import hr.foi.squadsync.domain.auth.SessionState
import hr.foi.squadsync.domain.trainings.Training
import hr.foi.squadsync.domain.trainings.TrainingRepository
import hr.foi.squadsync.teams.TeamStoryScenario
import hr.foi.squadsync.schedule.list.ListScheduleView
import hr.foi.squadsync.ui.auth.SquadSyncApp
import hr.foi.squadsync.ui.theme.SquadSyncTheme
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CompletableDeferred
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AttendanceScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val scenario = TeamStoryScenario()
    private val startsAt = LocalDate.now().plusDays(1).atTime(18, 30)
        .atZone(ZoneId.systemDefault()).toInstant()
    private val first = Training("attendance-first", scenario.first.id, startsAt)
    private val later = Training("attendance-later", scenario.first.id, startsAt.plusSeconds(86400))
    private val empty = Training("attendance-empty", scenario.empty.id, startsAt)

    @Test fun selectedTrainingShowsItsRosterAndUpdatesIndividualAndBulkMarks() {
        showApp()
        openSchedule(scenario.first.id)
        openAttendance(first.id)
        compose.onNodeWithTag("attendance_team").assertTextEquals(scenario.first.name)
        compose.onNodeWithTag("attendance_training_date").assertTextEquals(
            first.startsAt.atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("dd.MM.yyyy. - HH:mm")))
        assertCount("unmarked", 2)
        clickList("attendance_present_${scenario.ana.id}")
        clickList("attendance_absent_${scenario.ivan.id}")
        assertCount("present", 1)
        assertCount("absent", 1)
        compose.onNodeWithTag("attendance_save").assertIsNotEnabled()
        captureScreen()

        clickList("attendance_present_${scenario.ana.id}")
        assertCount("unmarked", 1)
        clickList("attendance_all_present")
        assertCount("present", 2)
        clickList("attendance_clear")
        assertCount("unmarked", 2)
        compose.onNodeWithTag("attendance_member_${scenario.privateMember.id}").assertDoesNotExist()
    }

    @Test fun buttonAndSystemBackConfirmDiscardAndReopeningStartsWithUnmarkedMembers() {
        showApp()
        openSchedule(scenario.first.id)
        openAttendance(first.id)
        clickList("attendance_present_${scenario.ana.id}")
        compose.onNodeWithTag("attendance_back").performClick()
        compose.onNodeWithTag("attendance_discard_cancel").performClick()
        compose.onNodeWithTag("attendance_present_${scenario.ana.id}").assertIsSelected()
        pressBack()
        compose.onNodeWithTag("attendance_discard_confirm").performClick()
        waitFor("training_schedule")

        openAttendance(later.id)
        assertCount("unmarked", 2)
        compose.onNodeWithTag("attendance_back").performClick()
        waitFor("training_schedule")
        openAttendance(first.id)
        assertCount("unmarked", 2)
    }

    @Test fun failedRosterLoadCanBeRetriedAndAnEmptyTeamHasAnExplicitState() {
        scenario.source.failNextMembers = true
        showApp()
        openSchedule(scenario.first.id)
        openAttendance(first.id)
        waitFor("attendance_error")
        compose.onNodeWithTag("attendance_empty").assertDoesNotExist()
        clickList("attendance_retry")
        waitFor("attendance_present_count")
        assertCount("unmarked", 2)
        compose.onNodeWithTag("attendance_back").performClick()
        waitFor("training_schedule")
        compose.onNodeWithTag("training_schedule").performScrollToNode(hasTestTag("schedule_back"))
        compose.onNodeWithTag("schedule_back").performClick()
        waitFor("my_teams")
        compose.onNodeWithTag("show_schedule_${scenario.empty.id}").performScrollTo().performClick()
        waitFor("training_schedule")
        openAttendance(empty.id)
        waitFor("attendance_empty")
        compose.onNodeWithTag("attendance_save").assertIsNotEnabled()
        compose.onNodeWithTag("attendance_all_present").assertDoesNotExist()
    }

    @Test fun lostTeamOwnershipDoesNotExposeMembersOrEditableControls() {
        scenario.source.denyFirstRoster = true
        showApp()
        openSchedule(scenario.first.id)
        openAttendance(first.id)
        waitFor("attendance_error")
        compose.onNodeWithTag("attendance_error")
            .assertTextEquals("Nemaš ovlasti za evidenciju prisutnosti ove momčadi.")
        compose.onNodeWithTag("attendance_all_present").assertDoesNotExist()
        compose.onNodeWithTag("attendance_member_${scenario.ana.id}").assertDoesNotExist()
        compose.onNodeWithTag("attendance_save").assertIsNotEnabled()
    }

    @Test fun returningFromBackgroundPreservesMarksAndRevalidatesOwnership() {
        showApp()
        openSchedule(scenario.first.id)
        openAttendance(first.id)
        clickList("attendance_present_${scenario.ana.id}")
        pauseAndResume()
        waitFor("attendance_present_count")
        assertCount("present", 1)
        clickList("attendance_present_${scenario.ana.id}")
        compose.onNodeWithTag("attendance_present_${scenario.ana.id}").assertIsNotSelected()

        compose.runOnIdle { scenario.source.denyFirstRoster = true }
        pauseAndResume()
        waitFor("attendance_error")
        compose.onNodeWithTag("attendance_present_count").assertDoesNotExist()
        compose.onNodeWithTag("attendance_member_${scenario.ana.id}").assertDoesNotExist()
    }

    @Test fun signingOutDuringLoadingDoesNotRevealThePendingRoster() {
        scenario.source.memberGate = CompletableDeferred()
        showApp()
        openSchedule(scenario.first.id)
        openAttendance(first.id)
        waitFor("attendance_loading")
        compose.runOnIdle { scenario.auth.sessionState.value = SessionState.SignedOut }
        waitFor("login_email")
        compose.runOnIdle { scenario.source.memberGate!!.complete(Unit) }
        compose.onNodeWithTag("attendance_screen").assertDoesNotExist()
        compose.onNodeWithTag("attendance_member_${scenario.ana.id}").assertDoesNotExist()
    }

    private fun showApp() {
        val trainings = listOf(first, later, empty)
        val repository = object : TrainingRepository {
            override suspend fun getTrainings(teamId: String, includePast: Boolean) = trainings.filter { it.teamId == teamId }
            override suspend fun createTraining(teamId: String, startsAt: LocalDateTime): Training =
                error("Creating trainings is outside this test")
        }
        compose.setContent {
            SquadSyncTheme(darkTheme = false) {
                SquadSyncApp(scenario.auth, LocalTeamJoinRepository(), LocalConsentRepository(), listOf(ListScheduleView()),
                    teamRepository = scenario.repository, trainingRepository = repository)
            }
        }
    }

    private fun openSchedule(teamId: String) {
        compose.onNodeWithTag("open_teams").performScrollTo().performClick()
        waitFor("show_schedule_$teamId")
        compose.onNodeWithTag("show_schedule_$teamId").performScrollTo().performClick()
        waitFor("training_schedule")
    }

    private fun openAttendance(trainingId: String) {
        // Prvo se odabere trening, zatim ekran nudi radnju evidencije prisutnosti
        compose.onNodeWithTag("training_schedule")
            .performScrollToNode(hasTestTag("scheduled_$trainingId"))
        compose.onNodeWithTag("scheduled_$trainingId").performClick()
        compose.onNodeWithTag("training_schedule")
            .performScrollToNode(hasTestTag("record_attendance_$trainingId"))
        compose.onNodeWithTag("record_attendance_$trainingId").performClick()
        waitFor("attendance_screen")
    }

    private fun clickList(tag: String) {
        compose.onNodeWithTag("attendance_list").performScrollToNode(hasTestTag(tag))
        compose.onNodeWithTag(tag).performClick()
    }

    private fun assertCount(status: String, count: Int) {
        val tag = "attendance_${status}_count"
        compose.onNodeWithTag("attendance_list").performScrollToNode(hasTestTag(tag))
        val label = when (status) { "present" -> "Prisutni"; "absent" -> "Odsutni"; else -> "Neoznačeni" }
        compose.onNodeWithTag(tag).assertTextEquals("$label: $count")
    }

    private fun pauseAndResume() {
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
    }

    private fun waitFor(tag: String) {
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun captureScreen() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = File(context.getExternalFilesDir(null), "attendance-evidence")
        check(directory.exists() || directory.mkdirs())
        File(directory, "attendance-screen.png").outputStream().use {
            check(compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }
}
