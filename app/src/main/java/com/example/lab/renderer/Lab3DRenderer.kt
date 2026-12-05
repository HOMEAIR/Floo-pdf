package com.example.lab.renderer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import com.example.lab.engine.StemLabsEngine
import com.example.lab.models.ChemistrySimulationResult
import com.example.lab.models.IctSimulationState
import com.example.lab.models.LogicGateKind
import com.example.lab.models.MathSurfaceGrid
import com.example.lab.models.RocketSimulationResult
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Decoupled 3D perspective camera projection & hardware-accelerated Canvas renderer.
 * Supports touch-orbit rotation/pitch gestures and degrades gracefully in [lowRamMode].
 */
data class Vec3D(val x: Float, val y: Float, val z: Float)

data class ProjectedPoint(val x: Float, val y: Float, val depth: Float, val visible: Boolean)

fun project3D(
    p: Vec3D,
    yawRad: Float,
    pitchRad: Float,
    scalePx: Float,
    center: Offset,
    cameraDistance: Float = 8.5f
): ProjectedPoint {
    val cosY = cos(yawRad)
    val sinY = sin(yawRad)
    val cosP = cos(pitchRad)
    val sinP = sin(pitchRad)

    // Rotate around Y (yaw)
    val x1 = p.x * cosY + p.z * sinY
    val z1 = -p.x * sinY + p.z * cosY
    // Rotate around X (pitch)
    val y2 = p.y * cosP - z1 * sinP
    val z2 = p.y * sinP + z1 * cosP

    val denom = (cameraDistance + z2).coerceAtLeast(0.75f)
    val persp = cameraDistance / denom
    return ProjectedPoint(
        x = center.x + x1 * scalePx * persp,
        y = center.y - y2 * scalePx * persp,
        depth = z2,
        visible = denom > 0.8f
    )
}

fun Modifier.orbit3DGesture(
    onOrbitDelta: (deltaYawRad: Float, deltaPitchRad: Float) -> Unit
): Modifier = this.pointerInput(Unit) {
    detectDragGestures { change, dragAmount ->
        change.consume()
        onOrbitDelta(dragAmount.x * 0.0085f, -dragAmount.y * 0.0085f)
    }
}

// ==================== 1. ROCKET 3D TRAJECTORY & PROPULSION RENDERER ====================

