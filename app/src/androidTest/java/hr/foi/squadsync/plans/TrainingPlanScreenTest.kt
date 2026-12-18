package hr.foi.squadsync.plans

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.foi.squadsync.data.local.LocalConsentRepository
import hr.foi.squadsync.schedule.list.ListScheduleView
import hr.foi.squadsync.data.local.LocalTeamJoinRepository
import hr.foi.squadsync.R
import hr.foi.squadsync.domain.plans.PlanExercise
import hr.foi.squadsync.domain.plans.PlanExerciseError
import hr.foi.squadsync.domain.plans.PlanExerciseException
import hr.foi.squadsync.domain.plans.PlanExerciseRepository
import hr.foi.squadsync.domain.plans.PlanExerciseItem
import hr.foi.squadsync.teams.TeamStoryScenario
import hr.foi.squadsync.ui.auth.SquadSyncApp
import hr.foi.squadsync.ui.plans.CreateTrainingPlanScreen
import hr.foi.squadsync.ui.plans.TrainingPlanUiState
import hr.foi.squadsync.ui.theme.SquadSyncTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TrainingPlanScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val scenario = TeamStoryScenario()
    private val repository = ScreenPlanExerciseRepository()

    @Test fun coachAddsExistingExercisesWithParametersAndRemovesOneOccurrence() {
        showApp()
        openPlan()
        compose.onNodeWithTag("plan_name").performTextInput("Trening snage")
        compose.onNodeWithTag("plan_name").performImeAction()
        clickInPlan("plan_add_squat")
        clickInPlan("plan_add_pushup")
        clickInPlan("plan_add_squat")
        compose.onNodeWithTag("training_plan_form").performScrollToNode(hasTestTag("plan_item_1"))
        compose.onNodeWithText("1. Čučanj").assertIsDisplayed()
        compose.onAllNodesWithText("Serije: 3", substring = true).onFirst().assertExists()
        clickInPlan("plan_remove_1")
        compose.onNodeWithTag("plan_item_1").assertDoesNotExist()
        compose.onNodeWithTag("training_plan_form").performScrollToNode(hasTestTag("plan_item_3"))
        compose.onNodeWithText("2. Čučanj").assertIsDisplayed()
        clickInPlan("plan_save", click = false)
        compose.onNodeWithTag("plan_save").assertIsNotEnabled()
    }

    @Test fun rotationKeepsNameAndSelectedExercisesWithoutReloading() {
        showApp()
        openPlan()
        compose.onNodeWithTag("plan_name").performTextInput("Moj plan")
        compose.onNodeWithTag("plan_name").performImeAction()
        clickInPlan("plan_add_squat")
        compose.activityRule.scenario.recreate()
        showApp()
        waitFor("training_plan_form")
        clickInPlan("plan_name", click = false)
        compose.onNodeWithTag("plan_name").assertTextContains("Moj plan")
        clickInPlan("plan_item_1", click = false)
        compose.onNodeWithTag("plan_item_1").assertExists()
        assertEquals(1, repository.calls)
    }

    @Test fun systemBackAndReopeningClearTheDraft() {
        showApp()
        openPlan()
        compose.onNodeWithTag("plan_name").performTextInput("Nacrt")
        compose.onNodeWithTag("plan_name").performImeAction()
        clickInPlan("plan_add_squat")
        pressBack()
        compose.onNodeWithTag("plans_create").performClick()
        waitFor("plan_add_squat")
        compose.onNodeWithTag("plan_name").performTextInput("Novi plan")
        compose.onNodeWithTag("plan_name").assertTextContains("Novi plan")
        compose.onNodeWithTag("plan_no_selected").assertExists()
        assertEquals(2, repository.calls)
    }

    @Test fun failedLoadShowsRetryAndAthleteDoesNotGetTheCoachEntry() {
        repository.failNext = true
        showApp()
        openPlan(expectError = true)
        compose.onNodeWithTag("plan_no_available").assertDoesNotExist()
        clickInPlan("plan_retry")
        waitFor("plan_add_squat")
        pressBack()
        compose.runOnIdle { scenario.auth.signInAs(scenario.athleteUser) }
        compose.onNodeWithText("Moja uloga").performClick()
        compose.onNodeWithText("Izrada plana treninga").assertDoesNotExist()
    }

    @Test fun failedExerciseRefreshDisablesSaveUntilRetrySucceeds() {
        val exercise = PlanExercise("squat", "Čučanj", 3, 10, 40.0)
        var state by mutableStateOf(TrainingPlanUiState(
            name = "Moj plan", selectedExercises = listOf(PlanExerciseItem(1, exercise)),
            error = R.string.training_plan_data_unavailable
        ))
        var saves = 0
        compose.setContent {
            SquadSyncTheme(darkTheme = false) {
                CreateTrainingPlanScreen(
                    state = state, onNameChange = {}, onAddExercise = {}, onRemoveExercise = {},
                    onBack = {}, onSave = { saves++ },
                    onRetry = {
                        state = state.copy(hasLoaded = true, error = null, availableExercises = listOf(exercise))
                    }
                )
            }
        }
        clickInPlan("plan_save", click = false)
        compose.onNodeWithTag("plan_save").assertIsNotEnabled()
        clickInPlan("plan_retry")
        clickInPlan("plan_name", click = false)
        compose.onNodeWithTag("plan_name").assertTextContains("Moj plan")
        clickInPlan("plan_item_1", click = false)
        compose.onNodeWithText("1. Čučanj").assertIsDisplayed()
        clickInPlan("plan_save", click = false)
        compose.onNodeWithTag("plan_save").assertIsEnabled().performClick()
        assertEquals(1, saves)
    }

    private fun showApp() {
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                SquadSyncTheme(darkTheme = false) {
                    SquadSyncApp(
                        repository = scenario.auth,
                        teamJoinRepository = LocalTeamJoinRepository(),
                        consentRepository = LocalConsentRepository(),
                        scheduleViews = listOf(ListScheduleView()),
                        teamRepository = scenario.repository,
                        planExerciseRepository = repository
                    )
                }
            }
        }
    }

    private fun openPlan(expectError: Boolean = false) {
        compose.onNodeWithText("Moja uloga").performClick()
        compose.onNodeWithText("Planiranje treninga").performScrollTo().performClick()
        compose.onNodeWithText("Izrada plana treninga").performScrollTo().performClick()
        waitFor("plans_create")
        compose.onNodeWithTag("plans_create").performClick()
        waitFor(if (expectError) "plan_load_error" else "plan_add_squat")
    }

    private fun clickInPlan(tag: String, click: Boolean = true) {
        compose.onNodeWithTag("training_plan_form").performScrollToNode(hasTestTag(tag))
        if (click) compose.onNodeWithTag(tag).performClick()
    }

    private fun waitFor(tag: String) {
        compose.waitUntil(10_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    }
}

private class ScreenPlanExerciseRepository : PlanExerciseRepository {
    var calls = 0
    var failNext = false
    override suspend fun getExercises(): List<PlanExercise> {
        calls++
        if (failNext) {
            failNext = false
            throw PlanExerciseException(PlanExerciseError.DATA_UNAVAILABLE)
        }
        return listOf(PlanExercise("squat", "Čučanj", 3, 10, 40.0), PlanExercise("pushup", "Sklekovi", 4, 12))
    }
}
