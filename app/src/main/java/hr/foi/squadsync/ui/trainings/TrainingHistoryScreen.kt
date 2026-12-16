package hr.foi.squadsync.ui.trainings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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

@Composable
fun TrainingHistoryScreen(
    state: TrainingHistoryUiState,
    onReload: () -> Unit,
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
                val message = when (state.reason) {
                    AssignedTrainingError.SESSION_REQUIRED -> R.string.assigned_training_session_required
                    AssignedTrainingError.ACCESS_DENIED -> R.string.assigned_training_access_denied
                    AssignedTrainingError.DATA_UNAVAILABLE -> R.string.assigned_training_unavailable
                }
                Text(stringResource(message), color = MaterialTheme.colorScheme.error)
            }
            is TrainingHistoryUiState.Content -> {
                if (state.entries.isEmpty()) {
                    item { Text(stringResource(R.string.athlete_training_history_empty)) }
                }
                items(state.entries, key = { it.id }) { entry ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(entry.name, style = MaterialTheme.typography.titleLarge)
                            TrainingDateTime(entry.startsAt)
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
