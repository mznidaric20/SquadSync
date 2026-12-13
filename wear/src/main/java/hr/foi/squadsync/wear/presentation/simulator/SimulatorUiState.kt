package hr.foi.squadsync.wear.presentation.simulator

data class SimulatorUiState(
    val isRunning: Boolean = false,
    val durationSeconds: Int = 0,
    val heartRate: Double? = null,
    val measurementCount: Int = 0,
    val errorMessage: Int? = null
)