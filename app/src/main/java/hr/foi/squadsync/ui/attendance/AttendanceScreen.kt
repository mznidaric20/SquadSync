package hr.foi.squadsync.ui.attendance

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import hr.foi.squadsync.R
import hr.foi.squadsync.domain.attendance.AttendanceError
import hr.foi.squadsync.domain.attendance.AttendanceStatus
import hr.foi.squadsync.domain.teams.TeamError
import hr.foi.squadsync.domain.teams.TeamMember
import hr.foi.squadsync.ui.components.SquadButton
import hr.foi.squadsync.ui.components.SquadCard
import hr.foi.squadsync.ui.components.SquadFilterChip
import hr.foi.squadsync.ui.components.SquadOutlinedButton
import hr.foi.squadsync.ui.components.SquadScreen
import hr.foi.squadsync.ui.components.SquadTextButton
import hr.foi.squadsync.ui.theme.SquadSyncTheme

@Composable
fun AttendanceScreen(
    teamName: String,
    trainingDate: String,
    state: AttendanceUiState,
    onStatusChange: (String, AttendanceStatus?) -> Unit,
    onMarkAllPresent: () -> Unit,
    onClearMarks: () -> Unit,
    onBack: () -> Unit,
    onRetry: () -> Unit = {},
    onSave: (() -> Unit)? = null
) {
    var showDiscardDialog by rememberSaveable { mutableStateOf(false) }
    val requestBack: () -> Unit = {
        if (!state.isSaving) {
            if (state.hasChanges) showDiscardDialog = true else onBack()
        }
    }
    BackHandler(onBack = requestBack)

    SquadScreen(
        title = stringResource(R.string.attendance_title),
        description = stringResource(R.string.attendance_description),
        onBack = requestBack,
        backEnabled = !state.isSaving
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp).testTag("attendance_screen")
        ) {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().testTag("attendance_list"),
                contentPadding = PaddingValues(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Text(teamName, style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.testTag("attendance_team"))
                    Text(trainingDate, style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.testTag("attendance_training_date"))
                }

                when {
                    state.isLoading -> item {
                        CircularProgressIndicator(modifier = Modifier.testTag("attendance_loading"))
                    }
                    state.error != null -> item {
                        Text(stringResource(attendanceErrorMessage(state.error)),
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.testTag("attendance_error"))
                        if (state.error == TeamError.DATA_UNAVAILABLE) {
                            SquadOutlinedButton(onClick = onRetry,
                                modifier = Modifier.fillMaxWidth().testTag("attendance_retry")) {
                                Text(stringResource(R.string.attendance_retry))
                            }
                        }
                    }
                    state.members.isEmpty() -> item {
                        Text(stringResource(R.string.attendance_empty),
                            modifier = Modifier.testTag("attendance_empty"))
                    }
                    else -> {
                        item {
                            SquadCard(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(stringResource(R.string.attendance_present_count, state.presentCount),
                                        modifier = Modifier.testTag("attendance_present_count"))
                                    Text(stringResource(R.string.attendance_absent_count, state.absentCount),
                                        modifier = Modifier.testTag("attendance_absent_count"))
                                    Text(stringResource(R.string.attendance_unmarked_count, state.unmarkedCount),
                                        modifier = Modifier.testTag("attendance_unmarked_count"))
                                }
                            }
                        }
                        item {
                            SquadOutlinedButton(onClick = onMarkAllPresent, enabled = state.canEdit,
                                modifier = Modifier.fillMaxWidth().testTag("attendance_all_present")) {
                                Text(stringResource(R.string.attendance_all_present))
                            }
                            SquadTextButton(onClick = onClearMarks, enabled = state.canEdit && state.marks.isNotEmpty(),
                                modifier = Modifier.fillMaxWidth().testTag("attendance_clear")) {
                                Text(stringResource(R.string.attendance_clear))
                            }
                        }
                        items(state.members, key = { it.id }) { member ->
                            AttendanceMemberCard(
                                member = member,
                                status = state.marks[member.id],
                                enabled = state.canEdit,
                                onStatusChange = { onStatusChange(member.id, it) }
                            )
                        }
                    }
                }
            }

            Column(Modifier.padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.saveError?.let { error ->
                    Text(stringResource(attendanceSaveErrorMessage(error)),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("attendance_save_error"))
                    if (error == AttendanceError.INVALID_SELECTION) {
                        SquadTextButton(onClick = onRetry, enabled = !state.isSaving,
                            modifier = Modifier.testTag("attendance_refresh")) {
                            Text(stringResource(R.string.attendance_refresh))
                        }
                    }
                }
                val saved = state.isSaved
                val message = when {
                    onSave == null -> R.string.attendance_storage_unavailable
                    state.isSaving -> R.string.attendance_saving
                    saved -> R.string.attendance_saved
                    state.unmarkedCount > 0 -> R.string.attendance_complete_before_saving
                    state.hasChanges -> R.string.attendance_unsaved_changes
                    else -> R.string.attendance_complete_before_saving
                }
                Text(stringResource(message), style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.testTag(if (saved) "attendance_saved" else "attendance_save_status"))
                SquadButton(onClick = { onSave?.invoke() }, enabled = onSave != null && state.canSubmit,
                    modifier = Modifier.fillMaxWidth().testTag("attendance_save")) {
                    Text(stringResource(if (state.isSaving) R.string.attendance_saving else R.string.attendance_save))
                }
                SquadOutlinedButton(onClick = requestBack, enabled = !state.isSaving,
                    modifier = Modifier.fillMaxWidth().testTag("attendance_back")) {
                    Text(stringResource(R.string.attendance_back))
                }
            }

        }

    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text(stringResource(R.string.attendance_discard_title)) },
            text = { Text(stringResource(R.string.attendance_discard_message)) },
            confirmButton = {
                SquadTextButton(onClick = {
                    showDiscardDialog = false
                    onBack()
                }, modifier = Modifier.testTag("attendance_discard_confirm")) {
                    Text(stringResource(R.string.attendance_discard_confirm))
                }
            },
            dismissButton = {
                SquadTextButton(onClick = { showDiscardDialog = false },
                    modifier = Modifier.testTag("attendance_discard_cancel")) {
                    Text(stringResource(R.string.attendance_discard_cancel))
                }
            }
        )
    }
}

