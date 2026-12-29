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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.nythe.app.ui.components.NytheAliasText
import dev.nythe.app.ui.components.NytheConnectedActionButton
import dev.nythe.app.ui.components.NytheConnectedActionRow
import dev.nythe.app.ui.components.NytheSheetHeader
import dev.nythe.app.ui.icons.NytheIcons
import dev.nythe.app.ui.theme.LocalNytheSemanticColors
import dev.nythe.ffi.FfiAliasRow

/**
 * Approved Delete Style A (`Smart Atelier Sheet + Pause Rescue` — Section 22):
 * Pure AMOLED modal sheet replacing stock Material AlertDialog for both single and bulk Trash actions.
 */
@Composable
fun SmartDeleteAliasSheet(
    alias: FfiAliasRow?,
    bulkCount: Int = 0,
    isFullWebSession: Boolean,
    onPauseInstead: (() -> Unit)?,
    onConfirmTrash: () -> Unit,
    onDismiss: () -> Unit,
) {
    val semanticColors = LocalNytheSemanticColors.current
    val sheetState = rememberNytheModalSheetState()
    val isBulk = alias == null && bulkCount > 0
    val isWildcard = alias?.wildcard == true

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
                icon = NytheIcons.Delete,
                title = if (isBulk) "Move $bulkCount aliases to Trash?" else "Move alias to Trash?",
                subtitle = if (isWildcard) {
                    "Wildcard alias · 90-day recreation cooldown"
                } else {
                    "Incoming mail stops immediately"
                },
                iconTint = MaterialTheme.colorScheme.error,
            )

            // Target identity preview card (single alias)
            if (alias != null) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = semanticColors.atelier.cardBg,
                    border = BorderStroke(1.dp, semanticColors.atelier.cardBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(14.dp),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            if (alias.note.isNotBlank()) {
                                Text(
                                    text = alias.note.trim(),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            NytheAliasText(
                                localPart = alias.localPart,
                                domain = alias.domain,
                                isWildcard = alias.wildcard,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = semanticColors.successContainer,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                Icon(
                                    imageVector = NytheIcons.NorthEast,
                                    contentDescription = null,
                                    tint = semanticColors.success,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = alias.forwards.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = semanticColors.success,
                                )
                            }
                        }
                    }
                }
            }

            // Accurate Mailx consequence card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (isWildcard) {
                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                } else {
                    semanticColors.atelier.cardBg
                },
                border = BorderStroke(
                    1.dp,
                    if (isWildcard) {
                        MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
                    } else {
                        semanticColors.atelier.cardBorder
                    },
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(14.dp),
                ) {
                    Text(
                        text = when {
                            isWildcard ->
                                "Incoming mail stops immediately, and Mailx will not let you recreate this same wildcard alias for 90 days."
                            isBulk ->
                                "Incoming mail to all $bulkCount selected aliases stops immediately. You can restore them within 90 days from Trash."
                            else ->
                                "Incoming emails stop immediately. You can restore this alias anytime within 90 days from Trash."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isWildcard) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    if (!isFullWebSession) {
                        Text(
                            text = "Note: Restoring deleted aliases requires mailx.net or Email sign-in.",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = semanticColors.warning,
                        )
                    }
                }
            }

            // Smart "Just Pause Instead" Rescue Row
            if (onPauseInstead != null && (alias == null || (alias.enabled && !alias.paused))) {
                Surface(
                    onClick = {
                        onDismiss()
                        onPauseInstead()
                    },
                    shape = RoundedCornerShape(18.dp),
                    color = semanticColors.shieldBlockedContainer.copy(alpha = if (semanticColors.isDark) 0.72f else 0.90f),
                    border = BorderStroke(1.dp, semanticColors.shieldBlocked.copy(alpha = 0.36f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = semanticColors.shieldBlocked.copy(alpha = 0.16f),
                            modifier = Modifier.size(34.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = NytheIcons.PauseCircle,
                                    contentDescription = null,
                                    tint = semanticColors.shieldBlocked,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isBulk) "Just Pause Selected Instead" else "Just Pause Instead",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = semanticColors.shieldBlocked,
                            )
                            Text(
                                text = "Stops spam right now while keeping the address intact",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = NytheIcons.KeyboardArrowRight,
                            contentDescription = null,
                            tint = semanticColors.shieldBlocked,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(2.dp))

            // Boxvi Connected Action Footer
            NytheConnectedActionRow(
                height = 48.dp,
                actions = listOf(
                    NytheConnectedActionButton(
                        label = "Cancel",
                        onClick = onDismiss,
                    ),
                    NytheConnectedActionButton(
                        label = if (isBulk) "Move $bulkCount to Trash" else "Move to Trash",
                        icon = NytheIcons.Delete,
                        containerColor = semanticColors.errorFilled,
                        contentColor = semanticColors.onErrorFilled,
                        weight = 1.35f,
                        onClick = {
                            onDismiss()
                            onConfirmTrash()
                        },
                    ),
                ),
            )
        }
    }
}
