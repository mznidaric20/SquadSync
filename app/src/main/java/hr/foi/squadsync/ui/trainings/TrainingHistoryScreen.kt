package hr.foi.squadsync.ui.trainings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import hr.foi.squadsync.R
import hr.foi.squadsync.domain.trainings.AssignedTrainingError
import hr.foi.squadsync.domain.trainings.ExerciseResultValues

@Composable
fun TrainingHistoryScreen(
    state: TrainingHistoryUiState,
    onReload: () -> Unit,
    onOpenDetails: (String) -> Unit,
    onBack: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                stringResource(R.string.training_history_title),
                style = MaterialTheme.typography.headlineLarge
            )
            Text(
                stringResource(R.string.training_history_description),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        when (state) {
            TrainingHistoryUiState.Loading -> item { CircularProgressIndicator() }
            is TrainingHistoryUiState.Error -> item {
                HistoryError(state.reason)
            }
            is TrainingHistoryUiState.Content -> {
                if (state.entries.isEmpty()) {
                    item { Text(stringResource(R.string.athlete_training_history_empty)) }
                }
                items(state.entries, key = { it.id }) { entry ->
                    Card(onClick = { onOpenDetails(entry.id) }, modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(entry.name, style = MaterialTheme.typography.titleLarge)
                            TrainingDateTime(entry.startsAt)
                            Text(
                                stringResource(R.string.assigned_training_open),
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
        if (state !is TrainingHistoryUiState.Loading) {
            item {
                Button(onClick = onReload, modifier = Modifier.fillMaxWidth()) {
                    val label = if (state is TrainingHistoryUiState.Error) R.string.retry
                        else R.string.assigned_training_reload
                    Text(stringResource(label))
                }
            }
        }
        item {
            OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.assigned_training_back))
            }
        }
    }
}

@Composable
internal fun TrainingHistoryDetailsScreen(
    details: TrainingHistoryDetails,
    onRetry: () -> Unit,
    onBack: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(details.entry.name, style = MaterialTheme.typography.headlineLarge)
            TrainingDateTime(details.entry.startsAt)
        }
        when {
            details.error != null -> item {
                HistoryError(details.error)
                Button(onClick = onRetry, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.retry))
                }
            }
            details.exercises == null -> item {
                CircularProgressIndicator()
                Text(stringResource(R.string.training_result_loading))
            }
            details.exercises.isEmpty() -> item { Text(stringResource(R.string.training_result_empty)) }
            else -> itemsIndexed(details.exercises, key = { _, item -> item.planItemId }) { index, item ->
                Card(Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            stringResource(R.string.training_history_exercise, index + 1, item.name),
                            style = MaterialTheme.typography.titleLarge
                        )
                        if (item.result == null) {
                            Text(
                                stringResource(R.string.training_history_missing),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            SavedResult(item.result)
                        }
                    }
                }
            }
        }
        item {
            OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.assigned_training_back_to_list))
            }
        }
    }
}

@Composable
private fun SavedResult(values: ExerciseResultValues) {
    val missing = stringResource(R.string.exercise_no_value)
    val weight = values.weightKg?.let {
        stringResource(R.string.exercise_weight_kg, it.toString().replace('.', ','))
    } ?: missing
    Text(stringResource(R.string.training_history_recorded), color = MaterialTheme.colorScheme.primary)
    Text(stringResource(R.string.exercise_sets_value, values.sets?.toString() ?: missing))
    Text(stringResource(R.string.exercise_repetitions_value, values.repetitions?.toString() ?: missing))
    Text(stringResource(R.string.exercise_weight_value, weight))
    Text(stringResource(R.string.training_history_rpe, values.rpe?.toString() ?: missing))
}

@Composable
private fun HistoryError(error: AssignedTrainingError) {
    val message = when (error) {
        AssignedTrainingError.SESSION_REQUIRED -> R.string.assigned_training_session_required
        AssignedTrainingError.ACCESS_DENIED -> R.string.assigned_training_access_denied
        AssignedTrainingError.DATA_UNAVAILABLE -> R.string.assigned_training_unavailable
    }
    Text(stringResource(message), color = MaterialTheme.colorScheme.error)
}
