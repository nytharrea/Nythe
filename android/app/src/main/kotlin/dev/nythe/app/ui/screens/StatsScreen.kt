package dev.nythe.app.ui.screens

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.nythe.app.ui.components.NytheAliasText
import dev.nythe.app.ui.components.NytheButtonGroupOption
import dev.nythe.app.ui.components.NytheConnectedButtonGroup
import dev.nythe.app.ui.components.NythePullToRefreshBox
import dev.nythe.app.ui.components.NytheSectionHeader
import dev.nythe.app.ui.components.NytheSegmentedProgressBar
import dev.nythe.app.ui.components.NytheSubScreenTopBar
import dev.nythe.app.ui.components.nytheAtelierSurface
import dev.nythe.app.ui.icons.NytheIcons
import dev.nythe.app.ui.theme.LocalNytheReducedMotion
import dev.nythe.app.ui.theme.LocalNytheSemanticColors
import dev.nythe.app.ui.theme.NytheTokens
import dev.nythe.ffi.FfiAppSnapshot
import dev.nythe.ffi.FfiCommand
import dev.nythe.ffi.FfiDailyStatBucket
import dev.nythe.ffi.FfiHygieneIssue
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.max
import kotlin.math.roundToInt

private enum class StatsPeriod { DAYS_7, DAYS_90 }

/**
 * Redesigned Shield Telemetry / Stats Screen (Section 2, 9 & 30.6):
 * - Native PredictiveBackHandler.
 * - `7 Days | 90 Days` Boxvi switcher backed 100% by real Mailx `UserStats`.
 * - 2×2 KPI Grid for all 4 real Mailx metrics (`Forwarded · Blocked · Sent · Replied`).
 * - Animated Shield Delivery Health ring + 7-Day Stacked Traffic Pulse with tap-to-inspect tooltip.
 * - Traffic by Domain horizontal progress bars with always-colored `@domain`.
 * - Alias Health summary + Most Active / Spam Magnets.
 * - Offline Alias Hygiene Audit card powered by Rust `state.hygieneAudit`.
 */
