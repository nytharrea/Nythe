package dev.nythe.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Flat, single-layer Atelier surface tokens (zero bevels, zero heavy gradients).
 * Every foreground/background pair is verified >= 4.5:1 WCAG AA by NytheContrastTest.
 */
@Immutable
data class NytheAtelierSurfaceTokens(
    val sheetBg: Color,
    val cardBg: Color,
    val cardBgPressed: Color,
    val cardWell: Color,
    val cardBorder: Color,
    val cardTopRim: Color,
    val dockBg: Color,
    val dockBorder: Color,
)

/**
 * Single source of truth for Nythe Atelier color, surface, domain tint, and shape tokens.
 * Supports 4 Theme Modes (AMOLED, Dark, Light, System) and 6 curated palettes
 * (Obsidian, Sapphire, Iznik Tile, Pure Mono, Botanical, Material You).
 */
object NytheTokens {
    // Shared AMOLED & Graphite Dark backgrounds
    val AmoledBackground = Color(0xFF000000)
    val GraphiteDarkBackground = Color(0xFF0E1015)

    // Legacy alias kept for tests & widgets referencing DarkBackground
    val DarkBackground = AmoledBackground

    // -------------------------------------------------------------------------
    // Palette 1 (Default): Obsidian (Pure AMOLED / Graphite Dark / Paper Light)
    // -------------------------------------------------------------------------
    val ObsidianDarkSurfaceLow = Color(0xFF0B0C0F)
    val ObsidianDarkSurface = Color(0xFF121418)
    val ObsidianDarkSurfaceHigh = Color(0xFF1B1E25)
    val ObsidianDarkSurfaceHighest = Color(0xFF262A33)
    val ObsidianDarkOutline = Color(0xFF8E939E)
    val ObsidianDarkOutlineVariant = Color(0xFF2B2F39)
    val ObsidianDarkPrimary = Color(0xFF60A5FA)
    val ObsidianDarkOnPrimary = Color(0xFF04152D)
    val ObsidianDarkPrimaryContainer = Color(0xFF0E336B)
    val ObsidianDarkOnPrimaryContainer = Color(0xFFD6E6FF)
    val ObsidianDarkSecondaryContainer = Color(0xFF182030)
    val ObsidianDarkOnSecondaryContainer = Color(0xFFD6E6FF)
    val ObsidianDarkOnSurface = Color(0xFFF2F4F7)
    val ObsidianDarkOnSurfaceVariant = Color(0xFF9BA1AC)
    val ObsidianDarkSegBg = Color(0xFF191C22)
    val ObsidianDarkSegFg = Color(0xFFE3E7EE)
    val ObsidianDarkSegActiveBg = Color(0xFFE8EDF5)
    val ObsidianDarkSegActiveFg = Color(0xFF0B0E14)
    val ObsidianDarkToolbarBg = Color(0xF50B0C0F)

    val ObsidianAmoledSurfaces = NytheAtelierSurfaceTokens(
        sheetBg = Color(0xFF000000),
        cardBg = Color(0xFF0B0C0F),
        cardBgPressed = Color(0xFF14161C),
        cardWell = Color(0xFF050608),
        cardBorder = Color(0x18FFFFFF),
        cardTopRim = Color(0x22FFFFFF),
        dockBg = Color(0xF50B0C0F),
        dockBorder = Color(0x1EFFFFFF),
    )

    val ObsidianGraphiteSurfaces = NytheAtelierSurfaceTokens(
        sheetBg = Color(0xFF111319),
        cardBg = Color(0xFF161922),
        cardBgPressed = Color(0xFF1E222E),
        cardWell = Color(0xFF0D0F14),
        cardBorder = Color(0x1AFFFFFF),
        cardTopRim = Color(0x24FFFFFF),
        dockBg = Color(0xF5141720),
        dockBorder = Color(0x20FFFFFF),
    )

