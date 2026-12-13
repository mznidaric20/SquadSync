package hr.foi.squadsync.ui.trainings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import hr.foi.squadsync.domain.trainings.TrainingAssignment
import hr.foi.squadsync.domain.trainings.TrainingAssignmentError
import hr.foi.squadsync.domain.trainings.TrainingAssignmentException
import hr.foi.squadsync.domain.trainings.TrainingAssignmentRepository
import hr.foi.squadsync.domain.trainings.TrainingParticipant
import hr.foi.squadsync.domain.trainings.TrainingPlan
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AssignTrainingUiState(
    val plans: List<TrainingPlan> = emptyList(),
    val athletes: List<TrainingParticipant> = emptyList(),
    val selectedPlanId: String? = null,
    val assignedPlanId: String? = null,
    val selectedAthleteIds: Set<String> = emptySet(),
    val assignedAthleteIds: Set<String> = emptySet(),
    val isLoading: Boolean = false,
    val hasLoadedData: Boolean = false,
    val isSaving: Boolean = false,
    val isSuccess: Boolean = false,
    val error: TrainingAssignmentError? = null
) {
    val canAssign: Boolean
        get() = hasLoadedData &&
                selectedPlanId != null &&
                selectedAthleteIds.isNotEmpty() &&
                !isLoading &&
                !isSaving &&
                !isSuccess

    val allAthletesSelected: Boolean
        get() {
            val available = athletes.filter {
                it.id !in assignedAthleteIds
            }

            return available.isNotEmpty() &&
                    available.all { it.id in selectedAthleteIds }
        }
}

class AssignTrainingViewModel(
    private val repository: TrainingAssignmentRepository,
    private val trainingId: String,
    private val teamId: String
) : ViewModel() {

    private val _uiState =
        MutableStateFlow(AssignTrainingUiState())

    val uiState = _uiState.asStateFlow()

    init {
        loadData()
    }

    fun loadData() {
        if (
            _uiState.value.isLoading ||
            _uiState.value.isSaving ||
            _uiState.value.isSuccess
        ) return

        _uiState.update {
            it.copy(
                isLoading = true,
                hasLoadedData = false,
                error = null
            )
        }

        viewModelScope.launch {

            try {
                val plans = repository.getAvailablePlans()
                val athletes = repository.getTeamAthletes(teamId)
                val assignedIds =
                    repository.getAssignedAthleteIds(trainingId)
                val assignedPlanId =
                    repository.getAssignedPlanId(trainingId, teamId)

                _uiState.update {
                    it.copy(
                        plans = plans,
                        athletes = athletes,
                        assignedPlanId = assignedPlanId,
                        selectedPlanId = assignedPlanId,
                        selectedAthleteIds = emptySet(),
                        assignedAthleteIds = assignedIds.toSet(),
                        isLoading = false,
                        hasLoadedData = true
                    )
                }

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = resolveError(e)
                    )
                }
            }
        }
    }

    fun selectPlan(planId: String) {
        _uiState.update { state ->
            if (
                state.isLoading ||
                state.isSaving ||
                state.isSuccess ||
                state.assignedPlanId != null ||
                state.plans.none { it.id == planId }
            ) {
                state
            } else {
                state.copy(
                    selectedPlanId = planId,
                    error = null
                )
            }
        }
    }

    fun toggleAthlete(athleteId: String) {
        _uiState.update { state ->
            if (
                state.isLoading ||
                state.isSaving ||
                state.isSuccess ||
                athleteId in state.assignedAthleteIds ||
                state.athletes.none { it.id == athleteId }
            ) {
                state
            } else {
                val selected = state.selectedAthleteIds

                state.copy(
                    selectedAthleteIds =
                        if (athleteId in selected) {
                            selected - athleteId
                        } else {
                            selected + athleteId
                        },
                    error = null
                )
            }
        }
    }

    fun toggleAllAthletes() {
        _uiState.update { state ->
            if (
                state.isLoading ||
                state.isSaving ||
                state.isSuccess
            ) {
                state
            } else {
                state.copy(
                    selectedAthleteIds =
                        if (state.allAthletesSelected) {
                            emptySet()
                        } else {
                            state.athletes
                                .map { it.id }
                                .toSet() -
                                    state.assignedAthleteIds
                        },
                    error = null
                )
            }
        }
    }

    fun assignTraining() {
        val state = _uiState.value
        val planId = state.selectedPlanId ?: return

        if (!state.canAssign) return

        _uiState.update {
            it.copy(isSaving = true, error = null)
        }

        viewModelScope.launch {
            try {
                repository.assignTraining(
                    TrainingAssignment(
                        trainingId = trainingId,
                        teamId = teamId,
                        planId = planId,
                        athleteIds =
                            state.selectedAthleteIds.toList()
                    )
                )

                _uiState.update {
                    it.copy(
                        isSaving = false,
                        isSuccess = true,
                        assignedAthleteIds =
                            it.assignedAthleteIds +
                                    state.selectedAthleteIds,
                        selectedAthleteIds = emptySet()
                    )
                }

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        error = resolveError(e)
                    )
                }
            }
        }
    }

    private fun resolveError(
        exception: Exception
    ): TrainingAssignmentError {
        return (exception as? TrainingAssignmentException)
            ?.error ?: TrainingAssignmentError.DATA_UNAVAILABLE
    }
}
