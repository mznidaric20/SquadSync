package hr.foi.squadsync.ui.auth

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import hr.foi.squadsync.R
import hr.foi.squadsync.domain.auth.AuthError
import hr.foi.squadsync.ui.components.CourtArtwork
import hr.foi.squadsync.ui.components.SquadBrand
import hr.foi.squadsync.ui.components.SquadButton
import hr.foi.squadsync.ui.components.SquadCard
import hr.foi.squadsync.ui.components.SquadTextField
import hr.foi.squadsync.ui.theme.SquadCyan
import hr.foi.squadsync.ui.theme.SquadNavy

private val LocalAuthLayoutVersion = compositionLocalOf { 0 }

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AuthLayout(
    registration: Boolean,
    onLogin: () -> Unit,
    onRegistration: () -> Unit,
    modifier: Modifier = Modifier,
    navigationEnabled: Boolean = true,
    content: @Composable ColumnScope.(compact: Boolean) -> Unit
) {
    val compact = WindowInsets.isImeVisible
    var layoutVersion by remember { mutableIntStateOf(0) }
    BoxWithConstraints(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
        .statusBarsPadding().imePadding()) {
        val wide = maxWidth >= 840.dp
        CompositionLocalProvider(LocalAuthLayoutVersion provides layoutVersion) {
            Column(Modifier.fillMaxSize().navigationBarsPadding().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally) {
                if (wide) {
                    Row(Modifier.widthIn(max = 1120.dp).fillMaxWidth()
                        .padding(horizontal = 32.dp, vertical = if (compact) 16.dp else 32.dp),
                        horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.Top) {
                        AuthHero(registration, Modifier.weight(1f).clip(RoundedCornerShape(28.dp)),
                            wide = true, compact = compact, onResizeFinished = { layoutVersion++ })
                        AuthFormPanel(registration, onLogin, onRegistration, navigationEnabled, compact,
                            Modifier.weight(1f), content)
                    }
                } else {
                    AuthHero(registration, Modifier.fillMaxWidth(), compact = compact,
                        onResizeFinished = { layoutVersion++ })
                    AuthFormPanel(registration, onLogin, onRegistration, navigationEnabled, compact,
                        Modifier.fillMaxWidth().offset(y = if (compact) 0.dp else (-24).dp), content)
                }
            }
        }
    }
}

@Composable
private fun AuthFormPanel(
    registration: Boolean,
    onLogin: () -> Unit,
    onRegistration: () -> Unit,
    navigationEnabled: Boolean,
    compact: Boolean,
    modifier: Modifier,
    content: @Composable ColumnScope.(compact: Boolean) -> Unit
) {
    SquadCard(modifier) {
        Column(Modifier.padding(horizontal = 24.dp, vertical = if (compact) 16.dp else 24.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 18.dp)) {
            AuthTabs(registration, onLogin, onRegistration, navigationEnabled)
            content(compact)
        }
    }
}

