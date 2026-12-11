package hr.foi.squadsync.attendance

import androidx.lifecycle.viewModelScope
import hr.foi.squadsync.auth.MainDispatcherRule
import hr.foi.squadsync.domain.attendance.*
import hr.foi.squadsync.domain.teams.*
import hr.foi.squadsync.ui.attendance.AttendanceViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AttendanceSavingViewModelTest {
    @get:Rule val dispatcher = MainDispatcherRule()
    private val ana = TeamMember("ana", "Ana", "Testić", "ana@example.test")
    private val ivan = TeamMember("ivan", "Ivan", "Testić", "ivan@example.test")
    private val team = Team("team-a", "Seniori", "Nogomet", "coach-a", 2)
    private var members = listOf(ana, ivan)
    private val teams = object : TeamRepository {
        override suspend fun getMyTeams() = listOf(team)
        override suspend fun getRoster(teamId: String) = TeamRoster(team, members)
    }
    private val repository = SavingAttendanceRepository()
    private val viewModels = mutableListOf<AttendanceViewModel>()
    private val viewModel = newViewModel()

    private fun newViewModel() = AttendanceViewModel(teams, team.coachId, team.id, "training-a", repository)
        .also { viewModels.add(it) }
    @After fun tearDown() { viewModels.forEach { it.viewModelScope.cancel() } }

    @Test fun successfulSaveUpdatesTheBaselineAndCannotBeSubmittedTwice() = runTest {
        viewModel.loadMembers()
        runCurrent()
        viewModel.markAllPresent()
        viewModel.saveAttendance()
        viewModel.saveAttendance()
        runCurrent()
        assertEquals(1, repository.requests.size)
        assertFalse(viewModel.uiState.value.hasChanges)
        assertTrue(viewModel.uiState.value.saveCompleted)
        assertFalse(viewModel.uiState.value.canSubmit)
        val reopened = newViewModel()
        reopened.loadMembers()
        runCurrent()
        assertEquals(repository.records, reopened.uiState.value.marks)
    }

    @Test fun newMemberRequiresCompleteAttendanceBeforeItIsShownAsSaved() = runTest {
        viewModel.loadMembers()
        runCurrent()
        viewModel.markAllPresent()
        viewModel.saveAttendance()
        runCurrent()
        assertTrue(viewModel.uiState.value.isSaved)

        val newMember = TeamMember("petar", "Petar", "Testić", "petar@example.test")
        members = members + newMember
        viewModel.loadMembers()
        runCurrent()

        assertEquals(1, viewModel.uiState.value.unmarkedCount)
        assertFalse(viewModel.uiState.value.hasChanges)
        assertFalse(viewModel.uiState.value.isSaved)
        assertFalse(viewModel.uiState.value.canSubmit)

        viewModel.setStatus(newMember.id, AttendanceStatus.ABSENT)
        assertTrue(viewModel.uiState.value.canSubmit)
        assertFalse(viewModel.uiState.value.isSaved)
        viewModel.saveAttendance()
        runCurrent()
        assertTrue(viewModel.uiState.value.isSaved)
    }

    @Test fun failedSaveKeepsTheDraftAndRetrySubmitsTheSameSelection() = runTest {
        viewModel.loadMembers()
        runCurrent()
        viewModel.markAllPresent()
        repository.saveFailure = AttendanceError.DATA_UNAVAILABLE
        viewModel.saveAttendance()
        runCurrent()
        assertTrue(viewModel.uiState.value.hasChanges)
        assertFalse(viewModel.uiState.value.saveCompleted)
        assertEquals(AttendanceError.DATA_UNAVAILABLE, viewModel.uiState.value.saveError)
        repository.saveFailure = null
        viewModel.saveAttendance()
        runCurrent()
        assertEquals(repository.requests[0], repository.requests[1])
        assertFalse(viewModel.uiState.value.hasChanges)
    }

}

private class SavingAttendanceRepository : AttendanceRepository {
    var records = emptyMap<String, AttendanceStatus>()
    var saveFailure: AttendanceError? = null
    val requests = mutableListOf<SaveAttendanceRequest>()
    override suspend fun getAttendance(teamId: String, trainingId: String): Map<String, AttendanceStatus> {
        return records.toMap()
    }
    override suspend fun saveAttendance(request: SaveAttendanceRequest) {
        requests.add(request)
        saveFailure?.let { throw AttendanceException(it) }
        records = request.marks.toMap()
    }
}