@Composable
fun StatsScreen(
    state: FfiAppSnapshot,
    onCommand: (FfiCommand) -> Unit,
    onBack: () -> Unit = {},
) {
    val semanticColors = LocalNytheSemanticColors.current
    val reducedMotion = LocalNytheReducedMotion.current
    val stats = state.stats
    val audit = state.hygieneAudit

    var backProgress by remember { mutableFloatStateOf(0f) }
    PredictiveBackHandler { progressFlow ->
        try {
            progressFlow.collect { event -> backProgress = event.progress }
            backProgress = 0f
            onBack()
        } catch (_: CancellationException) {
            backProgress = 0f
        }
    }

    var period by remember { mutableStateOf(StatsPeriod.DAYS_7) }
    var selectedDayIndex by remember { mutableIntStateOf(-1) }
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }

    val is90d = period == StatsPeriod.DAYS_90
    val forwards = if (is90d) stats.total90dForwards else stats.total7dForwards
    val blocks = if (is90d) stats.total90dBlocks else stats.total7dBlocks
    val sends = if (is90d) stats.total90dSends else stats.total7dSends
    val replies = if (is90d) stats.total90dReplies else stats.total7dReplies
    val total = forwards + blocks + sends + replies
    val cleanPct = if (total > 0L) (((forwards + sends + replies).toDouble() / total.toDouble()) * 100.0).roundToInt() else 100

    val animTotal by animateIntAsState(
        targetValue = if (entered) total.coerceAtMost(Int.MAX_VALUE.toLong()).toInt() else 0,
        animationSpec = if (reducedMotion) tween(1) else tween(420),
        label = "statsHeroTotal",
    )
    val donutSweep by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = if (reducedMotion) tween(1) else tween(620),
        label = "statsDonutSweep",
    )

    val topActiveAliases = remember(state.widgetAliases) {
        state.widgetAliases
            .filter { !it.deleted && (it.forwards + it.sends + it.replies) > 0L }
            .sortedByDescending { it.forwards + it.sends + it.replies }
            .take(4)
    }
    val topBlockedAliases = remember(state.widgetAliases) {
        state.widgetAliases
            .filter { !it.deleted && it.blocks > 0L }
            .sortedByDescending { it.blocks }
            .take(4)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .graphicsLayer {
                val s = 1f - (backProgress * 0.05f)
                scaleX = s
                scaleY = s
                translationX = backProgress * 28f
            },
    ) {
        NytheSubScreenTopBar(
            title = "Shield Telemetry",
            subtitle = "${state.totalAliases} aliases · ${state.activeCount} active",
            onBack = onBack,
            trailing = {
                Surface(
                    onClick = { onCommand(FfiCommand.RefreshStats) },
                    shape = CircleShape,
                    color = semanticColors.segBg,
                    modifier = Modifier.size(38.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = NytheIcons.Refresh,
                            contentDescription = "Refresh stats",
                            tint = semanticColors.segFg,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            },
        )

        NythePullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { onCommand(FfiCommand.RefreshStats) },
            modifier = Modifier.weight(1f),
        ) {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 132.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
            ) {
                // 1. 7 Days | 90 Days Period Switcher
                item(key = "stats_period", contentType = "stats_period") {
                    NytheConnectedButtonGroup(
                        options = listOf(
                            NytheButtonGroupOption(StatsPeriod.DAYS_7, "7 Days"),
                            NytheButtonGroupOption(StatsPeriod.DAYS_90, "90 Days"),
                        ),
                        selected = period,
                        onSelect = { period = it },
                        height = 40.dp,
                    )
                }

                // 2. Hero Shield Ring + Delivery Health Summary
                item(key = "stats_hero", contentType = "stats_hero") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(NytheTokens.HeroCardRadius))
                            .nytheAtelierSurface(tokens = semanticColors.atelier, topRadius = NytheTokens.HeroCardRadius)
                            .padding(16.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(92.dp),
                            ) {
                                val fwdColor = semanticColors.success
                                val blkColor = semanticColors.shieldBlocked
                                val sentColor = semanticColors.sent
                                val repColor = semanticColors.replied
                                val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val stroke = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round)
                                    drawArc(
                                        color = trackColor,
                                        startAngle = 0f,
                                        sweepAngle = 360f,
                                        useCenter = false,
                                        style = stroke,
                                    )
                                    if (total > 0L) {
                                        val segments = listOf(
                                            forwards to fwdColor,
                                            blocks to blkColor,
                                            sends to sentColor,
                                            replies to repColor,
                                        ).filter { it.first > 0L }
                                        var start = -90f
                                        segments.forEach { (count, col) ->
                                            val sweep = (count.toFloat() / total.toFloat()) * 360f * donutSweep
                                            if (sweep > 1.5f) {
                                                drawArc(
                                                    color = col,
                                                    startAngle = start,
                                                    sweepAngle = (sweep - 3f).coerceAtLeast(1.5f),
                                                    useCenter = false,
                                                    style = stroke,
                                                )
                                            }
                                            start += sweep
                                        }
                                    }
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = animTotal.toString(),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = if (is90d) "90d" else "7d",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    text = "$cleanPct% Clean Traffic",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = if (blocks > 0L) {
                                        "$blocks unwanted messages stopped before reaching your inbox."
                                    } else {
                                        "Zero spam blocked in the last ${if (is90d) "90" else "7"} days."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    StatusCountDot("${state.activeCount} active", semanticColors.success)
                                    StatusCountDot("${state.pausedCount} paused", semanticColors.shieldBlocked)
                                }
                            }
                        }
                    }
                }

                // 3. 2×2 Real Mailx KPI Grid (Forwarded, Blocked, Sent, Replied)
                item(key = "stats_kpi_grid", contentType = "stats_kpi_grid") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            StatsKpiCard(
                                title = "Forwarded",
                                value = forwards,
                                subtitle = "Delivered to inbox",
                                icon = NytheIcons.NorthEast,
                                tint = semanticColors.success,
                                modifier = Modifier.weight(1f),
                            )
                            StatsKpiCard(
                                title = "Blocked",
                                value = blocks,
                                subtitle = "Stopped before inbox",
                                icon = NytheIcons.Block,
                                tint = semanticColors.shieldBlocked,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            StatsKpiCard(
                                title = "Sent",
                                value = sends,
                                subtitle = "New emails sent",
                                icon = NytheIcons.Send,
                                tint = semanticColors.sent,
                                modifier = Modifier.weight(1f),
                            )
                            StatsKpiCard(
                                title = "Replied",
                                value = replies,
                                subtitle = "Anonymous replies",
                                icon = NytheIcons.Reply,
                                tint = semanticColors.replied,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                // 4. 7-Day Stacked Traffic Pulse Chart (with interactive day tap tooltip)
                if (stats.daily7d.isNotEmpty()) {
                    item(key = "stats_daily_pulse", contentType = "stats_daily_pulse") {
                        DailyTrafficPulseCard(
                            buckets = stats.daily7d,
                            selectedIndex = selectedDayIndex,
                            onSelectDay = { idx ->
                                selectedDayIndex = if (selectedDayIndex == idx) -1 else idx
                            },
                        )
                    }
                }

                // 5. Traffic by Domain (Always-Colored @domain)
                if (stats.domainBreakdown.isNotEmpty()) {
                    item(key = "stats_domains", contentType = "stats_domains") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                                .nytheAtelierSurface(tokens = semanticColors.atelier, topRadius = 22.dp)
                                .padding(16.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                NytheSectionHeader(title = "Traffic by Domain")
                                val maxDomainTotal = stats.domainBreakdown.maxOfOrNull { max(it.total, 1L) } ?: 1L
                                stats.domainBreakdown.take(6).forEach { dom ->
                                    val tint = NytheTokens.domainTint(dom.domain, semanticColors.isDark)
                                    val share = (dom.total.toFloat() / maxDomainTotal.toFloat()).coerceIn(0f, 1f)
                                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(
                                                text = "@${dom.domain}",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Bold,
                                                color = tint,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Text(
                                                text = "${dom.aliasCount} aliases · ${dom.total} msgs",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = FontFamily.Monospace,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        NytheSegmentedProgressBar(
                                            progress = share,
                                            fillColor = tint,
                                            height = 5.dp,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 6. Offline Alias Hygiene Audit (Section 9 Group B)
                item(key = "stats_hygiene_audit", contentType = "stats_hygiene_audit") {
                    OfflineHygieneAuditCard(
                        totalIssues = audit.totalIssues.toInt(),
                        spamMagnets = audit.spamMagnets,
                        dormantAliases = audit.dormantAliases,
                        domainIssues = audit.domainIssues,
                        recipientsWithoutPgp = audit.recipientsWithoutPgp,
                        onOpenAlias = { aliasId ->
                            onBack()
                            onCommand(FfiCommand.OpenAliasDetail(aliasId))
                        },
                    )
                }

                // 7. Most Active Aliases
                if (topActiveAliases.isNotEmpty()) {
                    item(key = "stats_top_active_hdr", contentType = "section_header") {
                        NytheSectionHeader(title = "Most Active Aliases")
                    }
                    items(topActiveAliases, key = { "active_${it.id}" }, contentType = { "stats_alias_row" }) { alias ->
                        StatsAliasRankRow(
                            note = alias.note,
                            localPart = alias.localPart,
                            domain = alias.domain,
                            metric = "${alias.forwards + alias.sends + alias.replies} msgs",
                            tint = semanticColors.success,
                            onClick = {
                                onBack()
                                onCommand(FfiCommand.OpenAliasDetail(alias.id))
                            },
                        )
                    }
                }

                // 8. Most Blocked (Spam Magnets)
                if (topBlockedAliases.isNotEmpty()) {
                    item(key = "stats_top_blocked_hdr", contentType = "section_header") {
                        NytheSectionHeader(title = "Most Blocked")
                    }
                    items(topBlockedAliases, key = { "blocked_${it.id}" }, contentType = { "stats_alias_row" }) { alias ->
                        StatsAliasRankRow(
                            note = alias.note,
                            localPart = alias.localPart,
                            domain = alias.domain,
                            metric = "${alias.blocks} blocked",
                            tint = semanticColors.shieldBlocked,
                            onClick = {
                                onBack()
                                onCommand(FfiCommand.OpenAliasDetail(alias.id))
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusCountDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StatsKpiCard(
    title: String,
    value: Long,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val semanticColors = LocalNytheSemanticColors.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .nytheAtelierSurface(tokens = semanticColors.atelier, topRadius = 20.dp)
            .padding(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.headlineSmall,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
                color = tint,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DailyTrafficPulseCard(
    buckets: List<FfiDailyStatBucket>,
    selectedIndex: Int,
    onSelectDay: (Int) -> Unit,
) {
    val semanticColors = LocalNytheSemanticColors.current
    val maxDay = buckets.maxOfOrNull { max(it.forwards + it.blocks + it.sends + it.replies, 1L) } ?: 1L
    val inspected = buckets.getOrNull(selectedIndex)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .nytheAtelierSurface(tokens = semanticColors.atelier, topRadius = 22.dp)
            .padding(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                NytheSectionHeader(title = "7-Day Traffic Pulse", modifier = Modifier.weight(1f))
                Text(
                    text = inspected?.dateIso ?: "Tap bar to inspect",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (inspected != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = semanticColors.atelier.cardWell,
                    border = BorderStroke(1.dp, semanticColors.atelier.cardBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = "Fwd ${inspected.forwards}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = semanticColors.success,
                        )
                        Text(
                            text = "Blk ${inspected.blocks}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = semanticColors.shieldBlocked,
                        )
                        Text(
                            text = "Sent ${inspected.sends}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = semanticColors.sent,
                        )
                        Text(
                            text = "Rep ${inspected.replies}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = semanticColors.replied,
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp),
            ) {
                buckets.forEachIndexed { idx, day ->
                    val dayTotal = day.forwards + day.blocks + day.sends + day.replies
                    val heightFraction = if (dayTotal > 0L) {
                        (dayTotal.toFloat() / maxDay.toFloat()).coerceIn(0.10f, 1f)
                    } else {
                        0.04f
                    }
                    val isSel = idx == selectedIndex
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectDay(idx) }
                            .padding(vertical = 2.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.BottomCenter,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier
                                    .width(if (isSel) 20.dp else 15.dp)
                                    .fillMaxHeight(heightFraction),
                            ) {
                                val sentRep = day.sends + day.replies
                                if (dayTotal == 0L) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)),
                                    )
                                } else {
                                    if (sentRep > 0L) {
                                        Box(
                                            modifier = Modifier
                                                .weight(sentRep.toFloat())
                                                .fillMaxWidth()
                                                .clip(CircleShape)
                                                .background(semanticColors.sent),
                                        )
                                    }
                                    if (day.blocks > 0L) {
                                        Box(
                                            modifier = Modifier
                                                .weight(day.blocks.toFloat())
                                                .fillMaxWidth()
                                                .clip(CircleShape)
                                                .background(semanticColors.shieldBlocked),
                                        )
                                    }
                                    if (day.forwards > 0L) {
                                        Box(
                                            modifier = Modifier
                                                .weight(day.forwards.toFloat())
                                                .fillMaxWidth()
                                                .clip(CircleShape)
                                                .background(semanticColors.success),
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = day.dayLabel.take(3),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.Medium,
                            color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OfflineHygieneAuditCard(
    totalIssues: Int,
    spamMagnets: List<FfiHygieneIssue>,
    dormantAliases: List<FfiHygieneIssue>,
    domainIssues: List<FfiHygieneIssue>,
    recipientsWithoutPgp: List<FfiHygieneIssue>,
    onOpenAlias: (String) -> Unit,
) {
    val semanticColors = LocalNytheSemanticColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .nytheAtelierSurface(
                tokens = semanticColors.atelier,
                topRadius = 22.dp,
                borderColor = if (totalIssues > 0) {
                    semanticColors.shieldBlocked.copy(alpha = 0.34f)
                } else {
                    semanticColors.success.copy(alpha = 0.34f)
                },
            )
            .padding(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = if (totalIssues > 0) NytheIcons.Shield else NytheIcons.VerifiedUser,
                        contentDescription = null,
                        tint = if (totalIssues > 0) semanticColors.shieldBlocked else semanticColors.success,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Alias Hygiene Audit",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = if (totalIssues > 0) semanticColors.shieldBlockedContainer else semanticColors.successContainer,
                ) {
                    Text(
                        text = if (totalIssues > 0) "$totalIssues findings" else "All clear",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (totalIssues > 0) semanticColors.shieldBlocked else semanticColors.success,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    )
                }
            }

            if (totalIssues == 0) {
                Text(
                    text = "No spam magnets, DNS issues, or dormant aliases detected across your vault.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                val sections = listOf(
                    Triple("Spam Magnets", spamMagnets, semanticColors.shieldBlocked),
                    Triple("Domain Issues", domainIssues, MaterialTheme.colorScheme.error),
                    Triple("Dormant Aliases", dormantAliases, MaterialTheme.colorScheme.onSurfaceVariant),
                    Triple("Recipients Without PGP", recipientsWithoutPgp, MaterialTheme.colorScheme.primary),
                ).filter { it.second.isNotEmpty() }

                sections.forEachIndexed { idx, (label, itemsList, tint) ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "$label (${itemsList.size})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = tint,
                        )
                        itemsList.take(3).forEach { issue ->
                            val isAliasTarget = label != "Recipients Without PGP" && issue.targetId.isNotBlank()
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .then(
                                        if (isAliasTarget) {
                                            Modifier.clickable { onOpenAlias(issue.targetId) }
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .padding(vertical = 4.dp, horizontal = 4.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = issue.title,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = issue.detail,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (isAliasTarget) {
                                    Icon(
                                        imageVector = NytheIcons.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                    if (idx < sections.lastIndex) {
                        HorizontalDivider(color = semanticColors.atelier.cardBorder)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatsAliasRankRow(
    note: String,
    localPart: String,
    domain: String,
    metric: String,
    tint: Color,
    onClick: () -> Unit,
) {
    val semanticColors = LocalNytheSemanticColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .nytheAtelierSurface(tokens = semanticColors.atelier, topRadius = 16.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 11.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.weight(1f),
            ) {
                if (note.isNotBlank()) {
                    Text(
                        text = note.trim(),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                NytheAliasText(
                    localPart = localPart,
                    domain = domain,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Text(
                text = metric,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = tint,
            )
            Icon(
                imageVector = NytheIcons.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
