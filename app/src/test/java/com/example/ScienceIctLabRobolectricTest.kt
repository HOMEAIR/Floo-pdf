package com.example

import android.app.Application
import androidx.compose.ui.geometry.Offset
import androidx.test.core.app.ApplicationProvider
import com.example.lab.engine.RocketSimulationEngine
import com.example.lab.engine.StemLabsEngine
import com.example.lab.export.LabExportBridge
import com.example.lab.models.ChemistryPresets
import com.example.lab.models.LabTier
import com.example.lab.models.LogicGateKind
import com.example.lab.models.MathSurfacePreset
import com.example.lab.models.PhysicalConstants
import com.example.lab.models.RocketPresets
import com.example.lab.renderer.Vec3D
import com.example.lab.renderer.project3D
import com.example.viewmodel.AppScreen
import com.example.viewmodel.DashboardSection
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ScienceIctLabRobolectricTest {

    @Test
    fun `01 rocket engine honors US standard atmosphere and inverse square gravity`() {
        val rhoSL = RocketSimulationEngine.densityKgM3(0.0)
        val rhoHigh = RocketSimulationEngine.densityKgM3(25_000.0)
        assertEquals(PhysicalConstants.SEA_LEVEL_DENSITY_KG_M3, rhoSL, 0.001)
        assertTrue(rhoHigh < rhoSL * 0.1)

        val g0 = RocketSimulationEngine.gravityAtAlt(0.0)
        val g400km = RocketSimulationEngine.gravityAtAlt(400_000.0)
        assertTrue(g0 in 9.75..9.86)
        assertTrue(g400km < g0 && g400km > 8.4)
    }

    @Test
    fun `02 rocket simulation tiers run RK4 and NASA tier reaches Karman line`() = runBlocking {
        val cfgHonours = RocketPresets.forTier(LabTier.HONOURS)
        val resHonours = RocketSimulationEngine.simulate(cfgHonours, lowRamMode = false)
        assertTrue(resHonours.theoreticalDeltaVMps > 4_000.0)
        assertTrue(resHonours.apogeeAltitudeM > 50_000.0)
        assertNotNull(resHonours.stage1SepTimeSec)

        val cfgNasa = RocketPresets.forTier(LabTier.RESEARCH_NASA)
        val resNasa = RocketSimulationEngine.simulate(cfgNasa, lowRamMode = false)
        assertTrue(resNasa.reachedSpaceKarmanLine)
        assertTrue(resNasa.pitchSweepCurve.isNotEmpty())

        val resLowRam = RocketSimulationEngine.simulate(cfgNasa, lowRamMode = true)
        assertTrue(resLowRam.telemetry.size <= resNasa.telemetry.size)
        assertTrue(resLowRam.pitchSweepCurve.isEmpty())
    }

    @Test
    fun `03 chemistry simulator detects limiting reagent exothermic vs endothermic and gas hazard`() = runBlocking {
        val zincAcid = ChemistryPresets.ALL.first { it.id == "zinc_hcl" }
        val exoRes = StemLabsEngine.simulateReaction(
            spec = zincAcid,
            gramsA = 65.38, // 1.0 mol Zn
            gramsB = 36.46, // 1.0 mol HCl (needs 2 mol per Zn -> HCl is limiting!)
            initialTempC = 25.0,
            solutionVolumeL = 0.25,
            tier = LabTier.HONOURS,
            lowRamMode = false
        )
        assertEquals("HCl", exoRes.limitingReagentName)
        assertTrue(exoRes.peakTempCelsius > 65.0)
        assertTrue(exoRes.gasVolumeLitersAtSTP > 2.0)
        assertNotNull(exoRes.hazardTriggered)

        val coldPack = ChemistryPresets.ALL.first { it.id == "cold_pack" }
        val endoRes = StemLabsEngine.simulateReaction(
            spec = coldPack,
            gramsA = 40.0,
            gramsB = 100.0,
            initialTempC = 25.0,
            solutionVolumeL = 0.4,
            tier = LabTier.FOUNDATIONAL,
            lowRamMode = false
        )
        assertTrue(endoRes.deltaHKJ > 0.0)
        assertTrue(endoRes.peakTempCelsius < 25.0)
    }

    @Test
    fun `04 math 3d surface grid evaluates extrema and honors low ram resolution reduction`() = runBlocking {
        val hiGrid = StemLabsEngine.evaluateSurfaceGrid(
            preset = MathSurfacePreset.WAVE_RIPPLE,
            amplitudeScale = 1.2f,
            frequencyScale = 1.0f,
            tier = LabTier.RESEARCH_NASA,
            lowRamMode = false
        )
        val loGrid = StemLabsEngine.evaluateSurfaceGrid(
            preset = MathSurfacePreset.WAVE_RIPPLE,
            amplitudeScale = 1.2f,
            frequencyScale = 1.0f,
            tier = LabTier.RESEARCH_NASA,
            lowRamMode = true
        )
        assertTrue(hiGrid.gridResolution > loGrid.gridResolution)
        assertTrue(hiGrid.zMax > hiGrid.zMin)
    }

    @Test
    fun `05 ict half adder ieee754 and dijkstra routing update dynamically`() {
        val stateA = StemLabsEngine.evaluateIctState(
            gateKind = LogicGateKind.HALF_ADDER,
            inputA = true,
            inputB = true,
            ieeeFloatValue = 12.375f,
            coreACongestion = 1.0f,
            coreBCongestion = 4.0f
        )
        assertEquals(false, stateA.outputPrimary) // Sum = 0
        assertEquals(true, stateA.outputCarry)    // Carry = 1
        assertEquals("0x41460000", stateA.ieeeHex)
        assertTrue("R2" in stateA.shortestPathNodes)

        val stateB = StemLabsEngine.evaluateIctState(
            gateKind = LogicGateKind.XOR,
            inputA = true,
            inputB = false,
            ieeeFloatValue = -1.0f,
            coreACongestion = 5.0f,
            coreBCongestion = 1.0f
        )
        assertEquals(true, stateB.outputPrimary)
        assertEquals("0xBF800000", stateB.ieeeHex)
        assertTrue("R3" in stateB.shortestPathNodes)
    }

    @Test
    fun `06 lab export bridge generates A4 PDF report and 3D camera projects cleanly`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val rocketRes = RocketSimulationEngine.simulate(RocketPresets.forTier(LabTier.HONOURS), lowRamMode = true)
        val report = RocketSimulationEngine.buildRocketLabReport(rocketRes)

        val tmpDir = File(context.cacheDir, "lab_test_pdfs").apply { mkdirs() }
        val outPdf = LabExportBridge.generateLabReportPdf(context, report, tmpDir)
        assertNotNull(outPdf)
        assertTrue(outPdf!!.exists() && outPdf.length() > 500L)

        val proj = project3D(
            p = Vec3D(1f, 2f, 0f),
            yawRad = 0f,
            pitchRad = 0f,
            scalePx = 50f,
            center = Offset(200f, 200f)
        )
        assertTrue(proj.visible)
        assertTrue(proj.x > 200f && proj.y < 200f)

        assertTrue(AppScreen.SCIENCE_ICT_LAB in AppScreen.entries)
        assertTrue(DashboardSection.SCIENCE_LAB in DashboardSection.entries)
    }
}
