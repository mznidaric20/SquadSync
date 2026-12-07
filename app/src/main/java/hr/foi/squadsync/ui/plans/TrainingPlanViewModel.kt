package hr.foi.squadsync.ui.plans

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import hr.foi.squadsync.R
import hr.foi.squadsync.domain.plans.PlanExerciseError
import hr.foi.squadsync.domain.plans.PlanExerciseException
import hr.foi.squadsync.domain.plans.PlanExerciseItem
import hr.foi.squadsync.domain.plans.PlanExerciseRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class TrainingPlanViewModel(private val repository: PlanExerciseRepository?) : ViewModel() {
    private val _uiState = MutableStateFlow(TrainingPlanUiState())
    val uiState = _uiState.asStateFlow()
    private var loadJob: Job? = null
    private var nextItemId = 1L

    fun onNameChange(value: String) {
        _uiState.update { it.copy(name = value) }
    }

    fun loadExercises(force: Boolean = false) {
        val state = _uiState.value
        if (state.isLoading || (state.hasLoaded && !force)) return
        if (repository == null) {
            showLoadError(R.string.training_plan_data_unavailable)
            return
        }

        _uiState.update { it.copy(isLoading = true, error = null) }
        loadJob = viewModelScope.launch {
            try {
                val exercises = repository.getExercises()
                ensureActive()
                _uiState.update {
                    it.copy(availableExercises = exercises, isLoading = false, hasLoaded = true)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: PlanExerciseException) {
                ensureActive()
                val message = when (e.error) {
                    PlanExerciseError.SESSION_REQUIRED -> R.string.training_plan_session_required
                    PlanExerciseError.ACCESS_DENIED -> R.string.training_plan_access_denied
                    PlanExerciseError.DATA_UNAVAILABLE -> R.string.training_plan_data_unavailable
                }
                showLoadError(message)
            } catch (e: Exception) {
                ensureActive()
                showLoadError(R.string.training_plan_data_unavailable)
            }
        }
    }

    fun addExercise(exerciseId: String) {
        val state = _uiState.value
        if (state.isLoading || state.error != null) return
        val exercise = state.availableExercises.firstOrNull { it.id == exerciseId } ?: return
        val item = PlanExerciseItem(nextItemId++, exercise)
        _uiState.update { it.copy(selectedExercises = it.selectedExercises + item) }
    }

    fun removeExercise(itemId: Long) {
        _uiState.update {
            it.copy(selectedExercises = it.selectedExercises.filterNot { item -> item.itemId == itemId })
        }
    }

    fun onScreenClosed() {
        loadJob?.cancel()
        loadJob = null
        nextItemId = 1L
        _uiState.value = TrainingPlanUiState()
    }

    private fun showLoadError(@StringRes message: Int) {
        _uiState.update {
            it.copy(availableExercises = emptyList(), isLoading = false, hasLoaded = false, error = message)
        }
    }
}
