package hr.foi.squadsync.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import hr.foi.squadsync.R
import hr.foi.squadsync.ui.theme.SquadNavy

/** Shared chrome for every signed-in screen. Insets are consumed once, here. */
@Composable
fun SquadScreen(
    title: String,
    description: String? = null,
    onBack: (() -> Unit)? = null,
    backEnabled: Boolean = true,
    backTag: String? = null,
    titleTag: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    BoxWithConstraints(modifier.fillMaxSize().imePadding()) {
        val compactHeader = maxHeight < 600.dp || LocalDensity.current.fontScale >= 1.5f
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
            topBar = { SquadScreenHeader(title, description, onBack, backEnabled, backTag, titleTag, compactHeader) }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding),
                contentAlignment = Alignment.TopCenter) {
                Box(Modifier.widthIn(max = SquadStyle.contentWidth).fillMaxSize(), content = content)
            }
        }
    }
}

@Composable
fun SquadFormScreen(
    title: String,
    description: String? = null,
    onBack: (() -> Unit)? = null,
    backEnabled: Boolean = true,
    modifier: Modifier = Modifier,
    titleTag: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    SquadScreen(title, description, onBack, backEnabled, titleTag = titleTag) {
        Column(
            modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(SquadStyle.screenPadding),
            verticalArrangement = Arrangement.spacedBy(SquadStyle.spacing),
            content = content
        )
    }
}

@Composable
fun SquadListScreen(
    title: String,
    description: String? = null,
    onBack: (() -> Unit)? = null,
    backEnabled: Boolean = true,
    modifier: Modifier = Modifier,
    content: LazyListScope.() -> Unit
) {
    SquadScreen(title, description, onBack, backEnabled) {
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = SquadStyle.screenPadding,
            verticalArrangement = Arrangement.spacedBy(SquadStyle.spacing),
            content = content
        )
    }
}

@Composable
private fun SquadScreenHeader(
    title: String,
    description: String?,
    onBack: (() -> Unit)?,
    backEnabled: Boolean,
    backTag: String?,
    titleTag: String?,
    compact: Boolean
) {
    val titleModifier = Modifier.semantics { heading() }
        .then(if (titleTag != null) Modifier.testTag(titleTag) else Modifier)
    Box(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(SquadNavy, Color(0xFF0E3670))))) {
        CourtArtwork(Modifier.matchParentSize())
        Column(Modifier.widthIn(max = SquadStyle.contentWidth).fillMaxWidth().align(Alignment.TopCenter)
            .statusBarsPadding()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .padding(horizontal = 24.dp, vertical = if (compact) 8.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (onBack != null) {
                    IconButton(onClick = onBack, enabled = backEnabled,
                        modifier = Modifier.then(if (backTag != null) Modifier.testTag(backTag) else Modifier)) {
                        Icon(painterResource(R.drawable.ic_arrow), stringResource(R.string.teams_back),
                            tint = Color.White.copy(alpha = if (backEnabled) 1f else 0.38f),
                            modifier = Modifier.size(22.dp).rotate(180f))
                    }
                }
                if (compact) {
                    Text(title, color = Color.White, style = MaterialTheme.typography.titleMedium,
                        modifier = titleModifier.weight(1f))
                } else {
                    SquadBrand(compact = true)
                }
            }
            if (!compact) {
                Text(title, color = Color.White, style = MaterialTheme.typography.headlineMedium,
                    modifier = titleModifier)
                if (!description.isNullOrBlank()) {
                    Text(description, color = Color(0xFFBECEE6), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
