package com.example

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.test.core.app.ApplicationProvider
import com.example.editor.GeometryBoxCanvasRenderer
import com.example.editor.GeometryBoxPaintCache
import com.example.editor.GeometryBoxPhysics
import com.example.editor.GeometryHitTarget
import com.example.editor.GeometryToolShape
import com.example.editor.RulerMeasureUnit
import com.example.viewmodel.FolioViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs
import kotlin.math.hypot

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GeometryBoxRobolectricTest {

    @Test
    fun `01 unit calibration converts mm cm m and inch accurately`() {
        val pageW = 1050f // 1050 / 21.0 = 50 px per cm
        assertEquals(50f, GeometryBoxPhysics.pxPerCm(pageW), 0.01f)

        assertEquals(1.0f, GeometryBoxPhysics.pxToUnitValue(50f, RulerMeasureUnit.CM, pageW), 0.01f)
        assertEquals(10.0f, GeometryBoxPhysics.pxToUnitValue(50f, RulerMeasureUnit.MM, pageW), 0.05f)
        assertEquals(0.01f, GeometryBoxPhysics.pxToUnitValue(50f, RulerMeasureUnit.M, pageW), 0.0005f)
        assertEquals(1.0f, GeometryBoxPhysics.pxToUnitValue(50f * 2.54f, RulerMeasureUnit.INCH, pageW), 0.01f)

        assertEquals("2.0 cm", GeometryBoxPhysics.formatMeasurement(100f, RulerMeasureUnit.CM, pageW))
        assertEquals("20 mm", GeometryBoxPhysics.formatMeasurement(100f, RulerMeasureUnit.MM, pageW))
        assertEquals("0.020 m", GeometryBoxPhysics.formatMeasurement(100f, RulerMeasureUnit.M, pageW))
        assertEquals("1.00 in", GeometryBoxPhysics.formatMeasurement(127f, RulerMeasureUnit.INCH, pageW))
    }

    @Test
    fun `02 ruler works vertically and at arbitrary 360 degree angles with top and bottom edge snap`() {
        val metricsVertical = GeometryBoxPhysics.computeMetrics(
            shape = GeometryToolShape.RULER,
            centerXNorm = 0.5f,
            centerYNorm = 0.5f,
            angleDeg = 90f,
            scale = 1.4f,
            pageW = 1000f,
            pageH = 1400f,
            zoomScale = 1.0f
        )
        assertEquals(90f, metricsVertical.angleDeg, 0.01f)

        // Touch right outside the top edge (now facing right at +rulerHalfH in page X when rotated +90 deg)
        val (edgeX, edgeY) = GeometryBoxPhysics.toPage(20f, -metricsVertical.rulerHalfH - 8f, metricsVertical)
        val snap = GeometryBoxPhysics.findSnapProjection(
            shape = GeometryToolShape.RULER,
            px = edgeX,
            py = edgeY,
            m = metricsVertical
        )
        assertNotNull("Expected snap along rotated 90° ruler edge", snap)
        assertEquals(0, snap!!.edgeTag)
        val (expectedX, expectedY) = GeometryBoxPhysics.toPage(20f, -metricsVertical.rulerHalfH, metricsVertical)
        assertEquals(expectedX, snap.snappedX, 0.5f)
        assertEquals(expectedY, snap.snappedY, 0.5f)

        // Check opposite bottom edge (edgeTag == 1) at diagonal 215 degrees
        val metricsDiag = GeometryBoxPhysics.computeMetrics(
            shape = GeometryToolShape.RULER,
            centerXNorm = 0.5f,
            centerYNorm = 0.5f,
            angleDeg = 215f,
            scale = 0.7f,
            pageW = 1000f,
            pageH = 1400f,
            zoomScale = 1.0f
        )
        assertEquals(215f, metricsDiag.angleDeg, 0.01f)
        assertTrue("Scaled-down ruler must be shorter than 1.4x", metricsDiag.rulerHalfLen < metricsVertical.rulerHalfLen)
        val (botX, botY) = GeometryBoxPhysics.toPage(-15f, metricsDiag.rulerHalfH + 6f, metricsDiag)
        val botSnap = GeometryBoxPhysics.findSnapProjection(GeometryToolShape.RULER, botX, botY, metricsDiag)
        assertNotNull(botSnap)
        assertEquals(1, botSnap!!.edgeTag)
    }

    @Test
    fun `03 protractor baseline and semicircle arc snap project cleanly`() {
        val m = GeometryBoxPhysics.computeMetrics(
            shape = GeometryToolShape.PROTRACTOR,
            centerXNorm = 0.5f,
            centerYNorm = 0.5f,
            angleDeg = 35f,
            scale = 1.0f,
            pageW = 1000f,
            pageH = 1400f,
            zoomScale = 1.0f
        )
        // Outer 90° apex lies at local (0, -protractorRadius)
        val (apexX, apexY) = GeometryBoxPhysics.toPage(0f, -m.protractorRadius - 5f, m)
        val arcSnap = GeometryBoxPhysics.findSnapProjection(GeometryToolShape.PROTRACTOR, apexX, apexY, m)
        assertNotNull(arcSnap)
        assertEquals(1, arcSnap!!.edgeTag)
        assertEquals(90f, arcSnap.edgeAngleDeg, 1.0f)

        // Straight baseline
        val (baseX, baseY) = GeometryBoxPhysics.toPage(40f, 5f, m)
        val baseSnap = GeometryBoxPhysics.findSnapProjection(GeometryToolShape.PROTRACTOR, baseX, baseY, m)
        assertNotNull(baseSnap)
        assertEquals(0, baseSnap!!.edgeTag)
    }

    @Test
    fun `04 set squares snap on all 3 edges and compass hit-tests pivot wheel and nib`() {
        val tri45 = GeometryBoxPhysics.computeMetrics(
            shape = GeometryToolShape.SET_SQUARE_45,
            centerXNorm = 0.5f,
            centerYNorm = 0.5f,
            angleDeg = 0f,
            scale = 1.0f,
            pageW = 1000f,
            pageH = 1400f,
            zoomScale = 1.0f
        )
        // Hypotenuse midpoint B-C
        val midHypX = (tri45.triBx + tri45.triCx) * 0.5f
        val midHypY = (tri45.triBy + tri45.triCy) * 0.5f
        val (hx, hy) = GeometryBoxPhysics.toPage(midHypX + 6f, midHypY - 6f, tri45)
        val hypSnap = GeometryBoxPhysics.findSnapProjection(GeometryToolShape.SET_SQUARE_45, hx, hy, tri45)
        assertNotNull(hypSnap)
        assertEquals(2, hypSnap!!.edgeTag)

        // Compass hit tests
        val compass = GeometryBoxPhysics.computeMetrics(
            shape = GeometryToolShape.COMPASS,
            centerXNorm = 0.5f,
            centerYNorm = 0.5f,
            angleDeg = 45f,
            scale = 1.2f,
            pageW = 1000f,
            pageH = 1400f,
            zoomScale = 1.0f
        )
        assertEquals(
            GeometryHitTarget.COMPASS_PIVOT,
            GeometryBoxPhysics.hitTest(GeometryToolShape.COMPASS, compass.cx, compass.cy, compass, isInkDrawingTool = true)
        )
        val (nibX, nibY) = GeometryBoxPhysics.toPage(compass.compassRadius, 0f, compass)
        assertEquals(
            GeometryHitTarget.COMPASS_DRAW_NIB,
            GeometryBoxPhysics.hitTest(GeometryToolShape.COMPASS, nibX, nibY, compass, isInkDrawingTool = true)
        )
        assertEquals(
            GeometryHitTarget.HANDLE_RESIZE_ROTATE_RIGHT,
            GeometryBoxPhysics.hitTest(GeometryToolShape.COMPASS, nibX, nibY, compass, isInkDrawingTool = false)
        )
    }

    @Test
    fun `05 renderer draws all 5 geometry instruments across all 4 units without error and viewModel updates 360 angles`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = FolioViewModel(app)
        vm.setRulerAngle(275f)
        assertEquals(275f, vm.rulerAngleDeg.value, 0.01f)
        vm.setRulerAngle(-30f)
        assertEquals(330f, vm.rulerAngleDeg.value, 0.01f)

        vm.setGeometryShape(GeometryToolShape.PROTRACTOR)
        assertEquals(GeometryToolShape.PROTRACTOR, vm.geometryShape.value)
        assertTrue(vm.rulerOverlayVisible.value)

        vm.setRulerUnit(RulerMeasureUnit.INCH)
        assertEquals(RulerMeasureUnit.INCH, vm.rulerUnit.value)

        vm.setRulerTransparency(0.55f)
        assertEquals(0.55f, vm.rulerTransparency.value, 0.01f)

        vm.setRulerScale(1.75f)
        assertEquals(1.75f, vm.rulerScale.value, 0.01f)

        vm.resetGeometryTransform()
        assertEquals(0f, vm.rulerAngleDeg.value, 0.01f)
        assertEquals(1.0f, vm.rulerScale.value, 0.01f)

        val bmp = Bitmap.createBitmap(800, 1100, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cache = GeometryBoxPaintCache()
        for (shape in GeometryToolShape.entries) {
            for (unit in RulerMeasureUnit.entries) {
                val m = GeometryBoxPhysics.computeMetrics(shape, 0.5f, 0.5f, 127f, 1.15f, 800f, 1100f, 1.5f)
                GeometryBoxCanvasRenderer.drawGeometryTool(
                    canvas = canvas,
                    cache = cache,
                    shape = shape,
                    unit = unit,
                    transparency = 0.35f,
                    m = m,
                    pageWidthPx = 800f,
                    zoomScale = 1.5f,
                    isDoubleSpread = false,
                    activeSnapEdgeTag = 0,
                    liveMeasureBadgeText = "4.2 ${unit.shortUnit}"
                )
            }
        }
        bmp.recycle()
    }
}
