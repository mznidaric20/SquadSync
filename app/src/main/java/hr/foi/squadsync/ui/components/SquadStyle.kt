package hr.foi.squadsync.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

object SquadStyle {
    val controlShape = RoundedCornerShape(14.dp)
    val cardShape = RoundedCornerShape(20.dp)
    val screenPadding = PaddingValues(24.dp)
    val buttonPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)
    val contentWidth = 720.dp
    val buttonHeight = 56.dp
    val spacing = 16.dp
}

val SquadShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = SquadStyle.controlShape,
    medium = SquadStyle.cardShape,
    large = SquadStyle.cardShape,
    extraLarge = RoundedCornerShape(28.dp)
)
