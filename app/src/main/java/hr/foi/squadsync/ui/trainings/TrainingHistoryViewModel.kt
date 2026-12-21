package hr.foi.squadsync.ui.trainings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import hr.foi.squadsync.domain.trainings.AssignedTrainingError
import hr.foi.squadsync.domain.trainings.AssignedTrainingException
import hr.foi.squadsync.domain.trainings.TrainingHistoryEntry
import hr.foi.squadsync.domain.trainings.TrainingHistoryExercise
import hr.foi.squadsync.domain.trainings.TrainingHistoryRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface TrainingHistoryUiState {
    data object Loading : TrainingHistoryUiState
    data class Content(
        val entries: List<TrainingHistoryEntry>,
        val details: TrainingHistoryDetails? = null
    ) : TrainingHistoryUiState
    data class Error(val reason: AssignedTrainingError) : TrainingHistoryUiState
}

data class TrainingHistoryDetails(
    val entry: TrainingHistoryEntry,
    val exercises: List<TrainingHistoryExercise>? = null,
    val error: AssignedTrainingError? = null
)

class TrainingHistoryViewModel(
    private val repository: TrainingHistoryRepository?
) : ViewModel() {
    private val state = MutableStateFlow<TrainingHistoryUiState>(TrainingHistoryUiState.Loading)
    val uiState = state.asStateFlow()
    private var request: Job? = null
    private var detailRequest: Job? = null

    fun onScreenOpened() {
        if (request == null) reload()
    }

    fun reload() {
        if (request?.isActive == true || (state.value as? TrainingHistoryUiState.Content)?.details != null) return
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

    fun openDetails(trainingId: String) {
        val content = state.value as? TrainingHistoryUiState.Content ?: return
        val entry = content.entries.firstOrNull { it.id == trainingId } ?: return
        if (content.details != null && content.details.error == null) return
        val loading = TrainingHistoryDetails(entry)
        state.value = content.copy(details = loading)
        detailRequest = viewModelScope.launch {
            val details = try {
                loading.copy(exercises = checkNotNull(repository).getHistoryExercises(trainingId))
            } catch (e: AssignedTrainingException) {
                loading.copy(error = e.error)
            } catch (_: Exception) {
                loading.copy(error = AssignedTrainingError.DATA_UNAVAILABLE)
            }
            ensureActive()
            state.value = content.copy(details = details)
        }
    }

    fun closeDetails() {
        val content = state.value as? TrainingHistoryUiState.Content ?: return
        detailRequest?.cancel()
        detailRequest = null
        state.value = content.copy(details = null)
    }

    fun clear() {
        detailRequest?.cancel()
        detailRequest = null
        request?.cancel()
        request = null
        state.value = TrainingHistoryUiState.Loading
    }
}
