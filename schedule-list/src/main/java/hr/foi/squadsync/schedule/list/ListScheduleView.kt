package hr.foi.squadsync.schedule.list

import android.app.DatePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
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
import hr.foi.squadsync.schedule.core.ScheduleTraining
import hr.foi.squadsync.schedule.core.ScheduleView
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// Prikaz rasporeda kao popis termina grupiranih po datumu
class ListScheduleView : ScheduleView {
    override val id: String = "list"
    override val nameRes: Int = R.string.schedule_list_name

    @Composable
    override fun Content(
        trainings: List<ScheduleTraining>,
        onTrainingSelected: (ScheduleTraining) -> Unit
    ) {
        val context = LocalContext.current
        // Broj dana od pocetka epohe moze se spremiti i obnoviti pri promjeni prikaza.
        var selectedDay by rememberSaveable { mutableStateOf<Long?>(null) }
        val selectedDate = selectedDay?.let { LocalDate.ofEpochDay(it) }
        val filterDateFormat = DateTimeFormatter.ofPattern("dd.MM.yyyy.")

        // Hrvatski nazivi dana jer je cijela aplikacija na hrvatskom, bez obzira na jezik mobitela
        val dateFormat = DateTimeFormatter.ofPattern("EEEE, dd.MM.yyyy.", Locale.forLanguageTag("hr"))
        val timeFormat = DateTimeFormatter.ofPattern("HH:mm")
        val zone = ZoneId.systemDefault()
        val trainingsByDate = TrainingGrouping.groupByDate(trainings, zone, selectedDate)

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(
                onClick = {
                    val date = selectedDate ?: LocalDate.now()
                    DatePickerDialog(
                        context,
                        { _, year, month, day ->
                            selectedDay = LocalDate.of(year, month + 1, day).toEpochDay()
                        },
                        date.year, date.monthValue - 1, date.dayOfMonth
                    ).show()
                },
                modifier = Modifier.fillMaxWidth().testTag("schedule_date")
            ) {
                Text(selectedDate?.format(filterDateFormat)
                    ?: stringResource(R.string.schedule_list_choose_date))
            }
            if (selectedDate != null) {
                TextButton(onClick = { selectedDay = null },
                    modifier = Modifier.testTag("schedule_all_dates")) {
                    Text(stringResource(R.string.schedule_list_all_dates))
                }
            }
            if (trainingsByDate.isEmpty()) {
                Text(
                    stringResource(R.string.schedule_list_empty),
                    modifier = Modifier.testTag("schedule_empty")
                )
            }
            trainingsByDate.forEach { (date, dayTrainings) ->
                Text(date.format(dateFormat), style = MaterialTheme.typography.titleMedium)
                dayTrainings.forEach { training ->
                    Card(
                        onClick = { onTrainingSelected(training) },
                        modifier = Modifier.fillMaxWidth().testTag("scheduled_${training.id}")
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Text(stringResource(R.string.schedule_list_training))
                            Text(
                                training.startsAt.atZone(zone).format(timeFormat),
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                    }
                }
            }
        }
    }
}
