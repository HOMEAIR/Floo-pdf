package com.example.lab.renderer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import com.example.lab.engine.FreehandLabSimulationEngine
import com.example.lab.engine.LabBenchObject
import com.example.lab.engine.LabSimulationState
import com.example.lab.models.EquipmentRole
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Hardware-accelerated 3D pseudo-perspective interactive lab workbench canvas supporting:
 * - Unbounded 4-way infinite panning (left/right/up/down) & pinch zoom (0.42x..2.6x)
 * - Overhead ceiling lamps lighting & chemical-resistant depth benchtop
 * - Real-time shallow-water wave spline, meniscus, bubbles, steam, flame colors, cracks, shards
 * - Connected circuits with animated electron flow, optical rays + prism rainbow dispersion, pendulums
 * - Direct drag-and-drop magnetic snapping on instruments
 */
@Composable
fun LabWorkbench3DRenderer(
    simState: LabSimulationState,
    engine: FreehandLabSimulationEngine,
    panX: Float,
    panY: Float,
    zoom: Float,
    onPanZoomChange: (Float, Float, Float) -> Unit,
    onSelectObject: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val gridLineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.24f)
    val surfaceBg = Color(0xFF0B1120)
    val benchSurfaceTop = Color(0xFF1E293B)
    val benchEdgeBevel = Color(0xFF334155)
    val selectedOutline = MaterialTheme.colorScheme.primary

    var activeDragObjectId by remember { mutableStateOf<String?>(null) }
    var lastDragDeltaY by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("lab_3d_workbench_canvas")
            // Two-finger zoom + pan
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, gestureZoom, _ ->
                    val nextZoom = (zoom * gestureZoom).coerceIn(0.42f, 2.65f)
                    onPanZoomChange(panX + pan.x, panY + pan.y, nextZoom)
                }
            }
            // Tap to select instrument or focus empty bench
            .pointerInput(simState.objects, panX, panY, zoom) {
                detectTapGestures { tapOffset ->
                    val cx = size.width * 0.5f + panX
                    val cy = size.height * 0.5f + panY
                    val worldX = (tapOffset.x - cx) / zoom
                    val worldY = (tapOffset.y - cy) / zoom
                    val hit = simState.objects.lastOrNull { obj ->
                        hypot(worldX - obj.xPx, worldY - (obj.yPx - 28f)) < 48f
                    }
                    onSelectObject(hit?.id)
                    engine.selectObject(hit?.id)
                }
            }
            // Single-finger drag: drags hit equipment directly or pans bench infinitely in all 4 directions!
            .pointerInput(simState.objects, panX, panY, zoom) {
                detectDragGestures(
                    onDragStart = { startOffset ->
                        val cx = size.width * 0.5f + panX
                        val cy = size.height * 0.5f + panY
                        val worldX = (startOffset.x - cx) / zoom
                        val worldY = (startOffset.y - cy) / zoom
                        val hit = simState.objects.lastOrNull { obj ->
                            hypot(worldX - obj.xPx, worldY - (obj.yPx - 28f)) < 50f
                        }
                        if (hit != null) {
                            activeDragObjectId = hit.id
                            lastDragDeltaY = 0f
                            engine.startDrag(hit.id)
                        } else {
                            activeDragObjectId = null
                        }
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val dragId = activeDragObjectId
                        if (dragId != null) {
                            val dxWorld = dragAmount.x / zoom
                            val dyWorld = dragAmount.y / zoom
                            lastDragDeltaY = dyWorld
                            engine.moveObjectBy(dragId, dxWorld, dyWorld)
                        } else {
                            onPanZoomChange(panX + dragAmount.x, panY + dragAmount.y, zoom)
                        }
                    },
                    onDragEnd = {
                        val dragId = activeDragObjectId
                        if (dragId != null) {
                            engine.endDrag(dragId, releaseVelocityYPx = lastDragDeltaY * 26f)
                        }
                        activeDragObjectId = null
                        lastDragDeltaY = 0f
                    },
                    onDragCancel = {
                        val dragId = activeDragObjectId
                        if (dragId != null) {
                            engine.endDrag(dragId, 0f)
                        }
                        activeDragObjectId = null
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f + panX
            val cy = h * 0.5f + panY

            // 1. Deep Scientific Slate Background + Overhead Lab Lamp Glow Cones
            drawRect(color = surfaceBg)
            val lampPositions = listOf(-260f, 0f, 260f)
            for (lampX in lampPositions) {
                val sx = cx + lampX * zoom
                val sy = cy - 240f * zoom
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x38BAE6FD), Color(0x1438BDF8), Color.Transparent),
                        center = Offset(sx, sy),
                        radius = 290f * zoom
                    ),
                    radius = 290f * zoom,
                    center = Offset(sx, sy)
                )
                // Fixture hood
                drawRoundRect(
                    color = Color(0xFFE0F2FE),
                    topLeft = Offset(sx - 38f * zoom, sy - 10f * zoom),
                    size = Size(76f * zoom, 8f * zoom),
                    cornerRadius = CornerRadius(4f * zoom, 4f * zoom)
                )
            }

            // 2. Infinite 4-Way Reference Lab Grid
            val step = 64f * zoom
            if (step >= 12f) {
                val startX = ((cx % step) + step) % step
                var gx = startX
                while (gx < w) {
                    drawLine(gridLineColor, Offset(gx, 0f), Offset(gx, h), strokeWidth = 1f)
                    gx += step
                }
                val startY = ((cy % step) + step) % step
                var gy = startY
                while (gy < h) {
                    drawLine(gridLineColor, Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
                    gy += step
                }
            }

            // 3. 3D Perspective Chemical-Resistant Benchtop Surface
            val benchYScreen = cy + FreehandLabSimulationEngine.BENCH_SURFACE_Y * zoom
            val benchBackY = benchYScreen - 92f * zoom
            if (benchYScreen > -120f && benchBackY < h + 120f) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF0F172A), benchSurfaceTop),
                        startY = benchBackY,
                        endY = benchYScreen
                    ),
                    topLeft = Offset(0f, benchBackY),
                    size = Size(w, benchYScreen - benchBackY)
                )
                // Back reagent shelf strip
                drawLine(
                    color = Color(0xFF475569),
                    start = Offset(0f, benchBackY),
                    end = Offset(w, benchBackY),
                    strokeWidth = (2.5f * zoom).coerceAtLeast(1.5f)
                )
                // Front thickness slab bevel
                drawRect(
                    color = benchEdgeBevel,
                    topLeft = Offset(0f, benchYScreen),
                    size = Size(w, (18f * zoom).coerceAtLeast(8f))
                )
                drawLine(
                    color = Color(0xFF64748B),
                    start = Offset(0f, benchYScreen),
                    end = Offset(w, benchYScreen),
                    strokeWidth = (2f * zoom).coerceAtLeast(1.2f)
                )
            }

            // 4. Liquid Spills / Puddles on Benchtop
            for (puddle in simState.liquidPuddles) {
                val px = cx + puddle.x * zoom
                val py = cy + puddle.y * zoom
                drawOval(
                    color = Color(puddle.colorHex),
                    topLeft = Offset(px - puddle.widthPx * 0.5f * zoom, py - 5f * zoom),
                    size = Size(puddle.widthPx * zoom, 10f * zoom)
                )
            }

            // 5. Connection Wires, Delivery Tubes & Magnetic Snap Halo
            val objMap = simState.objects.associateBy { it.id }
            for (edge in simState.connections) {
                val a = objMap[edge.fromObjectId] ?: continue
                val b = objMap[edge.toObjectId] ?: continue
                val ax = cx + a.xPx * zoom
                val ay = cy + (a.yPx - 28f) * zoom
                val bx = cx + b.xPx * zoom
                val by = cy + (b.yPx - 28f) * zoom

                val isElec = a.spec?.role in setOf(
                    EquipmentRole.ELECTRICAL_SOURCE,
                    EquipmentRole.ELECTRICAL_LOAD,
                    EquipmentRole.ELECTRICAL_METER,
                    EquipmentRole.ELECTRICAL_WIRE
                )
                val isOptic = a.spec?.role == EquipmentRole.OPTICAL_BENCH || b.spec?.role == EquipmentRole.OPTICAL_BENCH

                if (isElec) {
                    val midX = (ax + bx) * 0.5f
                    val sagY = maxOf(ay, by) + 26f * zoom
                    val wirePath = Path().apply {
                        moveTo(ax, ay)
                        quadraticTo(midX, sagY, bx, by)
                    }
                    val activeCurrent = maxOf(a.measuredCurrentA, b.measuredCurrentA) > 0.01
                    drawPath(
                        path = wirePath,
                        color = if (activeCurrent) Color(0xFFF59E0B) else Color(0xFF64748B),
                        style = Stroke(width = (3.2f * zoom).coerceAtLeast(1.8f), cap = StrokeCap.Round)
                    )
                    if (activeCurrent) {
                        val phase = ((simState.simTimeSec * 1.4) % 1.0).toFloat()
                        val ex = (1 - phase) * (1 - phase) * ax + 2 * (1 - phase) * phase * midX + phase * phase * bx
                        val ey = (1 - phase) * (1 - phase) * ay + 2 * (1 - phase) * phase * sagY + phase * phase * by
                        drawCircle(color = Color(0xFFFDE047), radius = 4.2f * zoom, center = Offset(ex, ey))
                    }
                } else if (!isOptic) {
                    drawLine(
                        color = Color(0xAA38BDF8),
                        start = Offset(ax, ay),
                        end = Offset(bx, by),
                        strokeWidth = (2.6f * zoom).coerceAtLeast(1.4f),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f * zoom, 6f * zoom), 0f)
                    )
                }
            }

            // Optical beam trace when Ray Box present
            val rayBox = simState.objects.firstOrNull { it.specId == "phys_ray_box" && it.burnerOn }
            if (rayBox != null) {
                val rx = cx + rayBox.xPx * zoom
                val ry = cy + (rayBox.yPx - 28f) * zoom
                drawLine(
                    color = Color(0xFFFDE047),
                    start = Offset(rx + 22f * zoom, ry),
                    end = Offset(rx + 360f * zoom, ry),
                    strokeWidth = (3f * zoom).coerceAtLeast(1.5f)
                )
                val prism = simState.objects.firstOrNull { it.specId == "phys_glass_prism" }
                if (prism != null) {
                    val px = cx + prism.xPx * zoom
                    val py = cy + (prism.yPx - 28f) * zoom
                    val rainbow = listOf(Color(0xFFEF4444), Color(0xFFF97316), Color(0xFFFACC15), Color(0xFF22C55E), Color(0xFF38BDF8), Color(0xFF8B5CF6))
                    rainbow.forEachIndexed { idx, col ->
                        drawLine(
                            color = col.copy(alpha = 0.82f),
                            start = Offset(px + 12f * zoom, py),
                            end = Offset(px + 135f * zoom, py + (idx - 1.5f) * 14f * zoom),
                            strokeWidth = (2.4f * zoom).coerceAtLeast(1.2f)
                        )
                    }
                }
            }

            // Snap candidate pulse ring
            simState.snapSuggestion?.let { snap ->
                val target = objMap[snap.targetId]
                if (target != null) {
                    drawCircle(
                        color = Color(0xFF10B981).copy(alpha = 0.75f),
                        radius = 48f * zoom,
                        center = Offset(cx + target.xPx * zoom, cy + (target.yPx - 28f) * zoom),
                        style = Stroke(width = 3f * zoom)
                    )
                }
            }

            // 6. Render Each 3D Bench Instrument & Active Internal Liquid Physics
            for (obj in simState.objects) {
                val sx = cx + obj.xPx * zoom
                val sy = cy + obj.yPx * zoom
                val isSelected = obj.id == simState.selectedObjectId
                drawEquipment3D(
                    obj = obj,
                    sx = sx,
                    sy = sy,
                    zoom = zoom,
                    simState = simState,
                    isSelected = isSelected,
                    selectedColor = selectedOutline
                )
            }

            // 7. Render Bouncing Shattered Glass Shards
            for (frag in simState.glassFragments) {
                val fx = cx + frag.x * zoom
                val fy = cy + frag.y * zoom
                rotate(degrees = frag.angleDeg, pivot = Offset(fx, fy)) {
                    val s = frag.sizePx * zoom
                    val tri = Path().apply {
                        moveTo(fx - s, fy + s * 0.6f)
                        lineTo(fx, fy - s)
                        lineTo(fx + s * 0.9f, fy + s * 0.5f)
                        close()
                    }
                    drawPath(tri, color = Color(frag.tintHex))
                    drawPath(tri, color = Color.White.copy(alpha = 0.7f), style = Stroke(width = 1f))
                }
            }
        }
    }
}

