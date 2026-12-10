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
import hr.foi.squadsync.data.attendance.AttendanceDataSource
import hr.foi.squadsync.data.attendance.DefaultAttendanceRepository
import hr.foi.squadsync.data.local.LocalConsentRepository
import hr.foi.squadsync.data.local.LocalTeamJoinRepository
import hr.foi.squadsync.domain.attendance.*
import hr.foi.squadsync.domain.auth.AuthSession
import hr.foi.squadsync.domain.trainings.Training
import hr.foi.squadsync.domain.trainings.TrainingRepository
import hr.foi.squadsync.teams.TeamStoryScenario
import hr.foi.squadsync.ui.auth.SquadSyncApp
import hr.foi.squadsync.ui.theme.SquadSyncTheme
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AttendanceSavingScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val scenario = TeamStoryScenario()
    private val source = ScreenAttendanceSource()
    private val attendance = DefaultAttendanceRepository(scenario.auth, scenario.repository, source)
    private val future = Training("future", scenario.first.id, Instant.now().plusSeconds(86400))
    private val past = Training("past", scenario.first.id, Instant.now().minusSeconds(86400))

    @Test fun savedAttendanceReopensAndCanBeEditedWithoutDiscardingSavedData() {
        showApp()
        openSchedule()
        openAttendance(future.id)
        clickList("attendance_present_${scenario.ana.id}")
        clickList("attendance_absent_${scenario.ivan.id}")
        compose.onNodeWithTag("attendance_save").performClick()
        waitFor("attendance_saved")
        captureScreen()
        compose.onNodeWithTag("attendance_save").assertIsNotEnabled()
        compose.onNodeWithTag("attendance_back").performClick()
        waitFor("training_schedule")
        compose.onNodeWithTag("attendance_discard_confirm").assertDoesNotExist()
        openAttendance(future.id)
        compose.onNodeWithTag("attendance_list")
            .performScrollToNode(hasTestTag("attendance_present_${scenario.ana.id}"))
        compose.onNodeWithTag("attendance_present_${scenario.ana.id}").assertIsSelected()
        clickList("attendance_absent_${scenario.ana.id}")
        compose.onNodeWithTag("attendance_save").performClick()
        waitFor("attendance_saved")
        compose.onNodeWithTag("attendance_back").performClick()
        waitFor("training_schedule")
        openAttendance(future.id)
        assertCount("absent", 2)
    }

    @Test fun failedSaveKeepsMarksAndRetrySavesTheSameTraining() {
        source.failNextSave = true
        showApp()
        openSchedule()
        openAttendance(future.id)
        clickList("attendance_all_present")
        compose.onNodeWithTag("attendance_save").performClick()
        waitFor("attendance_save_error")
        compose.onNodeWithTag("attendance_saved").assertDoesNotExist()
        assertCount("present", 2)
        compose.onNodeWithTag("attendance_save").assertIsEnabled().performClick()
        waitFor("attendance_saved")
        assertEquals(source.requests[0], source.requests[1])
        assertEquals(1, source.records.size)
    }

    @Test fun saveBlocksBackAndEditingAndFinishesAfterBackgrounding() {
        source.gate = CompletableDeferred()
        showApp()
        openSchedule()
        openAttendance(future.id)
        clickList("attendance_all_present")
        compose.onNodeWithTag("attendance_save").performClick()
        compose.onNodeWithTag("attendance_back").assertIsNotEnabled()
        compose.onNodeWithTag("attendance_save").assertIsNotEnabled()
        pressBack()
        compose.onNodeWithTag("attendance_screen").assertExists()
        compose.onNodeWithTag("attendance_discard_confirm").assertDoesNotExist()
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.runOnIdle { source.gate!!.complete(Unit) }
        waitFor("attendance_saved")
        assertEquals(1, source.requests.size)
    }

    @Test fun aPastTrainingRemainsAvailableForReviewAndAnotherTrainingStartsUnmarked() {
        source.records[scenario.first.id to past.id] = mapOf(
            scenario.ana.id to AttendanceStatus.ABSENT, scenario.ivan.id to AttendanceStatus.ABSENT)
        showApp()
        openSchedule()
        compose.onNodeWithTag("record_attendance_${past.id}").assertDoesNotExist()
        clickSchedule("schedule_include_past")
        openAttendance(past.id)
        waitFor("attendance_saved")
        assertCount("absent", 2)
        compose.onNodeWithTag("attendance_back").performClick()
        waitFor("training_schedule")
        openAttendance(future.id)
        assertCount("unmarked", 2)
    }

    private fun showApp() {
        val trainings = object : TrainingRepository {
            override suspend fun getTrainings(teamId: String, includePast: Boolean) = listOf(past, future)
                .filter { it.teamId == teamId && (includePast || !it.startsAt.isBefore(Instant.now())) }
            override suspend fun createTraining(teamId: String, startsAt: LocalDateTime): Training = error("Not used")
        }
        compose.setContent {
            SquadSyncTheme(darkTheme = false) {
                SquadSyncApp(scenario.auth, LocalTeamJoinRepository(), LocalConsentRepository(),
                    teamRepository = scenario.repository, trainingRepository = trainings, attendanceRepository = attendance)
            }
        }
    }

    private fun openSchedule() {
        compose.onNodeWithTag("open_teams").performScrollTo().performClick()
        waitFor("show_schedule_${scenario.first.id}")
        compose.onNodeWithTag("show_schedule_${scenario.first.id}").performScrollTo().performClick()
        waitFor("training_schedule")
    }
    private fun openAttendance(trainingId: String) {
        clickSchedule("record_attendance_$trainingId")
        waitFor("attendance_unmarked_count")
    }
    private fun clickSchedule(tag: String) {
        compose.onNodeWithTag("training_schedule").performScrollToNode(hasTestTag(tag))
        compose.onNodeWithTag(tag).performClick()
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
    private fun waitFor(tag: String) {
        compose.waitUntil(10_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    }
    private fun captureScreen() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = File(context.getExternalFilesDir(null), "attendance-evidence")
        check(directory.exists() || directory.mkdirs())
        File(directory, "attendance-saved.png").outputStream().use {
            check(compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }
}

private class ScreenAttendanceSource : AttendanceDataSource {
    val records = mutableMapOf<Pair<String, String>, Map<String, AttendanceStatus>>()
    val requests = mutableListOf<SaveAttendanceRequest>()
    var failNextSave = false
    var gate: CompletableDeferred<Unit>? = null
    override suspend fun getAttendance(session: AuthSession, teamId: String, trainingId: String) =
        records[teamId to trainingId].orEmpty().toMap()
    override suspend fun saveAttendance(session: AuthSession, request: SaveAttendanceRequest) {
        requests.add(request)
        gate?.await()
        if (failNextSave) { failNextSave = false; throw AttendanceException(AttendanceError.DATA_UNAVAILABLE) }
        records[request.teamId to request.trainingId] = request.marks.toMap()
    }
}
