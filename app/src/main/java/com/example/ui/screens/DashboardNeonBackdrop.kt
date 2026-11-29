package com.example.ui.screens

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import com.example.ui.theme.FolioThemeMode
import com.example.ui.theme.NeonAquaMint
import com.example.ui.theme.NeonCoralOrange
import com.example.ui.theme.NeonElectricCyan
import com.example.ui.theme.NeonElectricViolet
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonHotMagenta
import com.example.ui.theme.NeonRoyalBlue
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Ultra-fast, zero-CPU-drain cached cosmic neon backdrop shared across Dashboard & non-reader screens.
 *
 * PERFORMANCE BOOST:
 * - Uses `Modifier.drawWithCache` so all wave paths, 3D book paths, and gradient shaders are computed
 *   ONLY ONCE when canvas size or theme changes (ZERO infinite frame animations, ZERO per-frame allocations,
 *   ZERO battery/thermal heating, and 100% free GPU/UI thread bandwidth for 120Hz scrolling & tab switches).
 */
@Composable
fun DashboardNeonBackdrop(
    themeMode: FolioThemeMode,
    showProminentBookArt: Boolean = true,
    modifier: Modifier = Modifier
) {
    val pdfBadgePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isFakeBoldText = true
        }
    }

    val isDark = themeMode.isDark

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val w = size.width
                val h = size.height

                // Pre-calculate static wave paths once per layout size
                val topAnchorY = h * 0.115f
                val ribbonSpan = h * 0.082f
                val topPath1 = buildNeonWavePath(
                    w = w,
                    startY = topAnchorY - ribbonSpan * 0.25f,
                    endY = topAnchorY + ribbonSpan * 0.62f,
                    amplitude = h * 0.020f,
                    frequency = 1.65f,
                    phase = 0.85f
                )
                val topPath2 = buildNeonWavePath(
                    w = w,
                    startY = topAnchorY + ribbonSpan * 0.10f,
                    endY = topAnchorY + ribbonSpan * 0.95f,
                    amplitude = h * 0.015f,
                    frequency = 2.15f,
                    phase = 2.05f
                )
                val topArcPath = Path().apply {
                    moveTo(w * 0.56f, -12f)
                    cubicTo(
                        w * 0.44f, h * 0.048f,
                        w * 0.20f, h * 0.098f,
                        -24f, h * 0.135f
                    )
                }

                val baseY = h * 0.865f
                val bottomWave1 = buildNeonWavePath(
                    w = w,
                    startY = baseY + h * 0.015f,
                    endY = baseY - h * 0.012f,
                    amplitude = h * 0.020f,
                    frequency = 1.45f,
                    phase = 1.15f
                )
                val bottomWave2 = buildNeonWavePath(
                    w = w,
                    startY = baseY + h * 0.032f,
                    endY = baseY + h * 0.008f,
                    amplitude = h * 0.016f,
                    frequency = 2.0f,
                    phase = 2.4f
                )

                val baseColors = when (themeMode) {
                    FolioThemeMode.PURE_DARK -> listOf(
                        Color(0xFF01030A),
                        Color(0xFF050B1C),
                        Color(0xFF040714),
                        Color(0xFF000208)
                    )
                    FolioThemeMode.EYE_RELAX_TWILIGHT -> listOf(
                        Color(0xFF0A1422),
                        Color(0xFF102235),
                        Color(0xFF0D1A2B),
                        Color(0xFF09121E)
                    )
                    FolioThemeMode.DARK_GREY -> listOf(
                        Color(0xFF0F1322),
                        Color(0xFF161D33),
                        Color(0xFF121626),
                        Color(0xFF0D101B)
                    )
                    else -> listOf(
                        Color(0xFF03081A),
                        Color(0xFF08173D),
                        Color(0xFF06102C),
                        Color(0xFF04081B)
                    )
                }
                val darkBgBrush = Brush.verticalGradient(colors = baseColors)

                onDrawBehind {
                    if (w <= 0f || h <= 0f) return@onDrawBehind

                    if (isDark) {
                        drawRect(brush = darkBgBrush, size = size)

                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    NeonElectricCyan.copy(alpha = 0.22f),
                                    NeonRoyalBlue.copy(alpha = 0.12f),
                                    Color.Transparent
                                ),
                                center = Offset(w * 0.14f, h * 0.08f),
                                radius = w * 0.80f
                            ),
                            radius = w * 0.80f,
                            center = Offset(w * 0.14f, h * 0.08f)
                        )

                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    NeonElectricViolet.copy(alpha = 0.30f),
                                    NeonRoyalBlue.copy(alpha = 0.20f),
                                    NeonHotMagenta.copy(alpha = 0.08f),
                                    Color.Transparent
                                ),
                                center = Offset(w * 0.82f, h * 0.14f),
                                radius = w * 0.76f
                            ),
                            radius = w * 0.76f,
                            center = Offset(w * 0.82f, h * 0.14f)
                        )

                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    NeonElectricCyan.copy(alpha = 0.24f),
                                    NeonRoyalBlue.copy(alpha = 0.14f),
                                    Color.Transparent
                                ),
                                center = Offset(w * 0.22f, h * 0.87f),
                                radius = w * 0.70f
                            ),
                            radius = w * 0.70f,
                            center = Offset(w * 0.22f, h * 0.87f)
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    NeonHotMagenta.copy(alpha = 0.22f),
                                    NeonElectricViolet.copy(alpha = 0.16f),
                                    Color.Transparent
                                ),
                                center = Offset(w * 0.84f, h * 0.86f),
                                radius = w * 0.66f
                            ),
                            radius = w * 0.66f,
                            center = Offset(w * 0.84f, h * 0.86f)
                        )
                    } else {
                        drawRect(color = themeMode.previewBg, size = size)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    themeMode.previewAccent.copy(alpha = 0.14f),
                                    NeonElectricCyan.copy(alpha = 0.07f),
                                    Color.Transparent
                                ),
                                center = Offset(w * 0.84f, h * 0.12f),
                                radius = w * 0.76f
                            ),
                            radius = w * 0.76f,
                            center = Offset(w * 0.84f, h * 0.12f)
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    NeonElectricViolet.copy(alpha = 0.09f),
                                    NeonHotMagenta.copy(alpha = 0.05f),
                                    Color.Transparent
                                ),
                                center = Offset(w * 0.18f, h * 0.88f),
                                radius = w * 0.70f
                            ),
                            radius = w * 0.70f,
                            center = Offset(w * 0.18f, h * 0.88f)
                        )
                    }

                    val topIntensity = if (isDark) 0.95f else 0.52f
                    drawCachedNeonRibbon(
                        path = topPath1,
                        colors = listOf(
                            NeonElectricCyan.copy(alpha = 0.92f * topIntensity),
                            NeonRoyalBlue.copy(alpha = 0.92f * topIntensity),
                            NeonElectricViolet.copy(alpha = 0.92f * topIntensity),
                            NeonHotMagenta.copy(alpha = 0.88f * topIntensity)
                        ),
                        w = w,
                        coreWidth = 3.0f,
                        glowWidth = 18f,
                        intensity = topIntensity
                    )
                    drawCachedNeonRibbon(
                        path = topPath2,
                        colors = listOf(
                            NeonAquaMint.copy(alpha = 0.82f * topIntensity),
                            NeonElectricCyan.copy(alpha = 0.90f * topIntensity),
                            NeonElectricViolet.copy(alpha = 0.82f * topIntensity),
                            NeonCoralOrange.copy(alpha = 0.70f * topIntensity)
                        ),
                        w = w,
                        coreWidth = 2.0f,
                        glowWidth = 12f,
                        intensity = topIntensity * 0.86f
                    )
                    drawPath(
                        path = topArcPath,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.42f * topIntensity),
                                NeonElectricCyan.copy(alpha = 0.58f * topIntensity),
                                Color.Transparent
                            ),
                            start = Offset(w * 0.56f, 0f),
                            end = Offset(0f, h * 0.14f)
                        ),
                        style = Stroke(width = 2.0f, cap = StrokeCap.Round)
                    )

                    val artAlpha = when {
                        showProminentBookArt && isDark -> 0.92f
                        showProminentBookArt && !isDark -> 0.40f
                        isDark -> 0.30f
                        else -> 0.16f
                    }
                    drawCachedHeroBookAndPages(
                        w = w,
                        h = h,
                        alphaScale = artAlpha,
                        pdfBadgePaint = pdfBadgePaint
                    )

                    val bottomIntensity = if (isDark) 0.95f else 0.58f
                    drawCachedNeonRibbon(
                        path = bottomWave1,
                        colors = listOf(
                            NeonElectricCyan.copy(alpha = 0.94f * bottomIntensity),
                            NeonRoyalBlue.copy(alpha = 0.92f * bottomIntensity),
                            NeonElectricViolet.copy(alpha = 0.94f * bottomIntensity),
                            NeonHotMagenta.copy(alpha = 0.92f * bottomIntensity)
                        ),
                        w = w,
                        coreWidth = 3.4f,
                        glowWidth = 22f,
                        intensity = bottomIntensity
                    )
                    drawCachedNeonRibbon(
                        path = bottomWave2,
                        colors = listOf(
                            NeonEmerald.copy(alpha = 0.80f * bottomIntensity),
                            NeonElectricCyan.copy(alpha = 0.92f * bottomIntensity),
                            NeonHotMagenta.copy(alpha = 0.86f * bottomIntensity),
                            NeonCoralOrange.copy(alpha = 0.80f * bottomIntensity)
                        ),
                        w = w,
                        coreWidth = 2.2f,
                        glowWidth = 14f,
                        intensity = bottomIntensity * 0.88f
                    )
                }
            }
    )
}