@Composable
fun Rocket3DCanvas(
    result: RocketSimulationResult?,
    playbackFraction: Float,
    yawRad: Float,
    pitchRad: Float,
    lowRamMode: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val starSeed = remember(lowRamMode) {
        val count = if (lowRamMode) 18 else 48
        List(count) { i ->
            val fx = ((i * 73 + 19) % 100) / 100f
            val fy = ((i * 41 + 7) % 72) / 100f
            fx to fy
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val center = Offset(w * 0.5f, h * 0.62f)
        val scale = min(w, h) * 0.14f

        // Deep aerospace backdrop gradient
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF040914), Color(0xFF0B172B), Color(0xFF142A48))
            )
        )

        // Background stars
        starSeed.forEachIndexed { idx, (sx, sy) ->
            drawCircle(
                color = Color.White.copy(alpha = if (idx % 3 == 0) 0.72f else 0.35f),
                radius = if (idx % 4 == 0) 2.2f else 1.3f,
                center = Offset(sx * w, sy * h)
            )
        }

        // Ground grid in 3D space
        val gridSpan = 4
        val gridAlpha = if (lowRamMode) 0.18f else 0.30f
        for (i in -gridSpan..gridSpan) {
            val a1 = project3D(Vec3D(i.toFloat(), -1.5f, -gridSpan.toFloat()), yawRad, pitchRad, scale, center)
            val a2 = project3D(Vec3D(i.toFloat(), -1.5f, gridSpan.toFloat()), yawRad, pitchRad, scale, center)
            val b1 = project3D(Vec3D(-gridSpan.toFloat(), -1.5f, i.toFloat()), yawRad, pitchRad, scale, center)
            val b2 = project3D(Vec3D(gridSpan.toFloat(), -1.5f, i.toFloat()), yawRad, pitchRad, scale, center)
            if (a1.visible && a2.visible) {
                drawLine(Color(0xFF38BDF8).copy(alpha = gridAlpha), Offset(a1.x, a1.y), Offset(a2.x, a2.y), strokeWidth = 1.4f)
            }
            if (b1.visible && b2.visible) {
                drawLine(Color(0xFF38BDF8).copy(alpha = gridAlpha), Offset(b1.x, b1.y), Offset(b2.x, b2.y), strokeWidth = 1.4f)
            }
        }

        val telemetry = result?.telemetry.orEmpty()
        if (telemetry.isEmpty()) return@Canvas

        val maxAlt = max(1_000.0, result?.apogeeAltitudeM ?: 1_000.0)
        val maxDown = max(1_000.0, result?.downrangeDistanceM ?: 1_000.0)
        val normScaleY = 4.2f / maxAlt.toFloat()
        val normScaleX = 3.8f / maxDown.toFloat()

        val activeIndex = ((telemetry.size - 1) * playbackFraction.coerceIn(0f, 1f)).toInt()
        val stride = if (lowRamMode) 3 else 1

        // Draw 3D trajectory ribbon up to activeIndex
        val path = Path()
        var started = false
        for (i in 0..activeIndex step stride) {
            val s = telemetry[i]
            val p3 = Vec3D(
                x = -1.8f + (s.downrangeX_m.toFloat() * normScaleX),
                y = -1.5f + (s.altitudeY_m.toFloat() * normScaleY),
                z = 0f
            )
            val proj = project3D(p3, yawRad, pitchRad, scale, center)
            if (proj.visible) {
                if (!started) {
                    path.moveTo(proj.x, proj.y)
                    started = true
                } else {
                    path.lineTo(proj.x, proj.y)
                }
            }
        }
        // Blend neighbouring telemetry samples so the rocket glides instead of hopping
        val exactIndex = (telemetry.size - 1) * playbackFraction.coerceIn(0f, 1f)
        val fromSample = telemetry[activeIndex]
        val toSample = telemetry[min(activeIndex + 1, telemetry.lastIndex)]
        val blend = (exactIndex - activeIndex).coerceIn(0f, 1f).toDouble()
        fun mix(a: Double, b: Double) = a + (b - a) * blend
        val activeSample = fromSample.copy(
            downrangeX_m = mix(fromSample.downrangeX_m, toSample.downrangeX_m),
            altitudeY_m = mix(fromSample.altitudeY_m, toSample.altitudeY_m),
            pitchDegFromHorizon = mix(fromSample.pitchDegFromHorizon, toSample.pitchDegFromHorizon)
        )
        val rocketBase3D = Vec3D(
            x = -1.8f + (activeSample.downrangeX_m.toFloat() * normScaleX),
            y = -1.5f + (activeSample.altitudeY_m.toFloat() * normScaleY),
            z = 0f
        )
        val rocketTailProj = project3D(rocketBase3D, yawRad, pitchRad, scale, center)
        if (started && rocketTailProj.visible) {
            path.lineTo(rocketTailProj.x, rocketTailProj.y)
            if (!lowRamMode) {
                drawPath(path, color = accentColor.copy(alpha = 0.28f), style = Stroke(width = 9f, cap = StrokeCap.Round))
            }
            drawPath(path, color = accentColor, style = Stroke(width = 3.2f, cap = StrokeCap.Round))
        }

        // Rocket 3D airframe oriented along current pitch angle
        val pitchAngleRad = Math.toRadians(activeSample.pitchDegFromHorizon).toFloat()
        val dirX = cos(pitchAngleRad)
        val dirY = sin(pitchAngleRad)
        val bodyLen = 0.85f
        val nose3D = Vec3D(rocketBase3D.x + dirX * bodyLen, rocketBase3D.y + dirY * bodyLen, 0f)
        val mid3D = Vec3D(rocketBase3D.x + dirX * bodyLen * 0.55f, rocketBase3D.y + dirY * bodyLen * 0.55f, 0f)

        val pTail = project3D(rocketBase3D, yawRad, pitchRad, scale, center)
        val pMid = project3D(mid3D, yawRad, pitchRad, scale, center)
        val pNose = project3D(nose3D, yawRad, pitchRad, scale, center)

        if (pTail.visible && pNose.visible) {
            // Exhaust plume if engine firing
            if (activeSample.activeStageIndex > 0) {
                val plumeLen = if (activeSample.activeStageIndex == 1) 0.72f else 0.45f
                val plumeTip3D = Vec3D(
                    rocketBase3D.x - dirX * plumeLen,
                    rocketBase3D.y - dirY * plumeLen,
                    0f
                )
                val pPlume = project3D(plumeTip3D, yawRad, pitchRad, scale, center)
                if (pPlume.visible) {
                    drawLine(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFFFFFFFF), Color(0xFFF59E0B), Color(0xFFEF4444).copy(alpha = 0f)),
                            start = Offset(pTail.x, pTail.y),
                            end = Offset(pPlume.x, pPlume.y)
                        ),
                        start = Offset(pTail.x, pTail.y),
                        end = Offset(pPlume.x, pPlume.y),
                        strokeWidth = if (lowRamMode) 8f else 14f,
                        cap = StrokeCap.Round
                    )
                }
            }
            // Stage 1 booster + Stage 2 upper fuselage
            drawLine(
                color = Color(0xFFE2E8F0),
                start = Offset(pTail.x, pTail.y),
                end = Offset(pMid.x, pMid.y),
                strokeWidth = 9f,
                cap = StrokeCap.Butt
            )
            drawLine(
                color = Color(0xFF38BDF8),
                start = Offset(pMid.x, pMid.y),
                end = Offset(pNose.x, pNose.y),
                strokeWidth = 7f,
                cap = StrokeCap.Round
            )
            drawCircle(
                color = Color(0xFFEF4444),
                radius = 4.2f,
                center = Offset(pNose.x, pNose.y)
            )
        }
    }
}

