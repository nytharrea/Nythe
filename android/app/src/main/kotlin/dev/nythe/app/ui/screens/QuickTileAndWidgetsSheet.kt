package dev.nythe.app.ui.screens

import android.app.StatusBarManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.graphics.drawable.Icon as AndroidIcon
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nythe.app.R
import dev.nythe.app.bridge.NytheQuickAliasTileService
import dev.nythe.app.os.CommandStripWidgetProvider
import dev.nythe.app.os.PinnedAliasesWidgetProvider
import dev.nythe.app.os.QuickCreateWidgetProvider
import dev.nythe.app.os.ShieldPulseWidgetProvider
import dev.nythe.app.os.SingleAliasWidgetProvider
import dev.nythe.app.ui.components.NytheSectionHeader
import dev.nythe.app.ui.components.NytheSheetHeader
import dev.nythe.app.ui.icons.NytheIcons
import dev.nythe.app.ui.theme.LocalNytheSemanticColors
import dev.nythe.app.ui.theme.NytheTokens
import dev.nythe.ffi.FfiAppSnapshot

private val SheetWidgetSurface = Color(0xFF0B0D12)
private val SheetWidgetWell = Color(0xFF101319)
private val SheetWidgetPill = Color(0xFF161A23)
private val SheetWidgetInk = Color(0xFFE8EDF5)
private val SheetWidgetOnInk = Color(0xFF090C12)
private val SheetWidgetBorder = Color(0x1AFFFFFF)
private val SheetWidgetSub = Color(0xFF96A0B4)
private val SheetWidgetEmerald = Color(0xFF34D399)
private val SheetWidgetAmber = Color(0xFFFBBF24)
private val SheetWidgetSky = Color(0xFF60A5FA)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickTileAndWidgetsSheet(
    state: FfiAppSnapshot,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberNytheModalSheetState()
    val context = LocalContext.current
    val semanticColors = LocalNytheSemanticColors.current

    fun requestPinWidget(providerClass: Class<*>, label: String) {
        val manager = AppWidgetManager.getInstance(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager.isRequestPinAppWidgetSupported) {
            val provider = ComponentName(context, providerClass)
            val requested = try {
                manager.requestPinAppWidget(provider, null, null)
            } catch (_: Throwable) {
                false
            }
            if (requested) {
                onShowMessage("Follow the launcher prompt to place $label")
            } else {
                onShowMessage("Long-press your home screen → Widgets → Nythe to add $label")
            }
        } else {
            onShowMessage("Long-press your home screen → Widgets → Nythe to add $label")
        }
    }

    fun requestAddQuickTile() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val statusBar = context.getSystemService(StatusBarManager::class.java)
            if (statusBar != null) {
                val component = ComponentName(context, NytheQuickAliasTileService::class.java)
                val icon = AndroidIcon.createWithResource(context, R.drawable.ic_qs_new_alias)
                try {
                    statusBar.requestAddTileService(
                        component,
                        "New Alias",
                        icon,
                        context.mainExecutor,
                    ) { resultCode ->
                        val msg = when (resultCode) {
                            StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> "Quick Settings Tile added"
                            StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> "Quick Settings Tile is already added"
                            else -> "Edit Quick Settings from the shade to add Nythe"
                        }
                        onShowMessage(msg)
                    }
                    return
                } catch (_: Throwable) {
                    onShowMessage("Pull down Quick Settings → Edit → drag \"New Alias\" tile")
                    return
                }
            }
        }
        onShowMessage("Pull down Quick Settings → Edit → drag \"New Alias\" tile")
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
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            NytheSheetHeader(
                icon = NytheIcons.Widgets,
                title = "Quick Tile & Widgets",
                subtitle = "Atelier home-screen widgets & Android shortcuts",
            )

            // 1. PURE AMOLED HOME SCREEN WIDGET GALLERY (ALL 5 WIDGETS)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NytheSectionHeader(title = "Home Screen Widgets", meta = "5 AMOLED · Resizable")

                if (state.uiPrefs.appLockEnabled) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SheetWidgetAmber.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, SheetWidgetAmber.copy(alpha = 0.28f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        ) {
                            Icon(
                                imageVector = NytheIcons.Lock,
                                contentDescription = null,
                                tint = SheetWidgetAmber,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "App Lock active · Widget aliases & stats stay hidden until unlocked",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFF3F6FC),
                            )
                        }
                    }
                }

                // Widget 1: Airlock Quick Forge
                AmoledWidgetGalleryCard(
                    title = "Airlock Quick Forge",
                    sizeBadge = "2×1 · 4×2",
                    subtitle = "1-tap generate & copy + last forged alias bar",
                    onAdd = { requestPinWidget(QuickCreateWidgetProvider::class.java, "Airlock Quick Forge") },
                    miniPreview = { MiniQuickForgePreview(activeCount = state.activeCount.toInt()) },
                )

                // Widget 2: Airlock Alias Deck
                AmoledWidgetGalleryCard(
                    title = "Airlock Alias Deck",
                    sizeBadge = "4×2 · 4×4",
                    subtitle = "Pinned & recent keycards with 1-tap Copy & Mask",
                    onAdd = { requestPinWidget(PinnedAliasesWidgetProvider::class.java, "Airlock Alias Deck") },
                    miniPreview = { MiniAliasDeckPreview(pinnedCount = state.pinnedCount.toInt()) },
                )

                // Widget 3: Shield Pulse Telemetry
                AmoledWidgetGalleryCard(
                    title = "Shield Pulse Telemetry",
                    sizeBadge = "2×2 · 4×2",
                    subtitle = "Live 7D/90D forwards, blocks & sparkline monitor",
                    onAdd = { requestPinWidget(ShieldPulseWidgetProvider::class.java, "Shield Pulse Telemetry") },
                    miniPreview = {
                        MiniShieldPulsePreview(
                            forwards = state.stats.total7dForwards,
                            blocks = state.stats.total7dBlocks,
                        )
                    },
                )

                // Widget 4: Single Alias Focus Tile
                AmoledWidgetGalleryCard(
                    title = "Single Alias Focus Tile",
                    sizeBadge = "2×2 · 4×2",
                    subtitle = "Pin one favorite keycard with Copy & Pause 24h",
                    onAdd = { requestPinWidget(SingleAliasWidgetProvider::class.java, "Single Alias Focus Tile") },
                    miniPreview = { MiniSingleAliasPreview() },
                )

                // Widget 5: Minimal Command Strip
                AmoledWidgetGalleryCard(
                    title = "Minimal Command Strip",
                    sizeBadge = "4×1",
                    subtitle = "Razor-thin pill dock: Instant, Custom, Wildcard & Search",
                    onAdd = { requestPinWidget(CommandStripWidgetProvider::class.java, "Minimal Command Strip") },
                    miniPreview = { MiniCommandStripPreview() },
                )
            }

            // 2. QUICK SETTINGS TILE (Zero technical jargon)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NytheSectionHeader(title = "Quick Settings Tile", meta = "Notification shade")
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = SheetWidgetSurface,
                    border = BorderStroke(1.dp, SheetWidgetBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(14.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SheetWidgetSky.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, SheetWidgetSky.copy(alpha = 0.28f)),
                            modifier = Modifier.size(38.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    NytheIcons.Bolt,
                                    contentDescription = null,
                                    tint = SheetWidgetSky,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "New Alias Tile",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFF3F6FC),
                            )
                            Text(
                                text = "Create an alias from any app · Respects lock screen",
                                style = MaterialTheme.typography.bodySmall,
                                color = SheetWidgetSub,
                            )
                        }
                        FilledTonalButton(
                            onClick = ::requestAddQuickTile,
                            shape = CircleShape,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = SheetWidgetPill,
                                contentColor = Color(0xFFF3F6FC),
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        ) {
                            Text("Add", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }

            // 3. SYSTEM INTEGRATION (Shortcuts, Share & Selection)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NytheSectionHeader(title = "System Integration", meta = "Shortcuts & share")
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = SheetWidgetSurface,
                    border = BorderStroke(1.dp, SheetWidgetBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(14.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0x0DFFFFFF),
                                modifier = Modifier.size(38.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "4×",
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = SheetWidgetSky,
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Launcher App Shortcuts",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFFF3F6FC),
                                )
                                Text(
                                    text = "Long-press Nythe: New Alias, Custom, Search, Stats",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SheetWidgetSub,
                                )
                            }
                        }

                        HorizontalDivider(color = SheetWidgetBorder)

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(14.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0x0DFFFFFF),
                                modifier = Modifier.size(38.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        NytheIcons.Share,
                                        contentDescription = null,
                                        tint = SheetWidgetEmerald,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Share & Text Selection",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFFF3F6FC),
                                )
                                Text(
                                    text = "Share any email or Mailx tracker report link to Nythe",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SheetWidgetSub,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AmoledWidgetGalleryCard(
    title: String,
    sizeBadge: String,
    subtitle: String,
    onAdd: () -> Unit,
    miniPreview: @Composable () -> Unit,
) {
    Surface(
        onClick = onAdd,
        shape = RoundedCornerShape(20.dp),
        color = SheetWidgetSurface,
        border = BorderStroke(1.dp, SheetWidgetBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(14.dp),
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFF3F6FC),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = sizeBadge,
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Monospace,
                            color = SheetWidgetSub,
                        )
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = SheetWidgetSub,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Button(
                    onClick = onAdd,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SheetWidgetInk,
                        contentColor = SheetWidgetOnInk,
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.height(34.dp),
                ) {
                    Text(
                        text = "+ Add",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            miniPreview()
        }
    }
}

@Composable
private fun MiniQuickForgePreview(activeCount: Int) {
    Surface(
        shape = CircleShape,
        color = Color(0xFF06070A),
        border = BorderStroke(1.dp, Color(0x22FFFFFF)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(SheetWidgetEmerald),
                )
                Text(
                    text = "Nythe Forge · $activeCount active",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = Color(0xFFDCE4F2),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Surface(
                    shape = RoundedCornerShape(topStart = 99.dp, bottomStart = 99.dp, topEnd = 6.dp, bottomEnd = 6.dp),
                    color = SheetWidgetInk,
                ) {
                    Text(
                        text = "⚡ Quick",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = SheetWidgetOnInk,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 99.dp, bottomEnd = 99.dp),
                    color = SheetWidgetPill,
                ) {
                    Text(
                        text = "Custom",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SheetWidgetInk,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniAliasDeckPreview(pinnedCount: Int) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF06070A),
        border = BorderStroke(1.dp, Color(0x22FFFFFF)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(24.dp)
                    .clip(CircleShape)
                    .background(SheetWidgetEmerald),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (pinnedCount > 0) "Pinned Aliases ($pinnedCount)" else "GitHub · Shopping",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFF3F6FC),
                    maxLines = 1,
                )
                Text(
                    text = "dev.octocat9@nythe.dev",
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    color = Color(0xFFC084FC),
                    maxLines = 1,
                )
            }
            Surface(shape = RoundedCornerShape(8.dp), color = SheetWidgetPill) {
                Text(
                    text = "Copy",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = SheetWidgetInk,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
    }
}

@Composable
private fun MiniShieldPulsePreview(forwards: Long, blocks: Long) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF06070A),
        border = BorderStroke(1.dp, Color(0x22FFFFFF)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "↗ $forwards",
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = SheetWidgetEmerald,
                )
                Text(
                    text = "⊘ $blocks",
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = SheetWidgetAmber,
                )
            }
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                val heights = listOf(10.dp, 7.dp, 14.dp, 9.dp, 16.dp, 8.dp, 13.dp)
                heights.forEachIndexed { idx, h ->
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(h)
                            .clip(CircleShape)
                            .background(if (idx == heights.lastIndex) SheetWidgetSky else SheetWidgetEmerald),
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniSingleAliasPreview() {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF06070A),
        border = BorderStroke(1.dp, Color(0x22FFFFFF)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(22.dp)
                    .clip(CircleShape)
                    .background(SheetWidgetEmerald),
            )
            Text(
                text = "orders.prime55@mailx.net",
                fontSize = 10.5.sp,
                fontFamily = FontFamily.Monospace,
                color = SheetWidgetSky,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Surface(shape = CircleShape, color = SheetWidgetWell) {
                Text(
                    text = "Copy · Pause",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SheetWidgetInk,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
    }
}

@Composable
private fun MiniCommandStripPreview() {
    Surface(
        shape = CircleShape,
        color = Color(0xFF06070A),
        border = BorderStroke(1.dp, Color(0x22FFFFFF)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.padding(4.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(topStart = 99.dp, bottomStart = 99.dp, topEnd = 8.dp, bottomEnd = 8.dp),
                color = SheetWidgetInk,
                modifier = Modifier.weight(1f),
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 5.dp)) {
                    Text("⚡ Instant", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = SheetWidgetOnInk)
                }
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = SheetWidgetPill,
                modifier = Modifier.weight(1f),
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 5.dp)) {
                    Text("Custom", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = SheetWidgetSky)
                }
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = SheetWidgetPill,
                modifier = Modifier.weight(1f),
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 5.dp)) {
                    Text("Wildcard", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = SheetWidgetAmber)
                }
            }
            Surface(
                shape = RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp, topEnd = 99.dp, bottomEnd = 99.dp),
                color = SheetWidgetPill,
                modifier = Modifier.weight(1f),
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 5.dp)) {
                    Text("Search", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = SheetWidgetInk)
                }
            }
        }
    }
}
