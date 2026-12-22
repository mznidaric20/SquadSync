package hr.foi.squadsync.ui.trainings

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import hr.foi.squadsync.R
import hr.foi.squadsync.domain.trainings.TrainingError
import hr.foi.squadsync.schedule.core.ScheduleView
import hr.foi.squadsync.domain.trainings.Training
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun TrainingScheduleScreen(
    teamName: String,
    state: TrainingScheduleUiState,
    onReload: () -> Unit,
    onCreateTraining: () -> Unit,
    onBack: () -> Unit,
    scheduleViews: List<ScheduleView>,
    onAssignTraining: ((Training) -> Unit)? = null,
    onRecordAttendance: ((Training) -> Unit)? = null,
    onIncludePast: (Boolean) -> Unit = {}
) {
    val initialView = scheduleViews.firstOrNull { it.id == "list" }
        ?: checkNotNull(scheduleViews.firstOrNull()) { "Nije pronaden nijedan prikaz rasporeda." }
    var selectedViewId by rememberSaveable { mutableStateOf(initialView.id) }
    val scheduleView = scheduleViews.firstOrNull { it.id == selectedViewId } ?: initialView
    val viewStates = rememberSaveableStateHolder()
    // Svi prikazi dobivaju isti cijeli raspored, bez ponovnog dohvata pri prebacivanju.
    val trainings = remember(state.trainings) {
        state.trainings.map { ScheduleTrainingMapper.fromTraining(it) }
    }
    var selectedTrainingId by rememberSaveable(selectedViewId, state.trainings) {
        mutableStateOf<String?>(null)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp)
            .testTag("training_schedule"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(stringResource(R.string.training_schedule_title),
                style = MaterialTheme.typography.headlineLarge)
            Text(teamName, style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.testTag("schedule_team_name"))
        }
        if (onRecordAttendance != null) {
            item {
                OutlinedButton(onClick = {
                    selectedTrainingId = null
                    onIncludePast(!state.includePast)
                }, enabled = !state.isLoading,
                    modifier = Modifier.fillMaxWidth().testTag("schedule_include_past")) {
                    Text(stringResource(if (state.includePast) R.string.training_hide_past else R.string.training_include_past))
                }
            }
        }
        item {
            Text(stringResource(R.string.training_schedule_view_title),
                style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                    .testTag("schedule_view_selector"),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                scheduleViews.forEach { view ->
                    FilterChip(
                        selected = view.id == scheduleView.id,
                        onClick = { selectedViewId = view.id },
                        label = { Text(stringResource(view.nameRes)) },
                        modifier = Modifier.testTag("schedule_view_${view.id}")
                    )
                }
            }
        }
        item {
            Button(onClick = onCreateTraining,
                enabled = state.error != TrainingError.SESSION_REQUIRED && state.error != TrainingError.ACCESS_DENIED,
                modifier = Modifier.fillMaxWidth().testTag("schedule_create")) {
                Text(stringResource(R.string.training_create_title))
            }
        }

        when {
            state.isLoading -> item {
                CircularProgressIndicator(modifier = Modifier.testTag("schedule_loading"))
            }
            state.error != null -> item {
                val messageRes = if (state.error == TrainingError.DATA_UNAVAILABLE) {
                    R.string.training_schedule_unavailable
                } else {
                    trainingErrorMessageRes(state.error)
                }
                Text(stringResource(messageRes), color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("schedule_error"))
            }
            else -> {
                item {
                    // Svaki prikaz pamti vlastiti odabir datuma i mjeseca dok nije na ekranu.
                    viewStates.SaveableStateProvider(scheduleView.id) {
                        scheduleView.Content(
                            trainings = trainings,
                            onTrainingSelected = { selected -> selectedTrainingId = selected.id }
                        )
                    }
                }
                val selectedTraining = state.trainings.find { it.id == selectedTrainingId }
                if (selectedTraining != null && (onAssignTraining != null || onRecordAttendance != null)) {
                    item {
                        SelectedTrainingActions(selectedTraining, onAssignTraining, onRecordAttendance)
                    }
                }
            }
        }

        item {
            OutlinedButton(onClick = {
                selectedTrainingId = null
                onReload()
            }, enabled = !state.isLoading,
                modifier = Modifier.fillMaxWidth().testTag("schedule_reload")) {
                Text(stringResource(R.string.training_schedule_reload))
            }
            OutlinedButton(onClick = onBack,
                modifier = Modifier.fillMaxWidth().testTag("schedule_back")) {
                Text(stringResource(R.string.training_schedule_back))
            }
        }
    }
}

@Composable
private fun SelectedTrainingActions(
    training: Training,
    onAssignTraining: ((Training) -> Unit)?,
    onRecordAttendance: ((Training) -> Unit)?
) {
    val dateTime = training.startsAt.atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("dd.MM.yyyy. - HH:mm"))

    Column(
        modifier = Modifier.fillMaxWidth().testTag("selected_training_actions"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(stringResource(R.string.training_schedule_selected, dateTime),
            style = MaterialTheme.typography.titleMedium)
        if (onAssignTraining != null) {
            OutlinedButton(
                onClick = { onAssignTraining(training) },
                modifier = Modifier.fillMaxWidth().testTag("assign_training_${training.id}")
            ) {
                Text(stringResource(R.string.assignment_title))
            }
        }
        if (onRecordAttendance != null) {
            OutlinedButton(
                onClick = { onRecordAttendance(training) },
                modifier = Modifier.fillMaxWidth().testTag("record_attendance_${training.id}")
            ) {
                Text(stringResource(R.string.attendance_title))
            }
        }
    }
}
