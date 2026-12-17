package hr.foi.squadsync.wear.presentation.training

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import hr.foi.squadsync.core.measurements.MeasurementSource
import hr.foi.squadsync.core.measurements.MeasurementType
import hr.foi.squadsync.core.measurements.TrainingMeasurements
import hr.foi.squadsync.wear.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.roundToInt

class TrainingViewModel(
    private val measurementSource: MeasurementSource
) : ViewModel() {

    private val _uiState = MutableStateFlow(TrainingUiState())
    val uiState = _uiState.asStateFlow()

    private val _completedTrainings =
        MutableStateFlow<List<TrainingMeasurements>>(emptyList())

    val completedTrainings = _completedTrainings.asStateFlow()

    private var trackingJob: Job? = null
    private var commandJob: Job? = null

    fun startTraining() {
        if (_uiState.value.isRunning ||
            commandJob?.isActive == true
        ) return

        commandJob = viewModelScope.launch {
            try {
                measurementSource.start(
                    participantId = UUID.randomUUID().toString()
                )

                _uiState.value = TrainingUiState(
                    isRunning = true
                )

                trackingJob = viewModelScope.launch {
                    try {
                        while (true) {
                            val measurements =
                                measurementSource.getMeasurements()

                            _uiState.value = _uiState.value.copy(
                                durationSeconds =
                                    measurements.durationSeconds,
                                heartRateBpm = measurements.measurements
                                    .lastOrNull {
                                        it.type == MeasurementType.HEART_RATE
                                    }
                                    ?.value
                                    ?.roundToInt()
                            )

                            delay(1000L)
                        }
                    } catch (exception: CancellationException) {
                        throw exception
                    } catch (exception: Exception) {
                        try {
                            measurementSource.stop()
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            // Zadržavanje izvornog stanja pogreške.
                        }

                        showError()
                    }
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                showError()
            }
        }
    }

    fun stopTraining() {
        if (!_uiState.value.isRunning ||
            commandJob?.isActive == true
        ) return

        commandJob = viewModelScope.launch {
            try {
                trackingJob?.cancelAndJoin()
                trackingJob = null

                val measurements = measurementSource.stop()

                val completedTraining = measurements.copy(
                    measurements = measurements.measurements.toList()
                )

                _completedTrainings.value =
                    _completedTrainings.value + completedTraining

                _uiState.value = TrainingUiState(
                    isRunning = false,
                    isCompleted = true,
                    durationSeconds = measurements.durationSeconds,
                    heartRateBpm = measurements.measurements
                        .lastOrNull {
                            it.type == MeasurementType.HEART_RATE
                        }
                        ?.value
                        ?.roundToInt()
                )
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                showError()
            }
        }
    }

    private fun showError() {
        _uiState.value = _uiState.value.copy(
            isRunning = false,
            isCompleted = false,
            errorMessage = R.string.training_error
        )
    }

    class Factory(
        private val measurementSource: MeasurementSource
    ) : ViewModelProvider.Factory {

        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(
            modelClass: Class<T>
        ): T {
            if (modelClass.isAssignableFrom(
                    TrainingViewModel::class.java
                )
            ) {
                return TrainingViewModel(
                    measurementSource
                ) as T
            }

            throw IllegalArgumentException(
                "Unknown ViewModel class"
            )
        }
    }
}