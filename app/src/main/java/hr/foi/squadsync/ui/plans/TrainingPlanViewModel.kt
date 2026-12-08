package hr.foi.squadsync.ui.plans

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import hr.foi.squadsync.R
import hr.foi.squadsync.domain.plans.PlanExerciseError
import hr.foi.squadsync.domain.plans.PlanExerciseException
import hr.foi.squadsync.domain.plans.PlanExerciseItem
import hr.foi.squadsync.domain.plans.PlanExerciseRepository
import hr.foi.squadsync.domain.plans.SaveTrainingPlanRequest
import hr.foi.squadsync.domain.plans.TrainingPlanError
import hr.foi.squadsync.domain.plans.TrainingPlanException
import hr.foi.squadsync.domain.plans.TrainingPlanRepository
import hr.foi.squadsync.domain.validation.TrainingPlanValidator
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class TrainingPlanViewModel(
    private val repository: PlanExerciseRepository?,
    private val planRepository: TrainingPlanRepository? = null
) : ViewModel() {
    private val _uiState = MutableStateFlow(TrainingPlanUiState())
    val uiState = _uiState.asStateFlow()
    private var loadJob: Job? = null
    private var saveJob: Job? = null
    private var nextItemId = 1L
    private var draftId: String? = null

    fun onNameChange(value: String) {
        if (_uiState.value.isSaving || _uiState.value.savedPlanId != null) return
        if (value == _uiState.value.name) return
        draftId = null
        _uiState.update { it.copy(name = value, saveError = null) }
    }

    fun loadExercises(force: Boolean = false) {
        val state = _uiState.value
        if (state.isSaving || state.isLoading || (state.hasLoaded && !force)) return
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
        if (state.isSaving || state.savedPlanId != null || state.isLoading || state.error != null) return
        val exercise = state.availableExercises.firstOrNull { it.id == exerciseId } ?: return
        val item = PlanExerciseItem(nextItemId++, exercise)
        draftId = null
        _uiState.update { it.copy(selectedExercises = it.selectedExercises + item, saveError = null) }
    }

    fun removeExercise(itemId: Long) {
        if (_uiState.value.isSaving || _uiState.value.savedPlanId != null) return
        draftId = null
        _uiState.update {
            it.copy(selectedExercises = it.selectedExercises.filterNot { item -> item.itemId == itemId }, saveError = null)
        }
    }

    fun savePlan() {
        val state = _uiState.value
        if (state.isSaving || state.isLoading || state.savedPlanId != null) return
        val request = SaveTrainingPlanRequest(
            id = draftId ?: UUID.randomUUID().toString().also { draftId = it },
            name = state.name.trim(),
            exercises = state.selectedExercises.map { it.exercise }
        )
        val validationError = TrainingPlanValidator.validate(request)
        if (validationError != null) {
            _uiState.update { it.copy(saveError = messageFor(validationError)) }
            return
        }
        if (planRepository == null) {
            _uiState.update { it.copy(saveError = R.string.training_plan_storage_unavailable) }
            return
        }

        _uiState.update { it.copy(isSaving = true, saveError = null) }
        saveJob = viewModelScope.launch {
            try {
                // Ponovni pokusaj istog nacrta salje isti ID kako se plan ne bi udvostrucio.
                val planId = planRepository.savePlan(request)
                ensureActive()
                _uiState.update { it.copy(isSaving = false, savedPlanId = planId) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: TrainingPlanException) {
                ensureActive()
                _uiState.update { it.copy(isSaving = false, saveError = messageFor(e.error)) }
            } catch (e: Exception) {
                ensureActive()
                _uiState.update { it.copy(isSaving = false, saveError = R.string.training_plan_request_failed) }
            }
        }
    }

    fun onScreenClosed() {
        loadJob?.cancel()
        loadJob = null
        saveJob?.cancel()
        saveJob = null
        draftId = null
        nextItemId = 1L
        _uiState.value = TrainingPlanUiState()
    }

    private fun showLoadError(@StringRes message: Int) {
        _uiState.update {
            it.copy(availableExercises = emptyList(), isLoading = false, hasLoaded = false, error = message)
        }
    }

    private fun messageFor(error: TrainingPlanError): Int = when (error) {
        TrainingPlanError.NAME_REQUIRED -> R.string.training_plan_name_required
        TrainingPlanError.EXERCISES_REQUIRED -> R.string.training_plan_exercises_required
        TrainingPlanError.INVALID_PARAMETERS -> R.string.training_plan_invalid_parameters
        TrainingPlanError.SESSION_REQUIRED -> R.string.training_plan_session_required
        TrainingPlanError.ACCESS_DENIED -> R.string.training_plan_access_denied
        TrainingPlanError.DATA_UNAVAILABLE -> R.string.training_plan_request_failed
    }
}
