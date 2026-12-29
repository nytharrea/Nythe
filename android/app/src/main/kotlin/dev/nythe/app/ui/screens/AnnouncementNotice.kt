package dev.nythe.app.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nythe.app.ui.components.NytheButtonGroupOption
import dev.nythe.app.ui.components.NytheConnectedButtonGroup
import dev.nythe.app.ui.components.NytheMotion
import dev.nythe.app.ui.components.NytheSectionHeader
import dev.nythe.app.ui.components.nytheAtelierSurface
import dev.nythe.app.ui.icons.NytheIcons
import dev.nythe.app.ui.theme.LocalNytheReducedMotion
import dev.nythe.app.ui.theme.LocalNytheSemanticColors
import dev.nythe.app.ui.theme.NytheTokens
import dev.nythe.ffi.FfiAnnouncement
import dev.nythe.ffi.FfiNoticeBlock
import dev.nythe.ffi.FfiNoticeBlockKind

private const val PREFS_DISMISSED_NOTICES = "nythe_ui_dismissed"
private const val KEY_DISMISSED_ANNOUNCEMENT = "dismissed_announcement_key"
private val INLINE_HTTPS_REGEX = Regex("""https://[^\s)\]>,]+""")

/**
 * Stable dismissal fingerprint verified by NytheUiRegressionTest.
 */
internal fun announcementFingerprint(title: String, body: String): String =
    "${title.trim()}|${body.trim().hashCode()}"

internal fun loadDismissedAnnouncementKey(context: Context): String? =
    context.getSharedPreferences(PREFS_DISMISSED_NOTICES, Context.MODE_PRIVATE)
        .getString(KEY_DISMISSED_ANNOUNCEMENT, null)

internal fun saveDismissedAnnouncementKey(context: Context, key: String) {
    context.getSharedPreferences(PREFS_DISMISSED_NOTICES, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_DISMISSED_ANNOUNCEMENT, key)
        .apply()
}

private fun extractHttpsHost(url: String): String? {
    if (!url.startsWith("https://")) return null
    return try {
        Uri.parse(url).host?.removePrefix("www.")?.takeIf { it.isNotBlank() }
    } catch (_: Throwable) {
        null
    }
}

private fun openHttpsUrl(
    context: Context,
    url: String,
    onShowMessage: ((String) -> Unit)?,
) {
    if (!url.startsWith("https://")) return
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Throwable) {
        onShowMessage?.invoke("No browser found to open link")
    }
}

/**
 * Sleek 1-line announcement strip shown on Aliases feed when an unread Mailx notice arrives.
 */
