package hr.foi.squadsync.trainings

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.foi.squadsync.R
import hr.foi.squadsync.data.local.LocalConsentRepository
import hr.foi.squadsync.data.local.LocalTeamJoinRepository
import hr.foi.squadsync.domain.trainings.*
import hr.foi.squadsync.teams.TeamStoryScenario
import hr.foi.squadsync.schedule.list.ListScheduleView
import hr.foi.squadsync.ui.auth.SquadSyncApp
import hr.foi.squadsync.ui.theme.SquadSyncTheme
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant

@RunWith(AndroidJUnit4::class)
class TrainingHistoryScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val scenario = TeamStoryScenario()
    private val entry = TrainingHistoryEntry("slot", "Trening A", Instant.parse("2026-01-01T10:00:00Z"))
    private val exercises = listOf(
        TrainingHistoryExercise("one", "Squat", ExerciseResultValues(3, 10, 0.0, 6)),
        TrainingHistoryExercise("two", "Squat", ExerciseResultValues(rpe = 8)),
        TrainingHistoryExercise("three", "Press", null)
    )
    private var listCalls = 0
    private var detailCalls = 0
    private var listLoad: suspend () -> List<TrainingHistoryEntry> = { listOf(entry) }
    private var detailLoad: suspend () -> List<TrainingHistoryExercise> = { exercises }
    private val repository = object : TrainingHistoryRepository {
        override suspend fun getTrainingHistory(): List<TrainingHistoryEntry> {
            listCalls++
            return listLoad()
        }

        override suspend fun getHistoryExercises(trainingId: String): List<TrainingHistoryExercise> {
            assertEquals(entry.id, trainingId)
            detailCalls++
            return detailLoad()
        }
    }

    private fun showApp() {
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                SquadSyncTheme {
                    SquadSyncApp(
                        scenario.auth, LocalTeamJoinRepository(), LocalConsentRepository(), listOf(ListScheduleView()),
                        trainingHistoryRepository = repository
                    )
                }
            }
        }
        compose.waitForIdle()
    }

    private fun text(id: Int, vararg args: Any) = compose.activity.getString(id, *args)

    private fun openHistory() {
        scenario.auth.signInAs(scenario.athleteUser)
        showApp()
        compose.onNodeWithText(text(R.string.access_tab_role)).performClick()
        compose.onNodeWithText(text(R.string.assigned_training_title)).assertExists()
        compose.onNodeWithText(text(R.string.training_history_title)).performScrollTo().performClick()
    }

    private fun visible(value: String, exercise: String? = null): SemanticsNodeInteraction {
        val matcher = if (exercise == null) hasText(value)
            else hasText(value) and hasAnySibling(hasText(exercise))
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(matcher)
        return compose.onNode(matcher).assertIsDisplayed()
    }

    @Test fun coachHasNoHistoryMenuEntry() {
        showApp()
        compose.onNodeWithText(text(R.string.access_tab_role)).performClick()
        compose.onNodeWithText(text(R.string.access_role_coach)).assertExists()
        compose.onNodeWithText(text(R.string.training_history_title)).assertDoesNotExist()
        assertEquals(0, listCalls)
    }

    @Test fun loadingThenErrorRetryEmptyAndRefresh() {
        val gate = CompletableDeferred<Unit>()
        listLoad = { gate.await(); error("Offline") }
        openHistory()
        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))
            .assertIsDisplayed()
        gate.complete(Unit)
        visible(text(R.string.assigned_training_unavailable))
        listLoad = { emptyList() }
        visible(text(R.string.retry)).performClick()
        visible(text(R.string.athlete_training_history_empty))
        listLoad = { listOf(entry) }
        visible(text(R.string.assigned_training_reload)).performClick()
        visible(entry.name)
        assertEquals(3, listCalls)
    }

    @Test fun readOnlyResultsDistinguishZeroPartialRepeatedAndMissingExercises() {
        openHistory()
        visible(entry.name).performClick()
        val first = text(R.string.training_history_exercise, 1, "Squat")
        val second = text(R.string.training_history_exercise, 2, "Squat")
        val third = text(R.string.training_history_exercise, 3, "Press")
        val missing = text(R.string.exercise_no_value)
        visible(first)
        visible(text(R.string.exercise_sets_value, "3"), first)
        visible(text(R.string.exercise_repetitions_value, "10"), first)
        visible(text(R.string.exercise_weight_value, text(R.string.exercise_weight_kg, "0,0")), first)
        visible(text(R.string.training_history_rpe, "6"), first)
        compose.onNode(hasSetTextAction()).assertDoesNotExist()
        visible(second)
        visible(text(R.string.exercise_sets_value, missing), second)
        visible(text(R.string.exercise_repetitions_value, missing), second)
        visible(text(R.string.exercise_weight_value, missing), second)
        visible(text(R.string.training_history_rpe, "8"), second)
        visible(third)
        visible(text(R.string.training_history_missing), third)
        compose.onNode(hasSetTextAction()).assertDoesNotExist()
        compose.onNodeWithText(text(R.string.training_result_save)).assertDoesNotExist()
        visible(text(R.string.assigned_training_back_to_list)).performClick()
        visible(entry.name)
        assertEquals(1, listCalls)
        pressBack()
        compose.onNodeWithText(text(R.string.access_tab_role)).assertIsSelected()
    }

    @Test fun detailsFailureRetryAndSystemBackKeepList() {
        val gate = CompletableDeferred<Unit>()
        detailLoad = { gate.await(); error("Offline") }
        openHistory()
        visible(entry.name).performClick()
        visible(text(R.string.training_result_loading))
        gate.complete(Unit)
        visible(text(R.string.assigned_training_unavailable))
        detailLoad = { exercises }
        visible(text(R.string.retry)).performClick()
        visible(text(R.string.training_history_rpe, "6"))
        pressBack()
        visible(entry.name)
        assertEquals(1, listCalls)
        assertEquals(2, detailCalls)
    }

    private fun rotate() {
        val previous = compose.activity
        val landscape = previous.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val target = if (landscape) Configuration.ORIENTATION_PORTRAIT else Configuration.ORIENTATION_LANDSCAPE
        compose.activityRule.scenario.onActivity {
            it.requestedOrientation = if (landscape) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                else ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        }
        compose.waitUntil(10_000) {
            compose.activity !== previous && compose.activity.resources.configuration.orientation == target
        }
        showApp()
    }

    @Test fun rotationKeepsPendingAndLoadedDetailsAndListPosition() {
        listLoad = { List(14) { entry.copy(id = "s$it", name = "Slot $it") } + entry }
        val gate = CompletableDeferred<Unit>()
        detailLoad = { gate.await(); exercises }
        openHistory()
        visible(entry.name).performClick()
        visible(text(R.string.training_result_loading))
        rotate()
        visible(text(R.string.training_result_loading))
        gate.complete(Unit)
        visible(text(R.string.training_history_rpe, "8"))
        rotate()
        visible(text(R.string.training_history_rpe, "8"))
        pressBack()
        compose.onNodeWithText(entry.name).assertIsDisplayed()
        assertEquals(1, listCalls)
        assertEquals(1, detailCalls)
    }
}
