package com.example.ui.screens

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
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
 * Full-screen cosmic luminous backdrop shared across the Dashboard and every non-reader tab/screen.
 * Features:
 * - Multi-color cosmic sapphire/aurora ambient depth
 * - Continuously animated top & bottom multi-color glowing neon wave ribbons with traveling light pulses
 * - Top-right luminous 3D open book + glowing crimson PDF badge + gently floating translucent document pages
 */
@Composable
fun DashboardNeonBackdrop(
    themeMode: FolioThemeMode,
    showProminentBookArt: Boolean = true,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "folio_neon_backdrop")

    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "neon_wave_phase"
    )

    val shimmerSweep by infiniteTransition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "neon_shimmer_sweep"
    )

    val floatPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "book_float_phase"
    )

    val pdfBadgePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isFakeBoldText = true
        }
    }

    val isDark = themeMode.isDark

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val breath = 0.88f + 0.12f * sin(floatPhase)

        // 1. Base Background Gradient + Vibrant Multi-Color Ambient Aurora Orbs
        if (isDark) {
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
            drawRect(
                brush = Brush.verticalGradient(colors = baseColors),
                size = size
            )

            // Upper-left deep cyan-teal aurora wash
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        NeonElectricCyan.copy(alpha = 0.24f * breath),
                        NeonRoyalBlue.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.14f, h * 0.08f),
                    radius = w * 0.82f
                ),
                radius = w * 0.82f,
                center = Offset(w * 0.14f, h * 0.08f)
            )

            // Upper-right royal sapphire -> violet -> magenta aurora glow behind the book
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        NeonElectricViolet.copy(alpha = 0.34f * breath),
                        NeonRoyalBlue.copy(alpha = 0.24f),
                        NeonHotMagenta.copy(alpha = 0.10f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.82f, h * 0.14f),
                    radius = w * 0.78f
                ),
                radius = w * 0.78f,
                center = Offset(w * 0.82f, h * 0.14f)
            )

            // Mid-left emerald/aqua subtle color accent
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        NeonEmerald.copy(alpha = 0.12f),
                        NeonAquaMint.copy(alpha = 0.06f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.05f, h * 0.44f),
                    radius = w * 0.60f
                ),
                radius = w * 0.60f,
                center = Offset(w * 0.05f, h * 0.44f)
            )

            // Mid-right fiery coral/magenta subtle color accent
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        NeonHotMagenta.copy(alpha = 0.11f),
                        NeonCoralOrange.copy(alpha = 0.05f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.96f, h * 0.58f),
                    radius = w * 0.56f
                ),
                radius = w * 0.56f,
                center = Offset(w * 0.96f, h * 0.58f)
            )

            // Bottom horizon dual cyan-to-magenta neon aurora glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        NeonElectricCyan.copy(alpha = 0.28f * breath),
                        NeonRoyalBlue.copy(alpha = 0.16f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.22f, h * 0.87f),
                    radius = w * 0.72f
                ),
                radius = w * 0.72f,
                center = Offset(w * 0.22f, h * 0.87f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        NeonHotMagenta.copy(alpha = 0.26f * breath),
                        NeonElectricViolet.copy(alpha = 0.20f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.84f, h * 0.86f),
                    radius = w * 0.68f
                ),
                radius = w * 0.68f,
                center = Offset(w * 0.84f, h * 0.86f)
            )
        } else {
            // Light & Eye-Relax themes: preserve soothing base + subtle radiant colorful aurora edges
            drawRect(color = themeMode.previewBg, size = size)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        themeMode.previewAccent.copy(alpha = 0.16f * breath),
                        NeonElectricCyan.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.84f, h * 0.12f),
                    radius = w * 0.78f
                ),
                radius = w * 0.78f,
                center = Offset(w * 0.84f, h * 0.12f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        NeonElectricViolet.copy(alpha = 0.10f * breath),
                        NeonHotMagenta.copy(alpha = 0.06f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.18f, h * 0.88f),
                    radius = w * 0.72f
                ),
                radius = w * 0.72f,
                center = Offset(w * 0.18f, h * 0.88f)
            )
        }

        // 2. Animated TOP Glowing Neon Wave Ribbons (sweeping across header)
        val topIntensity = if (isDark) 1f else 0.55f
        drawAnimatedTopNeonRibbons(
            w = w,
            h = h,
            wavePhase = wavePhase,
            shimmerSweep = shimmerSweep,
            intensity = topIntensity
        )

        // 3. Top-Right Luminous Open 3D Book + Red PDF Badge + Floating Mini Pages
        val artAlpha = when {
            showProminentBookArt && isDark -> 0.96f
            showProminentBookArt && !isDark -> 0.42f
            isDark -> 0.34f
            else -> 0.18f
        }
        drawFloatingHeroBookAndPages(
            w = w,
            h = h,
            floatPhase = floatPhase,
            wavePhase = wavePhase,
            alphaScale = artAlpha,
            pdfBadgePaint = pdfBadgePaint
        )

        // 4. Subtle Cosmic Sparkle Dust (dark themes)
        if (isDark) {
            drawCosmicSparkles(w = w, h = h, floatPhase = floatPhase)
        }

        // 5. Animated BOTTOM Glowing Multi-Color Neon Wave Ribbons (above bottom bar)
        val bottomIntensity = if (isDark) 1f else 0.62f
        drawAnimatedBottomNeonRibbons(
            w = w,
            h = h,
            wavePhase = wavePhase,
            shimmerSweep = shimmerSweep,
            intensity = bottomIntensity
        )
    }
}