    val ObsidianLightBackground = Color(0xFFF4F3EE)
    val ObsidianLightSurfaceLow = Color(0xFFFFFFFF)
    val ObsidianLightSurface = Color(0xFFFFFFFF)
    val ObsidianLightSurfaceHigh = Color(0xFFECECE6)
    val ObsidianLightSurfaceHighest = Color(0xFFE0E0D8)
    val ObsidianLightOutline = Color(0xFF6B717E)
    val ObsidianLightOutlineVariant = Color(0xFFCFD3DC)
    val ObsidianLightPrimary = Color(0xFF1A56B0)
    val ObsidianLightOnPrimary = Color(0xFFFFFFFF)
    val ObsidianLightPrimaryContainer = Color(0xFFD8E6FC)
    val ObsidianLightOnPrimaryContainer = Color(0xFF0B2C5E)
    val ObsidianLightSecondaryContainer = Color(0xFFE5ECF6)
    val ObsidianLightOnSecondaryContainer = Color(0xFF172F4E)
    val ObsidianLightOnSurface = Color(0xFF11141A)
    val ObsidianLightOnSurfaceVariant = Color(0xFF505766)
    val ObsidianLightSegBg = Color(0xFFE8E9EE)
    val ObsidianLightSegFg = Color(0xFF252D3C)
    val ObsidianLightSegActiveBg = Color(0xFF131720)
    val ObsidianLightSegActiveFg = Color(0xFFFFFFFF)
    val ObsidianLightToolbarBg = Color(0xF7FFFFFF)

    val ObsidianLightSurfaces = NytheAtelierSurfaceTokens(
        sheetBg = Color(0xFFF4F3EE),
        cardBg = Color(0xFFFFFFFF),
        cardBgPressed = Color(0xFFF1F3F7),
        cardWell = Color(0xFFF2F3F6),
        cardBorder = Color(0x170F172A),
        cardTopRim = Color(0xF5FFFFFF),
        dockBg = Color(0xF7FFFFFF),
        dockBorder = Color(0x1B0F172A),
    )

    // -------------------------------------------------------------------------
    // Palette 2: Sapphire (Crisp Sky-Cobalt Accent)
    // -------------------------------------------------------------------------
    val SapphireDarkSurfaceLow = Color(0xFF090C11)
    val SapphireDarkSurface = Color(0xFF10141C)
    val SapphireDarkSurfaceHigh = Color(0xFF19202D)
    val SapphireDarkSurfaceHighest = Color(0xFF252E3F)
    val SapphireDarkOutline = Color(0xFF8B98AE)
    val SapphireDarkOutlineVariant = Color(0xFF283244)
    val SapphireDarkPrimary = Color(0xFF60A5FA)
    val SapphireDarkOnPrimary = Color(0xFF04152D)
    val SapphireDarkPrimaryContainer = Color(0xFF102A54)
    val SapphireDarkOnPrimaryContainer = Color(0xFFDBEAFE)
    val SapphireDarkSecondaryContainer = Color(0xFF162236)
    val SapphireDarkOnSecondaryContainer = Color(0xFFDBEAFE)
    val SapphireDarkOnSurface = Color(0xFFF8FAFC)
    val SapphireDarkOnSurfaceVariant = Color(0xFF94A3B8)
    val SapphireDarkSegBg = Color(0xFF181E29)
    val SapphireDarkSegFg = Color(0xFFCBD5E1)
    val SapphireDarkSegActiveBg = Color(0xFFDBE4F0)
    val SapphireDarkSegActiveFg = Color(0xFF070B12)
    val SapphireDarkToolbarBg = Color(0xF50B0E14)

    val SapphireAmoledSurfaces = NytheAtelierSurfaceTokens(
        sheetBg = Color(0xFF000000),
        cardBg = Color(0xFF0A0D13),
        cardBgPressed = Color(0xFF131924),
        cardWell = Color(0xFF04060A),
        cardBorder = Color(0x1AE2E8F0),
        cardTopRim = Color(0x2493C5FD),
        dockBg = Color(0xF50A0D13),
        dockBorder = Color(0x2093C5FD),
    )

    val SapphireGraphiteSurfaces = NytheAtelierSurfaceTokens(
        sheetBg = Color(0xFF0F131B),
        cardBg = Color(0xFF141A24),
        cardBgPressed = Color(0xFF1C2432),
        cardWell = Color(0xFF0B0F16),
        cardBorder = Color(0x1CE2E8F0),
        cardTopRim = Color(0x2893C5FD),
        dockBg = Color(0xF5121722),
        dockBorder = Color(0x2293C5FD),
    )

