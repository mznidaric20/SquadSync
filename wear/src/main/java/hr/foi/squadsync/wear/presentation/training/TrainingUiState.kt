package hr.foi.squadsync.wear.presentation.training

data class TrainingUiState(
    val isRunning: Boolean = false,
    val isCompleted: Boolean = false,
    val durationSeconds: Int = 0,
    val errorMessage: Int? = null,
    val heartRateBpm: Int? = null
)