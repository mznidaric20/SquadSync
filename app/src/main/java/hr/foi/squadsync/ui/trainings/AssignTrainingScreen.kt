package hr.foi.squadsync.ui.trainings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import hr.foi.squadsync.R
import hr.foi.squadsync.domain.trainings.TrainingAssignmentError
import hr.foi.squadsync.ui.components.SquadButton
import hr.foi.squadsync.ui.components.SquadCard
import hr.foi.squadsync.ui.components.SquadListScreen
import hr.foi.squadsync.ui.components.SquadOutlinedButton

@Composable
fun AssignTrainingScreen(
    teamName: String,
    trainingDate: String,
    state: AssignTrainingUiState,
    onSelectPlan: (String) -> Unit,
    onToggleAthlete: (String) -> Unit,
    onToggleAllAthletes: () -> Unit,
    onAssign: () -> Unit,
    onBack: () -> Unit,
    onRetry: () -> Unit = {}
) {
    val selectionEnabled =
        !state.isLoading &&
                !state.isSaving &&
                !state.isSuccess
    val planSelectionEnabled =
        selectionEnabled && state.assignedPlanId == null

    SquadListScreen(
        title = stringResource(R.string.assignment_title),
        onBack = onBack,
        backEnabled = !state.isSaving,
        modifier = Modifier.testTag("assign_training_screen")
    ) {
        item {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = teamName,
                    style = MaterialTheme.typography.titleLarge
                )

                Text(
                    text = trainingDate,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        if (state.isLoading) {
            item {
                CircularProgressIndicator(
                    modifier = Modifier.testTag("assignment_loading")
                )
            }
        } else if (state.isSuccess) {
            item {
                Text(
                    text = stringResource(R.string.assignment_success),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("assignment_success")
                )
            }
        } else if (state.hasLoadedData) {
            item {
                Text(
                    text = stringResource(R.string.assignment_plan_label),
                    style = MaterialTheme.typography.titleMedium
                )
            }

            if (state.plans.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.assignment_no_plans),
                        modifier = Modifier.testTag("assignment_no_plans")
                    )
                }
            }

            items(
                items = state.plans,
                key = { "plan_${it.id}" }
            ) { plan ->
                SquadCard(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = state.selectedPlanId == plan.id,
                                enabled = planSelectionEnabled,
                                role = Role.RadioButton,
                                onClick = { onSelectPlan(plan.id) }
                            )
                            .padding(12.dp)
                            .testTag("assignment_plan_${plan.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        RadioButton(
                            selected = state.selectedPlanId == plan.id,
                            onClick = null,
                            enabled = planSelectionEnabled
                        )

                        Text(plan.name)
                    }
                }
            }

            item {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(
                            if (state.assignedPlanId != null) {
                                R.string.assignment_plan_locked
                            } else {
                                R.string.assignment_plan_notice
                            }
                        ),
                        style = MaterialTheme.typography.bodySmall
                    )

                    Text(
                        text = stringResource(R.string.assignment_athletes_label),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
            }

            if (state.athletes.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.assignment_no_athletes),
                        modifier = Modifier.testTag("assignment_no_athletes")
                    )
                }
            } else {
                item {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        val hasAvailableAthletes = state.athletes.any {
                            it.id !in state.assignedAthleteIds
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .toggleable(
                                    value = state.allAthletesSelected,
                                    enabled = selectionEnabled &&
                                            hasAvailableAthletes,
                                    role = Role.Checkbox,
                                    onValueChange = { onToggleAllAthletes() }
                                )
                                .padding(8.dp)
                                .testTag("assignment_select_all"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Checkbox(
                                checked = state.allAthletesSelected,
                                onCheckedChange = null,
                                enabled = selectionEnabled &&
                                        hasAvailableAthletes
                            )

                            Text(
                                stringResource(R.string.assignment_select_all)
                            )
                        }
                    }
                }

                items(
                    items = state.athletes,
                    key = { "athlete_${it.id}" }
                ) { athlete ->
                    val alreadyAssigned =
                        athlete.id in state.assignedAthleteIds

                    val checked = alreadyAssigned ||
                            athlete.id in state.selectedAthleteIds

                    SquadCard(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .toggleable(
                                    value = checked,
                                    enabled = selectionEnabled &&
                                            !alreadyAssigned,
                                    role = Role.Checkbox,
                                    onValueChange = {
                                        onToggleAthlete(athlete.id)
                                    }
                                )
                                .padding(12.dp)
                                .testTag("assignment_athlete_${athlete.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = null,
                                enabled = selectionEnabled &&
                                        !alreadyAssigned
                            )

                            Column {
                                Text(athlete.fullName)

                                if (alreadyAssigned) {
                                    Text(
                                        text = stringResource(
                                            R.string.assignment_already_assigned
                                        ),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = stringResource(
                        R.string.assignment_selected_count,
                        state.selectedAthleteIds.size
                    ),
                    modifier = Modifier.testTag("assignment_selected_count")
                )
            }
        }

        state.error?.let { error ->
            item {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = assignmentErrorMessage(error),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("assignment_error")
                    )
                    if (!state.hasLoadedData &&
                        !state.isLoading && !state.isSaving
                    ) {
                        SquadOutlinedButton(
                            onClick = onRetry,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("assignment_retry")
                        ) {
                            Text(stringResource(R.string.assignment_retry))
                        }
                    }
                }
            }
        }

        if (state.isSaving) {
            item {
                CircularProgressIndicator(
                    modifier = Modifier.testTag("assignment_saving")
                )
            }
        }

        if (!state.isSuccess) {
            item {
                SquadButton(
                    onClick = onAssign,
                    enabled = state.canAssign,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("assignment_save")
                ) {
                    Text(stringResource(R.string.assignment_save))
                }
            }
        }

        item {
            SquadOutlinedButton(
                onClick = onBack,
                enabled = !state.isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("assignment_back")
            ) {
                Text(
                    stringResource(
                        if (state.isSuccess) {
                            R.string.assignment_done
                        } else {
                            R.string.assignment_cancel
                        }
                    )
                )
            }
        }
    }
}

@Composable
private fun assignmentErrorMessage(
    error: TrainingAssignmentError
): String {
    return stringResource(
        when (error) {
            TrainingAssignmentError.SESSION_REQUIRED ->
                R.string.assignment_error_session

            TrainingAssignmentError.ACCESS_DENIED ->
                R.string.assignment_error_access

            TrainingAssignmentError.INVALID_SELECTION ->
                R.string.assignment_error_selection

            TrainingAssignmentError.DATA_UNAVAILABLE ->
                R.string.assignment_error_data
        }
    )
}
