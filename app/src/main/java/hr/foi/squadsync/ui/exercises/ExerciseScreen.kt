package hr.foi.squadsync.ui.exercises

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import hr.foi.squadsync.R
import hr.foi.squadsync.domain.exercises.Exercise
import hr.foi.squadsync.ui.auth.CourtArtwork
import hr.foi.squadsync.ui.auth.SquadBrand
import hr.foi.squadsync.ui.theme.SquadCyan
import hr.foi.squadsync.ui.theme.SquadNavy

@Composable
fun ExerciseScreen(
    viewModel: ExerciseViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .imePadding()
    ) {
        // Zaglavlje zaslona
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(SquadNavy, Color(0xFF0E3670))
                    )
                )
        ) {
            CourtArtwork(Modifier.matchParentSize())

            Column(
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(24.dp)
            ) {
                SquadBrand()

                Spacer(Modifier.height(32.dp))

                Text(
                    text = stringResource(R.string.exercise_header),
                    style = MaterialTheme.typography.labelSmall,
                    color = SquadCyan
                )

                Spacer(Modifier.height(12.dp))

                Text(
                    text = stringResource(R.string.exercise_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = Color.White
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text = stringResource(R.string.exercise_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFBECEE6)
                )

                Spacer(Modifier.height(20.dp))
            }
        }

        // Obrazac za unos nove vježbe
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .offset(y = (-16).dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = stringResource(R.string.exercise_new),
                    style = MaterialTheme.typography.titleLarge
                )

                OutlinedTextField(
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
                    enabled = !state.isSaving,
                    shape = RoundedCornerShape(14.dp)
                )

                OutlinedTextField(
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
                    enabled = !state.isSaving,
                    shape = RoundedCornerShape(14.dp)
                )

                OutlinedTextField(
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
                    enabled = !state.isSaving,
                    shape = RoundedCornerShape(14.dp)
                )

                OutlinedTextField(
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
                    enabled = !state.isSaving,
                    shape = RoundedCornerShape(14.dp)
                )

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

                Button(
                    onClick = viewModel::saveExercise,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                    enabled = !state.isSaving && !state.isLoading,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (state.isSaving) {
                        CircularProgressIndicator(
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
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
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

            OutlinedButton(
                onClick = viewModel::loadExercises,
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isLoading && !state.isSaving,
                shape = RoundedCornerShape(14.dp)
            ) {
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

            OutlinedButton(
                onClick = onBack,
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isSaving,
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(stringResource(R.string.exercise_back))
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun ExerciseCard(exercise: Exercise) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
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