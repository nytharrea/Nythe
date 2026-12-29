@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package dev.nythe.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nythe.app.ui.icons.NytheIcons
import dev.nythe.app.ui.theme.LocalNytheReducedMotion
import dev.nythe.app.ui.theme.LocalNytheSemanticColors
import dev.nythe.app.ui.theme.NytheAtelierSurfaceTokens
import dev.nythe.app.ui.theme.NytheTokens
import dev.nythe.app.ui.theme.buildColoredEmailString
import dev.nythe.ffi.FfiAppIconChoice
import dev.nythe.ffi.FfiSnackbarStyle
import kotlinx.coroutines.delay

/**
 * Dual-spring physics calibrated for Nythe Expressive Fluid motion (Section 28):
 * - Spatial spring: dock indicator, Boxvi elastic pills, FAB speed-dial, sheet transitions.
 * - Reflex spring: daily button/card press squish, copy checkmark morph, pause/pin state morph.
 */
object NytheMotion {
    fun <T> spatialSpring(reducedMotion: Boolean): SpringSpec<T> = if (reducedMotion) {
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh)
    } else {
        spring(dampingRatio = 0.76f, stiffness = 380f)
    }

    fun <T> reflexSpring(reducedMotion: Boolean): SpringSpec<T> = if (reducedMotion) {
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh)
    } else {
        spring(dampingRatio = 0.88f, stiffness = 650f)
    }
}

enum class SegmentedPosition {
    SINGLE,
    TOP,
    MIDDLE,
    BOTTOM,
}

fun segmentedPositionFor(index: Int, total: Int): SegmentedPosition = when {
    total <= 1 -> SegmentedPosition.SINGLE
    index == 0 -> SegmentedPosition.TOP
    index == total - 1 -> SegmentedPosition.BOTTOM
    else -> SegmentedPosition.MIDDLE
}

/**
 * Always-colored `@domain` monospace alias address renderer.
 * Never renders `@domain` in plain monochrome white/gray across any card, list, or sheet.
 */
@Composable
fun NytheAliasText(
    localPart: String,
    domain: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isWildcard: Boolean = false,
    style: TextStyle = MaterialTheme.typography.titleSmall,
    maxLines: Int = 1,
) {
    val semanticColors = LocalNytheSemanticColors.current
    val domainColor = NytheTokens.domainTint(domain, semanticColors.isDark)
    val localColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f)
        isWildcard -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(color = localColor, fontWeight = FontWeight.Bold)) {
                append(localPart)
            }
            if (domain.isNotEmpty()) {
                withStyle(
                    SpanStyle(
                        color = domainColor.copy(alpha = if (enabled) 0.74f else 0.45f),
                        fontWeight = FontWeight.Medium,
                    ),
                ) {
                    append("@")
                }
                withStyle(
                    SpanStyle(
                        color = domainColor.copy(alpha = if (enabled) 0.98f else 0.56f),
                        fontWeight = FontWeight.SemiBold,
                    ),
                ) {
                    append(domain)
                }
            }
        },
        style = style,
        fontFamily = FontFamily.Monospace,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

/**
 * Clean single-layer Nythe Atelier flat surface (zero bevels, zero double borders).
 * Draws the flat Atelier fill + optional tint overlay + delicate top highlight rim + 1.dp hairline.
 */
fun Modifier.nytheAtelierSurface(
    tokens: NytheAtelierSurfaceTokens,
    topRadius: Dp,
    bottomRadius: Dp = topRadius,
    pressed: Boolean = false,
    borderColor: Color = Color.Unspecified,
    borderWidth: Dp = 1.dp,
    tintOverlay: Color = Color.Transparent,
    fillOverride: Color = Color.Unspecified,
): Modifier = this.drawBehind {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return@drawBehind

    val topPx = topRadius.toPx().coerceAtMost(minOf(w, h) * 0.5f)
    val bottomPx = bottomRadius.toPx().coerceAtMost(minOf(w, h) * 0.5f)
    val outerPath = Path().apply {
        addRoundRect(
            RoundRect(
                left = 0f,
                top = 0f,
                right = w,
                bottom = h,
                topLeftCornerRadius = CornerRadius(topPx, topPx),
                topRightCornerRadius = CornerRadius(topPx, topPx),
                bottomRightCornerRadius = CornerRadius(bottomPx, bottomPx),
                bottomLeftCornerRadius = CornerRadius(bottomPx, bottomPx),
            ),
        )
    }

    val fill = when {
        fillOverride != Color.Unspecified -> fillOverride
        pressed -> tokens.cardBgPressed
        else -> tokens.cardBg
    }
    drawPath(path = outerPath, color = fill)
    if (tintOverlay != Color.Transparent) {
        drawPath(path = outerPath, color = tintOverlay)
    }

    // Subtle 1.dp top rim highlight (pure flat Atelier craft — zero bevel thickness)
    val glintInset = topPx.coerceAtMost(w * 0.35f)
    if (w > glintInset * 2f + 6f) {
        drawLine(
            brush = Brush.horizontalGradient(
                colorStops = arrayOf(
                    0.0f to Color.Transparent,
                    0.22f to tokens.cardTopRim,
                    0.78f to tokens.cardTopRim,
                    1.0f to Color.Transparent,
                ),
                startX = glintInset,
                endX = w - glintInset,
            ),
            start = Offset(glintInset, 1.dp.toPx()),
            end = Offset(w - glintInset, 1.dp.toPx()),
            strokeWidth = 1.dp.toPx(),
        )
    }

    val resolvedBorder = if (borderColor != Color.Unspecified) borderColor else tokens.cardBorder
    val strokePx = borderWidth.toPx()
    val halfStroke = strokePx * 0.5f
    val rimTopPx = (topPx - halfStroke).coerceAtLeast(0f)
    val rimBottomPx = (bottomPx - halfStroke).coerceAtLeast(0f)
    val rimPath = Path().apply {
        addRoundRect(
            RoundRect(
                left = halfStroke,
                top = halfStroke,
                right = w - halfStroke,
                bottom = h - halfStroke,
                topLeftCornerRadius = CornerRadius(rimTopPx, rimTopPx),
                topRightCornerRadius = CornerRadius(rimTopPx, rimTopPx),
                bottomRightCornerRadius = CornerRadius(rimBottomPx, rimBottomPx),
                bottomLeftCornerRadius = CornerRadius(rimBottomPx, rimBottomPx),
            ),
        )
    }
    drawPath(
        path = rimPath,
        color = resolvedBorder,
        style = Stroke(width = strokePx),
    )
}

/**
 * Recessed 1-tap copy address bar shared across alias card shapes & live Appearance previews.
 * Displays monospace alias with always-colored `@domain` + right copy icon with emerald check morph.
 */
