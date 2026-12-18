package hr.foi.squadsync.wear.presentation

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import androidx.wear.compose.ui.tooling.preview.WearPreviewDevices
import androidx.wear.compose.ui.tooling.preview.WearPreviewFontScales
import hr.foi.squadsync.wear.R
import hr.foi.squadsync.wear.data.measurements.SimulatedMeasurementSource
import hr.foi.squadsync.wear.data.measurements.WearMeasurementSource
import hr.foi.squadsync.wear.presentation.simulator.SimulatorScreen
import hr.foi.squadsync.wear.presentation.simulator.SimulatorViewModel
import hr.foi.squadsync.wear.presentation.training.TrainingScreen
import hr.foi.squadsync.wear.presentation.training.TrainingViewModel
import hr.foi.squadsync.wear.presentation.theme.SquadSyncTheme
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import hr.foi.squadsync.wear.data.measurements.HeartRatePermission
import hr.foi.squadsync.wear.data.measurements.WearHeartRateSensor
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            WearApp()
        }
    }
}

private enum class WearScreen {
    HOME,
    TRAINING,
    SIMULATOR
}

@Composable
fun WearApp() {
    var currentScreen by rememberSaveable {
        mutableStateOf(WearScreen.HOME)
    }

    val context = LocalContext.current

    val trainingFactory = remember {
        TrainingViewModel.Factory(
            measurementSource = WearMeasurementSource(
                heartRateSensor = WearHeartRateSensor(
                    context.applicationContext
                )
            )
        )
    }

    val simulatorFactory = remember {
        SimulatorViewModel.Factory(
            measurementSource = SimulatedMeasurementSource()
        )
    }

    val trainingViewModel: TrainingViewModel = viewModel(
        factory = trainingFactory
    )

    val heartRatePermissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) {
                trainingViewModel.startTraining()
            } else {
                Toast.makeText(
                    context,
                    R.string.training_heart_rate_permission_denied,
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

    val simulatorViewModel: SimulatorViewModel = viewModel(
        factory = simulatorFactory
    )

    val trainingState by trainingViewModel.uiState
        .collectAsStateWithLifecycle()

    val simulatorState by simulatorViewModel.uiState
        .collectAsStateWithLifecycle()

    BackHandler(
        enabled = currentScreen != WearScreen.HOME
    ) {
        currentScreen = WearScreen.HOME
    }

    SquadSyncTheme {
        AppScaffold {
            when (currentScreen) {

                WearScreen.HOME -> {
                    WearHomeScreen(
                        onTraining = {
                            currentScreen = WearScreen.TRAINING
                        },
                        onSimulator = {
                            currentScreen = WearScreen.SIMULATOR
                        },
                        trainingEnabled = !simulatorState.isRunning,
                        simulatorEnabled = !trainingState.isRunning
                    )
                }

                WearScreen.TRAINING -> {
                    TrainingScreen(
                        state = trainingState,
                        onStart = {
                            if (HeartRatePermission.isGranted(context)) {
                                trainingViewModel.startTraining()
                            } else {
                                heartRatePermissionLauncher.launch(
                                    HeartRatePermission.requiredPermission()
                                )
                            }
                        },
                        onStop = trainingViewModel::stopTraining
                    )
                }

                WearScreen.SIMULATOR -> {
                    SimulatorScreen(
                        state = simulatorState,
                        onStart = simulatorViewModel::startSimulation,
                        onStop = simulatorViewModel::stopSimulation
                    )
                }
            }
        }
    }
}

@Composable
private fun WearHomeScreen(
    onTraining: () -> Unit,
    onSimulator: () -> Unit,
    trainingEnabled: Boolean = true,
    simulatorEnabled: Boolean = true
) {
    val listState = rememberTransformingLazyColumnState()

    ScreenScaffold(
        scrollState = listState
    ) { contentPadding ->

        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.app_name),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.titleMedium
                )
            }

            item {
                Text(
                    text = stringResource(R.string.wear_home_title),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
            }

            item {
                Button(
                    onClick = onTraining,
                    enabled = trainingEnabled,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.wear_home_training)
                    )
                }
            }

            item {
                Button(
                    onClick = onSimulator,
                    enabled = simulatorEnabled,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.wear_home_simulator)
                    )
                }
            }
        }
    }
}

@WearPreviewDevices
@WearPreviewFontScales
@Composable
fun DefaultPreview() {
    SquadSyncTheme {
        AppScaffold {
            WearHomeScreen(
                onTraining = {},
                onSimulator = {}
            )
        }
    }
}