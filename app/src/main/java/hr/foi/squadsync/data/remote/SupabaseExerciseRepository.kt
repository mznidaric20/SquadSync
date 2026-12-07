package hr.foi.squadsync.data.remote

import hr.foi.squadsync.domain.auth.AuthRepository
import hr.foi.squadsync.domain.auth.SessionState
import hr.foi.squadsync.domain.auth.UserRole
import hr.foi.squadsync.domain.exercises.CreateExerciseRequest
import hr.foi.squadsync.domain.exercises.Exercise
import hr.foi.squadsync.domain.exercises.ExerciseRepository
import hr.foi.squadsync.domain.validation.ExerciseValidator
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns

class SupabaseExerciseRepository(
    private val client: SupabaseClient,
    private val authRepository: AuthRepository
) : ExerciseRepository {

    override suspend fun createExercise(
        request: CreateExerciseRequest
    ): Exercise {

        ExerciseValidator.validate(request)?.let {
            throw IllegalArgumentException(it.name)
        }

        val trainerId = requireTrainer(request.trainerId)

        val newExercise = NovaVjezbaRow(
            trener_id = trainerId,
            naziv = request.name.trim(),
            serije = request.sets,
            ponavljanja = request.repetitions,
            opterecenje_kg = request.weightKg
        )

        return client.from("vjezbe")
            .insert(newExercise) {
                select(columns = EXERCISE_COLUMNS)
            }
            .decodeSingle<VjezbaRow>()
            .toExercise()
    }

    override suspend fun getExercises(
        trainerId: String
    ): List<Exercise> {

        val userId = requireTrainer(trainerId)

        return client.from("vjezbe")
            .select(columns = EXERCISE_COLUMNS) {
                filter {
                    eq("trener_id", userId)
                }
            }
            .decodeList<VjezbaRow>()
            .map { it.toExercise() }
            .sortedBy { it.name.lowercase() }
    }

    private suspend fun requireTrainer(
        trainerId: String
    ): String {

        val session = (
                authRepository.sessionState.value
                        as? SessionState.Authenticated
                )?.session
            ?: throw IllegalStateException(
                "Potrebna je prijava."
            )

        if (session.user.role != UserRole.COACH) {
            throw IllegalStateException(
                "Pristup je dozvoljen samo trenerima."
            )
        }

        client.auth.awaitInitialization()

        val userId = client.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException(
                "Supabase sesija nije dostupna."
            )

        if (userId != session.user.id ||
            userId != trainerId
        ) {
            throw IllegalStateException(
                "Neispravan identitet trenera."
            )
        }

        return userId
    }

    private fun VjezbaRow.toExercise() = Exercise(
        id = id,
        trainerId = trener_id,
        name = naziv,
        sets = serije,
        repetitions = ponavljanja,
        weightKg = opterecenje_kg
    )

    private companion object {
        val EXERCISE_COLUMNS = Columns.list(
            "id",
            "trener_id",
            "naziv",
            "serije",
            "ponavljanja",
            "opterecenje_kg"
        )
    }
}