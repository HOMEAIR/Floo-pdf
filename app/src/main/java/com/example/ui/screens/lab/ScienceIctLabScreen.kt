package com.example.ui.screens.lab

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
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
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.ToggleOn
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.core.database.DocumentCategory
import com.example.core.database.DocumentEntity
import com.example.lab.engine.FreehandLabSimulationEngine
import com.example.lab.engine.LabAcousticEngine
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private enum class LabStudioMode(val label: String) {
    PRACTICAL_BENCH("3D Bench Lab"),
    PHYSICS_ROCKET("Rocket & Orbital"),
    CHEM_KINETICS("Chem Reactor"),
    MATH_3D("Math 3D"),
    ICT_SYSTEMS("ICT Systems")
}

private tailrec fun Context.findLabHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findLabHostActivity()
    else -> null
}

/**
 * Full-screen destination wrapper when launched from Studio Quick Actions.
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("lab_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to Library"
                    )
                }
                Icon(
                    imageVector = Icons.Default.Science,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "3D Science & ICT Practical Lab",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Landscape Infinity Bench · 118 Elements · 100 Instruments · Connected Physics",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        ScienceIctLabWorkspace(
            allDocuments = allDocuments,
            onExportReportPdf = onExportReportPdf,
            onCreateNoteFromReport = onCreateNoteFromReport,
            onAppendReportToNote = onAppendReportToNote,
            modifier = Modifier.weight(1f),
            bottomContentPadding = 10.dp
        )
    }
}

/**
 * Full Landscape Embeddable Science & ICT Practical Lab Workspace:
 * - Auto-enters SENSOR_LANDSCAPE while active & restores prior orientation upon exit
 * - 3D Free-Hand Practical Bench (118 Elements, 50 Chem + 50 Phys tools, Fluids/Waves/Breakage/Acoustics, Infinite 4-way pan)
 * - Floating Draggable/Resizable Scientific Equation Calculator Mini-Window with Auto-Calc
 * - Aerospace Rocket, Chemical Reactor, Math 3D Surface, and ICT Digital/Network Studio modes preserved
 */
