package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.display.LocalRefreshRateBooster
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Animated V-Shaped 3D Hardcover Book Launch Splash:
 * Act 1: Hardcover book smoothly opens into a sculpted 3D V-shape on launch.
 * Act 2: Multiple parchment pages cascade-flip from right to left with realistic upward paper arch,
 *        transferring thickness from the right page stack to the left stack.
 * Act 3: After the final page turns, the book smoothly closes shut and dissolves into the Home Page.
 */
@Composable
fun FolioBookSplashOverlay(
    onPlayPageFlipSound: () -> Unit,
    onFinished: () -> Unit
) {
    val boostRefreshRate = LocalRefreshRateBooster.current
    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.35f

    // Normalized choreography drivers
    val openProgress = remember { Animatable(0f) }   // 0 = closed upright book -> 1 = full V-shape open
    val flipProgress = remember { Animatable(0f) }   // 0..1 cascades 5 full page turns across the V-book
    val closeProgress = remember { Animatable(0f) }  // 0 = full V-shape open -> 1 = closed book before Home
    val exitFade = remember { Animatable(1f) }       // 1 -> 0 smooth dissolve into Home Page

    val bookEase = remember { CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f) }
    val closeEase = remember { CubicBezierEasing(0.42f, 0.0f, 0.22f, 1.0f) }

    LaunchedEffect(Unit) {
        boostRefreshRate()
        delay(80L)

        // ACT 1: Book opens gracefully into V-shape
        openProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 480, easing = bookEase)
        )

        // ACT 2: Pages flip smoothly across the V-shaped book (with gentle paper sound)
        boostRefreshRate()
        onPlayPageFlipSound()
        flipProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 980, easing = FastOutSlowInEasing)
        )

        // Brief settled beat after last page lands
        delay(70L)

        // ACT 3: Book closes cleanly shut before revealing Home Page
        boostRefreshRate()
        closeProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 420, easing = closeEase)
        )

        delay(80L)

        // Smooth dissolve into Folio Home Page
        exitFade.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
        )
        onFinished()
    }

    val bgOuter = if (isDarkTheme) Color(0xFF0E0E11) else Color(0xFFFAF6EE)
    val bgCenter = if (isDarkTheme) Color(0xFF1E1A16) else Color(0xFFFFFDF8)
    val titleColor = if (isDarkTheme) Color(0xFFF5F5F4) else Color(0xFF1C1917)
    val subtitleColor = if (isDarkTheme) Color(0xFFA8A29E) else Color(0xFF78716C)

    val openVal = openProgress.value
    val flipVal = flipProgress.value
    val closeVal = closeProgress.value
    val fadeVal = exitFade.value

    // Effective V-openness factor: 0 (closed) -> 1 (wide open V) -> 0 (closed shut)
    val vOpenAmount = (openVal * (1f - closeVal)).coerceIn(0f, 1f)
    val exitScale = 1f + (1f - fadeVal) * 0.06f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = fadeVal
                scaleX = exitScale
                scaleY = exitScale
            }
            .background(
                Brush.radialGradient(
                    colors = listOf(bgCenter, bgOuter)
                )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { onFinished() }
            )
            .testTag("folio_book_splash_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // 3D V-Shaped Hardcover Book & Turning Pages Canvas
            Canvas(
                modifier = Modifier.size(width = 300.dp, height = 220.dp)
            ) {
                drawVShapedAnimatedBook(
                    vOpenAmount = vOpenAmount,
                    openPhase = openVal,
                    flipPhase = flipVal,
                    closePhase = closeVal,
                    isDarkTheme = isDarkTheme
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Subtle Editorial Wordmark (fades in as book opens, stays crisp as it closes)
            Text(
                text = "Folio",
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
                color = titleColor.copy(alpha = (openVal * 0.96f).coerceIn(0.25f, 1f))
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = when {
                    closeVal > 0.25f -> "Ready to Read"
                    flipVal > 0.05f -> "Opening Your Library…"
                    else -> "PDF Studio & Reader"
                },
                style = MaterialTheme.typography.labelMedium,
                color = subtitleColor.copy(alpha = (openVal * 0.85f).coerceIn(0.15f, 0.9f)),
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

private fun DrawScope.drawVShapedAnimatedBook(
    vOpenAmount: Float,
    openPhase: Float,
    flipPhase: Float,
    closePhase: Float,
    isDarkTheme: Boolean
) {
    val cx = size.width * 0.5f
    val spineBottomY = size.height * 0.78f
    val halfCoverLen = size.width * 0.37f
    val coverPerspectiveRise = size.height * 0.17f  // V-shape upward tilt angle of the open book
    val bookDepthY = size.height * 0.34f           // 3D foreshortened top-to-bottom depth of pages

    // Rich Leather & Warm Paper Palette
    val coverPrimary = Color(0xFFEA580C)       // Folio Burnt Orange leather
    val coverDeep = Color(0xFF9A3412)          // Deep terracotta underside
    val coverSpine = Color(0xFF7C2D12)         // Spine binding leather
    val goldTrim = Color(0xFFF59E0B)           // Warm gold foil accent
    val paperLight = Color(0xFFFFFDF7)         // Bright parchment top
    val paperCream = Color(0xFFF6EFE2)         // Warm cream mid-page
    val paperEdge = Color(0xFFE2D6C0)          // Stacked page edges
    val lineInk = Color(0xFFB8A992)            // Delicate miniature text lines

    // 1. Soft Ambient Ground Shadow (expands smoothly as book opens into V-shape)
    val shadowW = halfCoverLen * (0.55f + vOpenAmount * 1.55f)
    val shadowH = 22.dp.toPx() * (0.75f + vOpenAmount * 0.35f)
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.Black.copy(alpha = if (isDarkTheme) 0.52f else 0.18f),
                Color.Transparent
            ),
            center = Offset(cx, spineBottomY + 14.dp.toPx()),
            radius = shadowW.coerceAtLeast(30f)
        ),
        topLeft = Offset(cx - shadowW, spineBottomY + 2.dp.toPx()),
        size = Size(shadowW * 2f, shadowH * 1.5f)
    )

    // Angle of the left and right wings of the V-shape:
    // Closed (vOpenAmount=0): wings fold upward nearly vertical together.
    // Open (vOpenAmount=1): wings spread wide into a classic V-shaped open book (~24° rise above horizontal).
    val spreadAngleRad = (0.10f + vOpenAmount * 1.12f) // radians from vertical center (0 = closed vertical, ~1.22 rad = classic V!)
    val sinA = sin(spreadAngleRad)
    val cosA = cos(spreadAngleRad)

    // Spine center bottom & back-top edge (3D perspective)
    val spineFront = Offset(cx, spineBottomY)
    val spineBack = Offset(cx, spineBottomY - bookDepthY * (0.68f + 0.32f * vOpenAmount))

    // Left & Right V-wing outer tips (front & back corners)
    // When closing after all pages flipped, book folds smoothly toward the left/center hardcover
    val closeBias = closePhase * 0.12f
    val leftFront = Offset(
        cx - halfCoverLen * sinA * (1f - closeBias),
        spineFront.y - halfCoverLen * cosA * 0.72f - coverPerspectiveRise * vOpenAmount * 0.25f
    )
    val leftBack = Offset(
        leftFront.x + halfCoverLen * 0.08f * vOpenAmount,
        leftFront.y - bookDepthY * (0.78f + 0.16f * vOpenAmount)
    )

    val rightFront = Offset(
        cx + halfCoverLen * sinA * (1f - closeBias),
        spineFront.y - halfCoverLen * cosA * 0.72f - coverPerspectiveRise * vOpenAmount * 0.25f
    )
    val rightBack = Offset(
        rightFront.x - halfCoverLen * 0.08f * vOpenAmount,
        rightFront.y - bookDepthY * (0.78f + 0.16f * vOpenAmount)
    )

    // 2. Hardcover V-Boards (Left & Right Leather Covers)
    val coverThickness = 7.dp.toPx()
    val leftCoverPath = Path().apply {
        moveTo(spineFront.x, spineFront.y + coverThickness)
        lineTo(leftFront.x - 4.dp.toPx() * vOpenAmount, leftFront.y + coverThickness)
        lineTo(leftBack.x - 4.dp.toPx() * vOpenAmount, leftBack.y)
        lineTo(spineBack.x, spineBack.y)
        close()
    }
    val rightCoverPath = Path().apply {
        moveTo(spineFront.x, spineFront.y + coverThickness)
        lineTo(rightFront.x + 4.dp.toPx() * vOpenAmount, rightFront.y + coverThickness)
        lineTo(rightBack.x + 4.dp.toPx() * vOpenAmount, rightBack.y)
        lineTo(spineBack.x, spineBack.y)
        close()
    }

    drawPath(
        path = leftCoverPath,
        brush = Brush.linearGradient(
            colors = listOf(coverPrimary, coverDeep),
            start = leftBack,
            end = spineFront
        )
    )
    drawPath(
        path = rightCoverPath,
        brush = Brush.linearGradient(
            colors = listOf(coverDeep, coverPrimary),
            start = spineFront,
            end = rightBack
        )
    )

    // Subtle Gold Foil Cover Rim
    drawLine(
        color = goldTrim.copy(alpha = 0.75f),
        start = Offset(leftFront.x - 4.dp.toPx() * vOpenAmount, leftFront.y + coverThickness),
        end = Offset(spineFront.x, spineFront.y + coverThickness),
        strokeWidth = 2.dp.toPx(),
        cap = StrokeCap.Round
    )
    drawLine(
        color = goldTrim.copy(alpha = 0.75f),
        start = Offset(spineFront.x, spineFront.y + coverThickness),
        end = Offset(rightFront.x + 4.dp.toPx() * vOpenAmount, rightFront.y + coverThickness),
        strokeWidth = 2.dp.toPx(),
        cap = StrokeCap.Round
    )

    // 3. Stacked Parchment Page Blocks (Right stack shrinks & Left stack grows as pages flip!)
    val maxStackThickness = 15.dp.toPx() * (0.45f + 0.55f * vOpenAmount)
    val leftStackRatio = (0.18f + flipPhase * 0.68f).coerceIn(0.15f, 0.88f)
    val rightStackRatio = (0.86f - flipPhase * 0.68f).coerceIn(0.15f, 0.88f)
    val leftStackH = maxStackThickness * leftStackRatio
    val rightStackH = maxStackThickness * rightStackRatio

    // Left Page Block Side Edge (shows layered sheets thickness)
    if (vOpenAmount > 0.04f) {
        val leftBlockEdge = Path().apply {
            moveTo(spineFront.x, spineFront.y)
            lineTo(leftFront.x, leftFront.y)
            lineTo(leftFront.x, leftFront.y - leftStackH)
            lineTo(spineFront.x, spineFront.y - leftStackH * 0.45f)
            close()
        }
        drawPath(leftBlockEdge, color = paperEdge)

        // Right Page Block Side Edge
        val rightBlockEdge = Path().apply {
            moveTo(spineFront.x, spineFront.y)
            lineTo(rightFront.x, rightFront.y)
            lineTo(rightFront.x, rightFront.y - rightStackH)
            lineTo(spineFront.x, spineFront.y - rightStackH * 0.45f)
            close()
        }
        drawPath(rightBlockEdge, color = paperEdge)

        // Left Open Top Page Surface (slightly curved into the spine gutter!)
        val leftTopFront = Offset(leftFront.x, leftFront.y - leftStackH)
        val leftTopBack = Offset(leftBack.x, leftBack.y - leftStackH * 0.65f)
        val spineTopFront = Offset(spineFront.x, spineFront.y - minOf(leftStackH, rightStackH) * 0.35f)
        val spineTopBack = Offset(spineBack.x, spineBack.y - minOf(leftStackH, rightStackH) * 0.25f)

        val leftPageSurface = Path().apply {
            moveTo(spineTopFront.x, spineTopFront.y)
            quadraticTo(
                (spineTopFront.x + leftTopFront.x) * 0.5f,
                (spineTopFront.y + leftTopFront.y) * 0.5f - 8.dp.toPx() * vOpenAmount,
                leftTopFront.x,
                leftTopFront.y
            )
            lineTo(leftTopBack.x, leftTopBack.y)
            quadraticTo(
                (spineTopBack.x + leftTopBack.x) * 0.5f,
                (spineTopBack.y + leftTopBack.y) * 0.5f - 7.dp.toPx() * vOpenAmount,
                spineTopBack.x,
                spineTopBack.y
            )
            close()
        }
        drawPath(
            path = leftPageSurface,
            brush = Brush.horizontalGradient(
                colors = listOf(paperLight, paperCream, Color(0xFFE5DAC7)),
                startX = leftTopFront.x,
                endX = spineTopFront.x
            )
        )

        // Right Open Top Page Surface
        val rightTopFront = Offset(rightFront.x, rightFront.y - rightStackH)
        val rightTopBack = Offset(rightBack.x, rightBack.y - rightStackH * 0.65f)
        val rightPageSurface = Path().apply {
            moveTo(spineTopFront.x, spineTopFront.y)
            quadraticTo(
                (spineTopFront.x + rightTopFront.x) * 0.5f,
                (spineTopFront.y + rightTopFront.y) * 0.5f - 8.dp.toPx() * vOpenAmount,
                rightTopFront.x,
                rightTopFront.y
            )
            lineTo(rightTopBack.x, rightTopBack.y)
            quadraticTo(
                (spineTopBack.x + rightTopBack.x) * 0.5f,
                (spineTopBack.y + rightTopBack.y) * 0.5f - 7.dp.toPx() * vOpenAmount,
                spineTopBack.x,
                spineTopBack.y
            )
            close()
        }
        drawPath(
            path = rightPageSurface,
            brush = Brush.horizontalGradient(
                colors = listOf(Color(0xFFE5DAC7), paperCream, paperLight),
                startX = spineTopFront.x,
                endX = rightTopFront.x
            )
        )

        // Delicate Miniature Typography Lines on Open Spread Pages
        if (vOpenAmount > 0.35f) {
            val lineAlpha = ((vOpenAmount - 0.35f) / 0.65f) * 0.55f
            for (row in 1..4) {
                val frac = row / 5.4f
                val lStart = lerpOffset(spineTopBack, spineTopFront, frac)
                val lEnd = lerpOffset(leftTopBack, leftTopFront, frac)
                drawLine(
                    color = lineInk.copy(alpha = lineAlpha),
                    start = lerpOffset(lStart, lEnd, 0.18f),
                    end = lerpOffset(lStart, lEnd, if (row == 4) 0.62f else 0.84f),
                    strokeWidth = 1.6.dp.toPx(),
                    cap = StrokeCap.Round
                )

                val rStart = lerpOffset(spineTopBack, spineTopFront, frac)
                val rEnd = lerpOffset(rightTopBack, rightTopFront, frac)
                drawLine(
                    color = lineInk.copy(alpha = lineAlpha),
                    start = lerpOffset(rStart, rEnd, 0.18f),
                    end = lerpOffset(rStart, rEnd, if (row == 4) 0.58f else 0.82f),
                    strokeWidth = 1.6.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        // 4. 5 Cascading 3D Turning Pages Arching Smoothly from Right Wing -> Left Wing!
        if (flipPhase > 0.001f && flipPhase < 0.999f && vOpenAmount > 0.4f) {
            val totalTurningPages = 5
            val pageSpan = 0.40f // Overlapping cascade so 2 pages flutter gracefully together
            val pageStride = (1f - pageSpan) / (totalTurningPages - 1).coerceAtLeast(1)

            // Draw turning pages in z-order (pages further along on left side drawn behind incoming ones)
            for (i in 0 until totalTurningPages) {
                val startT = i * pageStride
                val rawT = ((flipPhase - startT) / pageSpan).coerceIn(0f, 1f)
                if (rawT <= 0.005f || rawT >= 0.995f) continue

                // Smooth S-curve acceleration for natural crisp paper flick
                val t = rawT * rawT * (3f - 2f * rawT)
                val theta = t * PI.toFloat() // 0 (right) -> PI/2 (upright arch) -> PI (left)

                val pageRadiusX = halfCoverLen * sinA * 0.96f
                val liftArchY = sin(theta) * (halfCoverLen * 0.68f)
                val sweepX = cos(theta) * pageRadiusX
                val vWingLift = (1f - sin(theta)) * (halfCoverLen * cosA * 0.68f)

                val tipFront = Offset(
                    cx + sweepX,
                    spineTopFront.y - liftArchY - vWingLift - 8.dp.toPx()
                )
                val tipBack = Offset(
                    cx + sweepX * 0.92f,
                    spineTopBack.y - liftArchY * 0.92f - vWingLift - 6.dp.toPx()
                )

                // Control points create the silky curved paper billow!
                val billowDir = sin(theta) * 20.dp.toPx()
                val ctrlFront = Offset(
                    (spineTopFront.x + tipFront.x) * 0.5f + cos(theta) * 10.dp.toPx(),
                    (spineTopFront.y + tipFront.y) * 0.5f - billowDir
                )
                val ctrlBack = Offset(
                    (spineTopBack.x + tipBack.x) * 0.5f + cos(theta) * 10.dp.toPx(),
                    (spineTopBack.y + tipBack.y) * 0.5f - billowDir * 0.85f
                )

                val sheetPath = Path().apply {
                    moveTo(spineTopFront.x, spineTopFront.y)
                    quadraticTo(ctrlFront.x, ctrlFront.y, tipFront.x, tipFront.y)
                    lineTo(tipBack.x, tipBack.y)
                    quadraticTo(ctrlBack.x, ctrlBack.y, spineTopBack.x, spineTopBack.y)
                    close()
                }

                // Dynamic warm lighting across turning sheet: brighter at apex, warm shadow near spine
                val sheetShade = (0.93f + 0.07f * sin(theta))
                val sheetHighlight = Color(
                    red = (1f * sheetShade).coerceIn(0f, 1f),
                    green = (0.985f * sheetShade).coerceIn(0f, 1f),
                    blue = (0.955f * sheetShade).coerceIn(0f, 1f),
                    alpha = 0.98f
                )
                val sheetSpineShade = Color(0xFFE7DAC4)

                drawPath(
                    path = sheetPath,
                    brush = Brush.linearGradient(
                        colors = listOf(sheetSpineShade, sheetHighlight),
                        start = spineTopFront,
                        end = tipFront
                    )
                )
                drawPath(
                    path = sheetPath,
                    color = Color(0xFFD6C7AE).copy(alpha = 0.8f),
                    style = Stroke(width = 1.1.dp.toPx(), join = StrokeJoin.Round)
                )

                // Subtle printed text lines bending along the turning sheet
                val lineFade = (1f - kotlin.math.abs(cos(theta)) * 0.35f) * 0.42f
                for (r in 1..3) {
                    val f = r / 4.2f
                    val sPt = lerpOffset(spineTopBack, spineTopFront, f)
                    val ePt = lerpOffset(tipBack, tipFront, f)
                    drawLine(
                        color = lineInk.copy(alpha = lineFade),
                        start = lerpOffset(sPt, ePt, 0.22f),
                        end = lerpOffset(sPt, ePt, 0.78f),
                        strokeWidth = 1.3.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    } else {
        // Closed Hardcover Book State (Start of Act 1 & End of Act 3 before Home Page!)
        val closedW = 28.dp.toPx()
        val closedH = halfCoverLen * 0.92f
        val closedRect = Path().apply {
            moveTo(cx - closedW * 0.5f, spineFront.y + coverThickness)
            lineTo(cx + closedW * 0.5f, spineFront.y + coverThickness)
            lineTo(cx + closedW * 0.5f, spineFront.y - closedH)
            lineTo(cx - closedW * 0.5f, spineFront.y - closedH)
            close()
        }
        drawPath(
            path = closedRect,
            brush = Brush.horizontalGradient(
                colors = listOf(coverSpine, coverPrimary, coverDeep),
                startX = cx - closedW * 0.5f,
                endX = cx + closedW * 0.5f
            )
        )
        // Gold Spine Emblem Band on Closed Book
        drawLine(
            color = goldTrim,
            start = Offset(cx - closedW * 0.32f, spineFront.y - closedH * 0.76f),
            end = Offset(cx + closedW * 0.32f, spineFront.y - closedH * 0.76f),
            strokeWidth = 2.5.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = goldTrim,
            start = Offset(cx - closedW * 0.32f, spineFront.y - closedH * 0.18f),
            end = Offset(cx + closedW * 0.32f, spineFront.y - closedH * 0.18f),
            strokeWidth = 2.5.dp.toPx(),
            cap = StrokeCap.Round
        )
    }

    // 5. Gold Silk Bookmark Ribbon & Rounded Leather Spine Cap at Bottom V-Vertex
    val ribbonPath = Path().apply {
        moveTo(cx - 3.dp.toPx(), spineFront.y + 4.dp.toPx())
        lineTo(cx + 3.dp.toPx(), spineFront.y + 4.dp.toPx())
        lineTo(cx + 3.dp.toPx(), spineFront.y + 18.dp.toPx() + 4.dp.toPx() * vOpenAmount)
        lineTo(cx, spineFront.y + 14.dp.toPx() + 4.dp.toPx() * vOpenAmount)
        lineTo(cx - 3.dp.toPx(), spineFront.y + 18.dp.toPx() + 4.dp.toPx() * vOpenAmount)
        close()
    }
    drawPath(ribbonPath, color = goldTrim)

    // Spine Hinge Joint
    drawCircle(
        color = coverSpine,
        radius = 7.dp.toPx(),
        center = Offset(cx, spineFront.y + coverThickness * 0.6f)
    )
    drawCircle(
        color = goldTrim.copy(alpha = 0.85f),
        radius = 2.6.dp.toPx(),
        center = Offset(cx, spineFront.y + coverThickness * 0.6f)
    )
}

private fun lerpOffset(a: Offset, b: Offset, t: Float): Offset {
    return Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)
}
