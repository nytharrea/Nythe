package dev.nythe.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nythe.app.ui.components.NytheAtelierPillFab
import dev.nythe.app.ui.components.NytheButtonGroupOption
import dev.nythe.app.ui.components.NytheConnectedButtonGroup
import dev.nythe.app.ui.icons.NytheIcons
import dev.nythe.app.ui.theme.LocalNytheReducedMotion
import dev.nythe.app.ui.theme.LocalNytheSemanticColors
import dev.nythe.ffi.FfiAppSnapshot
import dev.nythe.ffi.FfiCommand
import dev.nythe.ffi.FfiMailSection
import dev.nythe.ffi.FfiSessionKind

/**
 * Approved Mail Hub Redesign (Section 8):
 * - Single clean header without stray top-right app icon.
 * - Boxvi connected 3-tab switcher (`Recipients | Domains | Blocklist`) directly below header.
 * - Bottom-right Thumb-Reach Pill FAB (`+ Add Recipient` / `+ Add Domain` / `+ Block Sender`)
 *   floating cleanly above the bevel-free 4-tab bottom dock.
 */
@Composable
fun MailHubScreen(
    state: FfiAppSnapshot,
    onCommand: (FfiCommand) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val reducedMotion = LocalNytheReducedMotion.current
    val semanticColors = LocalNytheSemanticColors.current

    var addRecipientTrigger by remember { mutableIntStateOf(0) }
    var addDomainTrigger by remember { mutableIntStateOf(0) }
    var addBlockTrigger by remember { mutableIntStateOf(0) }

    if (state.sessionKind != FfiSessionKind.FULL_WEB) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = semanticColors.warningContainer,
                    modifier = Modifier.size(56.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = NytheIcons.Lock,
                            contentDescription = null,
                            tint = semanticColors.warning,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
                Text(
                    text = "Email Sign-In Required",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Managing forwarding recipients, custom domains, and sender blocklists requires signing in with Email & Password.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        return
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Single clean header (zero stray top-right app icon, zero top +Add clutter)
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 10.dp, bottom = 8.dp),
            ) {
                Text(
                    text = "Mail",
                    style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp),
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.6).sp,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = when (state.activeMailSection) {
                        FfiMailSection.RECIPIENTS -> {
                            val verified = state.recipients.count { it.isActive }
                            val pgpOn = state.recipients.count { it.hasPgpKey && it.pgpEnabled }
                            "$verified verified · ${state.recipients.size} total" +
                                if (pgpOn > 0) " · $pgpOn PGP active" else ""
                        }
                        FfiMailSection.DOMAINS -> {
                            val verified = state.domains.count { it.ownerVerified && it.mxVerified && it.sendVerified }
                            "$verified verified custom · ${state.defaults.builtInDomains.size} built-in domains"
                        }
                        FfiMailSection.BLOCKLIST -> {
                            val totalBlocked = state.blocklist.sumOf { it.blocked }
                            "${state.blocklist.size} / 1,000 entries" +
                                if (totalBlocked > 0L) " · $totalBlocked stopped" else " · silently discards spam"
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            NytheConnectedButtonGroup(
                options = listOf(
                    NytheButtonGroupOption(
                        value = FfiMailSection.RECIPIENTS,
                        label = "Recipients",
                        badge = state.recipients.size.toString(),
                    ),
                    NytheButtonGroupOption(
                        value = FfiMailSection.DOMAINS,
                        label = "Domains",
                        badge = state.domains.size.toString(),
                    ),
                    NytheButtonGroupOption(
                        value = FfiMailSection.BLOCKLIST,
                        label = "Blocklist",
                        badge = state.blocklist.size.toString(),
                    ),
                ),
                selected = state.activeMailSection,
                onSelect = { onCommand(FfiCommand.SetMailSection(it)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            )

            Box(modifier = Modifier.weight(1f)) {
                AnimatedContent(
                    targetState = state.activeMailSection,
                    transitionSpec = {
                        if (reducedMotion) {
                            fadeIn(tween(140)) togetherWith fadeOut(tween(120))
                        } else {
                            (fadeIn(tween(200)) + slideInVertically(tween(220)) { 14 }) togetherWith fadeOut(tween(140))
                        }
                    },
                    label = "mailSectionSwap",
                ) { section ->
                    when (section) {
                        FfiMailSection.RECIPIENTS -> RecipientsScreen(
                            state = state,
                            onCommand = onCommand,
                            onShowMessage = onShowMessage,
                            addRequestTrigger = addRecipientTrigger,
                        )
                        FfiMailSection.DOMAINS -> DomainsSection(
                            state = state,
                            onCommand = onCommand,
                            onShowMessage = onShowMessage,
                            addRequestTrigger = addDomainTrigger,
                        )
                        FfiMailSection.BLOCKLIST -> BlocklistSection(
                            state = state,
                            onCommand = onCommand,
                            addRequestTrigger = addBlockTrigger,
                        )
                    }
                }
            }
        }

        // Bottom-right Thumb-Reach Pill FAB above the floating bottom dock
        val fabLabel = when (state.activeMailSection) {
            FfiMailSection.RECIPIENTS -> "Add Recipient"
            FfiMailSection.DOMAINS -> "Add Domain"
            FfiMailSection.BLOCKLIST -> "Block Sender"
        }
        val fabIcon = when (state.activeMailSection) {
            FfiMailSection.RECIPIENTS -> NytheIcons.PersonAdd
            FfiMailSection.DOMAINS -> NytheIcons.Add
            FfiMailSection.BLOCKLIST -> NytheIcons.Block
        }
        NytheAtelierPillFab(
            label = fabLabel,
            icon = fabIcon,
            onClick = {
                when (state.activeMailSection) {
                    FfiMailSection.RECIPIENTS -> addRecipientTrigger++
                    FfiMailSection.DOMAINS -> addDomainTrigger++
                    FfiMailSection.BLOCKLIST -> addBlockTrigger++
                }
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 16.dp, bottom = 84.dp),
        )
    }
}
