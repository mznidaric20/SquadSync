package hr.foi.squadsync.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import hr.foi.squadsync.R
import hr.foi.squadsync.ui.theme.SquadBlue
import hr.foi.squadsync.ui.theme.SquadCyan

@Composable
internal fun SquadBrand(modifier: Modifier = Modifier, compact: Boolean = false) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
        Canvas(Modifier.size(if (compact) 34.dp else 43.dp)
            .background(SquadBlue, RoundedCornerShape(if (compact) 10.dp else 13.dp)).padding(if (compact) 8.dp else 10.dp)) {
            val w = size.width
            val h = size.height
            listOf(0.1f to 0.38f, 0.38f to 0.66f, 0.66f to 0.94f).forEachIndexed { index, (start, end) ->
                drawLine(if (index == 2) SquadCyan else Color.White,
                    Offset(w * start, h * 0.82f), Offset(w * end, h * 0.18f),
                    strokeWidth = w * 0.15f, cap = StrokeCap.Round)
            }
        }
        Column {
            Text(stringResource(R.string.app_name), color = Color.White,
                style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold)
            if (!compact) {
                Text(stringResource(R.string.brand_tagline), color = Color(0xFF9BB3D6), fontSize = 8.sp,
                    letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
internal fun CourtArtwork(modifier: Modifier = Modifier) {
    Canvas(modifier.clip(RoundedCornerShape(0.dp))) {
        val center = Offset(size.width * 0.91f, size.height * 0.6f)
        drawCircle(SquadBlue.copy(alpha = 0.14f), size.width * 0.58f, center)
        drawCircle(SquadBlue.copy(alpha = 0.13f), size.width * 0.4f, center)
        rotate(-19f, center) {
            val left = size.width * 0.66f
            val top = size.height * 0.14f
            val width = size.width * 0.55f
            val height = size.height * 0.78f
            val ink = SquadCyan.copy(alpha = 0.16f)
            drawRoundRect(ink, Offset(left, top), Size(width, height), CornerRadius(12.dp.toPx()),
                style = Stroke(1.dp.toPx()))
            drawLine(ink, Offset(left, top + height / 2), Offset(left + width, top + height / 2), 1.dp.toPx())
            drawCircle(ink, width * 0.19f, Offset(left + width / 2, top + height / 2),
                style = Stroke(1.dp.toPx()))
            drawRect(ink, Offset(left + width * 0.23f, top), Size(width * 0.54f, height * 0.18f),
                style = Stroke(1.dp.toPx()))
            drawRect(ink, Offset(left + width * 0.23f, top + height * 0.82f), Size(width * 0.54f, height * 0.18f),
                style = Stroke(1.dp.toPx()))
            val points = listOf(Offset(left + width * 0.18f, top + height * 0.76f),
                Offset(left + width * 0.66f, top + height * 0.56f),
                Offset(left + width * 0.43f, top + height * 0.28f))
            drawPath(Path().apply { moveTo(points[0].x, points[0].y); lineTo(points[1].x, points[1].y)
                lineTo(points[2].x, points[2].y) }, SquadCyan.copy(alpha = 0.25f), style = Stroke(2.dp.toPx()))
            points.forEach {
                drawCircle(SquadCyan.copy(alpha = 0.12f), 10.dp.toPx(), it)
                drawCircle(SquadCyan.copy(alpha = 0.55f), 3.dp.toPx(), it)
            }
        }
    }
}
