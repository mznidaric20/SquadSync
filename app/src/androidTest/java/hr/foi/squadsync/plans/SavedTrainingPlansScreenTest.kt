package hr.foi.squadsync.plans

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.foi.squadsync.data.local.LocalConsentRepository
import hr.foi.squadsync.schedule.list.ListScheduleView
import hr.foi.squadsync.data.local.LocalTeamJoinRepository
import hr.foi.squadsync.domain.plans.*
import hr.foi.squadsync.teams.TeamStoryScenario
import hr.foi.squadsync.ui.auth.SquadSyncApp
import hr.foi.squadsync.ui.theme.SquadSyncTheme
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SavedTrainingPlansScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val scenario = TeamStoryScenario()
    private val repository = PlanScreenRepository()

    @Test fun saveRetryAndFreshListLoadShowStoredPlanWithExerciseParameters() {
        showApp()
        openPlans()
        waitFor("plans_empty")
        compose.onNodeWithTag("plans_create").performClick()
        clickInForm("plan_save")
        compose.onNodeWithText("Upiši naziv plana.").assertIsDisplayed()
        fillPlan()
        repository.failSaveOnce = true
        clickInForm("plan_save")
        waitFor("plan_save_error")
        clickInForm("plan_save")
        waitFor("training_plans")
        val saved = repository.plans.single()
        openSavedPlan(saved.id)
        compose.onNodeWithText("Trening snage").assertExists()
        compose.onNodeWithTag("training_plan_details").performScrollToNode(hasTestTag("saved_plan_item_0"))
        compose.onNodeWithText("1. Čučanj").assertIsDisplayed()
        compose.onAllNodesWithText("Serije: 3", substring = true).onFirst().assertExists()
        compose.onNodeWithTag("plans_back").performClick()
        waitFor("training_plans")
        compose.onNodeWithTag("plans_back").performClick()
        compose.onNodeWithText("Planiranje treninga").performScrollTo().assertIsDisplayed()
        // Ponovni ulazak mora ponovno procitati repozitorij, bez oslanjanja na stari popis.
        compose.onNodeWithText("Izrada plana treninga").performScrollTo().performClick()
        openSavedPlan(saved.id)
        compose.onNodeWithText("Trening snage").assertExists()
        assertEquals(2, repository.saveCalls)
        assertEquals(3, repository.readCalls)
        assertEquals(repository.requests[0], repository.requests[1])
    }

    @Test fun rotationDuringSavingKeepsSingleRequestAndRotationInDetailsKeepsSelection() {
        showApp()
        openPlans()
        compose.onNodeWithTag("plans_create").performClick()
        fillPlan()
        repository.saveGate = CompletableDeferred()
        clickInForm("plan_save")
        compose.waitUntil(10_000) { repository.saveCalls == 1 }
        compose.activityRule.scenario.recreate()
        showApp()
        waitFor("training_plan_form")
        clickInForm("plan_save", click = false)
        compose.onNodeWithTag("plan_save").assertIsNotEnabled()
        pressBack()
        compose.onNodeWithTag("training_plan_form").assertExists()
        compose.runOnIdle { repository.saveGate!!.complete(Unit) }
        waitFor("training_plans")
        openSavedPlan(repository.plans.single().id)
        compose.activityRule.scenario.recreate()
        showApp()
        waitFor("training_plan_details")
        compose.onNodeWithText("Trening snage").assertExists()
        assertEquals(1, repository.saveCalls)
        assertEquals(2, repository.readCalls)
    }

    @Test fun failedReadHasRetryAndAthleteDoesNotGetTheCoachMenu() {
        repository.failReadOnce = true
        showApp()
        openPlans()
        waitFor("plans_error")
        compose.onNodeWithTag("plans_empty").assertDoesNotExist()
        compose.onNodeWithTag("plans_retry").performClick()
        waitFor("plans_empty")
        compose.runOnIdle { scenario.auth.signInAs(scenario.athleteUser) }
        compose.onNodeWithText("Moja uloga").performClick()
        compose.onNodeWithText("Planiranje treninga").assertDoesNotExist()
        compose.onNodeWithTag("training_plans").assertDoesNotExist()
    }

    @Test fun sessionErrorRemovesThePreviouslyOpenedPlanTitle() {
        repository.plans += SavedTrainingPlan("private-plan", "Privatni plan", emptyList())
        showApp()
        openPlans()
        openSavedPlan("private-plan")
        compose.onNodeWithText("Privatni plan").assertIsDisplayed()
        repository.failReadOnce = true
        repository.readError = TrainingPlanError.SESSION_REQUIRED
        compose.onNodeWithTag("plans_refresh").performClick()
        waitFor("plans_error")
        compose.onNodeWithText("Privatni plan").assertDoesNotExist()
        compose.onNodeWithTag("training_plan_details").assertDoesNotExist()
        compose.onNodeWithTag("training_plans").assertExists()
    }

    @Test fun systemBackReturnsFromPlanDetailsToListAndRoleOverview() {
        // Sistemski povratak provjeravamo bez prethodnog unosa i tipkovnice.
        repository.plans += SavedTrainingPlan("saved-plan", "Spremljeni plan", emptyList())
        showApp()
        openPlans()
        openSavedPlan("saved-plan")
        pressBack()
        waitFor("training_plans")
        compose.onNodeWithTag("plan_open_saved-plan").assertExists()
        pressBack()
        compose.onNodeWithText("Planiranje treninga").performScrollTo().assertIsDisplayed()
    }

    private fun fillPlan() {
        clickInForm("plan_name", click = false)
        compose.onNodeWithTag("plan_name").performTextInput("Trening snage")
        compose.onNodeWithTag("plan_name").performImeAction()
        clickInForm("plan_add_squat")
    }

    private fun openPlans() {
        compose.onNodeWithText("Moja uloga").performClick()
        compose.onNodeWithText("Planiranje treninga").performScrollTo().performClick()
        compose.onNodeWithText("Izrada plana treninga").performScrollTo().performClick()
        waitFor("plans_create")
    }

    private fun openSavedPlan(id: String) {
        val tag = "plan_open_$id"
        waitFor(tag)
        compose.onNodeWithTag("training_plans").performScrollToNode(hasTestTag(tag))
        compose.onNodeWithTag(tag).performClick()
        waitFor("training_plan_details")
    }

    private fun clickInForm(tag: String, click: Boolean = true) {
        compose.onNodeWithTag("training_plan_form").performScrollToNode(hasTestTag(tag))
        if (click) compose.onNodeWithTag(tag).performClick()
    }

    private fun waitFor(tag: String) {
        compose.waitUntil(10_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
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
                        planExerciseRepository = repository,
                        trainingPlanRepository = repository
                    )
                }
            }
        }
    }
}

private class PlanScreenRepository : PlanExerciseRepository, TrainingPlanRepository {
    val plans = mutableListOf<SavedTrainingPlan>()
    val requests = mutableListOf<SaveTrainingPlanRequest>()
    var readCalls = 0
    var saveCalls = 0
    var failSaveOnce = false
    var failReadOnce = false
    var readError = TrainingPlanError.DATA_UNAVAILABLE
    var saveGate: CompletableDeferred<Unit>? = null
    override suspend fun getExercises() = listOf(PlanExercise("squat", "Čučanj", 3, 10, 40.0))
    override suspend fun getPlans(): List<SavedTrainingPlan> {
        readCalls++
        if (failReadOnce) {
            failReadOnce = false
            throw TrainingPlanException(readError)
        }
        return plans.toList()
    }
    override suspend fun savePlan(request: SaveTrainingPlanRequest): String {
        saveCalls++
        requests += request
        saveGate?.await()
        if (failSaveOnce) {
            failSaveOnce = false
            throw TrainingPlanException(TrainingPlanError.DATA_UNAVAILABLE)
        }
        if (plans.none { it.id == request.id }) {
            plans += SavedTrainingPlan(request.id, request.name, request.exercises)
        }
        return request.id
    }
}
