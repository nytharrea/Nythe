package dev.nythe.app.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nythe.app.ui.components.NytheAtelierInputField
import dev.nythe.app.ui.components.NytheSectionHeader
import dev.nythe.app.ui.components.NytheSheetHeader
import dev.nythe.app.ui.components.nytheAtelierSurface
import dev.nythe.app.ui.icons.NytheIcons
import dev.nythe.app.ui.theme.LocalNytheSemanticColors
import dev.nythe.app.ui.theme.NytheTokens
import dev.nythe.ffi.FfiTrackersReport
import dev.nythe.ffi.FfiValidationException
import dev.nythe.ffi.decodeTrackersReport

/**
 * Pure AMOLED Trackers Report modal bottom sheet preserved for Android Share & ProcessText intents
 * (and Signed-Out inspection), powered by the shared [TrackersReportContent] inspector.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackersReportSheet(
    initialInput: String = "",
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val semanticColors = LocalNytheSemanticColors.current
    val sheetState = rememberNytheModalSheetState()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = NytheTokens.SheetRadius, topEnd = NytheTokens.SheetRadius),
        containerColor = semanticColors.atelier.sheetBg,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            NytheSheetHeader(
                icon = NytheIcons.Shield,
                title = "Trackers Report",
                subtitle = "100% on-device Mailx tracker link inspector",
                iconTint = semanticColors.shieldBlocked,
            )
            TrackersReportContent(
                initialInput = initialInput,
                onShowMessage = onShowMessage,
            )
        }
    }
}

/**
 * Shared Section 15 Trackers Report inspector used both inside DeliveryLogsScreen (Tab 2)
 * and standalone Share-intent modal sheets:
 * - Smart clipboard auto-detect pill for `mailx.net/trackers-report#...` links.
 * - Sculpted single-line Atelier input with inline Paste/Clear (no bulky box or giant Close button).
 * - Clean decoded summary hero (`N trackers stripped`) + unified hairline Atelier dossier list.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrackersReportContent(
    initialInput: String = "",
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val semanticColors = LocalNytheSemanticColors.current
    var rawInput by remember(initialInput) { mutableStateOf(initialInput) }
    var detectedClipboardLink by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (rawInput.isBlank()) {
            try {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                val clip = cm?.primaryClip?.takeIf { it.itemCount > 0 }
                    ?.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
                if (clip.contains("trackers-report#", ignoreCase = true)) {
                    detectedClipboardLink = clip
                }
            } catch (_: Throwable) {
            }
        }
    }

    val decodeOutcome = remember(rawInput) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            null to null
        } else {
            try {
                decodeTrackersReport(trimmed) to null
            } catch (e: FfiValidationException.Invalid) {
                null to e.reason
            } catch (e: Exception) {
                null to (e.message ?: "Invalid Trackers Report link")
            }
        }
    }
    val report: FfiTrackersReport? = decodeOutcome.first
    val decodeError: String? = decodeOutcome.second

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        // Smart Clipboard Auto-Detect Pill
        val detected = detectedClipboardLink
        if (detected != null && rawInput.isBlank()) {
            Surface(
                onClick = {
                    rawInput = detected
                    detectedClipboardLink = null
                },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = if (semanticColors.isDark) 0.14f else 0.10f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.34f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                ) {
                    Icon(
                        imageVector = NytheIcons.ContentPaste,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(17.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Trackers report link found in clipboard",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = detected.take(48) + if (detected.length > 48) "…" else "",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = semanticColors.segActiveBg,
                    ) {
                        Text(
                            text = "Inspect",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = semanticColors.segActiveFg,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }
        }

        // Sculpted single-line input with inline Paste / Clear
        NytheAtelierInputField(
            value = rawInput,
            onValueChange = { rawInput = it },
            label = "Mailx Trackers Report link",
            placeholder = "https://mailx.net/trackers-report#eyJ…",
            monospace = true,
            showPaste = true,
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 4.dp),
        ) {
            Icon(
                imageVector = NytheIcons.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = "Decoded locally on device — never sent to any server.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (decodeError != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .nytheAtelierSurface(
                        tokens = semanticColors.atelier,
                        topRadius = 18.dp,
                        borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.38f),
                        tintOverlay = MaterialTheme.colorScheme.error.copy(alpha = 0.06f),
                    )
                    .padding(14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = NytheIcons.WarningAmber,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "$decodeError. Paste or share the \"View report\" link directly from a Mailx-forwarded email.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        if (report != null) {
            val totalInt = report.total.toInt()
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .nytheAtelierSurface(
                        tokens = semanticColors.atelier,
                        topRadius = 22.dp,
                        borderColor = semanticColors.shieldBlocked.copy(alpha = 0.36f),
                        tintOverlay = semanticColors.shieldBlocked.copy(alpha = 0.06f),
                    )
                    .padding(16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = NytheIcons.Shield,
                            contentDescription = null,
                            tint = semanticColors.shieldBlocked,
                            modifier = Modifier.size(19.dp),
                        )
                        Text(
                            text = "$totalInt ${if (totalInt == 1) "tracker" else "trackers"} stripped",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = semanticColors.shieldBlocked,
                        )
                    }
                    Text(
                        text = "Removed by Mailx before forwarding so senders cannot log opens or your IP address.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (totalInt > report.trackers.size) {
                        Text(
                            text = "Showing the first ${report.trackers.size} of $totalInt encoded trackers.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                        )
                    }
                }
            }

            if (report.trackers.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NytheSectionHeader(
                        title = "Removed Trackers",
                        meta = "${report.trackers.size} listed",
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .nytheAtelierSurface(
                                tokens = semanticColors.atelier,
                                topRadius = 22.dp,
                            ),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            report.trackers.forEachIndexed { idx, tracker ->
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                ) {
                                    Text(
                                        text = tracker.domain,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.SemiBold,
                                        color = NytheTokens.domainTint(tracker.domain, semanticColors.isDark),
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = semanticColors.segBg,
                                        ) {
                                            Text(
                                                text = tracker.elementLabel,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                                fontWeight = FontWeight.Medium,
                                                color = semanticColors.segFg,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                            )
                                        }
                                        Surface(
                                            shape = CircleShape,
                                            color = semanticColors.shieldBlocked.copy(alpha = 0.14f),
                                        ) {
                                            Text(
                                                text = tracker.reasonLabel,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                                fontWeight = FontWeight.SemiBold,
                                                color = semanticColors.shieldBlocked,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                            )
                                        }
                                    }
                                }
                                if (idx < report.trackers.lastIndex) {
                                    HorizontalDivider(color = semanticColors.hairlineBorder)
                                }
                            }
                        }
                    }
                }
            }
        } else if (rawInput.isBlank() && decodeError == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .nytheAtelierSurface(
                        tokens = semanticColors.atelier,
                        topRadius = 22.dp,
                    )
                    .padding(18.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Inspect any Mailx tracker link",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Copy or share the \"View report\" link from a Mailx-forwarded email to decode every stripped pixel, script, and tracking host completely offline.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
