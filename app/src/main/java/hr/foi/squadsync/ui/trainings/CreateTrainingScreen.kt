package hr.foi.squadsync.ui.trainings

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import hr.foi.squadsync.R
import hr.foi.squadsync.ui.components.SquadButton
import hr.foi.squadsync.ui.components.SquadFormScreen
import hr.foi.squadsync.ui.components.SquadOutlinedButton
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

    SquadFormScreen(
        title = stringResource(R.string.training_create_title),
        description = stringResource(R.string.training_create_description),
        onBack = onBack,
        backEnabled = !state.isSaving,
        modifier = Modifier.testTag("create_training_form")
    ) {
        Text(teamName, style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.testTag("training_team_name"))

        Text(stringResource(R.string.training_date_label))
        SquadOutlinedButton(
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
        SquadOutlinedButton(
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
        SquadButton(
            onClick = onCreate,
            enabled = !state.isSaving && !state.isCreated,
            modifier = Modifier.fillMaxWidth().testTag("training_save")
        ) {
            Text(stringResource(R.string.training_save))
        }
        SquadOutlinedButton(
            onClick = onBack,
            enabled = !state.isSaving,
            modifier = Modifier.fillMaxWidth().testTag("training_cancel")
        ) {
            Text(stringResource(R.string.training_cancel))
        }
    }
}
