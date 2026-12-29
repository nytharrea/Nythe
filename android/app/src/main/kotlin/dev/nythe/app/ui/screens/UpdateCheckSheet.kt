package dev.nythe.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nythe.app.ui.components.NytheConnectedDialogFooter
import dev.nythe.app.ui.components.NytheSectionHeader
import dev.nythe.app.ui.components.NytheSheetHeader
import dev.nythe.app.ui.components.nytheAtelierSurface
import dev.nythe.app.ui.icons.NytheIcons
import dev.nythe.app.ui.theme.LocalNytheSemanticColors
import dev.nythe.app.ui.theme.NytheTokens
import dev.nythe.ffi.FfiUpdateCheck

private const val NYTHE_RELEASES_URL = "https://github.com/nytharrea/Nythe/releases"

/**
 * Approved Concept B (`Minimal Update Card` — Section 18):
 * - Opens immediately in Checking state (no silent stall).
 * - Strict browser-redirect only: zero in-app APK downloader, zero SHA-256 drawer.
 * - 4 crisp states: Checking…, Update Available (version jump + What's New bullets + `Open vX.Y.Z on GitHub ↗`),
 *   Up to Date (`[ GitHub ↗ | Check Again ]`), No Release / Offline (`[ Releases ↗ | Retry ]`).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateCheckSheet(
    update: FfiUpdateCheck,
    onShowMessage: (String) -> Unit,
    onRetry: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val sheetState = rememberNytheModalSheetState()
    val context = LocalContext.current
    val semanticColors = LocalNytheSemanticColors.current

    fun openHttpsUrl(url: String) {
        if (!url.startsWith("https://")) return
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Throwable) {
            onShowMessage("No browser found to open link")
        }
    }

    val hasError = !update.isChecking && update.errorMessage.isNotBlank()
    val releaseTargetUrl = update.releaseUrl.takeIf { it.startsWith("https://") } ?: NYTHE_RELEASES_URL
    val latestTag = update.tag.ifBlank { "v${update.latestVersion}" }
    val installedLabel = "v${update.currentVersion.removePrefix("v")}"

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
            when {
                update.isChecking -> {
                    NytheSheetHeader(
                        icon = NytheIcons.SystemUpdate,
                        title = "Check for Updates",
                        subtitle = "Checking GitHub Releases…",
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .nytheAtelierSurface(
                                tokens = semanticColors.atelier,
                                topRadius = 22.dp,
                            )
                            .padding(18.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            CircularProgressIndicator(
                                strokeWidth = 2.5.dp,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Checking GitHub Releases…",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "Installed $installedLabel · github.com/nytharrea/Nythe",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    Surface(
                        onClick = onDismiss,
                        shape = CircleShape,
                        color = semanticColors.segBg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Cancel",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = semanticColors.segFg,
                            )
                        }
                    }
                }

                hasError -> {
                    NytheSheetHeader(
                        icon = NytheIcons.WarningAmber,
                        title = "No Release / Offline",
                        subtitle = "Could not load a newer GitHub release right now",
                        iconTint = semanticColors.warning,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .nytheAtelierSurface(
                                tokens = semanticColors.atelier,
                                topRadius = 22.dp,
                                borderColor = semanticColors.warning.copy(alpha = 0.36f),
                                tintOverlay = semanticColors.warning.copy(alpha = 0.05f),
                            )
                            .padding(16.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = update.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Surface(
                                shape = CircleShape,
                                color = semanticColors.segBg,
                            ) {
                                Text(
                                    text = "Installed $installedLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold,
                                    color = semanticColors.segFg,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                    NytheConnectedDialogFooter(
                        cancelLabel = "Releases ↗",
                        confirmLabel = "Retry",
                        onCancel = { openHttpsUrl(NYTHE_RELEASES_URL) },
                        onConfirm = onRetry,
                    )
                }

                update.isUpdateAvailable -> {
                    val changelogBullets = remember(update.changelog) {
                        parseChangelogHighlights(update.changelog)
                    }
                    NytheSheetHeader(
                        icon = NytheIcons.SystemUpdate,
                        title = "Update Available",
                        subtitle = "A newer Nythe release is ready on GitHub",
                        iconTint = MaterialTheme.colorScheme.primary,
                    )

                    // Compact Version Jump Card
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .nytheAtelierSurface(
                                tokens = semanticColors.atelier,
                                topRadius = 22.dp,
                                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.34f),
                                tintOverlay = MaterialTheme.colorScheme.primary.copy(alpha = 0.05f),
                            )
                            .padding(16.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = semanticColors.segBg,
                                ) {
                                    Text(
                                        text = installedLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontFamily = FontFamily.Monospace,
                                        color = semanticColors.segFg,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                                Text(
                                    text = "→",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = semanticColors.success.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, semanticColors.success.copy(alpha = 0.34f)),
                                ) {
                                    Text(
                                        text = "$latestTag Ready",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = semanticColors.success,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                            }
                            if (update.publishedAt.isNotBlank()) {
                                Text(
                                    text = "Published ${update.publishedAt.take(10)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    if (changelogBullets.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            NytheSectionHeader(title = "What's New")
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .nytheAtelierSurface(
                                        tokens = semanticColors.atelier,
                                        topRadius = 20.dp,
                                    )
                                    .padding(16.dp),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    changelogBullets.forEach { bullet ->
                                        Row(
                                            verticalAlignment = Alignment.Top,
                                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .padding(top = 7.dp)
                                                    .size(5.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary),
                                            )
                                            Text(
                                                text = bullet,
                                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Single browser-only GitHub Release CTA (NO in-app APK downloader)
                    Surface(
                        onClick = { openHttpsUrl(releaseTargetUrl) },
                        shape = CircleShape,
                        color = semanticColors.segActiveBg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        ) {
                            Text(
                                text = "Open $latestTag on GitHub",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = semanticColors.segActiveFg,
                            )
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = NytheIcons.NorthEast,
                                contentDescription = null,
                                tint = semanticColors.segActiveFg,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }

                else -> {
                    NytheSheetHeader(
                        icon = NytheIcons.CheckCircle,
                        title = "You're Up to Date",
                        subtitle = "No newer GitHub release is available right now",
                        iconTint = semanticColors.success,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .nytheAtelierSurface(
                                tokens = semanticColors.atelier,
                                topRadius = 22.dp,
                                borderColor = semanticColors.success.copy(alpha = 0.34f),
                                tintOverlay = semanticColors.success.copy(alpha = 0.05f),
                            )
                            .padding(16.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "You're on the latest version",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = semanticColors.success,
                            )
                            Text(
                                text = "No newer GitHub release is available right now.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = semanticColors.segBg,
                                ) {
                                    Text(
                                        text = "Installed $installedLabel",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.SemiBold,
                                        color = semanticColors.segFg,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                                if (update.publishedAt.isNotBlank()) {
                                    Text(
                                        text = update.publishedAt.take(10),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                    NytheConnectedDialogFooter(
                        cancelLabel = "GitHub ↗",
                        confirmLabel = "Check Again",
                        onCancel = { openHttpsUrl(releaseTargetUrl) },
                        onConfirm = onRetry,
                    )
                }
            }
        }
    }
}

private val MD_LINK_RE = Regex("""\[([^\]]+)]\([^)]+\)""")
private val MD_BOLD_RE = Regex("""\*\*([^*]+)\*\*""")
private val MD_ITALIC_STAR_RE = Regex("""\*([^*]+)\*""")
private val MD_ITALIC_UNDER_RE = Regex("""(?<!\w)_([^_]+)_(?!\w)""")
private val MD_CODE_RE = Regex("""`([^`]+)`""")
private val HTML_TAG_RE = Regex("""<[^>]+>""")
private val DATE_ONLY_LINE_RE = Regex("""^[^\p{L}\p{N}]*\d{4}-\d{2}-\d{2}[^\p{L}\p{N}]*$""")

internal fun parseChangelogHighlights(raw: String): List<String> {
    val result = mutableListOf<String>()
    var inCodeBlock = false
    for (rawLine in raw.lines()) {
        val line = rawLine.trim()
        if (line.startsWith("```")) {
            inCodeBlock = !inCodeBlock
            continue
        }
        if (inCodeBlock) continue
        // Stop before release-note footers (horizontal rules, download tables, HTML <details>, compare links)
        if (line == "---" || line == "***" || line == "___" ||
            line.startsWith("<details", ignoreCase = true) ||
            line.contains("Download Guide", ignoreCase = true) ||
            line.contains("Full Changelog:", ignoreCase = true)
        ) {
            break
        }
        if (line.isBlank() ||
            line.startsWith("#") ||
            line.startsWith("|") ||
            line.startsWith(">") ||
            line.startsWith("<")
        ) {
            continue
        }
        val stripped = line
            .removePrefix("- ")
            .removePrefix("* ")
            .removePrefix("• ")
            .let { MD_LINK_RE.replace(it, "$1") }
            .let { MD_BOLD_RE.replace(it, "$1") }
            .let { MD_ITALIC_STAR_RE.replace(it, "$1") }
            .let { MD_ITALIC_UNDER_RE.replace(it, "$1") }
            .let { MD_CODE_RE.replace(it, "$1") }
            .let { HTML_TAG_RE.replace(it, "") }
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .trim()
        if (stripped.isBlank() || DATE_ONLY_LINE_RE.matches(stripped)) continue
        result += stripped
        if (result.size >= 12) break
    }
    return result
}
