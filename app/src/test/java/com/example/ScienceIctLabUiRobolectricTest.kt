package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.example.lab.engine.FreehandLabSimulationEngine
import com.example.ui.screens.lab.ScienceIctLabRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Verifies both simulation stability (no shatter on startup for any mounted rig)
 * and real landscape Compose UI rendering, Notepad-style rail collapse/expand,
 * and calculator/control interactions for Science & ICT Practical Lab.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w840dp-h390dp-land")
class ScienceIctLabUiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `all 5 presets remain intact without shattering across simulation frames`() {
        val engine = FreehandLabSimulationEngine()
        for (preset in engine.WORKBENCH_PRESETS) {
            engine.loadBenchPreset(preset.id)
            repeat(90) { engine.stepSimulation(0.016f) }
            assertFalse(
                "Preset ${preset.id} must NOT shatter glassware on startup",
                engine.state.objects.any { it.isBroken }
            )
            assertTrue(
                "Preset ${preset.id} must NOT spawn glass shards on startup",
                engine.state.glassFragments.isEmpty()
            )
        }
    }

    @Test
    fun `coolVessel lowers temp and quickConnectNearest links thermometer to beaker`() {
        val engine = FreehandLabSimulationEngine()
        engine.resetBench()
        val beaker = engine.spawnEquipment("chem_beaker", xPx = 0f)!!
        val thermo = engine.spawnEquipment("chem_thermometer", xPx = 40f)!!
        assertTrue(engine.quickConnectNearest(thermo.id))
        assertTrue(engine.state.connections.any {
            (it.fromObjectId == thermo.id && it.toObjectId == beaker.id) ||
                (it.fromObjectId == beaker.id && it.toObjectId == thermo.id)
        })
        val tempBefore = engine.state.objects.first { it.id == beaker.id }.tempC
        engine.coolVessel(beaker.id, 12.0)
        val tempAfter = engine.state.objects.first { it.id == beaker.id }.tempC
        assertEquals(tempBefore - 12.0, tempAfter, 0.1)
    }

    @Test
    fun `landscape science lab renders open 3D bench, collapsed notepad rails, and toggles drawers cleanly`() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            Box(modifier = Modifier.size(width = 840.dp, height = 390.dp)) {
                ScienceIctLabRoute(
                    allDocuments = emptyList(),
                    onExportReportPdf = {},
                    onCreateNoteFromReport = {},
                    onAppendReportToNote = { _, _ -> },
                    onBack = {}
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(300)
        composeRule.waitForIdle()

        // 1. Central 3D Workbench, Slim Left/Right Rails, and Bottom Bar render immediately
        composeRule.onNodeWithTag("lab_3d_workbench_canvas").assertIsDisplayed()
        composeRule.onNodeWithTag("lab_left_rail").assertIsDisplayed()
        composeRule.onNodeWithTag("lab_right_rail").assertIsDisplayed()
        composeRule.onNodeWithTag("lab_selected_object_bar").assertIsDisplayed()

        // 2. Startup preset is intact — Clean Shards button must NOT appear!
        composeRule.onNodeWithTag("lab_cleanup_glass_button").assertDoesNotExist()

        // 3. Drawers start collapsed (Notepad-style) leaving center bench unobstructed
        composeRule.onNodeWithTag("lab_left_tray").assertDoesNotExist()
        composeRule.onNodeWithTag("lab_right_tray").assertDoesNotExist()

        // 4. Tap Left Rail "118" -> Chemistry drawer opens; tap again -> collapses cleanly
        composeRule.onNodeWithTag("lab_left_tab_elements").performClick()
        composeRule.mainClock.advanceTimeBy(800)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("lab_left_tray").assertIsDisplayed()

        composeRule.onNodeWithTag("lab_left_tab_elements").performClick()
        composeRule.mainClock.advanceTimeBy(800)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("lab_left_tray").assertDoesNotExist()

        // 5. Tap Right Rail "Phys" -> Physics drawer opens; tap "Calc" -> Scientific Calc opens
        composeRule.onNodeWithTag("lab_right_tab_equip").performClick()
        composeRule.mainClock.advanceTimeBy(800)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("lab_right_tray").assertIsDisplayed()

        composeRule.onNodeWithTag("lab_toggle_calc_rail_button").performClick()
        composeRule.mainClock.advanceTimeBy(800)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("lab_sci_calc_window").assertIsDisplayed()
    }
}
