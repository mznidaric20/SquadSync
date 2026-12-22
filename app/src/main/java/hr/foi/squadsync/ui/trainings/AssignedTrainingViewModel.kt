package hr.foi.squadsync.ui.trainings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import hr.foi.squadsync.domain.records.PersonalRecordException
import hr.foi.squadsync.domain.records.PersonalRecordRepository
import hr.foi.squadsync.domain.trainings.AssignedTraining
import hr.foi.squadsync.domain.trainings.AssignedTrainingError
import hr.foi.squadsync.domain.trainings.AssignedTrainingException
import hr.foi.squadsync.domain.trainings.AssignedTrainingRepository
import hr.foi.squadsync.domain.trainings.TrainingExerciseResult
import hr.foi.squadsync.domain.trainings.TrainingResultError
import hr.foi.squadsync.domain.trainings.TrainingResultException
import hr.foi.squadsync.domain.trainings.TrainingResultRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancelChildren

data class AssignedTrainingUiState(
    val trainings: List<AssignedTraining> = emptyList(),
    val isLoading: Boolean = false,
    val error: AssignedTrainingError? = null,
    val selectedTrainingId: String? = null,
    val trainingResult: TrainingResultUiState? = null
) {
    val selectedTraining: AssignedTraining?
        get() = trainings.firstOrNull {
            it.id == selectedTrainingId
        }
}

class AssignedTrainingViewModel(
    private val repository: AssignedTrainingRepository,
    private val trainingResultRepository: TrainingResultRepository? = null,
    private val personalRecordRepository: PersonalRecordRepository? = null
) : ViewModel() {

    private val _uiState =
        MutableStateFlow(AssignedTrainingUiState())

    val uiState = _uiState.asStateFlow()

    private var screenOpened = false
    private var resultJob: Job? = null

    fun onScreenOpened() {
        if (screenOpened) return

        screenOpened = true
        loadTrainings()
    }

    fun loadTrainings() {
        if (_uiState.value.isLoading) return
        resultJob?.cancel()

        _uiState.update {
            it.copy(
                isLoading = true,
                error = null,
                trainingResult = null
            )
        }

        viewModelScope.launch {
            try {
                val trainings =
                    repository.getAssignedTrainings()
                ensureActive()

                _uiState.update { state ->
                    state.copy(
                        trainings = trainings,
                        trainingResult = null,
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
                ensureActive()
                showError(e.error)

            } catch (e: Exception) {
                ensureActive()
                showError(
                    AssignedTrainingError.DATA_UNAVAILABLE
                )
            }
        }
    }

    fun openTraining(trainingId: String) {
        if (_uiState.value.trainings.none { it.id == trainingId }) return
        resultJob?.cancel()
        _uiState.update { it.copy(selectedTrainingId = trainingId, trainingResult = null) }
    }

    fun closeTraining() {
        resultJob?.cancel()
        _uiState.update {
            it.copy(selectedTrainingId = null,
                trainingResult = null
            )
        }
    }

    fun openTrainingResult() {
        val state = _uiState.value
        if (state.isLoading || state.trainingResult != null) return
        loadTrainingResult()
    }

    fun retryTrainingResultLoad() {
        if (_uiState.value.trainingResult?.loadError == null) return
        loadTrainingResult()
    }

    private fun loadTrainingResult() {
        val training = _uiState.value.selectedTraining ?: return
        val repository = trainingResultRepository
        _uiState.update {
            it.copy(
                trainingResult = TrainingResultUiState(
                    isLoading = repository != null,
                    loadError = TrainingResultError.DATA_UNAVAILABLE.takeIf { repository == null }
                )
            )
        }
        if (repository == null) return
        resultJob = viewModelScope.launch {
            try {
                val saved = repository.getResults(training.id).associateBy { it.planItemId }
                ensureActive()
                val drafts = training.exercises.map { item ->
                    val draft = ExerciseResultDraft(item.planItemId, item.exercise)
                    saved[item.planItemId]?.let { draft.withSavedValues(it.values) } ?: draft
                }
                updateResult { it.copy(isLoading = false, exercises = drafts) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ensureActive()
                updateResult { it.copy(isLoading = false, loadError = e.toTrainingResultError()) }
            }
        }
    }

    fun updateExerciseResult(draft: ExerciseResultDraft) {
        updateResult { result ->
            if (!result.canEdit) return@updateResult result
            result.copy(
                exercises = result.exercises.map {
                    if (it.planItemId == draft.planItemId) draft.copy(isSaved = it.isSaved) else it
                },
                savedSuccessfully = false,
                saveError = null
            )
        }
    }

    fun saveTrainingResult() {
        val state = _uiState.value
        val trainingId = state.selectedTrainingId ?: return
        val result = state.trainingResult ?: return
        val repository = trainingResultRepository ?: return
        if (!result.canSave) return

        val entries = result.exercises.mapNotNull { draft ->
            draft.toValuesOrNull()?.let { draft.planItemId to it }
        }.toMap()
        updateResult { it.copy(isSaving = true, saveError = null, savedSuccessfully = false, newRecordCount = 0) }
        resultJob = viewModelScope.launch {
            try {
                val savedResults = repository.saveResults(trainingId, entries)
                val newRecordCount = saveNewRecords(savedResults)
                ensureActive()
                updateResult { current ->
                    current.copy(
                        isSaving = false,
                        savedSuccessfully = true,
                        newRecordCount = newRecordCount,
                        exercises = current.exercises.map { draft ->
                            if (draft.planItemId in entries) draft.copy(isSaved = true) else draft
                        }
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ensureActive()
                updateResult { it.copy(isSaving = false, saveError = e.toTrainingResultError()) }
            }
        }
    }

    // Rezultati su vec spremljeni, pa greska kod rekorda ne smije javiti da spremanje nije uspjelo.
    // Vraca broj novih rekorda, da ekran zna treba li prikazati poruku.
    private suspend fun saveNewRecords(savedResults: List<TrainingExerciseResult>): Int {
        val recordRepository = personalRecordRepository ?: return 0
        try {
            return recordRepository.saveNewRecords(savedResults).size
        } catch (e: PersonalRecordException) {
            // Rekordi ce se izracunati ponovno kad sportas sljedeci put spremi ovaj trening.
            return 0
        }
    }

    fun closeTrainingResult() {
        if (_uiState.value.trainingResult?.isSaving == true) return
        resultJob?.cancel()
        _uiState.update { it.copy(trainingResult = null) }
    }

    private fun updateResult(transform: (TrainingResultUiState) -> TrainingResultUiState) {
        _uiState.update { state -> state.copy(trainingResult = state.trainingResult?.let(transform)) }
    }

    private fun Exception.toTrainingResultError(): TrainingResultError =
        (this as? TrainingResultException)?.error ?: TrainingResultError.DATA_UNAVAILABLE

    fun clear() {
        viewModelScope.coroutineContext.cancelChildren()
        resultJob = null
        screenOpened = false
        _uiState.value = AssignedTrainingUiState()
    }

    private fun showError(error: AssignedTrainingError) {
        _uiState.update {
            it.copy(
                trainings = emptyList(),
                isLoading = false,
                error = error,
                selectedTrainingId = null,
                trainingResult = null
            )
        }
    }
}
