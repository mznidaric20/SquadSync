package hr.foi.squadsync.wear.presentation.training

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import hr.foi.squadsync.wear.R
import java.util.Locale

@Composable
fun TrainingScreen(
    state: TrainingUiState,
    onStart: () -> Unit,
    onStop: () -> Unit
) {
    val listState = rememberTransformingLazyColumnState()

    ScreenScaffold(
        scrollState = listState
    ) { contentPadding ->

        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.app_name),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.titleMedium
                )
            }

            item {
                Text(
                    text = stringResource(R.string.training_title),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall
                )
            }

            item {
                Text(
                    text = stringResource(
                        when {
                            state.isRunning ->
                                R.string.training_status_active

                            state.isCompleted ->
                                R.string.training_status_completed

                            else ->
                                R.string.training_status_ready
                        }
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            item {
                Text(
                    text = formatDuration(state.durationSeconds),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.displaySmall
                )
            }

            item {
                Text(
                    text = stringResource(R.string.training_heart_rate),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium
                )
            }

            item {
                Text(
                    text = state.heartRateBpm?.let {
                        stringResource(R.string.training_heart_rate_bpm, it)
                    } ?: stringResource(
                        R.string.training_heart_rate_unavailable
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.titleLarge
                )
            }

            state.errorMessage?.let { message ->
                item {
                    Text(
                        text = stringResource(message),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center
                    )
                }
            }

            item {
                Button(
                    onClick = if (state.isRunning) onStop else onStart,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(
                            when {
                                state.isRunning ->
                                    R.string.training_stop

                                state.isCompleted ->
                                    R.string.training_restart

                                else ->
                                    R.string.training_start
                            }
                        )
                    )
                }
            }
        }
    }
}

private fun formatDuration(seconds: Int): String {
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    val remainingSeconds = seconds % 60

    return String.format(
        Locale.ROOT,
        "%02d:%02d:%02d",
        hours,
        minutes,
        remainingSeconds
    )
}