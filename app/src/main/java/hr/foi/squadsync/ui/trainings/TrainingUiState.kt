package hr.foi.squadsync.ui.trainings

import androidx.annotation.StringRes
import hr.foi.squadsync.R
import hr.foi.squadsync.domain.trainings.TrainingError
import java.time.LocalDate
import java.time.LocalTime

data class CreateTrainingUiState(
    val date: LocalDate? = null,
    val time: LocalTime? = null,
    val isSaving: Boolean = false,
    val isCreated: Boolean = false,
    @StringRes val error: Int? = null
)

@StringRes
internal fun trainingErrorMessageRes(error: TrainingError): Int = when (error) {
    TrainingError.SESSION_REQUIRED -> R.string.training_session_required
    TrainingError.ACCESS_DENIED -> R.string.training_access_denied
    TrainingError.INVALID_TIME -> R.string.training_invalid_time
    TrainingError.DATA_UNAVAILABLE -> R.string.training_data_unavailable
}
