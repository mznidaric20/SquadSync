package hr.foi.squadsync.ui.plans

import androidx.annotation.StringRes
import hr.foi.squadsync.domain.plans.PlanExercise
import hr.foi.squadsync.domain.plans.PlanExerciseItem

data class TrainingPlanUiState(
    val name: String = "",
    val availableExercises: List<PlanExercise> = emptyList(),
    val selectedExercises: List<PlanExerciseItem> = emptyList(),
    val isLoading: Boolean = false,
    val hasLoaded: Boolean = false,
    @StringRes val error: Int? = null,
    val isSaving: Boolean = false,
    @StringRes val saveError: Int? = null,
    val savedPlanId: String? = null
) {
    val canSave: Boolean
        get() = hasLoaded && error == null && !isLoading && !isSaving && savedPlanId == null
}
