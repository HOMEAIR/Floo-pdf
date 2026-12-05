package com.example.lab.renderer

import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
import com.example.lab.engine.TemperatureScale
import com.example.lab.models.EquipmentRole
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private fun equipmentDimensionsWorld(obj: LabBenchObject): Pair<Float, Float> {
    val w = when (obj.specId) {
        "chem_test_tube", "chem_boiling_tube" -> 34f
        "chem_thermometer", "chem_glass_rod", "chem_pipette", "chem_burette" -> 30f
        "chem_retort_stand" -> 78f
        "chem_condenser" -> 118f
        "phys_optical_bench" -> 420f
        "phys_battery_pack", "phys_rheostat" -> 84f
        "phys_ammeter", "phys_voltmeter", "phys_galvanometer", "phys_multimeter" -> 72f
        else -> 76f
    }
    val h = when (obj.specId) {
        "chem_test_tube", "chem_boiling_tube" -> 108f
        "chem_burette", "chem_retort_stand" -> 175f
        "chem_thermometer", "chem_glass_rod", "chem_pipette" -> 124f
        "chem_distillation_flask", "chem_conical_flask", "chem_volumetric_flask" -> 98f
        "phys_optical_bench" -> 26f
        "chem_condenser" -> 36f
        "phys_pendulum_bob" -> 136f
        else -> 92f
    }
    return w to h
}

private fun hitTestEquipment(
    objects: List<LabBenchObject>,
    worldX: Float,
    worldY: Float
): LabBenchObject? {
    // Check smaller/overlay probes & thermometers before wide vessels/benches so probes are easy to grab
    val ordered = objects.sortedBy { obj ->
        val (w, h) = equipmentDimensionsWorld(obj)
        w * h
    }
    for (obj in ordered) {
        val (w, h) = equipmentDimensionsWorld(obj)
        val padX = (w * 0.65f).coerceAtLeast(36f)
        val padTop = 24f
        val padBottom = 26f
        if (worldX in (obj.xPx - padX)..(obj.xPx + padX) &&
            worldY in (obj.yPx - h - padTop)..(obj.yPx + padBottom)
        ) {
            return obj
        }
    }
    return null
}

