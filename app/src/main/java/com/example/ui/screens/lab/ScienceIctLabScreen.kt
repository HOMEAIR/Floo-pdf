package com.example.ui.screens.lab

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.ToggleOn
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.core.database.DocumentCategory
import com.example.core.database.DocumentEntity
import com.example.lab.engine.FixedStepClock
import com.example.lab.engine.FreehandLabSimulationEngine
import com.example.lab.engine.LabAcousticEngine
import com.example.lab.engine.LabBenchObject
import com.example.lab.engine.RocketSimulationEngine
import com.example.lab.engine.StemLabsEngine
import com.example.lab.engine.TemperatureScale
import com.example.lab.models.ChemistryPresets
import com.example.lab.models.ChemistrySimulationResult
import com.example.lab.models.CustomFormulaSpec
import com.example.lab.models.EquipmentRole
import com.example.lab.models.LabDiscipline
import com.example.lab.models.LabExperimentReport
import com.example.lab.models.LabTier
import com.example.lab.models.LogicGateKind
import com.example.lab.models.MathSurfaceGrid
import com.example.lab.models.MathSurfacePreset
import com.example.lab.models.PeriodicTableCatalog
import com.example.lab.models.RocketPresets
import com.example.lab.models.RocketSimulationResult
import com.example.lab.renderer.ChemistryApparatus3DCanvas
import com.example.lab.renderer.IctTopologyAndCircuitCanvas
import com.example.lab.renderer.LabWorkbench3DRenderer
import com.example.lab.renderer.MathSurface3DCanvas
import com.example.lab.renderer.Rocket3DCanvas
import com.example.lab.renderer.orbit3DGesture
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

private enum class LabStudioMode(val label: String) {
    PRACTICAL_BENCH("3D Bench"),
    PHYSICS_ROCKET("Rocket"),
    CHEM_KINETICS("Reactor"),
    MATH_3D("Math 3D"),
    ICT_SYSTEMS("ICT")
}

private tailrec fun Context.findLabHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findLabHostActivity()
    else -> null
}

/**
 * Full-screen destination wrapper when launched from Studio Quick Actions.
 * Uses a single unified Notepad-style header strip (zero double stacked headers).
 */
@Composable
fun ScienceIctLabRoute(
    allDocuments: List<DocumentEntity>,
    onExportReportPdf: (LabExperimentReport) -> Unit,
    onCreateNoteFromReport: (LabExperimentReport) -> Unit,
    onAppendReportToNote: (LabExperimentReport, DocumentEntity) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    ScienceIctLabWorkspace(
        allDocuments = allDocuments,
        onExportReportPdf = onExportReportPdf,
        onCreateNoteFromReport = onCreateNoteFromReport,
        onAppendReportToNote = onAppendReportToNote,
        onBack = onBack,
        modifier = Modifier.fillMaxSize(),
        bottomContentPadding = 8.dp
    )
}

/**
 * Full Landscape 3D Practical Science & ICT Lab Workspace:
 * - Opaque high-contrast dark scientific MaterialTheme (zero black text on dark containers)
 * - Auto-enters SENSOR_LANDSCAPE while active & restores prior orientation on exit
 * - Notepad-style slim collapsible Left (Chemistry/118) & Right (Physics/Formulas/Units) rails
 *   collapsed by default so 85%+ of the screen stays open for the 3D Workbench
 * - Compact single-row floating bottom equipment dock with heat/cool/stir/pour/link/delete
 * - Immersive fullscreen mode hiding Android system bars safely
 */