    val SapphireLightBackground = Color(0xFFF3F6FA)
    val SapphireLightSurface = Color(0xFFFFFFFF)
    val SapphireLightSurfaceHigh = Color(0xFFE7EEF6)
    val SapphireLightSurfaceHighest = Color(0xFFD7E2EE)
    val SapphireLightOutline = Color(0xFF64748B)
    val SapphireLightOutlineVariant = Color(0xFFCBD5E1)
    val SapphireLightPrimary = Color(0xFF0369A1)
    val SapphireLightOnPrimary = Color(0xFFFFFFFF)
    val SapphireLightPrimaryContainer = Color(0xFFD8F0FF)
    val SapphireLightOnPrimaryContainer = Color(0xFF063552)
    val SapphireLightSecondaryContainer = Color(0xFFE2EEF9)
    val SapphireLightOnSecondaryContainer = Color(0xFF0E3454)
    val SapphireLightOnSurface = Color(0xFF0F172A)
    val SapphireLightOnSurfaceVariant = Color(0xFF475569)
    val SapphireLightSegBg = Color(0xFFE2E8F0)
    val SapphireLightSegFg = Color(0xFF1E293B)
    val SapphireLightSegActiveBg = Color(0xFF0F172A)
    val SapphireLightSegActiveFg = Color(0xFFF8FAFC)
    val SapphireLightToolbarBg = Color(0xF7FFFFFF)

    val SapphireLightSurfaces = NytheAtelierSurfaceTokens(
        sheetBg = Color(0xFFF3F6FA),
        cardBg = Color(0xFFFFFFFF),
        cardBgPressed = Color(0xFFF0F5FB),
        cardWell = Color(0xFFEEF3F9),
        cardBorder = Color(0x180F172A),
        cardTopRim = Color(0xF5FFFFFF),
        dockBg = Color(0xF7FFFFFF),
        dockBorder = Color(0x1C0F172A),
    )

    // -------------------------------------------------------------------------
    // Palette 3: Iznik Tile (Firuze Turquoise · Cobalt · Quartz)
    // -------------------------------------------------------------------------
    val IznikDarkSurfaceLow = Color(0xFF070D14)
    val IznikDarkSurface = Color(0xFF0C151F)
    val IznikDarkSurfaceHigh = Color(0xFF142130)
    val IznikDarkSurfaceHighest = Color(0xFF1E2F42)
    val IznikDarkOutline = Color(0xFF7D95AA)
    val IznikDarkOutlineVariant = Color(0xFF24374C)
    val IznikDarkPrimary = Color(0xFF26BADB)
    val IznikDarkOnPrimary = Color(0xFF002630)
    val IznikDarkPrimaryContainer = Color(0xFF1B3F8B)
    val IznikDarkOnPrimaryContainer = Color(0xFFE3F6FB)
    val IznikDarkSecondaryContainer = Color(0xFF132642)
    val IznikDarkOnSecondaryContainer = Color(0xFFD4F5FC)
    val IznikDarkOnSurface = Color(0xFFF4F1EA)
    val IznikDarkOnSurfaceVariant = Color(0xFF94A9BB)
    val IznikDarkSegBg = Color(0xFF152232)
    val IznikDarkSegFg = Color(0xFFDAEAF4)
    val IznikDarkSegActiveBg = Color(0xFF5CD0E8)
    val IznikDarkSegActiveFg = Color(0xFF02242E)
    val IznikDarkToolbarBg = Color(0xF5081018)
    val IznikDarkSuccess = Color(0xFF44BD7E)
    val IznikDarkSuccessContainer = Color(0xFF0E3522)
    val IznikDarkError = Color(0xFFFF5E57)
    val IznikDarkErrorContainer = Color(0xFF330E0E)
    val IznikDarkSent = Color(0xFF82A8F5)
    val IznikDarkSentContainer = Color(0xFF152B5C)

    val IznikAmoledSurfaces = NytheAtelierSurfaceTokens(
        sheetBg = Color(0xFF000000),
        cardBg = Color(0xFF09111A),
        cardBgPressed = Color(0xFF111D2B),
        cardWell = Color(0xFF04080D),
        cardBorder = Color(0x1CF4F1EA),
        cardTopRim = Color(0x2B8CE0F2),
        dockBg = Color(0xF5081018),
        dockBorder = Color(0x246EE0F5),
    )

    val IznikGraphiteSurfaces = NytheAtelierSurfaceTokens(
        sheetBg = Color(0xFF0C1520),
        cardBg = Color(0xFF121E2D),
        cardBgPressed = Color(0xFF1A2A3D),
        cardWell = Color(0xFF09111A),
        cardBorder = Color(0x1EF4F1EA),
        cardTopRim = Color(0x308CE0F2),
        dockBg = Color(0xF50F1A27),
        dockBorder = Color(0x286EE0F5),
    )

