package hr.foi.squadsync.ui.attendance

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.rememberViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import hr.foi.squadsync.domain.teams.TeamRepository
import hr.foi.squadsync.domain.attendance.AttendanceRepository

@Composable
fun AttendanceRoute(
    coachId: String,
    teamId: String,
    trainingId: String,
    teamName: String,
    trainingDate: String,
    repository: TeamRepository,
    attendanceRepository: AttendanceRepository? = null,
    onBack: () -> Unit
) {
    key(coachId, teamId, trainingId) {
        val storeOwner = rememberViewModelStoreOwner()
        val factory = remember(repository, attendanceRepository, coachId, teamId, trainingId) {
            viewModelFactory { initializer { AttendanceViewModel(repository, coachId, teamId, trainingId, attendanceRepository) } }
        }
        val viewModel: AttendanceViewModel = viewModel(
            viewModelStoreOwner = storeOwner,
            key = "attendance_${coachId}_${teamId}_$trainingId",
            factory = factory
        )
        val state by viewModel.uiState.collectAsStateWithLifecycle()
        LifecycleStartEffect(viewModel) {
            viewModel.loadMembers()
            onStopOrDispose { viewModel.onScreenStopped() }
        }

        AttendanceScreen(
            teamName = teamName,
            trainingDate = trainingDate,
            state = state,
            onStatusChange = viewModel::setStatus,
            onMarkAllPresent = viewModel::markAllPresent,
            onClearMarks = viewModel::clearMarks,
            onRetry = viewModel::loadMembers,
            onSave = if (attendanceRepository != null) viewModel::saveAttendance else null,
            onBack = {
                viewModel.discardDraft()
                onBack()
            }
        )
    }
}