@Composable
internal fun CompactAnnouncementStrip(
    announcement: FfiAnnouncement,
    onRead: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semanticColors = LocalNytheSemanticColors.current
    val reducedMotion = LocalNytheReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion) 0.985f else 1f,
        animationSpec = NytheMotion.reflexSpring(reducedMotion),
        label = "noticeStripScale",
    )
    val radius = 20.dp

    Surface(
        onClick = onRead,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(radius),
        color = Color.Transparent,
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .scale(scale),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .nytheAtelierSurface(
                    tokens = semanticColors.atelier,
                    topRadius = radius,
                    pressed = pressed,
                    borderColor = semanticColors.warning.copy(alpha = 0.34f),
                )
                .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 6.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = semanticColors.warningContainer,
                modifier = Modifier.size(28.dp),
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Icon(
                        imageVector = NytheIcons.Campaign,
                        contentDescription = null,
                        tint = semanticColors.warning,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
            Text(
                text = announcement.title.ifBlank { announcement.excerpt.ifBlank { announcement.body } },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Surface(
                shape = CircleShape,
                color = semanticColors.warningContainer,
            ) {
                Text(
                    text = "Read",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = semanticColors.warning,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(28.dp),
            ) {
                Icon(
                    imageVector = NytheIcons.Close,
                    contentDescription = "Dismiss notice",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

private enum class NoticesFilter {
    ALL,
    UNREAD,
}

/**
 * Approved Concept B (`Featured Hero + Compact Dossier` — Section 17):
 * - Pure AMOLED sheet with Boxvi `All (N) | Unread (M)`, Refresh, and 1-tap `Read all`.
 * - Featured Latest Hero Card with category badge, extracted date pill, clean unwrapped title,
 *   concise excerpt, and whole-card tap (zero repetitive bright-blue CTA pills).
 * - Earlier Releases unified hairline Atelier Dossier list with local read/unread indicators.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ServiceNoticesSheet(
    announcements: List<FfiAnnouncement>,
    onRefresh: () -> Unit,
    onMarkAllRead: () -> Unit = {},
    onSelectNotice: (FfiAnnouncement) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberNytheModalSheetState()
    val semanticColors = LocalNytheSemanticColors.current
    val reducedMotion = LocalNytheReducedMotion.current
    var filter by remember { mutableStateOf(NoticesFilter.ALL) }

    val unreadCount = remember(announcements) { announcements.count { !it.isRead } }
    val filtered = remember(announcements, filter) {
        if (filter == NoticesFilter.UNREAD) {
            announcements.filter { !it.isRead }
        } else {
            announcements
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(
            topStart = NytheTokens.SheetRadius,
            topEnd = NytheTokens.SheetRadius,
        ),
        containerColor = semanticColors.atelier.sheetBg,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = "Mailx Service Notices",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.3).sp,
                    )
                    Text(
                        text = when {
                            announcements.isEmpty() -> "No active notices"
                            unreadCount > 0 -> "$unreadCount unread · ${announcements.size} total"
                            else -> "All ${announcements.size} notices read"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (unreadCount > 0) {
                        Surface(
                            onClick = onMarkAllRead,
                            shape = CircleShape,
                            color = semanticColors.segBg,
                        ) {
                            Text(
                                text = "Read all",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = semanticColors.segFg,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            )
                        }
                    }
                    Surface(
                        onClick = onRefresh,
                        shape = CircleShape,
                        color = semanticColors.segBg,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                imageVector = NytheIcons.Refresh,
                                contentDescription = "Refresh notices",
                                tint = semanticColors.segFg,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            if (announcements.isNotEmpty()) {
                NytheConnectedButtonGroup(
                    options = listOf(
                        NytheButtonGroupOption(NoticesFilter.ALL, "All (${announcements.size})"),
                        NytheButtonGroupOption(NoticesFilter.UNREAD, "Unread ($unreadCount)"),
                    ),
                    selected = filter,
                    onSelect = { filter = it },
                    compact = true,
                    height = 36.dp,
                )
            }

            if (filtered.isEmpty()) {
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
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = semanticColors.success.copy(alpha = 0.14f),
                            modifier = Modifier.size(36.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = NytheIcons.Check,
                                    contentDescription = null,
                                    tint = semanticColors.success,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (filter == NoticesFilter.UNREAD) "All caught up" else "All clear",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (filter == NoticesFilter.UNREAD) {
                                    "You have read every Mailx service notice."
                                } else {
                                    "All Mailx services are running normally."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                // Featured Latest Hero Card
                val featured = filtered.first()
                val heroInteraction = remember { MutableInteractionSource() }
                val heroPressed by heroInteraction.collectIsPressedAsState()
                val heroScale by animateFloatAsState(
                    targetValue = if (heroPressed && !reducedMotion) 0.985f else 1f,
                    animationSpec = NytheMotion.reflexSpring(reducedMotion),
                    label = "featuredNoticeScale",
                )
                val catTint = noticeCategoryTint(featured.category, semanticColors)

                Surface(
                    onClick = { onSelectNotice(featured) },
                    interactionSource = heroInteraction,
                    shape = RoundedCornerShape(24.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .scale(heroScale),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .nytheAtelierSurface(
                                tokens = semanticColors.atelier,
                                topRadius = 24.dp,
                                pressed = heroPressed,
                                borderColor = if (!featured.isRead) {
                                    catTint.copy(alpha = 0.40f)
                                } else {
                                    Color.Unspecified
                                },
                                tintOverlay = if (!featured.isRead) {
                                    catTint.copy(alpha = 0.05f)
                                } else {
                                    Color.Transparent
                                },
                            )
                            .padding(16.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (!featured.isRead) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(catTint),
                                    )
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = catTint.copy(alpha = 0.14f),
                                ) {
                                    Text(
                                        text = featured.category.ifBlank { "Latest Update" },
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                        fontWeight = FontWeight.Bold,
                                        color = catTint,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                    )
                                }
                            }
                            if (featured.dateLabel.isNotBlank()) {
                                Text(
                                    text = featured.dateLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Text(
                            text = featured.title.ifBlank { "Mailx Service Notice" },
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 17.sp,
                                lineHeight = 23.sp,
                            ),
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        val summary = featured.excerpt.ifBlank {
                            featured.body.replace(Regex("\\s+"), " ").trim()
                        }
                        if (summary.isNotBlank()) {
                            Text(
                                text = summary,
                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Tap to read full notice",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Icon(
                                imageVector = NytheIcons.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }

                // Earlier Releases Unified Atelier Dossier
                val earlier = filtered.drop(1)
                if (earlier.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        NytheSectionHeader(title = "Earlier Releases", meta = "${earlier.size}")
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .nytheAtelierSurface(
                                    tokens = semanticColors.atelier,
                                    topRadius = 22.dp,
                                ),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                earlier.forEachIndexed { idx, notice ->
                                    val rowTint = noticeCategoryTint(notice.category, semanticColors)
                                    Surface(
                                        onClick = { onSelectNotice(notice) },
                                        color = Color.Transparent,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 13.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (!notice.isRead) {
                                                            rowTint
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
                                                        },
                                                    ),
                                            )
                                            Column(
                                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                Text(
                                                    text = notice.title.ifBlank { "Service Notice" },
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = if (!notice.isRead) FontWeight.Bold else FontWeight.Medium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                val meta = listOfNotNull(
                                                    notice.dateLabel.takeIf { it.isNotBlank() },
                                                    notice.category.takeIf { it.isNotBlank() },
                                                ).joinToString(" · ")
                                                if (meta.isNotBlank()) {
                                                    Text(
                                                        text = meta,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                            Icon(
                                                imageVector = NytheIcons.KeyboardArrowRight,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                    if (idx < earlier.lastIndex) {
                                        HorizontalDivider(color = semanticColors.hairlineBorder)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Structured Editorial Reader rendering Rust-parsed `FfiAnnouncement.blocks` (`HEADING`,
 * `PARAGRAPH`, `BULLET`, `LINK`) with airy typography and Boxvi `[ ‹ Prev | mailx.net ↗ | Next › ]`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AnnouncementDetailDialog(
    announcement: FfiAnnouncement,
    onDismissForever: (() -> Unit)?,
    onClose: () -> Unit,
    onMarkRead: ((String) -> Unit)? = null,
    onPrevNotice: (() -> Unit)? = null,
    onNextNotice: (() -> Unit)? = null,
    onShowMessage: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val sheetState = rememberNytheModalSheetState()
    val semanticColors = LocalNytheSemanticColors.current
    val hasValidLink = announcement.link.startsWith("https://")
    val hostLabel = remember(announcement.link) { extractHttpsHost(announcement.link) }
    val catTint = noticeCategoryTint(announcement.category, semanticColors)

    LaunchedEffect(announcement.id, announcement.isRead) {
        if (!announcement.isRead) {
            onMarkRead?.invoke(announcement.id)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = sheetState,
        shape = RoundedCornerShape(
            topStart = NytheTokens.SheetRadius,
            topEnd = NytheTokens.SheetRadius,
        ),
        containerColor = semanticColors.atelier.sheetBg,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
        ) {
            // Clean Editorial Header (zero clunky brown megaphone box)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = catTint.copy(alpha = 0.14f),
                    ) {
                        Text(
                            text = announcement.category.ifBlank { "Service Notice" },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = catTint,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        )
                    }
                    if (announcement.dateLabel.isNotBlank()) {
                        Text(
                            text = announcement.dateLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Text(
                    text = announcement.title.ifBlank { "Mailx Service Notice" },
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 21.sp,
                        lineHeight = 27.sp,
                    ),
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            // Structured Editorial Reading Surface powered by Rust FfiNoticeBlock
            if (announcement.blocks.isNotEmpty() || announcement.body.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .nytheAtelierSurface(
                            tokens = semanticColors.atelier,
                            topRadius = 22.dp,
                        )
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                ) {
                    SelectionContainer {
                        if (announcement.blocks.isNotEmpty()) {
                            RustNoticeBlocksBody(
                                blocks = announcement.blocks,
                                onOpenUrl = { url -> openHttpsUrl(context, url, onShowMessage) },
                            )
                        } else {
                            NoticeLinkifiedText(
                                text = announcement.body,
                                linkColor = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 15.sp,
                                    lineHeight = 23.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                ),
                                onOpenUrl = { url -> openHttpsUrl(context, url, onShowMessage) },
                            )
                        }
                    }
                }
            }

            // Footer: Either Boxvi `[ ‹ Prev | mailx.net ↗ | Next › ]` or `[ Keep | Dismiss ]`
            if (onDismissForever != null) {
                if (hasValidLink) {
                    Surface(
                        onClick = { openHttpsUrl(context, announcement.link, onShowMessage) },
                        shape = CircleShape,
                        color = semanticColors.segBg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = "Open on ${hostLabel ?: "mailx.net"}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = semanticColors.segFg,
                            )
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = NytheIcons.NorthEast,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                ) {
                    Surface(
                        onClick = onClose,
                        shape = RoundedCornerShape(topStart = 23.dp, bottomStart = 23.dp, topEnd = 10.dp, bottomEnd = 10.dp),
                        color = semanticColors.segBg,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Keep",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = semanticColors.segFg,
                            )
                        }
                    }
                    Surface(
                        onClick = onDismissForever,
                        shape = RoundedCornerShape(topStart = 10.dp, bottomStart = 10.dp, topEnd = 23.dp, bottomEnd = 23.dp),
                        color = semanticColors.segActiveBg,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Dismiss",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = semanticColors.segActiveFg,
                            )
                        }
                    }
                }
            } else {
                val targetWebUrl = announcement.link.takeIf { it.startsWith("https://") } ?: "https://mailx.net"
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                ) {
                    Surface(
                        onClick = { onPrevNotice?.invoke() },
                        enabled = onPrevNotice != null,
                        shape = RoundedCornerShape(topStart = 23.dp, bottomStart = 23.dp, topEnd = 10.dp, bottomEnd = 10.dp),
                        color = semanticColors.segBg,
                        modifier = Modifier
                            .weight(0.85f)
                            .fillMaxHeight(),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "‹ Prev",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (onPrevNotice != null) semanticColors.segFg else semanticColors.segFg.copy(alpha = 0.35f),
                            )
                        }
                    }
                    Surface(
                        onClick = { openHttpsUrl(context, targetWebUrl, onShowMessage) },
                        shape = RoundedCornerShape(10.dp),
                        color = semanticColors.segActiveBg,
                        modifier = Modifier
                            .weight(1.3f)
                            .fillMaxHeight(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 8.dp),
                        ) {
                            Text(
                                text = hostLabel ?: "mailx.net",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = semanticColors.segActiveFg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = NytheIcons.NorthEast,
                                contentDescription = null,
                                tint = semanticColors.segActiveFg,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                    Surface(
                        onClick = { onNextNotice?.invoke() },
                        enabled = onNextNotice != null,
                        shape = RoundedCornerShape(topStart = 10.dp, bottomStart = 10.dp, topEnd = 23.dp, bottomEnd = 23.dp),
                        color = semanticColors.segBg,
                        modifier = Modifier
                            .weight(0.85f)
                            .fillMaxHeight(),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Next ›",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (onNextNotice != null) semanticColors.segFg else semanticColors.segFg.copy(alpha = 0.35f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RustNoticeBlocksBody(
    blocks: List<FfiNoticeBlock>,
    onOpenUrl: (String) -> Unit,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val bodyStyle = MaterialTheme.typography.bodyMedium.copy(
        fontSize = 15.sp,
        lineHeight = 23.sp,
        color = MaterialTheme.colorScheme.onSurface,
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        for (block in blocks) {
            when (block.kind) {
                FfiNoticeBlockKind.HEADING -> {
                    Text(
                        text = block.text,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 16.sp,
                            lineHeight = 22.sp,
                        ),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                FfiNoticeBlockKind.BULLET -> {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 9.dp)
                                .size(5.5.dp)
                                .clip(CircleShape)
                                .background(primaryColor),
                        )
                        NoticeLinkifiedText(
                            text = block.text,
                            linkColor = primaryColor,
                            style = bodyStyle,
                            onOpenUrl = onOpenUrl,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                FfiNoticeBlockKind.LINK -> {
                    val target = block.url.ifBlank { block.text }
                    Surface(
                        onClick = { onOpenUrl(target) },
                        shape = RoundedCornerShape(12.dp),
                        color = primaryColor.copy(alpha = 0.11f),
                        border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.26f)),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = block.text.ifBlank { target },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = primaryColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Icon(
                                imageVector = NytheIcons.NorthEast,
                                contentDescription = null,
                                tint = primaryColor,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                }
                FfiNoticeBlockKind.PARAGRAPH -> {
                    NoticeLinkifiedText(
                        text = block.text,
                        linkColor = primaryColor,
                        style = bodyStyle,
                        onOpenUrl = onOpenUrl,
                    )
                }
            }
        }
    }
}

@Composable
private fun NoticeLinkifiedText(
    text: String,
    linkColor: Color,
    style: androidx.compose.ui.text.TextStyle,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val annotated = remember(text, linkColor) {
        buildAnnotatedString {
            var cursor = 0
            for (match in INLINE_HTTPS_REGEX.findAll(text)) {
                if (match.range.first > cursor) {
                    append(text.substring(cursor, match.range.first))
                }
                val rawUrl = match.value.trimEnd('.', ',', ';', '!', '?')
                val trailingPunctuation = match.value.substring(rawUrl.length)
                withLink(
                    LinkAnnotation.Clickable(
                        tag = "url",
                        styles = TextLinkStyles(
                            style = SpanStyle(
                                color = linkColor,
                                fontWeight = FontWeight.SemiBold,
                                textDecoration = TextDecoration.Underline,
                            ),
                        ),
                        linkInteractionListener = { onOpenUrl(rawUrl) },
                    ),
                ) {
                    append(rawUrl)
                }
                if (trailingPunctuation.isNotEmpty()) {
                    append(trailingPunctuation)
                }
                cursor = match.range.last + 1
            }
            if (cursor < text.length) {
                append(text.substring(cursor))
            }
        }
    }
    Text(
        text = annotated,
        style = style,
        modifier = modifier,
    )
}

@Composable
private fun noticeCategoryTint(
    category: String,
    semanticColors: dev.nythe.app.ui.theme.NytheSemanticColors,
): Color = when {
    category.contains("Privacy", ignoreCase = true) || category.contains("Security", ignoreCase = true) ->
        semanticColors.success
    category.contains("Maintenance", ignoreCase = true) || category.contains("Outage", ignoreCase = true) ->
        semanticColors.warning
    else -> MaterialTheme.colorScheme.primary
}
