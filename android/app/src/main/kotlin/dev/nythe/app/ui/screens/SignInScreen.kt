package dev.nythe.app.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nythe.app.ui.components.NytheAtelierInputField
import dev.nythe.app.ui.components.NytheBrandIcon
import dev.nythe.app.ui.components.NytheButtonGroupOption
import dev.nythe.app.ui.components.NytheConnectedButtonGroup
import dev.nythe.app.ui.components.NytheConnectedDialogFooter
import dev.nythe.app.ui.components.NytheMotion
import dev.nythe.app.ui.components.NytheSheetHeader
import dev.nythe.app.ui.components.NytheSwitch
import dev.nythe.app.ui.components.nytheAtelierSurface
import dev.nythe.app.ui.icons.NytheIcons
import dev.nythe.app.ui.theme.LocalNytheReducedMotion
import dev.nythe.app.ui.theme.LocalNytheSemanticColors
import dev.nythe.app.ui.theme.NytheTokens
import dev.nythe.ffi.FfiAppSnapshot
import dev.nythe.ffi.FfiAuthMode
import dev.nythe.ffi.FfiCommand
import dev.nythe.ffi.FfiValidationException
import dev.nythe.ffi.validateNewPassword
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private const val DEFAULT_MAILX_SERVER = "https://api.mailx.net"
private const val ACCESS_KEY_TARGET_LEN = 85