    val IznikLightBackground = Color(0xFFF4F1EA)
    val IznikLightSurface = Color(0xFFFCFBF8)
    val IznikLightSurfaceHigh = Color(0xFFEAE6DC)
    val IznikLightSurfaceHighest = Color(0xFFDFDACE)
    val IznikLightOutline = Color(0xFF636E7A)
    val IznikLightOutlineVariant = Color(0xFFCBC4B5)
    val IznikLightPrimary = Color(0xFF006D87)
    val IznikLightOnPrimary = Color(0xFFF4F1EA)
    val IznikLightPrimaryContainer = Color(0xFFD4F0F7)
    val IznikLightOnPrimaryContainer = Color(0xFF004454)
    val IznikLightSecondaryContainer = Color(0xFFE3E9F5)
    val IznikLightOnSecondaryContainer = Color(0xFF112A5C)
    val IznikLightOnSurface = Color(0xFF11223D)
    val IznikLightOnSurfaceVariant = Color(0xFF47596F)
    val IznikLightSegBg = Color(0xFFEAE6DC)
    val IznikLightSegFg = Color(0xFF21344E)
    val IznikLightSegActiveBg = Color(0xFF1B3F8B)
    val IznikLightSegActiveFg = Color(0xFFF4F1EA)
    val IznikLightToolbarBg = Color(0xF7FCFBF8)
    val IznikLightSuccess = Color(0xFF1E7145)
    val IznikLightSuccessContainer = Color(0xFFD5EFE0)
    val IznikLightError = Color(0xFFC22525)
    val IznikLightErrorContainer = Color(0xFFFFECEB)
    val IznikLightSent = Color(0xFF1B3F8B)
    val IznikLightSentContainer = Color(0xFFDDE6F7)

    val IznikLightSurfaces = NytheAtelierSurfaceTokens(
        sheetBg = Color(0xFFF4F1EA),
        cardBg = Color(0xFFFCFBF8),
        cardBgPressed = Color(0xFFF2EEE5),
        cardWell = Color(0xFFF0ECE2),
        cardBorder = Color(0x1C1B3F8B),
        cardTopRim = Color(0xF5FFFFFF),
        dockBg = Color(0xF7FCFBF8),
        dockBorder = Color(0x201B3F8B),
    )

    // -------------------------------------------------------------------------
    // Palette 4: Pure Mono (Achromatic Graphite & Paper)
    // -------------------------------------------------------------------------
    val MonoDarkSurfaceLow = Color(0xFF0A0A0B)
    val MonoDarkSurface = Color(0xFF121214)
    val MonoDarkSurfaceHigh = Color(0xFF1C1C20)
    val MonoDarkSurfaceHighest = Color(0xFF28282E)
    val MonoDarkOutline = Color(0xFF909098)
    val MonoDarkOutlineVariant = Color(0xFF2C2C33)
    val MonoDarkPrimary = Color(0xFFE4E6EB)
    val MonoDarkOnPrimary = Color(0xFF111214)
    val MonoDarkPrimaryContainer = Color(0xFF26272B)
    val MonoDarkOnPrimaryContainer = Color(0xFFF5F5F7)
    val MonoDarkSecondaryContainer = Color(0xFF1E1E22)
    val MonoDarkOnSecondaryContainer = Color(0xFFEAEAEE)
    val MonoDarkOnSurface = Color(0xFFF5F5F7)
    val MonoDarkOnSurfaceVariant = Color(0xFF9898A0)
    val MonoDarkSegBg = Color(0xFF1B1B1F)
    val MonoDarkSegFg = Color(0xFFDCDCE2)
    val MonoDarkSegActiveBg = Color(0xFFF2F2F5)
    val MonoDarkSegActiveFg = Color(0xFF0A0A0C)
    val MonoDarkToolbarBg = Color(0xF50C0C0E)

    val MonoAmoledSurfaces = NytheAtelierSurfaceTokens(
        sheetBg = Color(0xFF000000),
        cardBg = Color(0xFF0B0B0D),
        cardBgPressed = Color(0xFF151518),
        cardWell = Color(0xFF050506),
        cardBorder = Color(0x1AFFFFFF),
        cardTopRim = Color(0x24FFFFFF),
        dockBg = Color(0xF50B0B0D),
        dockBorder = Color(0x20FFFFFF),
    )

