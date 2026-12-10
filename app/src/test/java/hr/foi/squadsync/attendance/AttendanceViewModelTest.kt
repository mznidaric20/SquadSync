package hr.foi.squadsync.attendance

import androidx.lifecycle.viewModelScope
import hr.foi.squadsync.auth.MainDispatcherRule
import hr.foi.squadsync.domain.attendance.AttendanceStatus
import hr.foi.squadsync.domain.teams.Team
import hr.foi.squadsync.domain.teams.TeamError
import hr.foi.squadsync.domain.teams.TeamException
import hr.foi.squadsync.domain.teams.TeamMember
import hr.foi.squadsync.domain.teams.TeamRepository
import hr.foi.squadsync.domain.teams.TeamRoster
import hr.foi.squadsync.ui.attendance.AttendanceViewModel
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AttendanceViewModelTest {
    @get:Rule val dispatcher = MainDispatcherRule()
    private val team = Team("team-a", "Seniori", "Nogomet", "coach-a", 2)
    private val ana = TeamMember("ana", "Ana", "Testić", "ana@example.test")
    private val ivan = TeamMember("ivan", "Ivan", "Testić", "ivan@example.test")
    private val repository = AttendanceTeamRepository(TeamRoster(team, listOf(ana, ivan)))
    private val viewModel = AttendanceViewModel(repository, team.coachId, team.id, "training-a")

    @After fun tearDown() { viewModel.viewModelScope.cancel() }

    @Test fun loadsTheSelectedRosterWithoutAssumingAnyoneIsAbsent() = runTest {
        viewModel.setStatus(ana.id, AttendanceStatus.PRESENT)
        viewModel.markAllPresent()
        assertTrue(viewModel.uiState.value.marks.isEmpty())
        viewModel.loadMembers()
        runCurrent()

        assertEquals(listOf(team.id), repository.requests)
        assertEquals(listOf(ana, ivan), viewModel.uiState.value.members)
        assertEquals(2, viewModel.uiState.value.unmarkedCount)
        assertFalse(viewModel.uiState.value.hasChanges)
        assertFalse(viewModel.uiState.value.canSubmit)
    }

    @Test fun editsOnlyRosterMembersAndSupportsCorrectingAndClearingMarks() = runTest {
        viewModel.loadMembers()
        runCurrent()
        viewModel.setStatus("foreign-member", AttendanceStatus.PRESENT)
        viewModel.setStatus(ana.id, AttendanceStatus.PRESENT)
        viewModel.setStatus(ivan.id, AttendanceStatus.ABSENT)
        assertEquals(mapOf(ana.id to AttendanceStatus.PRESENT, ivan.id to AttendanceStatus.ABSENT),
            viewModel.uiState.value.marks)
        assertTrue(viewModel.uiState.value.canSubmit)
        viewModel.setStatus(ana.id, null)
        assertEquals(1, viewModel.uiState.value.unmarkedCount)
        viewModel.markAllPresent()
        assertEquals(2, viewModel.uiState.value.presentCount)
        assertEquals(0, viewModel.uiState.value.absentCount)
        viewModel.clearMarks()
        assertTrue(viewModel.uiState.value.marks.isEmpty())
    }

    @Test fun transportFailureDisablesEditingAndRetryPreservesTheDraft() = runTest {
        viewModel.loadMembers()
        runCurrent()
        viewModel.setStatus(ana.id, AttendanceStatus.PRESENT)
        repository.failure = IOException("Offline")
        viewModel.loadMembers()
        runCurrent()
        assertEquals(TeamError.DATA_UNAVAILABLE, viewModel.uiState.value.error)
        viewModel.setStatus(ivan.id, AttendanceStatus.ABSENT)
        viewModel.markAllPresent()
        viewModel.clearMarks()
        assertEquals(mapOf(ana.id to AttendanceStatus.PRESENT), viewModel.uiState.value.marks)

        repository.failure = null
        viewModel.loadMembers()
        runCurrent()
        assertNull(viewModel.uiState.value.error)
        assertEquals(mapOf(ana.id to AttendanceStatus.PRESENT), viewModel.uiState.value.marks)
    }

    @Test fun revokedAccessOrMissingTeamRemovesMembersAndDraftMarks() = runTest {
        for (error in listOf(TeamError.ACCESS_DENIED, TeamError.SESSION_REQUIRED, TeamError.NOT_FOUND)) {
            repository.failure = null
            viewModel.loadMembers()
            runCurrent()
            viewModel.markAllPresent()
            repository.failure = TeamException(error)
            viewModel.loadMembers()
            runCurrent()
            assertEquals(error, viewModel.uiState.value.error)
            assertTrue(viewModel.uiState.value.members.isEmpty())
            assertTrue(viewModel.uiState.value.marks.isEmpty())
            assertFalse(viewModel.uiState.value.canEdit)
        }
    }

    @Test fun refreshingMembershipPreservesOnlyMarksForCurrentMembers() = runTest {
        viewModel.loadMembers()
        runCurrent()
        viewModel.markAllPresent()
        repository.roster = TeamRoster(team, listOf(ana, ana))
        viewModel.loadMembers()
        runCurrent()
        assertEquals(listOf(ana), viewModel.uiState.value.members)
        assertEquals(mapOf(ana.id to AttendanceStatus.PRESENT), viewModel.uiState.value.marks)
    }

    @Test fun aRosterFromAnotherTeamOrCoachIsNeverExposed() = runTest {
        for (unrelated in listOf(team.copy(id = "other-team"), team.copy(coachId = "other-coach"))) {
            repository.roster = TeamRoster(unrelated, listOf(ana))
            viewModel.loadMembers()
            runCurrent()
            assertEquals(TeamError.ACCESS_DENIED, viewModel.uiState.value.error)
            assertTrue(viewModel.uiState.value.members.isEmpty())
        }
    }

    @Test fun discardingCancelsLoadingEvenWhenTheDataSourceIgnoresCancellation() = runTest {
        val gate = CompletableDeferred<Unit>()
        repository.gate = gate
        repository.ignoreCancellation = true
        viewModel.loadMembers()
        runCurrent()
        viewModel.discardDraft()
        gate.complete(Unit)
        runCurrent()
        assertTrue(viewModel.uiState.value.members.isEmpty())
        assertTrue(viewModel.uiState.value.marks.isEmpty())
    }

    @Test fun resumingPreservesTheDraftAndIgnoresAnOlderStoppedRequest() = runTest {
        viewModel.loadMembers()
        runCurrent()
        viewModel.setStatus(ana.id, AttendanceStatus.ABSENT)
        val gate = CompletableDeferred<Unit>()
        repository.gate = gate
        repository.ignoreCancellation = true
        viewModel.loadMembers()
        runCurrent()
        viewModel.onScreenStopped()
        repository.gate = null
        repository.roster = TeamRoster(team, listOf(ana))
        viewModel.loadMembers()
        runCurrent()
        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf(ana), viewModel.uiState.value.members)
        assertEquals(mapOf(ana.id to AttendanceStatus.ABSENT), viewModel.uiState.value.marks)
    }
}

private class AttendanceTeamRepository(var roster: TeamRoster) : TeamRepository {
    var failure: Exception? = null
    var gate: CompletableDeferred<Unit>? = null
    var ignoreCancellation = false
    val requests = mutableListOf<String>()

    override suspend fun getMyTeams(): List<Team> = listOf(roster.team)
    override suspend fun getRoster(teamId: String): TeamRoster {
        requests.add(teamId)
        val result = roster
        val failure = failure
        val gate = gate
        if (ignoreCancellation) withContext(NonCancellable) { gate?.await() } else gate?.await()
        failure?.let { throw it }
        return result
    }
}
