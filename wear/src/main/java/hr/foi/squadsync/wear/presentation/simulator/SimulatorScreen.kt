package hr.foi.squadsync.wear.presentation.simulator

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
import kotlin.math.roundToInt

@Composable
fun SimulatorScreen(
    state: SimulatorUiState,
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
                    text = stringResource(R.string.simulator_title),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall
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
                    text = state.heartRate?.let {
                        stringResource(
                            R.string.simulator_heart_rate,
                            it.roundToInt()
                        )
                    } ?: stringResource(
                        R.string.simulator_heart_rate_unavailable
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleLarge
                )
            }

            item {
                Text(
                    text = stringResource(
                        R.string.simulator_measurement_count,
                        state.measurementCount
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodySmall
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
                            if (state.isRunning) {
                                R.string.simulator_stop
                            } else {
                                R.string.simulator_start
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