    val MonoGraphiteSurfaces = NytheAtelierSurfaceTokens(
        sheetBg = Color(0xFF111114),
        cardBg = Color(0xFF17171B),
        cardBgPressed = Color(0xFF202026),
        cardWell = Color(0xFF0D0D10),
        cardBorder = Color(0x1CFFFFFF),
        cardTopRim = Color(0x26FFFFFF),
        dockBg = Color(0xF5141418),
        dockBorder = Color(0x22FFFFFF),
    )

    val MonoLightBackground = Color(0xFFF6F6F7)
    val MonoLightSurface = Color(0xFFFFFFFF)
    val MonoLightSurfaceHigh = Color(0xFFEBEBEF)
    val MonoLightSurfaceHighest = Color(0xFFE1E1E5)
    val MonoLightOutline = Color(0xFF6E6E77)
    val MonoLightOutlineVariant = Color(0xFFD1D1D8)
    val MonoLightPrimary = Color(0xFF242428)
    val MonoLightOnPrimary = Color(0xFFFFFFFF)
    val MonoLightPrimaryContainer = Color(0xFFE5E5EA)
    val MonoLightOnPrimaryContainer = Color(0xFF111113)
    val MonoLightSecondaryContainer = Color(0xFFECECF0)
    val MonoLightOnSecondaryContainer = Color(0xFF1C1C1F)
    val MonoLightOnSurface = Color(0xFF111113)
    val MonoLightOnSurfaceVariant = Color(0xFF52525B)
    val MonoLightSegBg = Color(0xFFEAEAEE)
    val MonoLightSegFg = Color(0xFF27272A)
    val MonoLightSegActiveBg = Color(0xFF141417)
    val MonoLightSegActiveFg = Color(0xFFFFFFFF)
    val MonoLightToolbarBg = Color(0xF7FFFFFF)

    val MonoLightSurfaces = NytheAtelierSurfaceTokens(
        sheetBg = Color(0xFFF6F6F7),
        cardBg = Color(0xFFFFFFFF),
        cardBgPressed = Color(0xFFF2F2F5),
        cardWell = Color(0xFFF0F0F3),
        cardBorder = Color(0x18111113),
        cardTopRim = Color(0xF5FFFFFF),
        dockBg = Color(0xF7FFFFFF),
        dockBorder = Color(0x1C111113),
    )

    // -------------------------------------------------------------------------
    // Palette 5: Botanical (Sage & Deep Forest)
    // -------------------------------------------------------------------------
    val BotanicalDarkSurfaceLow = Color(0xFF0A0E0C)
    val BotanicalDarkSurface = Color(0xFF101613)
    val BotanicalDarkSurfaceHigh = Color(0xFF19221D)
    val BotanicalDarkSurfaceHighest = Color(0xFF243029)
    val BotanicalDarkOutline = Color(0xFF8A9790)
    val BotanicalDarkOutlineVariant = Color(0xFF2B3831)
    val BotanicalDarkPrimary = Color(0xFF4ADE80)
    val BotanicalDarkOnPrimary = Color(0xFF052E16)
    val BotanicalDarkPrimaryContainer = Color(0xFF1B3626)
    val BotanicalDarkOnPrimaryContainer = Color(0xFFD6F0DF)
    val BotanicalDarkSecondaryContainer = Color(0xFF182920)
    val BotanicalDarkOnSecondaryContainer = Color(0xFFD0EADB)
    val BotanicalDarkOnSurface = Color(0xFFF2F7F4)
    val BotanicalDarkOnSurfaceVariant = Color(0xFF94A39B)
    val BotanicalDarkSegBg = Color(0xFF1B231F)
    val BotanicalDarkSegFg = Color(0xFFDDECE3)
    val BotanicalDarkSegActiveBg = Color(0xFFD0EEDB)
    val BotanicalDarkSegActiveFg = Color(0xFF0B2516)
    val BotanicalDarkToolbarBg = Color(0xF50B100D)

    val BotanicalAmoledSurfaces = NytheAtelierSurfaceTokens(
        sheetBg = Color(0xFF000000),
        cardBg = Color(0xFF0A0F0C),
        cardBgPressed = Color(0xFF121B16),
        cardWell = Color(0xFF050806),
        cardBorder = Color(0x1ADCFCE7),
        cardTopRim = Color(0x24D0EEDB),
        dockBg = Color(0xF50A0F0C),
        dockBorder = Color(0x20D0EEDB),
    )

