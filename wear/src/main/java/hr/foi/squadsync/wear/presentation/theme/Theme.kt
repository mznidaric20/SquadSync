package hr.foi.squadsync.wear.presentation.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme

private val SquadSyncColorScheme = ColorScheme(
    primary = Color(0xFF72CFF5),
    onPrimary = Color(0xFF071B35),
    primaryContainer = Color(0xFF245CE8),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFFB4C7E7),
    background = Color(0xFF09172B),
    onBackground = Color.White,
    surfaceContainer = Color(0xFF142B49),
    onSurface = Color.White
)

@Composable
fun SquadSyncTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = SquadSyncColorScheme,
        content = content
    )
}