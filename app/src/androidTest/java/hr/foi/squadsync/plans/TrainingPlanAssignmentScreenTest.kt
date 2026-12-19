package hr.foi.squadsync.plans

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.foi.squadsync.data.local.LocalConsentRepository
import hr.foi.squadsync.schedule.list.ListScheduleView
import hr.foi.squadsync.data.local.LocalTeamJoinRepository
import hr.foi.squadsync.data.trainings.DefaultTrainingAssignmentRepository
import hr.foi.squadsync.data.trainings.DefaultTrainingRepository
import hr.foi.squadsync.data.trainings.TrainingAssignmentDataSource
import hr.foi.squadsync.data.trainings.TrainingDataSource
import hr.foi.squadsync.domain.auth.AuthSession
import hr.foi.squadsync.domain.plans.PlanExercise
import hr.foi.squadsync.domain.plans.PlanExerciseRepository
import hr.foi.squadsync.domain.plans.SaveTrainingPlanRequest
import hr.foi.squadsync.domain.plans.SavedTrainingPlan
import hr.foi.squadsync.domain.plans.TrainingPlanRepository
import hr.foi.squadsync.domain.trainings.*
import hr.foi.squadsync.teams.TeamStoryScenario
import hr.foi.squadsync.ui.auth.SquadSyncApp
import hr.foi.squadsync.ui.theme.SquadSyncTheme
import java.time.Instant
import java.time.temporal.ChronoUnit
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TrainingPlanAssignmentScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val scenario = TeamStoryScenario()
    private val data = PlanAssignmentTestData(scenario.first.id)
    private val trainings = DefaultTrainingRepository(scenario.auth, scenario.repository, data)
    private val assignments = DefaultTrainingAssignmentRepository(scenario.auth, scenario.repository, data)

    @Test fun newlyCreatedPlanCanBeAssignedAndAssignmentIsRestoredWhenReopened() {
        showApp()
        val planId = createPlan()
        openAssignment(planId)
        clickAssignment("assignment_plan_$planId")
        clickAssignment("assignment_save", click = false)
        compose.onNodeWithTag("assignment_save").assertIsNotEnabled()
        clickAssignment("assignment_athlete_${scenario.ana.id}")
        clickAssignment("assignment_save")
        waitFor("assignment_success")

        assertEquals(TrainingAssignment(data.training.id, scenario.first.id, planId, listOf(scenario.ana.id)),
            data.savedAssignment)
        assertEquals(2, data.plans.single().exercises.size)
        assertEquals(3, data.plans.single().exercises.first().sets)
        assertNull(data.plans.single().exercises.last().weightKg)

        clickAssignment("assignment_back")
        waitFor("training_schedule")
        clickIn("training_schedule", "scheduled_${data.training.id}")
        clickIn("training_schedule", "assign_training_${data.training.id}")
        waitFor("assignment_plan_$planId")
        clickAssignment("assignment_plan_$planId", click = false)
        compose.onNodeWithTag("assignment_plan_$planId").assertIsSelected().assertIsNotEnabled()
        clickAssignment("assignment_athlete_${scenario.ana.id}", click = false)
        compose.onNodeWithTag("assignment_athlete_${scenario.ana.id}").assertIsOn().assertIsNotEnabled()
        assertEquals(1, data.attempts.size)
    }

    @Test fun failedAssignmentKeepsNewPlanAndAthleteSelectedForRetry() {
        showApp()
        val planId = createPlan()
        openAssignment(planId)
        clickAssignment("assignment_plan_$planId")
        clickAssignment("assignment_athlete_${scenario.ana.id}")
        data.failNextAssignment = true
        clickAssignment("assignment_save")
        clickAssignment("assignment_error", click = false)
        compose.onNodeWithTag("assignment_error").assertIsDisplayed()
        assertNull(data.savedAssignment)
        clickAssignment("assignment_plan_$planId", click = false)
        compose.onNodeWithTag("assignment_plan_$planId").assertIsSelected()
        clickAssignment("assignment_athlete_${scenario.ana.id}", click = false)
        compose.onNodeWithTag("assignment_athlete_${scenario.ana.id}").assertIsOn()

        clickAssignment("assignment_save")
        waitFor("assignment_success")
        assertEquals(2, data.attempts.size)
        assertEquals(data.attempts[0], data.attempts[1])
        assertEquals(data.attempts[1], data.savedAssignment)
        assertEquals(1, data.plans.size)
    }

    private fun createPlan(): String {
        compose.onNodeWithText("Moja uloga").performClick()
        compose.onNodeWithText("Planiranje treninga").performScrollTo().performClick()
        compose.onNodeWithText("Izrada plana treninga").performScrollTo().performClick()
        waitFor("plans_create")
        compose.onNodeWithTag("plans_create").performClick()
        waitFor("plan_add_squat")
        compose.onNodeWithTag("plan_name").performTextInput("Plan za dodjelu")
        compose.onNodeWithTag("plan_name").performImeAction()
        clickIn("training_plan_form", "plan_add_squat")
        clickIn("training_plan_form", "plan_add_pushup")
        clickIn("training_plan_form", "plan_save")
        waitFor("training_plans")
        val plan = data.plans.single()
        waitFor("plan_open_${plan.id}")
        assertEquals("Plan za dodjelu", plan.name)
        return plan.id
    }

    private fun openAssignment(planId: String) {
        compose.onNodeWithTag("plans_back").performClick()
        compose.onNodeWithText("Planiranje treninga").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Izrada rasporeda treninga").performScrollTo().performClick()
        waitFor("show_schedule_${scenario.first.id}")
        compose.onNodeWithTag("show_schedule_${scenario.first.id}").performScrollTo().performClick()
        waitFor("training_schedule")
        // Prvo se odabere trening, zatim ekran nudi radnju dodjele
        clickIn("training_schedule", "scheduled_${data.training.id}")
        clickIn("training_schedule", "assign_training_${data.training.id}")
        waitFor("assignment_plan_$planId")
        compose.onNodeWithText("Plan za dodjelu").assertExists()
    }

    private fun clickAssignment(tag: String, click: Boolean = true) =
        clickIn("assign_training_screen", tag, click)

    private fun clickIn(container: String, tag: String, click: Boolean = true) {
        compose.onNodeWithTag(container).performScrollToNode(hasTestTag(tag))
        if (click) compose.onNodeWithTag(tag).performClick()
    }

    private fun waitFor(tag: String) {
        compose.waitUntil(10_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun showApp() {
        compose.setContent {
            SquadSyncTheme(darkTheme = false) {
                SquadSyncApp(
                    repository = scenario.auth,
                    teamJoinRepository = LocalTeamJoinRepository(),
                    consentRepository = LocalConsentRepository(),
                    scheduleView = ListScheduleView(),
                    teamRepository = scenario.repository,
                    planExerciseRepository = data,
                    trainingPlanRepository = data,
                    trainingRepository = trainings,
                    trainingAssignmentRepository = assignments
                )
            }
        }
    }
}

// Testni podaci su zajednicki ekranima plana, rasporeda i dodjele.
private class PlanAssignmentTestData(teamId: String) : PlanExerciseRepository, TrainingPlanRepository,
    TrainingDataSource, TrainingAssignmentDataSource {
    val training = Training("training-193", teamId, Instant.now().plus(1, ChronoUnit.DAYS))
    val plans = mutableListOf<SavedTrainingPlan>()
    val attempts = mutableListOf<TrainingAssignment>()
    var savedAssignment: TrainingAssignment? = null
    var failNextAssignment = false

    override suspend fun getExercises() = listOf(
        PlanExercise("squat", "Čučanj", 3, 10, 40.0), PlanExercise("pushup", "Sklekovi", 4, 12)
    )
    override suspend fun savePlan(request: SaveTrainingPlanRequest): String {
        plans += SavedTrainingPlan(request.id, request.name, request.exercises)
        return request.id
    }
    override suspend fun getPlans(): List<SavedTrainingPlan> = plans.toList()
    override suspend fun getPlans(session: AuthSession): List<TrainingPlan> =
        plans.map { TrainingPlan(it.id, it.name) }
    override suspend fun getByTeam(session: AuthSession, teamId: String, includePast: Boolean): List<Training> =
        listOf(training).filter { it.teamId == teamId }
    override suspend fun save(session: AuthSession, training: Training) {
        error("Test koristi unaprijed pripremljen termin")
    }
    override suspend fun getAssignedPlanId(session: AuthSession, trainingId: String, teamId: String): String? =
        savedAssignment?.takeIf { it.trainingId == trainingId && it.teamId == teamId }?.planId
    override suspend fun getAssignedAthleteIds(session: AuthSession, trainingId: String): List<String> =
        savedAssignment?.takeIf { it.trainingId == trainingId }?.athleteIds.orEmpty()
    override suspend fun assignTraining(session: AuthSession, assignment: TrainingAssignment) {
        attempts += assignment
        if (failNextAssignment) {
            failNextAssignment = false
            throw TrainingAssignmentException(TrainingAssignmentError.DATA_UNAVAILABLE)
        }
        savedAssignment = assignment
    }
}
