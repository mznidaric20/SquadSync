package hr.foi.squadsync.ui.plans

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import hr.foi.squadsync.R

@Composable
fun TrainingPlansScreen(
    state: TrainingPlansUiState,
    onOpenPlan: (String) -> Unit,
    onCreatePlan: () -> Unit,
    onRefresh: () -> Unit,
    onBack: () -> Unit
) {
    val selected = state.selectedPlan
    LazyColumn(
        modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp)
            .testTag(if (selected != null) "training_plan_details" else "training_plans"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(selected?.name ?: stringResource(R.string.training_plans_title),
                style = MaterialTheme.typography.headlineLarge)
            if (selected == null) Text(stringResource(R.string.training_plans_description))
        }
        item {
            if (selected == null) {
                Button(onClick = onCreatePlan, modifier = Modifier.fillMaxWidth().testTag("plans_create")) {
                    Text(stringResource(R.string.training_plan_title))
                }
            }
            OutlinedButton(onClick = onRefresh, enabled = !state.isLoading,
                modifier = Modifier.fillMaxWidth().testTag("plans_refresh")) {
                Text(stringResource(R.string.training_plans_refresh))
            }
            OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().testTag("plans_back")) {
                Text(stringResource(R.string.training_plan_back))
            }
        }
        when {
            state.isLoading -> item {
                CircularProgressIndicator(Modifier.testTag("plans_loading"))
                Text(stringResource(R.string.training_plans_loading))
            }
            state.error != null -> item {
                Text(stringResource(state.error), color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("plans_error"))
                Button(onClick = onRefresh, modifier = Modifier.testTag("plans_retry")) {
                    Text(stringResource(R.string.training_plan_retry))
                }
            }
            selected != null -> {
                if (selected.exercises.isEmpty()) {
                    item { Text(stringResource(R.string.training_plan_no_selected)) }
                }
                itemsIndexed(selected.exercises) { index, exercise ->
                    Card(Modifier.fillMaxWidth().testTag("saved_plan_item_$index")) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(stringResource(R.string.training_plan_position, index + 1, exercise.name),
                                style = MaterialTheme.typography.titleMedium)
                            ExerciseParameters(exercise)
                        }
                    }
                }
            }
            state.hasLoaded && state.plans.isEmpty() -> item {
                Text(stringResource(R.string.training_plans_empty), Modifier.testTag("plans_empty"))
            }
            else -> items(state.plans, key = { it.id }) { plan ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(plan.name, style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.training_plans_exercise_count, plan.exercises.size))
                        OutlinedButton(onClick = { onOpenPlan(plan.id) },
                            modifier = Modifier.fillMaxWidth().testTag("plan_open_${plan.id}")) {
                            Text(stringResource(R.string.training_plans_open))
                        }
                    }
                }
            }
        }
    }
}
