package hr.foi.squadsync.ui.trainings

import android.app.DatePickerDialog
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import hr.foi.squadsync.R
import hr.foi.squadsync.domain.trainings.TrainingError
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
    onAssignTraining: ((Training) -> Unit)? = null,
    onRecordAttendance: ((Training) -> Unit)? = null,
    onIncludePast: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val dateFormat = DateTimeFormatter.ofPattern("dd.MM.yyyy.")
    val timeFormat = DateTimeFormatter.ofPattern("HH:mm")
    val zone = ZoneId.systemDefault()
    val trainingsByDate = state.visibleTrainings.groupBy { it.startsAt.atZone(zone).toLocalDate() }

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
            trainingsByDate.isEmpty() -> item {
                Text(stringResource(when {
                    state.includePast && state.selectedDate == null -> R.string.training_history_empty
                    state.includePast -> R.string.training_history_empty_date
                    state.selectedDate == null -> R.string.training_schedule_empty
                    else -> R.string.training_schedule_empty_date
                }), modifier = Modifier.testTag("schedule_empty"))
            }
            else -> trainingsByDate.forEach { (date, trainings) ->
                item(key = "date_$date") {
                    Text(date.format(dateFormat), style = MaterialTheme.typography.titleMedium)
                }
                items(trainings, key = { "training_${it.id}" }) { training ->
                    Card(Modifier.fillMaxWidth().testTag("scheduled_${training.id}")) {
                        Column(Modifier.padding(16.dp)) {
                            Text(stringResource(R.string.training_schedule_session))
                            Text(training.startsAt.atZone(zone).format(timeFormat),
                                style = MaterialTheme.typography.titleLarge)
                            if (onRecordAttendance != null) {
                                OutlinedButton(
                                    onClick = { onRecordAttendance(training) },
                                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                                        .testTag("record_attendance_${training.id}")
                                ) {
                                    Text(stringResource(R.string.attendance_title))
                                }
                            }
                            if (onAssignTraining != null) {
                                OutlinedButton(
                                    onClick = { onAssignTraining(training) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp)
                                        .testTag("assign_training_${training.id}")
                                ) {
                                    Text(stringResource(R.string.assignment_title))
                                }
                            }
                        }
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
