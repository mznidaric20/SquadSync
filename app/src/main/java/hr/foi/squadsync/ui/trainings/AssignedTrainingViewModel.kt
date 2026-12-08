package hr.foi.squadsync.ui.trainings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import hr.foi.squadsync.domain.trainings.AssignedTraining
import hr.foi.squadsync.domain.trainings.AssignedTrainingError
import hr.foi.squadsync.domain.trainings.AssignedTrainingException
import hr.foi.squadsync.domain.trainings.AssignedTrainingRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancelChildren

data class AssignedTrainingUiState(
    val trainings: List<AssignedTraining> = emptyList(),
    val isLoading: Boolean = false,
    val error: AssignedTrainingError? = null,
    val selectedTrainingId: String? = null
) {
    val selectedTraining: AssignedTraining?
        get() = trainings.firstOrNull {
            it.id == selectedTrainingId
        }
}

class AssignedTrainingViewModel(
    private val repository: AssignedTrainingRepository
) : ViewModel() {

    private val _uiState =
        MutableStateFlow(AssignedTrainingUiState())

    val uiState = _uiState.asStateFlow()

    private var screenOpened = false

    fun onScreenOpened() {
        if (screenOpened) return

        screenOpened = true
        loadTrainings()
    }

    fun loadTrainings() {
        if (_uiState.value.isLoading) return

        _uiState.update {
            it.copy(
                isLoading = true,
                error = null
            )
        }

        viewModelScope.launch {
            try {
                val trainings =
                    repository.getAssignedTrainings()

                _uiState.update { state ->
                    state.copy(
                        trainings = trainings,
                        isLoading = false,
                        error = null,
                        selectedTrainingId =
                            state.selectedTrainingId?.takeIf { id ->
                                trainings.any { it.id == id }
                            }
                    )
                }

            } catch (e: CancellationException) {
                throw e

            } catch (e: AssignedTrainingException) {
                showError(e.error)

            } catch (e: Exception) {
                showError(
                    AssignedTrainingError.DATA_UNAVAILABLE
                )
            }
        }
    }

    fun openTraining(trainingId: String) {
        _uiState.update { state ->
            if (state.trainings.any { it.id == trainingId }) {
                state.copy(
                    selectedTrainingId = trainingId
                )
            } else {
                state
            }
        }
    }

    fun closeTraining() {
        _uiState.update {
            it.copy(selectedTrainingId = null)
        }
    }

    fun clear() {
        viewModelScope.coroutineContext.cancelChildren()
        screenOpened = false
        _uiState.value = AssignedTrainingUiState()
    }

    private fun showError(error: AssignedTrainingError) {
        _uiState.update {
            it.copy(
                trainings = emptyList(),
                isLoading = false,
                error = error,
                selectedTrainingId = null
            )
        }
    }
}