@Composable
fun NytheRecessedCopyBar(
    localPart: String,
    domain: String,
    enabled: Boolean,
    isWildcard: Boolean,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val semanticColors = LocalNytheSemanticColors.current
    val reducedMotion = LocalNytheReducedMotion.current
    val haptics = LocalHapticFeedback.current
    var justCopied by remember(localPart, domain) { mutableStateOf(false) }

    LaunchedEffect(justCopied) {
        if (justCopied) {
            delay(1300)
            justCopied = false
        }
    }

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion) 0.985f else 1f,
        animationSpec = NytheMotion.reflexSpring(reducedMotion),
        label = "copyBarScale",
    )
    val borderColor by animateColorAsState(
        targetValue = if (justCopied) {
            semanticColors.success.copy(alpha = 0.52f)
        } else {
            semanticColors.atelier.cardBorder
        },
        animationSpec = tween(160),
        label = "copyBarBorder",
    )
    val bgColor by animateColorAsState(
        targetValue = if (justCopied) {
            semanticColors.successContainer.copy(alpha = if (semanticColors.isDark) 0.55f else 0.72f)
        } else {
            semanticColors.atelier.cardWell
        },
        animationSpec = tween(160),
        label = "copyBarBg",
    )

    Surface(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            justCopied = true
            onCopy()
        },
        interactionSource = interactionSource,
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .scale(scale),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(
                horizontal = if (compact) 10.dp else 12.dp,
                vertical = if (compact) 7.dp else 9.dp,
            ),
        ) {
            NytheAliasText(
                localPart = localPart,
                domain = domain,
                enabled = enabled,
                isWildcard = isWildcard,
                style = if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (justCopied) {
                    semanticColors.success.copy(alpha = 0.16f)
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
                },
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                ) {
                    Icon(
                        imageVector = if (justCopied) NytheIcons.Check else NytheIcons.ContentCopy,
                        contentDescription = if (justCopied) "Copied" else "Copy alias",
                        tint = if (justCopied) semanticColors.success else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp),
                    )
                    if (justCopied) {
                        Text(
                            text = "Copied",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = semanticColors.success,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Inline color-coded telemetry counts (`↗ Fwd` emerald, `⊘ Blk` amber, `↩ Sent/Rep` sky)
 * paired with a clean micro green/amber clean-delivery health ratio bar.
 */
@Composable
fun NytheTelemetryAndHealthBar(
    forwards: Long,
    blocks: Long,
    sentAndReplies: Long,
    modifier: Modifier = Modifier,
    showRatioBar: Boolean = true,
) {
    val semanticColors = LocalNytheSemanticColors.current
    val totalTraffic = forwards + blocks
    val cleanRatio = if (totalTraffic > 0L) (forwards.toFloat() / totalTraffic.toFloat()).coerceIn(0f, 1f) else 1f

    Column(
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TelemetryStatChip(
                icon = NytheIcons.NorthEast,
                value = forwards,
                tint = semanticColors.success,
                dimWhenZero = forwards == 0L,
            )
            TelemetryStatChip(
                icon = NytheIcons.Block,
                value = blocks,
                tint = semanticColors.shieldBlocked,
                dimWhenZero = blocks == 0L,
            )
            if (sentAndReplies > 0L) {
                TelemetryStatChip(
                    icon = NytheIcons.Reply,
                    value = sentAndReplies,
                    tint = semanticColors.sent,
                    dimWhenZero = false,
                )
            }
        }

        if (showRatioBar && totalTraffic > 0L) {
            NytheHealthRatioBar(
                cleanRatio = cleanRatio,
                hasBlocks = blocks > 0L,
            )
        }
    }
}

@Composable
private fun TelemetryStatChip(
    icon: ImageVector,
    value: Long,
    tint: Color,
    dimWhenZero: Boolean,
) {
    val effectiveTint = if (dimWhenZero) {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    } else {
        tint
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = effectiveTint,
            modifier = Modifier.size(12.dp),
        )
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.labelSmall,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
            color = effectiveTint,
        )
    }
}

@Composable
fun NytheHealthRatioBar(
    cleanRatio: Float,
    hasBlocks: Boolean,
    modifier: Modifier = Modifier,
    height: Dp = 3.5.dp,
) {
    val semanticColors = LocalNytheSemanticColors.current
    val clamped = cleanRatio.coerceIn(0f, 1f)
    Row(
        horizontalArrangement = Arrangement.spacedBy(if (hasBlocks && clamped > 0.02f && clamped < 0.98f) 3.dp else 0.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(height),
    ) {
        if (clamped > 0.01f) {
            Box(
                modifier = Modifier
                    .weight(clamped)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(semanticColors.success.copy(alpha = 0.85f)),
            )
        }
        val blockedShare = (1f - clamped).coerceAtLeast(0f)
        if (hasBlocks && blockedShare > 0.01f) {
            Box(
                modifier = Modifier
                    .weight(blockedShare)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(semanticColors.shieldBlocked.copy(alpha = 0.88f)),
            )
        }
    }
}

/**
 * Uppercase primary-tinted section header (`★ PINNED`, `PERSONALIZATION`, etc.).
 */
@Composable
fun NytheSectionHeader(
    title: String,
    meta: String? = null,
    leadingIcon: ImageVector? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp),
                )
            }
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        if (!meta.isNullOrBlank()) {
            Text(
                text = meta,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Material 3 Expressive segmented card item with clean flat Atelier hairline finish (zero bevels).
 */
@Composable
fun NytheSegmentedItem(
    position: SegmentedPosition,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    borderColor: Color = Color.Unspecified,
    tintOverlay: Color = Color.Transparent,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    content: @Composable () -> Unit,
) {
    val reducedMotion = LocalNytheReducedMotion.current
    val semanticColors = LocalNytheSemanticColors.current
    val useAtelierFill = containerColor == MaterialTheme.colorScheme.surfaceContainer
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val baseTop = when (position) {
        SegmentedPosition.SINGLE, SegmentedPosition.TOP -> NytheTokens.SegmentedOuterRadius
        SegmentedPosition.MIDDLE, SegmentedPosition.BOTTOM -> NytheTokens.SegmentedInnerRadius
    }
    val baseBottom = when (position) {
        SegmentedPosition.SINGLE, SegmentedPosition.BOTTOM -> NytheTokens.SegmentedOuterRadius
        SegmentedPosition.TOP, SegmentedPosition.MIDDLE -> NytheTokens.SegmentedInnerRadius
    }
    val topRadius by animateDpAsState(
        targetValue = if (pressed && onClick != null) NytheTokens.SegmentedPressedRadius else baseTop,
        animationSpec = NytheMotion.reflexSpring(reducedMotion),
        label = "segTopRadius",
    )
    val bottomRadius by animateDpAsState(
        targetValue = if (pressed && onClick != null) NytheTokens.SegmentedPressedRadius else baseBottom,
        animationSpec = NytheMotion.reflexSpring(reducedMotion),
        label = "segBottomRadius",
    )
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && onClick != null && !reducedMotion) 0.985f else 1f,
        animationSpec = NytheMotion.reflexSpring(reducedMotion),
        label = "segPressScale",
    )
    val shape = RoundedCornerShape(
        topStart = topRadius,
        topEnd = topRadius,
        bottomStart = bottomRadius,
        bottomEnd = bottomRadius,
    )

    val atelierModifier = if (useAtelierFill) {
        Modifier.nytheAtelierSurface(
            tokens = semanticColors.atelier,
            topRadius = topRadius,
            bottomRadius = bottomRadius,
            pressed = pressed && onClick != null,
            borderColor = borderColor,
            tintOverlay = tintOverlay,
        )
    } else {
        Modifier
    }
    val fallbackBorder = if (borderColor != Color.Unspecified) borderColor else semanticColors.hairlineBorder

    if (onClick != null) {
        Surface(
            onClick = onClick,
            interactionSource = interactionSource,
            shape = shape,
            color = if (useAtelierFill) Color.Transparent else containerColor,
            border = if (useAtelierFill) null else BorderStroke(1.dp, fallbackBorder),
            modifier = modifier
                .fillMaxWidth()
                .scale(pressScale),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(atelierModifier)
                    .padding(contentPadding),
            ) {
                content()
            }
        }
    } else {
        Surface(
            shape = shape,
            color = if (useAtelierFill) Color.Transparent else containerColor,
            border = if (useAtelierFill) null else BorderStroke(1.dp, fallbackBorder),
            modifier = modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(atelierModifier)
                    .padding(contentPadding),
            ) {
                content()
            }
        }
    }
}

