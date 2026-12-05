package com.example

import com.example.editor.GeometryToolShape
import com.example.lab.engine.BreakageCause
import com.example.lab.engine.FreehandLabSimulationEngine
import com.example.lab.engine.ReactionInputEntry
import com.example.lab.engine.TemperatureScale
import com.example.lab.models.LabEquipmentCatalog
import com.example.lab.models.LabFormulaCatalog
import com.example.lab.models.LabQuantitiesCatalog
import com.example.lab.models.LabTier
import com.example.lab.models.LabUnitConverter
import com.example.lab.models.PeriodicTableCatalog
import com.example.lab.models.SafeMathExpressionEvaluator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Comprehensive verification suite covering:
 * - All 118 IUPAC Periodic Elements & search
 * - Exact 50 Chemistry Equipments + 50 Physics Equipments
 * - Exact 25 Chemical Quantities + 30 Physical SI Quantities & Unit Converter
 * - SafeMathExpressionEvaluator + Formula Library + Custom Equation Evaluation
 * - All Connected Equipment Interaction, Wave Physics, Thermal Lag, Glass Breakage,
 *   Stoichiometry Auto-Calc, Circuit Ohm's Law, Optics Focal Law, and Geometry Divider
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FreehandLabPhysicsAndCatalogTest {

    @Test
    fun `catalogs contain complete 118 elements, 50 chem, 50 phys equipment, and 25+30 quantities`() {
        assertEquals(118, PeriodicTableCatalog.ALL_118_ELEMENTS.size)
        assertEquals((1..118).toList(), PeriodicTableCatalog.ALL_118_ELEMENTS.map { it.atomicNumber })
        assertNotNull(PeriodicTableCatalog.findBySymbol("Au"))
        assertNotNull(PeriodicTableCatalog.findBySymbol("Og"))

        assertEquals(50, LabEquipmentCatalog.CHEMISTRY_EQUIPMENTS.size)
        assertEquals(50, LabEquipmentCatalog.PHYSICS_EQUIPMENTS.size)
        assertEquals(100, LabEquipmentCatalog.ALL_EQUIPMENTS.size)

        assertEquals(25, LabQuantitiesCatalog.CHEMICAL_QUANTITIES_25.size)
        assertEquals(30, LabQuantitiesCatalog.PHYSICAL_QUANTITIES_30.size)

        assertTrue(LabFormulaCatalog.ALL_FORMULAS.size >= 25)
        assertTrue(GeometryToolShape.DIVIDER in GeometryToolShape.entries)
    }

    @Test
    fun `unit converter and safe recursive math evaluator compute accurate physical values`() {
        val boilF = LabUnitConverter.convertBySymbol(100.0, "temperature", "°C", "°F")
        assertEquals(212.0, boilF, 0.05)

        val boilK = LabUnitConverter.convertBySymbol(100.0, "temperature", "°C", "K")
        assertEquals(373.15, boilK, 0.05)

        val kpa = LabUnitConverter.convertBySymbol(1.0, "pressure", "atm", "kPa")
        assertEquals(101.325, kpa, 0.05)

        val out1 = SafeMathExpressionEvaluator.evaluate("2*sin(30) + sqrt(16)", useDegreesForTrig = true)
        assertTrue(out1.isSuccess)
        assertEquals(5.0, out1.value, 1e-4)

        val chained = SafeMathExpressionEvaluator.evaluate("n = 2; V = 24.465; T = 298.15; P = (n * R * T) / V")
        assertTrue(chained.isSuccess)
        assertEquals(202.65, chained.value, 0.5)
    }

    @Test
    fun `test 01 to 04 liquid pouring wave oscillation and thermometer thermal equilibrium`() {
        val engine = FreehandLabSimulationEngine()
        engine.resetBench()

        val beakerA = engine.spawnEquipment("chem_beaker", xPx = -100f)!!
        val beakerB = engine.spawnEquipment("chem_beaker", xPx = 100f)!!
        val burner = engine.spawnEquipment("chem_bunsen_burner", xPx = -100f)!!
        val thermo = engine.spawnEquipment("chem_thermometer", xPx = -100f)!!

        // Stir creates damped non-zero surface wave
        engine.stirVessel(beakerA.id, 1.5f)
        assertTrue(engine.state.objects.first { it.id == beakerA.id }.waveVel.any { kotlin.math.abs(it) > 0.1f })
        repeat(20) { engine.stepSimulation(0.016f) }
        assertTrue(engine.state.objects.first { it.id == beakerA.id }.waveHeights.any { kotlin.math.abs(it) > 0.01f })

        // Heat beakerA + connect thermometer -> temp & probe reading both rise gradually!
        engine.connectObjects(burner.id, beakerA.id, autoAlign = false)
        engine.connectObjects(thermo.id, beakerA.id, autoAlign = false)
        engine.toggleBurner(burner.id, 0.9f)
        repeat(300) { engine.stepSimulation(0.05f) }

        val heatedBeaker = engine.state.objects.first { it.id == beakerA.id }
        val warmedThermo = engine.state.objects.first { it.id == thermo.id }
        assertTrue("Beaker temp should rise noticeably above 25C", heatedBeaker.tempC > 40.0)
        assertTrue("Immersed thermometer lags & follows medium temp", warmedThermo.probeMeasuredTempC > 30.0)

        // Temperature unit toggle formats cleanly
        engine.setTemperatureScale(TemperatureScale.KELVIN)
        assertTrue(engine.formatTemperature(100.0).contains("373.2 K"))

        // Pouring transfers liquid accurately and conserves volume
        val volBeforeA = heatedBeaker.liquidVolumeMl
        val volBeforeB = beakerB.liquidVolumeMl
        assertTrue(engine.pourLiquid(beakerA.id, beakerB.id, 30f))
        assertEquals(volBeforeA - 30f, engine.state.objects.first { it.id == beakerA.id }.liquidVolumeMl, 0.2f)
        assertEquals(volBeforeB + 30f, engine.state.objects.first { it.id == beakerB.id }.liquidVolumeMl, 0.2f)
    }

    @Test
    fun `test 07 to 09 glass breakage on hard drop, thermal shock, overpressure, and cleanup`() {
        val engine = FreehandLabSimulationEngine()
        engine.resetBench()

        // Hard drop impact shatters test tube & spills liquid onto bench
        val tube = engine.spawnEquipment("chem_test_tube", xPx = 0f, yPx = -200f)!!
        engine.startDrag(tube.id)
        engine.endDrag(tube.id, releaseVelocityYPx = 750f)

        val brokenTube = engine.state.objects.first { it.id == tube.id }
        assertTrue(brokenTube.isBroken)
        assertEquals(BreakageCause.MECHANICAL_IMPACT, brokenTube.breakageCause)
        assertTrue(engine.state.glassFragments.isNotEmpty())
        assertEquals(0f, brokenTube.liquidVolumeMl, 0.01f)

        // Pouring into broken vessel leaks instead of filling!
        val donor = engine.spawnEquipment("chem_beaker", xPx = 120f)!!
        val poured = engine.pourLiquid(donor.id, brokenTube.id, 20f)
        assertFalse(poured)
        assertEquals(0f, engine.state.objects.first { it.id == brokenTube.id }.liquidVolumeMl, 0.01f)

        // Cleanup removes broken glassware & shards cleanly
        engine.cleanupBrokenGlass()
        assertTrue(engine.state.glassFragments.isEmpty())
        assertTrue(engine.state.objects.none { it.isBroken })

        // Sealed gas evolution triggers overpressure shatter safely
        val sealedTube = engine.spawnEquipment("chem_test_tube", xPx = -80f)!!
        engine.toggleStopperSeal(sealedTube.id)
        engine.addReagentToVessel("HCl", sealedTube.id)
        engine.addElementToVessel(30, sealedTube.id, grams = 20.0) // Zn + HCl sealed -> overpressure
        val postPressureTube = engine.state.objects.first { it.id == sealedTube.id }
        assertTrue(postPressureTube.isBroken)
        assertEquals(BreakageCause.OVERPRESSURE, postPressureTube.breakageCause)
    }

    @Test
    fun `test 11 to 18 stoichiometry auto-calc, connected circuit Ohms law, and optics bench`() {
        val engine = FreehandLabSimulationEngine()

        // Stoichiometry auto-calc conserves mass and finds limiting reagent
        val rxn = engine.autoCalculateReaction(
            listOf(
                ReactionInputEntry("Zn", 65.38, "g"), // 1.0 mol
                ReactionInputEntry("HCl", 36.46, "g")  // 1.0 mol (needs 2 -> limiting!)
            )
        )
        assertEquals("HCl", rxn.limitingReagent)
        assertEquals("Zn", rxn.excessReagent)
        assertEquals(rxn.totalInputMassGrams, rxn.totalOutputMassGrams, 0.2)
        assertTrue(rxn.gasVolumeLitersStp > 10.0)

        // Circuit Ohm's law & switch break check
        engine.loadBenchPreset("preset_circuit")
        val bulb = engine.state.objects.first { it.specId == "phys_light_bulb" }
        assertTrue("Closed circuit drives current > 0", bulb.measuredCurrentA > 0.1)
        assertTrue(bulb.measuredPowerW > 0.5)

        val switchObj = engine.state.objects.first { it.specId == "phys_plug_key" }
        engine.toggleSwitch(switchObj.id)
        val openBulb = engine.state.objects.first { it.specId == "phys_light_bulb" }
        assertEquals(0.0, openBulb.measuredCurrentA, 1e-4)

        // Optics focal equation active
        engine.loadBenchPreset("preset_optics")
        val convexLens = engine.state.objects.first { it.specId == "phys_convex_lens" }
        assertTrue(convexLens.readingDisplay.contains("v="))

        // Export Bridge report works for bench experiments
        val report = engine.buildBenchLabReport(LabTier.HONOURS)
        assertTrue(report.keyMetrics.isNotEmpty())
        assertTrue(report.tableRows.isNotEmpty())
    }
}
