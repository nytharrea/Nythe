@file:OptIn(ExperimentalMaterial3Api::class)

package dev.nythe.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.nythe.app.ui.components.NytheButtonGroupOption
import dev.nythe.app.ui.components.NytheConnectedActionButton
import dev.nythe.app.ui.components.NytheConnectedActionRow
import dev.nythe.app.ui.components.NytheConnectedButtonGroup
import dev.nythe.app.ui.components.NytheSheetHeader
import dev.nythe.app.ui.icons.NytheIcons
import dev.nythe.app.ui.theme.LocalNytheSemanticColors
import dev.nythe.ffi.FfiPauseUnit
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class PausePreset(
    val id: String,
    val label: String,
    val amount: Int,
    val unit: FfiPauseUnit,
)

private val PAUSE_PRESETS = listOf(
    PausePreset("1h", "1h", 1, FfiPauseUnit.HOURS),
    PausePreset("6h", "6h", 6, FfiPauseUnit.HOURS),
    PausePreset("24h", "24h", 1, FfiPauseUnit.DAYS),
    PausePreset("3d", "3d", 3, FfiPauseUnit.DAYS),
    PausePreset("1w", "1w", 1, FfiPauseUnit.WEEKS),
)

/**
 * Approved Pause Duration (`2A Atelier Preset Grid + Live Auto-Resume Clock` — Section 24):
 * Enforces Mailx's exact `1..=10` Hours/Days/Weeks server bounds (`24h -> 1 day`).
 */
@Composable
fun PauseDurationSheet(
    title: String,
    subtitle: String,
    onConfirm: (UInt, FfiPauseUnit) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberNytheModalSheetState()
    val semanticColors = LocalNytheSemanticColors.current
    val haptics = LocalHapticFeedback.current

    var amount by remember { mutableIntStateOf(1) }
    var unit by remember { mutableStateOf(FfiPauseUnit.DAYS) }

    val unitLabel = when (unit) {
        FfiPauseUnit.HOURS -> if (amount == 1) "hour" else "hours"
        FfiPauseUnit.DAYS -> if (amount == 1) "day" else "days"
        FfiPauseUnit.WEEKS -> if (amount == 1) "week" else "weeks"
    }
    val durationLabel = "$amount $unitLabel"

    val resumeAtText = remember(amount, unit) {
        val now = ZonedDateTime.now()
        val target = when (unit) {
            FfiPauseUnit.HOURS -> now.plusHours(amount.toLong())
            FfiPauseUnit.DAYS -> now.plusDays(amount.toLong())
            FfiPauseUnit.WEEKS -> now.plusWeeks(amount.toLong())
        }
        val fmt = DateTimeFormatter.ofPattern("EEE, MMM d · HH:mm", Locale.US)
        "Resumes ${target.format(fmt)}"
    }

    val matchingPresetId = PAUSE_PRESETS.firstOrNull { it.amount == amount && it.unit == unit }?.id ?: ""

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = semanticColors.atelier.sheetBg,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 22.dp),
        ) {
            NytheSheetHeader(
                icon = NytheIcons.PauseCircle,
                title = title,
                subtitle = subtitle,
                iconTint = semanticColors.shieldBlocked,
            )

            // Hero Live Auto-Resume Clock Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = semanticColors.shieldBlockedContainer.copy(alpha = if (semanticColors.isDark) 0.72f else 0.90f),
                border = BorderStroke(1.dp, semanticColors.shieldBlocked.copy(alpha = 0.36f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = semanticColors.shieldBlocked.copy(alpha = 0.16f),
                        modifier = Modifier.size(40.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = NytheIcons.Schedule,
                                contentDescription = null,
                                tint = semanticColors.shieldBlocked,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = "Pause for $durationLabel",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = resumeAtText,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            color = semanticColors.shieldBlocked,
                        )
                    }
                }
            }

            // Quick Presets Boxvi Strip (1h | 6h | 24h | 3d | 1w)
            NytheConnectedButtonGroup(
                options = PAUSE_PRESETS.map { NytheButtonGroupOption(it.id, it.label) },
                selected = matchingPresetId,
                onSelect = { id ->
                    val preset = PAUSE_PRESETS.firstOrNull { it.id == id } ?: return@NytheConnectedButtonGroup
                    amount = preset.amount
                    unit = preset.unit
                },
                compact = true,
                height = 38.dp,
            )

            // Custom Duration Card: Tactile [- N +] Stepper (1..10) + [ Hours | Days | Weeks ]
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = semanticColors.atelier.cardBg,
                border = BorderStroke(1.dp, semanticColors.atelier.cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(14.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Custom duration",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                onClick = {
                                    if (amount > 1) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        amount -= 1
                                    }
                                },
                                enabled = amount > 1,
                                shape = CircleShape,
                                color = semanticColors.segBg,
                                modifier = Modifier.size(36.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "−",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (amount > 1) semanticColors.segFg else semanticColors.segFg.copy(alpha = 0.35f),
                                    )
                                }
                            }
                            Text(
                                text = amount.toString(),
                                style = MaterialTheme.typography.titleLarge,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Surface(
                                onClick = {
                                    if (amount < 10) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        amount += 1
                                    }
                                },
                                enabled = amount < 10,
                                shape = CircleShape,
                                color = semanticColors.segBg,
                                modifier = Modifier.size(36.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "+",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (amount < 10) semanticColors.segFg else semanticColors.segFg.copy(alpha = 0.35f),
                                    )
                                }
                            }
                        }
                    }

                    NytheConnectedButtonGroup(
                        options = listOf(
                            NytheButtonGroupOption(FfiPauseUnit.HOURS, "Hours"),
                            NytheButtonGroupOption(FfiPauseUnit.DAYS, "Days"),
                            NytheButtonGroupOption(FfiPauseUnit.WEEKS, "Weeks"),
                        ),
                        selected = unit,
                        onSelect = { unit = it },
                        height = 38.dp,
                    )
                }
            }

            Spacer(Modifier.height(2.dp))

            // Boxvi Connected Footer
            NytheConnectedActionRow(
                height = 48.dp,
                actions = listOf(
                    NytheConnectedActionButton(
                        label = "Cancel",
                        onClick = onDismiss,
                    ),
                    NytheConnectedActionButton(
                        label = "Pause $durationLabel",
                        icon = NytheIcons.PauseCircle,
                        containerColor = semanticColors.shieldBlockedContainer,
                        contentColor = semanticColors.shieldBlocked,
                        borderColor = semanticColors.shieldBlocked.copy(alpha = 0.45f),
                        weight = 1.35f,
                        onClick = {
                            onDismiss()
                            onConfirm(amount.toUInt(), unit)
                        },
                    ),
                ),
            )
        }
    }
}
