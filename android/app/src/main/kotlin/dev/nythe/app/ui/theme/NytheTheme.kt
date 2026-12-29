package dev.nythe.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.expressiveLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import dev.nythe.ffi.FfiThemeMode
import dev.nythe.ffi.FfiThemePalette

@Immutable
data class NytheSemanticColors(
    val isDark: Boolean,
    val isAmoled: Boolean,
    val success: Color,
    val successContainer: Color,
    val shieldBlocked: Color,
    val shieldBlockedContainer: Color,
    val sent: Color,
    val sentContainer: Color,
    val replied: Color,
    val repliedContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val errorFilled: Color,
    val onErrorFilled: Color,
    val hairlineBorder: Color,
    val segBg: Color,
    val segFg: Color,
    val segActiveBg: Color,
    val segActiveFg: Color,
    val toolbarBg: Color,
    val atelier: NytheAtelierSurfaceTokens,
)

private val DefaultDarkSemanticColors = NytheSemanticColors(
    isDark = true,
    isAmoled = true,
    success = NytheTokens.DarkSuccess,
    successContainer = NytheTokens.DarkSuccessContainer,
    shieldBlocked = NytheTokens.DarkShieldBlocked,
    shieldBlockedContainer = NytheTokens.DarkShieldBlockedContainer,
    sent = NytheTokens.DarkSent,
    sentContainer = NytheTokens.DarkSentContainer,
    replied = NytheTokens.DarkReplied,
    repliedContainer = NytheTokens.DarkRepliedContainer,
    warning = NytheTokens.DarkWarning,
    warningContainer = NytheTokens.DarkWarningContainer,
    errorFilled = NytheTokens.DarkErrorFilled,
    onErrorFilled = NytheTokens.DarkOnErrorFilled,
    hairlineBorder = Color(0x18FFFFFF),
    segBg = NytheTokens.ObsidianDarkSegBg,
    segFg = NytheTokens.ObsidianDarkSegFg,
    segActiveBg = NytheTokens.ObsidianDarkSegActiveBg,
    segActiveFg = NytheTokens.ObsidianDarkSegActiveFg,
    toolbarBg = NytheTokens.ObsidianDarkToolbarBg,
    atelier = NytheTokens.ObsidianAmoledSurfaces,
)

private val DefaultLightSemanticColors = NytheSemanticColors(
    isDark = false,
    isAmoled = false,
    success = NytheTokens.LightSuccess,
    successContainer = NytheTokens.LightSuccessContainer,
    shieldBlocked = NytheTokens.LightShieldBlocked,
    shieldBlockedContainer = NytheTokens.LightShieldBlockedContainer,
    sent = NytheTokens.LightSent,
    sentContainer = NytheTokens.LightSentContainer,
    replied = NytheTokens.LightReplied,
    repliedContainer = NytheTokens.LightRepliedContainer,
    warning = NytheTokens.LightWarning,
    warningContainer = NytheTokens.LightWarningContainer,
    errorFilled = NytheTokens.LightErrorFilled,
    onErrorFilled = Color.White,
    hairlineBorder = Color(0x160F172A),
    segBg = NytheTokens.ObsidianLightSegBg,
    segFg = NytheTokens.ObsidianLightSegFg,
    segActiveBg = NytheTokens.ObsidianLightSegActiveBg,
    segActiveFg = NytheTokens.ObsidianLightSegActiveFg,
    toolbarBg = NytheTokens.ObsidianLightToolbarBg,
    atelier = NytheTokens.ObsidianLightSurfaces,
)

val LocalNytheSemanticColors = staticCompositionLocalOf { DefaultDarkSemanticColors }
val LocalNytheReducedMotion = staticCompositionLocalOf { false }

data class ResolvedThemeMode(
    val isDark: Boolean,
    val isAmoled: Boolean,
)

fun resolveThemeMode(mode: FfiThemeMode, systemDark: Boolean): ResolvedThemeMode = when (mode) {
    FfiThemeMode.AMOLED -> ResolvedThemeMode(isDark = true, isAmoled = true)
    FfiThemeMode.DARK -> ResolvedThemeMode(isDark = true, isAmoled = false)
    FfiThemeMode.LIGHT -> ResolvedThemeMode(isDark = false, isAmoled = false)
    FfiThemeMode.SYSTEM -> ResolvedThemeMode(isDark = systemDark, isAmoled = systemDark)
}

