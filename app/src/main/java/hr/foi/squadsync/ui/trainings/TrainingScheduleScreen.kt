package hr.foi.squadsync.ui.trainings

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import hr.foi.squadsync.R
import hr.foi.squadsync.domain.trainings.TrainingError
import hr.foi.squadsync.schedule.core.ScheduleView
import hr.foi.squadsync.domain.trainings.Training

@Composable
fun TrainingScheduleScreen(
    teamName: String,
    state: TrainingScheduleUiState,
    onReload: () -> Unit,
    onCreateTraining: () -> Unit,
    onBack: () -> Unit,
    scheduleViews: List<ScheduleView>,
    onAssignTraining: ((Training) -> Unit)? = null
) {
    val initialView = scheduleViews.firstOrNull { it.id == "list" }
        ?: checkNotNull(scheduleViews.firstOrNull()) { "Nije pronaden nijedan prikaz rasporeda." }
    var selectedViewId by rememberSaveable { mutableStateOf(initialView.id) }
    val scheduleView = scheduleViews.firstOrNull { it.id == selectedViewId } ?: initialView
    val viewStates = rememberSaveableStateHolder()
    // Svi prikazi dobivaju isti cijeli raspored, bez ponovnog dohvata pri prebacivanju.
    val trainings = remember(state.trainings) {
        state.trainings.map { ScheduleTrainingMapper.fromTraining(it) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp)
            .testTag("training_schedule"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(stringResource(R.string.training_schedule_title),
                style = MaterialTheme.typography.headlineLarge)
            Text(teamName, style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.testTag("schedule_team_name"))
        }
        item {
            Text(stringResource(R.string.training_schedule_view_title),
                style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                    .testTag("schedule_view_selector"),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                scheduleViews.forEach { view ->
                    FilterChip(
                        selected = view.id == scheduleView.id,
                        onClick = { selectedViewId = view.id },
                        label = { Text(stringResource(view.nameRes)) },
                        modifier = Modifier.testTag("schedule_view_${view.id}")
                    )
                }
            }
        }
        item {
            Button(onClick = onCreateTraining,
                enabled = state.error != TrainingError.SESSION_REQUIRED && state.error != TrainingError.ACCESS_DENIED,
                modifier = Modifier.fillMaxWidth().testTag("schedule_create")) {
                Text(stringResource(R.string.training_create_title))
            }
        }

        when {
            state.isLoading -> item {
                CircularProgressIndicator(modifier = Modifier.testTag("schedule_loading"))
            }
            state.error != null -> item {
                val messageRes = if (state.error == TrainingError.DATA_UNAVAILABLE) {
                    R.string.training_schedule_unavailable
                } else {
                    trainingErrorMessageRes(state.error)
                }
                Text(stringResource(messageRes), color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("schedule_error"))
            }
            else -> item {
                // Svaki prikaz pamti vlastiti odabir datuma i mjeseca dok nije na ekranu.
                viewStates.SaveableStateProvider(scheduleView.id) {
                    scheduleView.Content(
                        trainings = trainings,
                        onTrainingSelected = { selected ->
                            val training = state.trainings.find { it.id == selected.id }
                            if (training != null && onAssignTraining != null) {
                                onAssignTraining(training)
                            }
                        }
                    )
                }
            }
        }

        item {
            OutlinedButton(onClick = onReload, enabled = !state.isLoading,
                modifier = Modifier.fillMaxWidth().testTag("schedule_reload")) {
                Text(stringResource(R.string.training_schedule_reload))
            }
            OutlinedButton(onClick = onBack,
                modifier = Modifier.fillMaxWidth().testTag("schedule_back")) {
                Text(stringResource(R.string.training_schedule_back))
            }
        }
    }
}