// ==================== 2. CHEMISTRY 3D REACTOR VESSEL RENDERER ====================

@Composable
fun ChemistryApparatus3DCanvas(
    result: ChemistrySimulationResult?,
    playbackFraction: Float,
    yawRad: Float,
    pitchRad: Float,
    lowRamMode: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val center = Offset(w * 0.5f, h * 0.56f)
        val scale = min(w, h) * 0.16f

        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF071318), Color(0xFF0D2026), Color(0xFF132D35))
            )
        )

        val ringSteps = if (lowRamMode) 14 else 26
        fun draw3DRing(yLevel: Float, radius: Float, color: Color, strokeWidth: Float) {
            val path = Path()
            for (i in 0..ringSteps) {
                val theta = (i.toFloat() / ringSteps) * (2f * PI.toFloat())
                val proj = project3D(
                    Vec3D(radius * cos(theta), yLevel, radius * sin(theta)),
                    yawRad,
                    pitchRad,
                    scale,
                    center
                )
                if (i == 0) path.moveTo(proj.x, proj.y) else path.lineTo(proj.x, proj.y)
            }
            drawPath(path, color = color, style = Stroke(width = strokeWidth))
        }

        // Flask silhouette rings (Erlenmeyer / Reactor geometry)
        draw3DRing(-1.55f, 1.55f, Color(0xFF94A3B8).copy(alpha = 0.65f), 2.5f)
        draw3DRing(-0.30f, 1.15f, Color(0xFF94A3B8).copy(alpha = 0.45f), 2.0f)
        draw3DRing(0.85f, 0.52f, Color(0xFF94A3B8).copy(alpha = 0.70f), 2.4f)
        draw3DRing(1.50f, 0.54f, Color(0xFFE2E8F0).copy(alpha = 0.85f), 3.0f)

        // Vertical ribs connecting base to neck
        val ribCount = if (lowRamMode) 4 else 8
        for (r in 0 until ribCount) {
            val theta = (r.toFloat() / ribCount) * (2f * PI.toFloat())
            val p0 = project3D(Vec3D(1.55f * cos(theta), -1.55f, 1.55f * sin(theta)), yawRad, pitchRad, scale, center)
            val p1 = project3D(Vec3D(0.52f * cos(theta), 0.85f, 0.52f * sin(theta)), yawRad, pitchRad, scale, center)
            val p2 = project3D(Vec3D(0.54f * cos(theta), 1.50f, 0.54f * sin(theta)), yawRad, pitchRad, scale, center)
            drawLine(Color(0xFFCBD5E1).copy(alpha = 0.35f), Offset(p0.x, p0.y), Offset(p1.x, p1.y), strokeWidth = 1.6f)
            drawLine(Color(0xFFCBD5E1).copy(alpha = 0.50f), Offset(p1.x, p1.y), Offset(p2.x, p2.y), strokeWidth = 1.8f)
        }

        // Solution fill layers & dynamic thermal tint
        val specColor = result?.let { Color(it.reaction.solutionColorHex) } ?: Color(0xFF10B981)
        val curve = result?.curve.orEmpty()
        val pt = if (curve.isNotEmpty()) {
            curve[((curve.size - 1) * playbackFraction.coerceIn(0f, 1f)).toInt()]
        } else null
        val tempC = pt?.tempCelsius ?: 25.0
        val thermalGlow = when {
            tempC > 50.0 -> Color(0xFFEF4444)
            tempC < 16.0 -> Color(0xFF60A5FA)
            else -> specColor
        }

        val liquidLayers = if (lowRamMode) 3 else 6
        for (l in 0 until liquidLayers) {
            val frac = l.toFloat() / liquidLayers
            val y = -1.50f + frac * 1.35f
            val rad = 1.50f - frac * 0.40f
            draw3DRing(y, rad, thermalGlow.copy(alpha = 0.28f + frac * 0.32f), if (lowRamMode) 3f else 4.5f)
        }

        // Evolving gas bubbles in 3D inside flask
        if (result?.reaction?.producesGas == true) {
            val bubbleCount = if (lowRamMode) 8 else 20
            for (b in 0 until bubbleCount) {
                val phase = (playbackFraction * 2.5f + b * 0.17f) % 1f
                val ang = b * 1.9f
                val by = -1.4f + phase * 2.7f
                val maxR = if (by < 0.7f) 1.0f - (by + 1.4f) * 0.28f else 0.32f
                val bx = (maxR * 0.65f) * cos(ang)
                val bz = (maxR * 0.65f) * sin(ang)
                val pb = project3D(Vec3D(bx, by, bz), yawRad, pitchRad, scale, center)
                drawCircle(
                    color = Color.White.copy(alpha = 0.65f * (1f - phase * 0.4f)),
                    radius = if (b % 3 == 0) 4.2f else 2.6f,
                    center = Offset(pb.x, pb.y)
                )
            }
        }
    }
}