@Composable
fun ScienceIctLabWorkspace(
    allDocuments: List<DocumentEntity>,
    onExportReportPdf: (LabExperimentReport) -> Unit,
    onCreateNoteFromReport: (LabExperimentReport) -> Unit,
    onAppendReportToNote: (LabExperimentReport, DocumentEntity) -> Unit,
    modifier: Modifier = Modifier,
    bottomContentPadding: Dp = 12.dp,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    // Auto-enter Landscape ONLY inside Science/ICT Lab and cleanly restore previous orientation on exit
    DisposableEffect(context) {
        val activity = context.findLabHostActivity()
        val prevOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        runCatching {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        onDispose {
            runCatching {
                activity?.requestedOrientation = prevOrientation
            }
        }
    }

    var isFullscreen by remember { mutableStateOf(false) }

    // Hide Android system bars cleanly during Fullscreen mode while preserving swipe-to-reveal
    DisposableEffect(isFullscreen, context, view) {
        val window = context.findLabHostActivity()?.window
        val controller = if (window != null) WindowCompat.getInsetsController(window, view) else null
        if (controller != null) {
            if (isFullscreen) {
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            if (isFullscreen && controller != null) {
                runCatching { controller.show(WindowInsetsCompat.Type.systemBars()) }
            }
        }
    }

    MaterialTheme(colorScheme = LabStudioDarkColorScheme) {
        var studioMode by remember { mutableStateOf(LabStudioMode.PRACTICAL_BENCH) }
        var activeTier by remember { mutableStateOf(LabTier.HONOURS) }
        var activeDiscipline by remember { mutableStateOf(LabDiscipline.PHYSICS) }
        var lowRamMode by remember { mutableStateOf(false) }

        val acousticEngine = remember(context) { LabAcousticEngine(context.applicationContext) }
        val benchEngine = remember(acousticEngine) { FreehandLabSimulationEngine(acousticEngine) }
        var benchState by remember { mutableStateOf(benchEngine.getSnapshotState()) }
        var benchPanX by remember { mutableFloatStateOf(0f) }
        var benchPanY by remember { mutableFloatStateOf(0f) }
        var benchZoom by remember { mutableFloatStateOf(1.18f) }

        // Notepad-style collapsed rails by default so central 3D laboratory workbench takes center stage!
        var leftDrawerTab by remember { mutableStateOf<ChemTrayTab?>(null) }
        var rightDrawerTab by remember { mutableStateOf<PhysTrayTab?>(null) }

        var soundMuted by remember { mutableStateOf(false) }
        var showSciCalc by remember { mutableStateOf(false) }
        var sciCalcExpr by remember { mutableStateOf("m * g * h") }
        val sciCalcVars = remember { mutableStateMapOf("m" to 2.0, "h" to 5.0) }
        var sciCalcAutoSync by remember { mutableStateOf(true) }
        val customFormulas = remember { mutableStateListOf<CustomFormulaSpec>() }
        var showFullPeriodicTable by remember { mutableStateOf(false) }
        var showWorkspacesDialog by remember { mutableStateOf(false) }
        var showAttachNoteSheet by remember { mutableStateOf(false) }

        // Frame-synced loop with equal physics steps. Runs on the main thread so that
        // simulation steps and drag gestures never overwrite each other's state.
        LaunchedEffect(studioMode, lowRamMode) {
            if (studioMode == LabStudioMode.PRACTICAL_BENCH) {
                val clock = FixedStepClock(stepSec = if (lowRamMode) 1f / 60f else 1f / 120f)
                while (isActive) {
                    val steps = withInfiniteAnimationFrameNanos { clock.stepsFor(it) }
                    if (steps > 0) {
                        repeat(steps) { benchEngine.stepSimulation(clock.stepSec) }
                        benchState = benchEngine.getSnapshotState()
                    }
                }
            }
        }

        // Legacy 3D Orbit Camera & Discipline States (Preserved cleanly)
        var yawRad by remember { mutableFloatStateOf(-0.48f) }
        var pitchRad by remember { mutableFloatStateOf(0.42f) }
        var rocketConfig by remember { mutableStateOf(RocketPresets.forTier(LabTier.HONOURS)) }
        var rocketResult by remember { mutableStateOf<RocketSimulationResult?>(null) }
        var rocketPlayback by remember { mutableFloatStateOf(0.65f) }
        var isRocketPlaying by remember { mutableStateOf(false) }

        var selectedReaction by remember { mutableStateOf(ChemistryPresets.ALL.first()) }
        var chemGramsA by remember { mutableFloatStateOf(24f) }
        var chemGramsB by remember { mutableFloatStateOf(26f) }
        var chemInitialTempC by remember { mutableFloatStateOf(25f) }
        var chemVolumeL by remember { mutableFloatStateOf(0.50f) }
        var chemResult by remember { mutableStateOf<ChemistrySimulationResult?>(null) }
        var chemAnimPhase by remember { mutableFloatStateOf(0.5f) }

        var mathPreset by remember { mutableStateOf(MathSurfacePreset.WAVE_RIPPLE) }
        var mathAmplitude by remember { mutableFloatStateOf(1.0f) }
        var mathFrequency by remember { mutableFloatStateOf(1.0f) }
        var mathGrid by remember { mutableStateOf<MathSurfaceGrid?>(null) }

        var ictGateKind by remember { mutableStateOf(LogicGateKind.HALF_ADDER) }
        var ictInputA by remember { mutableStateOf(true) }
        var ictInputB by remember { mutableStateOf(false) }
        var ictFloatVal by remember { mutableFloatStateOf(12.375f) }
        var ictCongestionA by remember { mutableFloatStateOf(1.0f) }
        var ictCongestionB by remember { mutableFloatStateOf(1.4f) }
        var ictPacketPhase by remember { mutableFloatStateOf(0.2f) }

        val ictState = remember(ictGateKind, ictInputA, ictInputB, ictFloatVal, ictCongestionA, ictCongestionB) {
            StemLabsEngine.evaluateIctState(
                gateKind = ictGateKind,
                inputA = ictInputA,
                inputB = ictInputB,
                ieeeFloatValue = ictFloatVal,
                coreACongestion = ictCongestionA,
                coreBCongestion = ictCongestionB
            )
        }

        LaunchedEffect(activeTier) {
            val nextCfg = RocketPresets.forTier(activeTier)
            rocketConfig = nextCfg
            rocketResult = RocketSimulationEngine.simulate(nextCfg, lowRamMode)
            rocketPlayback = 0.0f
            isRocketPlaying = true
        }

        LaunchedEffect(lowRamMode, activeDiscipline, studioMode) {
            if (studioMode == LabStudioMode.PHYSICS_ROCKET && rocketResult == null) {
                rocketResult = RocketSimulationEngine.simulate(rocketConfig, lowRamMode)
            }
        }

        LaunchedEffect(selectedReaction, chemGramsA, chemGramsB, chemInitialTempC, chemVolumeL, activeTier, lowRamMode) {
            chemResult = StemLabsEngine.simulateReaction(
                spec = selectedReaction,
                gramsA = chemGramsA.toDouble(),
                gramsB = chemGramsB.toDouble(),
                initialTempC = chemInitialTempC.toDouble(),
                solutionVolumeL = chemVolumeL.toDouble(),
                tier = activeTier,
                lowRamMode = lowRamMode
            )
        }

        LaunchedEffect(mathPreset, mathAmplitude, mathFrequency, activeTier, lowRamMode) {
            mathGrid = StemLabsEngine.evaluateSurfaceGrid(
                preset = mathPreset,
                amplitudeScale = mathAmplitude,
                frequencyScale = mathFrequency,
                tier = activeTier,
                lowRamMode = lowRamMode
            )
        }

        LaunchedEffect(studioMode, isRocketPlaying, lowRamMode) {
            val isAnimating = when (studioMode) {
                LabStudioMode.PHYSICS_ROCKET -> isRocketPlaying
                LabStudioMode.CHEM_KINETICS -> true
                LabStudioMode.ICT_SYSTEMS -> !lowRamMode
                else -> false
            }
            if (isAnimating) {
                var lastNanos = withInfiniteAnimationFrameNanos { it }
                while (isActive) {
                    val now = withInfiniteAnimationFrameNanos { it }
                    val elapsed = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.1f)
                    lastNanos = now
                    when (studioMode) {
                        LabStudioMode.PHYSICS_ROCKET -> {
                            rocketPlayback = (rocketPlayback + 0.21f * elapsed).coerceAtMost(1f)
                            if (rocketPlayback >= 1f) isRocketPlaying = false
                        }
                        LabStudioMode.CHEM_KINETICS -> chemAnimPhase = (chemAnimPhase + 0.36f * elapsed) % 1f
                        LabStudioMode.ICT_SYSTEMS -> ictPacketPhase = (ictPacketPhase + 0.54f * elapsed) % 1f
                        else -> Unit
                    }
                }
            }
        }

        fun buildCurrentReport(): LabExperimentReport? = when (studioMode) {
            LabStudioMode.PRACTICAL_BENCH -> benchEngine.buildBenchLabReport(activeTier)
            LabStudioMode.PHYSICS_ROCKET -> rocketResult?.let { RocketSimulationEngine.buildRocketLabReport(it) }
            LabStudioMode.CHEM_KINETICS -> chemResult?.let { StemLabsEngine.buildChemistryReport(it) }
            LabStudioMode.MATH_3D -> mathGrid?.let { StemLabsEngine.buildMathReport(it, activeTier, mathAmplitude, mathFrequency) }
            LabStudioMode.ICT_SYSTEMS -> StemLabsEngine.buildIctReport(ictState, activeTier)
        }

        val notebooks = remember(allDocuments) {
            allDocuments.filter {
                it.category == DocumentCategory.NOTEBOOK.name ||
                    it.folderName.contains("Notebook", ignoreCase = true) ||
                    it.folderName.contains("Lab", ignoreCase = true)
            }
        }

        // Opaque deep scientific navy background — prevents any underlying screen/watermark bleed-through
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(LabPalette.BgDeep)
        ) {
            // SINGLE SLEEK UNIFIED TOP STRIP (hidden cleanly in Fullscreen)
            if (!isFullscreen) {
                Surface(
                    color = LabPalette.RailSurface,
                    contentColor = LabPalette.TextPrimary,
                    border = BorderStroke(0.8.dp, LabPalette.BorderSubtle.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (onBack != null) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("lab_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = LabPalette.TextPrimary
                                )
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Default.Science,
                                contentDescription = null,
                                tint = LabPalette.AccentCyan,
                                modifier = Modifier.padding(start = 4.dp).size(18.dp)
                            )
                        }

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(LabStudioMode.entries) { mode ->
                                FilterChip(
                                    selected = studioMode == mode,
                                    onClick = {
                                        studioMode = mode
                                        activeDiscipline = when (mode) {
                                            LabStudioMode.PRACTICAL_BENCH, LabStudioMode.CHEM_KINETICS -> LabDiscipline.CHEMISTRY
                                            LabStudioMode.PHYSICS_ROCKET -> LabDiscipline.PHYSICS
                                            LabStudioMode.MATH_3D -> LabDiscipline.MATH
                                            LabStudioMode.ICT_SYSTEMS -> LabDiscipline.ICT
                                        }
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = LabPalette.CardSurface,
                                        labelColor = LabPalette.TextSecondary,
                                        selectedContainerColor = Color(0xFF0E7490),
                                        selectedLabelColor = Color.White
                                    ),
                                    label = { Text(mode.label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false) },
                                    modifier = Modifier
                                        .height(30.dp)
                                        .testTag(
                                            when (mode) {
                                                LabStudioMode.PHYSICS_ROCKET -> "lab_discipline_physics"
                                                LabStudioMode.CHEM_KINETICS -> "lab_discipline_chemistry"
                                                LabStudioMode.MATH_3D -> "lab_discipline_math"
                                                LabStudioMode.ICT_SYSTEMS -> "lab_discipline_ict"
                                                LabStudioMode.PRACTICAL_BENCH -> "lab_discipline_bench"
                                            }
                                        )
                                )
                            }
                        }

                        IconButton(
                            onClick = { showSciCalc = !showSciCalc },
                            modifier = Modifier.size(34.dp).testTag("lab_toggle_calc_button")
                        ) {
                            Icon(Icons.Default.Calculate, contentDescription = "Scientific Calculator", tint = if (showSciCalc) LabPalette.AccentCyan else LabPalette.TextPrimary, modifier = Modifier.size(19.dp))
                        }

                        IconButton(
                            onClick = {
                                soundMuted = !soundMuted
                                acousticEngine.muted = soundMuted
                            },
                            modifier = Modifier.size(34.dp).testTag("lab_mute_sound_button")
                        ) {
                            Icon(if (soundMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp, contentDescription = "Toggle Sound", tint = LabPalette.TextPrimary, modifier = Modifier.size(19.dp))
                        }

                        IconButton(
                            onClick = { showWorkspacesDialog = true },
                            modifier = Modifier.size(34.dp).testTag("lab_workspaces_button")
                        ) {
                            Icon(Icons.Default.BookmarkAdd, contentDescription = "Presets & Workspaces", tint = LabPalette.AccentAmber, modifier = Modifier.size(19.dp))
                        }

                        IconButton(
                            onClick = { isFullscreen = true },
                            modifier = Modifier.size(34.dp).testTag("lab_fullscreen_toggle_button")
                        ) {
                            Icon(Icons.Default.Fullscreen, contentDescription = "Fullscreen Mode", tint = LabPalette.TextPrimary, modifier = Modifier.size(19.dp))
                        }

                        IconButton(
                            onClick = { buildCurrentReport()?.let(onExportReportPdf) },
                            modifier = Modifier.size(34.dp).testTag("lab_export_pdf_button")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = "Export PDF Report", tint = LabPalette.TextPrimary, modifier = Modifier.size(18.dp))
                        }

                        IconButton(
                            onClick = { showAttachNoteSheet = true },
                            modifier = Modifier.size(34.dp).testTag("lab_export_note_button")
                        ) {
                            Icon(Icons.Default.EditNote, contentDescription = "Attach to Study Note", tint = LabPalette.TextPrimary, modifier = Modifier.size(19.dp))
                        }
                    }
                }
            }

            // ==================== ACTIVE WORKSPACE ====================
            if (studioMode == LabStudioMode.PRACTICAL_BENCH) {
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    val drawerWidth = (maxWidth * 0.34f).coerceIn(220.dp, 286.dp)
                    val bottomDockMaxW = (maxWidth - 140.dp).coerceAtLeast(220.dp)

                    // 1. Full-Bleed 3D Workbench Canvas (4-way unbounded pan + pinch zoom)
                    LabWorkbench3DRenderer(
                        simState = benchState,
                        engine = benchEngine,
                        panX = benchPanX,
                        panY = benchPanY,
                        zoom = benchZoom,
                        onPanZoomChange = { px, py, z ->
                            benchPanX = px
                            benchPanY = py
                            benchZoom = z
                        },
                        onSelectObject = { benchEngine.selectObject(it) },
                        modifier = Modifier.fillMaxSize()
                    )

                    // 2. Slim Notepad-Style Left Rail & Collapsible Chemistry Drawer
                    LabLeftChemistryDock(
                        activeTab = leftDrawerTab,
                        onSelectTab = { leftDrawerTab = it },
                        drawerWidth = drawerWidth,
                        hasSelectedVessel = benchState.objects.any { it.id == benchState.selectedObjectId && !it.isBroken && it.spec?.role == EquipmentRole.VESSEL },
                        lastAutoReaction = benchState.lastAutoReaction,
                        onSpawnEquipment = { equip, dragOffsetX ->
                            benchEngine.spawnEquipment(
                                equip.id,
                                xPx = (-benchPanX + dragOffsetX) / benchZoom,
                                yPx = FreehandLabSimulationEngine.BENCH_SURFACE_Y
                            )
                            benchState = benchEngine.getSnapshotState()
                        },
                        onAddElementToBench = { el, grams ->
                            val vesselId = benchState.selectedObjectId
                                ?.takeIf { id -> benchState.objects.any { it.id == id && it.spec?.role == EquipmentRole.VESSEL && !it.isBroken } }
                                ?: benchState.objects.firstOrNull { it.spec?.role == EquipmentRole.VESSEL && !it.isBroken }?.id
                                ?: benchEngine.spawnEquipment("chem_beaker")?.id
                            if (vesselId != null) {
                                benchEngine.addElementToVessel(el.atomicNumber, vesselId, grams)
                                benchState = benchEngine.getSnapshotState()
                            }
                        },
                        onAddReagentToBench = { formula ->
                            val vesselId = benchState.selectedObjectId
                                ?.takeIf { id -> benchState.objects.any { it.id == id && it.spec?.role == EquipmentRole.VESSEL && !it.isBroken } }
                                ?: benchState.objects.firstOrNull { it.spec?.role == EquipmentRole.VESSEL && !it.isBroken }?.id
                                ?: benchEngine.spawnEquipment("chem_beaker")?.id
                            if (vesselId != null) {
                                benchEngine.addReagentToVessel(formula, vesselId)
                                benchState = benchEngine.getSnapshotState()
                            }
                        },
                        onAutoCalculateReaction = { inputs ->
                            benchEngine.autoCalculateReaction(inputs)
                            benchState = benchEngine.getSnapshotState()
                        },
                        onOpenPeriodicTableDialog = { showFullPeriodicTable = true },
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical))
                            .padding(start = 6.dp, top = 42.dp, bottom = 56.dp)
                    )

                    // 3. Slim Notepad-Style Right Rail & Collapsible Physics Drawer
                    LabRightPhysicsDock(
                        activeTab = rightDrawerTab,
                        onSelectTab = { rightDrawerTab = it },
                        drawerWidth = drawerWidth,
                        calcVisible = showSciCalc,
                        onToggleCalc = { showSciCalc = !showSciCalc },
                        customFormulas = customFormulas,
                        onSpawnEquipment = { equip, dragOffsetX ->
                            benchEngine.spawnEquipment(
                                equip.id,
                                xPx = (-benchPanX + dragOffsetX) / benchZoom,
                                yPx = FreehandLabSimulationEngine.BENCH_SURFACE_Y
                            )
                            benchState = benchEngine.getSnapshotState()
                        },
                        onSaveCustomFormula = { customFormulas.add(0, it) },
                        onLoadIntoCalculator = { expr, vars ->
                            sciCalcExpr = expr
                            sciCalcVars.clear()
                            sciCalcVars.putAll(vars)
                            showSciCalc = true
                        },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.End + WindowInsetsSides.Vertical))
                            .padding(end = 6.dp, top = 42.dp, bottom = 56.dp)
                    )

                    // 4. Unobtrusive Top Status + Unit Switcher + Reset Camera + Clean Shards Pill
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .windowInsetsPadding(
                                WindowInsets.safeDrawing.only(
                                    (if (isFullscreen) WindowInsetsSides.Top else WindowInsetsSides.Horizontal) + WindowInsetsSides.Horizontal
                                )
                            )
                            .padding(top = 6.dp, start = 64.dp, end = 64.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isFullscreen) {
                            Surface(
                                onClick = { isFullscreen = false },
                                shape = RoundedCornerShape(12.dp),
                                color = LabPalette.RailSurface,
                                contentColor = Color.White,
                                border = BorderStroke(1.dp, LabPalette.AccentCyan.copy(alpha = 0.65f))
                            ) {
                                Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Default.FullscreenExit, contentDescription = "Exit Fullscreen", tint = LabPalette.AccentCyan, modifier = Modifier.size(15.dp))
                                    Text("Exit", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = LabPalette.RailSurface,
                            contentColor = LabPalette.TextPrimary,
                            border = BorderStroke(0.8.dp, LabPalette.BorderSubtle)
                        ) {
                            Text(
                                text = benchState.statusBanner,
                                color = LabPalette.TextPrimary,
                                fontSize = 10.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 300.dp).padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }

                        Surface(
                            onClick = {
                                val nextScale = when (benchState.temperatureScale) {
                                    TemperatureScale.CELSIUS -> TemperatureScale.KELVIN
                                    TemperatureScale.KELVIN -> TemperatureScale.FAHRENHEIT
                                    TemperatureScale.FAHRENHEIT -> TemperatureScale.CELSIUS
                                }
                                benchEngine.setTemperatureScale(nextScale)
                                benchState = benchEngine.getSnapshotState()
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF0C4A6E),
                            contentColor = Color(0xFFE0F2FE),
                            border = BorderStroke(1.dp, LabPalette.AccentCyan.copy(alpha = 0.6f))
                        ) {
                            Text(benchState.temperatureScale.suffix, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp))
                        }

                        Surface(
                            onClick = {
                                benchPanX = 0f
                                benchPanY = 0f
                                benchZoom = 1.18f
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = LabPalette.RailSurface,
                            contentColor = LabPalette.TextPrimary,
                            border = BorderStroke(0.8.dp, LabPalette.BorderSubtle)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Recenter Bench", tint = LabPalette.AccentCyan, modifier = Modifier.padding(5.dp).size(16.dp))
                        }

                        if (benchState.glassFragments.isNotEmpty() || benchState.objects.any { it.isBroken }) {
                            Surface(
                                onClick = {
                                    benchEngine.cleanupBrokenGlass()
                                    benchState = benchEngine.getSnapshotState()
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFF991B1B),
                                contentColor = Color.White,
                                border = BorderStroke(1.dp, LabPalette.AccentCoral),
                                modifier = Modifier.testTag("lab_cleanup_glass_button")
                            ) {
                                Row(modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Default.CleaningServices, contentDescription = "Clean up broken glass", tint = Color.White, modifier = Modifier.size(14.dp))
                                    Text("Clean Shards", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                        }
                    }

                    // 5. Compact Sleek Bottom Equipment Control Bar (non-overlapping, readable, contextual)
                    val selectedObj = benchState.objects.firstOrNull { it.id == benchState.selectedObjectId }
                    if (selectedObj != null) {
                        CompactEquipmentControlBar(
                            selectedObj = selectedObj,
                            allObjects = benchState.objects,
                            engine = benchEngine,
                            onRefresh = { benchState = benchEngine.getSnapshotState() },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                                .padding(bottom = 6.dp)
                                .widthIn(max = bottomDockMaxW)
                        )
                    }

                    // 6. Floating Draggable & Resizable Scientific Calculator Mini-Window
                    ScientificCalculatorMiniWindow(
                        visible = showSciCalc,
                        expression = sciCalcExpr,
                        onExpressionChange = { sciCalcExpr = it },
                        variables = sciCalcVars,
                        onVariableChange = { k, v -> sciCalcVars[k] = v },
                        autoCalcEnabled = sciCalcAutoSync,
                        onToggleAutoCalc = { sciCalcAutoSync = it },
                        onClose = { showSciCalc = false },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.End))
                            .padding(top = 42.dp, end = 64.dp)
                    )
                }
            } else {
                // Legacy Structured Modules (Rocket, Chemistry Kinetics, Math 3D Surface, ICT Systems)
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val viewportHeight = if (maxWidth >= 700.dp) 220.dp else 186.dp
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 980.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(LabTier.entries) { tier ->
                                    FilterChip(
                                        selected = tier == activeTier,
                                        onClick = { activeTier = tier },
                                        label = { Text(tier.shortLabel) },
                                        modifier = Modifier.testTag("lab_tier_${tier.name.lowercase()}")
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Low-RAM", style = MaterialTheme.typography.labelMedium, color = LabPalette.TextPrimary)
                                Switch(checked = lowRamMode, onCheckedChange = { lowRamMode = it }, modifier = Modifier.testTag("lab_low_ram_switch"))
                            }
                        }

                        val accentColor = Color(activeDiscipline.accentHex)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(viewportHeight)
                                .clip(RoundedCornerShape(20.dp))
                                .orbit3DGesture { dy, dp ->
                                    yawRad += dy
                                    pitchRad = (pitchRad + dp).coerceIn(-1.25f, 1.35f)
                                }
                        ) {
                            when (studioMode) {
                                LabStudioMode.PHYSICS_ROCKET -> Rocket3DCanvas(rocketResult, rocketPlayback, yawRad, pitchRad, lowRamMode, accentColor)
                                LabStudioMode.CHEM_KINETICS -> ChemistryApparatus3DCanvas(chemResult, chemAnimPhase, yawRad, pitchRad, lowRamMode)
                                LabStudioMode.MATH_3D -> MathSurface3DCanvas(mathGrid, yawRad, pitchRad, lowRamMode)
                                LabStudioMode.ICT_SYSTEMS -> IctTopologyAndCircuitCanvas(ictState, ictCongestionA, ictCongestionB, ictPacketPhase, lowRamMode)
                                else -> Unit
                            }
                            IconButton(
                                onClick = { yawRad = -0.48f; pitchRad = 0.42f },
                                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).testTag("lab_reset_camera_button")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = "Reset 3D Camera", tint = Color.White)
                            }
                        }

                        when (studioMode) {
                            LabStudioMode.PHYSICS_ROCKET -> RocketPhysicsPanel(
                                tier = activeTier, config = rocketConfig, result = rocketResult,
                                playbackFraction = rocketPlayback, isPlaying = isRocketPlaying,
                                onTogglePlay = { if (rocketPlayback >= 0.99f) rocketPlayback = 0f; isRocketPlaying = !isRocketPlaying },
                                onScrubPlayback = { isRocketPlaying = false; rocketPlayback = it },
                                onUpdateConfig = { rocketConfig = it },
                                onRunSimulation = {
                                    scope.launch {
                                        rocketResult = RocketSimulationEngine.simulate(rocketConfig, lowRamMode)
                                        rocketPlayback = 0f
                                        isRocketPlaying = true
                                    }
                                }
                            )
                            LabStudioMode.CHEM_KINETICS -> ChemistryLabPanel(
                                tier = activeTier, selectedReaction = selectedReaction,
                                gramsA = chemGramsA, gramsB = chemGramsB, initialTempC = chemInitialTempC, volumeL = chemVolumeL,
                                result = chemResult,
                                onSelectReaction = { selectedReaction = it },
                                onChangeGramsA = { chemGramsA = it }, onChangeGramsB = { chemGramsB = it },
                                onChangeTempC = { chemInitialTempC = it }, onChangeVolumeL = { chemVolumeL = it }
                            )
                            LabStudioMode.MATH_3D -> MathSurfaceLabPanel(
                                preset = mathPreset, amplitude = mathAmplitude, frequency = mathFrequency, grid = mathGrid,
                                onSelectPreset = { mathPreset = it },
                                onChangeAmplitude = { mathAmplitude = it }, onChangeFrequency = { mathFrequency = it }
                            )
                            LabStudioMode.ICT_SYSTEMS -> IctSystemsLabPanel(
                                state = ictState, coreACongestion = ictCongestionA, coreBCongestion = ictCongestionB,
                                onSelectGate = { ictGateKind = it },
                                onToggleInputA = { ictInputA = !ictInputA }, onToggleInputB = { ictInputB = !ictInputB },
                                onChangeFloatVal = { ictFloatVal = it },
                                onChangeCoreACongestion = { ictCongestionA = it }, onChangeCoreBCongestion = { ictCongestionB = it }
                            )
                            else -> Unit
                        }
                        Spacer(modifier = Modifier.height(bottomContentPadding))
                    }
                }
            }
        }

        // Full 118-Element Periodic Table Dialog (accessible directly from the Left Rail)
        if (showFullPeriodicTable) {
            FullPeriodicTableModalDialog(
                onDropElement = { z ->
                    val vesselId = benchState.selectedObjectId
                        ?.takeIf { id -> benchState.objects.any { it.id == id && it.spec?.role == EquipmentRole.VESSEL && !it.isBroken } }
                        ?: benchState.objects.firstOrNull { it.spec?.role == EquipmentRole.VESSEL && !it.isBroken }?.id
                        ?: benchEngine.spawnEquipment("chem_beaker")?.id
                    if (vesselId != null) {
                        benchEngine.addElementToVessel(z, vesselId, 2.0)
                        benchState = benchEngine.getSnapshotState()
                    }
                    showFullPeriodicTable = false
                },
                onDismiss = { showFullPeriodicTable = false }
            )
        }

        if (showWorkspacesDialog) {
            LabWorkspacesAndPresetsDialog(
                engine = benchEngine,
                onRefreshState = { benchState = benchEngine.getSnapshotState() },
                onDismiss = { showWorkspacesDialog = false }
            )
        }

        if (showAttachNoteSheet) {
            val currentReport = buildCurrentReport()
            if (currentReport != null) {
                AttachLabReportToNotePlate(
                    reportTitle = currentReport.title,
                    notebooks = notebooks,
                    onDismiss = { showAttachNoteSheet = false },
                    onCreateNewNoteWithReport = {
                        showAttachNoteSheet = false
                        onCreateNoteFromReport(currentReport)
                    },
                    onAppendToExistingNote = { doc ->
                        showAttachNoteSheet = false
                        onAppendReportToNote(currentReport, doc)
                    }
                )
            }
        }
    }
}

