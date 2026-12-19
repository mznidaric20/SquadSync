package hr.foi.squadsync.schedule.weekly

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import hr.foi.squadsync.schedule.core.ScheduleTraining
import hr.foi.squadsync.schedule.core.ScheduleView
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

// Ogledni treci prikaz za provjeru prosirivosti zajednickog ugovora.
class WeeklyScheduleView : ScheduleView {
    override val id: String = "weekly"
    override val nameRes: Int = R.string.schedule_weekly_name

    @Composable
    override fun Content(
        trainings: List<ScheduleTraining>,
        onTrainingSelected: (ScheduleTraining) -> Unit
    ) {
        // Tjedan pocinje ponedjeljkom, a broj dana moze se spremiti pri promjeni prikaza.
        var weekStartDay by rememberSaveable {
            mutableLongStateOf(LocalDate.now()
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toEpochDay())
        }
        val weekStart = LocalDate.ofEpochDay(weekStartDay)
        val zone = ZoneId.systemDefault()
        val weekTrainings = WeekTrainings.forWeek(trainings, weekStart, zone)
        val dateFormat = DateTimeFormatter.ofPattern("dd.MM.yyyy.")
        val trainingFormat = DateTimeFormatter.ofPattern("EEEE, dd.MM.yyyy. - HH:mm", Locale.forLanguageTag("hr"))

        Column(
            modifier = Modifier.fillMaxWidth().testTag("schedule_weekly"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                stringResource(R.string.schedule_weekly_range,
                    weekStart.format(dateFormat), weekStart.plusDays(6).format(dateFormat)),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.testTag("schedule_weekly_range")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { weekStartDay -= 7 },
                    modifier = Modifier.weight(1f).testTag("schedule_weekly_previous")) {
                    Text(stringResource(R.string.schedule_weekly_previous))
                }
                OutlinedButton(onClick = { weekStartDay += 7 },
                    modifier = Modifier.weight(1f).testTag("schedule_weekly_next")) {
                    Text(stringResource(R.string.schedule_weekly_next))
                }
            }
            if (weekTrainings.isEmpty()) {
                Text(stringResource(R.string.schedule_weekly_empty),
                    modifier = Modifier.testTag("schedule_weekly_empty"))
            }
            weekTrainings.forEach { training ->
                Card(
                    onClick = { onTrainingSelected(training) },
                    modifier = Modifier.fillMaxWidth().testTag("scheduled_${training.id}")
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(stringResource(R.string.schedule_weekly_training))
                        Text(training.startsAt.atZone(zone).format(trainingFormat))
                    }
                }
            }
        }
    }
}
