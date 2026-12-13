package hr.foi.squadsync.ui.trainings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import hr.foi.squadsync.R
import hr.foi.squadsync.domain.trainings.AssignedTraining
import hr.foi.squadsync.domain.trainings.AssignedTrainingError
import hr.foi.squadsync.ui.components.SquadButton
import hr.foi.squadsync.ui.components.SquadCard
import hr.foi.squadsync.ui.components.SquadFormScreen
import hr.foi.squadsync.ui.components.SquadListScreen
import hr.foi.squadsync.ui.components.SquadOutlinedButton
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun AssignedTrainingScreen(
    state: AssignedTrainingUiState,
    onReload: () -> Unit,
    onOpenTraining: (String) -> Unit,
    onCloseTraining: () -> Unit,
    onBack: () -> Unit,
    onOpenTrainingResult: (() -> Unit)? = null
) {
    val selectedTraining = state.selectedTraining

    if (selectedTraining != null) {
        AssignedTrainingDetails(
            training = selectedTraining,
            onBack = onCloseTraining,
            onOpenTrainingResult = onOpenTrainingResult
        )
        return
    }

    SquadListScreen(
        title = stringResource(R.string.assigned_training_title),
        onBack = onBack,
        description = stringResource(R.string.assigned_training_description),
        modifier = Modifier.testTag("assigned_trainings")
    ) {
        when {
            state.isLoading -> item {
                CircularProgressIndicator(
                    modifier = Modifier.testTag(
                        "assigned_training_loading"
                    )
                )
            }

            state.error != null -> item {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val message = when (state.error) {
                        AssignedTrainingError.SESSION_REQUIRED ->
                            R.string.assigned_training_session_required

                        AssignedTrainingError.ACCESS_DENIED ->
                            R.string.assigned_training_access_denied

                        AssignedTrainingError.DATA_UNAVAILABLE ->
                            R.string.assigned_training_unavailable
                    }

                    Text(
                        text = stringResource(message),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag(
                            "assigned_training_error"
                        )
                    )
                }
            }

            state.trainings.isEmpty() -> item {
                Text(
                    text = stringResource(
                        R.string.assigned_training_empty
                    ),
                    modifier = Modifier.testTag(
                        "assigned_training_empty"
                    )
                )
            }

            else -> items(
                items = state.trainings,
                key = { it.id }
            ) { training ->

                SquadCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("assigned_training_${training.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement =
                            Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = training.name,
                            style = MaterialTheme.typography.titleLarge
                        )

                        AssignedTrainingDateTime(training)

                        SquadButton(
                            onClick = {
                                onOpenTraining(training.id)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag(
                                    "open_training_${training.id}"
                                )
                        ) {
                            Text(
                                stringResource(
                                    R.string.assigned_training_open
                                )
                            )
                        }
                    }
                }
            }
        }

        item {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SquadOutlinedButton(
                    onClick = onReload,
                    enabled = !state.isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("assigned_training_reload")
                ) {
                    Text(
                        stringResource(
                            R.string.assigned_training_reload
                        )
                    )
                }

                SquadOutlinedButton(
                    onClick = onBack,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("assigned_training_back")
                ) {
                    Text(
                        stringResource(
                            R.string.assigned_training_back
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun AssignedTrainingDetails(
    training: AssignedTraining,
    onBack: () -> Unit,
    onOpenTrainingResult: (() -> Unit)?
) {
    SquadFormScreen(
        title = stringResource(R.string.assigned_training_details),
        onBack = onBack,
        modifier = Modifier.testTag("assigned_training_details")
    ) {

        SquadCard(
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = training.name,
                    style = MaterialTheme.typography.titleLarge
                )

                AssignedTrainingDateTime(training)
            }
        }

        if (onOpenTrainingResult != null) {
            SquadButton(
                onClick = onOpenTrainingResult,
                enabled = training.planId != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("open_training_result")
            ) {
                Text(
                    stringResource(R.string.training_result_open)
                )
            }
        }

        SquadOutlinedButton(
            onClick = onBack,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("assigned_training_back_to_list")
        ) {
            Text(
                stringResource(
                    R.string.assigned_training_back_to_list
                )
            )
        }
    }
}

@Composable
private fun AssignedTrainingDateTime(
    training: AssignedTraining
) {
    val dateTime = training.startsAt.atZone(
        ZoneId.systemDefault()
    )

    val date = dateTime.format(
        DateTimeFormatter.ofPattern("dd.MM.yyyy.")
    )

    val time = dateTime.format(
        DateTimeFormatter.ofPattern("HH:mm")
    )

    Text(
        stringResource(
            R.string.assigned_training_date,
            date
        )
    )

    Text(
        stringResource(
            R.string.assigned_training_time,
            time
        )
    )
}
