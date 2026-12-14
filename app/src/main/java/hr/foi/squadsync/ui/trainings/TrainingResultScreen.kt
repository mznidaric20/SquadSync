package hr.foi.squadsync.ui.trainings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import hr.foi.squadsync.R
import hr.foi.squadsync.domain.trainings.TrainingResultError
import hr.foi.squadsync.domain.trainings.TrainingResultValidationError
import hr.foi.squadsync.ui.components.SquadButton
import hr.foi.squadsync.ui.components.SquadCard
import hr.foi.squadsync.ui.components.SquadListScreen
import hr.foi.squadsync.ui.components.SquadOutlinedButton
import hr.foi.squadsync.ui.components.SquadTextField

@Composable
fun TrainingResultScreen(
    state: TrainingResultUiState,
    onExerciseChanged: (ExerciseResultDraft) -> Unit,
    onBack: () -> Unit,
    onSave: () -> Unit,
    onRetryLoad: () -> Unit
) {
    SquadListScreen(
        title = stringResource(R.string.training_result_title),
        onBack = onBack,
        backEnabled = !state.isSaving,
        description = stringResource(R.string.training_result_description),
        modifier = Modifier.testTag("training_result_screen")
    ) {
        val loadError = state.loadError
        when {
            state.isLoading -> item {
                Text(stringResource(R.string.training_result_loading))
            }
            loadError != null -> item {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TrainingResultErrorText(loadError, R.string.training_result_load_failed)
                    SquadOutlinedButton(onClick = onRetryLoad) {
                        Text(stringResource(R.string.retry))
                    }
                }
            }
            state.exercises.isEmpty() -> item {
                Text(stringResource(R.string.training_result_empty))
            }
        }

        items(
            items = state.exercises,
            key = { it.planItemId }
        ) { draft ->
            ExerciseResultCard(
                draft = draft,
                enabled = state.canEdit,
                onChanged = onExerciseChanged
            )
        }

        item {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val saveError = state.saveError
                when {
                    saveError != null ->
                        TrainingResultErrorText(saveError, R.string.training_result_save_failed)
                    state.savedSuccessfully ->
                        Text(stringResource(R.string.training_result_saved))
                }
                SquadButton(
                    onClick = onSave,
                    enabled = state.canSave,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("training_result_save")
                ) {
                    Text(
                        stringResource(
                            if (state.isSaving) R.string.training_result_saving else R.string.training_result_save
                        )
                    )
                }

                SquadOutlinedButton(
                    onClick = onBack,
                    enabled = !state.isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("training_result_back")
                ) {
                    Text(stringResource(R.string.training_result_back))
                }
            }
        }
    }
}

@Composable
private fun TrainingResultErrorText(error: TrainingResultError, fallbackMessage: Int) {
    val message = when (error) {
        TrainingResultError.SESSION_REQUIRED -> R.string.assigned_training_session_required
        TrainingResultError.ACCESS_DENIED -> R.string.assigned_training_access_denied
        TrainingResultError.INVALID_PARAMETERS, TrainingResultError.DATA_UNAVAILABLE -> fallbackMessage
    }
    Text(stringResource(message), color = MaterialTheme.colorScheme.error)
}

@Composable
private fun ExerciseResultCard(
    draft: ExerciseResultDraft,
    enabled: Boolean,
    onChanged: (ExerciseResultDraft) -> Unit
) {
    val error = draft.validationError()

    SquadCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("exercise_result_${draft.planItemId}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = draft.exercise.name,
                style = MaterialTheme.typography.titleLarge
            )

            SquadTextField(
                value = draft.sets,
                enabled = enabled,
                onValueChange = { onChanged(draft.copy(sets = it)) },
                label = {
                    Text(stringResource(R.string.training_result_sets))
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number
                ),
                isError = error == TrainingResultValidationError.INVALID_SETS,
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("result_sets_${draft.planItemId}")
            )

            SquadTextField(
                value = draft.repetitions,
                enabled = enabled,
                onValueChange = {
                    onChanged(draft.copy(repetitions = it))
                },
                label = {
                    Text(stringResource(R.string.training_result_repetitions))
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number
                ),
                isError = error == TrainingResultValidationError.INVALID_REPETITIONS,
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("result_repetitions_${draft.planItemId}")
            )

            SquadTextField(
                value = draft.weightKg,
                enabled = enabled,
                onValueChange = { onChanged(draft.copy(weightKg = it)) },
                label = {
                    Text(stringResource(R.string.training_result_weight))
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal
                ),
                isError = error == TrainingResultValidationError.INVALID_WEIGHT,
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("result_weight_${draft.planItemId}")
            )

            SquadTextField(
                value = draft.rpe,
                enabled = enabled,
                onValueChange = { onChanged(draft.copy(rpe = it)) },
                label = {
                    Text(stringResource(R.string.training_result_rpe))
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number
                ),
                isError = error == TrainingResultValidationError.INVALID_RPE,
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("result_rpe_${draft.planItemId}")
            )

            if (draft.isClearedSavedResult) {
                Text(
                    text = stringResource(R.string.training_result_saved_values_required),
                    color = MaterialTheme.colorScheme.error
                )
            } else if (error != null) {
                val message = when (error) {
                    TrainingResultValidationError.INVALID_SETS ->
                        R.string.training_result_invalid_sets

                    TrainingResultValidationError.INVALID_REPETITIONS ->
                        R.string.training_result_invalid_repetitions

                    TrainingResultValidationError.INVALID_WEIGHT ->
                        R.string.training_result_invalid_weight

                    TrainingResultValidationError.INVALID_RPE ->
                        R.string.training_result_invalid_rpe
                }

                Text(
                    text = stringResource(message),
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