data class NytheButtonGroupOption<T>(
    val value: T,
    val label: String,
    val badge: String? = null,
    val icon: ImageVector? = null,
)

/**
 * Boxvi / Material 3 Expressive connected ButtonGroup with elastic active weight expansion,
 * full-pill active morph, 3.dp inner seams, and tactile reflex spring press squish.
 */
@Composable
fun <T> NytheConnectedButtonGroup(
    options: List<NytheButtonGroupOption<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    height: Dp = if (compact) 36.dp else 42.dp,
) {
    val reducedMotion = LocalNytheReducedMotion.current
    val semanticColors = LocalNytheSemanticColors.current
    val haptics = LocalHapticFeedback.current
    val pillRadius = height / 2 + 4.dp

    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        options.forEachIndexed { index, option ->
            val isSelected = option.value == selected
            val interactionSource = remember { MutableInteractionSource() }
            val pressed by interactionSource.collectIsPressedAsState()
            val weight by animateFloatAsState(
                targetValue = if (isSelected && !reducedMotion) 1.18f else 0.94f,
                animationSpec = NytheMotion.reflexSpring(reducedMotion),
                label = "btnGroupWeight",
            )
            val pressScale by animateFloatAsState(
                targetValue = if (pressed && !reducedMotion) 0.95f else 1f,
                animationSpec = NytheMotion.reflexSpring(reducedMotion),
                label = "btnGroupScale",
            )
            val isFirst = index == 0
            val isLast = index == options.lastIndex
            val startRadius by animateDpAsState(
                targetValue = when {
                    pressed && !reducedMotion -> 11.dp
                    isSelected || isFirst -> pillRadius
                    else -> 9.dp
                },
                animationSpec = NytheMotion.reflexSpring(reducedMotion),
                label = "btnGroupStart",
            )
            val endRadius by animateDpAsState(
                targetValue = when {
                    pressed && !reducedMotion -> 11.dp
                    isSelected || isLast -> pillRadius
                    else -> 9.dp
                },
                animationSpec = NytheMotion.reflexSpring(reducedMotion),
                label = "btnGroupEnd",
            )
            val bgColor by animateColorAsState(
                targetValue = if (isSelected) semanticColors.segActiveBg else semanticColors.segBg,
                animationSpec = tween(160),
                label = "btnGroupBg",
            )
            val fgColor by animateColorAsState(
                targetValue = if (isSelected) semanticColors.segActiveFg else semanticColors.segFg,
                animationSpec = tween(160),
                label = "btnGroupFg",
            )

            Surface(
                onClick = {
                    if (!isSelected) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(option.value)
                    }
                },
                interactionSource = interactionSource,
                shape = RoundedCornerShape(
                    topStart = startRadius,
                    bottomStart = startRadius,
                    topEnd = endRadius,
                    bottomEnd = endRadius,
                ),
                color = bgColor,
                shadowElevation = if (isSelected) 2.dp else 0.dp,
                modifier = Modifier
                    .weight(weight)
                    .height(height)
                    .scale(pressScale),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 8.dp),
                ) {
                    if (option.icon != null) {
                        Icon(
                            imageVector = option.icon,
                            contentDescription = null,
                            tint = fgColor,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                    }
                    Text(
                        text = option.label,
                        style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = fgColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!option.badge.isNullOrBlank()) {
                        Spacer(Modifier.width(5.dp))
                        Surface(
                            shape = CircleShape,
                            color = if (isSelected) {
                                fgColor
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.85f)
                            },
                        ) {
                            Text(
                                text = option.badge,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) bgColor else fgColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

data class NytheConnectedActionButton(
    val label: String,
    val icon: ImageVector? = null,
    val containerColor: Color = Color.Unspecified,
    val contentColor: Color = Color.Unspecified,
    val borderColor: Color = Color.Transparent,
    val enabled: Boolean = true,
    val weight: Float = 1f,
    val onClick: () -> Unit,
)

/**
 * Boxvi connected action bar (`[ Cancel | Confirm ]`, `[ Send | Copy | Pause ]`, `[ Copy | Open Mail ]`)
 * with full-pill outer caps, crisp 3.dp inner seams, and tactile reflex squish.
 */
@Composable
fun NytheConnectedActionRow(
    actions: List<NytheConnectedActionButton>,
    modifier: Modifier = Modifier,
    height: Dp = 46.dp,
) {
    val reducedMotion = LocalNytheReducedMotion.current
    val semanticColors = LocalNytheSemanticColors.current
    val haptics = LocalHapticFeedback.current
    val outerRadius = height / 2 + 2.dp

    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(height),
    ) {
        actions.forEachIndexed { index, action ->
            val isFirst = index == 0
            val isLast = index == actions.lastIndex
            val interactionSource = remember { MutableInteractionSource() }
            val pressed by interactionSource.collectIsPressedAsState()
            val scale by animateFloatAsState(
                targetValue = if (pressed && action.enabled && !reducedMotion) 0.96f else 1f,
                animationSpec = NytheMotion.reflexSpring(reducedMotion),
                label = "connActionScale",
            )
            val startRadius = if (isFirst) outerRadius else 9.dp
            val endRadius = if (isLast) outerRadius else 9.dp
            val bg = if (action.containerColor != Color.Unspecified) action.containerColor else semanticColors.segBg
            val fg = if (action.contentColor != Color.Unspecified) action.contentColor else semanticColors.segFg

            Surface(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    action.onClick()
                },
                enabled = action.enabled,
                interactionSource = interactionSource,
                shape = RoundedCornerShape(
                    topStart = startRadius,
                    bottomStart = startRadius,
                    topEnd = endRadius,
                    bottomEnd = endRadius,
                ),
                color = if (action.enabled) bg else bg.copy(alpha = 0.45f),
                border = if (action.borderColor != Color.Transparent) BorderStroke(1.dp, action.borderColor) else null,
                modifier = Modifier
                    .weight(action.weight)
                    .fillMaxHeight()
                    .scale(scale),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 10.dp),
                ) {
                    if (action.icon != null) {
                        Icon(
                            imageVector = action.icon,
                            contentDescription = null,
                            tint = if (action.enabled) fg else fg.copy(alpha = 0.45f),
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        text = action.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (action.enabled) fg else fg.copy(alpha = 0.45f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Shape-morphing Material 3 Expressive chip (`10.dp` tonal segment -> `CircleShape` bright active pill).
 */
@Composable
fun NytheMorphChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    showCheckmark: Boolean = true,
    surfaceColor: Color = Color.Unspecified,
) {
    val reducedMotion = LocalNytheReducedMotion.current
    val semanticColors = LocalNytheSemanticColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val unselectedBg = if (surfaceColor == Color.Unspecified) semanticColors.segBg else surfaceColor

    val cornerRadius by animateDpAsState(
        targetValue = when {
            pressed && !reducedMotion -> 11.dp
            selected -> 20.dp
            else -> 10.dp
        },
        animationSpec = NytheMotion.reflexSpring(reducedMotion),
        label = "chipRadius",
    )
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && enabled && !reducedMotion) 0.94f else 1f,
        animationSpec = NytheMotion.reflexSpring(reducedMotion),
        label = "chipScale",
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) semanticColors.segActiveBg else unselectedBg,
        animationSpec = tween(160),
        label = "chipBg",
    )
    val fgColor by animateColorAsState(
        targetValue = if (selected) semanticColors.segActiveFg else semanticColors.segFg,
        animationSpec = tween(160),
        label = "chipFg",
    )

    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(cornerRadius),
        color = bgColor,
        shadowElevation = if (selected) 2.dp else 0.dp,
        modifier = modifier
            .height(34.dp)
            .scale(pressScale),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 12.dp),
        ) {
            if (selected && showCheckmark) {
                Icon(
                    imageVector = NytheIcons.Check,
                    contentDescription = null,
                    tint = fgColor,
                    modifier = Modifier.size(14.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = fgColor.copy(alpha = if (enabled) 1f else 0.45f),
                maxLines = 1,
            )
        }
    }
}

data class SlidingFilterItem<T>(
    val value: T,
    val label: String,
    val badge: String? = null,
    val isDestructive: Boolean = false,
)

/**
 * Connected Boxvi Filter Bar (`All · Active · Paused · Pinned · Trash`) with elastic active expansion
 * and neighbor-facing corner softening.
 */
@Composable
fun <T> NytheSlidingFilterTrack(
    items: List<SlidingFilterItem<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = LocalNytheReducedMotion.current
    val semanticColors = LocalNytheSemanticColors.current
    val haptics = LocalHapticFeedback.current
    val selectedIndex = items.indexOfFirst { it.value == selected }

    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(38.dp),
    ) {
        items.forEachIndexed { index, item ->
            val isSelected = item.value == selected
            val interactionSource = remember { MutableInteractionSource() }
            val pressed by interactionSource.collectIsPressedAsState()
            val isFirst = index == 0
            val isLast = index == items.lastIndex
            val leftOfSelected = selectedIndex >= 0 && index == selectedIndex - 1
            val rightOfSelected = selectedIndex >= 0 && index == selectedIndex + 1

            val baseWeight = when {
                !item.badge.isNullOrBlank() -> 1.18f
                item.label.length <= 3 -> 0.80f
                item.label.length >= 6 -> 1.06f
                else -> 0.98f
            }
            val slotWeight by animateFloatAsState(
                targetValue = if (isSelected && !reducedMotion) baseWeight + 0.16f else baseWeight,
                animationSpec = NytheMotion.spatialSpring(reducedMotion),
                label = "filterSlotWeight",
            )
            val pressScale by animateFloatAsState(
                targetValue = if (pressed && !reducedMotion) 0.94f else 1f,
                animationSpec = NytheMotion.reflexSpring(reducedMotion),
                label = "filterPressScale",
            )
            val startRadius by animateDpAsState(
                targetValue = when {
                    pressed && !reducedMotion -> 11.dp
                    isSelected || isFirst -> 24.dp
                    rightOfSelected && !reducedMotion -> 14.dp
                    else -> 9.dp
                },
                animationSpec = NytheMotion.spatialSpring(reducedMotion),
                label = "filterStartRadius",
            )
            val endRadius by animateDpAsState(
                targetValue = when {
                    pressed && !reducedMotion -> 11.dp
                    isSelected || isLast -> 24.dp
                    leftOfSelected && !reducedMotion -> 14.dp
                    else -> 9.dp
                },
                animationSpec = NytheMotion.spatialSpring(reducedMotion),
                label = "filterEndRadius",
            )
            val bgColor by animateColorAsState(
                targetValue = when {
                    isSelected && item.isDestructive -> MaterialTheme.colorScheme.errorContainer
                    isSelected -> semanticColors.segActiveBg
                    else -> semanticColors.segBg
                },
                animationSpec = tween(160),
                label = "filterBgColor",
            )
            val fgColor by animateColorAsState(
                targetValue = when {
                    isSelected && item.isDestructive -> MaterialTheme.colorScheme.error
                    isSelected -> semanticColors.segActiveFg
                    else -> semanticColors.segFg
                },
                animationSpec = tween(160),
                label = "filterFgColor",
            )

            Surface(
                onClick = {
                    if (!isSelected) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(item.value)
                    }
                },
                interactionSource = interactionSource,
                shape = RoundedCornerShape(
                    topStart = startRadius,
                    bottomStart = startRadius,
                    topEnd = endRadius,
                    bottomEnd = endRadius,
                ),
                color = bgColor,
                shadowElevation = if (isSelected) 2.dp else 0.dp,
                modifier = Modifier
                    .weight(slotWeight)
                    .fillMaxHeight()
                    .scale(pressScale),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 4.dp),
                ) {
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = fgColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!item.badge.isNullOrBlank()) {
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = item.badge,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = fgColor.copy(alpha = 0.82f),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

data class SplitMenuEntry(
    val label: String,
    val badge: String? = null,
    val selected: Boolean = false,
    val onClick: () -> Unit,
)

/**
 * Connected SplitButton (outer pill caps + 3.dp seam + rotating chevron trailing button).
 */
@Composable
fun NytheSplitButton(
    label: String,
    icon: ImageVector,
    onPrimaryClick: () -> Unit,
    menuEntries: List<SplitMenuEntry>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = Color.Unspecified,
    contentColor: Color = Color.Unspecified,
    borderColor: Color = Color.Transparent,
) {
    val reducedMotion = LocalNytheReducedMotion.current
    val semanticColors = LocalNytheSemanticColors.current
    var expanded by remember { mutableStateOf(false) }
    val primaryInteraction = remember { MutableInteractionSource() }
    val primaryPressed by primaryInteraction.collectIsPressedAsState()
    val trailInteraction = remember { MutableInteractionSource() }
    val trailPressed by trailInteraction.collectIsPressedAsState()

    val resolvedBg = if (containerColor == Color.Unspecified) semanticColors.segBg else containerColor
    val resolvedFg = if (contentColor == Color.Unspecified) semanticColors.segFg else contentColor
    val trailBg by animateColorAsState(
        targetValue = if (expanded) semanticColors.segActiveBg else resolvedBg,
        animationSpec = tween(160),
        label = "splitTrailBg",
    )
    val trailFg by animateColorAsState(
        targetValue = if (expanded) semanticColors.segActiveFg else resolvedFg,
        animationSpec = tween(160),
        label = "splitTrailFg",
    )
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = NytheMotion.reflexSpring(reducedMotion),
        label = "splitChevron",
    )
    val trailingStartRadius by animateDpAsState(
        targetValue = when {
            trailPressed && !reducedMotion -> 11.dp
            expanded -> 22.dp
            else -> 8.dp
        },
        animationSpec = NytheMotion.reflexSpring(reducedMotion),
        label = "splitTrailRadius",
    )
    val primaryScale by animateFloatAsState(
        targetValue = if (primaryPressed && enabled && !reducedMotion) 0.95f else 1f,
        animationSpec = NytheMotion.reflexSpring(reducedMotion),
        label = "splitPrimaryScale",
    )
    val trailScale by animateFloatAsState(
        targetValue = if (trailPressed && enabled && !reducedMotion) 0.94f else 1f,
        animationSpec = NytheMotion.reflexSpring(reducedMotion),
        label = "splitTrailScale",
    )

    Box(modifier = modifier) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
        ) {
            Surface(
                onClick = onPrimaryClick,
                enabled = enabled,
                interactionSource = primaryInteraction,
                shape = RoundedCornerShape(
                    topStart = 22.dp,
                    bottomStart = 22.dp,
                    topEnd = 8.dp,
                    bottomEnd = 8.dp,
                ),
                color = resolvedBg,
                border = if (borderColor == Color.Transparent) null else BorderStroke(1.dp, borderColor),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .scale(primaryScale),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 10.dp),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = resolvedFg.copy(alpha = if (enabled) 1f else 0.45f),
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = resolvedFg.copy(alpha = if (enabled) 1f else 0.45f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Surface(
                onClick = { expanded = !expanded },
                enabled = enabled,
                interactionSource = trailInteraction,
                shape = RoundedCornerShape(
                    topStart = trailingStartRadius,
                    bottomStart = trailingStartRadius,
                    topEnd = 22.dp,
                    bottomEnd = 22.dp,
                ),
                color = trailBg,
                border = if (expanded || borderColor == Color.Transparent) null else BorderStroke(1.dp, borderColor),
                modifier = Modifier
                    .width(38.dp)
                    .fillMaxHeight()
                    .scale(trailScale),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = NytheIcons.KeyboardArrowDown,
                        contentDescription = "More options",
                        tint = trailFg.copy(alpha = if (enabled) 1f else 0.45f),
                        modifier = Modifier
                            .size(18.dp)
                            .rotate(chevronRotation),
                    )
                }
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(20.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            for (entry in menuEntries) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = entry.label,
                            fontWeight = if (entry.selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (entry.selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                    },
                    trailingIcon = when {
                        entry.selected -> {
                            {
                                Icon(
                                    NytheIcons.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        !entry.badge.isNullOrBlank() -> {
                            {
                                Text(
                                    text = entry.badge,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        else -> null
                    },
                    onClick = {
                        expanded = false
                        entry.onClick()
                    },
                )
            }
        }
    }
}

/**
 * PullToRefreshBox with floating circular refresh capsule.
 */
@Composable
fun NythePullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val pullState = rememberPullToRefreshState()
    LaunchedEffect(isRefreshing, pullState.isAnimating) {
        if (!isRefreshing && !pullState.isAnimating && pullState.distanceFraction > 0.01f) {
            pullState.animateToHidden()
        }
    }
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        state = pullState,
        modifier = modifier,
        indicator = {
            NytheRefreshIndicator(
                state = pullState,
                isRefreshing = isRefreshing,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        },
        content = content,
    )
}

@Composable
private fun NytheRefreshIndicator(
    state: PullToRefreshState,
    isRefreshing: Boolean,
    modifier: Modifier = Modifier,
) {
    val semanticColors = LocalNytheSemanticColors.current
    val reducedMotion = LocalNytheReducedMotion.current
    val haptics = LocalHapticFeedback.current
    val fraction = state.distanceFraction
    val visible = isRefreshing || fraction > 0.01f
    if (!visible) return

    val progress = fraction.coerceIn(0f, 1f)
    val thresholdReached = !isRefreshing && fraction >= 1f

    LaunchedEffect(thresholdReached) {
        if (thresholdReached) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    val targetOffsetY = if (isRefreshing) {
        14.dp
    } else {
        (fraction.coerceAtMost(1.35f) * 44f - 10f).coerceAtLeast(-8f).dp
    }
    val animatedOffsetY by animateDpAsState(
        targetValue = targetOffsetY,
        animationSpec = NytheMotion.reflexSpring(reducedMotion),
        label = "refreshOffsetY",
    )
    val scale by animateFloatAsState(
        targetValue = when {
            isRefreshing -> 1f
            thresholdReached -> 1.06f
            else -> (0.62f + progress * 0.38f).coerceIn(0.62f, 1f)
        },
        animationSpec = NytheMotion.reflexSpring(reducedMotion),
        label = "refreshScale",
    )
    val capsuleBg by animateColorAsState(
        targetValue = if (thresholdReached) semanticColors.segActiveBg else semanticColors.atelier.dockBg,
        animationSpec = tween(160),
        label = "refreshBg",
    )
    val capsuleFg by animateColorAsState(
        targetValue = if (thresholdReached) semanticColors.segActiveFg else MaterialTheme.colorScheme.primary,
        animationSpec = tween(160),
        label = "refreshFg",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            thresholdReached -> Color.Transparent
            isRefreshing -> MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)
            else -> semanticColors.atelier.dockBorder
        },
        animationSpec = tween(160),
        label = "refreshBorder",
    )

    Surface(
        shape = CircleShape,
        color = capsuleBg,
        border = if (borderColor == Color.Transparent) null else BorderStroke(1.dp, borderColor),
        shadowElevation = 6.dp,
        modifier = modifier
            .offset(y = animatedOffsetY)
            .size(40.dp)
            .scale(scale)
            .alpha(if (isRefreshing) 1f else (progress * 1.4f).coerceIn(0f, 1f)),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            if (isRefreshing) {
                CircularProgressIndicator(
                    strokeWidth = 2.4.dp,
                    strokeCap = StrokeCap.Round,
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                    modifier = Modifier.size(20.dp),
                )
            } else {
                val trackTint = capsuleFg.copy(alpha = 0.16f)
                Canvas(modifier = Modifier.size(28.dp)) {
                    val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                    drawArc(
                        color = trackTint,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = stroke,
                    )
                    drawArc(
                        color = capsuleFg,
                        startAngle = -90f + (progress * 90f),
                        sweepAngle = (progress * 300f).coerceAtLeast(18f),
                        useCenter = false,
                        style = stroke,
                    )
                }
                Icon(
                    imageVector = NytheIcons.Refresh,
                    contentDescription = "Pull to refresh",
                    tint = capsuleFg,
                    modifier = Modifier
                        .size(16.dp)
                        .rotate(if (reducedMotion) 0f else progress * 240f),
                )
            }
        }
    }
}

/**
 * Polished Preview 25 Atelier AMOLED Speed-Dial FAB (Section 21):
 * - Collapsed: refined dark Atelier capsule (`surface-2` + accent hairline border + accent `+` icon + ink label).
 * - Expanded: calm dark Atelier speed-dial pills (ZERO blinding white glare on AMOLED) with semantic monochrome
 *   right icons (`Quick Random` emerald bolt, `Custom Alias` primary edit, `Wildcard Alias` amber spark)
 *   and matching dark circular `×` close orb.
 */
@Composable
fun NytheFabMenuOverlay(
    expanded: Boolean,
    onToggle: (Boolean) -> Unit,
    onQuickRandom: () -> Unit,
    onCustomAlias: () -> Unit,
    onWildcardAlias: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = LocalNytheReducedMotion.current
    val semanticColors = LocalNytheSemanticColors.current
    val haptics = LocalHapticFeedback.current
    val fabInteraction = remember { MutableInteractionSource() }
    val fabPressed by fabInteraction.collectIsPressedAsState()

    val iconRotation by animateFloatAsState(
        targetValue = if (expanded) 135f else 0f,
        animationSpec = NytheMotion.spatialSpring(reducedMotion),
        label = "fabRotate",
    )
    val fabRadius by animateDpAsState(
        targetValue = when {
            fabPressed && !reducedMotion -> 14.dp
            expanded -> 27.dp
            else -> 18.dp
        },
        animationSpec = NytheMotion.spatialSpring(reducedMotion),
        label = "fabRadius",
    )
    val fabScale by animateFloatAsState(
        targetValue = if (fabPressed && !reducedMotion) 0.93f else 1f,
        animationSpec = NytheMotion.reflexSpring(reducedMotion),
        label = "fabScale",
    )

    val fabBg = if (semanticColors.isDark) {
        semanticColors.atelier.cardBgPressed
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }
    val fabBorder = if (expanded) {
        semanticColors.atelier.dockBorder
    } else {
        MaterialTheme.colorScheme.primary.copy(alpha = if (semanticColors.isDark) 0.42f else 0.34f)
    }
    val fabTextColor = MaterialTheme.colorScheme.onSurface
    val fabIconColor = if (expanded) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary

    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(150)),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = if (semanticColors.isDark) 0.62f else 0.32f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onToggle(false) },
                    ),
            )
        }

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 84.dp),
        ) {
            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn(tween(170)) +
                    slideInVertically(NytheMotion.spatialSpring(reducedMotion)) { it / 2 } +
                    scaleIn(NytheMotion.spatialSpring(reducedMotion), initialScale = 0.86f),
                exit = fadeOut(tween(130)) +
                    slideOutVertically(tween(130)) { it / 3 } +
                    scaleOut(tween(130), targetScale = 0.90f),
            ) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FabMenuPillItem(
                        label = "Wildcard Alias",
                        icon = NytheIcons.AutoAwesome,
                        containerColor = fabBg,
                        borderColor = semanticColors.atelier.dockBorder,
                        contentColor = fabTextColor,
                        iconTint = semanticColors.shieldBlocked,
                        onClick = {
                            onToggle(false)
                            onWildcardAlias()
                        },
                    )
                    FabMenuPillItem(
                        label = "Custom Alias",
                        icon = NytheIcons.Edit,
                        containerColor = fabBg,
                        borderColor = semanticColors.atelier.dockBorder,
                        contentColor = fabTextColor,
                        iconTint = MaterialTheme.colorScheme.primary,
                        onClick = {
                            onToggle(false)
                            onCustomAlias()
                        },
                    )
                    FabMenuPillItem(
                        label = "Quick Random",
                        icon = NytheIcons.Bolt,
                        containerColor = fabBg,
                        borderColor = semanticColors.atelier.dockBorder,
                        contentColor = fabTextColor,
                        iconTint = semanticColors.success,
                        onClick = {
                            onToggle(false)
                            onQuickRandom()
                        },
                    )
                }
            }

            Surface(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggle(!expanded)
                },
                interactionSource = fabInteraction,
                shape = RoundedCornerShape(fabRadius),
                color = fabBg,
                border = BorderStroke(1.dp, fabBorder),
                shadowElevation = if (semanticColors.isDark) 6.dp else 8.dp,
                modifier = Modifier
                    .height(54.dp)
                    .scale(fabScale),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = if (expanded) 16.dp else 18.dp),
                ) {
                    Icon(
                        imageVector = NytheIcons.Add,
                        contentDescription = if (expanded) "Close new alias menu" else "New Alias",
                        tint = fabIconColor,
                        modifier = Modifier
                            .size(21.dp)
                            .rotate(iconRotation),
                    )
                    AnimatedVisibility(visible = !expanded) {
                        Row {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "New Alias",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = fabTextColor,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FabMenuPillItem(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    borderColor: Color,
    contentColor: Color,
    iconTint: Color,
    onClick: () -> Unit,
) {
    val reducedMotion = LocalNytheReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion) 0.94f else 1f,
        animationSpec = NytheMotion.reflexSpring(reducedMotion),
        label = "fabMenuItemScale",
    )
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 6.dp,
        modifier = Modifier.scale(scale),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(start = 16.dp, end = 12.dp, top = 11.dp, bottom = 11.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
            )
            Surface(
                shape = CircleShape,
                color = iconTint.copy(alpha = 0.14f),
                modifier = Modifier.size(28.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

/**
 * All 3 approved selectable Snackbar / Toast styles (Section 11):
 * - 1A (`FLOATING_PILL` — Default): Pure-dark floating pill above bottom dock with semantic icon badge & 1-tap action.
 * - 1B (`TOP_BANNER`): Drops cleanly under status bar with animated auto-dismiss progress hairline.
 * - 1C (`SPLIT_CARD`): Floating card matching Airlock Keycard geometry (3.dp semantic spine + title + colored `@domain`).
 */
@Composable
fun NytheSnackbarOverlay(
    style: FfiSnackbarStyle,
    message: String,
    isError: Boolean,
    email: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    autoDismissMs: Long = 3400L,
) {
    val semanticColors = LocalNytheSemanticColors.current
    val reducedMotion = LocalNytheReducedMotion.current
    val isDark = semanticColors.isDark

    val lowerMsg = message.lowercase()
    val accent = when {
        isError -> MaterialTheme.colorScheme.error
        lowerMsg.contains("paused") || lowerMsg.contains("trash") -> semanticColors.shieldBlocked
        lowerMsg.contains("copied") -> MaterialTheme.colorScheme.primary
        else -> semanticColors.success
    }
    val leadingIcon = when {
        isError -> NytheIcons.ErrorOutline
        lowerMsg.contains("paused") -> NytheIcons.PauseCircle
        lowerMsg.contains("trash") || lowerMsg.contains("deleted") -> NytheIcons.Delete
        lowerMsg.contains("copied") -> NytheIcons.ContentCopy
        else -> NytheIcons.CheckCircle
    }

    val progress = remember(message, email, style) { Animatable(1f) }
    LaunchedEffect(message, email, style, isError) {
        val duration = if (isError) 4400L else autoDismissMs
        if (style == FfiSnackbarStyle.TOP_BANNER && !reducedMotion) {
            progress.snapTo(1f)
            progress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = duration.toInt(), easing = LinearEasing),
            )
        } else {
            delay(duration)
        }
        onDismiss()
    }

    val surfaceBg = if (isDark) semanticColors.atelier.cardBgPressed else MaterialTheme.colorScheme.surfaceContainerLowest
    val borderColor = if (isError) {
        MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
    } else {
        semanticColors.atelier.dockBorder
    }

    val emailInText = email ?: remember(message) {
        Regex("[A-Za-z0-9._%+\\-*]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}").find(message)?.value
    }
    val headlineText = remember(message, emailInText) {
        if (emailInText != null && message.contains(emailInText)) {
            message.replace(emailInText, "").trim().trimEnd(':', '·', '-').ifBlank { "Updated" }
        } else {
            message
        }
    }

    when (style) {
        FfiSnackbarStyle.FLOATING_PILL -> {
            Surface(
                onClick = onDismiss,
                shape = CircleShape,
                color = surfaceBg,
                border = BorderStroke(1.dp, borderColor),
                shadowElevation = 8.dp,
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 9.dp, bottom = 9.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = accent.copy(alpha = 0.16f),
                        modifier = Modifier.size(30.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = leadingIcon,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = headlineText,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = if (emailInText != null) 1 else 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (emailInText != null) {
                            Text(
                                text = buildColoredEmailString(
                                    email = emailInText,
                                    darkTheme = isDark,
                                    localColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (!actionLabel.isNullOrBlank() && onAction != null) {
                        Surface(
                            onClick = {
                                onAction()
                                onDismiss()
                            },
                            shape = CircleShape,
                            color = accent.copy(alpha = 0.16f),
                        ) {
                            Text(
                                text = actionLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        }

        FfiSnackbarStyle.TOP_BANNER -> {
            Surface(
                onClick = onDismiss,
                shape = RoundedCornerShape(18.dp),
                color = surfaceBg,
                border = BorderStroke(1.dp, borderColor),
                shadowElevation = 8.dp,
                modifier = modifier
                    .statusBarsPadding()
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Icon(
                            imageVector = leadingIcon,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(18.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = headlineText,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (emailInText != null) {
                                Text(
                                    text = buildColoredEmailString(
                                        email = emailInText,
                                        darkTheme = isDark,
                                        localColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (!actionLabel.isNullOrBlank() && onAction != null) {
                            Surface(
                                onClick = {
                                    onAction()
                                    onDismiss()
                                },
                                shape = CircleShape,
                                color = accent.copy(alpha = 0.16f),
                            ) {
                                Text(
                                    text = actionLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = accent,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp)
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress.value.coerceIn(0f, 1f))
                                .fillMaxHeight()
                                .background(accent),
                        )
                    }
                }
            }
        }

        FfiSnackbarStyle.SPLIT_CARD -> {
            Surface(
                onClick = onDismiss,
                shape = RoundedCornerShape(18.dp),
                color = surfaceBg,
                border = BorderStroke(1.dp, borderColor),
                shadowElevation = 8.dp,
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 10.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(34.dp)
                            .clip(CircleShape)
                            .background(accent),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = headlineText,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = if (emailInText != null) 1 else 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (emailInText != null) {
                            Text(
                                text = buildColoredEmailString(
                                    email = emailInText,
                                    darkTheme = isDark,
                                    localColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (!actionLabel.isNullOrBlank() && onAction != null) {
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            onClick = {
                                onAction()
                                onDismiss()
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = accent.copy(alpha = 0.16f),
                        ) {
                            Text(
                                text = actionLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 3-stage Nythe launch splash overlay.
 */
@Composable
fun NytheLaunchSplashOverlay(
    reducedMotion: Boolean,
    iconChoice: FfiAppIconChoice = FfiAppIconChoice.CLASSIC_BLUE_RED,
    onFinished: () -> Unit,
) {
    var started by remember { mutableStateOf(false) }
    var exiting by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        started = true
        if (reducedMotion) {
            delay(280)
            exiting = true
            delay(150)
            onFinished()
        } else {
            delay(920)
            exiting = true
            delay(280)
            onFinished()
        }
    }

    val containerAlpha by animateFloatAsState(
        targetValue = if (exiting) 0f else 1f,
        animationSpec = tween(if (reducedMotion) 140 else 260, easing = FastOutSlowInEasing),
        label = "splashContainerAlpha",
    )
    val containerScale by animateFloatAsState(
        targetValue = if (exiting && !reducedMotion) 1.04f else 1f,
        animationSpec = tween(260, easing = FastOutSlowInEasing),
        label = "splashContainerScale",
    )
    val markScale by animateFloatAsState(
        targetValue = if (started) 1f else if (reducedMotion) 1f else 0.58f,
        animationSpec = NytheMotion.spatialSpring(reducedMotion),
        label = "splashMarkScale",
    )
    val markRotation by animateFloatAsState(
        targetValue = if (started || reducedMotion) 0f else -8f,
        animationSpec = NytheMotion.spatialSpring(reducedMotion),
        label = "splashMarkRot",
    )
    val chevronProgress by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = if (reducedMotion) {
            tween(1)
        } else {
            tween(durationMillis = 360, delayMillis = 160, easing = FastOutSlowInEasing)
        },
        label = "splashChevron",
    )
    val slashProgress by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = if (reducedMotion) {
            tween(1)
        } else {
            tween(durationMillis = 320, delayMillis = 380, easing = FastOutSlowInEasing)
        },
        label = "splashSlash",
    )
    val ringScale by animateFloatAsState(
        targetValue = if (started && !reducedMotion) 1.85f else 0.65f,
        animationSpec = tween(durationMillis = 760, delayMillis = 320, easing = FastOutSlowInEasing),
        label = "splashRingScale",
    )
    val ringAlpha by animateFloatAsState(
        targetValue = if (started && !reducedMotion) 0f else 0.42f,
        animationSpec = tween(durationMillis = 760, delayMillis = 320, easing = FastOutSlowInEasing),
        label = "splashRingAlpha",
    )
    val wordAlpha by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 120 else 300,
            delayMillis = if (reducedMotion) 0 else 420,
        ),
        label = "splashWordAlpha",
    )
    val wordOffsetY by animateDpAsState(
        targetValue = if (started || reducedMotion) 0.dp else 12.dp,
        animationSpec = tween(
            durationMillis = 300,
            delayMillis = 420,
            easing = FastOutSlowInEasing,
        ),
        label = "splashWordOffset",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .alpha(containerAlpha)
            .scale(containerScale)
            .background(MaterialTheme.colorScheme.background),
    ) {
        Box(
            modifier = Modifier
                .size(280.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.20f),
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.04f),
                            Color.Transparent,
                        ),
                    ),
                ),
        )

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.Center) {
                if (!reducedMotion) {
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .scale(ringScale)
                            .alpha(ringAlpha)
                            .clip(CircleShape),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Transparent,
                            border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.48f)),
                            modifier = Modifier.fillMaxSize(),
                        ) {}
                    }
                }

                NytheBrandIcon(
                    choice = iconChoice,
                    cornerRadius = 24.dp,
                    chevronProgress = chevronProgress,
                    slashProgress = slashProgress,
                    modifier = Modifier
                        .size(92.dp)
                        .scale(markScale)
                        .rotate(markRotation),
                )
            }

            Spacer(Modifier.height(18.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .alpha(wordAlpha)
                    .offset(y = wordOffsetY),
            ) {
                Text(
                    text = "Nythe",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.6).sp,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Email Aliases for Mailx",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * Material 3 Expressive Switch with checkmark inside active thumb.
 */
@Composable
fun NytheSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val semanticColors = LocalNytheSemanticColors.current
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        modifier = modifier,
        colors = SwitchDefaults.colors(
            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
            checkedTrackColor = MaterialTheme.colorScheme.primary,
            checkedBorderColor = Color.Transparent,
            checkedIconColor = MaterialTheme.colorScheme.primary,
            uncheckedThumbColor = MaterialTheme.colorScheme.outline,
            uncheckedTrackColor = MaterialTheme.colorScheme.onSurface.copy(
                alpha = if (semanticColors.isDark) 0.09f else 0.08f,
            ),
            uncheckedBorderColor = MaterialTheme.colorScheme.outline.copy(
                alpha = if (semanticColors.isDark) 0.62f else 0.56f,
            ),
        ),
        thumbContent = if (checked) {
            {
                Icon(
                    imageVector = NytheIcons.Check,
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize),
                )
            }
        } else {
            null
        },
    )
}

/**
 * Signature Nythe sub-screen top bar: circular tonal Back button + bold title + optional trailing actions.
 */
@Composable
fun NytheSubScreenTopBar(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val semanticColors = LocalNytheSemanticColors.current
    val reducedMotion = LocalNytheReducedMotion.current
    val backInteraction = remember { MutableInteractionSource() }
    val backPressed by backInteraction.collectIsPressedAsState()
    val backScale by animateFloatAsState(
        targetValue = if (backPressed && !reducedMotion) 0.92f else 1f,
        animationSpec = NytheMotion.reflexSpring(reducedMotion),
        label = "subTopBarBackScale",
    )
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .statusBarsPadding()
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Surface(
                onClick = onBack,
                interactionSource = backInteraction,
                shape = CircleShape,
                color = semanticColors.segBg,
                modifier = Modifier
                    .size(38.dp)
                    .scale(backScale),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = NytheIcons.ArrowBack,
                        contentDescription = "Back",
                        tint = semanticColors.segFg,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.4).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                content = trailing,
            )
        }
    }
}

/**
 * Signature Nythe modal bottom-sheet header: monochrome squircle icon badge + bold title + subtitle.
 */
@Composable
fun NytheSheetHeader(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    iconBg: Color = Color.Unspecified,
    iconTint: Color = Color.Unspecified,
) {
    val semanticColors = LocalNytheSemanticColors.current
    val resolvedTint = if (iconTint != Color.Unspecified) iconTint else MaterialTheme.colorScheme.primary
    val resolvedBg = if (iconBg != Color.Unspecified) {
        iconBg
    } else {
        resolvedTint.copy(alpha = if (semanticColors.isDark) 0.14f else 0.11f)
    }
    val resolvedBorder = resolvedTint.copy(alpha = if (semanticColors.isDark) 0.25f else 0.19f)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = resolvedBg,
            border = BorderStroke(1.dp, resolvedBorder),
            modifier = Modifier.size(42.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = resolvedTint,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

data class NytheConnectedIconAction(
    val icon: ImageVector,
    val contentDescription: String,
    val active: Boolean = false,
    val onClick: () -> Unit,
)

/**
 * Boxvi connected header icon pill group.
 */
@Composable
fun NytheConnectedIconGroup(
    actions: List<NytheConnectedIconAction>,
    modifier: Modifier = Modifier,
    height: Dp = 38.dp,
    segmentWidth: Dp = 42.dp,
) {
    val reducedMotion = LocalNytheReducedMotion.current
    val semanticColors = LocalNytheSemanticColors.current
    val haptics = LocalHapticFeedback.current
    val pillRadius = height / 2 + 4.dp

    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier,
    ) {
        actions.forEachIndexed { index, action ->
            val interactionSource = remember { MutableInteractionSource() }
            val pressed by interactionSource.collectIsPressedAsState()
            val isFirst = index == 0
            val isLast = index == actions.lastIndex

            val startRadius by animateDpAsState(
                targetValue = when {
                    pressed && !reducedMotion -> 11.dp
                    action.active || isFirst -> pillRadius
                    else -> 9.dp
                },
                animationSpec = NytheMotion.reflexSpring(reducedMotion),
                label = "iconGroupStart",
            )
            val endRadius by animateDpAsState(
                targetValue = when {
                    pressed && !reducedMotion -> 11.dp
                    action.active || isLast -> pillRadius
                    else -> 9.dp
                },
                animationSpec = NytheMotion.reflexSpring(reducedMotion),
                label = "iconGroupEnd",
            )
            val scale by animateFloatAsState(
                targetValue = if (pressed && !reducedMotion) 0.93f else 1f,
                animationSpec = NytheMotion.reflexSpring(reducedMotion),
                label = "iconGroupScale",
            )
            val bg by animateColorAsState(
                targetValue = if (action.active) semanticColors.segActiveBg else semanticColors.segBg,
                animationSpec = tween(160),
                label = "iconGroupBg",
            )
            val fg by animateColorAsState(
                targetValue = if (action.active) semanticColors.segActiveFg else semanticColors.segFg,
                animationSpec = tween(160),
                label = "iconGroupFg",
            )

            Surface(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    action.onClick()
                },
                interactionSource = interactionSource,
                shape = RoundedCornerShape(
                    topStart = startRadius,
                    bottomStart = startRadius,
                    topEnd = endRadius,
                    bottomEnd = endRadius,
                ),
                color = bg,
                shadowElevation = if (action.active) 2.dp else 0.dp,
                modifier = Modifier
                    .width(segmentWidth)
                    .height(height)
                    .scale(scale),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = action.icon,
                        contentDescription = action.contentDescription,
                        tint = fg,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

/**
 * Boxvi flat segmented capsule progress bar.
 */
@Composable
fun NytheSegmentedProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    fillColor: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
    height: Dp = 5.dp,
) {
    val reducedMotion = LocalNytheReducedMotion.current
    val clamped = progress.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = clamped,
        animationSpec = if (reducedMotion) tween(1) else tween(340, easing = FastOutSlowInEasing),
        label = "segBarProgress",
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(height),
    ) {
        if (animatedProgress > 0.01f) {
            Box(
                modifier = Modifier
                    .weight(animatedProgress.coerceAtLeast(0.03f))
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(fillColor),
            )
        }
        val remaining = (1f - animatedProgress).coerceAtLeast(0f)
        if (remaining > 0.02f) {
            Box(
                modifier = Modifier
                    .weight(remaining)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(trackColor),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 1.dp)
                        .size((height - 1.5.dp).coerceAtLeast(3.dp))
                        .clip(CircleShape)
                        .background(fillColor.copy(alpha = 0.65f)),
                )
            }
        }
    }
}
