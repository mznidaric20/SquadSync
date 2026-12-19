package hr.foi.squadsync.ui.trainings

import android.app.DatePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import hr.foi.squadsync.R
import hr.foi.squadsync.domain.trainings.TrainingError
import hr.foi.squadsync.schedule.core.ScheduleView
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import hr.foi.squadsync.domain.trainings.Training

@Composable
fun TrainingScheduleScreen(
    teamName: String,
    state: TrainingScheduleUiState,
    onSelectDate: (LocalDate?) -> Unit,
    onReload: () -> Unit,
    onCreateTraining: () -> Unit,
    onBack: () -> Unit,
    scheduleView: ScheduleView,
    onAssignTraining: ((Training) -> Unit)? = null,
    onRecordAttendance: ((Training) -> Unit)? = null,
    onIncludePast: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val dateFormat = DateTimeFormatter.ofPattern("dd.MM.yyyy.")
    // Prikaz samo javlja koji je trening odabran, a radnje za taj trening nudi ekran.
    // Tako nova radnja ne trazi promjenu sucelja ScheduleView ni postojecih prikaza.
    var selectedTrainingId by rememberSaveable { mutableStateOf<String?>(null) }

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
                OutlinedButton(onClick = { onIncludePast(!state.includePast) }, enabled = !state.isLoading,
                    modifier = Modifier.fillMaxWidth().testTag("schedule_include_past")) {
                    Text(stringResource(if (state.includePast) R.string.training_hide_past else R.string.training_include_past))
                }
            }
        }
        item {
            OutlinedButton(
                onClick = {
                    val date = state.selectedDate ?: LocalDate.now()
                    DatePickerDialog(
                        context,
                        { _, year, month, day -> onSelectDate(LocalDate.of(year, month + 1, day)) },
                        date.year, date.monthValue - 1, date.dayOfMonth
                    ).show()
                },
                modifier = Modifier.fillMaxWidth().testTag("schedule_date")
            ) {
                Text(state.selectedDate?.format(dateFormat)
                    ?: stringResource(R.string.training_choose_date))
            }
            if (state.selectedDate != null) {
                TextButton(onClick = { onSelectDate(null) },
                    modifier = Modifier.testTag("schedule_all_dates")) {
                    Text(stringResource(if (state.includePast) R.string.training_schedule_all_history else R.string.training_schedule_all))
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
                    // Ekran zna samo za sucelje; koji je prikaz odabran odlucuje AppContainer.
                    // Prazan popis se takoder salje prikazu jer on sam odlucuje kako ga prikazati.
                    scheduleView.Content(
                        trainings = state.visibleTrainings.map { ScheduleTrainingMapper.fromTraining(it) },
                        onTrainingSelected = { selected -> selectedTrainingId = selected.id }
                    )
                }
                // Ako odabrani trening vise nije vidljiv (npr. promijenjen datum), radnje se ne prikazuju
                val selectedTraining = state.visibleTrainings.find { it.id == selectedTrainingId }
                if (selectedTraining != null && (onAssignTraining != null || onRecordAttendance != null)) {
                    item {
                        SelectedTrainingActions(
                            training = selectedTraining,
                            onAssignTraining = onAssignTraining,
                            onRecordAttendance = onRecordAttendance
                        )
                    }
                }
            }
        }

        item {
            OutlinedButton(onClick = onReload, enabled = !state.isLoading,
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
