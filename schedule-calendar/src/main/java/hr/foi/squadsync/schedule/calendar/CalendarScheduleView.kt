package hr.foi.squadsync.schedule.calendar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DatePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import hr.foi.squadsync.schedule.core.ScheduleTraining
import hr.foi.squadsync.schedule.core.ScheduleView
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

class CalendarScheduleView : ScheduleView {
    override val id: String = "calendar"
    override val nameRes: Int = R.string.schedule_calendar_name

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content(
        trainings: List<ScheduleTraining>,
        onTrainingSelected: (ScheduleTraining) -> Unit
    ) {
        // DatePicker sprema datum kao ponoc u UTC-u, pa i danasnji datum zapisujemo tako.
        val todayMillis = LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = todayMillis)
        val selectedDate = datePickerState.selectedDateMillis?.let {
            Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
        }
        val dateFormat = DateTimeFormatter.ofPattern("EEEE, dd.MM.yyyy.", Locale.forLanguageTag("hr"))

        Column(
            modifier = Modifier.fillMaxWidth().testTag("schedule_calendar"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                stringResource(R.string.schedule_calendar_choose_date),
                style = MaterialTheme.typography.titleMedium
            )
            DatePicker(
                state = datePickerState,
                modifier = Modifier.fillMaxWidth().testTag("schedule_calendar_date_picker"),
                title = null,
                headline = null,
                showModeToggle = false
            )
            if (selectedDate != null) {
                Text(
                    selectedDate.format(dateFormat),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.testTag("schedule_calendar_selected_date")
                )
            }
        }
    }
}
