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
import hr.foi.squadsync.domain.plans.TrainingPlanRepository

@Composable
fun CreateTrainingPlanRoute(
    coachId: String,
    repository: PlanExerciseRepository?,
    planRepository: TrainingPlanRepository? = null,
    onSaved: ((String) -> Unit)? = null,
    onBack: () -> Unit
) {
    val factory = remember(repository, planRepository) {
        viewModelFactory { initializer { TrainingPlanViewModel(repository, planRepository) } }
    }
    val viewModel: TrainingPlanViewModel = viewModel(key = "training_plan_$coachId", factory = factory)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val activity = LocalContext.current as? Activity

    LaunchedEffect(viewModel) { viewModel.loadExercises() }
    LaunchedEffect(state.savedPlanId) {
        state.savedPlanId?.let { onSaved?.invoke(it) }
    }
    DisposableEffect(viewModel, activity) {
        onDispose {
            // Okretanje mobitela cuva nacrt. Stvarni izlazak brise nacrt i prekida dohvat.
            if (activity?.isChangingConfigurations != true) viewModel.onScreenClosed()
        }
    }
    BackHandler { if (!state.isSaving) onBack() }

    CreateTrainingPlanScreen(
        state = state,
        onNameChange = viewModel::onNameChange,
        onAddExercise = viewModel::addExercise,
        onRemoveExercise = viewModel::removeExercise,
        onRetry = { viewModel.loadExercises(force = true) },
        onBack = onBack,
        onSave = if (planRepository != null) viewModel::savePlan else null
    )
}
