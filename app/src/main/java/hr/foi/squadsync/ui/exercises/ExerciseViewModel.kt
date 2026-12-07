package hr.foi.squadsync.ui.exercises

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import hr.foi.squadsync.domain.exercises.CreateExerciseRequest
import hr.foi.squadsync.domain.exercises.Exercise
import hr.foi.squadsync.domain.exercises.ExerciseRepository
import hr.foi.squadsync.domain.validation.ExerciseValidator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancelChildren
import hr.foi.squadsync.R
import hr.foi.squadsync.domain.validation.ExerciseValidationError
data class ExerciseUiState(
    val name: String = "",
    val sets: String = "",
    val repetitions: String = "",
    val weightKg: String = "",
    val exercises: List<Exercise> = emptyList(),
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val error: Int? = null,
    val loadError: Int? = null,
    val success: Int? = null
)

class ExerciseViewModel(
    private val repository: ExerciseRepository,
    private val trainerId: String
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExerciseUiState())
    val uiState = _uiState.asStateFlow()

    init {
        loadExercises()
    }

    fun onNameChange(value: String) {
        if (_uiState.value.isSaving) return

        _uiState.update {
            it.copy(name = value, error = null, success = null)
        }
    }

    fun onSetsChange(value: String) {
        if (_uiState.value.isSaving) return

        _uiState.update {
            it.copy(sets = value, error = null, success = null)
        }
    }

    fun onRepetitionsChange(value: String) {
        if (_uiState.value.isSaving) return

        _uiState.update {
            it.copy(repetitions = value, error = null, success = null)
        }
    }

    fun onWeightChange(value: String) {
        if (_uiState.value.isSaving) return

        _uiState.update {
            it.copy(weightKg = value, error = null, success = null)
        }
    }

    fun loadExercises() {
        if (_uiState.value.isLoading || _uiState.value.isSaving) return

        _uiState.update {
            it.copy(isLoading = true, loadError = null)
        }

        viewModelScope.launch {
            try {
                val exercises = repository.getExercises(trainerId)

                _uiState.update {
                    it.copy(
                        exercises = exercises,
                        isLoading = false,
                        loadError = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        loadError = R.string.exercise_load_error
                    )
                }
            }
        }
    }

    fun saveExercise() {
        val state = _uiState.value

        if (state.isSaving || state.isLoading) return

        val sets = state.sets.trim().toIntOrNull()
        val repetitions = state.repetitions.trim().toIntOrNull()
        val weight = state.weightKg.trim()
            .replace(',', '.')
            .toDoubleOrNull()

        if (state.sets.isNotBlank() && sets == null) {
            showError(R.string.exercise_invalid_sets)
            return
        }

        if (state.repetitions.isNotBlank() && repetitions == null) {
            showError(R.string.exercise_invalid_repetitions)
            return
        }

        if (state.weightKg.isNotBlank() && weight == null) {
            showError(R.string.exercise_invalid_weight)
            return
        }

        val request = CreateExerciseRequest(
            trainerId = trainerId,
            name = state.name.trim(),
            sets = sets,
            repetitions = repetitions,
            weightKg = weight
        )

        val validationError = ExerciseValidator.validate(request)

        if (validationError != null) {
            val messageRes = when (validationError) {
                ExerciseValidationError.NAME_REQUIRED ->
                    R.string.exercise_validation_name_required

                ExerciseValidationError.INVALID_SETS ->
                    R.string.exercise_validation_sets

                ExerciseValidationError.INVALID_REPETITIONS ->
                    R.string.exercise_validation_repetitions

                ExerciseValidationError.INVALID_WEIGHT ->
                    R.string.exercise_validation_weight
            }

            showError(messageRes)
            return
        }

        _uiState.update {
            it.copy(
                isSaving = true,
                error = null,
                success = null
            )
        }

        viewModelScope.launch {
            try {
                val savedExercise = repository.createExercise(request)

                _uiState.update {
                    it.copy(
                        name = "",
                        sets = "",
                        repetitions = "",
                        weightKg = "",
                        exercises = (it.exercises + savedExercise)
                            .distinctBy { exercise -> exercise.id }
                            .sortedBy { exercise -> exercise.name.lowercase() },
                        isSaving = false,
                        success = R.string.exercise_save_success
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        error = R.string.exercise_save_error
                    )
                }
            }
        }
    }

    fun clear() {
        viewModelScope.coroutineContext.cancelChildren()
        _uiState.value = ExerciseUiState()
    }
    private fun showError(message: Int) {
        _uiState.update {
            it.copy(error = message, success = null)
        }
    }
}