/**
 * Approved Concept A Form Card + Concept B Balanced Header (Section 23):
 * - Single horizontal top row (`NytheBrandIcon` 48dp left + monochrome server pill right)
 *   followed by bold left-aligned `Sign in to Nythe` + subtitle.
 * - Clean 2-way Boxvi `[ Email | Access Key ]` (Reset cleanly under `Forgot password?`).
 * - Sculpted Atelier form card with all 5 flows: Email, Access Key (`len/85` live meter),
 *   2FA (6 segmented digit cells + staggered paste + backup code + error shake),
 *   2-Step Password Reset (live Mailx v1.15.6 complexity pills), and Self-Hosted Server Sheet.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SignInScreen(
    state: FfiAppSnapshot,
    onCommand: (FfiCommand) -> Unit,
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val semanticColors = LocalNytheSemanticColors.current
    val reducedMotion = LocalNytheReducedMotion.current
    val haptics = LocalHapticFeedback.current
    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()
    val isImeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0

    var emblemEntered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { emblemEntered = true }
    val emblemScale by animateFloatAsState(
        targetValue = if (emblemEntered || reducedMotion) 1f else 0.78f,
        animationSpec = NytheMotion.spatialSpring(reducedMotion),
        label = "signInEmblemScale",
    )

    fun pasteFromClipboard(onValue: (String) -> Unit) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val clip = cm?.primaryClip?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
        if (clip.isNotEmpty()) {
            onValue(clip)
        } else {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Clipboard is empty")
            }
        }
    }

    fun openExternalUrl(url: String) {
        try {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                },
            )
        } catch (_: Throwable) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("No browser found")
            }
        }
    }

    var serverUrl by rememberSaveable { mutableStateOf(state.serverUrl.ifBlank { DEFAULT_MAILX_SERVER }) }
    var useCustomServer by rememberSaveable {
        mutableStateOf(
            state.serverUrl.isNotBlank() &&
                !state.serverUrl.equals(DEFAULT_MAILX_SERVER, ignoreCase = true),
        )
    }
    var showServerSheet by remember { mutableStateOf(false) }
    var email by rememberSaveable { mutableStateOf("") }
    val passwordState = rememberTextFieldState()
    var passwordVisible by remember { mutableStateOf(false) }
    var rememberSession by rememberSaveable { mutableStateOf(true) }

    // 2FA state
    var useBackupCode by remember { mutableStateOf(false) }
    val totpDigitsState = rememberTextFieldState()
    var backupCode by remember { mutableStateOf("") }
    val totpShakeOffset = remember { Animatable(0f) }

    // Access Key state
    val accessKeyState = rememberTextFieldState()

    // 2-Step Password Reset state
    var resetStep by rememberSaveable { mutableIntStateOf(1) }
    var resetToken by remember { mutableStateOf("") }
    val newPasswordState = rememberTextFieldState()
    var newPasswordVisible by remember { mutableStateOf(false) }

    val effectiveServerUrl = if (useCustomServer) serverUrl.trim() else DEFAULT_MAILX_SERVER
    val displayHost = remember(effectiveServerUrl) {
        effectiveServerUrl
            .removePrefix("https://")
            .removePrefix("http://")
            .trimEnd('/')
            .removePrefix("api.")
            .ifBlank { "mailx.net" }
    }
    val webBaseUrl = remember(effectiveServerUrl) {
        effectiveServerUrl
            .replace("https://api.mailx.net", "https://mailx.net", ignoreCase = true)
            .trimEnd('/')
            .ifBlank { "https://mailx.net" }
    }

    suspend fun triggerTotpShake() {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        if (reducedMotion) return
        val pattern = listOf(-14f, 14f, -10f, 10f, -5f, 0f)
        for (target in pattern) {
            totpShakeOffset.animateTo(target, animationSpec = tween(42))
        }
    }

    LaunchedEffect(state.errorBanner) {
        if (state.errorBanner != null && state.authMode == FfiAuthMode.TOTP_CHALLENGE) {
            triggerTotpShake()
        }
    }

    LaunchedEffect(state.snackbar?.id) {
        state.snackbar?.let { snack ->
            snackbarHostState.showSnackbar(snack.message)
            onCommand(FfiCommand.DismissSnackbar)
        }
    }

    LaunchedEffect(isImeVisible, scrollState.maxValue, state.authMode) {
        if (isImeVisible && (state.authMode == FfiAuthMode.TOTP_CHALLENGE || state.authMode == FfiAuthMode.ACCESS_KEY)) {
            scrollState.scrollTo(scrollState.maxValue)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .navigationBarsPadding()
                    .imePadding(),
            )
        },
    ) { _ ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = if (isImeVisible) Arrangement.Top else Arrangement.SpaceBetween,
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                // Balanced Header (Concept B style): Brand left + Monochrome Server pill right
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                ) {
                    NytheBrandIcon(
                        choice = state.uiPrefs.appIcon,
                        cornerRadius = 14.dp,
                        modifier = Modifier
                            .size(48.dp)
                            .scale(emblemScale),
                    )
                    if (state.authMode != FfiAuthMode.TOTP_CHALLENGE) {
                        Surface(
                            onClick = { showServerSheet = true },
                            shape = CircleShape,
                            color = semanticColors.atelier.cardBg,
                            border = BorderStroke(1.dp, semanticColors.atelier.cardBorder),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            ) {
                                Icon(
                                    imageVector = NytheIcons.Dns,
                                    contentDescription = null,
                                    tint = if (useCustomServer) semanticColors.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = if (useCustomServer) displayHost else "mailx.net",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Icon(
                                    imageVector = NytheIcons.KeyboardArrowDown,
                                    contentDescription = "Select server",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                    }
                }

                // Bold left-aligned Title + Subtitle
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = when (state.authMode) {
                            FfiAuthMode.TOTP_CHALLENGE -> "Two-factor check"
                            FfiAuthMode.PASSWORD_RESET -> "Reset password"
                            else -> "Sign in to Nythe"
                        },
                        style = MaterialTheme.typography.headlineSmall.copy(fontSize = 26.sp),
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.6).sp,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = when (state.authMode) {
                            FfiAuthMode.TOTP_CHALLENGE -> "Confirm your authenticator or recovery code"
                            FfiAuthMode.PASSWORD_RESET -> "Step $resetStep of 2 · $displayHost"
                            else -> "Private email aliases for IVPN Mailx"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Clean 2-Way Boxvi Auth Mode Switcher (`[ Email | Access Key ]`)
                if (state.authMode == FfiAuthMode.EMAIL_PASSWORD || state.authMode == FfiAuthMode.ACCESS_KEY) {
                    NytheConnectedButtonGroup(
                        options = listOf(
                            NytheButtonGroupOption(value = FfiAuthMode.EMAIL_PASSWORD, label = "Email"),
                            NytheButtonGroupOption(value = FfiAuthMode.ACCESS_KEY, label = "Access Key"),
                        ),
                        selected = state.authMode,
                        onSelect = { onCommand(FfiCommand.SetAuthMode(it)) },
                        height = 42.dp,
                    )
                }

                // Error banner
                AnimatedVisibility(visible = state.errorBanner != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .nytheAtelierSurface(
                                tokens = semanticColors.atelier,
                                topRadius = 16.dp,
                                borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.40f),
                                tintOverlay = MaterialTheme.colorScheme.error.copy(alpha = 0.08f),
                            )
                            .padding(14.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = NytheIcons.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = state.errorBanner.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

                // Sculpted Atelier Form Card (Concept A style)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .nytheAtelierSurface(
                            tokens = semanticColors.atelier,
                            topRadius = 24.dp,
                        ),
                ) {
                    AnimatedContent(
                        targetState = state.authMode,
                        transitionSpec = {
                            if (reducedMotion) {
                                fadeIn(tween(120)) togetherWith fadeOut(tween(100))
                            } else {
                                val order = listOf(
                                    FfiAuthMode.EMAIL_PASSWORD,
                                    FfiAuthMode.ACCESS_KEY,
                                    FfiAuthMode.TOTP_CHALLENGE,
                                    FfiAuthMode.PASSWORD_RESET,
                                )
                                val forward = order.indexOf(targetState) >= order.indexOf(initialState)
                                val enter = slideInHorizontally(NytheMotion.spatialSpring(false)) {
                                    if (forward) it / 5 else -it / 5
                                } + fadeIn(tween(200))
                                val exit = slideOutHorizontally(tween(150)) {
                                    if (forward) -it / 8 else it / 8
                                } + fadeOut(tween(130))
                                enter togetherWith exit
                            }
                        },
                        label = "signInAuthModeForm",
                    ) { mode ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            when (mode) {
                                FfiAuthMode.EMAIL_PASSWORD -> {
                                    NytheAtelierInputField(
                                        value = email,
                                        onValueChange = { email = it },
                                        label = "Email address",
                                        placeholder = "you@domain.com",
                                        monospace = false,
                                        showPaste = false,
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Email,
                                            imeAction = ImeAction.Next,
                                        ),
                                    )

                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(
                                                text = "Password",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Text(
                                                text = "Forgot password?",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.clickable {
                                                    resetStep = 1
                                                    onCommand(FfiCommand.SetAuthMode(FfiAuthMode.PASSWORD_RESET))
                                                },
                                            )
                                        }
                                        OutlinedSecureTextField(
                                            state = passwordState,
                                            placeholder = { Text("Enter password") },
                                            shape = RoundedCornerShape(16.dp),
                                            textObfuscationMode = if (passwordVisible) {
                                                TextObfuscationMode.Visible
                                            } else {
                                                TextObfuscationMode.RevealLastTyped
                                            },
                                            trailingIcon = {
                                                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                                    Icon(
                                                        imageVector = if (passwordVisible) {
                                                            NytheIcons.VisibilityOff
                                                        } else {
                                                            NytheIcons.Visibility
                                                        },
                                                        contentDescription = "Toggle password visibility",
                                                    )
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = "Keep me signed in",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        NytheSwitch(
                                            checked = rememberSession,
                                            onCheckedChange = { rememberSession = it },
                                        )
                                    }

                                    SignInPrimaryCta(
                                        label = if (state.isBusy) "Signing in…" else "Sign In",
                                        busy = state.isBusy,
                                        enabled = !state.isBusy && email.contains("@") && passwordState.text.isNotEmpty(),
                                        onClick = {
                                            val pw = passwordState.text.toString()
                                            passwordState.clearText()
                                            onCommand(
                                                FfiCommand.SignInEmail(
                                                    serverUrl = effectiveServerUrl,
                                                    email = email.trim(),
                                                    password = pw,
                                                    remember = rememberSession,
                                                ),
                                            )
                                        },
                                    )
                                }

                                FfiAuthMode.ACCESS_KEY -> {
                                    // Calm 2-line least-privilege strip (replaces loud 5-line green slab)
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = semanticColors.atelier.cardWell,
                                        border = BorderStroke(1.dp, semanticColors.atelier.cardBorder),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        ) {
                                            Icon(
                                                imageVector = NytheIcons.VerifiedUser,
                                                contentDescription = null,
                                                tint = semanticColors.success,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Text(
                                                text = "Least-privilege alias-only sign-in. Use Email sign-in for Stats, Rules, Domains & Account security.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }

                                    val keyLen = accessKeyState.text.trim().length
                                    val keyRatio = (keyLen.toFloat() / ACCESS_KEY_TARGET_LEN.toFloat()).coerceIn(0f, 1f)
                                    val animatedRatio by animateFloatAsState(
                                        targetValue = keyRatio,
                                        animationSpec = NytheMotion.reflexSpring(reducedMotion),
                                        label = "accessKeyMeter",
                                    )
                                    val meterColor by animateColorAsState(
                                        targetValue = when {
                                            keyLen == ACCESS_KEY_TARGET_LEN -> semanticColors.success
                                            keyLen > ACCESS_KEY_TARGET_LEN -> MaterialTheme.colorScheme.error
                                            else -> MaterialTheme.colorScheme.primary
                                        },
                                        animationSpec = tween(160),
                                        label = "accessKeyMeterColor",
                                    )

                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(
                                                text = "Mailx Access Key",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Surface(
                                                shape = CircleShape,
                                                color = meterColor.copy(alpha = 0.14f),
                                            ) {
                                                Text(
                                                    text = "$keyLen / $ACCESS_KEY_TARGET_LEN",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontFamily = FontFamily.Monospace,
                                                    fontWeight = FontWeight.Bold,
                                                    color = meterColor,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                )
                                            }
                                        }

                                        OutlinedSecureTextField(
                                            state = accessKeyState,
                                            placeholder = { Text("Paste 85-character Access Key") },
                                            shape = RoundedCornerShape(16.dp),
                                            textObfuscationMode = TextObfuscationMode.Hidden,
                                            trailingIcon = {
                                                NythePasteChip(
                                                    onClick = {
                                                        pasteFromClipboard { clip ->
                                                            accessKeyState.setTextAndPlaceCursorAtEnd(clip)
                                                        }
                                                    },
                                                )
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                        )

                                        // Animated hairline progress meter
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(3.dp)
                                                .clip(CircleShape)
                                                .background(semanticColors.segBg),
                                        ) {
                                            if (animatedRatio > 0.01f) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth(animatedRatio)
                                                        .fillMaxHeight()
                                                        .clip(CircleShape)
                                                        .background(meterColor),
                                                )
                                            }
                                        }
                                    }

                                    SignInPrimaryCta(
                                        label = if (state.isBusy) "Signing in…" else "Sign In with Access Key",
                                        busy = state.isBusy,
                                        enabled = !state.isBusy && keyLen > 0,
                                        onClick = {
                                            val key = accessKeyState.text.toString().trim()
                                            accessKeyState.clearText()
                                            onCommand(
                                                FfiCommand.SignInAccessKey(
                                                    serverUrl = effectiveServerUrl,
                                                    accessKey = key,
                                                ),
                                            )
                                        },
                                    )

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { openExternalUrl(webBaseUrl) }
                                            .padding(vertical = 4.dp),
                                    ) {
                                        Text(
                                            text = "Create an Access Key on $displayHost",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Icon(
                                            imageVector = NytheIcons.NorthEast,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(13.dp),
                                        )
                                    }
                                }

                                FfiAuthMode.TOTP_CHALLENGE -> {
                                    val digitsFocus = remember { FocusRequester() }
                                    val rawDigits = totpDigitsState.text.toString().filter(Char::isDigit).take(6)

                                    fun submitTotp() {
                                        if (state.isBusy) return
                                        val code = if (useBackupCode) {
                                            backupCode.trim().replace(" ", "")
                                        } else {
                                            rawDigits
                                        }
                                        if (code.length < 6) {
                                            coroutineScope.launch { triggerTotpShake() }
                                            return
                                        }
                                        totpDigitsState.clearText()
                                        backupCode = ""
                                        onCommand(FfiCommand.SubmitTotp(code))
                                    }

                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .offset { IntOffset(totpShakeOffset.value.roundToInt(), 0) },
                                    ) {
                                        if (!useBackupCode) {
                                            Text(
                                                text = "Enter the 6-digit code from your authenticator app.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )

                                            // 6 Segmented OTP Digit Cells backed by hidden state-based BasicTextField
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable { digitsFocus.requestFocus() },
                                            ) {
                                                BasicTextField(
                                                    state = totpDigitsState,
                                                    lineLimits = TextFieldLineLimits.SingleLine,
                                                    inputTransformation = {
                                                        val filtered = asCharSequence().filter(Char::isDigit).take(6)
                                                        if (filtered.toString() != asCharSequence().toString()) {
                                                            replace(0, length, filtered)
                                                        }
                                                    },
                                                    keyboardOptions = KeyboardOptions(
                                                        keyboardType = KeyboardType.NumberPassword,
                                                        imeAction = ImeAction.Done,
                                                    ),
                                                    onKeyboardAction = KeyboardActionHandler { submitTotp() },
                                                    cursorBrush = SolidColor(Color.Transparent),
                                                    textStyle = MaterialTheme.typography.bodySmall.copy(color = Color.Transparent),
                                                    modifier = Modifier
                                                        .size(1.dp)
                                                        .focusRequester(digitsFocus),
                                                )
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    modifier = Modifier.fillMaxWidth(),
                                                ) {
                                                    for (slot in 0 until 6) {
                                                        val ch = rawDigits.getOrNull(slot)
                                                        val isActiveSlot = slot == rawDigits.length && rawDigits.length < 6
                                                        val cellScale by animateFloatAsState(
                                                            targetValue = if (ch != null || reducedMotion) 1f else 0.96f,
                                                            animationSpec = NytheMotion.reflexSpring(reducedMotion),
                                                            label = "otpSlotScale_$slot",
                                                        )
                                                        Surface(
                                                            onClick = { digitsFocus.requestFocus() },
                                                            shape = RoundedCornerShape(14.dp),
                                                            color = semanticColors.atelier.cardWell,
                                                            border = BorderStroke(
                                                                width = if (isActiveSlot) 1.5.dp else 1.dp,
                                                                color = when {
                                                                    isActiveSlot -> MaterialTheme.colorScheme.primary
                                                                    ch != null -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                                                    else -> semanticColors.atelier.cardBorder
                                                                },
                                                            ),
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .height(54.dp)
                                                                .scale(cellScale),
                                                        ) {
                                                            Box(contentAlignment = Alignment.Center) {
                                                                Text(
                                                                    text = ch?.toString() ?: "·",
                                                                    style = MaterialTheme.typography.titleLarge,
                                                                    fontFamily = FontFamily.Monospace,
                                                                    fontWeight = FontWeight.ExtraBold,
                                                                    color = if (ch != null) {
                                                                        MaterialTheme.colorScheme.onSurface
                                                                    } else {
                                                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.40f)
                                                                    },
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }

                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                Surface(
                                                    onClick = {
                                                        pasteFromClipboard { clip ->
                                                            val digits = clip.filter(Char::isDigit).take(6)
                                                            if (digits.isNotEmpty()) {
                                                                coroutineScope.launch {
                                                                    if (reducedMotion) {
                                                                        totpDigitsState.setTextAndPlaceCursorAtEnd(digits)
                                                                    } else {
                                                                        totpDigitsState.clearText()
                                                                        for (i in 1..digits.length) {
                                                                            totpDigitsState.setTextAndPlaceCursorAtEnd(digits.take(i))
                                                                            delay(28L)
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    },
                                                    shape = CircleShape,
                                                    color = semanticColors.segBg,
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                                    ) {
                                                        Icon(
                                                            imageVector = NytheIcons.ContentPaste,
                                                            contentDescription = null,
                                                            tint = semanticColors.segFg,
                                                            modifier = Modifier.size(13.dp),
                                                        )
                                                        Text(
                                                            text = "Paste 6-digit code",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = semanticColors.segFg,
                                                        )
                                                    }
                                                }

                                                Text(
                                                    text = "Use backup code",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.clickable { useBackupCode = true },
                                                )
                                            }
                                        } else {
                                            Text(
                                                text = "Enter your 8–10 character Mailx recovery backup code.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            NytheAtelierInputField(
                                                value = backupCode,
                                                onValueChange = { backupCode = it.replace(" ", "").take(12) },
                                                label = "Recovery backup code",
                                                placeholder = "ABCD1234",
                                                monospace = true,
                                                keyboardOptions = KeyboardOptions(
                                                    keyboardType = KeyboardType.Ascii,
                                                    imeAction = ImeAction.Done,
                                                ),
                                                onImeAction = ::submitTotp,
                                            )
                                            Text(
                                                text = "Use 6-digit authenticator code instead",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.clickable { useBackupCode = false },
                                            )
                                        }

                                        NytheConnectedDialogFooter(
                                            cancelLabel = "Cancel",
                                            confirmLabel = if (state.isBusy) "Verifying…" else "Verify",
                                            confirmEnabled = !state.isBusy && (
                                                if (useBackupCode) backupCode.trim().length >= 6 else rawDigits.length == 6
                                                ),
                                            onCancel = {
                                                totpDigitsState.clearText()
                                                backupCode = ""
                                                useBackupCode = false
                                                onCommand(FfiCommand.CancelTotp)
                                            },
                                            onConfirm = ::submitTotp,
                                        )
                                    }
                                }

                                FfiAuthMode.PASSWORD_RESET -> {
                                    if (resetStep == 1) {
                                        Text(
                                            text = "Enter your Mailx account email to receive a 32-character reset token.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        NytheAtelierInputField(
                                            value = email,
                                            onValueChange = { email = it },
                                            label = "Account email",
                                            placeholder = "you@domain.com",
                                            showPaste = false,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                        )
                                        SignInPrimaryCta(
                                            label = if (state.isBusy) "Sending…" else "Send Reset Token",
                                            busy = state.isBusy,
                                            enabled = !state.isBusy && email.contains("@"),
                                            onClick = {
                                                onCommand(
                                                    FfiCommand.InitiatePasswordReset(
                                                        serverUrl = effectiveServerUrl,
                                                        email = email.trim(),
                                                    ),
                                                )
                                                resetStep = 2
                                            },
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(
                                                text = "‹ Back to Sign In",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.clickable {
                                                    onCommand(FfiCommand.SetAuthMode(FfiAuthMode.EMAIL_PASSWORD))
                                                },
                                            )
                                            Text(
                                                text = "Already have a reset token? →",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.clickable { resetStep = 2 },
                                            )
                                        }
                                    } else {
                                        val newPwStr = newPasswordState.text.toString()
                                        val hasLen = newPwStr.length in 12..64
                                        val hasUpperLower = newPwStr.any(Char::isUpperCase) && newPwStr.any(Char::isLowerCase)
                                        val hasDigit = newPwStr.any(Char::isDigit)
                                        val hasSymbol = newPwStr.any { !it.isLetterOrDigit() }
                                        val rustValid = remember(newPwStr) {
                                            if (newPwStr.isEmpty()) {
                                                false
                                            } else {
                                                try {
                                                    validateNewPassword(newPwStr)
                                                    true
                                                } catch (_: FfiValidationException.Invalid) {
                                                    false
                                                } catch (_: Throwable) {
                                                    false
                                                }
                                            }
                                        }

                                        NytheAtelierInputField(
                                            value = resetToken,
                                            onValueChange = { resetToken = it.trim() },
                                            label = "32-char reset token",
                                            placeholder = "Paste token from email",
                                            monospace = true,
                                            showPaste = true,
                                        )

                                        OutlinedSecureTextField(
                                            state = newPasswordState,
                                            label = { Text("New password") },
                                            shape = RoundedCornerShape(16.dp),
                                            textObfuscationMode = if (newPasswordVisible) {
                                                TextObfuscationMode.Visible
                                            } else {
                                                TextObfuscationMode.RevealLastTyped
                                            },
                                            trailingIcon = {
                                                IconButton(onClick = { newPasswordVisible = !newPasswordVisible }) {
                                                    Icon(
                                                        imageVector = if (newPasswordVisible) {
                                                            NytheIcons.VisibilityOff
                                                        } else {
                                                            NytheIcons.Visibility
                                                        },
                                                        contentDescription = "Toggle password visibility",
                                                    )
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                        )

                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            PasswordCheckPill("12–64 chars", hasLen)
                                            PasswordCheckPill("Upper & lower", hasUpperLower)
                                            PasswordCheckPill("Number", hasDigit)
                                            PasswordCheckPill("Symbol", hasSymbol)
                                        }

                                        NytheConnectedDialogFooter(
                                            cancelLabel = "‹ Back",
                                            confirmLabel = if (state.isBusy) "Resetting…" else "Reset Password",
                                            confirmEnabled = !state.isBusy && resetToken.isNotBlank() && rustValid,
                                            onCancel = { resetStep = 1 },
                                            onConfirm = {
                                                val tok = resetToken
                                                val pw = newPasswordState.text.toString()
                                                resetToken = ""
                                                newPasswordState.clearText()
                                                onCommand(
                                                    FfiCommand.ConfirmPasswordReset(
                                                        serverUrl = effectiveServerUrl,
                                                        token = tok,
                                                        newPassword = pw,
                                                    ),
                                                )
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (isImeVisible) {
                    Spacer(Modifier.height(12.dp))
                }
            }

            // Clean Footer (hidden smoothly when keyboard opens)
            AnimatedVisibility(visible = !isImeVisible) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 24.dp, bottom = 6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = "Create Mailx account ↗",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable { openExternalUrl(webBaseUrl) },
                        )
                        Text(
                            text = " · ",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "Terms",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textDecoration = TextDecoration.Underline,
                            modifier = Modifier.clickable { openExternalUrl("https://mailx.net/tos") },
                        )
                    }
                    Text(
                        text = "Unofficial client for IVPN Mailx",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }

    // Self-Hosted Server Pure AMOLED Bottom Sheet
    if (showServerSheet) {
        var draftCustom by remember { mutableStateOf(useCustomServer) }
        var draftUrl by remember {
            mutableStateOf(if (useCustomServer) serverUrl else "")
        }
        val sheetState = rememberNytheModalSheetState()
        val testUrl = if (draftCustom) draftUrl.trim() else DEFAULT_MAILX_SERVER

        ModalBottomSheet(
            onDismissRequest = { showServerSheet = false },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = NytheTokens.SheetRadius, topEnd = NytheTokens.SheetRadius),
            containerColor = semanticColors.atelier.sheetBg,
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 26.dp),
            ) {
                NytheSheetHeader(
                    icon = NytheIcons.Dns,
                    title = "Mailx Server",
                    subtitle = "Choose official Mailx or your self-hosted instance",
                )

                NytheConnectedButtonGroup(
                    options = listOf(
                        NytheButtonGroupOption(false, "Mailx.net (Default)"),
                        NytheButtonGroupOption(true, "Self-Hosted"),
                    ),
                    selected = draftCustom,
                    onSelect = { draftCustom = it },
                    height = 40.dp,
                )

                if (draftCustom) {
                    NytheAtelierInputField(
                        value = draftUrl,
                        onValueChange = { draftUrl = it },
                        label = "HTTPS Server URL",
                        placeholder = "https://mailx.yourdomain.com",
                        monospace = true,
                        showPaste = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    )
                    Text(
                        text = "Only verified HTTPS endpoints are permitted.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .nytheAtelierSurface(
                                tokens = semanticColors.atelier,
                                topRadius = 18.dp,
                            )
                            .padding(14.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = NytheIcons.VerifiedUser,
                                contentDescription = null,
                                tint = semanticColors.success,
                                modifier = Modifier.size(18.dp),
                            )
                            Column {
                                Text(
                                    text = "https://api.mailx.net",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "Official IVPN Mailx API endpoint",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                NytheConnectedDialogFooter(
                    cancelLabel = if (state.isBusy) "Testing…" else "Test Server",
                    confirmLabel = "Apply",
                    confirmEnabled = !draftCustom || draftUrl.trim().startsWith("https://"),
                    onCancel = {
                        if (!state.isBusy && testUrl.isNotBlank()) {
                            onCommand(FfiCommand.CheckServerHealth(testUrl))
                        }
                    },
                    onConfirm = {
                        useCustomServer = draftCustom
                        serverUrl = if (draftCustom) draftUrl.trim() else DEFAULT_MAILX_SERVER
                        showServerSheet = false
                    },
                )
            }
        }
    }
}

@Composable
private fun SignInPrimaryCta(
    label: String,
    busy: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val semanticColors = LocalNytheSemanticColors.current
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = if (enabled) semanticColors.segActiveBg else semanticColors.segBg,
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 16.dp),
        ) {
            val fg = if (enabled) semanticColors.segActiveFg else semanticColors.segFg.copy(alpha = 0.50f)
            if (busy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = fg,
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = fg,
            )
        }
    }
}

@Composable
private fun PasswordCheckPill(
    label: String,
    passed: Boolean,
) {
    val semanticColors = LocalNytheSemanticColors.current
    val tint = if (passed) semanticColors.success else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        shape = CircleShape,
        color = if (passed) semanticColors.success.copy(alpha = 0.14f) else semanticColors.segBg,
        border = BorderStroke(
            1.dp,
            if (passed) semanticColors.success.copy(alpha = 0.30f) else semanticColors.atelier.cardBorder,
        ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        ) {
            Icon(
                imageVector = if (passed) NytheIcons.Check else NytheIcons.Info,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(11.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                fontWeight = if (passed) FontWeight.Bold else FontWeight.Medium,
                color = tint,
            )
        }
    }
}

@Composable
private fun NythePasteChip(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semanticColors = LocalNytheSemanticColors.current
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = semanticColors.segBg,
        modifier = modifier.padding(end = 6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Icon(
                imageVector = NytheIcons.ContentPaste,
                contentDescription = "Paste from clipboard",
                tint = semanticColors.segFg,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = "Paste",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = semanticColors.segFg,
            )
        }
    }
}
