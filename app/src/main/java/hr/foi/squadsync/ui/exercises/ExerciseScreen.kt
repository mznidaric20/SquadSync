package hr.foi.squadsync.ui.exercises

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import hr.foi.squadsync.R
import hr.foi.squadsync.domain.exercises.Exercise
import hr.foi.squadsync.ui.components.SquadButton
import hr.foi.squadsync.ui.components.SquadCard
import hr.foi.squadsync.ui.components.SquadFormScreen
import hr.foi.squadsync.ui.components.SquadOutlinedButton
import hr.foi.squadsync.ui.components.SquadTextField

@Composable
fun ExerciseScreen(
    viewModel: ExerciseViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    SquadFormScreen(
        title = stringResource(R.string.exercise_title),
        description = stringResource(R.string.exercise_description),
        onBack = onBack,
        backEnabled = !state.isSaving
    ) {
        SquadCard(Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = stringResource(R.string.exercise_new),
                    style = MaterialTheme.typography.titleLarge
                )

                SquadTextField(
                    value = state.name,
                    onValueChange = viewModel::onNameChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = {
                        Text(stringResource(R.string.exercise_name_label))
                    },
                    placeholder = {
                        Text(stringResource(R.string.exercise_name_hint))
                    },
                    singleLine = true,
                    enabled = !state.isSaving)

                SquadTextField(
                    value = state.sets,
                    onValueChange = viewModel::onSetsChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = {
                        Text(stringResource(R.string.exercise_sets_label))
                    },
                    placeholder = {
                        Text(stringResource(R.string.exercise_sets_hint))
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number
                    ),
                    singleLine = true,
                    enabled = !state.isSaving)

                SquadTextField(
                    value = state.repetitions,
                    onValueChange = viewModel::onRepetitionsChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = {
                        Text(stringResource(R.string.exercise_repetitions_label))
                    },
                    placeholder = {
                        Text(stringResource(R.string.exercise_repetitions_hint))
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number
                    ),
                    singleLine = true,
                    enabled = !state.isSaving)

                SquadTextField(
                    value = state.weightKg,
                    onValueChange = viewModel::onWeightChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = {
                        Text(stringResource(R.string.exercise_weight_label))
                    },
                    placeholder = {
                        Text(stringResource(R.string.exercise_weight_hint))
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal
                    ),
                    singleLine = true,
                    enabled = !state.isSaving)

                Text(
                    text = stringResource(R.string.exercise_required_field),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                state.error?.let {
                    Text(
                        text = stringResource(it),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                state.success?.let {
                    Text(
                        text = stringResource(it),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                SquadButton(
                    onClick = viewModel::saveExercise,
                    modifier = Modifier
                        .fillMaxWidth(),
                    enabled = !state.isSaving && !state.isLoading) {
                    if (state.isSaving) {
                        CircularProgressIndicator(color = LocalContentColor.current,
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(stringResource(R.string.exercise_save))
                    }
                }
            }
        }

        // Popis spremljenih vježbi
        Column(
            modifier = Modifier
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.exercise_my_exercises),
                style = MaterialTheme.typography.titleLarge
            )

            Text(
                text = stringResource(
                    R.string.exercise_count,
                    state.exercises.size
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            SquadOutlinedButton(
                onClick = viewModel::loadExercises,
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isLoading && !state.isSaving) {
                Text(stringResource(R.string.exercise_refresh))
            }

            when {
                state.isLoading -> {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp)
                    )
                }

                state.loadError != null -> {
                    state.loadError?.let {
                        Text(
                            text = stringResource(it),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                state.exercises.isEmpty() -> {
                    Text(
                        text = stringResource(R.string.exercise_empty),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                else -> {
                    state.exercises.forEach { exercise ->
                        ExerciseCard(exercise)
                    }
                }
            }

            SquadOutlinedButton(
                onClick = onBack,
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isSaving) {
                Text(stringResource(R.string.exercise_back))
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun ExerciseCard(exercise: Exercise) {
    SquadCard(
        modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = exercise.name,
                style = MaterialTheme.typography.titleMedium
            )

            val noValue = stringResource(R.string.exercise_no_value)

            Text(
                text = stringResource(
                    R.string.exercise_sets_value,
                    exercise.sets?.toString() ?: noValue
                )
            )

            Text(
                text = stringResource(
                    R.string.exercise_repetitions_value,
                    exercise.repetitions?.toString() ?: noValue
                )
            )

            val weight = exercise.weightKg

            val weightText = if (weight != null) {
                stringResource(
                    R.string.exercise_weight_kg,
                    weight.toString().replace('.', ',')
                )
            } else {
                noValue
            }

            Text(
                text = stringResource(
                    R.string.exercise_weight_value,
                    weightText
                )
            )
        }
    }
}
