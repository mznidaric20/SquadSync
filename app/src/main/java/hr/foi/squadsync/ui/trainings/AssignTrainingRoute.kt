package hr.foi.squadsync.ui.trainings

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import hr.foi.squadsync.domain.trainings.TrainingAssignmentRepository
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner

@Composable
fun AssignTrainingRoute(
    coachId: String,
    teamId: String,
    teamName: String,
    trainingId: String,
    trainingDate: String,
    repository: TrainingAssignmentRepository,
    onBack: () -> Unit
) {
    val storeOwner = remember(coachId, teamId, trainingId) {
        object : ViewModelStoreOwner {
            override val viewModelStore = ViewModelStore()
        }
    }

    DisposableEffect(storeOwner) {
        onDispose {
            storeOwner.viewModelStore.clear()
        }
    }

    val factory = remember(
        repository,
        trainingId,
        teamId
    ) {
        viewModelFactory {
            initializer {
                AssignTrainingViewModel(
                    repository = repository,
                    trainingId = trainingId,
                    teamId = teamId
                )
            }
        }
    }

    val viewModel: AssignTrainingViewModel = viewModel(
        viewModelStoreOwner = storeOwner,
        key = "assign_training_${coachId}_${teamId}_${trainingId}",
        factory = factory
    )

    val state by viewModel.uiState.collectAsStateWithLifecycle()

    BackHandler {
        if (!state.isSaving) {
            onBack()
        }
    }

    AssignTrainingScreen(
        teamName = teamName,
        trainingDate = trainingDate,
        state = state,
        onSelectPlan = viewModel::selectPlan,
        onToggleAthlete = viewModel::toggleAthlete,
        onToggleAllAthletes = viewModel::toggleAllAthletes,
        onAssign = viewModel::assignTraining,
        onBack = onBack,
        onRetry = viewModel::loadData
    )
}
