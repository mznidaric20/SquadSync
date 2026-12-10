package hr.foi.squadsync.attendance

import androidx.lifecycle.viewModelScope
import hr.foi.squadsync.auth.MainDispatcherRule
import hr.foi.squadsync.domain.attendance.*
import hr.foi.squadsync.domain.teams.*
import hr.foi.squadsync.ui.attendance.AttendanceViewModel
import kotlinx.coroutines.CompletableDeferred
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

    @Test fun reopeningLoadsSavedMarksWithoutAnUnsavedChangesWarning() = runTest {
        repository.records = mapOf(ana.id to AttendanceStatus.PRESENT, ivan.id to AttendanceStatus.ABSENT)
        viewModel.loadMembers()
        runCurrent()
        assertEquals(repository.records, viewModel.uiState.value.marks)
        assertFalse(viewModel.uiState.value.hasChanges)
        assertFalse(viewModel.uiState.value.canSubmit)
    }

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

    @Test fun savingBlocksEditsDuplicateRequestsAndDiscardButContinuesInTheBackground() = runTest {
        viewModel.loadMembers()
        runCurrent()
        viewModel.markAllPresent()
        val gate = CompletableDeferred<Unit>()
        repository.saveGate = gate
        viewModel.saveAttendance()
        runCurrent()
        viewModel.clearMarks()
        viewModel.setStatus(ana.id, AttendanceStatus.ABSENT)
        viewModel.discardDraft()
        viewModel.loadMembers()
        viewModel.saveAttendance()
        viewModel.onScreenStopped()
        assertTrue(viewModel.uiState.value.isSaving)
        assertEquals(2, viewModel.uiState.value.presentCount)
        gate.complete(Unit)
        runCurrent()
        assertEquals(1, repository.requests.size)
        assertTrue(viewModel.uiState.value.saveCompleted)
    }

    @Test fun refreshMergesLocalEditsWithFreshServerValuesForUntouchedMembers() = runTest {
        repository.records = mapOf(ana.id to AttendanceStatus.PRESENT, ivan.id to AttendanceStatus.PRESENT)
        viewModel.loadMembers()
        runCurrent()
        viewModel.setStatus(ana.id, AttendanceStatus.ABSENT)
        repository.records = repository.records + (ivan.id to AttendanceStatus.ABSENT)
        repository.readFailure = AttendanceError.DATA_UNAVAILABLE
        viewModel.loadMembers()
        runCurrent()
        viewModel.saveAttendance()
        assertTrue(repository.requests.isEmpty())
        repository.readFailure = null
        viewModel.loadMembers()
        runCurrent()
        assertEquals(mapOf(ana.id to AttendanceStatus.ABSENT, ivan.id to AttendanceStatus.ABSENT), viewModel.uiState.value.marks)
        assertTrue(viewModel.uiState.value.hasChanges)
    }

    @Test fun accessOrSessionFailureDuringSavingClearsAllSensitiveState() = runTest {
        for (error in listOf(AttendanceError.ACCESS_DENIED, AttendanceError.SESSION_REQUIRED)) {
            repository.saveFailure = error
            viewModel.loadMembers()
            runCurrent()
            viewModel.markAllPresent()
            viewModel.saveAttendance()
            runCurrent()
            assertTrue(viewModel.uiState.value.members.isEmpty())
            assertTrue(viewModel.uiState.value.marks.isEmpty())
            assertTrue(viewModel.uiState.value.savedMarks.isEmpty())
            assertFalse(viewModel.uiState.value.saveCompleted)
        }
    }

    @Test fun changedMembershipCanBeRefreshedWithoutLosingRemainingLocalEdits() = runTest {
        viewModel.loadMembers()
        runCurrent()
        viewModel.markAllPresent()
        repository.saveFailure = AttendanceError.INVALID_SELECTION
        viewModel.saveAttendance()
        runCurrent()
        assertEquals(AttendanceError.INVALID_SELECTION, viewModel.uiState.value.saveError)
        members = listOf(ana)
        viewModel.loadMembers()
        runCurrent()
        assertEquals(mapOf(ana.id to AttendanceStatus.PRESENT), viewModel.uiState.value.marks)
        assertNull(viewModel.uiState.value.saveError)
    }
}

private class SavingAttendanceRepository : AttendanceRepository {
    var records = emptyMap<String, AttendanceStatus>()
    var saveFailure: AttendanceError? = null
    var readFailure: AttendanceError? = null
    var saveGate: CompletableDeferred<Unit>? = null
    val requests = mutableListOf<SaveAttendanceRequest>()
    override suspend fun getAttendance(teamId: String, trainingId: String): Map<String, AttendanceStatus> {
        readFailure?.let { throw AttendanceException(it) }
        return records.toMap()
    }
    override suspend fun saveAttendance(request: SaveAttendanceRequest) {
        requests.add(request)
        saveGate?.await()
        saveFailure?.let { throw AttendanceException(it) }
        records = request.marks.toMap()
    }
}