/**
 * High-contrast 3D pseudo-perspective interactive lab workbench canvas supporting:
 * - Unbounded 4-way infinite panning & pinch zoom (0.45x..2.75x)
 * - Studio lab lighting, back reagent shelves, chemical-resistant 3D benchtop, drop shadows
 * - Recognizable equipment models with meniscus waves, bubbles, steam, flame emission colors,
 *   live thermometer mercury column, ammeter/voltmeter dial needles, optics refraction, cracks & shards
 * - Effortless bounding-box hit-testing for dragging & magnetic port snapping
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
    val surfaceBgTop = Color(0xFF0B162C)
    val surfaceBgBottom = Color(0xFF0E1D38)
    val gridLineColor = Color(0xFF38BDF8).copy(alpha = 0.08f)
    val benchSurfaceTop = Color(0xFF1F304D)
    val benchEdgeBevel = Color(0xFF334B72)
    val selectedOutline = Color(0xFF38BDF8)

    var activeDragObjectId by remember { mutableStateOf<String?>(null) }
    var lastDragDeltaY by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("lab_3d_workbench_canvas")
            .pointerInput(panX, panY, zoom) {
                detectTransformGestures { _, pan, gestureZoom, _ ->
                    val nextZoom = (zoom * gestureZoom).coerceIn(0.45f, 2.75f)
                    onPanZoomChange(panX + pan.x, panY + pan.y, nextZoom)
                }
            }
            .pointerInput(simState.objects, panX, panY, zoom) {
                detectTapGestures { tapOffset ->
                    val cx = size.width * 0.5f + panX
                    val cy = size.height * 0.52f + panY
                    val worldX = (tapOffset.x - cx) / zoom
                    val worldY = (tapOffset.y - cy) / zoom
                    val hit = hitTestEquipment(simState.objects, worldX, worldY)
                    onSelectObject(hit?.id)
                    engine.selectObject(hit?.id)
                }
            }
            .pointerInput(simState.objects, panX, panY, zoom) {
                detectDragGestures(
                    onDragStart = { startOffset ->
                        val cx = size.width * 0.5f + panX
                        val cy = size.height * 0.52f + panY
                        val worldX = (startOffset.x - cx) / zoom
                        val worldY = (startOffset.y - cy) / zoom
                        val hit = hitTestEquipment(simState.objects, worldX, worldY)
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
                            engine.endDrag(dragId, releaseVelocityYPx = lastDragDeltaY * 22f)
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
            val cy = h * 0.52f + panY

            // 1. Deep Luminous Scientific Lab Wall Gradient + Overhead Studio Lamps
            drawRect(
                brush = Brush.verticalGradient(listOf(surfaceBgTop, surfaceBgBottom))
            )

            // Back Laboratory Reagent Shelf (subtle world-space architectural depth)
            val shelfY = cy - 118f * zoom
            if (shelfY > -80f && shelfY < h + 80f) {
                val shelfLeft = cx - 420f * zoom
                val shelfWidth = 840f * zoom
                drawRoundRect(
                    color = Color(0xFF172744),
                    topLeft = Offset(shelfLeft, shelfY),
                    size = Size(shelfWidth, 9f * zoom),
                    cornerRadius = CornerRadius(3f * zoom, 3f * zoom)
                )
                drawLine(
                    color = Color(0xFF3B5784),
                    start = Offset(shelfLeft, shelfY),
                    end = Offset(shelfLeft + shelfWidth, shelfY),
                    strokeWidth = 1.5f * zoom
                )
                // Decorative reagent stock bottles on back shelf (clearly non-foreground)
                val shelfBottles = listOf(
                    -320f to Color(0x550284C7),
                    -275f to Color(0x559333EA),
                    -230f to Color(0x5510B981),
                    245f to Color(0x55F59E0B),
                    290f to Color(0x55EC4899),
                    335f to Color(0x5538BDF8)
                )
                for ((bxOff, bCol) in shelfBottles) {
                    val bx = cx + bxOff * zoom
                    drawRoundRect(
                        color = bCol,
                        topLeft = Offset(bx - 10f * zoom, shelfY - 34f * zoom),
                        size = Size(20f * zoom, 34f * zoom),
                        cornerRadius = CornerRadius(4f * zoom, 4f * zoom)
                    )
                    drawRect(
                        color = Color(0x44CBD5E1),
                        topLeft = Offset(bx - 5f * zoom, shelfY - 41f * zoom),
                        size = Size(10f * zoom, 7f * zoom)
                    )
                }
            }

            // 3 Studio Overhead Lab Lamps with soft light cones
            val lampPositions = listOf(-280f, 0f, 280f)
            for (lampX in lampPositions) {
                val sx = cx + lampX * zoom
                val sy = cy - 230f * zoom
                val conePath = Path().apply {
                    moveTo(sx - 38f * zoom, sy)
                    lineTo(sx - 180f * zoom, cy + 120f * zoom)
                    lineTo(sx + 180f * zoom, cy + 120f * zoom)
                    lineTo(sx + 38f * zoom, sy)
                    close()
                }
                drawPath(
                    path = conePath,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0x28BAE6FD), Color(0x0A38BDF8), Color.Transparent),
                        startY = sy,
                        endY = cy + 120f * zoom
                    )
                )
                drawRoundRect(
                    color = Color(0xFF475569),
                    topLeft = Offset(sx - 44f * zoom, sy - 10f * zoom),
                    size = Size(88f * zoom, 10f * zoom),
                    cornerRadius = CornerRadius(5f * zoom, 5f * zoom)
                )
                drawRoundRect(
                    color = Color(0xFFE0F2FE),
                    topLeft = Offset(sx - 34f * zoom, sy - 3f * zoom),
                    size = Size(68f * zoom, 4f * zoom),
                    cornerRadius = CornerRadius(2f * zoom, 2f * zoom)
                )
            }

            // 2. Infinite 4-Way Precision Blueprint Grid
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

            // 3. 3D Perspective Chemical-Resistant Slate Lab Benchtop
            val benchYScreen = cy + FreehandLabSimulationEngine.BENCH_SURFACE_Y * zoom
            val benchBackY = benchYScreen - 96f * zoom
            if (benchYScreen > -120f && benchBackY < h + 120f) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF13223B), benchSurfaceTop),
                        startY = benchBackY,
                        endY = benchYScreen
                    ),
                    topLeft = Offset(0f, benchBackY),
                    size = Size(w, benchYScreen - benchBackY)
                )
                drawLine(
                    color = Color(0xFF4E6B99),
                    start = Offset(0f, benchBackY),
                    end = Offset(w, benchBackY),
                    strokeWidth = (2.2f * zoom).coerceAtLeast(1.5f)
                )
                // Front 3D bench bevel & under-bench shadow
                drawRect(
                    color = benchEdgeBevel,
                    topLeft = Offset(0f, benchYScreen),
                    size = Size(w, (20f * zoom).coerceAtLeast(10f))
                )
                drawLine(
                    color = Color(0xFF7DD3FC).copy(alpha = 0.55f),
                    start = Offset(0f, benchYScreen),
                    end = Offset(w, benchYScreen),
                    strokeWidth = (2f * zoom).coerceAtLeast(1.2f)
                )
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0x88040812), Color.Transparent),
                        startY = benchYScreen + (20f * zoom).coerceAtLeast(10f),
                        endY = benchYScreen + (56f * zoom).coerceAtLeast(24f)
                    ),
                    topLeft = Offset(0f, benchYScreen + (20f * zoom).coerceAtLeast(10f)),
                    size = Size(w, (36f * zoom).coerceAtLeast(14f))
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
                val (_, ah) = equipmentDimensionsWorld(a)
                val (_, bh) = equipmentDimensionsWorld(b)
                val ax = cx + a.xPx * zoom
                val ay = cy + (a.yPx - ah * 0.42f) * zoom
                val bx = cx + b.xPx * zoom
                val by = cy + (b.yPx - bh * 0.42f) * zoom

                val isElec = a.spec?.role in setOf(
                    EquipmentRole.ELECTRICAL_SOURCE,
                    EquipmentRole.ELECTRICAL_LOAD,
                    EquipmentRole.ELECTRICAL_METER,
                    EquipmentRole.ELECTRICAL_WIRE
                )
                val isOptic = a.spec?.role == EquipmentRole.OPTICAL_BENCH || b.spec?.role == EquipmentRole.OPTICAL_BENCH

                if (isElec) {
                    val midX = (ax + bx) * 0.5f
                    val sagY = maxOf(ay, by) + 30f * zoom
                    val wirePath = Path().apply {
                        moveTo(ax, ay)
                        quadraticTo(midX, sagY, bx, by)
                    }
                    val activeCurrent = maxOf(a.measuredCurrentA, b.measuredCurrentA) > 0.01
                    drawPath(
                        path = wirePath,
                        color = if (activeCurrent) Color(0xFFF59E0B) else Color(0xFF64748B),
                        style = Stroke(width = (3.4f * zoom).coerceAtLeast(2f), cap = StrokeCap.Round)
                    )
                    if (activeCurrent) {
                        val phase = ((simState.simTimeSec * 1.4) % 1.0).toFloat()
                        val ex = (1 - phase) * (1 - phase) * ax + 2 * (1 - phase) * phase * midX + phase * phase * bx
                        val ey = (1 - phase) * (1 - phase) * ay + 2 * (1 - phase) * phase * sagY + phase * phase * by
                        drawCircle(color = Color(0xFFFDE047), radius = 4.6f * zoom, center = Offset(ex, ey))
                    }
                } else if (!isOptic) {
                    drawLine(
                        color = Color(0xFF7DD3FC).copy(alpha = 0.72f),
                        start = Offset(ax, ay),
                        end = Offset(bx, by),
                        strokeWidth = (2.8f * zoom).coerceAtLeast(1.6f),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f * zoom, 5f * zoom), 0f)
                    )
                }
            }

            // Optical beam trace when Ray Box present
            val rayBox = simState.objects.firstOrNull { it.specId == "phys_ray_box" && it.burnerOn }
            if (rayBox != null) {
                val rx = cx + rayBox.xPx * zoom
                val ry = cy + (rayBox.yPx - 32f) * zoom
                val convexLens = simState.objects.firstOrNull { it.specId == "phys_convex_lens" }
                val prism = simState.objects.firstOrNull { it.specId == "phys_glass_prism" }
                val beamEndX = prism?.let { cx + it.xPx * zoom } ?: (rx + 420f * zoom)
                if (convexLens != null) {
                    val lx = cx + convexLens.xPx * zoom
                    val ly = cy + (convexLens.yPx - 32f) * zoom
                    // Parallel top/bottom rays into convex lens converging toward focal axis
                    drawLine(Color(0xFFFDE047), Offset(rx + 28f * zoom, ry - 14f * zoom), Offset(lx, ly - 14f * zoom), strokeWidth = 2.4f * zoom)
                    drawLine(Color(0xFFFDE047), Offset(rx + 28f * zoom, ry + 14f * zoom), Offset(lx, ly + 14f * zoom), strokeWidth = 2.4f * zoom)
                    drawLine(Color(0xFFFDE047), Offset(lx, ly - 14f * zoom), Offset(beamEndX, ry), strokeWidth = 2.4f * zoom)
                    drawLine(Color(0xFFFDE047), Offset(lx, ly + 14f * zoom), Offset(beamEndX, ry), strokeWidth = 2.4f * zoom)
                } else {
                    drawLine(Color(0xFFFDE047), Offset(rx + 28f * zoom, ry), Offset(beamEndX, ry), strokeWidth = 3f * zoom)
                }
                if (prism != null) {
                    val px = cx + prism.xPx * zoom
                    val py = cy + (prism.yPx - 32f) * zoom
                    val rainbow = listOf(Color(0xFFEF4444), Color(0xFFF97316), Color(0xFFFACC15), Color(0xFF22C55E), Color(0xFF38BDF8), Color(0xFF8B5CF6))
                    rainbow.forEachIndexed { idx, col ->
                        drawLine(
                            color = col.copy(alpha = 0.88f),
                            start = Offset(px + 12f * zoom, py),
                            end = Offset(px + 150f * zoom, py + (idx - 1.5f) * 16f * zoom),
                            strokeWidth = (2.8f * zoom).coerceAtLeast(1.4f)
                        )
                    }
                }
            }

            // Snap candidate pulse ring
            simState.snapSuggestion?.let { snap ->
                val target = objMap[snap.targetId]
                if (target != null) {
                    val (_, th) = equipmentDimensionsWorld(target)
                    drawCircle(
                        color = Color(0xFF10B981).copy(alpha = 0.85f),
                        radius = 56f * zoom,
                        center = Offset(cx + target.xPx * zoom, cy + (target.yPx - th * 0.45f) * zoom),
                        style = Stroke(width = 3.2f * zoom)
                    )
                }
            }

            // 6. Render Each 3D Bench Instrument (draw larger background stands first, probes/thermometers last)
            val renderOrder = simState.objects.sortedByDescending { obj ->
                val (ow, oh) = equipmentDimensionsWorld(obj)
                ow * oh
            }
            for (obj in renderOrder) {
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
                    drawPath(tri, color = Color.White.copy(alpha = 0.78f), style = Stroke(width = 1.2f))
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
    val (worldW, worldH) = equipmentDimensionsWorld(obj)
    val baseW = worldW * zoom
    val baseH = worldH * zoom
    val topY = sy - baseH
    val leftX = sx - baseW * 0.5f

    // Soft ambient contact shadow on surface
    drawOval(
        color = Color.Black.copy(alpha = 0.34f),
        topLeft = Offset(leftX + baseW * 0.08f, sy - 4f * zoom),
        size = Size(baseW * 0.84f, 10f * zoom)
    )

    if (isSelected) {
        drawRoundRect(
            color = selectedColor.copy(alpha = 0.55f),
            topLeft = Offset(leftX - 8f * zoom, topY - 8f * zoom),
            size = Size(baseW + 16f * zoom, baseH + 16f * zoom),
            cornerRadius = CornerRadius(14f * zoom, 14f * zoom),
            style = Stroke(width = 2.6f * zoom)
        )
    }

    when {
        // ---------- HEAT SOURCES (Bunsen Burner / Spirit Lamp / Mantle) ----------
        spec.role == EquipmentRole.HEAT_SOURCE -> {
            drawRoundRect(
                brush = Brush.horizontalGradient(listOf(Color(0xFF334155), Color(0xFF64748B), Color(0xFF1E293B))),
                topLeft = Offset(leftX + 4f * zoom, sy - 16f * zoom),
                size = Size(baseW - 8f * zoom, 16f * zoom),
                cornerRadius = CornerRadius(5f * zoom, 5f * zoom)
            )
            // Air collar ring
            drawRoundRect(
                color = Color(0xFFF59E0B),
                topLeft = Offset(sx - 12f * zoom, sy - 26f * zoom),
                size = Size(24f * zoom, 10f * zoom),
                cornerRadius = CornerRadius(3f * zoom, 3f * zoom)
            )
            // Vertical chimney barrel
            drawRect(
                brush = Brush.horizontalGradient(listOf(Color(0xFF64748B), Color(0xFFE2E8F0), Color(0xFF475569))),
                topLeft = Offset(sx - 9f * zoom, sy - 64f * zoom),
                size = Size(18f * zoom, 42f * zoom)
            )
            if (obj.burnerOn && obj.flameLevel > 0.05f) {
                val fH = (30f + obj.flameLevel * 38f) * zoom
                val flicker = sin(simState.simTimeSec * 28.0).toFloat() * 3.5f * zoom
                val outerColor = Color(obj.flameColorHex)
                drawCircle(
                    brush = Brush.radialGradient(listOf(outerColor.copy(alpha = 0.36f), Color.Transparent)),
                    radius = 44f * zoom,
                    center = Offset(sx, sy - 64f * zoom - fH * 0.45f)
                )
                val outerPath = Path().apply {
                    moveTo(sx - 11f * zoom, sy - 64f * zoom)
                    quadraticTo(sx - 16f * zoom, sy - 64f * zoom - fH * 0.55f, sx + flicker, sy - 64f * zoom - fH)
                    quadraticTo(sx + 16f * zoom, sy - 64f * zoom - fH * 0.55f, sx + 11f * zoom, sy - 64f * zoom)
                    close()
                }
                drawPath(outerPath, color = outerColor.copy(alpha = 0.88f))
                val innerPath = Path().apply {
                    moveTo(sx - 5.5f * zoom, sy - 64f * zoom)
                    quadraticTo(sx, sy - 64f * zoom - fH * 0.65f, sx + 5.5f * zoom, sy - 64f * zoom)
                    close()
                }
                drawPath(innerPath, color = Color(0xFFE0F2FE))
            }
        }

        // ---------- GLASSWARE VESSELS & DISPENSERS ----------
        spec.role == EquipmentRole.VESSEL || spec.role == EquipmentRole.DISPENSER -> {
            val topNarrow = when (obj.specId) {
                "chem_conical_flask", "chem_distillation_flask", "chem_volumetric_flask" -> baseW * 0.38f
                else -> baseW
            }

            val glassPath = Path().apply {
                if (obj.specId == "chem_distillation_flask" || obj.specId == "chem_round_bottom_flask") {
                    val neckBottom = topY + baseH * 0.34f
                    moveTo(sx - topNarrow * 0.5f, topY)
                    lineTo(sx - topNarrow * 0.5f, neckBottom)
                    cubicTo(
                        sx - baseW * 0.65f, neckBottom + baseH * 0.14f,
                        sx - baseW * 0.58f, sy,
                        sx, sy
                    )
                    cubicTo(
                        sx + baseW * 0.58f, sy,
                        sx + baseW * 0.65f, neckBottom + baseH * 0.14f,
                        sx + topNarrow * 0.5f, neckBottom
                    )
                    lineTo(sx + topNarrow * 0.5f, topY)
                    close()
                } else {
                    moveTo(sx - topNarrow * 0.5f, topY)
                    lineTo(sx - baseW * 0.48f, sy - 4f * zoom)
                    quadraticTo(sx, sy + 2f * zoom, sx + baseW * 0.48f, sy - 4f * zoom)
                    lineTo(sx + topNarrow * 0.5f, topY)
                    close()
                }
            }

            // Thermal aura when hot (> 45°C)
            if (!obj.isBroken && obj.tempC > 45.0) {
                val glowAlpha = ((obj.tempC - 45.0) / 80.0).toFloat().coerceIn(0.06f, 0.48f)
                drawCircle(
                    brush = Brush.radialGradient(listOf(Color(0xFFF97316).copy(alpha = glowAlpha), Color.Transparent)),
                    radius = baseW * 0.9f,
                    center = Offset(sx, sy - baseH * 0.3f)
                )
            }

            // Liquid fill with dynamic 24-node shallow-water wave spline
            if (!obj.isBroken && obj.liquidVolumeMl > 0.5f) {
                val cap = spec.capacityMl.takeIf { it > 0f } ?: 250f
                val fillRatio = (obj.liquidVolumeMl / cap).coerceIn(0.08f, 0.88f)
                val liqH = baseH * fillRatio
                val liqTopY = sy - liqH

                obj.precipitateColorHex?.let { pCol ->
                    val pH = (liqH * obj.precipitateFraction.coerceIn(0.06f, 0.35f))
                    drawRect(
                        color = Color(pCol),
                        topLeft = Offset(sx - baseW * 0.42f, sy - pH - 2f * zoom),
                        size = Size(baseW * 0.84f, pH)
                    )
                }

                val leftW = sx - baseW * 0.44f
                val rightW = sx + baseW * 0.44f
                val wavePath = Path().apply {
                    moveTo(leftW, sy - 3f * zoom)
                    val n = obj.waveHeights.size
                    for (k in 0 until n) {
                        val frac = k.toFloat() / (n - 1).coerceAtLeast(1)
                        val wx = leftW + frac * (rightW - leftW)
                        val wy = liqTopY + obj.waveHeights[k] * zoom
                        lineTo(wx, wy)
                    }
                    lineTo(rightW, sy - 3f * zoom)
                    close()
                }
                drawPath(wavePath, color = Color(obj.solutionColorHex))

                // Meniscus highlight
                for (k in 0 until obj.waveHeights.size - 1) {
                    val span = baseW * 0.88f
                    val x1 = leftW + (k.toFloat() / (obj.waveHeights.size - 1)) * span
                    val y1 = liqTopY + obj.waveHeights[k] * zoom
                    val x2 = leftW + ((k + 1).toFloat() / (obj.waveHeights.size - 1)) * span
                    val y2 = liqTopY + obj.waveHeights[k + 1] * zoom
                    drawLine(
                        color = Color.White.copy(alpha = 0.65f),
                        start = Offset(x1, y1),
                        end = Offset(x2, y2),
                        strokeWidth = 1.8f * zoom
                    )
                }

                simState.bubbles.filter { it.vesselId == obj.id }.forEach { b ->
                    val bx = sx - baseW * 0.36f + b.normX * (baseW * 0.72f)
                    val by = sy - b.normY * liqH
                    drawCircle(
                        color = Color.White.copy(alpha = 0.78f),
                        radius = b.radiusPx * zoom,
                        center = Offset(bx, by),
                        style = Stroke(width = 1.3f * zoom)
                    )
                }
            }

            // Steam plumes
            simState.steamPlumes.filter { it.vesselId == obj.id }.forEach { s ->
                val stx = sx - baseW * 0.3f + s.normX * baseW * 0.6f
                val sty = topY - s.heightAboveRimPx * zoom
                drawCircle(
                    color = Color(0xFFE2E8F0).copy(alpha = s.alpha),
                    radius = s.radiusPx * zoom,
                    center = Offset(stx, sty)
                )
            }

            // Borosilicate glass body + bright rim + scale markings
            drawPath(
                path = glassPath,
                color = if (obj.isBroken) Color(0x33EF4444) else Color(0x28BAE6FD)
            )
            drawPath(
                path = glassPath,
                color = if (obj.isBroken) Color(0xFFF87171) else Color(0xFF93C5FD),
                style = Stroke(width = (2.3f * zoom).coerceAtLeast(1.4f))
            )
            // Top glass lip ring
            drawOval(
                color = if (obj.isBroken) Color(0xFFF87171) else Color(0xFFBAE6FD),
                topLeft = Offset(sx - topNarrow * 0.52f, topY - 3.5f * zoom),
                size = Size(topNarrow * 1.04f, 7f * zoom),
                style = Stroke(width = 1.8f * zoom)
            )
            // Side specular gloss
            drawLine(
                color = Color.White.copy(alpha = 0.45f),
                start = Offset(sx - topNarrow * 0.32f, topY + 10f * zoom),
                end = Offset(sx - baseW * 0.32f, sy - 12f * zoom),
                strokeWidth = 2.6f * zoom,
                cap = StrokeCap.Round
            )
            // Volumetric measurement ticks
            for (t in 1..4) {
                val ty = sy - (baseH * 0.17f * t)
                drawLine(
                    color = Color(0xFFE0F2FE).copy(alpha = 0.6f),
                    start = Offset(sx - baseW * 0.14f, ty),
                    end = Offset(sx + baseW * 0.10f, ty),
                    strokeWidth = 1.3f * zoom
                )
            }

            // Stopper badge if sealed
            if (obj.isSealedWithStopper) {
                drawRoundRect(
                    color = Color(0xFFF59E0B),
                    topLeft = Offset(sx - topNarrow * 0.42f, topY - 10f * zoom),
                    size = Size(topNarrow * 0.84f, 11f * zoom),
                    cornerRadius = CornerRadius(3f * zoom, 3f * zoom)
                )
            }

            if (obj.isBroken) {
                val midY = sy - baseH * 0.5f
                obj.crackLines.forEach { c ->
                    drawLine(
                        color = Color(0xFFFCA5A5),
                        start = Offset(sx + c.x1 * baseW, midY + c.y1 * baseH),
                        end = Offset(sx + c.x2 * baseW, midY + c.y2 * baseH),
                        strokeWidth = 2.2f * zoom
                    )
                }
            }
        }

        // ---------- THERMOMETER WITH LIVE MERCURY & GRADUATIONS ----------
        spec.role == EquipmentRole.THERMOMETER -> {
            drawRoundRect(
                color = Color(0xCCFFFFFF),
                topLeft = Offset(sx - 6f * zoom, topY),
                size = Size(12f * zoom, baseH - 10f * zoom),
                cornerRadius = CornerRadius(6f * zoom, 6f * zoom)
            )
            drawRoundRect(
                color = Color(0xFF93C5FD),
                topLeft = Offset(sx - 6f * zoom, topY),
                size = Size(12f * zoom, baseH - 10f * zoom),
                cornerRadius = CornerRadius(6f * zoom, 6f * zoom),
                style = Stroke(width = 1.6f * zoom)
            )
            for (tick in 1..6) {
                val ty = sy - 16f * zoom - tick * (baseH - 28f * zoom) / 7f
                drawLine(Color(0xFF334155), Offset(sx + 1f * zoom, ty), Offset(sx + 5.5f * zoom, ty), strokeWidth = 1.2f * zoom)
            }
            drawCircle(color = Color(0xFFEF4444), radius = 9.5f * zoom, center = Offset(sx, sy - 9f * zoom))
            val tempRatio = ((obj.probeMeasuredTempC - 0.0) / 140.0).toFloat().coerceIn(0.10f, 0.96f)
            val colH = (baseH - 22f * zoom) * tempRatio
            drawLine(
                color = Color(0xFFEF4444),
                start = Offset(sx, sy - 12f * zoom),
                end = Offset(sx, sy - 12f * zoom - colH),
                strokeWidth = 4f * zoom,
                cap = StrokeCap.Round
            )
        }

        // ---------- GLASS ROD / RETORT STAND / CONDENSER ----------
        spec.id == "chem_glass_rod" -> {
            drawRoundRect(
                color = Color(0x88BAE6FD),
                topLeft = Offset(sx - 3.5f * zoom, topY),
                size = Size(7f * zoom, baseH),
                cornerRadius = CornerRadius(3.5f * zoom, 3.5f * zoom)
            )
        }

        spec.id == "chem_retort_stand" -> {
            drawRoundRect(
                color = Color(0xFF334155),
                topLeft = Offset(leftX, sy - 12f * zoom),
                size = Size(baseW, 12f * zoom),
                cornerRadius = CornerRadius(4f * zoom, 4f * zoom)
            )
            drawLine(
                color = Color(0xFFCBD5E1),
                start = Offset(sx - baseW * 0.25f, sy - 12f * zoom),
                end = Offset(sx - baseW * 0.25f, topY),
                strokeWidth = 5f * zoom,
                cap = StrokeCap.Round
            )
        }

        spec.id == "chem_condenser" -> {
            drawRoundRect(
                color = Color(0x4438BDF8),
                topLeft = Offset(leftX, sy - baseH),
                size = Size(baseW, baseH),
                cornerRadius = CornerRadius(10f * zoom, 10f * zoom)
            )
            drawRoundRect(
                color = Color(0xFF93C5FD),
                topLeft = Offset(leftX, sy - baseH),
                size = Size(baseW, baseH),
                cornerRadius = CornerRadius(10f * zoom, 10f * zoom),
                style = Stroke(width = 2f * zoom)
            )
            // Cooling nozzles
            drawRect(Color(0xFF38BDF8), Offset(leftX + 18f * zoom, sy - baseH - 7f * zoom), Size(6f * zoom, 7f * zoom))
            drawRect(Color(0xFF38BDF8), Offset(leftX + baseW - 24f * zoom, sy), Size(6f * zoom, 7f * zoom))
            drawLine(Color(0xFFE0F2FE), Offset(leftX - 10f * zoom, sy - baseH * 0.5f), Offset(leftX + baseW + 10f * zoom, sy - baseH * 0.5f), strokeWidth = 3.2f * zoom)
        }

        // ---------- PENDULUM RIG ----------
        spec.id == "phys_pendulum_bob" -> {
            drawLine(Color(0xFF94A3B8), Offset(sx - 22f * zoom, topY), Offset(sx + 22f * zoom, topY), strokeWidth = 4f * zoom, cap = StrokeCap.Round)
            val armPx = baseH * 0.85f
            val bobX = sx + sin(obj.pendulumAngleRad).toFloat() * armPx
            val bobY = topY + cos(obj.pendulumAngleRad).toFloat() * armPx
            drawLine(color = Color(0xFFCBD5E1), start = Offset(sx, topY), end = Offset(bobX, bobY), strokeWidth = 2.2f * zoom)
            drawCircle(color = Color(0xFFF59E0B), radius = 13f * zoom, center = Offset(bobX, bobY))
        }

        // ---------- ELECTRICAL & OPTICAL INSTRUMENTS ----------
        spec.id == "phys_light_bulb" -> {
            val powerGlow = (obj.measuredPowerW / 8.0).toFloat().coerceIn(0f, 1f)
            if (powerGlow > 0.04f) {
                drawCircle(
                    brush = Brush.radialGradient(listOf(Color(0xFFFDE047).copy(alpha = powerGlow * 0.9f), Color.Transparent)),
                    radius = 58f * zoom,
                    center = Offset(sx, sy - 44f * zoom)
                )
            }
            drawCircle(
                color = if (powerGlow > 0.04f) Color(0xFFFEF08A) else Color(0x44E2E8F0),
                radius = 22f * zoom,
                center = Offset(sx, sy - 44f * zoom)
            )
            drawCircle(
                color = Color(0xFFBAE6FD),
                radius = 22f * zoom,
                center = Offset(sx, sy - 44f * zoom),
                style = Stroke(width = 2f * zoom)
            )
            drawRoundRect(
                color = Color(0xFF64748B),
                topLeft = Offset(sx - 12f * zoom, sy - 22f * zoom),
                size = Size(24f * zoom, 22f * zoom),
                cornerRadius = CornerRadius(4f * zoom, 4f * zoom)
            )
        }

        spec.id in setOf("phys_ammeter", "phys_voltmeter", "phys_galvanometer") -> {
            drawRoundRect(
                color = Color(0xFF1E293B),
                topLeft = Offset(leftX, topY + 8f * zoom),
                size = Size(baseW, baseH - 8f * zoom),
                cornerRadius = CornerRadius(12f * zoom, 12f * zoom)
            )
            drawRoundRect(
                color = Color(spec.accentColorHex),
                topLeft = Offset(leftX, topY + 8f * zoom),
                size = Size(baseW, baseH - 8f * zoom),
                cornerRadius = CornerRadius(12f * zoom, 12f * zoom),
                style = Stroke(width = 2.2f * zoom)
            )
            // White analog dial window + live deflecting needle
            val dialCenter = Offset(sx, sy - baseH * 0.42f)
            drawCircle(color = Color(0xFFF8FAFC), radius = 21f * zoom, center = dialCenter)
            val normDeflect = if (spec.id == "phys_ammeter") {
                (obj.measuredCurrentA / 2.5).toFloat().coerceIn(0f, 1f)
            } else {
                (obj.measuredVoltageV / 24.0).toFloat().coerceIn(0f, 1f)
            }
            val needleAngle = (-145f + normDeflect * 110f) * (PI.toFloat() / 180f)
            drawLine(
                color = Color(0xFFEF4444),
                start = dialCenter,
                end = Offset(dialCenter.x + cos(needleAngle) * 16f * zoom, dialCenter.y + sin(needleAngle) * 16f * zoom),
                strokeWidth = 2.4f * zoom,
                cap = StrokeCap.Round
            )
        }

        spec.id == "phys_plug_key" -> {
            drawRoundRect(color = Color(0xFF334155), topLeft = Offset(leftX, sy - 22f * zoom), size = Size(baseW, 22f * zoom), cornerRadius = CornerRadius(6f * zoom, 6f * zoom))
            drawCircle(Color(0xFFF59E0B), 5f * zoom, Offset(sx - 18f * zoom, sy - 24f * zoom))
            drawCircle(Color(0xFFF59E0B), 5f * zoom, Offset(sx + 18f * zoom, sy - 24f * zoom))
            val bladeEndY = if (obj.switchClosed) sy - 24f * zoom else sy - 50f * zoom
            drawLine(Color(0xFFE2E8F0), Offset(sx - 18f * zoom, sy - 24f * zoom), Offset(sx + 18f * zoom, bladeEndY), strokeWidth = 4f * zoom, cap = StrokeCap.Round)
        }

        spec.id == "phys_optical_bench" -> {
            drawRoundRect(
                color = Color(0xFF475569),
                topLeft = Offset(leftX, sy - baseH),
                size = Size(baseW, baseH * 0.72f),
                cornerRadius = CornerRadius(4f * zoom, 4f * zoom)
            )
        }

        spec.id == "phys_convex_lens" -> {
            val lensPath = Path().apply {
                moveTo(sx, topY)
                quadraticTo(sx + baseW * 0.34f, sy - baseH * 0.5f, sx, sy)
                quadraticTo(sx - baseW * 0.34f, sy - baseH * 0.5f, sx, topY)
                close()
            }
            drawPath(lensPath, Color(0x557DD3FC))
            drawPath(lensPath, Color(0xFFBAE6FD), style = Stroke(width = 2.2f * zoom))
        }

        spec.id == "phys_glass_prism" -> {
            val tri = Path().apply {
                moveTo(sx, topY + 6f * zoom)
                lineTo(leftX + 6f * zoom, sy)
                lineTo(leftX + baseW - 6f * zoom, sy)
                close()
            }
            drawPath(tri, color = Color(0x557DD3FC))
            drawPath(tri, color = Color(0xFFBAE6FD), style = Stroke(width = 2.2f * zoom))
        }

        else -> {
            val boxColor = Color(spec.accentColorHex)
            drawRoundRect(
                color = boxColor.copy(alpha = 0.28f),
                topLeft = Offset(leftX, topY + 12f * zoom),
                size = Size(baseW, baseH - 12f * zoom),
                cornerRadius = CornerRadius(12f * zoom, 12f * zoom)
            )
            drawRoundRect(
                color = boxColor,
                topLeft = Offset(leftX, topY + 12f * zoom),
                size = Size(baseW, baseH - 12f * zoom),
                cornerRadius = CornerRadius(12f * zoom, 12f * zoom),
                style = Stroke(width = 2.2f * zoom)
            )
        }
    }

    // Crisp Readable Pill Badge below instrument (high-contrast dark glass pill + light typography)
    val hudText = buildString {
        append(obj.label.take(15))
        if (obj.isBroken) {
            append(" · BROKEN")
        } else if (obj.readingDisplay.isNotBlank()) {
            append(" · ${obj.readingDisplay}")
        } else if (obj.liquidVolumeMl > 0.5f) {
            append(" · ${obj.liquidVolumeMl.roundToInt()}mL ")
            append(
                when (simState.temperatureScale) {
                    TemperatureScale.CELSIUS -> "${obj.tempC.roundToInt()}°C"
                    TemperatureScale.KELVIN -> "${(obj.tempC + 273.15).roundToInt()}K"
                    TemperatureScale.FAHRENHEIT -> "${(obj.tempC * 9 / 5 + 32).roundToInt()}°F"
                }
            )
        }
    }

    val canvas = drawContext.canvas.nativeCanvas
    val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (obj.isBroken) android.graphics.Color.rgb(254, 202, 202) else android.graphics.Color.rgb(241, 245, 249)
        textSize = (11.5f * zoom).coerceIn(18f, 30f)
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    val textW = txtPaint.measureText(hudText)
    val labelY = sy + (22f * zoom).coerceIn(18f, 32f)
    val pillRect = RectF(
        sx - textW * 0.5f - 10f,
        labelY - txtPaint.textSize,
        sx + textW * 0.5f + 10f,
        labelY + 7f
    )
    val pillBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (isSelected) android.graphics.Color.argb(235, 14, 116, 144) else android.graphics.Color.argb(215, 15, 23, 42)
    }
    canvas.drawRoundRect(pillRect, 10f, 10f, pillBg)
    canvas.drawText(hudText, sx, labelY, txtPaint)
}
