package hr.foi.squadsync.wear.presentation

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.ui.tooling.preview.WearPreviewDevices
import androidx.wear.compose.ui.tooling.preview.WearPreviewFontScales
import hr.foi.squadsync.wear.presentation.simulator.SimulatorScreen
import hr.foi.squadsync.wear.presentation.simulator.SimulatorUiState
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
    SquadSyncTheme {
        AppScaffold {
            SimulatorScreen(
                state = SimulatorUiState(),
                onStart = {},
                onStop = {}
            )
        }
    }
}

@WearPreviewDevices
@WearPreviewFontScales
@Composable
fun DefaultPreview() {
    WearApp()
}