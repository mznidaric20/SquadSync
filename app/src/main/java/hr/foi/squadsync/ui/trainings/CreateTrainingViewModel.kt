package hr.foi.squadsync.ui.trainings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import hr.foi.squadsync.domain.trainings.TrainingError
import hr.foi.squadsync.domain.trainings.TrainingException
import hr.foi.squadsync.domain.trainings.TrainingRepository
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class CreateTrainingViewModel(
    private val repository: TrainingRepository?,
    private val teamId: String,
    private val now: () -> LocalDateTime = LocalDateTime::now
) : ViewModel() {
    private val state = MutableStateFlow(CreateTrainingUiState())
    val uiState = state.asStateFlow()
    private var saveJob: Job? = null

    fun onDateChange(date: LocalDate) {
        if (!state.value.isSaving && !state.value.isCreated) {
            state.update { it.copy(date = date, error = null) }
        }
    }

    fun onTimeChange(time: LocalTime) {
        if (!state.value.isSaving && !state.value.isCreated) {
            state.update { it.copy(time = time, error = null) }
        }
    }

    fun createTraining() {
        val current = state.value
        if (current.isSaving || current.isCreated) return
        if (current.date == null || current.time == null) {
            state.update { it.copy(error = "Odaberi datum i vrijeme početka treninga.") }
            return
        }
        val startsAt = LocalDateTime.of(current.date, current.time)
        if (!startsAt.isAfter(now())) {
            state.update { it.copy(error = trainingErrorMessage(TrainingError.INVALID_TIME)) }
            return
        }
        val trainingRepository = repository
        if (trainingRepository == null) {
            state.update { it.copy(error = "Spremanje termina trenutačno nije dostupno.") }
            return
        }
        state.update { it.copy(isSaving = true, error = null) }
        saveJob = viewModelScope.launch {
            try {
                trainingRepository.createTraining(teamId, startsAt)
                currentCoroutineContext().ensureActive()
                state.update { it.copy(isSaving = false, isCreated = true) }
            } catch (e: CancellationException) {
                if (currentCoroutineContext().isActive) {
                    state.update { it.copy(isSaving = false) }
                }
                throw e
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                val error = (e as? TrainingException)?.error ?: TrainingError.DATA_UNAVAILABLE
                state.update { it.copy(isSaving = false, error = trainingErrorMessage(error)) }
            }
        }
    }

    fun onScreenClosed() {
        saveJob?.cancel()
        saveJob = null
        state.value = CreateTrainingUiState()
    }
}

internal fun trainingErrorMessage(error: TrainingError): String = when (error) {
    TrainingError.SESSION_REQUIRED -> "Za raspored treninga potrebna je važeća prijava."
    TrainingError.ACCESS_DENIED -> "Nemaš ovlasti za raspored ove momčadi."
    TrainingError.INVALID_TIME -> "Odaberi važeći datum i vrijeme u budućnosti."
    TrainingError.DATA_UNAVAILABLE -> "Raspored nije dostupan. Provjeri vezu i pokušaj ponovno."
}
