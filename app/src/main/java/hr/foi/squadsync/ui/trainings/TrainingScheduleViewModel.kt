package hr.foi.squadsync.ui.trainings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import hr.foi.squadsync.domain.trainings.Training
import hr.foi.squadsync.domain.trainings.TrainingError
import hr.foi.squadsync.domain.trainings.TrainingException
import hr.foi.squadsync.domain.trainings.TrainingRepository
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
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
    val selectedDate: LocalDate? = null,
    val isLoading: Boolean = true,
    val error: TrainingError? = null
) {
    val visibleTrainings: List<Training>
        get() = trainings.filter {
            selectedDate == null || it.startsAt.atZone(ZoneId.systemDefault()).toLocalDate() == selectedDate
        }
}

class TrainingScheduleViewModel(
    private val repository: TrainingRepository?,
    private val teamId: String,
    private val now: () -> Instant = Instant::now
) : ViewModel() {
    private val state = MutableStateFlow(TrainingScheduleUiState())
    val uiState = state.asStateFlow()
    private var request: Job? = null

    fun refresh() {
        request?.cancel()
        state.update { it.copy(trainings = emptyList(), isLoading = true, error = null) }
        val trainingRepository = repository
        if (trainingRepository == null) {
            state.update { it.copy(isLoading = false, error = TrainingError.DATA_UNAVAILABLE) }
            return
        }
        request = viewModelScope.launch {
            try {
                val trainings = trainingRepository.getTrainings(teamId)
                    .filter { it.teamId == teamId && !it.startsAt.isBefore(now()) }
                    .sortedBy { it.startsAt }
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

    fun selectDate(date: LocalDate?) {
        state.update { it.copy(selectedDate = date) }
    }

    fun onScreenClosed() {
        request?.cancel()
        state.update { it.copy(trainings = emptyList(), isLoading = true, error = null) }
    }
}