// ==================== 3. MATH 3D SURFACE MESH RENDERER ====================

@Composable
fun MathSurface3DCanvas(
    grid: MathSurfaceGrid?,
    yawRad: Float,
    pitchRad: Float,
    lowRamMode: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val center = Offset(w * 0.5f, h * 0.53f)
        val scale = min(w, h) * 0.135f

        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF0A081A), Color(0xFF130F2D), Color(0xFF1D1742))
            )
        )

        // Draw 3D coordinate axes
        drawAxisTriad(yawRad, pitchRad, scale, center)

        if (grid == null || grid.gridResolution < 2) return@Canvas
        val n = grid.gridResolution
        val step = if (lowRamMode && n > 15) 2 else 1
        val zRange = (grid.zMax - grid.zMin).coerceAtLeast(0.01f)
        val span = (grid.rangeMax - grid.rangeMin).coerceAtLeast(0.01f)

        fun heightColor(z: Float): Color {
            val t = ((z - grid.zMin) / zRange).coerceIn(0f, 1f)
            return when {
                t < 0.33f -> lerpColor(Color(0xFF3B82F6), Color(0xFF06B6D4), t / 0.33f)
                t < 0.66f -> lerpColor(Color(0xFF06B6D4), Color(0xFF10B981), (t - 0.33f) / 0.33f)
                else -> lerpColor(Color(0xFFF59E0B), Color(0xFFEF4444), (t - 0.66f) / 0.34f)
            }
        }

        // Project points once
        val projected = Array(n) { i ->
            val xWorld = ((grid.rangeMin + i * (span / (n - 1))) / grid.rangeMax) * 2.5f
            Array(n) { j ->
                val zWorld = ((grid.rangeMin + j * (span / (n - 1))) / grid.rangeMax) * 2.5f
                val yHeight = ((grid.heights[i][j] - (grid.zMin + grid.zMax) * 0.5f) / zRange) * 2.4f
                project3D(Vec3D(xWorld, yHeight, zWorld), yawRad, pitchRad, scale, center)
            }
        }

        // Draw wireframe surface lines
        for (i in 0 until n step step) {
            for (j in 0 until n step step) {
                val p0 = projected[i][j]
                val c = heightColor(grid.heights[i][j])
                if (i + step < n) {
                    val pRight = projected[i + step][j]
                    drawLine(c.copy(alpha = 0.85f), Offset(p0.x, p0.y), Offset(pRight.x, pRight.y), strokeWidth = 1.8f)
                }
                if (j + step < n) {
                    val pFwd = projected[i][j + step]
                    drawLine(c.copy(alpha = 0.85f), Offset(p0.x, p0.y), Offset(pFwd.x, pFwd.y), strokeWidth = 1.8f)
                }
            }
        }
    }
}

