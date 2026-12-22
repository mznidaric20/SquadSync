package hr.foi.squadsync.ui.trainings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import hr.foi.squadsync.domain.trainings.Training
import hr.foi.squadsync.domain.trainings.TrainingError
import hr.foi.squadsync.domain.trainings.TrainingException
import hr.foi.squadsync.domain.trainings.TrainingRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TrainingScheduleUiState(
    val trainings: List<Training> = emptyList(),
    val includePast: Boolean = false,
    val isLoading: Boolean = true,
    val error: TrainingError? = null
)

class TrainingScheduleViewModel(
    private val repository: TrainingRepository?,
    private val teamId: String
) : ViewModel() {
    private val state = MutableStateFlow(TrainingScheduleUiState())
    val uiState = state.asStateFlow()
    private var request: Job? = null

    fun refresh() {
        request?.cancel()
        val includePast = state.value.includePast
        state.update { it.copy(trainings = emptyList(), isLoading = true, error = null) }
        val trainingRepository = repository
        if (trainingRepository == null) {
            state.update { it.copy(isLoading = false, error = TrainingError.DATA_UNAVAILABLE) }
            return
        }
        request = viewModelScope.launch {
            try {
                val trainings = trainingRepository.getTrainings(teamId, includePast)
                currentCoroutineContext().ensureActive()
                state.update { it.copy(trainings = trainings, isLoading = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                val error = (e as? TrainingException)?.error ?: TrainingError.DATA_UNAVAILABLE
                state.update { it.copy(trainings = emptyList(), isLoading = false, error = error) }
            }
        }
    }

    fun includePastTrainings(include: Boolean) {
        if (state.value.includePast == include) return
        state.update { it.copy(includePast = include) }
        refresh()
    }

    fun onScreenClosed() {
        request?.cancel()
        state.update { it.copy(trainings = emptyList(), isLoading = true, error = null) }
    }
}
