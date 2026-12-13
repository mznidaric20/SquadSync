package hr.foi.squadsync.ui.trainings

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import hr.foi.squadsync.domain.trainings.TrainingRepository

@Composable
fun CreateTrainingRoute(
    coachId: String,
    teamId: String,
    teamName: String,
    repository: TrainingRepository?,
    onBack: () -> Unit
) {
    val factory = remember(repository, teamId) {
        viewModelFactory {
            initializer { CreateTrainingViewModel(repository, teamId) }
        }
    }
    val viewModel: CreateTrainingViewModel = viewModel(
        key = "create_training_${coachId}_$teamId", factory = factory
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val activity = LocalContext.current as? Activity

    DisposableEffect(viewModel, activity) {
        onDispose {
            // Rotacija zatvara kompoziciju, ali zadrzava ViewModel i njegov obrazac.
            // Stvarni izlazak s ekrana brise obrazac i otkazuje spremanje.
            if (activity?.isChangingConfigurations != true) viewModel.onScreenClosed()
        }
    }
    BackHandler {
        if (!state.isSaving) onBack()
    }
    LaunchedEffect(state.isCreated) {
        if (state.isCreated) onBack()
    }

    CreateTrainingScreen(
        teamName = teamName,
        state = state,
        onDateChange = viewModel::onDateChange,
        onTimeChange = viewModel::onTimeChange,
        onCreate = viewModel::createTraining,
        onBack = onBack
    )
}
