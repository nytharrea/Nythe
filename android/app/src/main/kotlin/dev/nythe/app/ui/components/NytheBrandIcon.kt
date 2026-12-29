package dev.nythe.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.nythe.ffi.FfiAppIconChoice

internal data class NytheIconPalette(
    val bg1: Color,
    val bg2: Color,
    val bg3: Color,
    val inner: Color?,
    val accent: Color,
    val envelope: Color,
    val slash: Color,
    val isLight: Boolean,
)

internal fun nytheIconPaletteFor(choice: FfiAppIconChoice): NytheIconPalette = when (choice) {
    FfiAppIconChoice.CLASSIC_BLUE_RED -> NytheIconPalette(
        bg1 = Color(0xFF172840),
        bg2 = Color(0xFF0B1018),
        bg3 = Color(0xFF06090F),
        inner = Color(0xFF101826),
        accent = Color(0xFF398FE6),
        envelope = Color(0xFFEBF2FF),
        slash = Color(0xFFE30A17),
        isLight = false,
    )
    FfiAppIconChoice.TURQUOISE -> NytheIconPalette(
        bg1 = Color(0xFF0D383D),
        bg2 = Color(0xFF071518),
        bg3 = Color(0xFF03090B),
        inner = Color(0xFF0C2125),
        accent = Color(0xFF1CD4D4),
        envelope = Color(0xFFECF9F9),
        slash = Color(0xFFE30A17),
        isLight = false,
    )
    FfiAppIconChoice.MONOCHROME -> NytheIconPalette(
        bg1 = Color(0xFF161C22),
        bg2 = Color(0xFF07090C),
        bg3 = Color(0xFF000000),
        inner = Color(0xFF0E1217),
        accent = Color(0xFFDCE6F0),
        envelope = Color(0xFFB4C2D0),
        slash = Color(0xFF6E8296),
        isLight = false,
    )
    FfiAppIconChoice.LIGHT_MINIMAL -> NytheIconPalette(
        bg1 = Color(0xFFFFFFFF),
        bg2 = Color(0xFFF1F5FA),
        bg3 = Color(0xFFDFEAFA),
        inner = null,
        accent = Color(0xFF1565C0),
        envelope = Color(0xFF101A28),
        slash = Color(0xFFE30A17),
        isLight = true,
    )
}

/**
 * Pixel-exact Compose rendering of `buildNytheIconSVG` from nythe_presentation.html.
 * Dynamically reflects the active [choice] across Top Bar, Sign-In, Splash, and Icon Picker,
 * and supports animated [chevronProgress] and [slashProgress] for the 3-stage Launch Splash.
 */
@Composable
fun NytheBrandIcon(
    choice: FfiAppIconChoice = FfiAppIconChoice.CLASSIC_BLUE_RED,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 10.dp,
    chevronProgress: Float = 1f,
    slashProgress: Float = 1f,
) {
    val palette = nytheIconPaletteFor(choice)
    val shape = RoundedCornerShape(cornerRadius)
    val borderColor = if (palette.isLight) Color(0x1A000000) else Color(0x1FFFFFFF)

    Box(
        modifier = modifier
            .clip(shape)
            .border(1.dp, borderColor, shape),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val s = size.minDimension / 512f

            // 1. Radial gradient backdrop (18%, 14%, r=82%)
            drawRect(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to palette.bg1,
                        0.52f to palette.bg2,
                        1.0f to palette.bg3,
                    ),
                    center = Offset(size.width * 0.18f, size.height * 0.14f),
                    radius = size.minDimension * 0.82f,
                ),
            )

            // 2. Subtle inner squircle gloss layer
            if (palette.inner != null) {
                drawRoundRect(
                    color = palette.inner.copy(alpha = 0.45f),
                    topLeft = Offset(44f * s, 44f * s),
                    size = Size(424f * s, 424f * s),
                    cornerRadius = CornerRadius(92f * s, 92f * s),
                )
            }

            // 3. Exact pre-masked envelope + animated chevron + animated diagonal slash
            val strokePx = 22f * s
            val roundStroke = Stroke(width = strokePx, cap = StrokeCap.Butt, join = StrokeJoin.Round)
            val miterStroke = Stroke(width = strokePx, cap = StrokeCap.Butt, join = StrokeJoin.Miter)

            withTransform({
                scale(scaleX = 0.84f, scaleY = 0.84f, pivot = Offset(256f * s, 256f * s))
            }) {
                // Bottom-left white frame
                val blFrame = Path().apply {
                    moveTo(119f * s, 320f * s)
                    lineTo(119f * s, 333f * s)
                    quadraticTo(119f * s, 355f * s, 141f * s, 355f * s)
                    lineTo(178.7f * s, 355f * s)
                }
                drawPath(blFrame, color = palette.envelope, style = roundStroke)
                drawLine(
                    color = palette.envelope,
                    start = Offset(124f * s, 350f * s),
                    end = Offset(218f * s, 256f * s),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Butt,
                )

                // Right white frame
                val rightFrame = Path().apply {
                    moveTo(330.8f * s, 156f * s)
                    lineTo(369f * s, 156f * s)
                    quadraticTo(391f * s, 156f * s, 391f * s, 178f * s)
                    lineTo(391f * s, 333f * s)
                    quadraticTo(391f * s, 355f * s, 369f * s, 355f * s)
                    lineTo(236.7f * s, 355f * s)
                }
                drawPath(rightFrame, color = palette.envelope, style = roundStroke)
                drawLine(
                    color = palette.envelope,
                    start = Offset(387f * s, 162f * s),
                    end = Offset(275.0f * s, 274.0f * s),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Butt,
                )
                drawLine(
                    color = palette.envelope,
                    start = Offset(387f * s, 350f * s),
                    end = Offset(293f * s, 256f * s),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Butt,
                )

                // Top-left accent frame
                val tlFrame = Path().apply {
                    moveTo(119f * s, 192f * s)
                    lineTo(119f * s, 178f * s)
                    quadraticTo(119f * s, 156f * s, 141f * s, 156f * s)
                    lineTo(272.8f * s, 156f * s)
                }
                drawPath(tlFrame, color = palette.accent, style = roundStroke)
                drawLine(
                    color = palette.accent,
                    start = Offset(124f * s, 162f * s),
                    end = Offset(223.1f * s, 261.1f * s),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Butt,
                )

                // Left cut-out accent chevron (slides cleanly from left during splash)
                if (chevronProgress > 0.01f) {
                    val shiftX = -118f * (1f - chevronProgress) * s
                    clipRect(
                        left = 108f * s,
                        top = 140f * s,
                        right = 404f * s,
                        bottom = 372f * s,
                    ) {
                        val chevron = Path().apply {
                            moveTo(104f * s + shiftX, 198f * s)
                            lineTo(162f * s + shiftX, 256f * s)
                            lineTo(104f * s + shiftX, 314f * s)
                        }
                        drawPath(
                            path = chevron,
                            color = palette.accent.copy(alpha = chevronProgress.coerceIn(0f, 1f)),
                            style = miterStroke,
                        )
                    }
                }

                // Diagonal red brand slash (draws top-to-bottom cleanly during splash)
                if (slashProgress > 0.01f) {
                    val t = slashProgress.coerceIn(0f, 1f)
                    val endX = 332f + (179f - 332f) * t
                    val endY = 102f + (409f - 102f) * t
                    drawLine(
                        color = palette.slash,
                        start = Offset(332f * s, 102f * s),
                        end = Offset(endX * s, endY * s),
                        strokeWidth = 24f * s,
                        cap = StrokeCap.Butt,
                    )
                }
            }
        }
    }
}