@Composable
private fun AttendanceMemberCard(
    member: TeamMember,
    status: AttendanceStatus?,
    enabled: Boolean,
    onStatusChange: (AttendanceStatus?) -> Unit
) {
    SquadCard(Modifier.fillMaxWidth().testTag("attendance_member_${member.id}")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(member.fullName, style = MaterialTheme.typography.titleMedium)
            Text(member.email, style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AttendanceStatus.entries.forEach { option ->
                    val label = stringResource(if (option == AttendanceStatus.PRESENT) {
                        R.string.attendance_present
                    } else {
                        R.string.attendance_absent
                    })
                    val description = stringResource(R.string.attendance_member_status, member.fullName, label)
                    SquadFilterChip(
                        selected = status == option,
                        enabled = enabled,
                        onClick = { onStatusChange(if (status == option) null else option) },
                        label = { Text(label) },
                        modifier = Modifier.weight(1f)
                            .testTag("attendance_${option.name.lowercase()}_${member.id}")
                            .semantics { contentDescription = description }
                    )
                }
            }
        }
    }
}

@StringRes
private fun attendanceErrorMessage(error: TeamError): Int = when (error) {
    TeamError.SESSION_REQUIRED -> R.string.attendance_session_required
    TeamError.ACCESS_DENIED -> R.string.attendance_access_denied
    TeamError.NOT_FOUND -> R.string.attendance_team_not_found
    TeamError.DATA_UNAVAILABLE -> R.string.attendance_data_unavailable
}

@StringRes
private fun attendanceSaveErrorMessage(error: AttendanceError): Int = when (error) {
    AttendanceError.SESSION_REQUIRED -> R.string.attendance_session_required
    AttendanceError.ACCESS_DENIED -> R.string.attendance_access_denied
    AttendanceError.INVALID_SELECTION -> R.string.attendance_invalid_selection
    AttendanceError.DATA_UNAVAILABLE -> R.string.attendance_save_failed
}

@Preview(name = "Attendance", showBackground = true, widthDp = 360, heightDp = 800)
@Preview(name = "Attendance - small screen", showBackground = true, widthDp = 320, heightDp = 568)
@Composable
private fun AttendanceScreenPreview() {
    // Sample members and selection state are limited to the design preview.
    val members = listOf(
        TeamMember("preview-1", "Ivan", "Marić", "ivan@example.com"),
        TeamMember("preview-2", "Luka", "Horvat", "luka@example.com")
    )
    var marks by remember {
        mutableStateOf(mapOf(members.first().id to AttendanceStatus.PRESENT))
    }
    SquadSyncTheme {
        AttendanceScreen(
            teamName = "Seniori",
            trainingDate = "09.12.2026. - 18:00",
            state = AttendanceUiState(members = members, marks = marks),
            onStatusChange = { memberId, status ->
                marks = if (status == null) marks - memberId else marks + (memberId to status)
            },
            onMarkAllPresent = { marks = members.associate { it.id to AttendanceStatus.PRESENT } },
            onClearMarks = { marks = emptyMap() },
            onBack = {}
        )
    }
}
