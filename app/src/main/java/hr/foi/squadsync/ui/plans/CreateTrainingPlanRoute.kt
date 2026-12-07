package hr.foi.squadsync.ui.plans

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
import hr.foi.squadsync.domain.plans.PlanExerciseRepository

@Composable
fun CreateTrainingPlanRoute(
    coachId: String,
    repository: PlanExerciseRepository?,
    onBack: () -> Unit
) {
    val factory = remember(repository) {
        viewModelFactory { initializer { TrainingPlanViewModel(repository) } }
    }
    val viewModel: TrainingPlanViewModel = viewModel(key = "training_plan_$coachId", factory = factory)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val activity = LocalContext.current as? Activity

    LaunchedEffect(viewModel) { viewModel.loadExercises() }
    DisposableEffect(viewModel, activity) {
        onDispose {
            // Okretanje mobitela cuva nacrt. Stvarni izlazak brise nacrt i prekida dohvat.
            if (activity?.isChangingConfigurations != true) viewModel.onScreenClosed()
        }
    }
    BackHandler(onBack = onBack)

    CreateTrainingPlanScreen(
        state = state,
        onNameChange = viewModel::onNameChange,
        onAddExercise = viewModel::addExercise,
        onRemoveExercise = viewModel::removeExercise,
        onRetry = { viewModel.loadExercises(force = true) },
        onBack = onBack
    )
}