    val BotanicalGraphiteSurfaces = NytheAtelierSurfaceTokens(
        sheetBg = Color(0xFF0F1512),
        cardBg = Color(0xFF141D18),
        cardBgPressed = Color(0xFF1D2822),
        cardWell = Color(0xFF0B110E),
        cardBorder = Color(0x1CDCFCE7),
        cardTopRim = Color(0x28D0EEDB),
        dockBg = Color(0xF5121915),
        dockBorder = Color(0x22D0EEDB),
    )

    val BotanicalLightBackground = Color(0xFFF3F7F4)
    val BotanicalLightSurface = Color(0xFFFAFCFB)
    val BotanicalLightSurfaceHigh = Color(0xFFE6EFE9)
    val BotanicalLightSurfaceHighest = Color(0xFFDAE6DE)
    val BotanicalLightOutline = Color(0xFF63736A)
    val BotanicalLightOutlineVariant = Color(0xFFC2D4C9)
    val BotanicalLightPrimary = Color(0xFF20633D)
    val BotanicalLightOnPrimary = Color(0xFFFFFFFF)
    val BotanicalLightPrimaryContainer = Color(0xFFD2F0DD)
    val BotanicalLightOnPrimaryContainer = Color(0xFF0B331C)
    val BotanicalLightSecondaryContainer = Color(0xFFE1EFE6)
    val BotanicalLightOnSecondaryContainer = Color(0xFF173B26)
    val BotanicalLightOnSurface = Color(0xFF112018)
    val BotanicalLightOnSurfaceVariant = Color(0xFF45594E)
    val BotanicalLightSegBg = Color(0xFFE3ECE6)
    val BotanicalLightSegFg = Color(0xFF1F3629)
    val BotanicalLightSegActiveBg = Color(0xFF132D1E)
    val BotanicalLightSegActiveFg = Color(0xFFF3FBF6)
    val BotanicalLightToolbarBg = Color(0xF7FAFCFB)

    val BotanicalLightSurfaces = NytheAtelierSurfaceTokens(
        sheetBg = Color(0xFFF3F7F4),
        cardBg = Color(0xFFFAFCFB),
        cardBgPressed = Color(0xFFEDF5F0),
        cardWell = Color(0xFFECF3EE),
        cardBorder = Color(0x18112018),
        cardTopRim = Color(0xF5FFFFFF),
        dockBg = Color(0xF7FAFCFB),
        dockBorder = Color(0x1C112018),
    )

    // -------------------------------------------------------------------------
    // Semantic Roles (Shield Blocked != Destructive Error)
    // -------------------------------------------------------------------------
    val DarkShieldBlocked = Color(0xFFFBBF24)
    val DarkShieldBlockedContainer = Color(0xFF2E1D04)
    val LightShieldBlocked = Color(0xFFB45309)
    val LightShieldBlockedContainer = Color(0xFFFEF3C7)

    val DarkSuccess = Color(0xFF34D399)
    val DarkSuccessContainer = Color(0xFF083320)
    val LightSuccess = Color(0xFF047857)
    val LightSuccessContainer = Color(0xFFD1FAE5)

    val DarkSent = Color(0xFF38BDF8)
    val DarkSentContainer = Color(0xFF08283B)
    val LightSent = Color(0xFF0369A1)
    val LightSentContainer = Color(0xFFE0F2FE)

    val DarkReplied = Color(0xFFB48CFF)
    val DarkRepliedContainer = Color(0xFF221445)
    val LightReplied = Color(0xFF7C3AED)
    val LightRepliedContainer = Color(0xFFEDE9FE)

    val DarkWarning = Color(0xFFFBBF24)
    val DarkWarningContainer = Color(0xFF3A2504)
    val LightWarning = Color(0xFF92400E)
    val LightWarningContainer = Color(0xFFFEF3C7)

    val DarkError = Color(0xFFFF5266)
    val DarkErrorContainer = Color(0xFF310B14)
    val DarkErrorFilled = Color(0xFFDC2626)
    val DarkOnErrorFilled = Color(0xFFFFFFFF)
    val LightError = Color(0xFFC81E32)
    val LightErrorContainer = Color(0xFFFFECEF)
    val LightErrorFilled = Color(0xFFDC2626)

