package hr.foi.squadsync.ui.trainings

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import hr.foi.squadsync.domain.trainings.TrainingRepository
import hr.foi.squadsync.domain.trainings.Training
import hr.foi.squadsync.schedule.core.ScheduleView

@Composable
fun TrainingScheduleRoute(
    coachId: String,
    teamId: String,
    teamName: String,
    repository: TrainingRepository?,
    onCreateTraining: () -> Unit,
    onBack: () -> Unit,
    scheduleViews: List<ScheduleView>,
    onAssignTraining: ((Training) -> Unit)? = null,
    onRecordAttendance: ((Training) -> Unit)? = null
) {
    val factory = remember(repository, teamId) {
        viewModelFactory {
            initializer { TrainingScheduleViewModel(repository, teamId) }
        }
    }
    val viewModel: TrainingScheduleViewModel = viewModel(
        key = "training_schedule_${coachId}_$teamId", factory = factory
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleStartEffect(viewModel) {
        viewModel.refresh()
        onStopOrDispose { viewModel.onScreenClosed() }
    }
    BackHandler(onBack = onBack)

    key(coachId, teamId) {
        TrainingScheduleScreen(
            teamName = teamName,
            state = state,
            onReload = viewModel::refresh,
            onCreateTraining = onCreateTraining,
            onBack = onBack,
            scheduleViews = scheduleViews,
            onAssignTraining = onAssignTraining,
            onRecordAttendance = onRecordAttendance,
            onIncludePast = viewModel::includePastTrainings
        )
    }
}
