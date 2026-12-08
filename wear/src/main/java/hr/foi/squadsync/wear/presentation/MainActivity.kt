package hr.foi.squadsync.wear.presentation

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.ui.tooling.preview.WearPreviewDevices
import androidx.wear.compose.ui.tooling.preview.WearPreviewFontScales
import hr.foi.squadsync.wear.data.measurements.SimulatedMeasurementSource
import hr.foi.squadsync.wear.presentation.simulator.SimulatorScreen
import hr.foi.squadsync.wear.presentation.simulator.SimulatorUiState
import hr.foi.squadsync.wear.presentation.simulator.SimulatorViewModel
import hr.foi.squadsync.wear.presentation.theme.SquadSyncTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            WearApp()
        }
    }
}

@Composable
fun WearApp() {

    val factory = remember {
        SimulatorViewModel.Factory(
            measurementSource = SimulatedMeasurementSource()
        )
    }

    val simulatorViewModel: SimulatorViewModel = viewModel(
        factory = factory
    )

    val state by simulatorViewModel.uiState
        .collectAsStateWithLifecycle()

    SquadSyncTheme {
        AppScaffold {
            SimulatorScreen(
                state = state,
                onStart = simulatorViewModel::startSimulation,
                onStop = simulatorViewModel::stopSimulation
            )
        }
    }
}

@WearPreviewDevices
@WearPreviewFontScales
@Composable
fun DefaultPreview() {
    SquadSyncTheme {
        AppScaffold {
            SimulatorScreen(
                state = SimulatorUiState(
                    isRunning = true,
                    durationSeconds = 125,
                    heartRate = 112.0,
                    measurementCount = 125
                ),
                onStart = {},
                onStop = {}
            )
        }
    }
}