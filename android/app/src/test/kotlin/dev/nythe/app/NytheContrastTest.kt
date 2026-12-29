package dev.nythe.app

import androidx.compose.ui.graphics.Color
import dev.nythe.app.ui.theme.NytheAtelierSurfaceTokens
import dev.nythe.app.ui.theme.NytheTokens
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Pure Kotlin/JUnit WCAG 2.1 AA contrast gate across all 5 static built-in palettes
 * (AMOLED, Graphite Dark, and Light), semantic roles, Boxvi connected buttons,
 * switch outlines, and always-colored @domain tints.
 */
class NytheContrastTest {

    private fun linearize(channel: Float): Double {
        val c = channel.toDouble()
        return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }

    private fun luminance(color: Color): Double =
        0.2126 * linearize(color.red) +
            0.7152 * linearize(color.green) +
            0.0722 * linearize(color.blue)

    private fun contrastRatio(fg: Color, bg: Color): Double {
        val l1 = luminance(fg)
        val l2 = luminance(bg)
        return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
    }

    private fun assertWcagAa(label: String, fg: Color, bg: Color, minRatio: Double = 4.5) {
        val ratio = contrastRatio(fg, bg)
        assertTrue(
            "WCAG AA contrast failed for '$label': %.2f:1 (required >= %.1f:1)".format(ratio, minRatio),
            ratio >= minRatio,
        )
    }

    private fun assertPaletteContract(
        name: String,
        bg: Color,
        surf: Color,
        surfHighest: Color,
        outline: Color,
        onSurface: Color,
        onSurfaceVariant: Color,
        primary: Color,
        onPrimary: Color,
        primaryContainer: Color,
        onPrimaryContainer: Color,
        segBg: Color,
        segFg: Color,
        segActiveBg: Color,
        segActiveFg: Color,
        atelier: NytheAtelierSurfaceTokens,
    ) {
        assertWcagAa("$name onSurface / bg", onSurface, bg)
        assertWcagAa("$name onSurface / surf", onSurface, surf)
        assertWcagAa("$name onSurface / cardBg", onSurface, atelier.cardBg)
        assertWcagAa("$name onSurface / cardWell", onSurface, atelier.cardWell)
        assertWcagAa("$name onSurfaceVariant / cardBg", onSurfaceVariant, atelier.cardBg)
        assertWcagAa("$name onSurfaceVariant / cardWell", onSurfaceVariant, atelier.cardWell)
        assertWcagAa("$name primary / bg", primary, bg)
        assertWcagAa("$name primary / cardBg", primary, atelier.cardBg)
        assertWcagAa("$name primary / cardWell", primary, atelier.cardWell)
        assertWcagAa("$name onPrimary / primary", onPrimary, primary)
        assertWcagAa("$name onPrimaryContainer / primaryContainer", onPrimaryContainer, primaryContainer)
        assertWcagAa("$name segFg / segBg", segFg, segBg, 6.5)
        assertWcagAa("$name segActiveFg / segActiveBg", segActiveFg, segActiveBg, 7.0)
        assertWcagAa("$name outline / switch track", outline, surfHighest, 3.0)
    }

