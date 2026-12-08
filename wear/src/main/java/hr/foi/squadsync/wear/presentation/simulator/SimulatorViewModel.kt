package hr.foi.squadsync.wear.presentation.simulator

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

class SimulatorViewModel(
    private val measurementSource: MeasurementSource
) : ViewModel() {

    private val _uiState = MutableStateFlow(SimulatorUiState())
    val uiState = _uiState.asStateFlow()

    private var measurementJob: Job? = null
    private var commandJob: Job? = null

    fun startSimulation() {
        if (_uiState.value.isRunning ||
            commandJob?.isActive == true
        ) return

        commandJob = viewModelScope.launch {
            try {
                measurementSource.start(
                    participantId = UUID.randomUUID().toString()
                )

                _uiState.value = SimulatorUiState(
                    isRunning = true
                )

                measurementJob = viewModelScope.launch {
                    try {
                        while (true) {
                            updateMeasurements(
                                measurements = measurementSource
                                    .getMeasurements(),
                                isRunning = true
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
                            // Preserve the original error state.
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

    fun stopSimulation() {
        if (!_uiState.value.isRunning ||
            commandJob?.isActive == true
        ) return

        commandJob = viewModelScope.launch {
            try {
                measurementJob?.cancelAndJoin()
                measurementJob = null

                val measurements = measurementSource.stop()

                updateMeasurements(
                    measurements = measurements,
                    isRunning = false
                )
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                showError()
            }
        }
    }

    private fun updateMeasurements(
        measurements: TrainingMeasurements,
        isRunning: Boolean
    ) {
        val latestHeartRate = measurements.measurements
            .lastOrNull {
                it.type == MeasurementType.HEART_RATE
            }
            ?.value

        _uiState.value = SimulatorUiState(
            isRunning = isRunning,
            durationSeconds = measurements.durationSeconds,
            heartRate = latestHeartRate,
            measurementCount = measurements.measurements.size
        )
    }

    private fun showError() {
        _uiState.value = _uiState.value.copy(
            isRunning = false,
            errorMessage = R.string.simulator_error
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
                    SimulatorViewModel::class.java
                )
            ) {
                return SimulatorViewModel(
                    measurementSource
                ) as T
            }

            throw IllegalArgumentException(
                "Unknown ViewModel class"
            )
        }
    }
}