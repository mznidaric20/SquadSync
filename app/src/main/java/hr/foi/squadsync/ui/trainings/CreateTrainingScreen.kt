package hr.foi.squadsync.ui.trainings

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import hr.foi.squadsync.R
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
fun CreateTrainingScreen(
    teamName: String,
    state: CreateTrainingUiState,
    onDateChange: (LocalDate) -> Unit,
    onTimeChange: (LocalTime) -> Unit,
    onCreate: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier.fillMaxSize().testTag("create_training_form")
            .verticalScroll(rememberScrollState())
            .safeDrawingPadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            stringResource(R.string.training_create_title),
            style = MaterialTheme.typography.headlineLarge
        )
        Text(teamName, style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.testTag("training_team_name"))
        Text(stringResource(R.string.training_create_description))

        Text(stringResource(R.string.training_date_label))
        OutlinedButton(
            onClick = {
                val date = state.date ?: LocalDate.now()
                DatePickerDialog(
                    context,
                    { _, year, month, day -> onDateChange(LocalDate.of(year, month + 1, day)) },
                    date.year, date.monthValue - 1, date.dayOfMonth
                ).show()
            },
            enabled = !state.isSaving,
            modifier = Modifier.fillMaxWidth().testTag("training_date")
        ) {
            Text(state.date?.format(DateTimeFormatter.ofPattern("dd.MM.yyyy."))
                ?: stringResource(R.string.training_choose_date))
        }

        Text(stringResource(R.string.training_time_label))
        OutlinedButton(
            onClick = {
                val time = state.time ?: LocalTime.of(18, 0)
                TimePickerDialog(
                    context,
                    { _, hour, minute -> onTimeChange(LocalTime.of(hour, minute)) },
                    time.hour, time.minute, true
                ).show()
            },
            enabled = !state.isSaving,
            modifier = Modifier.fillMaxWidth().testTag("training_time")
        ) {
            Text(state.time?.format(DateTimeFormatter.ofPattern("HH:mm"))
                ?: stringResource(R.string.training_choose_time))
        }

        state.error?.let {
            Text(stringResource(it), color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("training_form_error"))
        }

        if (state.isSaving) {
            CircularProgressIndicator(modifier = Modifier.testTag("training_saving"))
        }
        Button(
            onClick = onCreate,
            enabled = !state.isSaving && !state.isCreated,
            modifier = Modifier.fillMaxWidth().testTag("training_save")
        ) {
            Text(stringResource(R.string.training_save))
        }
        OutlinedButton(
            onClick = onBack,
            enabled = !state.isSaving,
            modifier = Modifier.fillMaxWidth().testTag("training_cancel")
        ) {
            Text(stringResource(R.string.training_cancel))
        }
    }
}
