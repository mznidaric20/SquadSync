package hr.foi.squadsync.ui.plans

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import hr.foi.squadsync.R
import hr.foi.squadsync.domain.plans.SavedTrainingPlan
import hr.foi.squadsync.domain.plans.TrainingPlanError
import hr.foi.squadsync.domain.plans.TrainingPlanException
import hr.foi.squadsync.domain.plans.TrainingPlanRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TrainingPlansUiState(
    val plans: List<SavedTrainingPlan> = emptyList(),
    val selectedPlanId: String? = null,
    val isLoading: Boolean = false,
    val hasLoaded: Boolean = false,
    @StringRes val error: Int? = null
) {
    val selectedPlan: SavedTrainingPlan? get() = plans.firstOrNull { it.id == selectedPlanId }
}

class TrainingPlansViewModel(private val repository: TrainingPlanRepository?) : ViewModel() {
    private val _uiState = MutableStateFlow(TrainingPlansUiState())
    val uiState = _uiState.asStateFlow()
    private var loadJob: Job? = null

    fun loadPlans(force: Boolean = false) {
        val state = _uiState.value
        if (state.isLoading || (state.hasLoaded && !force)) return
        if (repository == null) {
            showError(R.string.training_plan_request_failed)
            return
        }
        _uiState.update { it.copy(isLoading = true, error = null) }
        loadJob = viewModelScope.launch {
            try {
                val plans = repository.getPlans()
                ensureActive()
                _uiState.update {
                    it.copy(plans = plans, isLoading = false, hasLoaded = true,
                        selectedPlanId = it.selectedPlanId?.takeIf { id -> plans.any { plan -> plan.id == id } })
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: TrainingPlanException) {
                ensureActive()
                val message = when (e.error) {
                    TrainingPlanError.SESSION_REQUIRED -> R.string.training_plan_session_required
                    TrainingPlanError.ACCESS_DENIED -> R.string.training_plan_access_denied
                    else -> R.string.training_plan_request_failed
                }
                showError(message, clearPlans = e.error == TrainingPlanError.SESSION_REQUIRED ||
                        e.error == TrainingPlanError.ACCESS_DENIED)
            } catch (e: Exception) {
                ensureActive()
                showError(R.string.training_plan_request_failed)
            }
        }
    }

    fun openPlan(planId: String) {
        val state = _uiState.value
        if (state.isLoading || state.error != null || state.plans.none { it.id == planId }) return
        _uiState.update { it.copy(selectedPlanId = planId) }
    }

    fun closePlan() {
        _uiState.update { it.copy(selectedPlanId = null) }
    }

    fun onScreenClosed() {
        loadJob?.cancel()
        loadJob = null
        _uiState.value = TrainingPlansUiState()
    }

    private fun showError(@StringRes message: Int, clearPlans: Boolean = false) {
        _uiState.update {
            // Gubitak pristupa uklanja i naziv prethodno otvorenog plana.
            if (clearPlans) TrainingPlansUiState(error = message)
            else it.copy(isLoading = false, hasLoaded = false, error = message)
        }
    }
}
