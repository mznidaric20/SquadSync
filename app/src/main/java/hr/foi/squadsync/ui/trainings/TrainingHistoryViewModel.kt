package hr.foi.squadsync.ui.trainings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import hr.foi.squadsync.domain.trainings.AssignedTrainingError
import hr.foi.squadsync.domain.trainings.AssignedTrainingException
import hr.foi.squadsync.domain.trainings.TrainingHistoryEntry
import hr.foi.squadsync.domain.trainings.TrainingHistoryRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface TrainingHistoryUiState {
    data object Loading : TrainingHistoryUiState
    data class Content(val entries: List<TrainingHistoryEntry>) : TrainingHistoryUiState
    data class Error(val reason: AssignedTrainingError) : TrainingHistoryUiState
}

class TrainingHistoryViewModel(
    private val repository: TrainingHistoryRepository?
) : ViewModel() {
    private val state = MutableStateFlow<TrainingHistoryUiState>(TrainingHistoryUiState.Loading)
    val uiState = state.asStateFlow()
    private var request: Job? = null

    fun onScreenOpened() {
        if (request == null) reload()
    }

    fun reload() {
        if (request?.isActive == true) return
        state.value = TrainingHistoryUiState.Loading
        request = viewModelScope.launch {
            val result = try {
                TrainingHistoryUiState.Content(checkNotNull(repository).getTrainingHistory())
            } catch (e: AssignedTrainingException) {
                TrainingHistoryUiState.Error(e.error)
            } catch (_: Exception) {
                TrainingHistoryUiState.Error(AssignedTrainingError.DATA_UNAVAILABLE)
            }
            // A repository timeout can leave this job active. Only publish while still on screen.
            ensureActive()
            state.value = result
        }
    }

    fun clear() {
        request?.cancel()
        request = null
        state.value = TrainingHistoryUiState.Loading
    }
}