@Composable
private fun AuthHero(
    registration: Boolean,
    modifier: Modifier = Modifier,
    wide: Boolean = false,
    compact: Boolean = false,
    onResizeFinished: () -> Unit
) {
    Box(modifier.animateContentSize(animationSpec = tween(180),
        finishedListener = { _, _ -> onResizeFinished() })
        .background(Brush.linearGradient(listOf(SquadNavy, Color(0xFF0E3670))))) {
        CourtArtwork(Modifier.matchParentSize())
        Column(Modifier.padding(horizontal = 24.dp).padding(
            top = if (compact) 12.dp else 20.dp, bottom = if (compact) 12.dp else 48.dp)) {
            SquadBrand(compact = compact)
            if (!compact) {
                Spacer(Modifier.height(if (wide) 88.dp else 24.dp))
                Text(stringResource(if (registration) R.string.register_eyebrow else R.string.login_eyebrow),
                    style = MaterialTheme.typography.labelSmall, color = SquadCyan)
                Spacer(Modifier.height(12.dp))
                Text(stringResource(if (registration) R.string.register_hero_title else R.string.login_hero_title),
                    style = if (registration) MaterialTheme.typography.headlineMedium else
                        MaterialTheme.typography.displaySmall.copy(fontSize = 32.sp, lineHeight = 36.sp),
                    color = Color.White)
                if (wide) {
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(if (registration) R.string.register_hero_description else R.string.login_hero_description),
                        style = MaterialTheme.typography.bodyMedium, color = Color(0xFFBECEE6),
                        modifier = Modifier.widthIn(max = 300.dp))
                }
                if (!registration && wide) {
                    Spacer(Modifier.height(64.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        listOf(R.string.sport_training, R.string.sport_connect, R.string.sport_progress).forEach { text ->
                            Text(stringResource(text), color = Color(0xFFD8E9FF),
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 10.dp, vertical = 7.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthTabs(registration: Boolean, onLogin: () -> Unit, onRegistration: () -> Unit, enabled: Boolean) {
    Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(14.dp))
        .padding(4.dp).selectableGroup()) {
        listOf(false to R.string.login_tab, true to R.string.registration_tab).forEach { (isRegistration, label) ->
            val selected = registration == isRegistration
            Surface(Modifier.weight(1f).clip(RoundedCornerShape(11.dp)).selectable(
                selected = selected, enabled = enabled, role = Role.Tab,
                onClick = if (isRegistration) onRegistration else onLogin),
                shape = RoundedCornerShape(11.dp), shadowElevation = if (selected) 2.dp else 0.dp,
                color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent) {
                Box(Modifier.heightIn(min = 44.dp).padding(8.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(label), style = MaterialTheme.typography.labelLarge,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AuthField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    @DrawableRes icon: Int,
    modifier: Modifier = Modifier,
    error: String? = null,
    password: Boolean = false,
    enabled: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    onDone: () -> Unit = {}
) {
    var visible by remember { mutableStateOf(false) }
    var isFocused by remember { mutableStateOf(false) }
    var fieldSize by remember { mutableStateOf(IntSize.Zero) }
    val bringIntoView = remember { BringIntoViewRequester() }
    val density = LocalDensity.current
    val imeBottom = WindowInsets.ime.getBottom(density)
    val imeVisible = WindowInsets.isImeVisible
    val layoutVersion = LocalAuthLayoutVersion.current
    val margin = with(density) { 12.dp.toPx() }
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(isFocused, imeBottom, imeVisible, layoutVersion, fieldSize, error) {
        if (isFocused && imeVisible && fieldSize != IntSize.Zero) {
            withFrameNanos { }
            bringIntoView.bringIntoView(Rect(0f, -margin, fieldSize.width.toFloat(), fieldSize.height + margin))
        }
    }
    Column(modifier.bringIntoViewRequester(bringIntoView).onSizeChanged { fieldSize = it }
        .semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
        SquadTextField(value = value, onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth().onFocusChanged { isFocused = it.isFocused }
                .semantics { contentDescription = label },
            singleLine = true, enabled = enabled, isError = error != null,
            placeholder = { Text(placeholder, style = MaterialTheme.typography.bodyMedium) },
            leadingIcon = { AuthIcon(icon, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
            trailingIcon = if (password) {{
                IconButton(onClick = { visible = !visible }, enabled = enabled) {
                    Icon(painterResource(if (visible) R.drawable.ic_eye_off else R.drawable.ic_eye),
                        contentDescription = stringResource(if (visible) R.string.hide_password else R.string.show_password),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(21.dp))
                }
            }} else null,
            visualTransformation = if (password && !visible) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(
                capitalization = if (password || keyboardType == KeyboardType.Email) KeyboardCapitalization.None
                    else KeyboardCapitalization.Words,
                autoCorrectEnabled = !password && keyboardType != KeyboardType.Email,
                keyboardType = if (password) KeyboardType.Password else keyboardType, imeAction = imeAction),
            keyboardActions = KeyboardActions(
                onNext = { focus.moveFocus(FocusDirection.Next) },
                onDone = { keyboard?.hide(); focus.clearFocus(); onDone() }))
        error?.let { FieldError(it) }
    }
}

@Composable
internal fun AuthIcon(@DrawableRes icon: Int, modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) {
    Icon(painterResource(icon), contentDescription = null, modifier = modifier.size(21.dp), tint = tint)
}

@Composable
internal fun FieldError(message: String) {
    Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
}

@Composable
internal fun AuthErrorMessage(error: AuthError) {
    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(12.dp)) {
        Text(stringResource(when (error) {
            AuthError.INVALID_CREDENTIALS -> R.string.invalid_credentials
            AuthError.EMAIL_ALREADY_USED -> R.string.email_already_used
            AuthError.SESSION_EXPIRED -> R.string.session_expired
            AuthError.STORAGE_UNAVAILABLE -> R.string.storage_unavailable
            AuthError.SERVICE_UNAVAILABLE -> R.string.service_unavailable
        }), color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.fillMaxWidth().padding(14.dp).semantics { liveRegion = LiveRegionMode.Polite })
    }
}

@Composable
internal fun AuthSubmitButton(text: String, loadingText: String, loading: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    SquadButton(onClick, modifier.fillMaxWidth(), enabled = !loading) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(19.dp), strokeWidth = 2.dp, color = LocalContentColor.current)
            Spacer(Modifier.width(10.dp))
        }
        Text(if (loading) loadingText else text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
        if (!loading) AuthIcon(R.drawable.ic_arrow)
    }
}

@Composable
internal fun SessionHint() {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        AuthIcon(R.drawable.ic_shield, tint = MaterialTheme.colorScheme.primary)
        Text(stringResource(R.string.session_hint), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