    @Test
    fun allFiveBuiltInPalettesMeetWcagAaAcrossAmoledGraphiteAndLight() {
        // 1. Obsidian
        assertPaletteContract(
            name = "Obsidian AMOLED",
            bg = NytheTokens.AmoledBackground,
            surf = NytheTokens.ObsidianDarkSurface,
            surfHighest = NytheTokens.ObsidianDarkSurfaceHighest,
            outline = NytheTokens.ObsidianDarkOutline,
            onSurface = NytheTokens.ObsidianDarkOnSurface,
            onSurfaceVariant = NytheTokens.ObsidianDarkOnSurfaceVariant,
            primary = NytheTokens.ObsidianDarkPrimary,
            onPrimary = NytheTokens.ObsidianDarkOnPrimary,
            primaryContainer = NytheTokens.ObsidianDarkPrimaryContainer,
            onPrimaryContainer = NytheTokens.ObsidianDarkOnPrimaryContainer,
            segBg = NytheTokens.ObsidianDarkSegBg,
            segFg = NytheTokens.ObsidianDarkSegFg,
            segActiveBg = NytheTokens.ObsidianDarkSegActiveBg,
            segActiveFg = NytheTokens.ObsidianDarkSegActiveFg,
            atelier = NytheTokens.ObsidianAmoledSurfaces,
        )
        assertPaletteContract(
            name = "Obsidian Graphite Dark",
            bg = NytheTokens.GraphiteDarkBackground,
            surf = NytheTokens.ObsidianGraphiteSurfaces.cardBgPressed,
            surfHighest = NytheTokens.ObsidianDarkSurfaceHighest,
            outline = NytheTokens.ObsidianDarkOutline,
            onSurface = NytheTokens.ObsidianDarkOnSurface,
            onSurfaceVariant = NytheTokens.ObsidianDarkOnSurfaceVariant,
            primary = NytheTokens.ObsidianDarkPrimary,
            onPrimary = NytheTokens.ObsidianDarkOnPrimary,
            primaryContainer = NytheTokens.ObsidianDarkPrimaryContainer,
            onPrimaryContainer = NytheTokens.ObsidianDarkOnPrimaryContainer,
            segBg = NytheTokens.ObsidianDarkSegBg,
            segFg = NytheTokens.ObsidianDarkSegFg,
            segActiveBg = NytheTokens.ObsidianDarkSegActiveBg,
            segActiveFg = NytheTokens.ObsidianDarkSegActiveFg,
            atelier = NytheTokens.ObsidianGraphiteSurfaces,
        )
        assertPaletteContract(
            name = "Obsidian Light",
            bg = NytheTokens.ObsidianLightBackground,
            surf = NytheTokens.ObsidianLightSurface,
            surfHighest = NytheTokens.ObsidianLightSurfaceHighest,
            outline = NytheTokens.ObsidianLightOutline,
            onSurface = NytheTokens.ObsidianLightOnSurface,
            onSurfaceVariant = NytheTokens.ObsidianLightOnSurfaceVariant,
            primary = NytheTokens.ObsidianLightPrimary,
            onPrimary = NytheTokens.ObsidianLightOnPrimary,
            primaryContainer = NytheTokens.ObsidianLightPrimaryContainer,
            onPrimaryContainer = NytheTokens.ObsidianLightOnPrimaryContainer,
            segBg = NytheTokens.ObsidianLightSegBg,
            segFg = NytheTokens.ObsidianLightSegFg,
            segActiveBg = NytheTokens.ObsidianLightSegActiveBg,
            segActiveFg = NytheTokens.ObsidianLightSegActiveFg,
            atelier = NytheTokens.ObsidianLightSurfaces,
        )

        // 2. Sapphire
        assertPaletteContract(
            name = "Sapphire AMOLED",
            bg = NytheTokens.AmoledBackground,
            surf = NytheTokens.SapphireDarkSurface,
            surfHighest = NytheTokens.SapphireDarkSurfaceHighest,
            outline = NytheTokens.SapphireDarkOutline,
            onSurface = NytheTokens.SapphireDarkOnSurface,
            onSurfaceVariant = NytheTokens.SapphireDarkOnSurfaceVariant,
            primary = NytheTokens.SapphireDarkPrimary,
            onPrimary = NytheTokens.SapphireDarkOnPrimary,
            primaryContainer = NytheTokens.SapphireDarkPrimaryContainer,
            onPrimaryContainer = NytheTokens.SapphireDarkOnPrimaryContainer,
            segBg = NytheTokens.SapphireDarkSegBg,
            segFg = NytheTokens.SapphireDarkSegFg,
            segActiveBg = NytheTokens.SapphireDarkSegActiveBg,
            segActiveFg = NytheTokens.SapphireDarkSegActiveFg,
            atelier = NytheTokens.SapphireAmoledSurfaces,
        )
        assertPaletteContract(
            name = "Sapphire Light",
            bg = NytheTokens.SapphireLightBackground,
            surf = NytheTokens.SapphireLightSurface,
            surfHighest = NytheTokens.SapphireLightSurfaceHighest,
            outline = NytheTokens.SapphireLightOutline,
            onSurface = NytheTokens.SapphireLightOnSurface,
            onSurfaceVariant = NytheTokens.SapphireLightOnSurfaceVariant,
            primary = NytheTokens.SapphireLightPrimary,
            onPrimary = NytheTokens.SapphireLightOnPrimary,
            primaryContainer = NytheTokens.SapphireLightPrimaryContainer,
            onPrimaryContainer = NytheTokens.SapphireLightOnPrimaryContainer,
            segBg = NytheTokens.SapphireLightSegBg,
            segFg = NytheTokens.SapphireLightSegFg,
            segActiveBg = NytheTokens.SapphireLightSegActiveBg,
            segActiveFg = NytheTokens.SapphireLightSegActiveFg,
            atelier = NytheTokens.SapphireLightSurfaces,
        )

        // 3. Iznik Tile
        assertPaletteContract(
            name = "Iznik AMOLED",
            bg = NytheTokens.AmoledBackground,
            surf = NytheTokens.IznikDarkSurface,
            surfHighest = NytheTokens.IznikDarkSurfaceHighest,
            outline = NytheTokens.IznikDarkOutline,
            onSurface = NytheTokens.IznikDarkOnSurface,
            onSurfaceVariant = NytheTokens.IznikDarkOnSurfaceVariant,
            primary = NytheTokens.IznikDarkPrimary,
            onPrimary = NytheTokens.IznikDarkOnPrimary,
            primaryContainer = NytheTokens.IznikDarkPrimaryContainer,
            onPrimaryContainer = NytheTokens.IznikDarkOnPrimaryContainer,
            segBg = NytheTokens.IznikDarkSegBg,
            segFg = NytheTokens.IznikDarkSegFg,
            segActiveBg = NytheTokens.IznikDarkSegActiveBg,
            segActiveFg = NytheTokens.IznikDarkSegActiveFg,
            atelier = NytheTokens.IznikAmoledSurfaces,
        )
        assertPaletteContract(
            name = "Iznik Light",
            bg = NytheTokens.IznikLightBackground,
            surf = NytheTokens.IznikLightSurface,
            surfHighest = NytheTokens.IznikLightSurfaceHighest,
            outline = NytheTokens.IznikLightOutline,
            onSurface = NytheTokens.IznikLightOnSurface,
            onSurfaceVariant = NytheTokens.IznikLightOnSurfaceVariant,
            primary = NytheTokens.IznikLightPrimary,
            onPrimary = NytheTokens.IznikLightOnPrimary,
            primaryContainer = NytheTokens.IznikLightPrimaryContainer,
            onPrimaryContainer = NytheTokens.IznikLightOnPrimaryContainer,
            segBg = NytheTokens.IznikLightSegBg,
            segFg = NytheTokens.IznikLightSegFg,
            segActiveBg = NytheTokens.IznikLightSegActiveBg,
            segActiveFg = NytheTokens.IznikLightSegActiveFg,
            atelier = NytheTokens.IznikLightSurfaces,
        )

        // 4. Pure Mono
        assertPaletteContract(
            name = "Pure Mono AMOLED",
            bg = NytheTokens.AmoledBackground,
            surf = NytheTokens.MonoDarkSurface,
            surfHighest = NytheTokens.MonoDarkSurfaceHighest,
            outline = NytheTokens.MonoDarkOutline,
            onSurface = NytheTokens.MonoDarkOnSurface,
            onSurfaceVariant = NytheTokens.MonoDarkOnSurfaceVariant,
            primary = NytheTokens.MonoDarkPrimary,
            onPrimary = NytheTokens.MonoDarkOnPrimary,
            primaryContainer = NytheTokens.MonoDarkPrimaryContainer,
            onPrimaryContainer = NytheTokens.MonoDarkOnPrimaryContainer,
            segBg = NytheTokens.MonoDarkSegBg,
            segFg = NytheTokens.MonoDarkSegFg,
            segActiveBg = NytheTokens.MonoDarkSegActiveBg,
            segActiveFg = NytheTokens.MonoDarkSegActiveFg,
            atelier = NytheTokens.MonoAmoledSurfaces,
        )
        assertPaletteContract(
            name = "Pure Mono Light",
            bg = NytheTokens.MonoLightBackground,
            surf = NytheTokens.MonoLightSurface,
            surfHighest = NytheTokens.MonoLightSurfaceHighest,
            outline = NytheTokens.MonoLightOutline,
            onSurface = NytheTokens.MonoLightOnSurface,
            onSurfaceVariant = NytheTokens.MonoLightOnSurfaceVariant,
            primary = NytheTokens.MonoLightPrimary,
            onPrimary = NytheTokens.MonoLightOnPrimary,
            primaryContainer = NytheTokens.MonoLightPrimaryContainer,
            onPrimaryContainer = NytheTokens.MonoLightOnPrimaryContainer,
            segBg = NytheTokens.MonoLightSegBg,
            segFg = NytheTokens.MonoLightSegFg,
            segActiveBg = NytheTokens.MonoLightSegActiveBg,
            segActiveFg = NytheTokens.MonoLightSegActiveFg,
            atelier = NytheTokens.MonoLightSurfaces,
        )

        // 5. Botanical
        assertPaletteContract(
            name = "Botanical AMOLED",
            bg = NytheTokens.AmoledBackground,
            surf = NytheTokens.BotanicalDarkSurface,
            surfHighest = NytheTokens.BotanicalDarkSurfaceHighest,
            outline = NytheTokens.BotanicalDarkOutline,
            onSurface = NytheTokens.BotanicalDarkOnSurface,
            onSurfaceVariant = NytheTokens.BotanicalDarkOnSurfaceVariant,
            primary = NytheTokens.BotanicalDarkPrimary,
            onPrimary = NytheTokens.BotanicalDarkOnPrimary,
            primaryContainer = NytheTokens.BotanicalDarkPrimaryContainer,
            onPrimaryContainer = NytheTokens.BotanicalDarkOnPrimaryContainer,
            segBg = NytheTokens.BotanicalDarkSegBg,
            segFg = NytheTokens.BotanicalDarkSegFg,
            segActiveBg = NytheTokens.BotanicalDarkSegActiveBg,
            segActiveFg = NytheTokens.BotanicalDarkSegActiveFg,
            atelier = NytheTokens.BotanicalAmoledSurfaces,
        )
        assertPaletteContract(
            name = "Botanical Light",
            bg = NytheTokens.BotanicalLightBackground,
            surf = NytheTokens.BotanicalLightSurface,
            surfHighest = NytheTokens.BotanicalLightSurfaceHighest,
            outline = NytheTokens.BotanicalLightOutline,
            onSurface = NytheTokens.BotanicalLightOnSurface,
            onSurfaceVariant = NytheTokens.BotanicalLightOnSurfaceVariant,
            primary = NytheTokens.BotanicalLightPrimary,
            onPrimary = NytheTokens.BotanicalLightOnPrimary,
            primaryContainer = NytheTokens.BotanicalLightPrimaryContainer,
            onPrimaryContainer = NytheTokens.BotanicalLightOnPrimaryContainer,
            segBg = NytheTokens.BotanicalLightSegBg,
            segFg = NytheTokens.BotanicalLightSegFg,
            segActiveBg = NytheTokens.BotanicalLightSegActiveBg,
            segActiveFg = NytheTokens.BotanicalLightSegActiveFg,
            atelier = NytheTokens.BotanicalLightSurfaces,
        )
    }