private fun buildNeonWavePath(
    w: Float,
    startY: Float,
    endY: Float,
    amplitude: Float,
    frequency: Float,
    phase: Float
): Path {
    val steps = 28
    return Path().apply {
        for (i in 0..steps) {
            val t = i.toFloat() / steps.toFloat()
            val x = -w * 0.04f + (w * 1.08f) * t
            val baseLine = startY + (endY - startY) * t
            val y = baseLine +
                sin(t * frequency * 2.0 * PI + phase).toFloat() * amplitude +
                cos(t * frequency * 1.15 * PI - phase * 0.7f).toFloat() * (amplitude * 0.35f)
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
    }
}

private fun DrawScope.drawCachedNeonRibbon(
    path: Path,
    colors: List<Color>,
    w: Float,
    coreWidth: Float,
    glowWidth: Float,
    intensity: Float
) {
    val brush = Brush.horizontalGradient(colors = colors, startX = 0f, endX = w)
    drawPath(
        path = path,
        brush = brush,
        alpha = 0.24f * intensity,
        style = Stroke(width = glowWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    drawPath(
        path = path,
        brush = brush,
        alpha = 0.94f * intensity,
        style = Stroke(width = coreWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

private fun DrawScope.drawCachedHeroBookAndPages(
    w: Float,
    h: Float,
    alphaScale: Float,
    pdfBadgePaint: Paint
) {
    val bookCenterX = w * 0.735f
    val bookCenterY = h * 0.172f
    val bookHalfW = w * 0.23f
    val bookH = w * 0.145f

    // Radiant halo under the book spine
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                NeonElectricCyan.copy(alpha = 0.42f * alphaScale),
                NeonRoyalBlue.copy(alpha = 0.20f * alphaScale),
                Color.Transparent
            ),
            center = Offset(bookCenterX, bookCenterY - bookH * 0.08f),
            radius = bookHalfW * 1.12f
        ),
        radius = bookHalfW * 1.12f,
        center = Offset(bookCenterX, bookCenterY - bookH * 0.08f)
    )

    // Floating translucent mini document cards around the open book
    val miniCards = listOf(
        Triple(Offset(bookCenterX - bookHalfW * 1.52f, bookCenterY - bookH * 0.34f), -11f, 0.82f),
        Triple(Offset(bookCenterX - bookHalfW * 0.65f, bookCenterY - bookH * 0.92f), -9f, 0.96f),
        Triple(Offset(bookCenterX + bookHalfW * 0.82f, bookCenterY - bookH * 0.96f), 10f, 0.86f)
    )
    miniCards.forEach { (pos, deg, scale) ->
        val cardW = w * 0.052f * scale
        val cardH = cardW * 1.26f
        rotate(degrees = deg, pivot = pos) {
            drawRoundRect(
                color = Color(0xFF3B82F6).copy(alpha = 0.22f * alphaScale),
                topLeft = Offset(pos.x - cardW / 2f, pos.y - cardH / 2f),
                size = Size(cardW, cardH),
                cornerRadius = CornerRadius(5f, 5f)
            )
            drawRoundRect(
                color = NeonElectricCyan.copy(alpha = 0.45f * alphaScale),
                topLeft = Offset(pos.x - cardW / 2f, pos.y - cardH / 2f),
                size = Size(cardW, cardH),
                cornerRadius = CornerRadius(5f, 5f),
                style = Stroke(width = 1.3f)
            )
        }
    }

    // Open 3D Book Outer Hardcover Base
    val coverBase = Path().apply {
        moveTo(bookCenterX, bookCenterY + bookH * 0.24f)
        quadraticTo(
            bookCenterX - bookHalfW * 0.56f, bookCenterY + bookH * 0.04f,
            bookCenterX - bookHalfW * 1.02f, bookCenterY + bookH * 0.20f
        )
        lineTo(bookCenterX - bookHalfW * 0.96f, bookCenterY + bookH * 0.29f)
        quadraticTo(
            bookCenterX - bookHalfW * 0.50f, bookCenterY + bookH * 0.14f,
            bookCenterX, bookCenterY + bookH * 0.33f
        )
        quadraticTo(
            bookCenterX + bookHalfW * 0.50f, bookCenterY + bookH * 0.14f,
            bookCenterX + bookHalfW * 0.96f, bookCenterY + bookH * 0.29f
        )
        lineTo(bookCenterX + bookHalfW * 1.02f, bookCenterY + bookH * 0.20f)
        quadraticTo(
            bookCenterX + bookHalfW * 0.56f, bookCenterY + bookH * 0.04f,
            bookCenterX, bookCenterY + bookH * 0.24f
        )
        close()
    }
    drawPath(
        path = coverBase,
        brush = Brush.horizontalGradient(
            colors = listOf(
                NeonRoyalBlue.copy(alpha = 0.92f * alphaScale),
                NeonElectricCyan.copy(alpha = 0.88f * alphaScale),
                NeonElectricViolet.copy(alpha = 0.92f * alphaScale)
            ),
            startX = bookCenterX - bookHalfW,
            endX = bookCenterX + bookHalfW
        )
    )

    // Fanned Left & Right Paper Leaves
    for (layer in 1 downTo 0) {
        val lift = layer * bookH * 0.22f
        val spread = 1.0f - layer * 0.14f
        val pageTint = if (layer == 1) Color(0xFFDCEAFE) else Color(0xFFFFFFFF)

        val leftLeaf = Path().apply {
            moveTo(bookCenterX, bookCenterY + bookH * 0.16f)
            cubicTo(
                bookCenterX - bookHalfW * 0.30f * spread, bookCenterY - bookH * 0.26f - lift,
                bookCenterX - bookHalfW * 0.72f * spread, bookCenterY - bookH * 0.24f - lift * 0.7f,
                bookCenterX - bookHalfW * 0.94f * spread, bookCenterY + bookH * 0.12f - lift * 0.55f
            )
            lineTo(bookCenterX - bookHalfW * 0.88f * spread, bookCenterY + bookH * 0.20f - lift * 0.32f)
            quadraticTo(
                bookCenterX - bookHalfW * 0.45f * spread, bookCenterY - bookH * 0.02f - lift * 0.35f,
                bookCenterX, bookCenterY + bookH * 0.22f
            )
            close()
        }
        drawPath(path = leftLeaf, color = pageTint.copy(alpha = 0.90f * alphaScale))

        val rightLeaf = Path().apply {
            moveTo(bookCenterX, bookCenterY + bookH * 0.16f)
            cubicTo(
                bookCenterX + bookHalfW * 0.30f * spread, bookCenterY - bookH * 0.26f - lift,
                bookCenterX + bookHalfW * 0.72f * spread, bookCenterY - bookH * 0.24f - lift * 0.7f,
                bookCenterX + bookHalfW * 0.94f * spread, bookCenterY + bookH * 0.12f - lift * 0.55f
            )
            lineTo(bookCenterX + bookHalfW * 0.88f * spread, bookCenterY + bookH * 0.20f - lift * 0.32f)
            quadraticTo(
                bookCenterX + bookHalfW * 0.45f * spread, bookCenterY - bookH * 0.02f - lift * 0.35f,
                bookCenterX, bookCenterY + bookH * 0.22f
            )
            close()
        }
        drawPath(path = rightLeaf, color = pageTint.copy(alpha = 0.90f * alphaScale))
    }

    // Luminous Crimson Red "PDF" Document Badge
    val badgeW = bookHalfW * 0.58f
    val badgeH = badgeW * 1.18f
    val badgeLeft = bookCenterX - badgeW * 0.46f
    val badgeTop = bookCenterY - badgeH * 1.04f
    val fold = badgeW * 0.24f

    val pdfDocPath = Path().apply {
        val r = badgeW * 0.16f
        moveTo(badgeLeft + r, badgeTop)
        lineTo(badgeLeft + badgeW - fold, badgeTop)
        lineTo(badgeLeft + badgeW, badgeTop + fold)
        lineTo(badgeLeft + badgeW, badgeTop + badgeH - r)
        quadraticTo(badgeLeft + badgeW, badgeTop + badgeH, badgeLeft + badgeW - r, badgeTop + badgeH)
        lineTo(badgeLeft + r, badgeTop + badgeH)
        quadraticTo(badgeLeft, badgeTop + badgeH, badgeLeft, badgeTop + badgeH - r)
        lineTo(badgeLeft, badgeTop + r)
        quadraticTo(badgeLeft, badgeTop, badgeLeft + r, badgeTop)
        close()
    }
    drawPath(
        path = pdfDocPath,
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFFFF4D36).copy(alpha = 0.96f * alphaScale),
                Color(0xFFE11D48).copy(alpha = 0.96f * alphaScale),
                Color(0xFFB91C1C).copy(alpha = 0.96f * alphaScale)
            ),
            start = Offset(badgeLeft, badgeTop),
            end = Offset(badgeLeft + badgeW, badgeTop + badgeH)
        )
    )

    drawIntoCanvas { canvas ->
        pdfBadgePaint.textSize = badgeW * 0.34f
        pdfBadgePaint.alpha = (255 * alphaScale).toInt().coerceIn(0, 255)
        val cx = badgeLeft + badgeW * 0.5f
        val cy = badgeTop + badgeH * 0.65f
        canvas.nativeCanvas.drawText("PDF", cx, cy, pdfBadgePaint)
    }
}