private fun DrawScope.drawAxisTriad(
    yawRad: Float,
    pitchRad: Float,
    scale: Float,
    center: Offset
) {
    val origin = project3D(Vec3D(0f, 0f, 0f), yawRad, pitchRad, scale, center)
    val xTip = project3D(Vec3D(2.9f, 0f, 0f), yawRad, pitchRad, scale, center)
    val yTip = project3D(Vec3D(0f, 2.2f, 0f), yawRad, pitchRad, scale, center)
    val zTip = project3D(Vec3D(0f, 0f, 2.9f), yawRad, pitchRad, scale, center)
    drawLine(Color(0xFFEF4444).copy(alpha = 0.55f), Offset(origin.x, origin.y), Offset(xTip.x, xTip.y), 2f)
    drawLine(Color(0xFF10B981).copy(alpha = 0.55f), Offset(origin.x, origin.y), Offset(yTip.x, yTip.y), 2f)
    drawLine(Color(0xFF38BDF8).copy(alpha = 0.55f), Offset(origin.x, origin.y), Offset(zTip.x, zTip.y), 2f)
}

private fun lerpColor(a: Color, b: Color, t: Float): Color {
    val k = t.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * k,
        green = a.green + (b.green - a.green) * k,
        blue = a.blue + (b.blue - a.blue) * k,
        alpha = 1f
    )
}

// ==================== 4. ICT CIRCUIT & DIJKSTRA TOPOLOGY RENDERER ====================

