package hr.foi.squadsync.schedule.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import hr.foi.squadsync.schedule.core.ScheduleTraining
import hr.foi.squadsync.schedule.core.ScheduleView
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
        if (trainings.isEmpty()) {
            Text(
                stringResource(R.string.schedule_list_empty),
                modifier = Modifier.testTag("schedule_empty")
            )
            return
        }

        // Hrvatski nazivi dana jer je cijela aplikacija na hrvatskom, bez obzira na jezik mobitela
        val dateFormat = DateTimeFormatter.ofPattern("EEEE, dd.MM.yyyy.", Locale.forLanguageTag("hr"))
        val timeFormat = DateTimeFormatter.ofPattern("HH:mm")
        val zone = ZoneId.systemDefault()
        val trainingsByDate = TrainingGrouping.groupByDate(trainings, zone)

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
