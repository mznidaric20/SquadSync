package hr.foi.squadsync.trainings

import hr.foi.squadsync.data.trainings.DefaultTrainingAssignmentRepository
import hr.foi.squadsync.data.trainings.TrainingAssignmentDataSource
import hr.foi.squadsync.domain.auth.AuthSession
import hr.foi.squadsync.domain.auth.SessionState
import hr.foi.squadsync.domain.auth.UserRole
import hr.foi.squadsync.domain.trainings.TrainingAssignment
import hr.foi.squadsync.domain.trainings.TrainingAssignmentError
import hr.foi.squadsync.domain.trainings.TrainingAssignmentException
import hr.foi.squadsync.domain.trainings.TrainingPlan
import hr.foi.squadsync.teams.TestAuthRepository
import hr.foi.squadsync.teams.TestTeamRepository
import hr.foi.squadsync.teams.athlete
import hr.foi.squadsync.teams.coachSession
import hr.foi.squadsync.teams.foreignTeam
import hr.foi.squadsync.teams.ownTeam
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class TrainingAssignmentRepositoryTest {

    private val session = coachSession.copy(
        expiresAtEpochMillis = Long.MAX_VALUE
    )

    private val auth = TestAuthRepository().apply {
        sessionState.value = SessionState.Authenticated(session)
    }

    private val teams = TestTeamRepository()
    private val source = MemoryAssignmentDataSource()

    private val repository = DefaultTrainingAssignmentRepository(
        authRepository = auth,
        teamRepository = teams,
        dataSource = source
    )

    private val assignment = TrainingAssignment(
        trainingId = "training-1",
        teamId = ownTeam.id,
        planId = "plan-1",
        athleteIds = listOf(athlete.id)
    )

    @Test
    fun coachCanReadAvailablePlans() = runTest {
        assertEquals(
            source.plans,
            repository.getAvailablePlans()
        )
    }

    @Test
    fun coachCanReadOwnTeamAthletes() = runTest {
        val athletes = repository.getTeamAthletes(ownTeam.id)

        assertEquals(1, athletes.size)
        assertEquals(athlete.id, athletes.first().id)
        assertEquals(athlete.firstName, athletes.first().firstName)
    }

    @Test
    fun validAssignmentIsSaved() = runTest {
        repository.assignTraining(assignment)

        assertEquals(
            listOf(assignment),
            source.savedAssignments
        )
    }

    @Test
    fun duplicateAthleteIdsAreRemovedBeforeSaving() = runTest {
        repository.assignTraining(
            assignment.copy(
                athleteIds = listOf(athlete.id, athlete.id)
            )
        )

        assertEquals(
            listOf(athlete.id),
            source.savedAssignments.single().athleteIds
        )
    }

    @Test
    fun emptyAthleteSelectionIsRejected() = runTest {
        assertEquals(
            TrainingAssignmentError.INVALID_SELECTION,
            failure {
                repository.assignTraining(
                    assignment.copy(athleteIds = emptyList())
                )
            }
        )

        assertTrue(source.savedAssignments.isEmpty())
    }

    @Test
    fun athleteOutsideTeamCannotBeAssigned() = runTest {
        assertEquals(
            TrainingAssignmentError.ACCESS_DENIED,
            failure {
                repository.assignTraining(
                    assignment.copy(
                        athleteIds = listOf("foreign-athlete")
                    )
                )
            }
        )

        assertTrue(source.savedAssignments.isEmpty())
    }

    @Test
    fun unavailablePlanCannotBeAssigned() = runTest {
        assertEquals(
            TrainingAssignmentError.ACCESS_DENIED,
            failure {
                repository.assignTraining(
                    assignment.copy(planId = "foreign-plan")
                )
            }
        )

        assertTrue(source.savedAssignments.isEmpty())
    }

    @Test
    fun coachCannotAssignTrainingToForeignTeam() = runTest {
        teams.teams = listOf(ownTeam, foreignTeam)

        assertEquals(
            TrainingAssignmentError.ACCESS_DENIED,
            failure {
                repository.assignTraining(
                    assignment.copy(teamId = foreignTeam.id)
                )
            }
        )

        assertTrue(source.savedAssignments.isEmpty())
    }

    @Test
    fun athleteCannotAssignTraining() = runTest {
        auth.sessionState.value = SessionState.Authenticated(
            session.copy(
                user = session.user.copy(role = UserRole.ATHLETE)
            )
        )

        assertEquals(
            TrainingAssignmentError.ACCESS_DENIED,
            failure {
                repository.assignTraining(assignment)
            }
        )

        assertTrue(source.savedAssignments.isEmpty())
    }

    @Test
    fun signedOutUserCannotAssignTraining() = runTest {
        auth.sessionState.value = SessionState.SignedOut

        assertEquals(
            TrainingAssignmentError.SESSION_REQUIRED,
            failure {
                repository.assignTraining(assignment)
            }
        )

        assertTrue(source.savedAssignments.isEmpty())
    }

    @Test
    fun expiredSessionCannotAssignTraining() = runTest {
        auth.sessionState.value = SessionState.Authenticated(
            session.copy(expiresAtEpochMillis = 0L)
        )

        assertEquals(
            TrainingAssignmentError.SESSION_REQUIRED,
            failure {
                repository.assignTraining(assignment)
            }
        )

        assertTrue(source.savedAssignments.isEmpty())
    }

    @Test
    fun existingAssignedPlanIsReturned() = runTest {
        source.assignedPlanId = "plan-1"

        assertEquals(
            "plan-1",
            repository.getAssignedPlanId(
                assignment.trainingId,
                assignment.teamId
            )
        )
    }

    @Test
    fun unassignedTrainingReturnsNoPlan() = runTest {
        assertNull(
            repository.getAssignedPlanId(
                assignment.trainingId,
                assignment.teamId
            )
        )
    }

    @Test
    fun alreadyAssignedAthleteIdsAreReturned() = runTest {
        source.assignedIds = listOf(athlete.id)

        assertEquals(
            listOf(athlete.id),
            repository.getAssignedAthleteIds(
                assignment.trainingId
            )
        )
    }

    @Test
    fun signingOutDuringLoadingRejectsResult() = runTest {
        val gate = CompletableDeferred<Unit>()
        source.readGate = gate

        val result = async {
            failure {
                repository.getAvailablePlans()
            }
        }

        testScheduler.runCurrent()

        auth.signOut()
        gate.complete(Unit)

        assertEquals(
            TrainingAssignmentError.SESSION_REQUIRED,
            result.await()
        )
    }

    private suspend fun failure(
        action: suspend () -> Any?
    ): TrainingAssignmentError {
        try {
            action()
            throw AssertionError("Expected assignment error")
        } catch (e: TrainingAssignmentException) {
            return e.error
        }
    }
}

private class MemoryAssignmentDataSource :
    TrainingAssignmentDataSource {

    val plans = listOf(
        TrainingPlan("plan-1", "Trening snage"),
        TrainingPlan("plan-2", "Kondicijski trening")
    )

    val savedAssignments = mutableListOf<TrainingAssignment>()

    var assignedPlanId: String? = null
    var assignedIds: List<String> = emptyList()
    var readGate: CompletableDeferred<Unit>? = null

    override suspend fun getPlans(
        session: AuthSession
    ): List<TrainingPlan> {
        readGate?.await()
        return plans
    }

    override suspend fun getAssignedAthleteIds(
        session: AuthSession,
        trainingId: String
    ): List<String> = assignedIds

    override suspend fun getAssignedPlanId(
        session: AuthSession,
        trainingId: String,
        teamId: String
    ): String? = assignedPlanId

    override suspend fun assignTraining(
        session: AuthSession,
        assignment: TrainingAssignment
    ) {
        savedAssignments.add(assignment)
    }
}