    @Test
    fun semanticRolesAndDomainTintsMeetWcagAa() {
        assertWcagAa("Dark Success / Container", NytheTokens.DarkSuccess, NytheTokens.DarkSuccessContainer)
        assertWcagAa("Light Success / Container", NytheTokens.LightSuccess, NytheTokens.LightSuccessContainer)
        assertWcagAa("Dark ShieldBlocked / Container", NytheTokens.DarkShieldBlocked, NytheTokens.DarkShieldBlockedContainer)
        assertWcagAa("Light ShieldBlocked / Container", NytheTokens.LightShieldBlocked, NytheTokens.LightShieldBlockedContainer)
        assertWcagAa("Dark Sent / Container", NytheTokens.DarkSent, NytheTokens.DarkSentContainer)
        assertWcagAa("Light Sent / Container", NytheTokens.LightSent, NytheTokens.LightSentContainer)
        assertWcagAa("Dark Replied / Container", NytheTokens.DarkReplied, NytheTokens.DarkRepliedContainer)
        assertWcagAa("Light Replied / Container", NytheTokens.LightReplied, NytheTokens.LightRepliedContainer)
        assertWcagAa("Dark Error / Container", NytheTokens.DarkError, NytheTokens.DarkErrorContainer)
        assertWcagAa("Dark ErrorFilled / OnErrorFilled", NytheTokens.DarkOnErrorFilled, NytheTokens.DarkErrorFilled)
        assertWcagAa("Light Error / Container", NytheTokens.LightError, NytheTokens.LightErrorContainer)
        assertWcagAa("Light ErrorFilled / White", Color.White, NytheTokens.LightErrorFilled)
        assertWcagAa("Iznik Dark Error / Container", NytheTokens.IznikDarkError, NytheTokens.IznikDarkErrorContainer)
        assertWcagAa("Iznik Light Error / Container", NytheTokens.IznikLightError, NytheTokens.IznikLightErrorContainer)

        val darkCard = NytheTokens.ObsidianGraphiteSurfaces.cardBg
        val lightCard = NytheTokens.ObsidianLightSurfaces.cardBg
        NytheTokens.BuiltInDomainTintsDark.forEach { (domain, color) ->
            assertWcagAa("Dark domain @$domain", color, darkCard)
        }
        NytheTokens.BuiltInDomainTintsLight.forEach { (domain, color) ->
            assertWcagAa("Light domain @$domain", color, lightCard)
        }
        NytheTokens.CustomDomainTintsDark.forEachIndexed { idx, color ->
            assertWcagAa("Dark custom domain #$idx", color, darkCard)
        }
        NytheTokens.CustomDomainTintsLight.forEachIndexed { idx, color ->
            assertWcagAa("Light custom domain #$idx", color, lightCard)
        }
    }
}