// ==================== COMPACT CONTEXTUAL BOTTOM EQUIPMENT CONTROL BAR ====================

@Composable
private fun CompactEquipmentControlBar(
    selectedObj: LabBenchObject,
    allObjects: List<LabBenchObject>,
    engine: FreehandLabSimulationEngine,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = LabPalette.GlassElevated,
        contentColor = LabPalette.TextPrimary,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, LabPalette.BorderSubtle),
        modifier = modifier.testTag("lab_selected_object_bar")
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // Compact Selected Instrument Readout
            Column(modifier = Modifier.widthIn(min = 84.dp, max = 180.dp)) {
                Text(
                    text = selectedObj.label,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = LabPalette.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        if (selectedObj.isBroken) append("SHATTERED")
                        else {
                            if (selectedObj.liquidVolumeMl > 0f) append("${selectedObj.liquidVolumeMl.toInt()} mL · ")
                            append(engine.formatTemperature(if (selectedObj.spec?.role == EquipmentRole.THERMOMETER) selectedObj.probeMeasuredTempC else selectedObj.tempC))
                            if (selectedObj.spec?.role == EquipmentRole.VESSEL && selectedObj.chemicalLots.isNotEmpty()) {
                                append(" · pH ${String.format(Locale.US, "%.1f", selectedObj.phValue)}")
                            } else if (selectedObj.readingDisplay.isNotBlank()) {
                                append(" · ${selectedObj.readingDisplay}")
                            }
                        }
                    },
                    fontSize = 10.sp,
                    color = if (selectedObj.isBroken) LabPalette.AccentCoral else LabPalette.AccentCyan,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Separate Heat Source Controls
            if (selectedObj.spec?.role == EquipmentRole.HEAT_SOURCE) {
                ControlPill(
                    label = if (selectedObj.burnerOn) "Flame ON" else "Ignite",
                    icon = Icons.Default.LocalFireDepartment,
                    highlighted = selectedObj.burnerOn,
                    accent = LabPalette.AccentAmber,
                    testTag = "lab_toggle_burner_button",
                    onClick = {
                        engine.toggleBurner(selectedObj.id)
                        onRefresh()
                    }
                )
                if (selectedObj.burnerOn) {
                    listOf("Low" to 0.35f, "Med" to 0.68f, "Max" to 1.0f).forEach { (lvlLabel, lvlVal) ->
                        val active = kotlin.math.abs(selectedObj.flameLevel - lvlVal) < 0.16f
                        ControlPill(
                            label = lvlLabel,
                            highlighted = active,
                            accent = LabPalette.AccentAmber,
                            onClick = {
                                engine.toggleBurner(selectedObj.id, lvlVal)
                                onRefresh()
                            }
                        )
                    }
                }
            }

            // Separate Heating / Cooling / Mixing / Pouring / Sealing Controls for Vessels
            if (selectedObj.spec?.role == EquipmentRole.VESSEL && !selectedObj.isBroken) {
                ControlPill(
                    label = "Cool",
                    icon = Icons.Default.AcUnit,
                    accent = LabPalette.AccentCyan,
                    onClick = {
                        engine.coolVessel(selectedObj.id, 15.0)
                        onRefresh()
                    }
                )
                if (selectedObj.liquidVolumeMl > 0.5f) {
                    ControlPill(
                        label = "Stir",
                        icon = Icons.Default.Waves,
                        accent = LabPalette.AccentEmerald,
                        onClick = {
                            engine.stirVessel(selectedObj.id)
                            onRefresh()
                        }
                    )
                    val otherVessel = allObjects.firstOrNull { it.id != selectedObj.id && it.spec?.role == EquipmentRole.VESSEL && !it.isBroken }
                    if (otherVessel != null) {
                        ControlPill(
                            label = "Pour",
                            icon = Icons.Default.WaterDrop,
                            accent = LabPalette.AccentCyan,
                            onClick = {
                                engine.pourLiquid(selectedObj.id, otherVessel.id, 25f)
                                onRefresh()
                            }
                        )
                    }
                }
                ControlPill(
                    label = if (selectedObj.isSealedWithStopper) "Unseal" else "Seal",
                    icon = if (selectedObj.isSealedWithStopper) Icons.Default.Lock else Icons.Default.LockOpen,
                    highlighted = selectedObj.isSealedWithStopper,
                    accent = LabPalette.AccentAmber,
                    onClick = {
                        engine.toggleStopperSeal(selectedObj.id)
                        onRefresh()
                    }
                )
            }

            // Circuit & Optical Controls
            if (selectedObj.specId == "phys_plug_key" || selectedObj.specId == "phys_ray_box") {
                val isOn = if (selectedObj.specId == "phys_ray_box") selectedObj.burnerOn else selectedObj.switchClosed
                ControlPill(
                    label = if (isOn) "ON" else "OFF",
                    icon = Icons.Default.ToggleOn,
                    highlighted = isOn,
                    accent = LabPalette.AccentEmerald,
                    onClick = {
                        if (selectedObj.specId == "phys_ray_box") engine.toggleBurner(selectedObj.id) else engine.toggleSwitch(selectedObj.id)
                        onRefresh()
                    }
                )
            }

            if (selectedObj.specId == "phys_battery_pack") {
                ControlPill(label = "V-", accent = LabPalette.AccentCyan, onClick = { engine.updateElectricalParams(selectedObj.id, voltageV = selectedObj.voltageSettingV - 2.0); onRefresh() })
                ControlPill(label = "V+", accent = LabPalette.AccentCyan, onClick = { engine.updateElectricalParams(selectedObj.id, voltageV = selectedObj.voltageSettingV + 2.0); onRefresh() })
            }

            if (selectedObj.specId == "phys_rheostat") {
                ControlPill(label = "Ω-", accent = LabPalette.AccentAmber, onClick = { engine.updateElectricalParams(selectedObj.id, resistanceOhm = selectedObj.resistanceSettingOhm - 4.0); onRefresh() })
                ControlPill(label = "Ω+", accent = LabPalette.AccentAmber, onClick = { engine.updateElectricalParams(selectedObj.id, resistanceOhm = selectedObj.resistanceSettingOhm + 4.0); onRefresh() })
            }

            if (selectedObj.specId == "phys_tuning_fork") {
                ControlPill(label = "440Hz", accent = LabPalette.AccentEmerald, onClick = { engine.strikeTuningFork(selectedObj.id, 440.0); onRefresh() })
            }

            // Snap-Connect Nearest & Disconnect & Delete
            if (!selectedObj.isBroken) {
                ControlPill(
                    label = "Link",
                    icon = Icons.Default.Link,
                    accent = LabPalette.AccentEmerald,
                    onClick = {
                        engine.quickConnectNearest(selectedObj.id)
                        onRefresh()
                    }
                )
            }

            IconButton(
                onClick = {
                    engine.disconnectAllForObject(selectedObj.id)
                    onRefresh()
                },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(Icons.Default.LinkOff, contentDescription = "Disconnect Links", tint = LabPalette.TextSecondary, modifier = Modifier.size(16.dp))
            }

            IconButton(
                onClick = {
                    engine.removeObject(selectedObj.id)
                    onRefresh()
                },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(Icons.Default.DeleteOutline, contentDescription = "Remove Instrument", tint = LabPalette.AccentCoral, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun ControlPill(
    label: String,
    accent: Color,
    highlighted: Boolean = false,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    testTag: String? = null,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (highlighted) accent.copy(alpha = 0.30f) else LabPalette.CardSurface,
        contentColor = Color.White,
        border = BorderStroke(1.dp, if (highlighted) accent else LabPalette.BorderSubtle),
        modifier = Modifier
            .height(32.dp)
            .let { if (testTag != null) it.testTag(testTag) else it }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = if (highlighted) accent else LabPalette.TextPrimary, modifier = Modifier.size(14.dp))
            }
            Text(label, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1, softWrap = false)
        }
    }
}

