package com.example.ui.screens.lab

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.database.DocumentCategory
import com.example.core.database.DocumentEntity
import com.example.lab.engine.RocketSimulationEngine
import com.example.lab.engine.StemLabsEngine
import com.example.lab.models.ChemistryPresets
import com.example.lab.models.ChemistrySimulationResult
import com.example.lab.models.LabDiscipline
import com.example.lab.models.LabExperimentReport
import com.example.lab.models.LabTier
import com.example.lab.models.LogicGateKind
import com.example.lab.models.MathSurfaceGrid
import com.example.lab.models.MathSurfacePreset
import com.example.lab.models.RocketPresets
import com.example.lab.models.RocketSimulationResult
import com.example.lab.renderer.ChemistryApparatus3DCanvas
import com.example.lab.renderer.IctTopologyAndCircuitCanvas
import com.example.lab.renderer.MathSurface3DCanvas
import com.example.lab.renderer.Rocket3DCanvas
import com.example.lab.renderer.orbit3DGesture
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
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
                        text = "Science & ICT Practical Lab",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "3D Physics, Chemistry, Calculus & Digital Systems",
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
            bottomContentPadding = 16.dp
        )
    }
}

/**
 * Embeddable Science & ICT Lab workspace shared seamlessly by the Dashboard "Sci Lab" tab
 * and the standalone [ScienceIctLabRoute] screen.
 */
