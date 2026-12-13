package hr.foi.squadsync.domain.plans

// Vjezba iz trenerove zbirke, zajedno sa zadanim parametrima.
data class PlanExercise(
    val id: String,
    val name: String,
    val sets: Int? = null,
    val repetitions: Int? = null,
    val weightKg: Double? = null
)

// Svako dodavanje je posebna stavka, pa se ista vjezba moze ponoviti u planu.
data class PlanExerciseItem(
    val itemId: Long,
    val exercise: PlanExercise
)