@Composable
private fun FullPeriodicTableModalDialog(
    onDropElement: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query) { PeriodicTableCatalog.search(query) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = LabPalette.GlassElevated,
            contentColor = LabPalette.TextPrimary,
            border = BorderStroke(1.dp, LabPalette.BorderSubtle),
            modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Periodic Table (All 118 IUPAC Elements)", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = LabPalette.TextPrimary)
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) { Icon(Icons.Default.Close, contentDescription = "Close", tint = LabPalette.TextSecondary) }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search name, symbol or atomic #...") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = LabPalette.TextPrimary,
                        unfocusedTextColor = LabPalette.TextPrimary,
                        focusedBorderColor = LabPalette.AccentCyan,
                        unfocusedBorderColor = LabPalette.BorderSubtle
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                LazyVerticalGrid(
                    columns = GridCells.Fixed(6),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(filtered, key = { it.atomicNumber }) { el ->
                        val catColor = Color(el.category.badgeColorArgb)
                        Surface(
                            onClick = { onDropElement(el.atomicNumber) },
                            shape = RoundedCornerShape(8.dp),
                            color = catColor.copy(alpha = 0.24f),
                            contentColor = LabPalette.TextPrimary,
                            border = BorderStroke(1.dp, catColor)
                        ) {
                            Column(modifier = Modifier.padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("${el.atomicNumber}", fontSize = 9.sp, color = catColor, fontWeight = FontWeight.Bold)
                                Text(el.symbol, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = LabPalette.TextPrimary)
                                Text(el.name, fontSize = 8.sp, color = LabPalette.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LabWorkspacesAndPresetsDialog(
    engine: FreehandLabSimulationEngine,
    onRefreshState: () -> Unit,
    onDismiss: () -> Unit
) {
    var saveName by remember { mutableStateOf("My Experiment Rig") }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = LabPalette.GlassElevated,
            contentColor = LabPalette.TextPrimary,
            border = BorderStroke(1.dp, LabPalette.BorderSubtle),
            modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Workspaces & Connected Rig Presets", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = LabPalette.TextPrimary)
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) { Icon(Icons.Default.Close, contentDescription = "Close", tint = LabPalette.TextSecondary) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = saveName,
                        onValueChange = { saveName = it },
                        label = { Text("Workspace Name", fontSize = 10.sp) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = LabPalette.TextPrimary,
                            unfocusedTextColor = LabPalette.TextPrimary,
                            focusedBorderColor = LabPalette.AccentCyan,
                            unfocusedBorderColor = LabPalette.BorderSubtle
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            engine.saveWorkspace(saveName)
                            onRefreshState()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = LabPalette.AccentCyan, contentColor = Color(0xFF042033))
                    ) { Text("Save", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    OutlinedButton(onClick = {
                        engine.resetBench()
                        onRefreshState()
                        onDismiss()
                    }) { Text("Reset", fontSize = 12.sp, color = LabPalette.TextPrimary) }
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                    items(engine.WORKBENCH_PRESETS, key = { it.id }) { p ->
                        Surface(
                            onClick = {
                                engine.loadBenchPreset(p.id)
                                onRefreshState()
                                onDismiss()
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF0C4A6E),
                            contentColor = Color.White,
                            border = BorderStroke(0.8.dp, LabPalette.AccentCyan.copy(alpha = 0.5f))
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
                                Text("${p.title} (${p.domainLabel})", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                Text(p.subtitle, fontSize = 10.sp, color = Color(0xFFBAE6FD))
                            }
                        }
                    }
                    items(engine.savedWorkspaces, key = { it.id }) { w ->
                        Surface(
                            onClick = {
                                engine.loadWorkspace(w.id)
                                onRefreshState()
                                onDismiss()
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = LabPalette.CardSurface,
                            contentColor = LabPalette.TextPrimary
                        ) {
                            Row(modifier = Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("${w.name} (${w.objects.size} items)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = LabPalette.TextPrimary)
                                OutlinedButton(onClick = { engine.duplicateWorkspace(w.id) }) { Text("Copy", fontSize = 10.sp, color = LabPalette.AccentCyan) }
                            }
                        }
                    }
                }
            }
        }
    }
}
