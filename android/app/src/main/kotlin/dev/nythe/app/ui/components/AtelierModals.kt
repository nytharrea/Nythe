package dev.nythe.app.ui.components

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.nythe.app.ui.icons.NytheIcons
import dev.nythe.app.ui.theme.LocalNytheReducedMotion
import dev.nythe.app.ui.theme.LocalNytheSemanticColors

/**
 * Approved Sculpted Atelier Modal (`Option B` — Section 8.4):
 * Replaces stock gray Material AlertDialog with a refined centered Obsidian Atelier card,
 * crisp 1dp border, monochrome header icon badge, and Boxvi connected `[ Cancel | Confirm ]` pill footer.
 */
@Composable
fun NytheAtelierDialog(
    onDismissRequest: () -> Unit,
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    iconContainer: Color = iconTint.copy(alpha = 0.14f),
    confirmLabel: String,
    confirmEnabled: Boolean = true,
    confirmDestructive: Boolean = false,
    cancelLabel: String = "Cancel",
    onConfirm: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val semanticColors = LocalNytheSemanticColors.current
    val radius = 26.dp

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(radius),
            color = Color.Transparent,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .nytheAtelierSurface(
                        tokens = semanticColors.atelier,
                        topRadius = radius,
                        borderColor = semanticColors.atelier.dockBorder,
                    )
                    .padding(20.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = iconContainer,
                        border = BorderStroke(1.dp, iconTint.copy(alpha = 0.25f)),
                        modifier = Modifier.size(42.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                content()

                NytheConnectedDialogFooter(
                    cancelLabel = cancelLabel,
                    confirmLabel = confirmLabel,
                    confirmEnabled = confirmEnabled,
                    confirmDestructive = confirmDestructive,
                    onCancel = onDismissRequest,
                    onConfirm = onConfirm,
                )
            }
        }
    }
}

/**
 * Boxvi connected `[ Cancel | Confirm ]` pill footer for Atelier dialogs and sheets.
 */
@Composable
fun NytheConnectedDialogFooter(
    cancelLabel: String = "Cancel",
    confirmLabel: String,
    confirmEnabled: Boolean = true,
    confirmDestructive: Boolean = false,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semanticColors = LocalNytheSemanticColors.current
    val reducedMotion = LocalNytheReducedMotion.current
    val confirmBg = when {
        !confirmEnabled -> semanticColors.segBg.copy(alpha = 0.55f)
        confirmDestructive -> semanticColors.errorFilled
        else -> semanticColors.segActiveBg
    }
    val confirmFg = when {
        !confirmEnabled -> semanticColors.segFg.copy(alpha = 0.45f)
        confirmDestructive -> semanticColors.onErrorFilled
        else -> semanticColors.segActiveFg
    }

    val confirmInteraction = remember { MutableInteractionSource() }
    val confirmPressed by confirmInteraction.collectIsPressedAsState()
    val confirmScale by animateFloatAsState(
        targetValue = if (confirmPressed && confirmEnabled && !reducedMotion) 0.96f else 1f,
        animationSpec = NytheMotion.reflexSpring(reducedMotion),
        label = "dialogConfirmScale",
    )

    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp),
    ) {
        Surface(
            onClick = onCancel,
            shape = RoundedCornerShape(
                topStart = 23.dp,
                bottomStart = 23.dp,
                topEnd = 10.dp,
                bottomEnd = 10.dp,
            ),
            color = semanticColors.segBg,
            modifier = Modifier
                .weight(0.82f)
                .fillMaxHeight(),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = cancelLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = semanticColors.segFg,
                )
            }
        }
        Surface(
            onClick = onConfirm,
            enabled = confirmEnabled,
            interactionSource = confirmInteraction,
            shape = RoundedCornerShape(
                topStart = 10.dp,
                bottomStart = 10.dp,
                topEnd = 23.dp,
                bottomEnd = 23.dp,
            ),
            color = confirmBg,
            modifier = Modifier
                .weight(1.18f)
                .fillMaxHeight()
                .scale(confirmScale),
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                Text(
                    text = confirmLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = confirmFg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Recessed single-line Atelier input field with an optional embedded 1-tap `Paste` pill.
 */
@Composable
fun NytheAtelierInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    monospace: Boolean = false,
    showPaste: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onImeAction: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val semanticColors = LocalNytheSemanticColors.current
    val textFieldState = rememberTextFieldState(initialText = value)

    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }.collect { typed ->
            if (typed != value) {
                onValueChange(typed)
            }
        }
    }
    LaunchedEffect(value) {
        if (value != textFieldState.text.toString()) {
            textFieldState.setTextAndPlaceCursorAtEnd(value)
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = semanticColors.atelier.cardWell,
            border = BorderStroke(
                1.dp,
                if (value.isNotEmpty()) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)
                } else {
                    semanticColors.atelier.cardBorder
                },
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 8.dp, top = 11.dp, bottom = 11.dp),
            ) {
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier.weight(1f),
                ) {
                    if (textFieldState.text.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        state = textFieldState,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        keyboardOptions = keyboardOptions,
                        onKeyboardAction = onImeAction?.let { action ->
                            KeyboardActionHandler { action() }
                        },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (value.isNotEmpty()) {
                    Surface(
                        onClick = { onValueChange("") },
                        shape = CircleShape,
                        color = semanticColors.segBg,
                        modifier = Modifier.size(26.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = NytheIcons.Close,
                                contentDescription = "Clear",
                                tint = semanticColors.segFg,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                } else if (showPaste) {
                    Surface(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            val text = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim()
                            if (!text.isNullOrEmpty()) {
                                onValueChange(text)
                            }
                        },
                        shape = CircleShape,
                        color = semanticColors.segBg,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        ) {
                            Icon(
                                imageVector = NytheIcons.ContentPaste,
                                contentDescription = "Paste",
                                tint = semanticColors.segFg,
                                modifier = Modifier.size(13.dp),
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
            }
        }
    }
}

/**
 * Approved Bottom-Right Thumb-Reach Pill FAB (Section 8 — Polished Atelier AMOLED style):
 * Calm dark Atelier capsule matching the Aliases FAB aesthetic (zero glaring bright headlight).
 */
@Composable
fun NytheAtelierPillFab(
    label: String,
    icon: ImageVector = NytheIcons.Add,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semanticColors = LocalNytheSemanticColors.current
    val reducedMotion = LocalNytheReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion) 0.94f else 1f,
        animationSpec = NytheMotion.reflexSpring(reducedMotion),
        label = "atelierPillFabScale",
    )

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(18.dp),
        color = if (semanticColors.isDark) semanticColors.atelier.cardBgPressed else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.primary.copy(alpha = if (semanticColors.isDark) 0.42f else 0.30f),
        ),
        shadowElevation = if (semanticColors.isDark) 0.dp else 6.dp,
        modifier = modifier
            .height(50.dp)
            .scale(scale),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .background(Color.Transparent)
                .padding(horizontal = 16.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(19.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}
