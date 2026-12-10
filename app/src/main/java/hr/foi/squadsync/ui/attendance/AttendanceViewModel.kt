package hr.foi.squadsync.ui.attendance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import hr.foi.squadsync.domain.attendance.AttendanceStatus
import hr.foi.squadsync.domain.teams.TeamError
import hr.foi.squadsync.domain.teams.TeamException
import hr.foi.squadsync.domain.teams.TeamRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AttendanceViewModel(
    private val repository: TeamRepository,
    private val coachId: String,
    private val teamId: String
) : ViewModel() {
    private val state = MutableStateFlow(AttendanceUiState(isLoading = true))
    val uiState = state.asStateFlow()
    private var request: Job? = null

    fun loadMembers() {
        request?.cancel()
        state.update { it.copy(isLoading = true, error = null) }
        request = viewModelScope.launch {
            try {
                val roster = repository.getRoster(teamId)
                currentCoroutineContext().ensureActive()
                if (roster.team.id != teamId || roster.team.coachId != coachId) {
                    throw TeamException(TeamError.ACCESS_DENIED)
                }
                val members = roster.members.distinctBy { it.id }
                val memberIds = members.map { it.id }.toSet()
                state.update { it.copy(
                    members = members,
                    marks = it.marks.filterKeys { id -> id in memberIds },
                    isLoading = false,
                    error = null
                ) }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                currentCoroutineContext().ensureActive()
                val error = (exception as? TeamException)?.error ?: TeamError.DATA_UNAVAILABLE
                state.update {
                    // A transport failure keeps the draft for retry; revoked access removes it.
                    if (error == TeamError.DATA_UNAVAILABLE) {
                        it.copy(isLoading = false, error = error)
                    } else {
                        AttendanceUiState(error = error)
                    }
                }
            }
        }
    }

    fun setStatus(memberId: String, status: AttendanceStatus?) {
        state.update {
            if (!it.canEdit || it.members.none { member -> member.id == memberId }) it
            else it.copy(marks = if (status == null) it.marks - memberId else it.marks + (memberId to status))
        }
    }

    fun markAllPresent() {
        state.update {
            if (!it.canEdit) it
            else it.copy(marks = it.members.associate { member -> member.id to AttendanceStatus.PRESENT })
        }
    }

    fun clearMarks() {
        state.update { if (it.canEdit) it.copy(marks = emptyMap()) else it }
    }

    fun onScreenStopped() {
        request?.cancel()
    }

    fun discardDraft() {
        request?.cancel()
        state.value = AttendanceUiState(isLoading = true)
    }
}
