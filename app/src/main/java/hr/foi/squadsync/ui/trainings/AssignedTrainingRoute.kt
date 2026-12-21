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
import hr.foi.squadsync.domain.trainings.AssignedTraining
import hr.foi.squadsync.domain.trainings.AssignedTrainingError
import hr.foi.squadsync.domain.trainings.AssignedTrainingException
import hr.foi.squadsync.domain.trainings.AssignedTrainingRepository
import hr.foi.squadsync.domain.trainings.TrainingResultRepository
import hr.foi.squadsync.domain.records.PersonalRecordRepository

@Composable
fun AssignedTrainingRoute(
    athleteId: String,
    repository: AssignedTrainingRepository?,
    trainingResultRepository: TrainingResultRepository?,
    personalRecordRepository: PersonalRecordRepository? = null,
    onBack: () -> Unit
) {
    val factory = remember(repository, trainingResultRepository, personalRecordRepository) {
        viewModelFactory {
            initializer {
                AssignedTrainingViewModel(
                    repository ?: object : AssignedTrainingRepository {
                        override suspend fun getAssignedTrainings():
                                List<AssignedTraining> {
                            throw AssignedTrainingException(
                                AssignedTrainingError.DATA_UNAVAILABLE
                            )
                        }
                    },
                    trainingResultRepository,
                    personalRecordRepository
                )
            }
        }
    }

    val viewModel: AssignedTrainingViewModel = viewModel(
        key = "assigned_trainings_$athleteId",
        factory = factory
    )

    val state by viewModel.uiState
        .collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.onScreenOpened()
    }

    val activity = LocalContext.current as? Activity

    DisposableEffect(viewModel, activity) {
        onDispose {
            if (activity?.isChangingConfigurations != true) {
                viewModel.clear()
            }
        }
    }

    BackHandler {
        when {
            state.trainingResult != null ->
                viewModel.closeTrainingResult()

            state.selectedTraining != null ->
                viewModel.closeTraining()

            else -> onBack()
        }
    }

    val trainingResult = state.trainingResult

    if (trainingResult != null) {
        TrainingResultScreen(
            state = trainingResult,
            onExerciseChanged = viewModel::updateExerciseResult,
            onBack = viewModel::closeTrainingResult,
            onSave = viewModel::saveTrainingResult,
            onRetryLoad = viewModel::retryTrainingResultLoad
        )
    } else {
        AssignedTrainingScreen(
            state = state,
            onReload = viewModel::loadTrainings,
            onOpenTraining = viewModel::openTraining,
            onCloseTraining = viewModel::closeTraining,
            onBack = onBack,
            onOpenTrainingResult = viewModel::openTrainingResult
        )
    }
}
