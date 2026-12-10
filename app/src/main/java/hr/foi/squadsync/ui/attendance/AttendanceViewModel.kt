package hr.foi.squadsync.ui.attendance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import hr.foi.squadsync.domain.attendance.AttendanceStatus
import hr.foi.squadsync.domain.attendance.AttendanceError
import hr.foi.squadsync.domain.attendance.AttendanceException
import hr.foi.squadsync.domain.attendance.AttendanceRepository
import hr.foi.squadsync.domain.attendance.SaveAttendanceRequest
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
    private val teamId: String,
    private val trainingId: String,
    private val attendanceRepository: AttendanceRepository? = null
) : ViewModel() {
    private val state = MutableStateFlow(AttendanceUiState(isLoading = true))
    val uiState = state.asStateFlow()
    private var request: Job? = null

    fun loadMembers() {
        if (state.value.isSaving) return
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
                val savedMarks = attendanceRepository?.getAttendance(teamId, trainingId)
                    ?.filterKeys { it in memberIds }.orEmpty()
                currentCoroutineContext().ensureActive()
                state.update {
                    val marks = savedMarks.toMutableMap()
                    // Reapply only local edits, keeping fresh server values for untouched members.
                    val editedIds = (it.marks.keys + it.savedMarks.keys)
                        .filter { id -> it.marks[id] != it.savedMarks[id] }
                    if (it.hasLoadedData) editedIds.filter { id -> id in memberIds }.forEach { id ->
                        it.marks[id]?.let { status -> marks[id] = status } ?: marks.remove(id)
                    }
                    it.copy(
                        members = members,
                        marks = marks.toMap(),
                        savedMarks = savedMarks,
                        hasLoadedData = true,
                        isLoading = false,
                        saveError = null,
                        error = null
                    )
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                currentCoroutineContext().ensureActive()
                val error = loadError(exception)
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
            else it.copy(marks = if (status == null) it.marks - memberId else it.marks + (memberId to status),
                saveCompleted = false, saveError = null)
        }
    }

    fun markAllPresent() {
        state.update {
            if (!it.canEdit) it
            else it.copy(marks = it.members.associate { member -> member.id to AttendanceStatus.PRESENT },
                saveCompleted = false, saveError = null)
        }
    }

    fun clearMarks() {
        state.update { if (it.canEdit) it.copy(marks = emptyMap(), saveCompleted = false, saveError = null) else it }
    }

    fun saveAttendance() {
        val repository = attendanceRepository ?: return
        val snapshot = state.value
        if (!snapshot.canSubmit) return
        state.update { it.copy(isSaving = true, saveError = null, saveCompleted = false) }
        viewModelScope.launch {
            try {
                repository.saveAttendance(SaveAttendanceRequest(teamId, trainingId, snapshot.marks.toMap()))
                currentCoroutineContext().ensureActive()
                state.update { it.copy(savedMarks = snapshot.marks.toMap(), isSaving = false, saveCompleted = true) }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                currentCoroutineContext().ensureActive()
                val error = (exception as? AttendanceException)?.error ?: AttendanceError.DATA_UNAVAILABLE
                state.update {
                    if (error == AttendanceError.SESSION_REQUIRED || error == AttendanceError.ACCESS_DENIED) {
                        AttendanceUiState(error = loadError(exception))
                    } else it.copy(isSaving = false, saveError = error)
                }
            }
        }
    }

    fun onScreenStopped() {
        request?.cancel()
    }

    fun discardDraft() {
        if (state.value.isSaving) return
        request?.cancel()
        state.value = AttendanceUiState(isLoading = true)
    }

    private fun loadError(exception: Exception): TeamError = when (exception) {
        is TeamException -> exception.error
        is AttendanceException -> when (exception.error) {
            AttendanceError.SESSION_REQUIRED -> TeamError.SESSION_REQUIRED
            AttendanceError.ACCESS_DENIED -> TeamError.ACCESS_DENIED
            AttendanceError.INVALID_SELECTION, AttendanceError.DATA_UNAVAILABLE -> TeamError.DATA_UNAVAILABLE
        }
        else -> TeamError.DATA_UNAVAILABLE
    }
}