private fun DrawScope.drawEquipment3D(
    obj: LabBenchObject,
    sx: Float,
    sy: Float,
    zoom: Float,
    simState: LabSimulationState,
    isSelected: Boolean,
    selectedColor: Color
) {
    val spec = obj.spec ?: return
    val baseW = when (obj.specId) {
        "chem_test_tube", "chem_boiling_tube", "chem_thermometer", "chem_glass_rod", "chem_pipette", "chem_burette" -> 26f
        "phys_optical_bench" -> 380f
        "chem_condenser" -> 96f
        else -> 58f
    } * zoom
    val baseH = when (obj.specId) {
        "chem_test_tube", "chem_boiling_tube" -> 92f
        "chem_burette", "chem_retort_stand" -> 148f
        "chem_thermometer", "chem_glass_rod" -> 106f
        "phys_optical_bench" -> 24f
        "chem_condenser" -> 30f
        else -> 76f
    } * zoom

    val topY = sy - baseH
    val leftX = sx - baseW * 0.5f

    if (isSelected) {
        drawRoundRect(
            color = selectedColor.copy(alpha = 0.35f),
            topLeft = Offset(leftX - 8f * zoom, topY - 8f * zoom),
            size = Size(baseW + 16f * zoom, baseH + 16f * zoom),
            cornerRadius = CornerRadius(12f * zoom, 12f * zoom),
            style = Stroke(width = 2.4f * zoom)
        )
    }

    when {
        // ---------- HEAT SOURCES (Bunsen Burner / Spirit Lamp / Mantle) ----------
        spec.role == EquipmentRole.HEAT_SOURCE -> {
            // Base flange
            drawRoundRect(
                color = Color(0xFF475569),
                topLeft = Offset(leftX + 4f * zoom, sy - 14f * zoom),
                size = Size(baseW - 8f * zoom, 14f * zoom),
                cornerRadius = CornerRadius(4f * zoom, 4f * zoom)
            )
            // Vertical brass barrel
            drawRect(
                brush = Brush.horizontalGradient(listOf(Color(0xFF94A3B8), Color(0xFFCBD5E1), Color(0xFF64748B))),
                topLeft = Offset(sx - 8f * zoom, sy - 54f * zoom),
                size = Size(16f * zoom, 42f * zoom)
            )
            if (obj.burnerOn && obj.flameLevel > 0.05f) {
                val fH = (26f + obj.flameLevel * 32f) * zoom
                val flicker = sin(simState.simTimeSec * 28.0).toFloat() * 3f * zoom
                val outerColor = Color(obj.flameColorHex)
                val outerPath = Path().apply {
                    moveTo(sx - 10f * zoom, sy - 54f * zoom)
                    quadraticTo(sx - 14f * zoom, sy - 54f * zoom - fH * 0.55f, sx + flicker, sy - 54f * zoom - fH)
                    quadraticTo(sx + 14f * zoom, sy - 54f * zoom - fH * 0.55f, sx + 10f * zoom, sy - 54f * zoom)
                    close()
                }
                drawPath(outerPath, color = outerColor.copy(alpha = 0.85f))
                val innerPath = Path().apply {
                    moveTo(sx - 5f * zoom, sy - 54f * zoom)
                    quadraticTo(sx, sy - 54f * zoom - fH * 0.65f, sx + 5f * zoom, sy - 54f * zoom)
                    close()
                }
                drawPath(innerPath, color = Color(0xFFE0F2FE))
            }
        }

        // ---------- GLASSWARE VESSELS & FLUID WAVES ----------
        spec.role == EquipmentRole.VESSEL || spec.role == EquipmentRole.DISPENSER -> {
            val topNarrow = if (obj.specId == "chem_conical_flask" || obj.specId == "chem_distillation_flask" || obj.specId == "chem_volumetric_flask") {
                baseW * 0.42f
            } else baseW

            // Vessel outer outline
            val glassPath = Path().apply {
                moveTo(sx - topNarrow * 0.5f, topY)
                lineTo(sx - baseW * 0.5f, sy)
                lineTo(sx + baseW * 0.5f, sy)
                lineTo(sx + topNarrow * 0.5f, topY)
                close()
            }

            // Thermal aura when hot (> 45°C)
            if (!obj.isBroken && obj.tempC > 45.0) {
                val glowAlpha = ((obj.tempC - 45.0) / 80.0).toFloat().coerceIn(0.05f, 0.45f)
                drawCircle(
                    brush = Brush.radialGradient(listOf(Color(0xFFF97316).copy(alpha = glowAlpha), Color.Transparent)),
                    radius = baseW * 0.85f,
                    center = Offset(sx, sy - baseH * 0.25f)
                )
            }

            // Liquid column with real 1D wave spline!
            if (!obj.isBroken && obj.liquidVolumeMl > 0.5f) {
                val cap = spec.capacityMl.takeIf { it > 0f } ?: 250f
                val fillRatio = (obj.liquidVolumeMl / cap).coerceIn(0.06f, 0.92f)
                val liqH = baseH * fillRatio
                val liqTopY = sy - liqH

                // Precipitate layer if present
                obj.precipitateColorHex?.let { pCol ->
                    val pH = (liqH * obj.precipitateFraction.coerceIn(0.05f, 0.35f))
                    drawRect(
                        color = Color(pCol),
                        topLeft = Offset(sx - baseW * 0.46f, sy - pH),
                        size = Size(baseW * 0.92f, pH)
                    )
                }

                // Dynamic wave surface spline across 24 waveHeights!
                val wavePath = Path().apply {
                    val leftW = sx - baseW * 0.46f
                    val rightW = sx + baseW * 0.46f
                    moveTo(leftW, sy - 2f * zoom)
                    val n = obj.waveHeights.size
                    for (k in 0 until n) {
                        val frac = k.toFloat() / (n - 1).coerceAtLeast(1)
                        val wx = leftW + frac * (rightW - leftW)
                        val wy = liqTopY + obj.waveHeights[k] * zoom
                        lineTo(wx, wy)
                    }
                    lineTo(rightW, sy - 2f * zoom)
                    close()
                }
                drawPath(wavePath, color = Color(obj.solutionColorHex))

                // Glowing specular meniscus crest
                for (k in 0 until obj.waveHeights.size - 1) {
                    val leftW = sx - baseW * 0.46f
                    val span = baseW * 0.92f
                    val x1 = leftW + (k.toFloat() / (obj.waveHeights.size - 1)) * span
                    val y1 = liqTopY + obj.waveHeights[k] * zoom
                    val x2 = leftW + ((k + 1).toFloat() / (obj.waveHeights.size - 1)) * span
                    val y2 = liqTopY + obj.waveHeights[k + 1] * zoom
                    drawLine(
                        color = Color.White.copy(alpha = 0.55f),
                        start = Offset(x1, y1),
                        end = Offset(x2, y2),
                        strokeWidth = 1.6f * zoom
                    )
                }

                // Rising gas / boiling bubbles inside this vessel
                simState.bubbles.filter { it.vesselId == obj.id }.forEach { b ->
                    val bx = sx - baseW * 0.40f + b.normX * (baseW * 0.80f)
                    val by = sy - b.normY * liqH
                    drawCircle(
                        color = Color.White.copy(alpha = 0.72f),
                        radius = b.radiusPx * zoom,
                        center = Offset(bx, by),
                        style = Stroke(width = 1.2f * zoom)
                    )
                }
            }

            // Steam plumes above hot vessel rim
            simState.steamPlumes.filter { it.vesselId == obj.id }.forEach { s ->
                val stx = sx - baseW * 0.35f + s.normX * baseW * 0.70f
                val sty = topY - s.heightAboveRimPx * zoom
                drawCircle(
                    color = Color(0xFFE2E8F0).copy(alpha = s.alpha),
                    radius = s.radiusPx * zoom,
                    center = Offset(stx, sty)
                )
            }

            // Glass body shell + Fresnel specular left highlight
            drawPath(
                path = glassPath,
                color = if (obj.isBroken) Color(0x33EF4444) else Color(0x28BAE6FD)
            )
            drawPath(
                path = glassPath,
                color = if (obj.isBroken) Color(0xFFEF4444) else Color(0xCC93C5FD),
                style = Stroke(width = (2.1f * zoom).coerceAtLeast(1.2f))
            )
            // Specular highlight bar
            drawLine(
                color = Color.White.copy(alpha = 0.42f),
                start = Offset(sx - topNarrow * 0.34f, topY + 8f * zoom),
                end = Offset(sx - baseW * 0.34f, sy - 10f * zoom),
                strokeWidth = 2.4f * zoom,
                cap = StrokeCap.Round
            )
            // Graduated volume ticks
            for (t in 1..4) {
                val ty = sy - (baseH * 0.18f * t)
                drawLine(
                    color = Color.White.copy(alpha = 0.45f),
                    start = Offset(sx - baseW * 0.14f, ty),
                    end = Offset(sx + baseW * 0.08f, ty),
                    strokeWidth = 1.1f * zoom
                )
            }

            // Jagged cracks when shattered
            if (obj.isBroken) {
                val midY = sy - baseH * 0.5f
                obj.crackLines.forEach { c ->
                    drawLine(
                        color = Color(0xFFFCA5A5),
                        start = Offset(sx + c.x1 * baseW, midY + c.y1 * baseH),
                        end = Offset(sx + c.x2 * baseW, midY + c.y2 * baseH),
                        strokeWidth = 2.0f * zoom
                    )
                }
            }
        }

        // ---------- THERMOMETER WITH LIVE MERCURY COLUMN ----------
        spec.role == EquipmentRole.THERMOMETER -> {
            drawRoundRect(
                color = Color(0x99E0F2FE),
                topLeft = Offset(sx - 5f * zoom, topY),
                size = Size(10f * zoom, baseH - 10f * zoom),
                cornerRadius = CornerRadius(5f * zoom, 5f * zoom)
            )
            drawCircle(color = Color(0xFFEF4444), radius = 8f * zoom, center = Offset(sx, sy - 8f * zoom))
            val tempRatio = ((obj.probeMeasuredTempC - 0.0) / 140.0).toFloat().coerceIn(0.08f, 0.96f)
            val colH = (baseH - 18f * zoom) * tempRatio
            drawLine(
                color = Color(0xFFEF4444),
                start = Offset(sx, sy - 12f * zoom),
                end = Offset(sx, sy - 12f * zoom - colH),
                strokeWidth = 3.5f * zoom,
                cap = StrokeCap.Round
            )
        }

        // ---------- GLASS ROD / SUPPORT STAND / CONDENSER ----------
        spec.id == "chem_retort_stand" -> {
            drawRect(color = Color(0xFF334155), topLeft = Offset(leftX, sy - 10f * zoom), size = Size(baseW, 10f * zoom))
            drawLine(
                color = Color(0xFF94A3B8),
                start = Offset(sx, sy - 10f * zoom),
                end = Offset(sx, topY),
                strokeWidth = 4.5f * zoom
            )
        }

        spec.id == "chem_condenser" -> {
            drawRoundRect(
                color = Color(0x4438BDF8),
                topLeft = Offset(leftX, sy - baseH),
                size = Size(baseW, baseH),
                cornerRadius = CornerRadius(8f * zoom, 8f * zoom)
            )
            drawRoundRect(
                color = Color(0xCC93C5FD),
                topLeft = Offset(leftX, sy - baseH),
                size = Size(baseW, baseH),
                cornerRadius = CornerRadius(8f * zoom, 8f * zoom),
                style = Stroke(width = 1.8f * zoom)
            )
            drawLine(color = Color(0xFFE0F2FE), start = Offset(leftX - 8f * zoom, sy - baseH * 0.5f), end = Offset(leftX + baseW + 8f * zoom, sy - baseH * 0.5f), strokeWidth = 3f * zoom)
        }

        // ---------- PENDULUM RIG ----------
        spec.id == "phys_pendulum_bob" -> {
            val pivotY = topY
            val armPx = baseH * 0.85f
            val bobX = sx + sin(obj.pendulumAngleRad).toFloat() * armPx
            val bobY = pivotY + cos(obj.pendulumAngleRad).toFloat() * armPx
            drawLine(color = Color(0xFFCBD5E1), start = Offset(sx, pivotY), end = Offset(bobX, bobY), strokeWidth = 2f * zoom)
            drawCircle(color = Color(0xFFF59E0B), radius = 11f * zoom, center = Offset(bobX, bobY))
        }

        // ---------- ELECTRICAL & OPTICAL INSTRUMENTS ----------
        spec.id == "phys_light_bulb" -> {
            val powerGlow = (obj.measuredPowerW / 8.0).toFloat().coerceIn(0f, 1f)
            if (powerGlow > 0.04f) {
                drawCircle(
                    brush = Brush.radialGradient(listOf(Color(0xFFFDE047).copy(alpha = powerGlow * 0.85f), Color.Transparent)),
                    radius = 52f * zoom,
                    center = Offset(sx, sy - 38f * zoom)
                )
            }
            drawCircle(
                color = if (powerGlow > 0.04f) Color(0xFFFEF08A) else Color(0x44E2E8F0),
                radius = 18f * zoom,
                center = Offset(sx, sy - 38f * zoom)
            )
            drawRect(color = Color(0xFF64748B), topLeft = Offset(sx - 10f * zoom, sy - 20f * zoom), size = Size(20f * zoom, 20f * zoom))
        }

        spec.id == "phys_optical_bench" -> {
            drawRoundRect(
                color = Color(0xFF475569),
                topLeft = Offset(leftX, sy - baseH),
                size = Size(baseW, baseH * 0.65f),
                cornerRadius = CornerRadius(4f * zoom, 4f * zoom)
            )
        }

        spec.id == "phys_glass_prism" -> {
            val tri = Path().apply {
                moveTo(sx, topY + 6f * zoom)
                lineTo(leftX + 4f * zoom, sy)
                lineTo(leftX + baseW - 4f * zoom, sy)
                close()
            }
            drawPath(tri, color = Color(0x557DD3FC))
            drawPath(tri, color = Color(0xFFBAE6FD), style = Stroke(width = 2f * zoom))
        }

        else -> {
            // Digital Meters, Batteries, Switches, Lenses, Calipers, Stirrers
            val boxColor = Color(spec.accentColorHex)
            drawRoundRect(
                color = boxColor.copy(alpha = 0.25f),
                topLeft = Offset(leftX, topY + 10f * zoom),
                size = Size(baseW, baseH - 10f * zoom),
                cornerRadius = CornerRadius(10f * zoom, 10f * zoom)
            )
            drawRoundRect(
                color = boxColor,
                topLeft = Offset(leftX, topY + 10f * zoom),
                size = Size(baseW, baseH - 10f * zoom),
                cornerRadius = CornerRadius(10f * zoom, 10f * zoom),
                style = Stroke(width = 2f * zoom)
            )
        }
    }

    // Crisp HUD Badge below/above equipment showing real temperature / reading / volume / flame symbol
    val hudText = buildString {
        append(obj.label.take(14))
        if (obj.isBroken) {
            append(" [BROKEN]")
        } else if (obj.readingDisplay.isNotBlank()) {
            append(" · ${obj.readingDisplay}")
        } else if (obj.liquidVolumeMl > 0.5f) {
            append(" · ${obj.liquidVolumeMl.roundToInt()}mL ${simState.temperatureScale.let {
                when (it) {
                    com.example.lab.engine.TemperatureScale.CELSIUS -> "${obj.tempC.roundToInt()}°C"
                    com.example.lab.engine.TemperatureScale.KELVIN -> "${(obj.tempC + 273.15).roundToInt()}K"
                    com.example.lab.engine.TemperatureScale.FAHRENHEIT -> "${(obj.tempC * 9 / 5 + 32).roundToInt()}°F"
                }
            }}")
        }
    }
    drawContext.canvas.nativeCanvas.drawText(
        hudText,
        sx,
        sy + 14f * zoom.coerceIn(0.75f, 1.3f),
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = if (obj.isBroken) android.graphics.Color.rgb(252, 165, 165) else android.graphics.Color.rgb(226, 232, 240)
            textSize = (11f * zoom).coerceIn(14f, 28f)
            textAlign = android.graphics.Paint.Align.CENTER
            setShadowLayer(4f, 0f, 1f, android.graphics.Color.BLACK)
        }
    )
}