/**
 * Formats any email address so its `@domain` segment is ALWAYS rendered in a high-contrast
 * deterministic domain tint (never plain monochrome white/gray), honoring Nythe's mandatory
 * visual identity rule across all 6 alias card shapes, detail screens, sheets, and toasts.
 */
fun buildColoredEmailString(
    email: String,
    darkTheme: Boolean,
    localColor: Color,
    localWeight: FontWeight = FontWeight.Medium,
    domainWeight: FontWeight = FontWeight.SemiBold,
    explicitDomainColor: Color? = null,
): AnnotatedString = buildAnnotatedString {
    val atIdx = email.indexOf('@')
    if (atIdx < 0 || atIdx >= email.lastIndex) {
        withStyle(SpanStyle(color = localColor, fontWeight = localWeight)) {
            append(email)
        }
        return@buildAnnotatedString
    }
    val local = email.substring(0, atIdx)
    val domain = email.substring(atIdx + 1)
    val domainColor = explicitDomainColor ?: NytheTokens.domainTint(domain, darkTheme)
    withStyle(SpanStyle(color = localColor, fontWeight = localWeight)) {
        append(local)
    }
    withStyle(SpanStyle(color = domainColor, fontWeight = domainWeight)) {
        append("@")
        append(domain)
    }
}

