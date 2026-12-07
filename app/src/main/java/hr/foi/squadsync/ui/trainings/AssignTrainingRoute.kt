package hr.foi.squadsync.ui.trainings

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import hr.foi.squadsync.domain.trainings.TrainingAssignmentRepository
import java.util.UUID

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
    val visitId = rememberSaveable {
        UUID.randomUUID().toString()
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
        key = "assign_training_${coachId}_${teamId}_${trainingId}_$visitId",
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
        onBack = onBack
    )
}