private fun DrawScope.drawAnimatedTopNeonRibbons(
    w: Float,
    h: Float,
    wavePhase: Float,
    shimmerSweep: Float,
    intensity: Float
) {
    val topAnchorY = h * 0.115f
    val ribbonSpan = h * 0.082f

    // Ribbon 1: Sweeping Cyan -> Electric Blue -> Violet -> Hot Magenta main top wave
    val path1 = buildNeonWavePath(
        w = w,
        startY = topAnchorY - ribbonSpan * 0.25f,
        endY = topAnchorY + ribbonSpan * 0.62f,
        amplitude = h * 0.022f,
        frequency = 1.65f,
        phase = wavePhase
    )
    drawGlowingNeonRibbon(
        path = path1,
        colors = listOf(
            NeonElectricCyan.copy(alpha = 0.95f * intensity),
            NeonRoyalBlue.copy(alpha = 0.95f * intensity),
            NeonElectricViolet.copy(alpha = 0.95f * intensity),
            NeonHotMagenta.copy(alpha = 0.90f * intensity)
        ),
        shimmerSweep = shimmerSweep,
        w = w,
        coreWidth = 3.2f,
        glowWidth = 22f,
        intensity = intensity
    )

    // Ribbon 2: Secondary counter-flowing Emerald Aqua -> Cyan -> Coral highlight thread
    val path2 = buildNeonWavePath(
        w = w,
        startY = topAnchorY + ribbonSpan * 0.10f,
        endY = topAnchorY + ribbonSpan * 0.95f,
        amplitude = h * 0.017f,
        frequency = 2.15f,
        phase = -wavePhase * 1.15f + 1.1f
    )
    drawGlowingNeonRibbon(
        path = path2,
        colors = listOf(
            NeonAquaMint.copy(alpha = 0.85f * intensity),
            NeonElectricCyan.copy(alpha = 0.95f * intensity),
            NeonElectricViolet.copy(alpha = 0.85f * intensity),
            NeonCoralOrange.copy(alpha = 0.72f * intensity)
        ),
        shimmerSweep = 1f - shimmerSweep,
        w = w,
        coreWidth = 2.2f,
        glowWidth = 14f,
        intensity = intensity * 0.88f
    )

    // Ribbon 3: Upper curved cosmic arc from top-center sweeping down-left
    val arcPath = Path().apply {
        val drift = sin(wavePhase) * 14f
        moveTo(w * 0.56f, -12f)
        cubicTo(
            w * 0.44f, h * 0.045f + drift,
            w * 0.20f, h * 0.10f - drift * 0.6f,
            -24f, h * 0.135f
        )
    }
    drawPath(
        path = arcPath,
        brush = Brush.linearGradient(
            colors = listOf(
                NeonElectricCyan.copy(alpha = 0.30f * intensity),
                NeonRoyalBlue.copy(alpha = 0.22f * intensity),
                Color.Transparent
            ),
            start = Offset(w * 0.56f, 0f),
            end = Offset(0f, h * 0.14f)
        ),
        style = Stroke(width = 12f, cap = StrokeCap.Round)
    )
    drawPath(
        path = arcPath,
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.48f * intensity),
                NeonElectricCyan.copy(alpha = 0.65f * intensity),
                Color.Transparent
            ),
            start = Offset(w * 0.56f, 0f),
            end = Offset(0f, h * 0.14f)
        ),
        style = Stroke(width = 2.1f, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawAnimatedBottomNeonRibbons(
    w: Float,
    h: Float,
    wavePhase: Float,
    shimmerSweep: Float,
    intensity: Float
) {
    val baseY = h * 0.865f

    // Soft glowing mist band underneath the bottom neon ribbons
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.Transparent,
                NeonRoyalBlue.copy(alpha = 0.16f * intensity),
                NeonElectricViolet.copy(alpha = 0.22f * intensity),
                Color(0xFF040A1E).copy(alpha = 0.55f * intensity)
            ),
            startY = baseY - h * 0.08f,
            endY = h
        ),
        topLeft = Offset(0f, baseY - h * 0.08f),
        size = Size(w, h - (baseY - h * 0.08f))
    )

    // Primary thick electric cyan -> royal blue -> violet -> hot magenta wave
    val wave1 = buildNeonWavePath(
        w = w,
        startY = baseY + h * 0.015f,
        endY = baseY - h * 0.012f,
        amplitude = h * 0.022f,
        frequency = 1.45f,
        phase = wavePhase
    )
    drawGlowingNeonRibbon(
        path = wave1,
        colors = listOf(
            NeonElectricCyan.copy(alpha = 0.98f * intensity),
            NeonRoyalBlue.copy(alpha = 0.96f * intensity),
            NeonElectricViolet.copy(alpha = 0.98f * intensity),
            NeonHotMagenta.copy(alpha = 0.96f * intensity)
        ),
        shimmerSweep = shimmerSweep,
        w = w,
        coreWidth = 3.8f,
        glowWidth = 28f,
        intensity = intensity
    )

    // Secondary emerald-mint -> cyan -> coral intersecting silk ribbon
    val wave2 = buildNeonWavePath(
        w = w,
        startY = baseY + h * 0.032f,
        endY = baseY + h * 0.008f,
        amplitude = h * 0.018f,
        frequency = 2.0f,
        phase = -wavePhase * 1.25f + 1.8f
    )
    drawGlowingNeonRibbon(
        path = wave2,
        colors = listOf(
            NeonEmerald.copy(alpha = 0.82f * intensity),
            NeonElectricCyan.copy(alpha = 0.96f * intensity),
            NeonHotMagenta.copy(alpha = 0.90f * intensity),
            NeonCoralOrange.copy(alpha = 0.85f * intensity)
        ),
        shimmerSweep = 1.0f - shimmerSweep,
        w = w,
        coreWidth = 2.6f,
        glowWidth = 18f,
        intensity = intensity * 0.92f
    )

    // Fine white-cyan laser filament dancing right above the bottom nav bar
    val wave3 = buildNeonWavePath(
        w = w,
        startY = baseY + h * 0.045f,
        endY = baseY + h * 0.030f,
        amplitude = h * 0.011f,
        frequency = 2.55f,
        phase = wavePhase * 1.4f + 2.6f
    )
    drawGlowingNeonRibbon(
        path = wave3,
        colors = listOf(
            Color.White.copy(alpha = 0.72f * intensity),
            NeonAquaMint.copy(alpha = 0.85f * intensity),
            NeonElectricViolet.copy(alpha = 0.85f * intensity),
            Color.White.copy(alpha = 0.65f * intensity)
        ),
        shimmerSweep = (shimmerSweep + 0.45f) % 1.35f,
        w = w,
        coreWidth = 1.6f,
        glowWidth = 10f,
        intensity = intensity * 0.85f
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
    val steps = 36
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

private fun DrawScope.drawGlowingNeonRibbon(
    path: Path,
    colors: List<Color>,
    shimmerSweep: Float,
    w: Float,
    coreWidth: Float,
    glowWidth: Float,
    intensity: Float
) {
    val brush = Brush.horizontalGradient(colors = colors, startX = 0f, endX = w)

    // Layer 1: Wide outer atmospheric neon bloom
    drawPath(
        path = path,
        brush = brush,
        alpha = 0.22f * intensity,
        style = Stroke(width = glowWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )

    // Layer 2: Mid saturated glow
    drawPath(
        path = path,
        brush = brush,
        alpha = 0.52f * intensity,
        style = Stroke(width = glowWidth * 0.38f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )

    // Layer 3: Crisp luminous neon core
    drawPath(
        path = path,
        brush = brush,
        alpha = 0.96f * intensity,
        style = Stroke(width = coreWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )

    // Layer 4: Traveling white-hot energy pulse sweeping along the ribbon
    val pulseCenter = (w * shimmerSweep).coerceIn(-w * 0.2f, w * 1.2f)
    val pulseHalfWidth = w * 0.22f
    drawPath(
        path = path,
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color.Transparent,
                Color.White.copy(alpha = 0.85f * intensity),
                Color.Transparent
            ),
            startX = pulseCenter - pulseHalfWidth,
            endX = pulseCenter + pulseHalfWidth
        ),
        style = Stroke(width = coreWidth * 0.85f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

private fun DrawScope.drawFloatingHeroBookAndPages(
    w: Float,
    h: Float,
    floatPhase: Float,
    wavePhase: Float,
    alphaScale: Float,
    pdfBadgePaint: Paint
) {
    val bobY = sin(floatPhase) * 7.5f
    val bookCenterX = w * 0.735f
    val bookCenterY = h * 0.172f + bobY
    val bookHalfW = w * 0.23f
    val bookH = w * 0.145f

    // 1. Glowing luminous energy ring orbiting behind the open book
    val orbitPath = Path().apply {
        moveTo(bookCenterX - bookHalfW * 1.15f, bookCenterY + bookH * 0.05f)
        cubicTo(
            bookCenterX - bookHalfW * 0.9f, bookCenterY - bookH * 0.85f,
            bookCenterX + bookHalfW * 0.9f, bookCenterY - bookH * 0.72f,
            bookCenterX + bookHalfW * 1.12f, bookCenterY + bookH * 0.10f
        )
    }
    drawPath(
        path = orbitPath,
        brush = Brush.horizontalGradient(
            colors = listOf(
                NeonElectricCyan.copy(alpha = 0.45f * alphaScale),
                NeonElectricViolet.copy(alpha = 0.55f * alphaScale),
                NeonHotMagenta.copy(alpha = 0.42f * alphaScale)
            ),
            startX = bookCenterX - bookHalfW,
            endX = bookCenterX + bookHalfW
        ),
        style = Stroke(width = 7f, cap = StrokeCap.Round)
    )
    drawPath(
        path = orbitPath,
        color = Color.White.copy(alpha = 0.55f * alphaScale),
        style = Stroke(width = 1.6f, cap = StrokeCap.Round)
    )

    // 2. Radiant blue-cyan halo under the book spine
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                NeonElectricCyan.copy(alpha = 0.45f * alphaScale),
                NeonRoyalBlue.copy(alpha = 0.22f * alphaScale),
                Color.Transparent
            ),
            center = Offset(bookCenterX, bookCenterY - bookH * 0.08f),
            radius = bookHalfW * 1.15f
        ),
        radius = bookHalfW * 1.15f,
        center = Offset(bookCenterX, bookCenterY - bookH * 0.08f)
    )

    // 3. Floating translucent mini document cards around the open book
    val miniCards = listOf(
        Triple(Offset(bookCenterX - bookHalfW * 1.55f, bookCenterY - bookH * 0.34f + sin(floatPhase + 0.6f) * 5f), -11f, 0.82f),
        Triple(Offset(bookCenterX - bookHalfW * 1.12f, bookCenterY - bookH * 0.72f + cos(floatPhase) * 4.5f), -7f, 0.65f),
        Triple(Offset(bookCenterX - bookHalfW * 0.65f, bookCenterY - bookH * 0.92f + sin(floatPhase + 1.8f) * 6f), -9f, 1.0f),
        Triple(Offset(bookCenterX + bookHalfW * 0.82f, bookCenterY - bookH * 0.98f + cos(floatPhase + 1.1f) * 5.5f), 10f, 0.88f)
    )
    miniCards.forEach { (pos, deg, scale) ->
        val cardW = w * 0.052f * scale
        val cardH = cardW * 1.26f
        rotate(degrees = deg, pivot = pos) {
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF60A5FA).copy(alpha = 0.28f * alphaScale),
                        Color(0xFF1E3A8A).copy(alpha = 0.16f * alphaScale)
                    ),
                    startY = pos.y - cardH / 2f,
                    endY = pos.y + cardH / 2f
                ),
                topLeft = Offset(pos.x - cardW / 2f, pos.y - cardH / 2f),
                size = Size(cardW, cardH),
                cornerRadius = CornerRadius(5f, 5f)
            )
            drawRoundRect(
                color = NeonElectricCyan.copy(alpha = 0.48f * alphaScale),
                topLeft = Offset(pos.x - cardW / 2f, pos.y - cardH / 2f),
                size = Size(cardW, cardH),
                cornerRadius = CornerRadius(5f, 5f),
                style = Stroke(width = 1.4f)
            )
            // Tiny text lines inside floating document cards
            for (line in 0..2) {
                val ly = pos.y - cardH * 0.2f + line * (cardH * 0.2f)
                val lw = if (line == 2) cardW * 0.42f else cardW * 0.62f
                drawLine(
                    color = Color.White.copy(alpha = 0.48f * alphaScale),
                    start = Offset(pos.x - cardW * 0.31f, ly),
                    end = Offset(pos.x - cardW * 0.31f + lw, ly),
                    strokeWidth = 1.6f,
                    cap = StrokeCap.Round
                )
            }
        }
    }

    // 4. Open 3D Book Outer Royal-Blue/Violet Hardcover Base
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
                NeonRoyalBlue.copy(alpha = 0.95f * alphaScale),
                NeonElectricCyan.copy(alpha = 0.90f * alphaScale),
                NeonElectricViolet.copy(alpha = 0.95f * alphaScale)
            ),
            startX = bookCenterX - bookHalfW,
            endX = bookCenterX + bookHalfW
        )
    )

    // 5. Fanned Left & Right Illuminated Paper Pages (3 layered leaves per side)
    for (layer in 2 downTo 0) {
        val lift = layer * bookH * 0.16f + sin(wavePhase + layer * 0.5f) * 1.8f
        val spread = 1.0f - layer * 0.11f
        val pageTint = when (layer) {
            2 -> Color(0xFFDCEAFE)
            1 -> Color(0xFFEAF3FF)
            else -> Color(0xFFFFFFFF)
        }

        // Left page leaf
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
        drawPath(
            path = leftLeaf,
            brush = Brush.linearGradient(
                colors = listOf(
                    pageTint.copy(alpha = 0.94f * alphaScale),
                    Color(0xFF93C5FD).copy(alpha = 0.80f * alphaScale)
                ),
                start = Offset(bookCenterX - bookHalfW, bookCenterY - lift),
                end = Offset(bookCenterX, bookCenterY + bookH * 0.22f)
            )
        )

        // Right page leaf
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
        drawPath(
            path = rightLeaf,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFFC4B5FD).copy(alpha = 0.82f * alphaScale),
                    pageTint.copy(alpha = 0.94f * alphaScale)
                ),
                start = Offset(bookCenterX, bookCenterY + bookH * 0.22f),
                end = Offset(bookCenterX + bookHalfW, bookCenterY - lift)
            )
        )
    }

    // 6. Luminous Crimson Red "PDF" Document Badge rising from the open book spine
    val badgeW = bookHalfW * 0.58f
    val badgeH = badgeW * 1.18f
    val badgeLeft = bookCenterX - badgeW * 0.46f
    val badgeTop = bookCenterY - badgeH * 1.04f - bobY * 0.35f
    val fold = badgeW * 0.24f

    // Red aura glow behind PDF badge
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFF2D55).copy(alpha = 0.45f * alphaScale),
                Color(0xFFFF6B2C).copy(alpha = 0.18f * alphaScale),
                Color.Transparent
            ),
            center = Offset(badgeLeft + badgeW * 0.5f, badgeTop + badgeH * 0.5f),
            radius = badgeW * 1.25f
        ),
        radius = badgeW * 1.25f,
        center = Offset(badgeLeft + badgeW * 0.5f, badgeTop + badgeH * 0.5f)
    )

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
                Color(0xFFFF4D36).copy(alpha = 0.98f * alphaScale),
                Color(0xFFE11D48).copy(alpha = 0.98f * alphaScale),
                Color(0xFFB91C1C).copy(alpha = 0.98f * alphaScale)
            ),
            start = Offset(badgeLeft, badgeTop),
            end = Offset(badgeLeft + badgeW, badgeTop + badgeH)
        )
    )
    drawPath(
        path = pdfDocPath,
        color = Color.White.copy(alpha = 0.42f * alphaScale),
        style = Stroke(width = 1.6f)
    )

    // Folded top-right dog-ear corner
    val foldPath = Path().apply {
        moveTo(badgeLeft + badgeW - fold, badgeTop)
        lineTo(badgeLeft + badgeW - fold, badgeTop + fold)
        lineTo(badgeLeft + badgeW, badgeTop + fold)
        close()
    }
    drawPath(
        path = foldPath,
        color = Color(0xFFFFC1B8).copy(alpha = 0.92f * alphaScale)
    )

    // Crisp "PDF" text inside badge
    drawIntoCanvas { canvas ->
        pdfBadgePaint.textSize = badgeW * 0.34f
        pdfBadgePaint.alpha = (255 * alphaScale).toInt().coerceIn(0, 255)
        val cx = badgeLeft + badgeW * 0.5f
        val cy = badgeTop + badgeH * 0.65f
        canvas.nativeCanvas.drawText("PDF", cx, cy, pdfBadgePaint)
    }

    // Center glowing spine flare
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.85f * alphaScale),
                NeonElectricCyan.copy(alpha = 0.50f * alphaScale),
                Color.Transparent
            ),
            center = Offset(bookCenterX, bookCenterY + bookH * 0.14f),
            radius = bookHalfW * 0.36f
        ),
        radius = bookHalfW * 0.36f,
        center = Offset(bookCenterX, bookCenterY + bookH * 0.14f)
    )
}

private fun DrawScope.drawCosmicSparkles(
    w: Float,
    h: Float,
    floatPhase: Float
) {
    val stars = listOf(
        Triple(0.18f, 0.12f, 2.2f),
        Triple(0.46f, 0.15f, 2.6f),
        Triple(0.61f, 0.08f, 2.0f),
        Triple(0.89f, 0.09f, 2.8f),
        Triple(0.93f, 0.21f, 2.2f),
        Triple(0.12f, 0.84f, 2.4f),
        Triple(0.38f, 0.88f, 2.1f),
        Triple(0.72f, 0.85f, 2.7f),
        Triple(0.91f, 0.89f, 2.3f)
    )
    stars.forEachIndexed { idx, (fx, fy, radius) ->
        val twinkle = (0.35f + 0.65f * ((sin(floatPhase * 1.4f + idx * 1.3f) + 1f) * 0.5f))
        val tint = when (idx % 3) {
            0 -> NeonElectricCyan
            1 -> Color.White
            else -> NeonHotMagenta
        }
        drawCircle(
            color = tint.copy(alpha = twinkle * 0.72f),
            radius = radius,
            center = Offset(w * fx, h * fy)
        )
    }
}