private fun obsidianDarkScheme(amoled: Boolean): ColorScheme {
    val bg = if (amoled) NytheTokens.AmoledBackground else NytheTokens.GraphiteDarkBackground
    val surf = if (amoled) NytheTokens.ObsidianAmoledSurfaces else NytheTokens.ObsidianGraphiteSurfaces
    return darkColorScheme(
        primary = NytheTokens.ObsidianDarkPrimary,
        onPrimary = NytheTokens.ObsidianDarkOnPrimary,
        primaryContainer = NytheTokens.ObsidianDarkPrimaryContainer,
        onPrimaryContainer = NytheTokens.ObsidianDarkOnPrimaryContainer,
        secondary = NytheTokens.ObsidianDarkPrimary,
        onSecondary = NytheTokens.ObsidianDarkOnPrimary,
        secondaryContainer = NytheTokens.ObsidianDarkSecondaryContainer,
        onSecondaryContainer = NytheTokens.ObsidianDarkOnSecondaryContainer,
        tertiary = NytheTokens.DarkSent,
        onTertiary = Color(0xFF042230),
        tertiaryContainer = NytheTokens.DarkSentContainer,
        onTertiaryContainer = NytheTokens.DarkSent,
        background = bg,
        onBackground = NytheTokens.ObsidianDarkOnSurface,
        surface = bg,
        onSurface = NytheTokens.ObsidianDarkOnSurface,
        surfaceVariant = surf.cardBg,
        onSurfaceVariant = NytheTokens.ObsidianDarkOnSurfaceVariant,
        surfaceContainerLowest = bg,
        surfaceContainerLow = surf.cardBg,
        surfaceContainer = if (amoled) NytheTokens.ObsidianDarkSurface else surf.cardBgPressed,
        surfaceContainerHigh = NytheTokens.ObsidianDarkSurfaceHigh,
        surfaceContainerHighest = NytheTokens.ObsidianDarkSurfaceHighest,
        outline = NytheTokens.ObsidianDarkOutline,
        outlineVariant = NytheTokens.ObsidianDarkOutlineVariant,
        error = NytheTokens.DarkError,
        onError = NytheTokens.DarkOnErrorFilled,
        errorContainer = NytheTokens.DarkErrorContainer,
        onErrorContainer = NytheTokens.DarkError,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val ObsidianLightScheme = expressiveLightColorScheme().copy(
    primary = NytheTokens.ObsidianLightPrimary,
    onPrimary = NytheTokens.ObsidianLightOnPrimary,
    primaryContainer = NytheTokens.ObsidianLightPrimaryContainer,
    onPrimaryContainer = NytheTokens.ObsidianLightOnPrimaryContainer,
    secondary = NytheTokens.ObsidianLightPrimary,
    onSecondary = NytheTokens.ObsidianLightOnPrimary,
    secondaryContainer = NytheTokens.ObsidianLightSecondaryContainer,
    onSecondaryContainer = NytheTokens.ObsidianLightOnSecondaryContainer,
    tertiary = NytheTokens.LightSent,
    onTertiary = Color.White,
    tertiaryContainer = NytheTokens.LightSentContainer,
    onTertiaryContainer = NytheTokens.LightSent,
    background = NytheTokens.ObsidianLightBackground,
    onBackground = NytheTokens.ObsidianLightOnSurface,
    surface = NytheTokens.ObsidianLightBackground,
    onSurface = NytheTokens.ObsidianLightOnSurface,
    surfaceVariant = NytheTokens.ObsidianLightSurfaceHigh,
    onSurfaceVariant = NytheTokens.ObsidianLightOnSurfaceVariant,
    surfaceContainerLowest = NytheTokens.ObsidianLightSurfaceLow,
    surfaceContainerLow = NytheTokens.ObsidianLightSurfaceLow,
    surfaceContainer = NytheTokens.ObsidianLightSurface,
    surfaceContainerHigh = NytheTokens.ObsidianLightSurfaceHigh,
    surfaceContainerHighest = NytheTokens.ObsidianLightSurfaceHighest,
    outline = NytheTokens.ObsidianLightOutline,
    outlineVariant = NytheTokens.ObsidianLightOutlineVariant,
    error = NytheTokens.LightError,
    onError = Color.White,
    errorContainer = NytheTokens.LightErrorContainer,
    onErrorContainer = NytheTokens.LightError,
)

private fun sapphireDarkScheme(amoled: Boolean): ColorScheme {
    val bg = if (amoled) NytheTokens.AmoledBackground else Color(0xFF0C1018)
    val surf = if (amoled) NytheTokens.SapphireAmoledSurfaces else NytheTokens.SapphireGraphiteSurfaces
    return obsidianDarkScheme(amoled).copy(
        background = bg,
        surface = bg,
        surfaceContainerLowest = bg,
        primary = NytheTokens.SapphireDarkPrimary,
        onPrimary = NytheTokens.SapphireDarkOnPrimary,
        primaryContainer = NytheTokens.SapphireDarkPrimaryContainer,
        onPrimaryContainer = NytheTokens.SapphireDarkOnPrimaryContainer,
        secondary = NytheTokens.SapphireDarkPrimary,
        onSecondary = NytheTokens.SapphireDarkOnPrimary,
        secondaryContainer = NytheTokens.SapphireDarkSecondaryContainer,
        onSecondaryContainer = NytheTokens.SapphireDarkOnSecondaryContainer,
        onBackground = NytheTokens.SapphireDarkOnSurface,
        onSurface = NytheTokens.SapphireDarkOnSurface,
        onSurfaceVariant = NytheTokens.SapphireDarkOnSurfaceVariant,
        surfaceVariant = surf.cardBg,
        surfaceContainerLow = surf.cardBg,
        surfaceContainer = if (amoled) NytheTokens.SapphireDarkSurface else surf.cardBgPressed,
        surfaceContainerHigh = NytheTokens.SapphireDarkSurfaceHigh,
        surfaceContainerHighest = NytheTokens.SapphireDarkSurfaceHighest,
        outline = NytheTokens.SapphireDarkOutline,
        outlineVariant = NytheTokens.SapphireDarkOutlineVariant,
    )
}

private val SapphireLightScheme = ObsidianLightScheme.copy(
    primary = NytheTokens.SapphireLightPrimary,
    onPrimary = NytheTokens.SapphireLightOnPrimary,
    primaryContainer = NytheTokens.SapphireLightPrimaryContainer,
    onPrimaryContainer = NytheTokens.SapphireLightOnPrimaryContainer,
    secondary = NytheTokens.SapphireLightPrimary,
    onSecondary = NytheTokens.SapphireLightOnPrimary,
    secondaryContainer = NytheTokens.SapphireLightSecondaryContainer,
    onSecondaryContainer = NytheTokens.SapphireLightOnSecondaryContainer,
    background = NytheTokens.SapphireLightBackground,
    surface = NytheTokens.SapphireLightBackground,
    onBackground = NytheTokens.SapphireLightOnSurface,
    onSurface = NytheTokens.SapphireLightOnSurface,
    onSurfaceVariant = NytheTokens.SapphireLightOnSurfaceVariant,
    surfaceVariant = NytheTokens.SapphireLightSurfaceHigh,
    surfaceContainerLowest = NytheTokens.SapphireLightSurface,
    surfaceContainerLow = NytheTokens.SapphireLightSurface,
    surfaceContainer = NytheTokens.SapphireLightSurface,
    surfaceContainerHigh = NytheTokens.SapphireLightSurfaceHigh,
    surfaceContainerHighest = NytheTokens.SapphireLightSurfaceHighest,
    outline = NytheTokens.SapphireLightOutline,
    outlineVariant = NytheTokens.SapphireLightOutlineVariant,
)

private fun iznikDarkScheme(amoled: Boolean): ColorScheme {
    val bg = if (amoled) NytheTokens.AmoledBackground else Color(0xFF0A121C)
    val surf = if (amoled) NytheTokens.IznikAmoledSurfaces else NytheTokens.IznikGraphiteSurfaces
    return obsidianDarkScheme(amoled).copy(
        background = bg,
        surface = bg,
        surfaceContainerLowest = bg,
        primary = NytheTokens.IznikDarkPrimary,
        onPrimary = NytheTokens.IznikDarkOnPrimary,
        primaryContainer = NytheTokens.IznikDarkPrimaryContainer,
        onPrimaryContainer = NytheTokens.IznikDarkOnPrimaryContainer,
        secondary = NytheTokens.IznikDarkPrimary,
        onSecondary = NytheTokens.IznikDarkOnPrimary,
        secondaryContainer = NytheTokens.IznikDarkSecondaryContainer,
        onSecondaryContainer = NytheTokens.IznikDarkOnSecondaryContainer,
        tertiary = NytheTokens.IznikDarkSent,
        tertiaryContainer = NytheTokens.IznikDarkSentContainer,
        onTertiaryContainer = NytheTokens.IznikDarkSent,
        onBackground = NytheTokens.IznikDarkOnSurface,
        onSurface = NytheTokens.IznikDarkOnSurface,
        onSurfaceVariant = NytheTokens.IznikDarkOnSurfaceVariant,
        surfaceVariant = surf.cardBg,
        surfaceContainerLow = surf.cardBg,
        surfaceContainer = if (amoled) NytheTokens.IznikDarkSurface else surf.cardBgPressed,
        surfaceContainerHigh = NytheTokens.IznikDarkSurfaceHigh,
        surfaceContainerHighest = NytheTokens.IznikDarkSurfaceHighest,
        outline = NytheTokens.IznikDarkOutline,
        outlineVariant = NytheTokens.IznikDarkOutlineVariant,
        error = NytheTokens.IznikDarkError,
        errorContainer = NytheTokens.IznikDarkErrorContainer,
        onErrorContainer = NytheTokens.IznikDarkError,
    )
}

private val IznikLightScheme = ObsidianLightScheme.copy(
    primary = NytheTokens.IznikLightPrimary,
    onPrimary = NytheTokens.IznikLightOnPrimary,
    primaryContainer = NytheTokens.IznikLightPrimaryContainer,
    onPrimaryContainer = NytheTokens.IznikLightOnPrimaryContainer,
    secondary = NytheTokens.IznikLightPrimary,
    onSecondary = NytheTokens.IznikLightOnPrimary,
    secondaryContainer = NytheTokens.IznikLightSecondaryContainer,
    onSecondaryContainer = NytheTokens.IznikLightOnSecondaryContainer,
    tertiary = NytheTokens.IznikLightSent,
    tertiaryContainer = NytheTokens.IznikLightSentContainer,
    onTertiaryContainer = NytheTokens.IznikLightSent,
    background = NytheTokens.IznikLightBackground,
    surface = NytheTokens.IznikLightBackground,
    onBackground = NytheTokens.IznikLightOnSurface,
    onSurface = NytheTokens.IznikLightOnSurface,
    onSurfaceVariant = NytheTokens.IznikLightOnSurfaceVariant,
    surfaceVariant = NytheTokens.IznikLightSurfaceHigh,
    surfaceContainerLowest = NytheTokens.IznikLightSurface,
    surfaceContainerLow = NytheTokens.IznikLightSurface,
    surfaceContainer = NytheTokens.IznikLightSurface,
    surfaceContainerHigh = NytheTokens.IznikLightSurfaceHigh,
    surfaceContainerHighest = NytheTokens.IznikLightSurfaceHighest,
    outline = NytheTokens.IznikLightOutline,
    outlineVariant = NytheTokens.IznikLightOutlineVariant,
    error = NytheTokens.IznikLightError,
    errorContainer = NytheTokens.IznikLightErrorContainer,
    onErrorContainer = NytheTokens.IznikLightError,
)

private fun monoDarkScheme(amoled: Boolean): ColorScheme {
    val bg = if (amoled) NytheTokens.AmoledBackground else Color(0xFF0E0E10)
    val surf = if (amoled) NytheTokens.MonoAmoledSurfaces else NytheTokens.MonoGraphiteSurfaces
    return obsidianDarkScheme(amoled).copy(
        background = bg,
        surface = bg,
        surfaceContainerLowest = bg,
        primary = NytheTokens.MonoDarkPrimary,
        onPrimary = NytheTokens.MonoDarkOnPrimary,
        primaryContainer = NytheTokens.MonoDarkPrimaryContainer,
        onPrimaryContainer = NytheTokens.MonoDarkOnPrimaryContainer,
        secondary = NytheTokens.MonoDarkPrimary,
        onSecondary = NytheTokens.MonoDarkOnPrimary,
        secondaryContainer = NytheTokens.MonoDarkSecondaryContainer,
        onSecondaryContainer = NytheTokens.MonoDarkOnSecondaryContainer,
        onBackground = NytheTokens.MonoDarkOnSurface,
        onSurface = NytheTokens.MonoDarkOnSurface,
        onSurfaceVariant = NytheTokens.MonoDarkOnSurfaceVariant,
        surfaceVariant = surf.cardBg,
        surfaceContainerLow = surf.cardBg,
        surfaceContainer = if (amoled) NytheTokens.MonoDarkSurface else surf.cardBgPressed,
        surfaceContainerHigh = NytheTokens.MonoDarkSurfaceHigh,
        surfaceContainerHighest = NytheTokens.MonoDarkSurfaceHighest,
        outline = NytheTokens.MonoDarkOutline,
        outlineVariant = NytheTokens.MonoDarkOutlineVariant,
    )
}

private val MonoLightScheme = ObsidianLightScheme.copy(
    primary = NytheTokens.MonoLightPrimary,
    onPrimary = NytheTokens.MonoLightOnPrimary,
    primaryContainer = NytheTokens.MonoLightPrimaryContainer,
    onPrimaryContainer = NytheTokens.MonoLightOnPrimaryContainer,
    secondary = NytheTokens.MonoLightPrimary,
    onSecondary = NytheTokens.MonoLightOnPrimary,
    secondaryContainer = NytheTokens.MonoLightSecondaryContainer,
    onSecondaryContainer = NytheTokens.MonoLightOnSecondaryContainer,
    background = NytheTokens.MonoLightBackground,
    surface = NytheTokens.MonoLightBackground,
    onBackground = NytheTokens.MonoLightOnSurface,
    onSurface = NytheTokens.MonoLightOnSurface,
    onSurfaceVariant = NytheTokens.MonoLightOnSurfaceVariant,
    surfaceVariant = NytheTokens.MonoLightSurfaceHigh,
    surfaceContainerLowest = NytheTokens.MonoLightSurface,
    surfaceContainerLow = NytheTokens.MonoLightSurface,
    surfaceContainer = NytheTokens.MonoLightSurface,
    surfaceContainerHigh = NytheTokens.MonoLightSurfaceHigh,
    surfaceContainerHighest = NytheTokens.MonoLightSurfaceHighest,
    outline = NytheTokens.MonoLightOutline,
    outlineVariant = NytheTokens.MonoLightOutlineVariant,
)

private fun botanicalDarkScheme(amoled: Boolean): ColorScheme {
    val bg = if (amoled) NytheTokens.AmoledBackground else Color(0xFF0C120F)
    val surf = if (amoled) NytheTokens.BotanicalAmoledSurfaces else NytheTokens.BotanicalGraphiteSurfaces
    return obsidianDarkScheme(amoled).copy(
        background = bg,
        surface = bg,
        surfaceContainerLowest = bg,
        primary = NytheTokens.BotanicalDarkPrimary,
        onPrimary = NytheTokens.BotanicalDarkOnPrimary,
        primaryContainer = NytheTokens.BotanicalDarkPrimaryContainer,
        onPrimaryContainer = NytheTokens.BotanicalDarkOnPrimaryContainer,
        secondary = NytheTokens.BotanicalDarkPrimary,
        onSecondary = NytheTokens.BotanicalDarkOnPrimary,
        secondaryContainer = NytheTokens.BotanicalDarkSecondaryContainer,
        onSecondaryContainer = NytheTokens.BotanicalDarkOnSecondaryContainer,
        onBackground = NytheTokens.BotanicalDarkOnSurface,
        onSurface = NytheTokens.BotanicalDarkOnSurface,
        onSurfaceVariant = NytheTokens.BotanicalDarkOnSurfaceVariant,
        surfaceVariant = surf.cardBg,
        surfaceContainerLow = surf.cardBg,
        surfaceContainer = if (amoled) NytheTokens.BotanicalDarkSurface else surf.cardBgPressed,
        surfaceContainerHigh = NytheTokens.BotanicalDarkSurfaceHigh,
        surfaceContainerHighest = NytheTokens.BotanicalDarkSurfaceHighest,
        outline = NytheTokens.BotanicalDarkOutline,
        outlineVariant = NytheTokens.BotanicalDarkOutlineVariant,
    )
}

private val BotanicalLightScheme = ObsidianLightScheme.copy(
    primary = NytheTokens.BotanicalLightPrimary,
    onPrimary = NytheTokens.BotanicalLightOnPrimary,
    primaryContainer = NytheTokens.BotanicalLightPrimaryContainer,
    onPrimaryContainer = NytheTokens.BotanicalLightOnPrimaryContainer,
    secondary = NytheTokens.BotanicalLightPrimary,
    onSecondary = NytheTokens.BotanicalLightOnPrimary,
    secondaryContainer = NytheTokens.BotanicalLightSecondaryContainer,
    onSecondaryContainer = NytheTokens.BotanicalLightOnSecondaryContainer,
    background = NytheTokens.BotanicalLightBackground,
    surface = NytheTokens.BotanicalLightBackground,
    onBackground = NytheTokens.BotanicalLightOnSurface,
    onSurface = NytheTokens.BotanicalLightOnSurface,
    onSurfaceVariant = NytheTokens.BotanicalLightOnSurfaceVariant,
    surfaceVariant = NytheTokens.BotanicalLightSurfaceHigh,
    surfaceContainerLowest = NytheTokens.BotanicalLightSurface,
    surfaceContainerLow = NytheTokens.BotanicalLightSurface,
    surfaceContainer = NytheTokens.BotanicalLightSurface,
    surfaceContainerHigh = NytheTokens.BotanicalLightSurfaceHigh,
    surfaceContainerHighest = NytheTokens.BotanicalLightSurfaceHighest,
    outline = NytheTokens.BotanicalLightOutline,
    outlineVariant = NytheTokens.BotanicalLightOutlineVariant,
)

private val NytheShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NytheTheme(
    themeMode: FfiThemeMode = FfiThemeMode.AMOLED,
    palette: FfiThemePalette = FfiThemePalette.OBSIDIAN,
    reducedMotion: Boolean = false,
    transparentBackdrop: Boolean = false,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val resolved = resolveThemeMode(themeMode, systemDark)
    val darkTheme = resolved.isDark
    val amoled = resolved.isAmoled
    val context = LocalContext.current

    val colorScheme: ColorScheme = when (palette) {
        FfiThemePalette.OBSIDIAN -> if (darkTheme) obsidianDarkScheme(amoled) else ObsidianLightScheme
        FfiThemePalette.SAPPHIRE -> if (darkTheme) sapphireDarkScheme(amoled) else SapphireLightScheme
        FfiThemePalette.IZNIK_TILE -> if (darkTheme) iznikDarkScheme(amoled) else IznikLightScheme
        FfiThemePalette.PURE_MONO -> if (darkTheme) monoDarkScheme(amoled) else MonoLightScheme
        FfiThemePalette.BOTANICAL -> if (darkTheme) botanicalDarkScheme(amoled) else BotanicalLightScheme
        FfiThemePalette.MATERIAL_YOU -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (darkTheme) {
                    val dyn = dynamicDarkColorScheme(context)
                    if (amoled) {
                        dyn.copy(
                            background = NytheTokens.AmoledBackground,
                            surface = NytheTokens.AmoledBackground,
                            surfaceContainerLowest = NytheTokens.AmoledBackground,
                        )
                    } else {
                        dyn
                    }
                } else {
                    dynamicLightColorScheme(context)
                }
            } else {
                if (darkTheme) obsidianDarkScheme(amoled) else ObsidianLightScheme
            }
        }
    }

    val baseSemantic = if (darkTheme) {
        DefaultDarkSemanticColors.copy(isAmoled = amoled)
    } else {
        DefaultLightSemanticColors
    }

    val semanticColors = when (palette) {
        FfiThemePalette.OBSIDIAN -> if (darkTheme) {
            baseSemantic.copy(
                atelier = if (amoled) NytheTokens.ObsidianAmoledSurfaces else NytheTokens.ObsidianGraphiteSurfaces,
                toolbarBg = if (amoled) NytheTokens.ObsidianAmoledSurfaces.dockBg else NytheTokens.ObsidianGraphiteSurfaces.dockBg,
            )
        } else {
            baseSemantic
        }
        FfiThemePalette.SAPPHIRE -> if (darkTheme) {
            val surf = if (amoled) NytheTokens.SapphireAmoledSurfaces else NytheTokens.SapphireGraphiteSurfaces
            baseSemantic.copy(
                hairlineBorder = surf.cardBorder,
                segBg = NytheTokens.SapphireDarkSegBg,
                segFg = NytheTokens.SapphireDarkSegFg,
                segActiveBg = NytheTokens.SapphireDarkSegActiveBg,
                segActiveFg = NytheTokens.SapphireDarkSegActiveFg,
                toolbarBg = surf.dockBg,
                atelier = surf,
            )
        } else {
            baseSemantic.copy(
                hairlineBorder = NytheTokens.SapphireLightSurfaces.cardBorder,
                segBg = NytheTokens.SapphireLightSegBg,
                segFg = NytheTokens.SapphireLightSegFg,
                segActiveBg = NytheTokens.SapphireLightSegActiveBg,
                segActiveFg = NytheTokens.SapphireLightSegActiveFg,
                toolbarBg = NytheTokens.SapphireLightToolbarBg,
                atelier = NytheTokens.SapphireLightSurfaces,
            )
        }
        FfiThemePalette.IZNIK_TILE -> if (darkTheme) {
            val surf = if (amoled) NytheTokens.IznikAmoledSurfaces else NytheTokens.IznikGraphiteSurfaces
            baseSemantic.copy(
                success = NytheTokens.IznikDarkSuccess,
                successContainer = NytheTokens.IznikDarkSuccessContainer,
                sent = NytheTokens.IznikDarkSent,
                sentContainer = NytheTokens.IznikDarkSentContainer,
                hairlineBorder = surf.cardBorder,
                segBg = NytheTokens.IznikDarkSegBg,
                segFg = NytheTokens.IznikDarkSegFg,
                segActiveBg = NytheTokens.IznikDarkSegActiveBg,
                segActiveFg = NytheTokens.IznikDarkSegActiveFg,
                toolbarBg = surf.dockBg,
                atelier = surf,
            )
        } else {
            baseSemantic.copy(
                success = NytheTokens.IznikLightSuccess,
                successContainer = NytheTokens.IznikLightSuccessContainer,
                sent = NytheTokens.IznikLightSent,
                sentContainer = NytheTokens.IznikLightSentContainer,
                hairlineBorder = NytheTokens.IznikLightSurfaces.cardBorder,
                segBg = NytheTokens.IznikLightSegBg,
                segFg = NytheTokens.IznikLightSegFg,
                segActiveBg = NytheTokens.IznikLightSegActiveBg,
                segActiveFg = NytheTokens.IznikLightSegActiveFg,
                toolbarBg = NytheTokens.IznikLightToolbarBg,
                atelier = NytheTokens.IznikLightSurfaces,
            )
        }
        FfiThemePalette.PURE_MONO -> if (darkTheme) {
            val surf = if (amoled) NytheTokens.MonoAmoledSurfaces else NytheTokens.MonoGraphiteSurfaces
            baseSemantic.copy(
                hairlineBorder = surf.cardBorder,
                segBg = NytheTokens.MonoDarkSegBg,
                segFg = NytheTokens.MonoDarkSegFg,
                segActiveBg = NytheTokens.MonoDarkSegActiveBg,
                segActiveFg = NytheTokens.MonoDarkSegActiveFg,
                toolbarBg = surf.dockBg,
                atelier = surf,
            )
        } else {
            baseSemantic.copy(
                hairlineBorder = NytheTokens.MonoLightSurfaces.cardBorder,
                segBg = NytheTokens.MonoLightSegBg,
                segFg = NytheTokens.MonoLightSegFg,
                segActiveBg = NytheTokens.MonoLightSegActiveBg,
                segActiveFg = NytheTokens.MonoLightSegActiveFg,
                toolbarBg = NytheTokens.MonoLightToolbarBg,
                atelier = NytheTokens.MonoLightSurfaces,
            )
        }
        FfiThemePalette.BOTANICAL -> if (darkTheme) {
            val surf = if (amoled) NytheTokens.BotanicalAmoledSurfaces else NytheTokens.BotanicalGraphiteSurfaces
            baseSemantic.copy(
                hairlineBorder = surf.cardBorder,
                segBg = NytheTokens.BotanicalDarkSegBg,
                segFg = NytheTokens.BotanicalDarkSegFg,
                segActiveBg = NytheTokens.BotanicalDarkSegActiveBg,
                segActiveFg = NytheTokens.BotanicalDarkSegActiveFg,
                toolbarBg = surf.dockBg,
                atelier = surf,
            )
        } else {
            baseSemantic.copy(
                hairlineBorder = NytheTokens.BotanicalLightSurfaces.cardBorder,
                segBg = NytheTokens.BotanicalLightSegBg,
                segFg = NytheTokens.BotanicalLightSegFg,
                segActiveBg = NytheTokens.BotanicalLightSegActiveBg,
                segActiveFg = NytheTokens.BotanicalLightSegActiveFg,
                toolbarBg = NytheTokens.BotanicalLightToolbarBg,
                atelier = NytheTokens.BotanicalLightSurfaces,
            )
        }
        FfiThemePalette.MATERIAL_YOU -> {
            val dynSurf = if (darkTheme) {
                val cardBg = if (amoled) {
                    lerp(colorScheme.surfaceContainerLow, Color.Black, 0.45f)
                } else {
                    colorScheme.surfaceContainerLow
                }
                NytheAtelierSurfaceTokens(
                    sheetBg = if (amoled) Color.Black else colorScheme.surfaceContainerLowest,
                    cardBg = cardBg,
                    cardBgPressed = colorScheme.surfaceContainerHigh,
                    cardWell = if (amoled) Color(0xFF050608) else lerp(cardBg, Color.Black, 0.35f),
                    cardBorder = colorScheme.onSurface.copy(alpha = 0.11f),
                    cardTopRim = colorScheme.primary.copy(alpha = 0.18f),
                    dockBg = cardBg.copy(alpha = 0.96f),
                    dockBorder = colorScheme.onSurface.copy(alpha = 0.13f),
                )
            } else {
                NytheAtelierSurfaceTokens(
                    sheetBg = colorScheme.background,
                    cardBg = colorScheme.surfaceContainerLowest,
                    cardBgPressed = colorScheme.surfaceContainerHigh,
                    cardWell = colorScheme.surfaceContainer,
                    cardBorder = colorScheme.onSurface.copy(alpha = 0.10f),
                    cardTopRim = Color.White.copy(alpha = 0.95f),
                    dockBg = colorScheme.surfaceContainerLowest.copy(alpha = 0.97f),
                    dockBorder = colorScheme.onSurface.copy(alpha = 0.12f),
                )
            }
            baseSemantic.copy(
                hairlineBorder = dynSurf.cardBorder,
                segBg = colorScheme.surfaceContainerHigh,
                segFg = colorScheme.onSurfaceVariant,
                segActiveBg = colorScheme.inverseSurface,
                segActiveFg = colorScheme.inverseOnSurface,
                toolbarBg = dynSurf.dockBg,
                atelier = dynSurf,
            )
        }
    }

    CompositionLocalProvider(
        LocalNytheSemanticColors provides semanticColors,
        LocalNytheReducedMotion provides reducedMotion,
    ) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = if (reducedMotion) MotionScheme.standard() else MotionScheme.expressive(),
            shapes = NytheShapes,
            typography = Typography(),
        ) {
            Surface(
                color = if (transparentBackdrop) Color.Transparent else colorScheme.background,
                contentColor = colorScheme.onBackground,
                modifier = Modifier.fillMaxSize(),
            ) {
                CompositionLocalProvider(
                    LocalContentColor provides colorScheme.onBackground,
                ) {
                    content()
                }
            }
        }
    }
}
