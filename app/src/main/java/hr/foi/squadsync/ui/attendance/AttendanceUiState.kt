package hr.foi.squadsync.ui.attendance

import hr.foi.squadsync.domain.attendance.AttendanceStatus
import hr.foi.squadsync.domain.attendance.AttendanceError
import hr.foi.squadsync.domain.teams.TeamError
import hr.foi.squadsync.domain.teams.TeamMember

data class AttendanceUiState(
    val members: List<TeamMember> = emptyList(),
    val marks: Map<String, AttendanceStatus> = emptyMap(),
    val savedMarks: Map<String, AttendanceStatus> = emptyMap(),
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val hasLoadedData: Boolean = false,
    val saveCompleted: Boolean = false,
    val saveError: AttendanceError? = null,
    val error: TeamError? = null
) {
    val presentCount: Int get() = members.count { marks[it.id] == AttendanceStatus.PRESENT }
    val absentCount: Int get() = members.count { marks[it.id] == AttendanceStatus.ABSENT }
    val unmarkedCount: Int get() = members.size - presentCount - absentCount
    val hasChanges: Boolean get() = marks != savedMarks
    val isSaved: Boolean get() = members.isNotEmpty() && unmarkedCount == 0 &&
        !hasChanges && (saveCompleted || savedMarks.isNotEmpty())
    val canEdit: Boolean get() = !isLoading && !isSaving && error == null
    val canSubmit: Boolean get() = canEdit && hasLoadedData && hasChanges && members.isNotEmpty() && unmarkedCount == 0
}