    // -------------------------------------------------------------------------
    // Always-Colored @domain Tints (WCAG AA >= 4.5:1 on both AMOLED/Graphite & Light)
    // -------------------------------------------------------------------------
    val BuiltInDomainTintsDark: Map<String, Color> = mapOf(
        "mailx.net" to Color(0xFF60A5FA),
        "zeropost.net" to Color(0xFF22D3EE),
        "zero.mailx.net" to Color(0xFF22D3EE),
        "mailshift.net" to Color(0xFF34D399),
        "layermail.net" to Color(0xFFA78BFA),
        "ambox.net" to Color(0xFFFBBF24),
        "spotsend.com" to Color(0xFF38BDF8),
    )

    val BuiltInDomainTintsLight: Map<String, Color> = mapOf(
        "mailx.net" to Color(0xFF1D4ED8),
        "zeropost.net" to Color(0xFF0E7490),
        "zero.mailx.net" to Color(0xFF0E7490),
        "mailshift.net" to Color(0xFF047857),
        "layermail.net" to Color(0xFF5B21B6),
        "ambox.net" to Color(0xFFB45309),
        "spotsend.com" to Color(0xFF0369A1),
    )

    val CustomDomainTintsDark: List<Color> = listOf(
        Color(0xFFB084FC),
        Color(0xFFFF668A),
        Color(0xFF34D399),
        Color(0xFFFBBF24),
        Color(0xFF38BDF8),
        Color(0xFF2DD4BF),
    )

    val CustomDomainTintsLight: List<Color> = listOf(
        Color(0xFF6D28D9),
        Color(0xFFBE123C),
        Color(0xFF047857),
        Color(0xFFB45309),
        Color(0xFF0369A1),
        Color(0xFF0F766E),
    )

    fun domainTint(domain: String, darkTheme: Boolean): Color {
        val clean = domain.trim().removePrefix("@").lowercase()
        val builtIn = if (darkTheme) BuiltInDomainTintsDark[clean] else BuiltInDomainTintsLight[clean]
        if (builtIn != null) return builtIn
        var h = 0u
        for (ch in clean) {
            h = (h * 31u) + ch.code.toUInt()
        }
        val list = if (darkTheme) CustomDomainTintsDark else CustomDomainTintsLight
        return list[(h % list.size.toUInt()).toInt()]
    }

    // -------------------------------------------------------------------------
    // Local On-Device Alias Label Colors (1..8, 0 = none; single-row 8-dot selector)
    // -------------------------------------------------------------------------
    val LocalLabelNames: List<String> = listOf(
        "None",
        "Sky",
        "Mint",
        "Amber",
        "Rose",
        "Violet",
        "Teal",
        "Coral",
        "Slate",
    )

    val LocalLabelColorsDark: List<Color> = listOf(
        Color(0xFF7CB4FA), // 1: Sky
        Color(0xFF4ADE80), // 2: Mint
        Color(0xFFFBBF24), // 3: Amber
        Color(0xFFFB7B8E), // 4: Rose
        Color(0xFFB39BFA), // 5: Violet
        Color(0xFF45D9D9), // 6: Teal
        Color(0xFFFB9B4A), // 7: Coral
        Color(0xFFA0AEC0), // 8: Slate
    )

    val LocalLabelColorsLight: List<Color> = listOf(
        Color(0xFF1D4ED8), // 1: Sky
        Color(0xFF047857), // 2: Mint
        Color(0xFFA14906), // 3: Amber
        Color(0xFFBE123C), // 4: Rose
        Color(0xFF6D28D9), // 5: Violet
        Color(0xFF0F766E), // 6: Teal
        Color(0xFFC2410C), // 7: Coral
        Color(0xFF475569), // 8: Slate
    )

    fun localLabelColor(colorIndex: Int, darkTheme: Boolean): Color? {
        val list = if (darkTheme) LocalLabelColorsDark else LocalLabelColorsLight
        return list.getOrNull(colorIndex - 1)
    }

    // Radii & spacing
    val CardRadius = 22.dp
    val CompactCardRadius = 18.dp
    val HeroCardRadius = 26.dp
    val SegmentedOuterRadius = 26.dp
    val SegmentedInnerRadius = 10.dp
    val SegmentedPressedRadius = 16.dp
    val SegmentedGap = 3.dp
    val SheetRadius = 28.dp
    val CapsuleRadius = 28.dp
    val ScreenHorizontalPadding = 16.dp
    val CardGapSpacious = 10.dp
    val CardGapCompact = 6.dp
}
