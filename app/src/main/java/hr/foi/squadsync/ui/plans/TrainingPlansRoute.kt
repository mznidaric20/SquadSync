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
import hr.foi.squadsync.domain.plans.TrainingPlanRepository

@Composable
fun TrainingPlansRoute(
    coachId: String,
    repository: TrainingPlanRepository?,
    onCreatePlan: () -> Unit,
    onBack: () -> Unit
) {
    val factory = remember(repository) {
        viewModelFactory { initializer { TrainingPlansViewModel(repository) } }
    }
    val viewModel: TrainingPlansViewModel = viewModel(key = "saved_plans_$coachId", factory = factory)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val activity = LocalContext.current as? Activity
    val goBack = { if (state.selectedPlanId != null) viewModel.closePlan() else onBack() }

    LaunchedEffect(viewModel) { viewModel.loadPlans() }
    DisposableEffect(viewModel, activity) {
        onDispose {
            if (activity?.isChangingConfigurations != true) viewModel.onScreenClosed()
        }
    }
    BackHandler(onBack = goBack)
    TrainingPlansScreen(
        state = state,
        onOpenPlan = viewModel::openPlan,
        onCreatePlan = onCreatePlan,
        onRefresh = { viewModel.loadPlans(force = true) },
        onBack = goBack
    )
}
