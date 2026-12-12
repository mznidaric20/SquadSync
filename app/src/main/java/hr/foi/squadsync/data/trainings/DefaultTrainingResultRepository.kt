package hr.foi.squadsync.data.trainings

import hr.foi.squadsync.domain.auth.AuthRepository
import hr.foi.squadsync.domain.auth.AuthSession
import hr.foi.squadsync.domain.auth.SessionState
import hr.foi.squadsync.domain.auth.UserRole
import hr.foi.squadsync.domain.trainings.ExerciseResultValues
import hr.foi.squadsync.domain.trainings.TrainingExerciseResult
import hr.foi.squadsync.domain.trainings.TrainingResultError
import hr.foi.squadsync.domain.trainings.TrainingResultException
import hr.foi.squadsync.domain.trainings.TrainingResultRepository
import hr.foi.squadsync.domain.validation.TrainingResultValidator
import kotlinx.coroutines.CancellationException

class DefaultTrainingResultRepository(
    private val authRepository: AuthRepository,
    private val dataSource: TrainingResultDataSource
) : TrainingResultRepository {
    override suspend fun getResults(trainingId: String): List<TrainingExerciseResult> =
        withAthlete(trainingId) { session ->
            dataSource.getResults(session, trainingId)
        }

    override suspend fun saveResults(
        trainingId: String,
        resultsByPlanItemId: Map<String, ExerciseResultValues>
    ): List<TrainingExerciseResult> = withAthlete(trainingId) { session ->
        val entries = resultsByPlanItemId.toMap()
        if (entries.isEmpty() || entries.any { (planItemId, values) ->
                planItemId.isBlank() || values == ExerciseResultValues() ||
                    TrainingResultValidator.validate(values) != null
            }
        ) {
            throw TrainingResultException(TrainingResultError.INVALID_PARAMETERS)
        }
        val saved = dataSource.saveResults(session, trainingId, entries)
        if (saved.map { it.planItemId }.toSet() != entries.keys) {
            throw TrainingResultException(TrainingResultError.DATA_UNAVAILABLE)
        }
        saved
    }

    private suspend fun withAthlete(
        trainingId: String,
        action: suspend (AuthSession) -> List<TrainingExerciseResult>
    ): List<TrainingExerciseResult> {
        try {
            val session = requireAthlete()
            if (trainingId.isBlank()) {
                throw TrainingResultException(TrainingResultError.INVALID_PARAMETERS)
            }
            val results = action(session)
            val current = requireAthlete()
            if (current.user.id != session.user.id || current.accessToken != session.accessToken) {
                throw TrainingResultException(TrainingResultError.SESSION_REQUIRED)
            }
            if (results.any { it.trainingId != trainingId || it.athleteId != session.user.id } ||
                results.distinctBy { it.planItemId }.size != results.size
            ) {
                throw TrainingResultException(TrainingResultError.DATA_UNAVAILABLE)
            }
            return results
        } catch (e: CancellationException) {
            throw e
        } catch (e: TrainingResultException) {
            throw e
        } catch (e: Exception) {
            throw TrainingResultException(TrainingResultError.DATA_UNAVAILABLE, e)
        }
    }

    private fun requireAthlete(): AuthSession {
        val session = (authRepository.sessionState.value as? SessionState.Authenticated)?.session
            ?: throw TrainingResultException(TrainingResultError.SESSION_REQUIRED)
        if (session.accessToken.isBlank() || session.isExpired(System.currentTimeMillis())) {
            throw TrainingResultException(TrainingResultError.SESSION_REQUIRED)
        }
        if (session.user.role != UserRole.ATHLETE) {
            throw TrainingResultException(TrainingResultError.ACCESS_DENIED)
        }
        return session
    }
}
