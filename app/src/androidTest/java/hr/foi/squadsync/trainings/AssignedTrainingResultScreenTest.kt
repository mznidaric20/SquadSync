package hr.foi.squadsync.trainings

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.foi.squadsync.R
import hr.foi.squadsync.domain.plans.PlanExercise
import hr.foi.squadsync.domain.trainings.AssignedTraining
import hr.foi.squadsync.domain.trainings.AssignedTrainingExercise
import hr.foi.squadsync.domain.trainings.AssignedTrainingRepository
import hr.foi.squadsync.domain.trainings.ExerciseResultValues
import hr.foi.squadsync.domain.trainings.TrainingExerciseResult
import hr.foi.squadsync.domain.trainings.TrainingResultRepository
import hr.foi.squadsync.ui.theme.SquadSyncTheme
import hr.foi.squadsync.ui.trainings.AssignedTrainingRoute
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AssignedTrainingResultScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun recordsAllMetricsForSelectedTrainingAndRestoresRepeatedExercisesIndependently() {
        val exercise = PlanExercise("squat", "Čučanj")
        val first = AssignedTraining(
            id = "monday",
            name = "Ponedjeljak",
            teamId = "team",
            planId = "plan",
            startsAt = Instant.parse("2026-12-07T17:00:00Z"),
            exercises = listOf(
                AssignedTrainingExercise("item-1", exercise),
                AssignedTrainingExercise("item-2", exercise)
            )
        )
        val second = first.copy(id = "wednesday", name = "Srijeda", startsAt = first.startsAt.plusSeconds(172800))
        val assignments = object : AssignedTrainingRepository {
            override suspend fun getAssignedTrainings() = listOf(first, second)
        }
        val results = InMemoryResults()
        compose.setContent {
            SquadSyncTheme {
                AssignedTrainingRoute(
                    athleteId = "athlete",
                    repository = assignments,
                    trainingResultRepository = results,
                    onBack = {}
                )
            }
        }

        openResult(second.id)
        resultNode("training_result_save").assertIsNotEnabled()
        resultNode("result_sets_item-1").performTextReplacement("3")
        resultNode("result_repetitions_item-1").performTextReplacement("10")
        resultNode("result_weight_item-1").performTextReplacement("21,5")
        resultNode("result_rpe_item-1").performTextReplacement("6")
        resultNode("result_rpe_item-2").performTextReplacement("8")
        resultNode("training_result_save").performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.training_result_saved)).assertIsDisplayed()
        compose.runOnIdle {
            assertNull(results.stored[first.id])
            assertEquals(
                mapOf(
                    "item-1" to ExerciseResultValues(sets = 3, repetitions = 10, weightKg = 21.5, rpe = 6),
                    "item-2" to ExerciseResultValues(rpe = 8)
                ),
                results.stored[second.id]
            )
        }

        resultNode("training_result_back").performClick()
        compose.onNodeWithTag("open_training_result").performClick()
        resultNode("result_sets_item-1").assertTextContains("3")
        resultNode("result_repetitions_item-1").assertTextContains("10")
        resultNode("result_weight_item-1").assertTextContains("21.5")
        resultNode("result_rpe_item-1").assertTextContains("6")
        resultNode("result_rpe_item-2").assertTextContains("8")
    }

    private fun openResult(trainingId: String) {
        val tag = "open_training_$trainingId"
        compose.onNodeWithTag("assigned_trainings").performScrollToNode(hasTestTag(tag))
        compose.onNodeWithTag(tag).performClick()
        compose.onNodeWithTag("open_training_result").performClick()
    }

    private fun resultNode(tag: String) = compose.onNodeWithTag("training_result_screen")
        .performScrollToNode(hasTestTag(tag))
        .let { compose.onNodeWithTag(tag) }

    private class InMemoryResults : TrainingResultRepository {
        val stored = mutableMapOf<String, Map<String, ExerciseResultValues>>()

        override suspend fun getResults(trainingId: String): List<TrainingExerciseResult> =
            stored[trainingId].orEmpty().map { (itemId, values) ->
                TrainingExerciseResult(
                    id = "$trainingId-$itemId",
                    participantId = "participant-$trainingId",
                    trainingId = trainingId,
                    athleteId = "athlete",
                    planId = "plan",
                    planItemId = itemId,
                    exerciseId = "squat",
                    values = values,
                    createdAt = Instant.EPOCH
                )
            }

        override suspend fun saveResults(
            trainingId: String,
            resultsByPlanItemId: Map<String, ExerciseResultValues>
        ): List<TrainingExerciseResult> {
            stored[trainingId] = stored[trainingId].orEmpty() + resultsByPlanItemId
            return getResults(trainingId)
        }
    }
}