@Composable
fun IctTopologyAndCircuitCanvas(
    state: IctSimulationState?,
    coreACongestion: Float,
    coreBCongestion: Float,
    packetPhase: Float,
    lowRamMode: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF0A101D), Color(0xFF111C2E), Color(0xFF18263C))
            )
        )

        if (state == null) return@Canvas

        // Top half: Combinational Digital Logic Gate Diagram
        val topH = h * 0.44f
        val inAX = w * 0.16f
        val inAY = topH * 0.34f
        val inBX = w * 0.16f
        val inBY = topH * 0.68f
        val gateLeft = w * 0.40f
        val gateRight = w * 0.62f
        val gateMidY = topH * 0.51f
        val outX = w * 0.85f

        val colA = if (state.inputA) Color(0xFF10B981) else Color(0xFF475569)
        val colB = if (state.inputB) Color(0xFF10B981) else Color(0xFF475569)
        val colY = if (state.outputPrimary) Color(0xFFF59E0B) else Color(0xFF475569)
        val colC = if (state.outputCarry) Color(0xFF38BDF8) else Color(0xFF475569)

        drawLine(colA, Offset(inAX, inAY), Offset(gateLeft, inAY), strokeWidth = 5f, cap = StrokeCap.Round)
        drawLine(colB, Offset(inBX, inBY), Offset(gateLeft, inBY), strokeWidth = 5f, cap = StrokeCap.Round)
        drawCircle(colA, radius = 10f, center = Offset(inAX, inAY))
        drawCircle(colB, radius = 10f, center = Offset(inBX, inBY))

        // Gate body box
        drawRoundRect(
            color = Color(0xFF1E293B),
            topLeft = Offset(gateLeft, topH * 0.22f),
            size = Size(gateRight - gateLeft, topH * 0.58f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(16f, 16f)
        )
        drawRoundRect(
            color = Color(0xFFF59E0B).copy(alpha = 0.8f),
            topLeft = Offset(gateLeft, topH * 0.22f),
            size = Size(gateRight - gateLeft, topH * 0.58f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(16f, 16f),
            style = Stroke(width = 3f)
        )

        if (state.gateKind == LogicGateKind.HALF_ADDER) {
            val sumY = topH * 0.40f
            val carryY = topH * 0.64f
            drawLine(colY, Offset(gateRight, sumY), Offset(outX, sumY), strokeWidth = 5f, cap = StrokeCap.Round)
            drawLine(colC, Offset(gateRight, carryY), Offset(outX, carryY), strokeWidth = 5f, cap = StrokeCap.Round)
            drawCircle(colY, radius = 10f, center = Offset(outX, sumY))
            drawCircle(colC, radius = 10f, center = Offset(outX, carryY))
        } else {
            drawLine(colY, Offset(gateRight, gateMidY), Offset(outX, gateMidY), strokeWidth = 5f, cap = StrokeCap.Round)
            drawCircle(colY, radius = 10f, center = Offset(outX, gateMidY))
        }

        // Divider
        drawLine(
            color = Color.White.copy(alpha = 0.12f),
            start = Offset(w * 0.08f, topH + 4f),
            end = Offset(w * 0.92f, topH + 4f),
            strokeWidth = 1.5f
        )

        // Bottom half: Dijkstra Packet Routing Network Graph
        val netTop = topH + 14f
        val netH = h - netTop - 16f
        val nodes = StemLabsEngine.NETWORK_NODES.associateBy { it.id }
        val links = StemLabsEngine.buildNetworkLinks(coreACongestion, coreBCongestion)
        val bestEdges = state.shortestPathNodes.zipWithNext().toSet()

        links.forEach { link ->
            val from = nodes[link.fromId] ?: return@forEach
            val to = nodes[link.toId] ?: return@forEach
            val isOptimal = (link.fromId to link.toId) in bestEdges || (link.toId to link.fromId) in bestEdges
            val p1 = Offset(from.xNorm * w, netTop + from.yNorm * netH)
            val p2 = Offset(to.xNorm * w, netTop + to.yNorm * netH)
            drawLine(
                color = if (isOptimal) Color(0xFF10B981) else Color(0xFF475569).copy(alpha = 0.55f),
                start = p1,
                end = p2,
                strokeWidth = if (isOptimal) 5.5f else 2.2f,
                cap = StrokeCap.Round
            )
        }

        // Animated packet traveling along optimal Dijkstra route
        if (!lowRamMode && state.shortestPathNodes.size >= 2) {
            val segCount = state.shortestPathNodes.size - 1
            val scaled = (packetPhase.coerceIn(0f, 0.999f)) * segCount
            val segIdx = scaled.toInt().coerceIn(0, segCount - 1)
            val localT = scaled - segIdx
            val nA = nodes[state.shortestPathNodes[segIdx]]
            val nB = nodes[state.shortestPathNodes[segIdx + 1]]
            if (nA != null && nB != null) {
                val px = (nA.xNorm + (nB.xNorm - nA.xNorm) * localT) * w
                val py = netTop + (nA.yNorm + (nB.yNorm - nA.yNorm) * localT) * netH
                drawCircle(Color(0xFF38BDF8), radius = 7.5f, center = Offset(px, py))
            }
        }

        // Router Nodes
        nodes.values.forEach { node ->
            val onPath = node.id in state.shortestPathNodes
            val pos = Offset(node.xNorm * w, netTop + node.yNorm * netH)
            drawCircle(
                color = if (onPath) Color(0xFF0EA5E9) else Color(0xFF334155),
                radius = if (onPath) 14f else 11f,
                center = pos
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.85f),
                radius = if (onPath) 14f else 11f,
                center = pos,
                style = Stroke(width = 2.2f)
            )
        }
    }
}
