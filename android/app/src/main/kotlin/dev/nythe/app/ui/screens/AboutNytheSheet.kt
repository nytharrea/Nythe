package dev.nythe.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nythe.app.BuildConfig
import dev.nythe.app.ui.components.NytheBrandIcon
import dev.nythe.app.ui.components.NytheConnectedDialogFooter
import dev.nythe.app.ui.components.NytheSectionHeader
import dev.nythe.app.ui.components.nytheAtelierSurface
import dev.nythe.app.ui.icons.NytheIcons
import dev.nythe.app.ui.theme.LocalNytheSemanticColors
import dev.nythe.app.ui.theme.NytheTokens
import dev.nythe.app.ui.theme.buildColoredEmailString
import dev.nythe.ffi.FfiAppIconChoice

private const val URL_NYTHE_GITHUB = "https://github.com/nytharrea/Nythe"
private const val URL_NYTHE_ISSUES = "https://github.com/nytharrea/Nythe/issues"
private const val URL_NYTHE_LICENSE = "https://github.com/nytharrea/Nythe/blob/main/LICENSE"
private const val URL_MAILX_GITHUB = "https://github.com/ivpn/mailx"
private const val URL_MAILX_WEB = "https://mailx.net"

/**
 * Approved Concept A (`Atelier Brand Sheet` — Section 19):
 * - Replaces stock gray Material AlertDialog with pure AMOLED modal bottom sheet.
 * - Brand Identity Hero: 64dp adaptive NytheBrandIcon, tap-to-copy version pill,
 *   3 plain-English trust pills (`Zero Telemetry`, `GPL-3.0-or-later`, `No Ads`).
 * - Nythe Project Dossier + Built for IVPN Mailx Dossier.
 * - Strictly NO Clear Local Cache button.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AboutNytheSheet(
    iconChoice: FfiAppIconChoice,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val semanticColors = LocalNytheSemanticColors.current
    val sheetState = rememberNytheModalSheetState()
    val versionTag = "v${BuildConfig.VERSION_NAME}"

    fun openUrl(url: String) {
        try {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                },
            )
        } catch (_: Throwable) {
            onShowMessage("No browser found")
        }
    }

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
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Brand Identity Hero Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .nytheAtelierSurface(
                        tokens = semanticColors.atelier,
                        topRadius = 24.dp,
                    )
                    .padding(18.dp),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    NytheBrandIcon(
                        choice = iconChoice,
                        cornerRadius = 18.dp,
                        modifier = Modifier.size(64.dp),
                    )
                    Text(
                        text = "Nythe",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.5).sp,
                    )
                    Text(
                        text = "Free, open-source Android client for IVPN Mailx private email aliases.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Surface(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("Nythe Version", "Nythe $versionTag"))
                            onShowMessage("Version copied ($versionTag)")
                        },
                        shape = CircleShape,
                        color = semanticColors.segBg,
                        border = BorderStroke(1.dp, semanticColors.atelier.cardBorder),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = versionTag,
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Icon(
                                imageVector = NytheIcons.ContentCopy,
                                contentDescription = "Copy version",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        AboutTrustPill("Zero Telemetry", semanticColors.success)
                        AboutTrustPill("GPL-3.0-or-later", MaterialTheme.colorScheme.primary)
                        AboutTrustPill("No Ads", semanticColors.sent)
                    }
                }
            }

            // Nythe Project Dossier Card
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NytheSectionHeader(title = "Nythe Project")
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .nytheAtelierSurface(
                            tokens = semanticColors.atelier,
                            topRadius = 22.dp,
                        ),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        AboutLinkRow(
                            icon = NytheIcons.Info,
                            title = "Nythe on GitHub",
                            subtitle = "github.com/nytharrea/Nythe",
                            onClick = { openUrl(URL_NYTHE_GITHUB) },
                        )
                        HorizontalDivider(color = semanticColors.hairlineBorder)
                        AboutLinkRow(
                            icon = NytheIcons.WarningAmber,
                            title = "Report a Bug or Idea",
                            subtitle = "Open an issue on GitHub",
                            onClick = { openUrl(URL_NYTHE_ISSUES) },
                        )
                        HorizontalDivider(color = semanticColors.hairlineBorder)
                        AboutLinkRow(
                            icon = NytheIcons.VerifiedUser,
                            title = "Open-Source License",
                            subtitle = "GNU General Public License v3.0",
                            onClick = { openUrl(URL_NYTHE_LICENSE) },
                        )
                    }
                }
            }

            // Built for IVPN Mailx Dossier Card
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NytheSectionHeader(title = "Built for IVPN Mailx")
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .nytheAtelierSurface(
                            tokens = semanticColors.atelier,
                            topRadius = 22.dp,
                        ),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        AboutLinkRow(
                            icon = NytheIcons.Shield,
                            title = "IVPN Mailx Source",
                            subtitle = "github.com/ivpn/mailx",
                            onClick = { openUrl(URL_MAILX_GITHUB) },
                        )
                        HorizontalDivider(color = semanticColors.hairlineBorder)
                        AboutLinkRow(
                            icon = NytheIcons.MailOutline,
                            title = "Mailx Web Dashboard",
                            subtitle = "mailx.net",
                            onClick = { openUrl(URL_MAILX_WEB) },
                        )
                    }
                }
            }

            Text(
                text = "Unofficial community client — not affiliated with or endorsed by IVPN or Mailx.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
            )
        }
    }
}

@Composable
private fun AboutTrustPill(
    label: String,
    tint: Color,
) {
    Surface(
        shape = CircleShape,
        color = tint.copy(alpha = 0.13f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.26f)),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
            fontWeight = FontWeight.SemiBold,
            color = tint,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun AboutLinkRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                modifier = Modifier.size(34.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(17.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = NytheIcons.NorthEast,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

/**
 * Approved Concept A (`Sign Out Confirmation Sheet` — Section 20):
 * Pure AMOLED modal bottom sheet preventing accidental logout, clearly contrasting what
 * stays safe on Mailx vs. what is cleared from this device, with Boxvi `[ Cancel | Sign Out ]`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignOutConfirmSheet(
    userEmail: String,
    isFullWeb: Boolean,
    privacyMasked: Boolean,
    onConfirmSignOut: () -> Unit,
    onDismiss: () -> Unit,
) {
    val semanticColors = LocalNytheSemanticColors.current
    val sheetState = rememberNytheModalSheetState()
    val displayEmail = if (privacyMasked && userEmail.isNotBlank()) {
        maskEmailForPrivacy(userEmail)
    } else {
        userEmail
    }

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
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.28f)),
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = NytheIcons.Logout,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Sign out of Nythe?",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    if (isFullWeb && displayEmail.isNotBlank()) {
                        Text(
                            text = buildColoredEmailString(
                                email = displayEmail,
                                darkTheme = semanticColors.isDark,
                                localColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else {
                        Text(
                            text = "Access Key session · This device",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // 2-row clarity card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .nytheAtelierSurface(
                        tokens = semanticColors.atelier,
                        topRadius = 22.dp,
                    ),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = semanticColors.success.copy(alpha = 0.14f),
                            modifier = Modifier.size(30.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = NytheIcons.Check,
                                    contentDescription = null,
                                    tint = semanticColors.success,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Stays safe on Mailx",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = semanticColors.success,
                            )
                            Text(
                                text = "Aliases, recipients, domains, rules, and email forwarding keep working normally.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    HorizontalDivider(color = semanticColors.hairlineBorder)

                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                            modifier = Modifier.size(30.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = NytheIcons.Delete,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Removed from this device",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error,
                            )
                            Text(
                                text = "Ends your active session and clears local-only pins, custom alias labels, colors, and saved contacts.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            NytheConnectedDialogFooter(
                cancelLabel = "Cancel",
                confirmLabel = "Sign Out",
                confirmDestructive = true,
                onCancel = onDismiss,
                onConfirm = onConfirmSignOut,
            )
        }
    }
}
