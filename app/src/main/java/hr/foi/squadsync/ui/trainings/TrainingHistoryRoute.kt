package hr.foi.squadsync.ui.trainings

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import hr.foi.squadsync.domain.trainings.TrainingHistoryRepository

@Composable
fun TrainingHistoryRoute(
    athleteId: String,
    repository: TrainingHistoryRepository?,
    onBack: () -> Unit
) {
    val model = viewModel<TrainingHistoryViewModel>(key = "training_history_$athleteId") {
        TrainingHistoryViewModel(repository)
    }
    val state by model.uiState.collectAsStateWithLifecycle()
    val activity = LocalContext.current as? Activity
    DisposableEffect(model, activity) {
        model.onScreenOpened()
        onDispose {
            if (activity?.isChangingConfigurations != true) model.clear()
        }
    }

    val listState = rememberSaveableStateHolder()
    val details = (state as? TrainingHistoryUiState.Content)?.details
    if (details != null) {
        BackHandler(onBack = model::closeDetails)
        TrainingHistoryDetailsScreen(
            details = details,
            onRetry = { model.openDetails(details.entry.id) },
            onBack = model::closeDetails
        )
    } else {
        listState.SaveableStateProvider(athleteId) {
            TrainingHistoryScreen(
                state = state,
                onReload = model::reload,
                onOpenDetails = model::openDetails,
                onBack = onBack
            )
        }
    }
}
