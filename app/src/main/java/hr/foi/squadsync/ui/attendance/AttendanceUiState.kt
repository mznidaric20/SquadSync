package hr.foi.squadsync.ui.attendance

import hr.foi.squadsync.domain.attendance.AttendanceStatus
import hr.foi.squadsync.domain.teams.TeamError
import hr.foi.squadsync.domain.teams.TeamMember

data class AttendanceUiState(
    val members: List<TeamMember> = emptyList(),
    val marks: Map<String, AttendanceStatus> = emptyMap(),
    val isLoading: Boolean = false,
    val error: TeamError? = null
) {
    val presentCount: Int get() = members.count { marks[it.id] == AttendanceStatus.PRESENT }
    val absentCount: Int get() = members.count { marks[it.id] == AttendanceStatus.ABSENT }
    val unmarkedCount: Int get() = members.size - presentCount - absentCount
    val hasChanges: Boolean get() = presentCount + absentCount > 0
    val canEdit: Boolean get() = !isLoading && error == null
    val canSubmit: Boolean get() = canEdit && members.isNotEmpty() && unmarkedCount == 0
}