@Composable
fun ScienceIctLabWorkspace(
    allDocuments: List<DocumentEntity>,
    onExportReportPdf: (LabExperimentReport) -> Unit,
    onCreateNoteFromReport: (LabExperimentReport) -> Unit,
    onAppendReportToNote: (LabExperimentReport, DocumentEntity) -> Unit,
    modifier: Modifier = Modifier,
    bottomContentPadding: Dp = 24.dp
) {
    val scope = rememberCoroutineScope()
    var activeTier by remember { mutableStateOf(LabTier.HONOURS) }
    var activeDiscipline by remember { mutableStateOf(LabDiscipline.PHYSICS) }
    var lowRamMode by remember { mutableStateOf(false) }

    // 3D Orbit Camera State
    var yawRad by remember { mutableFloatStateOf(-0.48f) }
    var pitchRad by remember { mutableFloatStateOf(0.42f) }

    // Physics Rocket State
    var rocketConfig by remember { mutableStateOf(RocketPresets.forTier(LabTier.HONOURS)) }
    var rocketResult by remember { mutableStateOf<RocketSimulationResult?>(null) }
    var rocketPlayback by remember { mutableFloatStateOf(0.65f) }
    var isRocketPlaying by remember { mutableStateOf(false) }

    // Chemistry State
    var selectedReaction by remember { mutableStateOf(ChemistryPresets.ALL.first()) }
    var chemGramsA by remember { mutableFloatStateOf(24f) }
    var chemGramsB by remember { mutableFloatStateOf(26f) }
    var chemInitialTempC by remember { mutableFloatStateOf(25f) }
    var chemVolumeL by remember { mutableFloatStateOf(0.50f) }
    var chemResult by remember { mutableStateOf<ChemistrySimulationResult?>(null) }
    var chemAnimPhase by remember { mutableFloatStateOf(0.5f) }

    // Math 3D Surface State
    var mathPreset by remember { mutableStateOf(MathSurfacePreset.WAVE_RIPPLE) }
    var mathAmplitude by remember { mutableFloatStateOf(1.0f) }
    var mathFrequency by remember { mutableFloatStateOf(1.0f) }
    var mathGrid by remember { mutableStateOf<MathSurfaceGrid?>(null) }

    // ICT Digital & Network State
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

    // Update rocket preset when tier switches
    LaunchedEffect(activeTier) {
        val nextCfg = RocketPresets.forTier(activeTier)
        rocketConfig = nextCfg
        rocketResult = RocketSimulationEngine.simulate(nextCfg, lowRamMode)
        rocketPlayback = 0.0f
        isRocketPlaying = true
    }

    // Recompute Rocket when lowRamMode toggles
    LaunchedEffect(lowRamMode, activeDiscipline) {
        if (activeDiscipline == LabDiscipline.PHYSICS && rocketResult == null) {
            rocketResult = RocketSimulationEngine.simulate(rocketConfig, lowRamMode)
        }
    }

    // Recompute Chemistry on input updates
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

    // Recompute Math 3D Grid on input updates
    LaunchedEffect(mathPreset, mathAmplitude, mathFrequency, activeTier, lowRamMode) {
        mathGrid = StemLabsEngine.evaluateSurfaceGrid(
            preset = mathPreset,
            amplitudeScale = mathAmplitude,
            frequencyScale = mathFrequency,
            tier = activeTier,
            lowRamMode = lowRamMode
        )
    }

    // Lightweight frame tick for active replays/animations (throttled in Low-RAM mode)
    LaunchedEffect(activeDiscipline, isRocketPlaying, lowRamMode) {
        val frameMs = if (lowRamMode) 75L else 33L
        while (true) {
            delay(frameMs)
            when (activeDiscipline) {
                LabDiscipline.PHYSICS -> {
                    if (isRocketPlaying) {
                        val next = rocketPlayback + (if (lowRamMode) 0.015f else 0.007f)
                        if (next >= 1f) {
                            rocketPlayback = 1f
                            isRocketPlaying = false
                        } else {
                            rocketPlayback = next
                        }
                    }
                }
                LabDiscipline.CHEMISTRY -> {
                    chemAnimPhase = (chemAnimPhase + 0.012f) % 1f
                }
                LabDiscipline.ICT -> {
                    if (!lowRamMode) {
                        ictPacketPhase = (ictPacketPhase + 0.018f) % 1f
                    }
                }
                LabDiscipline.MATH -> Unit
            }
        }
    }

    fun buildCurrentReport(): LabExperimentReport? = when (activeDiscipline) {
        LabDiscipline.PHYSICS -> rocketResult?.let { RocketSimulationEngine.buildRocketLabReport(it) }
        LabDiscipline.CHEMISTRY -> chemResult?.let { StemLabsEngine.buildChemistryReport(it) }
        LabDiscipline.MATH -> mathGrid?.let {
            StemLabsEngine.buildMathReport(it, activeTier, mathAmplitude, mathFrequency)
        }
        LabDiscipline.ICT -> StemLabsEngine.buildIctReport(ictState, activeTier)
    }

    val notebooks = remember(allDocuments) {
        allDocuments.filter {
            it.category == DocumentCategory.NOTEBOOK.name ||
                it.folderName.contains("Notebook", ignoreCase = true) ||
                it.folderName.contains("Lab", ignoreCase = true)
        }
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val isWide = maxWidth >= 840.dp
        val viewportHeight = if (isWide) 320.dp else 235.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 980.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = bottomContentPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Tier & Low-RAM Mode Header Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Academic Depth Tier",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = activeTier.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Low-RAM",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Switch(
                                checked = lowRamMode,
                                onCheckedChange = { lowRamMode = it },
                                modifier = Modifier.testTag("lab_low_ram_switch")
                            )
                        }
                    }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 2.dp)
                    ) {
                        items(LabTier.entries) { tier ->
                            FilterChip(
                                selected = tier == activeTier,
                                onClick = { activeTier = tier },
                                label = { Text(tier.shortLabel) },
                                modifier = Modifier.testTag("lab_tier_${tier.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            // Discipline Selector Row
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(LabDiscipline.entries) { discipline ->
                    val accent = Color(discipline.accentHex)
                    FilterChip(
                        selected = discipline == activeDiscipline,
                        onClick = { activeDiscipline = discipline },
                        label = { Text(discipline.displayName) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accent.copy(alpha = 0.20f),
                            selectedLabelColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.testTag("lab_discipline_${discipline.name.lowercase()}")
                    )
                }
            }

            // Interactive 3D Viewport + Reset Camera Overlay
            val accentColor = Color(activeDiscipline.accentHex)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(viewportHeight)
                    .clip(RoundedCornerShape(22.dp))
                    .orbit3DGesture { dy, dp ->
                        yawRad += dy
                        pitchRad = (pitchRad + dp).coerceIn(-1.25f, 1.35f)
                    }
            ) {
                when (activeDiscipline) {
                    LabDiscipline.PHYSICS -> Rocket3DCanvas(
                        result = rocketResult,
                        playbackFraction = rocketPlayback,
                        yawRad = yawRad,
                        pitchRad = pitchRad,
                        lowRamMode = lowRamMode,
                        accentColor = accentColor
                    )
                    LabDiscipline.CHEMISTRY -> ChemistryApparatus3DCanvas(
                        result = chemResult,
                        playbackFraction = chemAnimPhase,
                        yawRad = yawRad,
                        pitchRad = pitchRad,
                        lowRamMode = lowRamMode
                    )
                    LabDiscipline.MATH -> MathSurface3DCanvas(
                        grid = mathGrid,
                        yawRad = yawRad,
                        pitchRad = pitchRad,
                        lowRamMode = lowRamMode
                    )
                    LabDiscipline.ICT -> IctTopologyAndCircuitCanvas(
                        state = ictState,
                        coreACongestion = ictCongestionA,
                        coreBCongestion = ictCongestionB,
                        packetPhase = ictPacketPhase,
                        lowRamMode = lowRamMode
                    )
                }

                // Viewport overlay badge + camera reset
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.Black.copy(alpha = 0.55f)
                    ) {
                        Text(
                            text = if (lowRamMode) "3D Lite Mode • Drag to Orbit" else "3D Interactive • Drag to Orbit",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            yawRad = -0.48f
                            pitchRad = 0.42f
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("lab_reset_camera_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Reset 3D Camera",
                            tint = Color.White
                        )
                    }
                }
            }

            // Discipline Experiment Controls & Telemetry
            when (activeDiscipline) {
                LabDiscipline.PHYSICS -> RocketPhysicsPanel(
                    tier = activeTier,
                    config = rocketConfig,
                    result = rocketResult,
                    playbackFraction = rocketPlayback,
                    isPlaying = isRocketPlaying,
                    onTogglePlay = {
                        if (rocketPlayback >= 0.99f) rocketPlayback = 0f
                        isRocketPlaying = !isRocketPlaying
                    },
                    onScrubPlayback = {
                        isRocketPlaying = false
                        rocketPlayback = it
                    },
                    onUpdateConfig = { rocketConfig = it },
                    onRunSimulation = {
                        scope.launch {
                            rocketResult = RocketSimulationEngine.simulate(rocketConfig, lowRamMode)
                            rocketPlayback = 0f
                            isRocketPlaying = true
                        }
                    }
                )
                LabDiscipline.CHEMISTRY -> ChemistryLabPanel(
                    tier = activeTier,
                    selectedReaction = selectedReaction,
                    gramsA = chemGramsA,
                    gramsB = chemGramsB,
                    initialTempC = chemInitialTempC,
                    volumeL = chemVolumeL,
                    result = chemResult,
                    onSelectReaction = { selectedReaction = it },
                    onChangeGramsA = { chemGramsA = it },
                    onChangeGramsB = { chemGramsB = it },
                    onChangeTempC = { chemInitialTempC = it },
                    onChangeVolumeL = { chemVolumeL = it }
                )
                LabDiscipline.MATH -> MathSurfaceLabPanel(
                    preset = mathPreset,
                    amplitude = mathAmplitude,
                    frequency = mathFrequency,
                    grid = mathGrid,
                    onSelectPreset = { mathPreset = it },
                    onChangeAmplitude = { mathAmplitude = it },
                    onChangeFrequency = { mathFrequency = it }
                )
                LabDiscipline.ICT -> IctSystemsLabPanel(
                    state = ictState,
                    coreACongestion = ictCongestionA,
                    coreBCongestion = ictCongestionB,
                    onSelectGate = { ictGateKind = it },
                    onToggleInputA = { ictInputA = !ictInputA },
                    onToggleInputB = { ictInputB = !ictInputB },
                    onChangeFloatVal = { ictFloatVal = it },
                    onChangeCoreACongestion = { ictCongestionA = it },
                    onChangeCoreBCongestion = { ictCongestionB = it }
                )
            }

            // Export to PDF & Attach to Study Note Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        buildCurrentReport()?.let(onExportReportPdf)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("lab_export_pdf_button")
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export PDF", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                OutlinedButton(
                    onClick = { showAttachNoteSheet = true },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("lab_export_note_button")
                ) {
                    Icon(Icons.Default.EditNote, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Attach to Note", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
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
