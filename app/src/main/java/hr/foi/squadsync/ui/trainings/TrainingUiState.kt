package hr.foi.squadsync.ui.trainings

import java.time.LocalDate
import java.time.LocalTime

data class CreateTrainingUiState(
    val date: LocalDate? = null,
    val time: LocalTime? = null,
    val isSaving: Boolean = false,
    val isCreated: Boolean = false,
    val error: String? = null
)
