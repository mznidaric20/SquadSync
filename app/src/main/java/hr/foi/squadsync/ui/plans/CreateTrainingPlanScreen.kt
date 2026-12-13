package hr.foi.squadsync.ui.plans

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import hr.foi.squadsync.R
import hr.foi.squadsync.domain.plans.PlanExercise
import hr.foi.squadsync.domain.plans.PlanExerciseItem
import hr.foi.squadsync.ui.components.SquadButton
import hr.foi.squadsync.ui.components.SquadCard
import hr.foi.squadsync.ui.components.SquadListScreen
import hr.foi.squadsync.ui.components.SquadOutlinedButton
import hr.foi.squadsync.ui.components.SquadTextButton
import hr.foi.squadsync.ui.components.SquadTextField
import hr.foi.squadsync.ui.theme.SquadSyncTheme
import java.text.NumberFormat

@Composable
fun CreateTrainingPlanScreen(
    state: TrainingPlanUiState,
    onNameChange: (String) -> Unit,
    onAddExercise: (String) -> Unit,
    onRemoveExercise: (Long) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onSave: (() -> Unit)? = null
) {
    SquadListScreen(
        title = stringResource(R.string.training_plan_title),
        onBack = onBack,
        backEnabled = !state.isSaving,
        description = stringResource(R.string.training_plan_description),
        modifier = Modifier.testTag("training_plan_form")
    ) {
        item {
            SquadTextField(
                value = state.name,
                onValueChange = onNameChange,
                label = { Text(stringResource(R.string.training_plan_name)) },
                singleLine = true,
                enabled = !state.isSaving && state.savedPlanId == null,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth().testTag("plan_name")
            )
        }
        item {
            Text(
                stringResource(R.string.training_plan_selected, state.selectedExercises.size),
                style = MaterialTheme.typography.titleLarge
            )
        }
        if (state.selectedExercises.isEmpty()) {
            item {
                Text(stringResource(R.string.training_plan_no_selected), Modifier.testTag("plan_no_selected"))
            }
        }
        itemsIndexed(state.selectedExercises, key = { _, item -> item.itemId }) { index, item ->
            SquadCard(Modifier.fillMaxWidth().testTag("plan_item_${item.itemId}")) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.training_plan_position, index + 1, item.exercise.name),
                        style = MaterialTheme.typography.titleMedium
                    )
                    ExerciseParameters(item.exercise)
                    SquadTextButton(
                        onClick = { onRemoveExercise(item.itemId) },
                        enabled = !state.isSaving && state.savedPlanId == null,
                        modifier = Modifier.testTag("plan_remove_${item.itemId}")
                    ) {
                        Text(stringResource(R.string.training_plan_remove))
                    }
                }
            }
        }
        item {
            Text(stringResource(R.string.training_plan_available), style = MaterialTheme.typography.titleLarge)
        }
        when {
            state.isLoading -> item {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(Modifier.testTag("plan_loading"))
                    Text(stringResource(R.string.training_plan_loading))
                }
            }
            state.error != null -> item {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        stringResource(state.error),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("plan_load_error")
                    )
                    SquadOutlinedButton(onClick = onRetry, modifier = Modifier.testTag("plan_retry")) {
                        Text(stringResource(R.string.training_plan_retry))
                    }
                }
            }
            state.hasLoaded && state.availableExercises.isEmpty() -> item {
                Text(stringResource(R.string.training_plan_no_available), Modifier.testTag("plan_no_available"))
            }
            else -> items(state.availableExercises, key = { it.id }) { exercise ->
                SquadCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(exercise.name, style = MaterialTheme.typography.titleMedium)
                        ExerciseParameters(exercise)
                        SquadOutlinedButton(
                            onClick = { onAddExercise(exercise.id) },
                            enabled = !state.isSaving && state.savedPlanId == null,
                            modifier = Modifier.fillMaxWidth().testTag("plan_add_${exercise.id}")
                        ) {
                            Text(stringResource(R.string.training_plan_add))
                        }
                    }
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                state.saveError?.let {
                    Text(stringResource(it), color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("plan_save_error"))
                }
                if (state.savedPlanId != null) {
                    Text(stringResource(R.string.training_plan_saved), Modifier.testTag("plan_save_success"))
                }
                SquadButton(
                    onClick = { onSave?.invoke() },
                    enabled = onSave != null && state.canSave,
                    modifier = Modifier.fillMaxWidth().testTag("plan_save")
                ) {
                    Text(stringResource(if (state.isSaving) R.string.training_plan_saving else R.string.training_plan_save))
                }
                if (onSave == null) {
                    Text(
                        stringResource(R.string.training_plan_storage_unavailable),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                SquadOutlinedButton(onClick = onBack, enabled = !state.isSaving,
                    modifier = Modifier.fillMaxWidth().testTag("plan_cancel")) {
                    Text(stringResource(if (state.savedPlanId != null) R.string.training_plan_back else R.string.training_plan_cancel))
                }
            }
        }
    }
}

@Composable
internal fun ExerciseParameters(exercise: PlanExercise) {
    val notSet = stringResource(R.string.training_plan_not_set)
    val weight = exercise.weightKg?.let {
        stringResource(R.string.training_plan_weight, NumberFormat.getNumberInstance().format(it))
    } ?: notSet
    Text(
        stringResource(
            R.string.training_plan_parameters,
            exercise.sets?.toString() ?: notSet,
            exercise.repetitions?.toString() ?: notSet,
            weight
        ),
        style = MaterialTheme.typography.bodyMedium
    )
}

@Preview(showBackground = true)
@Composable
private fun CreateTrainingPlanPreview() {
    val exercise = PlanExercise("squat", "Čučanj", 3, 10, 40.0)
    SquadSyncTheme {
        CreateTrainingPlanScreen(
            state = TrainingPlanUiState(
                name = "Trening snage",
                availableExercises = listOf(exercise),
                selectedExercises = listOf(PlanExerciseItem(1, exercise)),
                hasLoaded = true
            ),
            onNameChange = {}, onAddExercise = {}, onRemoveExercise = {}, onRetry = {}, onBack = {}
        )
    }
}
