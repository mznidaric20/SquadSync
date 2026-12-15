package hr.foi.squadsync.schedule.calendar

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import hr.foi.squadsync.schedule.core.ScheduleTraining
import hr.foi.squadsync.schedule.core.ScheduleView

class CalendarScheduleView : ScheduleView {
    override val id: String = "calendar"
    override val nameRes: Int = R.string.schedule_calendar_name

    @Composable
    override fun Content(
        trainings: List<ScheduleTraining>,
        onTrainingSelected: (ScheduleTraining) -> Unit
    ) {
        // SCRUM-202 ovdje dodaje kalendar i odabir treninga kroz zajednicki ugovor.
        Text(stringResource(R.string.schedule_calendar_in_preparation))
    }
}