@Composable
fun ScienceIctLabWorkspace(
    allDocuments: List<DocumentEntity>,
    onExportReportPdf: (LabExperimentReport) -> Unit,
    onCreateNoteFromReport: (LabExperimentReport) -> Unit,
    onAppendReportToNote: (LabExperimentReport, DocumentEntity) -> Unit,
    modifier: Modifier = Modifier,
    bottomContentPadding: Dp = 16.dp
) {
    val context = LocalContext.current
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

    var studioMode by remember { mutableStateOf(LabStudioMode.PRACTICAL_BENCH) }
    var activeTier by remember { mutableStateOf(LabTier.HONOURS) }
    var activeDiscipline by remember { mutableStateOf(LabDiscipline.PHYSICS) }
    var lowRamMode by remember { mutableStateOf(false) }
    var isFullscreen by remember { mutableStateOf(false) }

    // 3D Free-Hand Bench Engine + Acoustic Engine
    val acousticEngine = remember(context) { LabAcousticEngine(context.applicationContext) }
    val benchEngine = remember(acousticEngine) { FreehandLabSimulationEngine(acousticEngine) }
    var benchState by remember { mutableStateOf(benchEngine.getSnapshotState()) }
    var benchPanX by remember { mutableFloatStateOf(0f) }
    var benchPanY by remember { mutableFloatStateOf(0f) }
    var benchZoom by remember { mutableFloatStateOf(1.0f) }
    var leftTrayOpen by remember { mutableStateOf(true) }
    var rightTrayOpen by remember { mutableStateOf(true) }
    var soundMuted by remember { mutableStateOf(false) }
    var showSciCalc by remember { mutableStateOf(false) }
    var sciCalcExpr by remember { mutableStateOf("m * g * h") }
    val sciCalcVars = remember { mutableStateMapOf("m" to 2.0, "h" to 5.0) }
    var sciCalcAutoSync by remember { mutableStateOf(true) }
    val customFormulas = remember { mutableStateListOf<CustomFormulaSpec>() }
    var showFullPeriodicTable by remember { mutableStateOf(false) }
    var showWorkspacesDialog by remember { mutableStateOf(false) }

    // Background fixed-timestep physics loop (Dispatchers.Default -> main snapshot sync)
    LaunchedEffect(studioMode, lowRamMode) {
        if (studioMode == LabStudioMode.PRACTICAL_BENCH) {
            val tickMs = if (lowRamMode) 36L else 18L
            while (isActive) {
                delay(tickMs)
                withContext(Dispatchers.Default) {
                    benchEngine.stepSimulation(tickMs / 1000f)
                }
                benchState = benchEngine.getSnapshotState()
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

    var showAttachNoteSheet by remember { mutableStateOf(false) }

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
        if (studioMode != LabStudioMode.PRACTICAL_BENCH) {
            val frameMs = if (lowRamMode) 75L else 33L
            while (isActive) {
                delay(frameMs)
                when (studioMode) {
                    LabStudioMode.PHYSICS_ROCKET -> {
                        if (isRocketPlaying) {
                            val next = rocketPlayback + (if (lowRamMode) 0.015f else 0.007f)
                            if (next >= 1f) {
                                rocketPlayback = 1f
                                isRocketPlaying = false
                            } else rocketPlayback = next
                        }
                    }
                    LabStudioMode.CHEM_KINETICS -> chemAnimPhase = (chemAnimPhase + 0.012f) % 1f
                    LabStudioMode.ICT_SYSTEMS -> if (!lowRamMode) ictPacketPhase = (ictPacketPhase + 0.018f) % 1f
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

    Column(modifier = modifier.fillMaxSize()) {
        // Compact Top Command Strip (Hidden when Fullscreen unless toggled back via floating chip)
        if (!isFullscreen) {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                                label = { Text(mode.label, fontSize = 11.sp, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag(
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

                    // Quick Action Buttons: Calculator Mini-Window, Sound Mute, Workspaces, Fullscreen, Export
                    IconButton(
                        onClick = { showSciCalc = !showSciCalc },
                        modifier = Modifier.size(36.dp).testTag("lab_toggle_calc_button")
                    ) {
                        Icon(Icons.Default.Calculate, contentDescription = "Scientific Calculator", tint = if (showSciCalc) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    IconButton(
                        onClick = {
                            soundMuted = !soundMuted
                            acousticEngine.muted = soundMuted
                        },
                        modifier = Modifier.size(36.dp).testTag("lab_mute_sound_button")
                    ) {
                        Icon(if (soundMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp, contentDescription = "Toggle Lab Sound")
                    }

                    IconButton(
                        onClick = { showWorkspacesDialog = true },
                        modifier = Modifier.size(36.dp).testTag("lab_workspaces_button")
                    ) {
                        Icon(Icons.Default.BookmarkAdd, contentDescription = "Bench Presets & Saved Workspaces")
                    }

                    IconButton(
                        onClick = { isFullscreen = true },
                        modifier = Modifier.size(36.dp).testTag("lab_fullscreen_toggle_button")
                    ) {
                        Icon(Icons.Default.Fullscreen, contentDescription = "Fullscreen Lab Mode")
                    }

                    IconButton(
                        onClick = { buildCurrentReport()?.let(onExportReportPdf) },
                        modifier = Modifier.size(36.dp).testTag("lab_export_pdf_button")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = "Export PDF Report")
                    }

                    IconButton(
                        onClick = { showAttachNoteSheet = true },
                        modifier = Modifier.size(36.dp).testTag("lab_export_note_button")
                    ) {
                        Icon(Icons.Default.EditNote, contentDescription = "Attach to Study Note")
                    }
                }
            }
        }

        // ==================== ACTIVE MODE WORKSPACE ====================
        if (studioMode == LabStudioMode.PRACTICAL_BENCH) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                // Full Landscape Infinite 4-Way 3D Workbench Canvas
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

                // Left Side Tray Toggle Pill when collapsed + Left Tray Drawer
                if (!leftTrayOpen) {
                    Surface(
                        onClick = { leftTrayOpen = true },
                        shape = RoundedCornerShape(topEnd = 14.dp, bottomEnd = 14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
                        modifier = Modifier.align(Alignment.CenterStart).testTag("lab_open_left_tray_button")
                    ) {
                        Text("Chem & 118", fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 14.dp))
                    }
                }
                LabLeftSideTray(
                    visible = leftTrayOpen,
                    hasSelectedVessel = benchState.objects.any { it.id == benchState.selectedObjectId && !it.isBroken && it.spec?.role == EquipmentRole.VESSEL },
                    lastAutoReaction = benchState.lastAutoReaction,
                    onSpawnEquipment = { equip ->
                        benchEngine.spawnEquipment(equip.id, xPx = -benchPanX / benchZoom, yPx = FreehandLabSimulationEngine.BENCH_SURFACE_Y)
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
                    onCloseTray = { leftTrayOpen = false },
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 8.dp, top = 8.dp, bottom = 58.dp)
                )

                // Right Side Tray Toggle Pill when collapsed + Right Tray Drawer
                if (!rightTrayOpen) {
                    Surface(
                        onClick = { rightTrayOpen = true },
                        shape = RoundedCornerShape(topStart = 14.dp, bottomStart = 14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.92f),
                        modifier = Modifier.align(Alignment.CenterEnd).testTag("lab_open_right_tray_button")
                    ) {
                        Text("Phys & Formulas", fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 14.dp))
                    }
                }
                LabRightSideTray(
                    visible = rightTrayOpen,
                    customFormulas = customFormulas,
                    onSpawnEquipment = { equip ->
                        benchEngine.spawnEquipment(equip.id, xPx = -benchPanX / benchZoom, yPx = FreehandLabSimulationEngine.BENCH_SURFACE_Y)
                        benchState = benchEngine.getSnapshotState()
                    },
                    onSaveCustomFormula = { customFormulas.add(0, it) },
                    onLoadIntoCalculator = { expr, vars ->
                        sciCalcExpr = expr
                        sciCalcVars.clear()
                        sciCalcVars.putAll(vars)
                        showSciCalc = true
                    },
                    onCloseTray = { rightTrayOpen = false },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 8.dp, top = 8.dp, bottom = 58.dp)
                )

                // Top Status & Temperature Scale / Cleanup HUD Pill
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isFullscreen) {
                        Surface(
                            onClick = { isFullscreen = false },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.FullscreenExit, contentDescription = "Exit Fullscreen", modifier = Modifier.size(16.dp))
                                Text("Exit", fontSize = 11.sp)
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Black.copy(alpha = 0.68f)
                    ) {
                        Text(
                            text = benchState.statusBanner,
                            color = Color.White,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 320.dp).padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }

                    // Temp unit switcher °C / K / °F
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
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f)
                    ) {
                        Text(benchState.temperatureScale.suffix, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp))
                    }

                    // Reset View Camera
                    Surface(
                        onClick = {
                            benchPanX = 0f
                            benchPanY = 0f
                            benchZoom = 1f
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Recenter 3D Bench", modifier = Modifier.padding(5.dp).size(16.dp))
                    }

                    if (benchState.glassFragments.isNotEmpty() || benchState.objects.any { it.isBroken }) {
                        Surface(
                            onClick = {
                                benchEngine.cleanupBrokenGlass()
                                benchState = benchEngine.getSnapshotState()
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.testTag("lab_cleanup_glass_button")
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Default.CleaningServices, contentDescription = "Clean up broken glass", tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(14.dp))
                                Text("Clean Shards", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                        }
                    }
                }

                // Bottom Contextual Instrument Controls Bar
                val selectedObj = benchState.objects.firstOrNull { it.id == benchState.selectedObjectId }
                if (selectedObj != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        tonalElevation = 6.dp,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 6.dp, start = 12.dp, end = 12.dp)
                            .testTag("lab_selected_object_bar")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column {
                                Text(selectedObj.label, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                Text(
                                    text = buildString {
                                        if (selectedObj.isBroken) append("SHATTERED")
                                        else {
                                            if (selectedObj.liquidVolumeMl > 0f) append("${selectedObj.liquidVolumeMl.toInt()} mL · ")
                                            append(benchEngine.formatTemperature(if (selectedObj.spec?.role == EquipmentRole.THERMOMETER) selectedObj.probeMeasuredTempC else selectedObj.tempC))
                                            if (selectedObj.lastReactionEquation.isNotBlank()) append(" · ${selectedObj.lastReactionEquation}")
                                        }
                                    },
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 260.dp)
                                )
                            }

                            if (selectedObj.spec?.role == EquipmentRole.HEAT_SOURCE) {
                                FilterChip(
                                    selected = selectedObj.burnerOn,
                                    onClick = {
                                        benchEngine.toggleBurner(selectedObj.id)
                                        benchState = benchEngine.getSnapshotState()
                                    },
                                    leadingIcon = { Icon(Icons.Default.LocalFireDepartment, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                    label = { Text(if (selectedObj.burnerOn) "Flame ON" else "Ignite", fontSize = 11.sp) },
                                    modifier = Modifier.testTag("lab_toggle_burner_button")
                                )
                            }

                            if (selectedObj.spec?.role == EquipmentRole.VESSEL && !selectedObj.isBroken && selectedObj.liquidVolumeMl > 0.5f) {
                                OutlinedButton(
                                    onClick = {
                                        benchEngine.stirVessel(selectedObj.id)
                                        benchState = benchEngine.getSnapshotState()
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.height(32.dp)
                                ) {
                                    Icon(Icons.Default.Waves, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Stir", fontSize = 11.sp)
                                }

                                val otherVessel = benchState.objects.firstOrNull { it.id != selectedObj.id && it.spec?.role == EquipmentRole.VESSEL }
                                if (otherVessel != null) {
                                    OutlinedButton(
                                        onClick = {
                                            benchEngine.pourLiquid(selectedObj.id, otherVessel.id, 25f)
                                            benchState = benchEngine.getSnapshotState()
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier.height(32.dp)
                                    ) {
                                        Text("Pour 25mL", fontSize = 11.sp)
                                    }
                                }
                            }

                            if (selectedObj.spec?.id == "phys_plug_key" || selectedObj.spec?.id == "phys_ray_box") {
                                FilterChip(
                                    selected = selectedObj.switchClosed,
                                    onClick = {
                                        if (selectedObj.specId == "phys_ray_box") {
                                            benchEngine.toggleBurner(selectedObj.id)
                                        } else {
                                            benchEngine.toggleSwitch(selectedObj.id)
                                        }
                                        benchState = benchEngine.getSnapshotState()
                                    },
                                    leadingIcon = { Icon(Icons.Default.ToggleOn, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                    label = { Text(if (selectedObj.switchClosed) "ON" else "OFF", fontSize = 11.sp) }
                                )
                            }

                            if (selectedObj.spec?.id == "phys_tuning_fork") {
                                OutlinedButton(
                                    onClick = {
                                        benchEngine.strikeTuningFork(selectedObj.id, 440.0)
                                        benchState = benchEngine.getSnapshotState()
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.height(32.dp)
                                ) {
                                    Text("Strike 440Hz", fontSize = 11.sp)
                                }
                            }

                            IconButton(
                                onClick = {
                                    benchEngine.disconnectAllForObject(selectedObj.id)
                                    benchState = benchEngine.getSnapshotState()
                                },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(Icons.Default.LinkOff, contentDescription = "Disconnect Links", modifier = Modifier.size(16.dp))
                            }

                            IconButton(
                                onClick = {
                                    benchEngine.removeObject(selectedObj.id)
                                    benchState = benchEngine.getSnapshotState()
                                },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Remove Instrument", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                // Floating Draggable & Resizable Scientific Calculator Mini-Window
                ScientificCalculatorMiniWindow(
                    visible = showSciCalc,
                    expression = sciCalcExpr,
                    onExpressionChange = { sciCalcExpr = it },
                    variables = sciCalcVars,
                    onVariableChange = { k, v -> sciCalcVars[k] = v },
                    autoCalcEnabled = sciCalcAutoSync,
                    onToggleAutoCalc = { sciCalcAutoSync = it },
                    onClose = { showSciCalc = false },
                    modifier = Modifier.align(Alignment.TopEnd).padding(top = 48.dp, end = 22.dp)
                )
            }
        } else {
            // Legacy Structured Modules (Rocket, Chemistry Kinetics, Math 3D Surface, ICT Systems) — Responsive in Landscape!
            BoxWithConstraints(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                val viewportHeight = if (maxWidth >= 700.dp) 220.dp else 190.dp
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 980.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Academic Tier + Low-RAM Switch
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
                            Text("Low-RAM", style = MaterialTheme.typography.labelMedium)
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

    // Full 118-Element Periodic Table Dialog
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

    // Saved Workspaces & Curated Preset Rigs Dialog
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
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Periodic Table (All 118 IUPAC Elements)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) { Icon(Icons.Default.Close, contentDescription = "Close") }
                }
                OutlinedTextField(value = query, onValueChange = { query = it }, placeholder = { Text("Search name, symbol or atomic #...") }, singleLine = true, modifier = Modifier.fillMaxWidth())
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
                            color = catColor.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, catColor)
                        ) {
                            Column(modifier = Modifier.padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("${el.atomicNumber}", fontSize = 9.sp, color = catColor)
                                Text(el.symbol, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                                Text(el.name, fontSize = 8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Workspaces & Connected Rig Presets", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) { Icon(Icons.Default.Close, contentDescription = "Close") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = saveName, onValueChange = { saveName = it }, label = { Text("Workspace Name", fontSize = 10.sp) }, singleLine = true, modifier = Modifier.weight(1f))
                    Button(onClick = {
                        engine.saveWorkspace(saveName)
                        onRefreshState()
                    }) { Text("Save", fontSize = 12.sp) }
                    OutlinedButton(onClick = {
                        engine.resetBench()
                        onRefreshState()
                        onDismiss()
                    }) { Text("Reset", fontSize = 12.sp) }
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
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
                                Text("${p.title} (${p.domainLabel})", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Text(p.subtitle, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Row(modifier = Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("${w.name} (${w.objects.size} items)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                OutlinedButton(onClick = { engine.duplicateWorkspace(w.id) }) { Text("Copy", fontSize = 10.sp) }
                            }
                        }
                    }
                }
            }
        }
    }
}
