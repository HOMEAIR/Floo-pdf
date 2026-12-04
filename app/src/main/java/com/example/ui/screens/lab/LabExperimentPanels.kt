package com.example.ui.screens.lab

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.database.DocumentEntity
import com.example.lab.models.ChemicalReactionSpec
import com.example.lab.models.ChemistryPresets
import com.example.lab.models.ChemistrySimulationResult
import com.example.lab.models.IctSimulationState
import com.example.lab.models.LabTier
import com.example.lab.models.LogicGateKind
import com.example.lab.models.MathSurfaceGrid
import com.example.lab.models.MathSurfacePreset
import com.example.lab.models.RocketSimulationConfig
import com.example.lab.models.RocketSimulationResult
import com.example.ui.screens.FolioBottomModalPlate
import java.util.Locale
import kotlin.math.roundToInt

// ==================== SHARED METRIC TILE ====================

@Composable
fun LabMetricTile(
    label: String,
    value: String,
    accent: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(0.75.dp, accent.copy(alpha = 0.28f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun LabSliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    testTag: String
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )
    }
}

// ==================== 1. PHYSICS: ROCKET ENGINE & TRAJECTORY PANEL ====================

@Composable
fun RocketPhysicsPanel(
    tier: LabTier,
    config: RocketSimulationConfig,
    result: RocketSimulationResult?,
    playbackFraction: Float,
    isPlaying: Boolean,
    onTogglePlay: () -> Unit,
    onScrubPlayback: (Float) -> Unit,
    onUpdateConfig: (RocketSimulationConfig) -> Unit,
    onRunSimulation: () -> Unit
) {
    val activeSample = result?.telemetry?.let { list ->
        if (list.isEmpty()) null
        else list[((list.size - 1) * playbackFraction.coerceIn(0f, 1f)).roundToInt().coerceIn(0, list.lastIndex)]
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Playback scrubber + live instant telemetry bar
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onTogglePlay,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("rocket_play_pause_button")
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Pause Flight Replay" else "Play Flight Replay"
                    )
                }
                Slider(
                    value = playbackFraction,
                    onValueChange = onScrubPlayback,
                    valueRange = 0f..1f,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("rocket_playback_slider")
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = activeSample?.let { String.format(Locale.US, "T+%.0fs", it.timeSec) } ?: "T+0s",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Instant Mission Telemetry Grid
        if (result != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LabMetricTile(
                    label = "Apogee",
                    value = String.format(Locale.US, "%.2f km", result.apogeeAltitudeM / 1000.0),
                    accent = Color(0xFF0EA5E9),
                    modifier = Modifier.weight(1f)
                )
                LabMetricTile(
                    label = "Max Speed",
                    value = String.format(Locale.US, "%.0f m/s", result.maxSpeedMPerSec),
                    accent = Color(0xFF38BDF8),
                    modifier = Modifier.weight(1f)
                )
                LabMetricTile(
                    label = "Peak Mach",
                    value = String.format(Locale.US, "M %.2f", result.maxMach),
                    accent = Color(0xFFF59E0B),
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LabMetricTile(
                    label = "Ideal Delta-V",
                    value = String.format(Locale.US, "%.0f m/s", result.theoreticalDeltaVMps),
                    accent = Color(0xFF10B981),
                    modifier = Modifier.weight(1f)
                )
                LabMetricTile(
                    label = "Max-Q Pressure",
                    value = String.format(Locale.US, "%.1f kPa", result.maxQPa / 1000.0),
                    accent = Color(0xFFEC4899),
                    modifier = Modifier.weight(1f)
                )
                LabMetricTile(
                    label = "Peak Load",
                    value = String.format(Locale.US, "%.2f g", result.maxAccelG),
                    accent = Color(0xFF8B5CF6),
                    modifier = Modifier.weight(1f)
                )
            }

            // Live scrubbed frame telemetry
            if (activeSample != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = String.format(
                            Locale.US,
                            "Live Frame • Stage %d • Alt %.2f km • Vel %.0f m/s • Isp %.0fs • Flow %.1f kg/s • %s",
                            activeSample.activeStageIndex,
                            activeSample.altitudeY_m / 1000.0,
                            activeSample.speedMPerSec,
                            activeSample.ispEffectiveSec,
                            activeSample.massFlowKgPerSec,
                            result.solverLabel
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // Controls scaled by Academic Tier
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Propulsion & Guidance Parameters (${config.presetName})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )

                val minThrustKn = when (tier) {
                    LabTier.FOUNDATIONAL -> 0.5f
                    LabTier.HONOURS -> 80f
                    LabTier.RESEARCH_NASA -> 4000f
                }
                val maxThrustKn = when (tier) {
                    LabTier.FOUNDATIONAL -> 4.0f
                    LabTier.HONOURS -> 420f
                    LabTier.RESEARCH_NASA -> 12500f
                }

                LabSliderRow(
                    label = "Stage 1 Sea-Level Thrust",
                    valueLabel = String.format(Locale.US, "%.1f kN", config.stage1.thrustSeaLevelN / 1000.0),
                    value = (config.stage1.thrustSeaLevelN / 1000.0).toFloat(),
                    valueRange = minThrustKn..maxThrustKn,
                    onValueChange = { kn ->
                        val ratio = if (config.stage1.thrustSeaLevelN > 0.0) {
                            config.stage1.thrustVacuumN / config.stage1.thrustSeaLevelN
                        } else 1.12
                        onUpdateConfig(
                            config.copy(
                                stage1 = config.stage1.copy(
                                    thrustSeaLevelN = kn * 1000.0,
                                    thrustVacuumN = kn * 1000.0 * ratio
                                )
                            )
                        )
                    },
                    testTag = "rocket_thrust_slider"
                )

                LabSliderRow(
                    label = "Gravity Turn Pitch Angle (from Horizon)",
                    valueLabel = String.format(Locale.US, "%.0f°", config.pitchAngleDeg),
                    value = config.pitchAngleDeg.toFloat(),
                    valueRange = 45f..90f,
                    onValueChange = { deg ->
                        onUpdateConfig(config.copy(pitchAngleDeg = deg.toDouble()))
                    },
                    testTag = "rocket_pitch_slider"
                )

                if (tier != LabTier.FOUNDATIONAL) {
                    LabSliderRow(
                        label = "Stage 1 Vacuum Specific Impulse (Isp)",
                        valueLabel = String.format(Locale.US, "%.0f s", config.stage1.ispVacuumSec),
                        value = config.stage1.ispVacuumSec.toFloat(),
                        valueRange = 220f..450f,
                        onValueChange = { isp ->
                            onUpdateConfig(
                                config.copy(
                                    stage1 = config.stage1.copy(
                                        ispVacuumSec = isp.toDouble(),
                                        ispSeaLevelSec = (isp * 0.89).coerceAtLeast(180.0)
                                    )
                                )
                            )
                        },
                        testTag = "rocket_isp_slider"
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Atmospheric Drag & Wave-Drag Model",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = config.enableAtmosphereDrag,
                        onCheckedChange = { enabled ->
                            onUpdateConfig(config.copy(enableAtmosphereDrag = enabled))
                        },
                        modifier = Modifier.testTag("rocket_drag_switch")
                    )
                }

                Button(
                    onClick = onRunSimulation,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("rocket_simulate_button")
                ) {
                    Icon(Icons.Default.RocketLaunch, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Launch & Solve Trajectory")
                }

                // NASA-tier pitch parameter sweep readout
                if (tier == LabTier.RESEARCH_NASA && result != null && result.pitchSweepCurve.isNotEmpty()) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text(
                        text = "PhD/NASA Pitch-Angle Parameter Sweep",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        result.pitchSweepCurve.forEach { pt ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text("${pt.paramValue.toInt()}°", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                    Text("${pt.peakAltitudeKm.toInt()} km", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==================== 2. CHEMISTRY REACTOR PANEL ====================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChemistryLabPanel(
    tier: LabTier,
    selectedReaction: ChemicalReactionSpec,
    gramsA: Float,
    gramsB: Float,
    initialTempC: Float,
    volumeL: Float,
    result: ChemistrySimulationResult?,
    onSelectReaction: (ChemicalReactionSpec) -> Unit,
    onChangeGramsA: (Float) -> Unit,
    onChangeGramsB: (Float) -> Unit,
    onChangeTempC: (Float) -> Unit,
    onChangeVolumeL: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ChemistryPresets.ALL.forEach { spec ->
                FilterChip(
                    selected = spec.id == selectedReaction.id,
                    onClick = { onSelectReaction(spec) },
                    label = { Text(spec.reactantAName + " + " + spec.reactantBName) },
                    modifier = Modifier.testTag("chem_preset_${spec.id}")
                )
            }
        }

        if (result?.hazardTriggered != null) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFFEF4444).copy(alpha = 0.14f),
                border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.WarningAmber, contentDescription = "Hazard Warning", tint = Color(0xFFEF4444))
                    Text(
                        text = result.hazardTriggered,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        if (result != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LabMetricTile(
                    label = "Limiting Reagent",
                    value = result.limitingReagentName,
                    accent = Color(0xFF10B981),
                    modifier = Modifier.weight(1f)
                )
                LabMetricTile(
                    label = "Peak Temp",
                    value = String.format(Locale.US, "%.1f °C", result.peakTempCelsius),
                    accent = Color(0xFFF59E0B),
                    modifier = Modifier.weight(1f)
                )
                LabMetricTile(
                    label = "Delta H",
                    value = String.format(Locale.US, "%.1f kJ", result.deltaHKJ),
                    accent = Color(0xFF0EA5E9),
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LabMetricTile(
                    label = "Yield / Conv.",
                    value = String.format(Locale.US, "%.2f mol (%.0f%%)", result.maxProductMoles, result.conversionPercent),
                    accent = Color(0xFF8B5CF6),
                    modifier = Modifier.weight(1f)
                )
                LabMetricTile(
                    label = if (selectedReaction.producesGas) "STP Gas" else "Est. pH",
                    value = if (selectedReaction.producesGas) {
                        String.format(Locale.US, "%.2f L %s", result.gasVolumeLitersAtSTP, selectedReaction.gasFormula)
                    } else {
                        String.format(Locale.US, "pH %.2f", result.phEstimate)
                    },
                    accent = Color(0xFFEC4899),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = selectedReaction.equation,
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = selectedReaction.hazardNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                LabSliderRow(
                    label = "${selectedReaction.reactantAName} Mass",
                    valueLabel = String.format(Locale.US, "%.1f g", gramsA),
                    value = gramsA,
                    valueRange = 2f..120f,
                    onValueChange = onChangeGramsA,
                    testTag = "chem_mass_a_slider"
                )
                LabSliderRow(
                    label = "${selectedReaction.reactantBName} Mass",
                    valueLabel = String.format(Locale.US, "%.1f g", gramsB),
                    value = gramsB,
                    valueRange = 2f..120f,
                    onValueChange = onChangeGramsB,
                    testTag = "chem_mass_b_slider"
                )
                LabSliderRow(
                    label = "Initial Reactor Temp",
                    valueLabel = String.format(Locale.US, "%.0f °C", initialTempC),
                    value = initialTempC,
                    valueRange = 5f..95f,
                    onValueChange = onChangeTempC,
                    testTag = "chem_temp_slider"
                )
                if (tier != LabTier.FOUNDATIONAL) {
                    LabSliderRow(
                        label = "Solution Volume",
                        valueLabel = String.format(Locale.US, "%.2f L", volumeL),
                        value = volumeL,
                        valueRange = 0.25f..3.0f,
                        onValueChange = onChangeVolumeL,
                        testTag = "chem_volume_slider"
                    )
                }
            }
        }
    }
}

// ==================== 3. MATH 3D SURFACE & CALCULUS PANEL ====================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MathSurfaceLabPanel(
    preset: MathSurfacePreset,
    amplitude: Float,
    frequency: Float,
    grid: MathSurfaceGrid?,
    onSelectPreset: (MathSurfacePreset) -> Unit,
    onChangeAmplitude: (Float) -> Unit,
    onChangeFrequency: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MathSurfacePreset.entries.forEach { item ->
                FilterChip(
                    selected = item == preset,
                    onClick = { onSelectPreset(item) },
                    label = { Text(item.title) },
                    modifier = Modifier.testTag("math_preset_${item.name.lowercase()}")
                )
            }
        }

        if (grid != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LabMetricTile(
                    label = "Z Range",
                    value = String.format(Locale.US, "%.2f .. %.2f", grid.zMin, grid.zMax),
                    accent = Color(0xFF8B5CF6),
                    modifier = Modifier.weight(1f)
                )
                LabMetricTile(
                    label = "Mesh Density",
                    value = "${grid.gridResolution} x ${grid.gridResolution}",
                    accent = Color(0xFF0EA5E9),
                    modifier = Modifier.weight(1f)
                )
                LabMetricTile(
                    label = "2D Integral",
                    value = String.format(Locale.US, "%.2f", grid.numericVolumeIntegral),
                    accent = Color(0xFF10B981),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = preset.formula,
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Drag the 3D surface viewport above to orbit and inspect saddle/gradient curvature.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LabSliderRow(
                    label = "Amplitude Multiplier",
                    valueLabel = String.format(Locale.US, "%.2fx", amplitude),
                    value = amplitude,
                    valueRange = 0.3f..2.2f,
                    onValueChange = onChangeAmplitude,
                    testTag = "math_amplitude_slider"
                )
                LabSliderRow(
                    label = "Spatial Frequency",
                    valueLabel = String.format(Locale.US, "%.2fx", frequency),
                    value = frequency,
                    valueRange = 0.5f..2.0f,
                    onValueChange = onChangeFrequency,
                    testTag = "math_frequency_slider"
                )
            }
        }
    }
}

// ==================== 4. ICT DIGITAL LOGIC, IEEE-754 & ROUTING PANEL ====================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IctSystemsLabPanel(
    state: IctSimulationState,
    coreACongestion: Float,
    coreBCongestion: Float,
    onSelectGate: (LogicGateKind) -> Unit,
    onToggleInputA: () -> Unit,
    onToggleInputB: () -> Unit,
    onChangeFloatVal: (Float) -> Unit,
    onChangeCoreACongestion: (Float) -> Unit,
    onChangeCoreBCongestion: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            LogicGateKind.entries.forEach { gate ->
                FilterChip(
                    selected = gate == state.gateKind,
                    onClick = { onSelectGate(gate) },
                    label = { Text(gate.label) },
                    modifier = Modifier.testTag("ict_gate_${gate.name.lowercase()}")
                )
            }
        }

        // Interactive Binary Inputs (minimum 48dp height)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onToggleInputA,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("ict_input_a_button")
            ) {
                Text("Input A = ${if (state.inputA) 1 else 0}")
            }
            Button(
                onClick = onToggleInputB,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("ict_input_b_button")
            ) {
                Text("Input B = ${if (state.inputB) 1 else 0}")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LabMetricTile(
                label = if (state.gateKind == LogicGateKind.HALF_ADDER) "Sum / Carry" else "Output Y",
                value = if (state.gateKind == LogicGateKind.HALF_ADDER) {
                    "S=${if (state.outputPrimary) 1 else 0}, C=${if (state.outputCarry) 1 else 0}"
                } else {
                    if (state.outputPrimary) "1 (HIGH)" else "0 (LOW)"
                },
                accent = Color(0xFFF59E0B),
                modifier = Modifier.weight(1f)
            )
            LabMetricTile(
                label = "Dijkstra Path",
                value = state.shortestPathNodes.joinToString("→"),
                accent = Color(0xFF10B981),
                modifier = Modifier.weight(1f)
            )
            LabMetricTile(
                label = "Est. RTT",
                value = "${state.totalRttMs} ms",
                accent = Color(0xFF0EA5E9),
                modifier = Modifier.weight(1f)
            )
        }

        // IEEE-754 32-bit Representation Inspector + Network Congestion Sliders
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "IEEE-754 32-bit Binary & Hex (${state.ieeeHex})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = state.ieeeBinary32,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.primary
                )
                LabSliderRow(
                    label = "Float Value",
                    valueLabel = String.format(Locale.US, "%.2f", state.ieeeFloatValue),
                    value = state.ieeeFloatValue,
                    valueRange = -64f..64f,
                    onValueChange = onChangeFloatVal,
                    testTag = "ict_float_slider"
                )
                LabSliderRow(
                    label = "Core-A Router Congestion",
                    valueLabel = String.format(Locale.US, "%.1fx", coreACongestion),
                    value = coreACongestion,
                    valueRange = 1f..5f,
                    onValueChange = onChangeCoreACongestion,
                    testTag = "ict_congestion_a_slider"
                )
                LabSliderRow(
                    label = "Core-B Router Congestion",
                    valueLabel = String.format(Locale.US, "%.1fx", coreBCongestion),
                    value = coreBCongestion,
                    valueRange = 1f..5f,
                    onValueChange = onChangeCoreBCongestion,
                    testTag = "ict_congestion_b_slider"
                )
            }
        }
    }
}

// ==================== ATTACH LAB REPORT TO STUDY NOTE MODAL PLATE ====================

@Composable
fun AttachLabReportToNotePlate(
    reportTitle: String,
    notebooks: List<DocumentEntity>,
    onDismiss: () -> Unit,
    onCreateNewNoteWithReport: () -> Unit,
    onAppendToExistingNote: (DocumentEntity) -> Unit
) {
    FolioBottomModalPlate(
        onDismissRequest = onDismiss,
        title = "Attach Lab Report to Study Note",
        subtitle = reportTitle,
        icon = Icons.Default.Description
    ) {
        Surface(
            onClick = onCreateNewNoteWithReport,
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("lab_create_new_note_option")
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Create New Lab Study Note",
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Create New Study Note",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Saves full equations, telemetry & chart inside a new Notebook",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    )
                }
            }
        }

        if (notebooks.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Or append report page to an existing Notebook:",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                notebooks.take(8).forEach { doc ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onAppendToExistingNote(doc) }
                            .minimumInteractiveComponentSize()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Description,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = doc.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${doc.pageCount} pages • ${doc.folderName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
    }
}
