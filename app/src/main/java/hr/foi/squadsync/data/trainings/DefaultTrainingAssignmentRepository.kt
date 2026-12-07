package hr.foi.squadsync.data.trainings

import hr.foi.squadsync.domain.auth.AuthRepository
import hr.foi.squadsync.domain.auth.AuthSession
import hr.foi.squadsync.domain.auth.SessionState
import hr.foi.squadsync.domain.auth.UserRole
import hr.foi.squadsync.domain.teams.TeamRepository
import hr.foi.squadsync.domain.teams.TeamError
import hr.foi.squadsync.domain.teams.TeamException
import hr.foi.squadsync.domain.trainings.TrainingAssignment
import hr.foi.squadsync.domain.trainings.TrainingAssignmentError
import hr.foi.squadsync.domain.trainings.TrainingAssignmentException
import hr.foi.squadsync.domain.trainings.TrainingAssignmentRepository
import hr.foi.squadsync.domain.trainings.TrainingParticipant
import hr.foi.squadsync.domain.trainings.TrainingPlan
import kotlinx.coroutines.CancellationException

class DefaultTrainingAssignmentRepository(
    private val authRepository: AuthRepository,
    private val teamRepository: TeamRepository,
    private val dataSource: TrainingAssignmentDataSource
) : TrainingAssignmentRepository {

    override suspend fun getAvailablePlans(): List<TrainingPlan> =
        withCoach { session ->
            dataSource.getPlans(session)
        }

    override suspend fun getTeamAthletes(
        teamId: String
    ): List<TrainingParticipant> = withCoach { session ->

        val roster = teamRepository.getRoster(teamId)

        if (roster.team.coachId != session.user.id) {
            throw TrainingAssignmentException(
                TrainingAssignmentError.ACCESS_DENIED
            )
        }

        roster.members.map {
            TrainingParticipant(
                id = it.id,
                firstName = it.firstName,
                lastName = it.lastName
            )
        }
    }

    override suspend fun getAssignedAthleteIds(
        trainingId: String
    ): List<String> = withCoach { session ->
        dataSource.getAssignedAthleteIds(session, trainingId)
    }

    override suspend fun getAssignedPlanId(
        trainingId: String,
        teamId: String
    ): String? = withCoach { session ->
        dataSource.getAssignedPlanId(
            session,
            trainingId,
            teamId
        )
    }

    override suspend fun assignTraining(
        assignment: TrainingAssignment
    ) = withCoach { session ->

        if (
            assignment.trainingId.isBlank() ||
            assignment.teamId.isBlank() ||
            assignment.planId.isBlank() ||
            assignment.athleteIds.isEmpty()
        ) {
            throw TrainingAssignmentException(
                TrainingAssignmentError.INVALID_SELECTION
            )
        }

        val roster = teamRepository.getRoster(assignment.teamId)

        if (roster.team.coachId != session.user.id) {
            throw TrainingAssignmentException(
                TrainingAssignmentError.ACCESS_DENIED
            )
        }

        val allowedIds = roster.members.map { it.id }.toSet()
        val selectedIds = assignment.athleteIds.distinct()

        if (selectedIds.any { it !in allowedIds }) {
            throw TrainingAssignmentException(
                TrainingAssignmentError.ACCESS_DENIED
            )
        }

        val plans = dataSource.getPlans(session)

        if (plans.none { it.id == assignment.planId }) {
            throw TrainingAssignmentException(
                TrainingAssignmentError.ACCESS_DENIED
            )
        }

        val current = requireCoach()

        if (
            current.user.id != session.user.id ||
            current.accessToken != session.accessToken
        ) {
            throw TrainingAssignmentException(
                TrainingAssignmentError.SESSION_REQUIRED
            )
        }

        dataSource.assignTraining(
            session,
            assignment.copy(athleteIds = selectedIds)
        )
    }

    private fun requireCoach(): AuthSession {
        val session =
            (authRepository.sessionState.value
                    as? SessionState.Authenticated)?.session
                ?: throw TrainingAssignmentException(
                    TrainingAssignmentError.SESSION_REQUIRED
                )

        if (session.accessToken.isBlank() ||
            session.isExpired(System.currentTimeMillis())
        ) {
            throw TrainingAssignmentException(
                TrainingAssignmentError.SESSION_REQUIRED
            )
        }

        if (session.user.role != UserRole.COACH) {
            throw TrainingAssignmentException(
                TrainingAssignmentError.ACCESS_DENIED
            )
        }

        return session
    }

    private suspend fun <T> withCoach(
        action: suspend (AuthSession) -> T
    ): T {
        try {
            val session = requireCoach()
            val result = action(session)
            val current = requireCoach()
            if (
                current.user.id != session.user.id ||
                current.accessToken != session.accessToken
            ) {
                throw TrainingAssignmentException(
                    TrainingAssignmentError.SESSION_REQUIRED
                )
            }
            return result
        } catch (e: CancellationException) {
            throw e
        } catch (e: TrainingAssignmentException) {
            throw e
        } catch (e: TeamException) {
            val error = when (e.error) {
                TeamError.SESSION_REQUIRED ->
                    TrainingAssignmentError.SESSION_REQUIRED

                TeamError.ACCESS_DENIED, TeamError.NOT_FOUND ->
                    TrainingAssignmentError.ACCESS_DENIED

                TeamError.DATA_UNAVAILABLE ->
                    TrainingAssignmentError.DATA_UNAVAILABLE
            }

            throw TrainingAssignmentException(error, e)
        } catch (e: Exception) {
            throw TrainingAssignmentException(
                TrainingAssignmentError.DATA_UNAVAILABLE,
                e
            )
        }
    }
}