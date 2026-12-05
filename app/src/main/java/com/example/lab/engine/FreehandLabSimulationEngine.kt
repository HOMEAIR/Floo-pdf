package com.example.lab.engine

import com.example.lab.models.ConnectionPortType
import com.example.lab.models.EquipmentMaterial
import com.example.lab.models.EquipmentRole
import com.example.lab.models.LabDiscipline
import com.example.lab.models.LabEquipmentCatalog
import com.example.lab.models.LabEquipmentSpec
import com.example.lab.models.LabExperimentReport
import com.example.lab.models.LabTelemetryRow
import com.example.lab.models.LabTier
import com.example.lab.models.MatterState
import com.example.lab.models.PeriodicElement
import com.example.lab.models.PeriodicTableCatalog
import com.example.lab.models.PhysicalConstants
import java.util.Locale
import java.util.UUID
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

enum class TemperatureScale(val suffix: String) {
    CELSIUS("°C"),
    KELVIN("K"),
    FAHRENHEIT("°F")
}

enum class ScientificClassification(val label: String) {
    EXPERIMENTALLY_ESTABLISHED("Experimentally Established"),
    EDUCATIONAL_APPROXIMATION("Educational Approximation"),
    THEORETICAL_UNSUPPORTED("Theoretical / Unverified Combination")
}

enum class BreakageCause(val label: String) {
    MECHANICAL_IMPACT("Mechanical drop / collision impact"),
    THERMAL_SHOCK("Rapid thermal shock ΔT exceeded glass tolerance"),
    OVERPRESSURE("Internal sealed gas overpressure rupture")
}

data class CrackLine(
    val x1: Float,
    val y1: Float,
    val x2: Float,
    val y2: Float
)

data class GlassFragment(
    val id: String,
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val angleDeg: Float,
    val omegaDegPerSec: Float,
    val sizePx: Float,
    val tintHex: Long
)

data class LiquidPuddle(
    val id: String,
    val x: Float,
    val y: Float,
    val widthPx: Float,
    val volumeMl: Float,
    val colorHex: Long
)

data class FluidBubble(
    val id: String,
    val vesselId: String,
    val normX: Float, // 0..1 inside liquid column
    val normY: Float, // 0 bottom .. 1 meniscus
    val radiusPx: Float,
    val speedNorm: Float,
    val gasLabel: String
)

data class SteamPlume(
    val id: String,
    val vesselId: String,
    val normX: Float,
    val heightAboveRimPx: Float,
    val alpha: Float,
    val radiusPx: Float
)

data class ChemicalLot(
    val formula: String,
    val displayName: String,
    val massGrams: Double,
    val moles: Double,
    val molarMass: Double,
    val colorHex: Long,
    val isLiquid: Boolean,
    val isAcid: Boolean = false,
    val isBase: Boolean = false
)

data class ReactionInputEntry(
    val formulaOrSymbol: String,
    val amount: Double,
    val unit: String // "g" or "mol"
)

data class ReactionProductSummary(
    val formula: String,
    val name: String,
    val massGrams: Double,
    val moles: Double,
    val state: String,
    val colorHex: Long
)

data class AutoReactionCalculationResult(
    val balancedEquation: String,
    val reactionTitle: String,
    val limitingReagent: String,
    val excessReagent: String?,
    val remainingExcessGrams: Double,
    val products: List<ReactionProductSummary>,
    val deltaHKJ: Double,
    val gasVolumeLitersStp: Double,
    val estimatedPh: Double,
    val resultantColorHex: Long,
    val totalInputMassGrams: Double,
    val totalOutputMassGrams: Double,
    val classification: ScientificClassification,
    val notes: String
)

data class LabConnectionEdge(
    val id: String = UUID.randomUUID().toString(),
    val fromObjectId: String,
    val toObjectId: String,
    val fromPort: ConnectionPortType,
    val toPort: ConnectionPortType,
    val relationLabel: String
)

/**
 * Runtime instance of any 3D equipment placed on the unbounded interactive bench.
 */
data class LabBenchObject(
    val id: String = UUID.randomUUID().toString(),
    val specId: String,
    val customLabel: String? = null,
    val xPx: Float,
    val yPx: Float,
    val vxPx: Float = 0f,
    val vyPx: Float = 0f,
    val angleDeg: Float = 0f,
    val isHeld: Boolean = false,
    val dropPeakYPx: Float = yPx,

    // Glass & Material state
    val isBroken: Boolean = false,
    val breakageCause: BreakageCause? = null,
    val crackLines: List<CrackLine> = emptyList(),

    // Liquid, Wave & Thermal state
    val liquidVolumeMl: Float = 0f,
    val waveHeights: FloatArray = FloatArray(24),
    val waveVel: FloatArray = FloatArray(24),
    val tempC: Double = 25.0,
    val vesselWallTempC: Double = 25.0,
    val probeMeasuredTempC: Double = 25.0,
    val immersionDepthRatio: Float = 0f, // 0..1 for Thermometer, Glass Rod, Hydrometer, Burette tip
    val solutionColorHex: Long = 0x5538BDF8,
    val precipitateColorHex: Long? = null,
    val precipitateFraction: Float = 0f,
    val viscosityFactor: Float = 1.0f, // Water = 1.0
    val boilingPointC: Double = 100.0,
    val phValue: Double = 7.0,
    val isSealedWithStopper: Boolean = false,
    val gasPressureAtm: Double = 1.0,
    val gasLabel: String = "",
    val condensateCollectedMl: Float = 0f,

    // Burner / Heating state
    val burnerOn: Boolean = false,
    val flameLevel: Float = 0f, // 0..1
    val flameColorHex: Long = 0xFF38BDF8,
    val flameElementSymbol: String? = null,

    // Chemistry contents & logs
    val chemicalLots: List<ChemicalLot> = emptyList(),
    val lastReactionEquation: String = "",
    val lastReactionNote: String = "",
    val classification: ScientificClassification = ScientificClassification.EXPERIMENTALLY_ESTABLISHED,
    val hazardWarning: String? = null,

    // Physics / Circuit / Optics / Mechanics state
    val switchClosed: Boolean = true,
    val voltageSettingV: Double = 9.0,
    val resistanceSettingOhm: Double = 18.0,
    val measuredCurrentA: Double = 0.0,
    val measuredVoltageV: Double = 0.0,
    val measuredPowerW: Double = 0.0,
    val focalLengthCm: Double = 15.0,
    val pendulumLengthM: Double = 0.85,
    val pendulumAngleRad: Double = 0.28,
    val pendulumOmegaRad: Double = 0.0,
    val attachedLoadGrams: Double = 0.0,
    val springExtensionCm: Double = 0.0,
    val readingDisplay: String = ""
) {
    val spec: LabEquipmentSpec?
        get() = LabEquipmentCatalog.findById(specId)

    val label: String
        get() = customLabel ?: spec?.name ?: specId

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is LabBenchObject) return false
        return id == other.id &&
            specId == other.specId &&
            xPx == other.xPx &&
            yPx == other.yPx &&
            angleDeg == other.angleDeg &&
            isBroken == other.isBroken &&
            liquidVolumeMl == other.liquidVolumeMl &&
            tempC == other.tempC &&
            probeMeasuredTempC == other.probeMeasuredTempC &&
            flameLevel == other.flameLevel &&
            burnerOn == other.burnerOn &&
            switchClosed == other.switchClosed &&
            measuredCurrentA == other.measuredCurrentA &&
            gasPressureAtm == other.gasPressureAtm &&
            chemicalLots == other.chemicalLots &&
            lastReactionEquation == other.lastReactionEquation
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + specId.hashCode()
        result = 31 * result + xPx.hashCode()
        result = 31 * result + yPx.hashCode()
        result = 31 * result + liquidVolumeMl.hashCode()
        result = 31 * result + tempC.hashCode()
        return result
    }
}

data class LabBenchPreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val domainLabel: String
)

data class LabWorkspaceSnapshot(
    val id: String,
    val name: String,
    val savedAtMs: Long,
    val objects: List<LabBenchObject>,
    val connections: List<LabConnectionEdge>
)

data class SnapSuggestion(
    val sourceId: String,
    val targetId: String,
    val fromPort: ConnectionPortType,
    val toPort: ConnectionPortType,
    val relationLabel: String,
    val distancePx: Float
)

data class ReagentPresetSpec(
    val formula: String,
    val name: String,
    val molarMass: Double,
    val defaultMassG: Double,
    val defaultVolumeMl: Float,
    val colorHex: Long,
    val isLiquid: Boolean,
    val isAcid: Boolean = false,
    val isBase: Boolean = false
)

data class LabSimulationState(
    val objects: List<LabBenchObject> = emptyList(),
    val connections: List<LabConnectionEdge> = emptyList(),
    val glassFragments: List<GlassFragment> = emptyList(),
    val liquidPuddles: List<LiquidPuddle> = emptyList(),
    val bubbles: List<FluidBubble> = emptyList(),
    val steamPlumes: List<SteamPlume> = emptyList(),
    val selectedObjectId: String? = null,
    val draggingObjectId: String? = null,
    val snapSuggestion: SnapSuggestion? = null,
    val temperatureScale: TemperatureScale = TemperatureScale.CELSIUS,
    val pressureUnit: String = "kPa", // Pa, kPa, atm
    val gravityMps2: Double = PhysicalConstants.G0_STANDARD,
    val simTimeSec: Double = 0.0,
    val isPaused: Boolean = false,
    val statusBanner: String = "Drag instruments or elements from trays onto the 3D bench.",
    val lastAutoReaction: AutoReactionCalculationResult? = null,
    val reactionLog: List<String> = emptyList()
)

object LabReagentStock {
    val REAGENTS: List<ReagentPresetSpec> = listOf(
        ReagentPresetSpec("H2O", "Distilled Water", 18.015, 100.0, 100f, 0x5538BDF8, isLiquid = true),
        ReagentPresetSpec("HCl", "Hydrochloric Acid (1 M)", 36.46, 3.65, 50f, 0x44BAE6FD, isLiquid = true, isAcid = true),
        ReagentPresetSpec("NaOH", "Sodium Hydroxide (1 M)", 40.00, 4.00, 50f, 0x44E0F2FE, isLiquid = true, isBase = true),
        ReagentPresetSpec("H2SO4", "Sulfuric Acid (1 M)", 98.079, 4.90, 50f, 0x44FDE68A, isLiquid = true, isAcid = true),
        ReagentPresetSpec("CuSO4", "Copper(II) Sulfate (aq)", 159.609, 8.00, 60f, 0xAA0284C7, isLiquid = true),
        ReagentPresetSpec("KMnO4", "Potassium Permanganate", 158.034, 1.58, 50f, 0xBB9333EA, isLiquid = true),
        ReagentPresetSpec("AgNO3", "Silver Nitrate (aq)", 169.87, 3.40, 40f, 0x44F1F5F9, isLiquid = true),
        ReagentPresetSpec("NaCl", "Sodium Chloride (aq)", 58.44, 5.84, 50f, 0x44E2E8F0, isLiquid = false),
        ReagentPresetSpec("KI", "Potassium Iodide (aq)", 166.00, 3.32, 40f, 0x44FEF9C3, isLiquid = true),
        ReagentPresetSpec("Pb(NO3)2", "Lead(II) Nitrate (aq)", 331.2, 3.31, 40f, 0x44E2E8F0, isLiquid = true),
        ReagentPresetSpec("FeCl3", "Iron(III) Chloride (aq)", 162.2, 3.24, 50f, 0xAAD97706, isLiquid = true),
        ReagentPresetSpec("BaCl2", "Barium Chloride (aq)", 208.23, 4.16, 40f, 0x44E0F2FE, isLiquid = true),
        ReagentPresetSpec("Na2SO4", "Sodium Sulfate (aq)", 142.04, 2.84, 40f, 0x44F1F5F9, isLiquid = true),
        ReagentPresetSpec("CaCO3", "Calcium Carbonate", 100.086, 5.00, 0f, 0xFFF8FAFC, isLiquid = false),
        ReagentPresetSpec("CoCl2", "Cobalt(II) Chloride (aq)", 129.84, 2.60, 50f, 0xBBEC4899, isLiquid = true),
        ReagentPresetSpec("NH4NO3", "Ammonium Nitrate (Endo)", 80.043, 8.00, 0f, 0xFFF1F5F9, isLiquid = false),
        ReagentPresetSpec("Phenolphthalein", "Phenolphthalein Indicator", 318.32, 0.10, 5f, 0x33F472B6, isLiquid = true)
    )
}

/**
 * Unified connected physics, fluid dynamics, thermal equilibrium, glass fracture,
 * chemical stoichiometry & acoustics workbench simulation engine.
 */
class FreehandLabSimulationEngine(
    private val acousticEngine: LabAcousticEngine? = null
) {
    companion object {
        const val BENCH_SURFACE_Y = 88f
        const val BENCH_FLOOR_TOP_Y = -220f
        const val GRAVITY_PX_PER_S2 = 960f
        const val SNAP_DISTANCE_PX = 105f
        const val HARD_DROP_BREAK_SPEED_PX = 580f
        private const val PENDULUM_DAMPING_PER_S = 0.045
        private const val SHARD_AIR_DRAG_PER_S = 0.45f
        private const val WATER_LATENT_HEAT_J_PER_G = 2257.0
    }

    var state: LabSimulationState = LabSimulationState()
        private set

    val savedWorkspaces: MutableList<LabWorkspaceSnapshot> = mutableListOf()

    val WORKBENCH_PRESETS: List<LabBenchPreset> = listOf(
        LabBenchPreset("preset_titration", "Acid-Base Titration Stand", "Retort Stand + Clamp + Burette + Conical Flask + pH", "Chemistry"),
        LabBenchPreset("preset_heating_distill", "Heating & Condenser Rig", "Bunsen Burner + Boiling Flask + Thermometer + Condenser + Beaker", "Chemistry"),
        LabBenchPreset("preset_metal_acid", "Zn + HCl Gas & CuSO4", "Beakers + Thermometer + Glass Rod + CuSO4 / Zn / HCl", "Chemistry"),
        LabBenchPreset("preset_circuit", "Ohm's Law & Lamp Circuit", "Battery + Key + Ammeter + Rheostat + Bulb + Voltmeter", "Physics"),
        LabBenchPreset("preset_optics", "Optical Bench & Convex Lens", "Optical Bench + Ray Box + Convex Lens + Prism", "Physics")
    )

    init {
        loadBenchPreset("preset_heating_distill")
    }

    fun getSnapshotState(): LabSimulationState = state

    fun setPaused(paused: Boolean) {
        state = state.copy(isPaused = paused)
    }

    fun setTemperatureScale(scale: TemperatureScale) {
        state = state.copy(temperatureScale = scale)
    }

    fun setPressureUnit(unit: String) {
        state = state.copy(pressureUnit = unit)
    }

    fun selectObject(id: String?) {
        state = state.copy(selectedObjectId = id)
    }

    fun formatTemperature(tempC: Double, scale: TemperatureScale = state.temperatureScale): String {
        return when (scale) {
            TemperatureScale.CELSIUS -> String.format(Locale.US, "%.1f °C", tempC)
            TemperatureScale.KELVIN -> String.format(Locale.US, "%.1f K", tempC + 273.15)
            TemperatureScale.FAHRENHEIT -> String.format(Locale.US, "%.1f °F", tempC * 9.0 / 5.0 + 32.0)
        }
    }

    fun formatPressure(pressureAtm: Double, unit: String = state.pressureUnit): String {
        val kpa = pressureAtm * 101.325
        return when (unit.lowercase(Locale.US)) {
            "pa" -> String.format(Locale.US, "%.0f Pa", kpa * 1000.0)
            "atm" -> String.format(Locale.US, "%.3f atm", pressureAtm)
            else -> String.format(Locale.US, "%.2f kPa", kpa)
        }
    }

    // ==================== SPAWN, REMOVE & WORKSPACE MANAGEMENT ====================

    fun spawnEquipment(
        specId: String,
        xPx: Float = ((state.objects.size % 5) - 2) * 95f,
        yPx: Float = BENCH_SURFACE_Y
    ): LabBenchObject? {
        val spec = LabEquipmentCatalog.findById(specId) ?: return null
        val initialLiquid = when (specId) {
            "chem_beaker", "chem_conical_flask", "chem_water_bath" -> 120f
            "chem_test_tube", "chem_boiling_tube" -> 12f
            "chem_measuring_cylinder" -> 50f
            "chem_burette" -> 50f
            "chem_pipette" -> 10f
            "phys_calorimeter", "phys_overflow_can" -> 110f
            else -> 0f
        }
        val initialLots = if (initialLiquid > 0f) {
            listOf(ChemicalLot("H2O", "Distilled Water", initialLiquid.toDouble(), initialLiquid / 18.015, 18.015, 0x5538BDF8, true))
        } else emptyList()

        val obj = LabBenchObject(
            specId = specId,
            xPx = xPx,
            yPx = yPx.coerceAtMost(BENCH_SURFACE_Y),
            dropPeakYPx = yPx,
            liquidVolumeMl = initialLiquid,
            chemicalLots = initialLots,
            flameColorHex = if (specId == "chem_spirit_lamp") 0xFFFB923C else 0xFF38BDF8
        )
        state = state.copy(
            objects = state.objects + obj,
            selectedObjectId = obj.id,
            statusBanner = "Placed ${spec.name} on bench."
        )
        acousticEngine?.play(
            if (spec.material.isGlassware) LabSoundEffect.GLASS_CLINK else LabSoundEffect.PLACEMENT_THUD,
            intensity = 0.65f,
            panX = (xPx / 420f).coerceIn(-1f, 1f)
        )
        return obj
    }

    fun removeObject(objectId: String) {
        state = state.copy(
            objects = state.objects.filterNot { it.id == objectId },
            connections = state.connections.filterNot { it.fromObjectId == objectId || it.toObjectId == objectId },
            selectedObjectId = if (state.selectedObjectId == objectId) null else state.selectedObjectId
        )
    }

    fun resetBench() {
        state = LabSimulationState(
            temperatureScale = state.temperatureScale,
            pressureUnit = state.pressureUnit,
            statusBanner = "Workbench cleared. Ready for a new setup."
        )
    }

    fun cleanupBrokenGlass() {
        val brokenCount = state.objects.count { it.isBroken }
        val shardCount = state.glassFragments.size
        val cleanedObjects = state.objects.filterNot { it.isBroken }
        val cleanedIds = cleanedObjects.mapTo(HashSet()) { it.id }
        state = state.copy(
            objects = cleanedObjects,
            connections = state.connections.filter { it.fromObjectId in cleanedIds && it.toObjectId in cleanedIds },
            glassFragments = emptyList(),
            liquidPuddles = emptyList(),
            selectedObjectId = if (state.selectedObjectId in cleanedIds) state.selectedObjectId else null,
            statusBanner = "Swept away $brokenCount broken vessel(s), $shardCount glass shard(s) & spills."
        )
        acousticEngine?.play(LabSoundEffect.MECHANICAL_SLIDE, intensity = 0.7f)
    }

    fun saveWorkspace(name: String): LabWorkspaceSnapshot {
        val cleanName = name.trim().ifEmpty { "Lab Setup ${savedWorkspaces.size + 1}" }
        val snap = LabWorkspaceSnapshot(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            savedAtMs = System.currentTimeMillis(),
            objects = state.objects.map { it.copy(waveHeights = it.waveHeights.copyOf(), waveVel = it.waveVel.copyOf()) },
            connections = state.connections.toList()
        )
        savedWorkspaces.add(0, snap)
        state = state.copy(statusBanner = "Saved workspace \"$cleanName\".")
        return snap
    }

    fun loadWorkspace(workspaceId: String) {
        val snap = savedWorkspaces.firstOrNull { it.id == workspaceId } ?: return
        state = state.copy(
            objects = snap.objects.map { it.copy(waveHeights = it.waveHeights.copyOf(), waveVel = it.waveVel.copyOf()) },
            connections = snap.connections.toList(),
            glassFragments = emptyList(),
            liquidPuddles = emptyList(),
            selectedObjectId = snap.objects.firstOrNull()?.id,
            statusBanner = "Loaded workspace \"${snap.name}\"."
        )
    }

    fun duplicateWorkspace(workspaceId: String): LabWorkspaceSnapshot? {
        val src = savedWorkspaces.firstOrNull { it.id == workspaceId } ?: return null
        val dup = src.copy(
            id = UUID.randomUUID().toString(),
            name = "${src.name} (Copy)",
            savedAtMs = System.currentTimeMillis()
        )
        savedWorkspaces.add(0, dup)
        return dup
    }

    fun loadBenchPreset(presetId: String) {
        val objs = mutableListOf<LabBenchObject>()
        val conns = mutableListOf<LabConnectionEdge>()
        var banner = "Loaded bench setup."

        when (presetId) {
            "preset_titration" -> {
                val stand = LabBenchObject(specId = "chem_retort_stand", xPx = -120f, yPx = BENCH_SURFACE_Y)
                val clamp = LabBenchObject(specId = "chem_bosshead_clamp", xPx = -96f, yPx = BENCH_SURFACE_Y - 115f)
                val burette = LabBenchObject(
                    specId = "chem_burette", xPx = -70f, yPx = BENCH_SURFACE_Y - 125f,
                    liquidVolumeMl = 45f,
                    chemicalLots = listOf(ChemicalLot("NaOH", "NaOH (0.1 M)", 0.18, 0.0045, 40.0, 0x44E0F2FE, true, isBase = true)),
                    phValue = 13.0, solutionColorHex = 0x55E0F2FE
                )
                val flask = LabBenchObject(
                    specId = "chem_conical_flask", xPx = -70f, yPx = BENCH_SURFACE_Y,
                    liquidVolumeMl = 50f,
                    chemicalLots = listOf(
                        ChemicalLot("HCl", "HCl (0.1 M)", 0.182, 0.005, 36.46, 0x55EC4899, true, isAcid = true),
                        ChemicalLot("H2O", "Water + Phenolphthalein", 50.0, 2.77, 18.015, 0x44F472B6, true)
                    ),
                    phValue = 1.0, solutionColorHex = 0x55F472B6
                )
                val phMeter = LabBenchObject(specId = "chem_ph_meter", xPx = 95f, yPx = BENCH_SURFACE_Y, immersionDepthRatio = 0.6f)
                objs += listOf(stand, clamp, burette, flask, phMeter)
                conns += LabConnectionEdge(fromObjectId = stand.id, toObjectId = clamp.id, fromPort = ConnectionPortType.SUPPORT_MOUNT, toPort = ConnectionPortType.SUPPORT_MOUNT, relationLabel = "Retort Stand -> Clamp")
                conns += LabConnectionEdge(fromObjectId = clamp.id, toObjectId = burette.id, fromPort = ConnectionPortType.SIDE_CLAMP, toPort = ConnectionPortType.SIDE_CLAMP, relationLabel = "Clamp -> Burette")
                conns += LabConnectionEdge(fromObjectId = burette.id, toObjectId = flask.id, fromPort = ConnectionPortType.DELIVERY_LINE, toPort = ConnectionPortType.TOP_MOUTH, relationLabel = "Burette -> Conical Flask")
                conns += LabConnectionEdge(fromObjectId = phMeter.id, toObjectId = flask.id, fromPort = ConnectionPortType.DIP_PROBE, toPort = ConnectionPortType.TOP_MOUTH, relationLabel = "pH Probe -> Conical Flask")
                banner = "Titration Rig ready: Burette (NaOH) -> Conical Flask (HCl). Open valve or drag!"
            }

            "preset_heating_distill" -> {
                val burner = LabBenchObject(specId = "chem_bunsen_burner", xPx = -150f, yPx = BENCH_SURFACE_Y, dropPeakYPx = BENCH_SURFACE_Y, burnerOn = true, flameLevel = 0.72f, flameColorHex = 0xFF38BDF8)
                val flask = LabBenchObject(
                    specId = "chem_distillation_flask", xPx = -150f, yPx = BENCH_SURFACE_Y - 78f, dropPeakYPx = BENCH_SURFACE_Y - 78f,
                    liquidVolumeMl = 135f, tempC = 42.0,
                    chemicalLots = listOf(
                        ChemicalLot("H2O", "Water", 120.0, 6.66, 18.015, 0x660EA5E9, true),
                        ChemicalLot("CuSO4", "Copper(II) Sulfate", 8.0, 0.05, 159.6, 0xCC0284C7, true)
                    ),
                    solutionColorHex = 0xAA0284C7
                )
                val thermo = LabBenchObject(
                    specId = "chem_thermometer", xPx = -142f, yPx = BENCH_SURFACE_Y - 118f, dropPeakYPx = BENCH_SURFACE_Y - 118f,
                    immersionDepthRatio = 0.65f, probeMeasuredTempC = 40.5
                )
                val condenser = LabBenchObject(specId = "chem_condenser", xPx = 0f, yPx = BENCH_SURFACE_Y - 76f, dropPeakYPx = BENCH_SURFACE_Y - 76f)
                val receiver = LabBenchObject(
                    specId = "chem_beaker", xPx = 155f, yPx = BENCH_SURFACE_Y, dropPeakYPx = BENCH_SURFACE_Y,
                    liquidVolumeMl = 45f,
                    chemicalLots = listOf(ChemicalLot("H2O", "Pure Distillate", 45.0, 2.5, 18.015, 0x5538BDF8, true)),
                    solutionColorHex = 0x5538BDF8
                )
                objs += listOf(burner, flask, thermo, condenser, receiver)
                conns += LabConnectionEdge(fromObjectId = burner.id, toObjectId = flask.id, fromPort = ConnectionPortType.BOTTOM_HEAT, toPort = ConnectionPortType.BOTTOM_HEAT, relationLabel = "Burner heating Flask")
                conns += LabConnectionEdge(fromObjectId = thermo.id, toObjectId = flask.id, fromPort = ConnectionPortType.DIP_PROBE, toPort = ConnectionPortType.TOP_MOUTH, relationLabel = "Thermometer in Flask")
                conns += LabConnectionEdge(fromObjectId = flask.id, toObjectId = condenser.id, fromPort = ConnectionPortType.DELIVERY_LINE, toPort = ConnectionPortType.DELIVERY_LINE, relationLabel = "Flask -> Liebig Condenser")
                conns += LabConnectionEdge(fromObjectId = condenser.id, toObjectId = receiver.id, fromPort = ConnectionPortType.DELIVERY_LINE, toPort = ConnectionPortType.TOP_MOUTH, relationLabel = "Condenser -> Receiver Beaker")
                banner = "Heating & Distillation Rig ready — drag apparatus or tap controls below."
            }

            "preset_metal_acid" -> {
                val beaker = LabBenchObject(
                    specId = "chem_beaker", xPx = -100f, yPx = BENCH_SURFACE_Y, dropPeakYPx = BENCH_SURFACE_Y,
                    liquidVolumeMl = 110f,
                    chemicalLots = listOf(ChemicalLot("HCl", "Hydrochloric Acid (2 M)", 7.3, 0.20, 36.46, 0x55BAE6FD, true, isAcid = true)),
                    phValue = 0.8, solutionColorHex = 0x55BAE6FD
                )
                val thermo = LabBenchObject(specId = "chem_thermometer", xPx = -75f, yPx = BENCH_SURFACE_Y - 35f, dropPeakYPx = BENCH_SURFACE_Y - 35f, immersionDepthRatio = 0.7f)
                val rod = LabBenchObject(specId = "chem_glass_rod", xPx = -122f, yPx = BENCH_SURFACE_Y - 25f, dropPeakYPx = BENCH_SURFACE_Y - 25f, immersionDepthRatio = 0.65f)
                val tube = LabBenchObject(
                    specId = "chem_test_tube", xPx = 95f, yPx = BENCH_SURFACE_Y, dropPeakYPx = BENCH_SURFACE_Y,
                    liquidVolumeMl = 15f,
                    chemicalLots = listOf(ChemicalLot("AgNO3", "Silver Nitrate", 1.7, 0.01, 169.87, 0x55E2E8F0, true)),
                    solutionColorHex = 0x55E2E8F0
                )
                val burner = LabBenchObject(specId = "chem_bunsen_burner", xPx = 205f, yPx = BENCH_SURFACE_Y, dropPeakYPx = BENCH_SURFACE_Y, burnerOn = false, flameLevel = 0f)
                objs += listOf(beaker, thermo, rod, tube, burner)
                conns += LabConnectionEdge(fromObjectId = thermo.id, toObjectId = beaker.id, fromPort = ConnectionPortType.DIP_PROBE, toPort = ConnectionPortType.TOP_MOUTH, relationLabel = "Thermometer in Beaker")
                conns += LabConnectionEdge(fromObjectId = rod.id, toObjectId = beaker.id, fromPort = ConnectionPortType.DIP_PROBE, toPort = ConnectionPortType.TOP_MOUTH, relationLabel = "Glass Rod in Beaker")
                banner = "Drop Zn, Mg, Na or NaCl from the Left Rail into Beaker or Tube."
            }

            "preset_circuit" -> {
                val battery = LabBenchObject(specId = "phys_battery_pack", xPx = -205f, yPx = BENCH_SURFACE_Y, dropPeakYPx = BENCH_SURFACE_Y, voltageSettingV = 12.0)
                val key = LabBenchObject(specId = "phys_plug_key", xPx = -105f, yPx = BENCH_SURFACE_Y, dropPeakYPx = BENCH_SURFACE_Y, switchClosed = true)
                val ammeter = LabBenchObject(specId = "phys_ammeter", xPx = -5f, yPx = BENCH_SURFACE_Y, dropPeakYPx = BENCH_SURFACE_Y)
                val rheostat = LabBenchObject(specId = "phys_rheostat", xPx = 95f, yPx = BENCH_SURFACE_Y, dropPeakYPx = BENCH_SURFACE_Y, resistanceSettingOhm = 12.0)
                val bulb = LabBenchObject(specId = "phys_light_bulb", xPx = 200f, yPx = BENCH_SURFACE_Y, dropPeakYPx = BENCH_SURFACE_Y, resistanceSettingOhm = 12.0)
                val voltmeter = LabBenchObject(specId = "phys_voltmeter", xPx = 200f, yPx = BENCH_SURFACE_Y - 92f, dropPeakYPx = BENCH_SURFACE_Y - 92f)
                objs += listOf(battery, key, ammeter, rheostat, bulb, voltmeter)
                conns += LabConnectionEdge(fromObjectId = battery.id, toObjectId = key.id, fromPort = ConnectionPortType.ELECTRICAL_POS, toPort = ConnectionPortType.ELECTRICAL_NEG, relationLabel = "Wire: Battery -> Key")
                conns += LabConnectionEdge(fromObjectId = key.id, toObjectId = ammeter.id, fromPort = ConnectionPortType.ELECTRICAL_POS, toPort = ConnectionPortType.ELECTRICAL_NEG, relationLabel = "Wire: Key -> Ammeter")
                conns += LabConnectionEdge(fromObjectId = ammeter.id, toObjectId = rheostat.id, fromPort = ConnectionPortType.ELECTRICAL_POS, toPort = ConnectionPortType.ELECTRICAL_NEG, relationLabel = "Wire: Ammeter -> Rheostat")
                conns += LabConnectionEdge(fromObjectId = rheostat.id, toObjectId = bulb.id, fromPort = ConnectionPortType.ELECTRICAL_POS, toPort = ConnectionPortType.ELECTRICAL_NEG, relationLabel = "Wire: Rheostat -> Lamp")
                conns += LabConnectionEdge(fromObjectId = bulb.id, toObjectId = voltmeter.id, fromPort = ConnectionPortType.ELECTRICAL_POS, toPort = ConnectionPortType.ELECTRICAL_NEG, relationLabel = "Voltmeter across Lamp")
                banner = "Circuit Loop live! Adjust Battery Voltage, Rheostat or Switch."
            }

            "preset_optics" -> {
                val bench = LabBenchObject(specId = "phys_optical_bench", xPx = 0f, yPx = BENCH_SURFACE_Y, dropPeakYPx = BENCH_SURFACE_Y)
                val rayBox = LabBenchObject(specId = "phys_ray_box", xPx = -175f, yPx = BENCH_SURFACE_Y - 26f, dropPeakYPx = BENCH_SURFACE_Y - 26f, burnerOn = true)
                val lens = LabBenchObject(specId = "phys_convex_lens", xPx = -10f, yPx = BENCH_SURFACE_Y - 26f, dropPeakYPx = BENCH_SURFACE_Y - 26f, focalLengthCm = 15.0)
                val prism = LabBenchObject(specId = "phys_glass_prism", xPx = 155f, yPx = BENCH_SURFACE_Y - 26f, dropPeakYPx = BENCH_SURFACE_Y - 26f)
                objs += listOf(bench, rayBox, lens, prism)
                conns += LabConnectionEdge(fromObjectId = bench.id, toObjectId = rayBox.id, fromPort = ConnectionPortType.OPTIC_AXIS, toPort = ConnectionPortType.OPTIC_AXIS, relationLabel = "Ray Box mounted")
                conns += LabConnectionEdge(fromObjectId = bench.id, toObjectId = lens.id, fromPort = ConnectionPortType.OPTIC_AXIS, toPort = ConnectionPortType.OPTIC_AXIS, relationLabel = "Convex Lens mounted")
                conns += LabConnectionEdge(fromObjectId = bench.id, toObjectId = prism.id, fromPort = ConnectionPortType.OPTIC_AXIS, toPort = ConnectionPortType.OPTIC_AXIS, relationLabel = "Prism on Axis")
                banner = "Optical Bench aligned! Slide Convex Lens or Prism along the beam."
            }
        }

        state = LabSimulationState(
            objects = objs.map { it.copy(dropPeakYPx = it.yPx) },
            connections = conns,
            selectedObjectId = objs.firstOrNull()?.id,
            temperatureScale = state.temperatureScale,
            pressureUnit = state.pressureUnit,
            statusBanner = banner
        )
        recomputePhysicsNetworks()
    }

    // ==================== DRAG, DROP, COLLISION & SNAP CONNECTIONS ====================

    fun startDrag(objectId: String) {
        val updated = state.objects.map { obj ->
            if (obj.id == objectId) {
                obj.copy(isHeld = true, vxPx = 0f, vyPx = 0f, dropPeakYPx = obj.yPx)
            } else obj
        }
        state = state.copy(
            objects = updated,
            selectedObjectId = objectId,
            draggingObjectId = objectId
        )
    }

    fun moveObjectBy(objectId: String, dxPx: Float, dyPx: Float) {
        val currentList = state.objects.toMutableList()
        val idx = currentList.indexOfFirst { it.id == objectId }
        if (idx < 0) return

        val prev = currentList[idx]
        val newX = prev.xPx + dxPx
        val newY = (prev.yPx + dyPx).coerceAtMost(BENCH_SURFACE_Y)
        val peakY = min(prev.dropPeakYPx, newY)

        // Excite liquid sloshing wave inside dragged vessel!
        val nextVel = prev.waveVel.copyOf()
        if (!prev.isBroken && prev.liquidVolumeMl > 1f && abs(dxPx) > 0.3f) {
            val impulse = (dxPx * 0.045f).coerceIn(-2.8f, 2.8f)
            for (i in nextVel.indices) {
                val centerBias = (i - 11.5f) / 11.5f
                nextVel[i] = (nextVel[i] - impulse * centerBias).coerceIn(-6f, 6f)
            }
        }

        currentList[idx] = prev.copy(
            xPx = newX,
            yPx = newY,
            vxPx = dxPx * 22f,
            vyPx = dyPx * 22f,
            isHeld = true,
            dropPeakYPx = peakY,
            waveVel = nextVel
        )

        // Move attached DIP probes or top attachments cleanly OR stir liquid if thermometer/glass rod inside same vessel!
        val movedObj = currentList[idx]
        if (movedObj.spec?.role == EquipmentRole.STIRRER || movedObj.spec?.role == EquipmentRole.THERMOMETER) {
            val edge = state.connections.firstOrNull {
                (it.fromObjectId == movedObj.id || it.toObjectId == movedObj.id) &&
                    (it.fromPort == ConnectionPortType.DIP_PROBE || it.toPort == ConnectionPortType.DIP_PROBE)
            }
            if (edge != null) {
                val vesselId = if (edge.fromObjectId == movedObj.id) edge.toObjectId else edge.fromObjectId
                val vIdx = currentList.indexOfFirst { it.id == vesselId }
                if (vIdx >= 0 && !currentList[vIdx].isBroken && currentList[vIdx].liquidVolumeMl > 1f) {
                    val v = currentList[vIdx]
                    val vVel = v.waveVel.copyOf()
                    val stirPulse = (hypot(dxPx, dyPx) * 0.14f).coerceIn(0f, 3.6f)
                    val hitNode = ((movedObj.xPx - v.xPx + 24f) / 48f * 23f).roundToInt().coerceIn(2, 21)
                    vVel[hitNode] += stirPulse
                    vVel[hitNode - 1] += stirPulse * 0.6f
                    vVel[hitNode + 1] += stirPulse * 0.6f
                    currentList[vIdx] = v.copy(waveVel = vVel)
                    if (stirPulse > 0.45f) {
                        acousticEngine?.play(LabSoundEffect.LIQUID_STIR, intensity = (stirPulse / 3.5f).coerceIn(0.25f, 0.8f))
                    }
                }
            }
        }

        // Rigid-body collision nudge & glassware impact check against nearby non-connected bench objects
        val connectedSet = state.connections.filter {
            it.fromObjectId == objectId || it.toObjectId == objectId
        }.flatMapTo(HashSet()) { listOf(it.fromObjectId, it.toObjectId) }

        val collisionSpeed = hypot(movedObj.vxPx, movedObj.vyPx)
        var brokenImpactList: Pair<Int, BreakageCause>? = null
        for (j in currentList.indices) {
            if (j == idx) continue
            val other = currentList[j]
            if (other.id in connectedSet) continue
            val dx = other.xPx - movedObj.xPx
            val dy = other.yPx - movedObj.yPx
            val dist = hypot(dx, dy)
            if (dist < 44f && dist > 0.01f) {
                val push = (44f - dist) * 0.4f
                val nx = dx / dist
                currentList[j] = other.copy(xPx = other.xPx + nx * push)
                if (collisionSpeed > 420f) {
                    if (movedObj.spec?.material?.isGlassware == true && !movedObj.isBroken) {
                        brokenImpactList = idx to BreakageCause.MECHANICAL_IMPACT
                    } else if (other.spec?.material?.isGlassware == true && !other.isBroken) {
                        brokenImpactList = j to BreakageCause.MECHANICAL_IMPACT
                    } else {
                        acousticEngine?.play(LabSoundEffect.METAL_CLANG, intensity = 0.55f)
                    }
                } else {
                    val sound = if (movedObj.spec?.material?.isGlassware == true || other.spec?.material?.isGlassware == true) {
                        LabSoundEffect.GLASS_CLINK
                    } else {
                        LabSoundEffect.METAL_CLANG
                    }
                    acousticEngine?.play(sound, intensity = (collisionSpeed / 400f).coerceIn(0.2f, 0.7f))
                }
            }
        }

        // Look for nearby valid connection snap suggestion
        val candidate = findBestSnapCandidate(movedObj, currentList)
        state = state.copy(
            objects = currentList,
            snapSuggestion = candidate
        )

        if (brokenImpactList != null) {
            shatterGlassObject(currentList[brokenImpactList.first].id, brokenImpactList.second)
        }
    }

    fun endDrag(objectId: String, releaseVelocityYPx: Float = 0f) {
        val current = state.objects.firstOrNull { it.id == objectId } ?: return
        val candidate = state.snapSuggestion?.takeIf { it.sourceId == objectId }
        if (candidate != null) {
            connectObjects(candidate.sourceId, candidate.targetId, autoAlign = true)
            val afterConnect = state.objects.map {
                if (it.id == objectId) it.copy(isHeld = false, vxPx = 0f, vyPx = 0f) else it
            }
            state = state.copy(objects = afterConnect, draggingObjectId = null, snapSuggestion = null)
            return
        }

        // Check fall height from above bench when released!
        val dropDistance = (BENCH_SURFACE_Y - current.yPx).coerceAtLeast(0f)
        val released = state.objects.map { obj ->
            if (obj.id == objectId) {
                obj.copy(
                    isHeld = false,
                    vyPx = max(obj.vyPx, releaseVelocityYPx),
                    dropPeakYPx = min(obj.dropPeakYPx, obj.yPx)
                )
            } else obj
        }
        state = state.copy(
            objects = released,
            draggingObjectId = null,
            snapSuggestion = null
        )

        // Immediate hard slam if released high above bench with downward flick
        if (dropDistance > 16f && releaseVelocityYPx > HARD_DROP_BREAK_SPEED_PX && current.spec?.material?.isGlassware == true) {
            shatterGlassObject(objectId, BreakageCause.MECHANICAL_IMPACT)
        }
        recomputePhysicsNetworks()
    }

    fun findBestSnapCandidate(movingObj: LabBenchObject, allObjs: List<LabBenchObject> = state.objects): SnapSuggestion? {
        if (movingObj.isBroken) return null
        var best: SnapSuggestion? = null
        var bestDist = SNAP_DISTANCE_PX

        for (other in allObjs) {
            if (other.id == movingObj.id || other.isBroken) continue
            val alreadyLinked = state.connections.any {
                (it.fromObjectId == movingObj.id && it.toObjectId == other.id) ||
                    (it.fromObjectId == other.id && it.toObjectId == movingObj.id)
            }
            if (alreadyLinked) continue
            val match = findCompatiblePortPair(movingObj, other) ?: continue
            val dist = hypot(movingObj.xPx - other.xPx, movingObj.yPx - other.yPx)
            if (dist < bestDist) {
                bestDist = dist
                best = SnapSuggestion(
                    sourceId = movingObj.id,
                    targetId = other.id,
                    fromPort = match.first,
                    toPort = match.second,
                    relationLabel = match.third,
                    distancePx = dist
                )
            }
        }
        return best
    }

    fun findCompatiblePortPair(
        a: LabBenchObject,
        b: LabBenchObject
    ): Triple<ConnectionPortType, ConnectionPortType, String>? {
        val specA = a.spec ?: return null
        val specB = b.spec ?: return null

        // Heat source + vessel / tripod
        if (specA.role == EquipmentRole.HEAT_SOURCE && specB.role == EquipmentRole.VESSEL) {
            return Triple(ConnectionPortType.BOTTOM_HEAT, ConnectionPortType.BOTTOM_HEAT, "${specA.name} heating ${specB.name}")
        }
        if (specB.role == EquipmentRole.HEAT_SOURCE && specA.role == EquipmentRole.VESSEL) {
            return Triple(ConnectionPortType.BOTTOM_HEAT, ConnectionPortType.BOTTOM_HEAT, "${specB.name} heating ${specA.name}")
        }
        // Thermometer / pH Meter / Glass Rod / Hydrometer + Vessel
        if (specA.role in setOf(EquipmentRole.THERMOMETER, EquipmentRole.STIRRER, EquipmentRole.SENSOR_METER) &&
            specB.role == EquipmentRole.VESSEL &&
            ConnectionPortType.DIP_PROBE in specA.connectionPorts
        ) {
            return Triple(ConnectionPortType.DIP_PROBE, ConnectionPortType.TOP_MOUTH, "${specA.name} inside ${specB.name}")
        }
        if (specB.role in setOf(EquipmentRole.THERMOMETER, EquipmentRole.STIRRER, EquipmentRole.SENSOR_METER) &&
            specA.role == EquipmentRole.VESSEL &&
            ConnectionPortType.DIP_PROBE in specB.connectionPorts
        ) {
            return Triple(ConnectionPortType.TOP_MOUTH, ConnectionPortType.DIP_PROBE, "${specB.name} inside ${specA.name}")
        }
        // Burette / Pipette / Dropper / Funnel + Vessel
        if (specA.role in setOf(EquipmentRole.DISPENSER, EquipmentRole.FUNNEL) && specB.role == EquipmentRole.VESSEL) {
            return Triple(ConnectionPortType.DELIVERY_LINE, ConnectionPortType.TOP_MOUTH, "${specA.name} -> ${specB.name}")
        }
        if (specB.role in setOf(EquipmentRole.DISPENSER, EquipmentRole.FUNNEL) && specA.role == EquipmentRole.VESSEL) {
            return Triple(ConnectionPortType.TOP_MOUTH, ConnectionPortType.DELIVERY_LINE, "${specB.name} -> ${specA.name}")
        }
        // Condenser / Delivery Tube + Vessel
        if (specA.role == EquipmentRole.CONDENSER_TUBE && specB.role == EquipmentRole.VESSEL) {
            return Triple(ConnectionPortType.DELIVERY_LINE, ConnectionPortType.DELIVERY_LINE, "${specA.name} <-> ${specB.name}")
        }
        if (specB.role == EquipmentRole.CONDENSER_TUBE && specA.role == EquipmentRole.VESSEL) {
            return Triple(ConnectionPortType.DELIVERY_LINE, ConnectionPortType.DELIVERY_LINE, "${specA.name} <-> ${specB.name}")
        }
        // Retort Stand / Holder / Clamp + Burette / Vessel / Condenser / Clamp
        if (specA.role == EquipmentRole.SUPPORT_STAND && (specB.role == EquipmentRole.VESSEL || specB.role == EquipmentRole.DISPENSER || specB.role == EquipmentRole.CONDENSER_TUBE || specB.role == EquipmentRole.SUPPORT_STAND)) {
            return Triple(ConnectionPortType.SIDE_CLAMP, ConnectionPortType.SIDE_CLAMP, "${specA.name} holding ${specB.name}")
        }
        if (specB.role == EquipmentRole.SUPPORT_STAND && (specA.role == EquipmentRole.VESSEL || specA.role == EquipmentRole.DISPENSER || specA.role == EquipmentRole.CONDENSER_TUBE)) {
            return Triple(ConnectionPortType.SIDE_CLAMP, ConnectionPortType.SIDE_CLAMP, "${specB.name} holding ${specA.name}")
        }
        // Electrical circuit elements
        val elecRoles = setOf(EquipmentRole.ELECTRICAL_SOURCE, EquipmentRole.ELECTRICAL_LOAD, EquipmentRole.ELECTRICAL_METER, EquipmentRole.ELECTRICAL_WIRE)
        if (specA.role in elecRoles && specB.role in elecRoles) {
            return Triple(ConnectionPortType.ELECTRICAL_POS, ConnectionPortType.ELECTRICAL_NEG, "Wire: ${specA.name} <-> ${specB.name}")
        }
        // Optical bench + Optical elements & Ray Box
        val opticRoles = setOf(EquipmentRole.OPTICAL_BENCH, EquipmentRole.OPTICAL_ELEMENT, EquipmentRole.OPTICAL_SOURCE)
        if (specA.role in opticRoles && specB.role in opticRoles) {
            return Triple(ConnectionPortType.OPTIC_AXIS, ConnectionPortType.OPTIC_AXIS, "Optical axis: ${specA.name} <-> ${specB.name}")
        }
        // Mechanics rig hooks
        if (specA.role == EquipmentRole.MECHANICS_RIG && specB.role == EquipmentRole.MECHANICS_RIG) {
            return Triple(ConnectionPortType.HOOK_LOAD, ConnectionPortType.HOOK_LOAD, "${specA.name} <-> ${specB.name}")
        }
        return null
    }

    fun connectObjects(objectIdA: String, objectIdB: String, autoAlign: Boolean = true): Boolean {
        if (objectIdA == objectIdB) return false
        val a = state.objects.firstOrNull { it.id == objectIdA } ?: return false
        val b = state.objects.firstOrNull { it.id == objectIdB } ?: return false
        if (a.isBroken || b.isBroken) return false
        val existing = state.connections.any {
            (it.fromObjectId == objectIdA && it.toObjectId == objectIdB) ||
                (it.fromObjectId == objectIdB && it.toObjectId == objectIdA)
        }
        if (existing) return true

        val pair = findCompatiblePortPair(a, b) ?: return false
        val edge = LabConnectionEdge(
            fromObjectId = a.id,
            toObjectId = b.id,
            fromPort = pair.first,
            toPort = pair.second,
            relationLabel = pair.third
        )

        var updatedObjects = state.objects
        if (autoAlign) {
            val (alignedX, alignedY) = computeSnappedPosition(a, b, pair.first, pair.second)
            updatedObjects = updatedObjects.map { obj ->
                if (obj.id == a.id) {
                    val imm = if (pair.first == ConnectionPortType.DIP_PROBE) 0.65f else obj.immersionDepthRatio
                    obj.copy(xPx = alignedX, yPx = alignedY, isHeld = false, vxPx = 0f, vyPx = 0f, immersionDepthRatio = imm)
                } else if (obj.id == b.id && pair.second == ConnectionPortType.TOP_MOUTH && !obj.isBroken && obj.liquidVolumeMl > 1f) {
                    // Excite liquid surface splash wave when thermometer/rod dips into liquid!
                    val waveV = obj.waveVel.copyOf()
                    waveV[11] += 2.2f
                    waveV[12] += 2.2f
                    waveV[10] -= 1.1f
                    waveV[13] -= 1.1f
                    obj.copy(waveVel = waveV)
                } else obj
            }
        }

        state = state.copy(
            objects = updatedObjects,
            connections = state.connections + edge,
            statusBanner = "Connected: ${pair.third}"
        )
        acousticEngine?.play(LabSoundEffect.SNAP_CLICK, intensity = 0.82f)
        if (pair.first == ConnectionPortType.DIP_PROBE || pair.second == ConnectionPortType.DIP_PROBE) {
            acousticEngine?.play(LabSoundEffect.WATER_SPLASH, intensity = 0.45f)
        }
        recomputePhysicsNetworks()
        return true
    }

    fun disconnectEdge(edgeId: String) {
        val removed = state.connections.firstOrNull { it.id == edgeId }
        state = state.copy(
            connections = state.connections.filterNot { it.id == edgeId },
            statusBanner = if (removed != null) "Disconnected: ${removed.relationLabel}" else state.statusBanner
        )
        acousticEngine?.play(LabSoundEffect.SWITCH_CLICK, intensity = 0.6f)
        recomputePhysicsNetworks()
    }

    fun disconnectAllForObject(objectId: String) {
        state = state.copy(
            connections = state.connections.filterNot { it.fromObjectId == objectId || it.toObjectId == objectId },
            statusBanner = "Disconnected equipment links."
        )
        acousticEngine?.play(LabSoundEffect.SWITCH_CLICK, intensity = 0.6f)
        recomputePhysicsNetworks()
    }

    private fun computeSnappedPosition(
        moving: LabBenchObject,
        anchor: LabBenchObject,
        movingPort: ConnectionPortType,
        anchorPort: ConnectionPortType
    ): Pair<Float, Float> {
        return when {
            movingPort == ConnectionPortType.DIP_PROBE && anchorPort == ConnectionPortType.TOP_MOUTH ->
                anchor.xPx + 8f to (anchor.yPx - 44f)
            movingPort == ConnectionPortType.DELIVERY_LINE && anchorPort == ConnectionPortType.TOP_MOUTH ->
                anchor.xPx to (anchor.yPx - 108f)
            movingPort == ConnectionPortType.BOTTOM_HEAT && anchorPort == ConnectionPortType.BOTTOM_HEAT -> {
                if (moving.spec?.role == EquipmentRole.VESSEL) {
                    anchor.xPx to (anchor.yPx - 76f)
                } else {
                    anchor.xPx to BENCH_SURFACE_Y
                }
            }
            movingPort == ConnectionPortType.OPTIC_AXIS ->
                moving.xPx to anchor.yPx
            else -> moving.xPx to moving.yPx
        }
    }

    // ==================== CONTROLS: BURNER, POURING, STIRRING, CIRCUIT ====================

    fun toggleBurner(objectId: String, flameLevelOverride: Float? = null) {
        val current = state.objects.firstOrNull { it.id == objectId } ?: return
        val nextOn = flameLevelOverride?.let { it > 0.02f } ?: !current.burnerOn
        val nextFlame = if (!nextOn) 0f else (flameLevelOverride ?: if (current.flameLevel < 0.1f) 0.65f else current.flameLevel).coerceIn(0.1f, 1f)
        state = state.copy(
            objects = state.objects.map {
                if (it.id == objectId) it.copy(burnerOn = nextOn, flameLevel = nextFlame) else it
            },
            statusBanner = "${current.label} ${if (nextOn) "ignited (${(nextFlame * 100).roundToInt()}%)" else "turned OFF"}."
        )
        if (nextOn && !current.burnerOn) {
            acousticEngine?.play(LabSoundEffect.BURNER_IGNITE, intensity = 0.85f)
        } else {
            acousticEngine?.play(LabSoundEffect.SWITCH_CLICK, intensity = 0.65f)
        }
    }

    fun coolVessel(vesselId: String, deltaC: Double = 15.0) {
        val target = state.objects.firstOrNull { it.id == vesselId } ?: return
        if (target.isBroken) return
        val nextTemp = (target.tempC - abs(deltaC)).coerceAtLeast(4.0)
        state = state.copy(
            objects = state.objects.map {
                if (it.id == vesselId) it.copy(tempC = nextTemp, vesselWallTempC = (it.vesselWallTempC - abs(deltaC) * 0.7).coerceAtLeast(4.0)) else it
            },
            statusBanner = "Ice bath applied to ${target.label}: ${formatTemperature(nextTemp)}."
        )
        acousticEngine?.play(LabSoundEffect.WATER_SPLASH, intensity = 0.45f)
    }

    fun quickConnectNearest(objectId: String): Boolean {
        val src = state.objects.firstOrNull { it.id == objectId } ?: return false
        val candidates = state.objects
            .filter { it.id != objectId && !it.isBroken }
            .filter { other ->
                state.connections.none {
                    (it.fromObjectId == objectId && it.toObjectId == other.id) ||
                        (it.fromObjectId == other.id && it.toObjectId == objectId)
                }
            }
            .mapNotNull { other ->
                findCompatiblePortPair(src, other)?.let { pair ->
                    other to hypot(src.xPx - other.xPx, src.yPx - other.yPx)
                }
            }
            .sortedBy { it.second }
        val nearest = candidates.firstOrNull()?.first ?: return false
        return connectObjects(src.id, nearest.id, autoAlign = true)
    }

    fun stirVessel(vesselId: String, strength: Float = 1.0f) {
        val target = state.objects.firstOrNull { it.id == vesselId } ?: return
        if (target.isBroken || target.liquidVolumeMl < 1f) return
        val nextVel = target.waveVel.copyOf()
        for (i in nextVel.indices) {
            val phase = sin(i * 0.45f)
            nextVel[i] = (nextVel[i] + phase * 3.4f * strength).coerceIn(-6f, 6f)
        }
        state = state.copy(
            objects = state.objects.map {
                if (it.id == vesselId) it.copy(waveVel = nextVel) else it
            },
            statusBanner = "Stirred ${target.label} (${target.liquidVolumeMl.roundToInt()} mL)."
        )
        acousticEngine?.play(LabSoundEffect.LIQUID_STIR, intensity = 0.72f)
    }

    fun toggleSwitch(objectId: String) {
        state = state.copy(
            objects = state.objects.map {
                if (it.id == objectId) it.copy(switchClosed = !it.switchClosed) else it
            }
        )
        acousticEngine?.play(LabSoundEffect.SWITCH_CLICK, intensity = 0.8f)
        recomputePhysicsNetworks()
    }

    fun updateElectricalParams(objectId: String, voltageV: Double? = null, resistanceOhm: Double? = null) {
        state = state.copy(
            objects = state.objects.map {
                if (it.id == objectId) {
                    it.copy(
                        voltageSettingV = (voltageV ?: it.voltageSettingV).coerceIn(0.0, 48.0),
                        resistanceSettingOhm = (resistanceOhm ?: it.resistanceSettingOhm).coerceIn(1.0, 2000.0)
                    )
                } else it
            }
        )
        recomputePhysicsNetworks()
    }

    fun toggleStopperSeal(vesselId: String) {
        state = state.copy(
            objects = state.objects.map {
                if (it.id == vesselId) {
                    it.copy(isSealedWithStopper = !it.isSealedWithStopper)
                } else it
            }
        )
        acousticEngine?.play(LabSoundEffect.SNAP_CLICK, intensity = 0.7f)
    }

    fun strikeTuningFork(objectId: String, freqHz: Double = 440.0) {
        acousticEngine?.playTuningForkTone(freqHz)
        state = state.copy(
            objects = state.objects.map {
                if (it.id == objectId) it.copy(readingDisplay = "${freqHz.roundToInt()} Hz") else it
            },
            statusBanner = "Resonance tuning fork vibrating at ${freqHz.roundToInt()} Hz."
        )
    }

    fun pourLiquid(sourceId: String, targetId: String, amountMl: Float = 20f): Boolean {
        val src = state.objects.firstOrNull { it.id == sourceId } ?: return false
        val dst = state.objects.firstOrNull { it.id == targetId } ?: return false
        if (src.isBroken) return false
        if (src.liquidVolumeMl <= 0.2f) return false

        val actualTransfer = min(amountMl, src.liquidVolumeMl)
        val fraction = actualTransfer / src.liquidVolumeMl

        // If target glassware IS BROKEN -> liquid leaks immediately onto bench puddle!
        if (dst.isBroken) {
            val puddle = LiquidPuddle(
                id = UUID.randomUUID().toString(),
                x = dst.xPx,
                y = BENCH_SURFACE_Y,
                widthPx = (48f + actualTransfer * 0.45f).coerceIn(48f, 140f),
                volumeMl = actualTransfer,
                colorHex = src.solutionColorHex
            )
            state = state.copy(
                objects = state.objects.map {
                    if (it.id == sourceId) it.copy(liquidVolumeMl = (it.liquidVolumeMl - actualTransfer).coerceAtLeast(0f)) else it
                },
                liquidPuddles = (state.liquidPuddles + puddle).takeLast(12),
                statusBanner = "Broken ${dst.label} cannot hold liquid! Spilled ${actualTransfer.roundToInt()} mL onto bench."
            )
            acousticEngine?.play(LabSoundEffect.WATER_SPLASH, intensity = 0.85f)
            return false
        }

        val cap = dst.spec?.capacityMl?.takeIf { it > 0f } ?: 250f
        val acceptedMl = min(actualTransfer, (cap - dst.liquidVolumeMl).coerceAtLeast(0f))
        if (acceptedMl <= 0.1f) {
            state = state.copy(statusBanner = "${dst.label} is full (${cap.roundToInt()} mL)!")
            return false
        }

        // Check thermal shock! (e.g. cold water poured into hot glassware!)
        val deltaT = abs(dst.vesselWallTempC - src.tempC).toFloat()
        val maxThermalShock = dst.spec?.material?.thermalShockDeltaK ?: 165f
        if (dst.spec?.material?.isGlassware == true && deltaT > maxThermalShock) {
            shatterGlassObject(dst.id, BreakageCause.THERMAL_SHOCK)
            return false
        }

        val mergedTempC = if (dst.liquidVolumeMl + acceptedMl > 0.01f) {
            (dst.tempC * dst.liquidVolumeMl + src.tempC * acceptedMl) / (dst.liquidVolumeMl + acceptedMl)
        } else src.tempC

        val transferredLots = src.chemicalLots.map {
            it.copy(massGrams = it.massGrams * fraction, moles = it.moles * fraction)
        }
        val remainingSrcLots = src.chemicalLots.mapNotNull {
            val remM = it.massGrams * (1.0 - fraction)
            val remMol = it.moles * (1.0 - fraction)
            if (remM > 1e-4) it.copy(massGrams = remM, moles = remMol) else null
        }

        val blendedColor = blendColors(dst.solutionColorHex, src.solutionColorHex, dst.liquidVolumeMl, acceptedMl)
        val dstVel = dst.waveVel.copyOf().also { arr ->
            arr[11] += 2.6f
            arr[12] += 2.6f
            arr[9] -= 1.2f
            arr[14] -= 1.2f
        }

        val updated = state.objects.map { obj ->
            when (obj.id) {
                sourceId -> obj.copy(
                    liquidVolumeMl = (obj.liquidVolumeMl - acceptedMl).coerceAtLeast(0f),
                    chemicalLots = remainingSrcLots
                )
                targetId -> {
                    val combinedLots = mergeLots(obj.chemicalLots, transferredLots)
                    obj.copy(
                        liquidVolumeMl = obj.liquidVolumeMl + acceptedMl,
                        tempC = mergedTempC,
                        vesselWallTempC = mergedTempC,
                        chemicalLots = combinedLots,
                        solutionColorHex = blendedColor,
                        waveVel = dstVel
                    )
                }
                else -> obj
            }
        }
        state = state.copy(
            objects = updated,
            statusBanner = "Transferred ${String.format(Locale.US, "%.1f", acceptedMl)} mL from ${src.label} to ${dst.label}."
        )
        acousticEngine?.play(LabSoundEffect.LIQUID_POUR, intensity = 0.78f)
        evaluateVesselChemistry(targetId)
        return true
    }

    // ==================== ELEMENTS, REAGENTS & STOICHIOMETRY ENGINE ====================

    fun addElementToVessel(elementZ: Int, targetVesselId: String, grams: Double = 2.0): Boolean {
        val el = PeriodicTableCatalog.findByAtomicNumber(elementZ) ?: return false
        val vessel = state.objects.firstOrNull { it.id == targetVesselId }
            ?: state.objects.firstOrNull { !it.isBroken && it.spec?.role == EquipmentRole.VESSEL }
            ?: return false

        if (vessel.isBroken) {
            state = state.copy(statusBanner = "Cannot add ${el.symbol} into broken ${vessel.label}!")
            return false
        }

        val moles = grams / el.atomicMassU.coerceAtLeast(1.0)
        val lot = ChemicalLot(
            formula = el.symbol,
            displayName = el.name,
            massGrams = grams,
            moles = moles,
            molarMass = el.atomicMassU,
            colorHex = el.appearanceColorArgb.toLong(),
            isLiquid = el.standardState == MatterState.LIQUID
        )

        // If added onto an active Bunsen burner or boiling vessel, apply authentic Flame Test emission color!
        val updatedObjs = state.objects.map { obj ->
            when {
                obj.id == vessel.id -> {
                    val merged = mergeLots(obj.chemicalLots, listOf(lot))
                    val waveV = obj.waveVel.copyOf().also {
                        it[11] += 1.6f
                        it[12] += 1.6f
                    }
                    obj.copy(
                        chemicalLots = merged,
                        waveVel = waveV,
                        flameElementSymbol = el.symbol,
                        flameColorHex = el.flameEmissionArgb?.toLong() ?: obj.flameColorHex
                    )
                }
                obj.spec?.role == EquipmentRole.HEAT_SOURCE && el.flameEmissionArgb != null -> {
                    obj.copy(flameElementSymbol = el.symbol, flameColorHex = el.flameEmissionArgb.toLong())
                }
                else -> obj
            }
        }
        state = state.copy(
            objects = updatedObjs,
            selectedObjectId = vessel.id,
            statusBanner = "Added ${String.format(Locale.US, "%.2f", grams)} g ${el.name} (${el.symbol}) to ${vessel.label}."
        )
        acousticEngine?.play(
            if (el.standardState == MatterState.LIQUID) LabSoundEffect.LIQUID_POUR else LabSoundEffect.WATER_SPLASH,
            intensity = 0.65f
        )
        evaluateVesselChemistry(vessel.id, recentElement = el)
        return true
    }

    fun addReagentToVessel(reagentFormula: String, targetVesselId: String): Boolean {
        val r = LabReagentStock.REAGENTS.firstOrNull { it.formula.equals(reagentFormula, ignoreCase = true) } ?: return false
        val vessel = state.objects.firstOrNull { it.id == targetVesselId }
            ?: state.objects.firstOrNull { !it.isBroken && it.spec?.role == EquipmentRole.VESSEL }
            ?: return false

        if (vessel.isBroken) {
            state = state.copy(statusBanner = "${vessel.label} is cracked/broken and leaks liquid.")
            return false
        }

        val lot = ChemicalLot(
            formula = r.formula,
            displayName = r.name,
            massGrams = r.defaultMassG,
            moles = r.defaultMassG / r.molarMass,
            molarMass = r.molarMass,
            colorHex = r.colorHex,
            isLiquid = r.isLiquid,
            isAcid = r.isAcid,
            isBase = r.isBase
        )

        val cap = vessel.spec?.capacityMl?.takeIf { it > 0f } ?: 250f
        val newVol = (vessel.liquidVolumeMl + r.defaultVolumeMl).coerceAtMost(cap)
        val blendedColor = if (r.isLiquid) {
            blendColors(vessel.solutionColorHex, r.colorHex, vessel.liquidVolumeMl, r.defaultVolumeMl)
        } else {
            vessel.solutionColorHex
        }

        val waveV = vessel.waveVel.copyOf().also {
            it[11] += 2.1f
            it[12] += 2.1f
        }

        state = state.copy(
            objects = state.objects.map {
                if (it.id == vessel.id) {
                    it.copy(
                        liquidVolumeMl = newVol,
                        chemicalLots = mergeLots(it.chemicalLots, listOf(lot)),
                        solutionColorHex = blendedColor,
                        waveVel = waveV
                    )
                } else it
            },
            selectedObjectId = vessel.id,
            statusBanner = "Added ${r.name} to ${vessel.label}."
        )
        acousticEngine?.play(
            if (r.isLiquid) LabSoundEffect.LIQUID_POUR else LabSoundEffect.GLASS_CLINK,
            intensity = 0.72f
        )
        evaluateVesselChemistry(vessel.id)
        return true
    }

    private fun evaluateVesselChemistry(vesselId: String, recentElement: PeriodicElement? = null) {
        val v = state.objects.firstOrNull { it.id == vesselId } ?: return
        val formulas = v.chemicalLots.map { it.formula.lowercase(Locale.US) }.toSet()

        var solColor = v.solutionColorHex
        var precipColor = v.precipitateColorHex
        var precipFrac = v.precipitateFraction
        var eq = v.lastReactionEquation
        var note = v.lastReactionNote
        var ph = v.phValue
        var dTemp = 0.0
        var gasGen = ""
        var pressureAdd = 0.0
        var warning: String? = null
        var classification = ScientificClassification.EXPERIMENTALLY_ESTABLISHED

        val hasWater = "h2o" in formulas || v.liquidVolumeMl > 5f

        when {
            // 1. Alkali Metals + Water (Violent exothermic H2 + NaOH/KOH + flame color!)
            ("na" in formulas || "k" in formulas || "li" in formulas) && hasWater -> {
                val metal = when {
                    "k" in formulas -> "K"
                    "na" in formulas -> "Na"
                    else -> "Li"
                }
                val mMoles = v.chemicalLots.first { it.formula.equals(metal, true) }.moles
                eq = "2 $metal(s) + 2 H2O(l) -> 2 ${metal}OH(aq) + H2(g)"
                note = "Exothermic alkali reaction! $metal skitters with $metal flame color & H2 effervescence."
                ph = 13.4
                dTemp = (mMoles * 184.0 / 0.42).coerceIn(12.0, 72.0)
                solColor = if ("phenolphthalein" in formulas) 0xCCEC4899 else 0x66E0F2FE
                gasGen = "H2(g)"
                pressureAdd = if (v.isSealedWithStopper) (mMoles * 0.5 * 22.4 / 0.25).coerceAtMost(3.4) else 0.08
                warning = "Vigorous exothermic H2 evolution — hydrogen ignites easily!"
            }

            // 2. Zinc / Magnesium / Iron + HCl or H2SO4
            (("zn" in formulas || "mg" in formulas || "fe" in formulas) && ("hcl" in formulas || "h2so4" in formulas)) -> {
                val metal = when {
                    "mg" in formulas -> "Mg"
                    "fe" in formulas -> "Fe"
                    else -> "Zn"
                }
                val acid = if ("h2so4" in formulas) "H2SO4" else "2 HCl"
                eq = "$metal(s) + $acid(aq) -> ${metal}Salt(aq) + H2(g)"
                note = "Metal-acid redox displacement releasing steady H2(g) bubbles."
                solColor = if (metal == "Fe") 0x884ADE80 else 0x5538BDF8
                ph = 2.4
                dTemp = 18.5
                gasGen = "H2(g)"
                pressureAdd = if (v.isSealedWithStopper) 2.6 else 0.05
                warning = "Hydrogen gas evolution; avoid open sparks near mouth."
            }

            // 3. Copper(II) Sulfate + NaOH -> Azure Blue Cu(OH)2 precipitate!
            "cuso4" in formulas && "naoh" in formulas -> {
                eq = "CuSO4(aq) + 2 NaOH(aq) -> Cu(OH)2(s) + Na2SO4(aq)"
                note = "Bright azure-blue gelatinous Copper(II) Hydroxide precipitate formed."
                solColor = 0xAA0EA5E9
                precipColor = 0xFF0284C7
                precipFrac = 0.22f
                ph = 9.5
            }

            // 4. Copper(II) Sulfate + Iron / Zinc -> Redox displacement (Blue -> Pale Green + Reddish Cu!)
            "cuso4" in formulas && ("fe" in formulas || "zn" in formulas) -> {
                val m = if ("fe" in formulas) "Fe" else "Zn"
                eq = "$m(s) + CuSO4(aq) -> ${m}SO4(aq) + Cu(s)"
                note = "Blue Cu2+ solution fades as metallic Cu deposits onto $m!"
                solColor = if (m == "Fe") 0x9986EFAC else 0x44BAE6FD
                precipColor = 0xFFB45309
                precipFrac = 0.16f
                dTemp = 14.0
            }

            // 5. Lead Nitrate + KI -> Golden Yellow PbI2("Golden Rain") precipitate!
            "pb(no3)2" in formulas && "ki" in formulas -> {
                eq = "Pb(NO3)2(aq) + 2 KI(aq) -> PbI2(s) + 2 KNO3(aq)"
                note = "Brilliant golden-yellow PbI2 crystal precipitate formed immediately."
                solColor = 0x77FDE047
                precipColor = 0xFFFACC15
                precipFrac = 0.25f
            }

            // 6. AgNO3 + NaCl or HCl -> Curdy White AgCl precipitate
            "agno3" in formulas && ("nacl" in formulas || "hcl" in formulas) -> {
                eq = "AgNO3(aq) + Cl-(aq) -> AgCl(s) + NO3-(aq)"
                note = "Dense curdy white Silver Chloride precipitate formed."
                solColor = 0x66F8FAFC
                precipColor = 0xFFF8FAFC
                precipFrac = 0.24f
            }

            // 7. FeCl3 + NaOH -> Rust-Brown Fe(OH)3 precipitate
            "fecl3" in formulas && "naoh" in formulas -> {
                eq = "FeCl3(aq) + 3 NaOH(aq) -> Fe(OH)3(s) + 3 NaCl(aq)"
                note = "Reddish-brown ferric hydroxide precipitate suspended in solution."
                solColor = 0x99FDBA74
                precipColor = 0xFF9A3412
                precipFrac = 0.24f
            }

            // 8. BaCl2 + Na2SO4 or H2SO4 -> Heavy White BaSO4 precipitate
            "bacl2" in formulas && ("na2so4" in formulas || "h2so4" in formulas) -> {
                eq = "BaCl2(aq) + SO4^2-(aq) -> BaSO4(s) + 2 Cl-(aq)"
                note = "Insoluble milky-white Barium Sulfate precipitate settled at bottom."
                solColor = 0x77F1F5F9
                precipColor = 0xFFFFFFFF
                precipFrac = 0.22f
            }

            // 9. CaCO3 + HCl / H2SO4 -> CO2 effervescence
            "caco3" in formulas && ("hcl" in formulas || "h2so4" in formulas) -> {
                eq = "CaCO3(s) + 2 HCl(aq) -> CaCl2(aq) + H2O(l) + CO2(g)"
                note = "Rapid CO2 gas fizzing as carbonate dissolves."
                gasGen = "CO2(g)"
                pressureAdd = if (v.isSealedWithStopper) 2.5 else 0.04
                ph = 5.6
            }

            // 10. Acid-Base Neutralization (HCl/H2SO4 + NaOH) with Phenolphthalein indicator shift
            (("hcl" in formulas || "h2so4" in formulas) && "naoh" in formulas) -> {
                val acidMoles = v.chemicalLots.filter { it.isAcid }.sumOf { it.moles }
                val baseMoles = v.chemicalLots.filter { it.isBase }.sumOf { it.moles }
                val diff = acidMoles - baseMoles
                val volL = (v.liquidVolumeMl / 1000.0).coerceAtLeast(0.05)
                ph = when {
                    diff > 1e-4 -> (-log10((diff / volL).coerceIn(1e-6, 5.0))).coerceIn(0.3, 6.8)
                    diff < -1e-4 -> (14.0 + log10((-diff / volL).coerceIn(1e-6, 5.0))).coerceIn(7.2, 13.8)
                    else -> 7.0
                }
                val hasInd = "phenolphthalein" in formulas
                solColor = when {
                    ph > 8.2 -> if (hasInd) 0xCCE879F9 else 0x55BAE6FD
                    ph in 6.8..8.2 -> if (hasInd) 0x77F9A8D4 else 0x5538BDF8
                    else -> 0x44E0F2FE
                }
                eq = "HCl(aq) + NaOH(aq) -> NaCl(aq) + H2O(l)"
                note = String.format(Locale.US, "Titration neutralization: pH = %.2f", ph)
                dTemp = (min(acidMoles, baseMoles) * 57.3 / 0.22).coerceIn(0.5, 18.0)
            }

            // 11. Endothermic NH4NO3 dissolution
            "nh4no3" in formulas && hasWater -> {
                eq = "NH4NO3(s) + H2O(l) -> NH4+(aq) + NO3-(aq)"
                note = "Endothermic dissolution absorbs heat and chills solution!"
                dTemp = -14.0
                solColor = 0x5560A5FA
            }

            // 12. Noble gas or unreactive synthetic superheavy element notice
            recentElement != null && recentElement.category.name == "NOBLE_GAS" -> {
                eq = "${recentElement.symbol}(g) — Chemically Inert"
                note = "Closed valence octet: ${recentElement.name} resists ambient chemical reaction."
                classification = ScientificClassification.EXPERIMENTALLY_ESTABLISHED
            }

            recentElement != null && recentElement.isSyntheticOrUnstable -> {
                eq = "${recentElement.symbol} (Synthetic / Short Half-Life)"
                note = "Predicted physical appearance; bulk wet-bench chemistry is theoretical."
                classification = ScientificClassification.EDUCATIONAL_APPROXIMATION
                warning = "Short-lived synthetic element: chemical behavior shown via periodic trend approximation."
            }

            // Pure acid / pure base pH update
            v.chemicalLots.any { it.isAcid } && v.chemicalLots.none { it.isBase } -> {
                val n = v.chemicalLots.filter { it.isAcid }.sumOf { it.moles }
                val conc = (n / (v.liquidVolumeMl / 1000.0).coerceAtLeast(0.05)).coerceIn(1e-6, 5.0)
                ph = (-log10(conc)).coerceIn(0.2, 6.6)
            }

            v.chemicalLots.any { it.isBase } && v.chemicalLots.none { it.isAcid } -> {
                val n = v.chemicalLots.filter { it.isBase }.sumOf { it.moles }
                val conc = (n / (v.liquidVolumeMl / 1000.0).coerceAtLeast(0.05)).coerceIn(1e-6, 5.0)
                ph = (14.0 + log10(conc)).coerceIn(7.4, 13.9)
            }
        }

        val newTemp = (v.tempC + dTemp).coerceIn(2.0, 220.0)
        val newPress = (v.gasPressureAtm + pressureAdd).coerceIn(1.0, 6.0)
        state = state.copy(
            objects = state.objects.map {
                if (it.id == vesselId) {
                    it.copy(
                        solutionColorHex = solColor,
                        precipitateColorHex = precipColor,
                        precipitateFraction = precipFrac,
                        lastReactionEquation = eq,
                        lastReactionNote = note,
                        phValue = ph,
                        tempC = newTemp,
                        gasLabel = gasGen,
                        gasPressureAtm = newPress,
                        classification = classification,
                        hazardWarning = warning
                    )
                } else it
            },
            reactionLog = if (eq.isNotBlank()) (listOf(eq) + state.reactionLog).take(12) else state.reactionLog,
            statusBanner = note.ifBlank { state.statusBanner }
        )

        if (gasGen.isNotBlank()) {
            acousticEngine?.play(LabSoundEffect.BUBBLE_POP, intensity = 0.7f)
        }
        // Check sealed overpressure glass fracture!
        if (v.spec?.material?.isGlassware == true && newPress > (v.spec?.material?.maxPressureAtm ?: 2.2f)) {
            shatterGlassObject(vesselId, BreakageCause.OVERPRESSURE)
        }
    }

    /**
     * Left-side Reactant Stoichiometry -> Balanced Right-side Result Auto-Calculator.
     * Enforces conservation of mass, limiting reagent identification, excess leftover mass,
     * product masses, delta-H, STP gas volume, and resultant visual color.
     */
    fun autoCalculateReaction(inputs: List<ReactionInputEntry>): AutoReactionCalculationResult {
        val clean = inputs.filter { it.formulaOrSymbol.isNotBlank() && it.amount > 0.0 }
        if (clean.isEmpty()) {
            val emptyRes = AutoReactionCalculationResult(
                balancedEquation = "Add at least 1 reactant (e.g. Zn + HCl)",
                reactionTitle = "No Reactants Entered",
                limitingReagent = "—",
                excessReagent = null,
                remainingExcessGrams = 0.0,
                products = emptyList(),
                deltaHKJ = 0.0,
                gasVolumeLitersStp = 0.0,
                estimatedPh = 7.0,
                resultantColorHex = 0x5538BDF8,
                totalInputMassGrams = 0.0,
                totalOutputMassGrams = 0.0,
                classification = ScientificClassification.EDUCATIONAL_APPROXIMATION,
                notes = "Enter reactant formulas & quantities on the left side."
            )
            state = state.copy(lastAutoReaction = emptyRes)
            return emptyRes
        }

        val norm = clean.associate { it.formulaOrSymbol.trim().lowercase(Locale.US) to toMolesAndGrams(it.formulaOrSymbol.trim(), it.amount, it.unit) }

        fun find(key: String) = norm[key.lowercase(Locale.US)]

        val res = when {
            find("zn") != null && find("hcl") != null -> solveBinaryReaction(
                title = "Zinc + Hydrochloric Acid",
                eq = "Zn(s) + 2 HCl(aq) -> ZnCl2(aq) + H2(g)",
                rA = "Zn", pairA = find("zn")!!, coeffA = 1.0,
                rB = "HCl", pairB = find("hcl")!!, coeffB = 2.0,
                prodSpecs = listOf(
                    Triple("ZnCl2", "Zinc Chloride (aq)", 136.286 to 1.0),
                    Triple("H2", "Hydrogen Gas (g)", 2.016 to 1.0)
                ),
                prodColors = listOf(0x6638BDF8, 0xFFE2E8F0),
                deltaHPerMolExtent = -153.9, gasMolPerExtent = 1.0, ph = 2.6, resultColor = 0x6638BDF8
            )
            find("hcl") != null && find("naoh") != null -> solveBinaryReaction(
                title = "Acid-Base Neutralization",
                eq = "HCl(aq) + NaOH(aq) -> NaCl(aq) + H2O(l)",
                rA = "HCl", pairA = find("hcl")!!, coeffA = 1.0,
                rB = "NaOH", pairB = find("naoh")!!, coeffB = 1.0,
                prodSpecs = listOf(
                    Triple("NaCl", "Sodium Chloride (aq)", 58.44 to 1.0),
                    Triple("H2O", "Water (l)", 18.015 to 1.0)
                ),
                prodColors = listOf(0x88BAE6FD, 0x5538BDF8),
                deltaHPerMolExtent = -57.3, gasMolPerExtent = 0.0, ph = 7.0, resultColor = 0xAAEC4899
            )
            find("cuso4") != null && find("naoh") != null -> solveBinaryReaction(
                title = "Copper(II) Hydroxide Precipitation",
                eq = "CuSO4(aq) + 2 NaOH(aq) -> Cu(OH)2(s) + Na2SO4(aq)",
                rA = "CuSO4", pairA = find("cuso4")!!, coeffA = 1.0,
                rB = "NaOH", pairB = find("naoh")!!, coeffB = 2.0,
                prodSpecs = listOf(
                    Triple("Cu(OH)2", "Copper(II) Hydroxide (s)", 97.561 to 1.0),
                    Triple("Na2SO4", "Sodium Sulfate (aq)", 142.04 to 1.0)
                ),
                prodColors = listOf(0xFF0284C7, 0x55E2E8F0),
                deltaHPerMolExtent = -62.0, gasMolPerExtent = 0.0, ph = 8.4, resultColor = 0xFF0284C7
            )
            find("cuso4") != null && find("fe") != null -> solveBinaryReaction(
                title = "Single Displacement (Fe + CuSO4)",
                eq = "Fe(s) + CuSO4(aq) -> FeSO4(aq) + Cu(s)",
                rA = "Fe", pairA = find("fe")!!, coeffA = 1.0,
                rB = "CuSO4", pairB = find("cuso4")!!, coeffB = 1.0,
                prodSpecs = listOf(
                    Triple("FeSO4", "Iron(II) Sulfate (aq)", 151.908 to 1.0),
                    Triple("Cu", "Metallic Copper (s)", 63.546 to 1.0)
                ),
                prodColors = listOf(0xFF86EFAC, 0xFFB45309),
                deltaHPerMolExtent = -152.0, gasMolPerExtent = 0.0, ph = 5.4, resultColor = 0xFF4ADE80
            )
            find("na") != null && find("cl2") != null -> solveBinaryReaction(
                title = "Sodium + Chlorine Synthesis",
                eq = "2 Na(s) + Cl2(g) -> 2 NaCl(s)",
                rA = "Na", pairA = find("na")!!, coeffA = 2.0,
                rB = "Cl2", pairB = find("cl2")!!, coeffB = 1.0,
                prodSpecs = listOf(Triple("NaCl", "Sodium Chloride", 58.44 to 2.0)),
                prodColors = listOf(0xFFF8FAFC),
                deltaHPerMolExtent = -822.4, gasMolPerExtent = 0.0, ph = 7.0, resultColor = 0xFFF8FAFC
            )
            find("h2") != null && find("o2") != null -> solveBinaryReaction(
                title = "Hydrogen Combustion",
                eq = "2 H2(g) + O2(g) -> 2 H2O(l)",
                rA = "H2", pairA = find("h2")!!, coeffA = 2.0,
                rB = "O2", pairB = find("o2")!!, coeffB = 1.0,
                prodSpecs = listOf(Triple("H2O", "Water", 18.015 to 2.0)),
                prodColors = listOf(0x6638BDF8),
                deltaHPerMolExtent = -571.6, gasMolPerExtent = 0.0, ph = 7.0, resultColor = 0x6638BDF8
            )
            find("caco3") != null && find("hcl") != null -> solveBinaryReaction(
                title = "Carbonate Acid Effervescence",
                eq = "CaCO3(s) + 2 HCl(aq) -> CaCl2(aq) + H2O(l) + CO2(g)",
                rA = "CaCO3", pairA = find("caco3")!!, coeffA = 1.0,
                rB = "HCl", pairB = find("hcl")!!, coeffB = 2.0,
                prodSpecs = listOf(
                    Triple("CaCl2", "Calcium Chloride (aq)", 110.98 to 1.0),
                    Triple("H2O", "Water (l)", 18.015 to 1.0),
                    Triple("CO2", "Carbon Dioxide (g)", 44.01 to 1.0)
                ),
                prodColors = listOf(0x66E2E8F0, 0x5538BDF8, 0xFFCBD5E1),
                deltaHPerMolExtent = -15.2, gasMolPerExtent = 1.0, ph = 5.8, resultColor = 0x66BAE6FD
            )
            find("n2") != null && find("h2") != null -> solveBinaryReaction(
                title = "Haber-Bosch Ammonia Synthesis",
                eq = "N2(g) + 3 H2(g) <-> 2 NH3(g)",
                rA = "N2", pairA = find("n2")!!, coeffA = 1.0,
                rB = "H2", pairB = find("h2")!!, coeffB = 3.0,
                prodSpecs = listOf(Triple("NH3", "Ammonia (g)", 17.031 to 2.0)),
                prodColors = listOf(0xFF10B981),
                deltaHPerMolExtent = -92.4, gasMolPerExtent = 2.0, ph = 11.2, resultColor = 0xFF10B981
            )
            else -> {
                // Element + Oxygen / General Oxidation or Mole Breakdown Calculator
                val totalG = norm.values.sumOf { it.second }
                val totalMol = norm.values.sumOf { it.first }
                val products = clean.map { entry ->
                    val sym = entry.formulaOrSymbol.trim()
                    val (mols, grams) = toMolesAndGrams(sym, entry.amount, entry.unit)
                    val el = PeriodicTableCatalog.findBySymbol(sym)
                    val outFormula = if (el != null && clean.size == 1) "${el.symbol} (Oxide/Molar)" else sym
                    ReactionProductSummary(
                        formula = outFormula,
                        name = el?.name ?: sym,
                        massGrams = grams,
                        moles = mols,
                        state = "conserved",
                        colorHex = el?.appearanceColorArgb?.toLong() ?: 0xFF38BDF8
                    )
                }
                AutoReactionCalculationResult(
                    balancedEquation = clean.joinToString(" + ") { "${it.formulaOrSymbol.trim()}(${String.format(Locale.US, "%.2f", it.amount)}${it.unit})" } + " -> Stoich Mass Conserved",
                    reactionTitle = "Universal Molar & Mass Balance",
                    limitingReagent = clean.minByOrNull { toMolesAndGrams(it.formulaOrSymbol, it.amount, it.unit).first }?.formulaOrSymbol ?: "—",
                    excessReagent = null,
                    remainingExcessGrams = 0.0,
                    products = products,
                    deltaHKJ = 0.0,
                    gasVolumeLitersStp = totalMol * 22.414,
                    estimatedPh = 7.0,
                    resultantColorHex = products.firstOrNull()?.colorHex ?: 0xFF38BDF8,
                    totalInputMassGrams = totalG,
                    totalOutputMassGrams = totalG,
                    classification = ScientificClassification.EDUCATIONAL_APPROXIMATION,
                    notes = "Computed exact molar amounts (n = m / M) & total conserved mass (${String.format(Locale.US, "%.3f", totalG)} g)."
                )
            }
        }
        state = state.copy(lastAutoReaction = res)
        return res
    }

    private fun solveBinaryReaction(
        title: String,
        eq: String,
        rA: String, pairA: Pair<Double, Double>, coeffA: Double,
        rB: String, pairB: Pair<Double, Double>, coeffB: Double,
        prodSpecs: List<Triple<String, String, Pair<Double, Double>>>,
        prodColors: List<Long>,
        deltaHPerMolExtent: Double,
        gasMolPerExtent: Double,
        ph: Double,
        resultColor: Long
    ): AutoReactionCalculationResult {
        val extA = pairA.first / coeffA
        val extB = pairB.first / coeffB
        val extent = min(extA, extB)

        val aLimits = extA <= extB
        val limiting = if (aLimits) rA else rB
        val excess = if (abs(extA - extB) < 1e-6) null else if (aLimits) rB else rA

        val remExcessGrams = if (excess == null) 0.0 else if (aLimits) {
            val molarMassB = pairB.second / pairB.first.coerceAtLeast(1e-9)
            ((pairB.first - extent * coeffB).coerceAtLeast(0.0)) * molarMassB
        } else {
            val molarMassA = pairA.second / pairA.first.coerceAtLeast(1e-9)
            ((pairA.first - extent * coeffA).coerceAtLeast(0.0)) * molarMassA
        }

        val products = prodSpecs.mapIndexed { idx, (form, name, mmAndCoeff) ->
            val pMoles = extent * mmAndCoeff.second
            val pGrams = pMoles * mmAndCoeff.first
            ReactionProductSummary(
                formula = form,
                name = name,
                massGrams = pGrams,
                moles = pMoles,
                state = if (form in setOf("H2", "CO2", "NH3")) "gas" else "product",
                colorHex = prodColors.getOrElse(idx) { resultColor }
            )
        }
        val totalIn = pairA.second + pairB.second
        val totalOut = products.sumOf { it.massGrams } + remExcessGrams
        return AutoReactionCalculationResult(
            balancedEquation = eq,
            reactionTitle = title,
            limitingReagent = limiting,
            excessReagent = excess,
            remainingExcessGrams = remExcessGrams,
            products = products,
            deltaHKJ = extent * deltaHPerMolExtent,
            gasVolumeLitersStp = extent * gasMolPerExtent * 22.414,
            estimatedPh = ph,
            resultantColorHex = resultColor,
            totalInputMassGrams = totalIn,
            totalOutputMassGrams = totalOut,
            classification = ScientificClassification.EXPERIMENTALLY_ESTABLISHED,
            notes = "Limiting reagent: $limiting · Mass conserved: ${String.format(Locale.US, "%.2f", totalIn)} g -> ${String.format(Locale.US, "%.2f", totalOut)} g."
        )
    }

    private fun toMolesAndGrams(formula: String, amount: Double, unit: String): Pair<Double, Double> {
        val mm = resolveMolarMass(formula)
        return if (unit.equals("mol", ignoreCase = true)) {
            amount to (amount * mm)
        } else {
            (amount / mm) to amount
        }
    }

    private fun resolveMolarMass(formula: String): Double {
        return when (formula.trim().lowercase(Locale.US)) {
            "h2o" -> 18.015
            "hcl" -> 36.46
            "naoh" -> 40.00
            "h2so4" -> 98.079
            "cuso4" -> 159.609
            "caco3" -> 100.086
            "nacl" -> 58.44
            "agno3" -> 169.87
            "cl2" -> 70.90
            "h2" -> 2.016
            "o2" -> 31.999
            "n2" -> 28.014
            "co2" -> 44.01
            "nh3" -> 17.031
            else -> PeriodicTableCatalog.findBySymbol(formula)?.atomicMassU ?: 50.0
        }
    }

    // ==================== FIXED-TIMESTEP PHYSICS SIMULATION LOOP ====================

    fun stepSimulation(dtSec: Float = 1f / 60f) {
        if (state.isPaused) return
        val dt = dtSec.coerceIn(0.001f, 0.05f)
        val objs = state.objects.toMutableList()
        val conns = state.connections
        val newlyBrokenIds = mutableListOf<Pair<String, BreakageCause>>()
        val gravityPx = GRAVITY_PX_PER_S2 * (state.gravityMps2 / PhysicalConstants.G0_STANDARD).toFloat()
        val nextBubbles = state.bubbles.toMutableList()
        val nextSteam = state.steamPlumes.toMutableList()

        // Build adjacency map for fast connected checks
        val adj = HashMap<String, MutableList<LabConnectionEdge>>()
        for (edge in conns) {
            adj.getOrPut(edge.fromObjectId) { mutableListOf() }.add(edge)
            adj.getOrPut(edge.toObjectId) { mutableListOf() }.add(edge)
        }

        // 1. Update Gravity / Free-Fall Drop / Pendulums & Wave PDE
        for (i in objs.indices) {
            var o = objs[i]
            val spec = o.spec

            // Check if supported by a stand/clamp/burner/probe/delivery line so mounted instruments never fall!
            val isMounted = (adj[o.id]?.any {
                it.fromPort == ConnectionPortType.SIDE_CLAMP ||
                    it.toPort == ConnectionPortType.SIDE_CLAMP ||
                    it.fromPort == ConnectionPortType.OPTIC_AXIS ||
                    it.toPort == ConnectionPortType.OPTIC_AXIS ||
                    it.fromPort == ConnectionPortType.BOTTOM_HEAT ||
                    it.toPort == ConnectionPortType.BOTTOM_HEAT ||
                    it.fromPort == ConnectionPortType.DIP_PROBE ||
                    it.toPort == ConnectionPortType.DIP_PROBE ||
                    it.fromPort == ConnectionPortType.DELIVERY_LINE ||
                    it.toPort == ConnectionPortType.DELIVERY_LINE ||
                    it.fromPort == ConnectionPortType.SUPPORT_MOUNT ||
                    it.toPort == ConnectionPortType.SUPPORT_MOUNT ||
                    it.fromPort == ConnectionPortType.HOOK_LOAD ||
                    it.toPort == ConnectionPortType.HOOK_LOAD
            } == true)

            if (!o.isHeld && !isMounted && o.yPx < BENCH_SURFACE_Y) {
                var newVy = o.vyPx + gravityPx * dt
                val nextY = o.yPx + o.vyPx * dt + 0.5f * gravityPx * dt * dt
                if (nextY >= BENCH_SURFACE_Y) {
                    // Exact speed at the bench surface (v^2 = u^2 + 2gs), independent of step size
                    newVy = sqrt(o.vyPx * o.vyPx + 2f * gravityPx * (BENCH_SURFACE_Y - o.yPx))
                    // Impact on chemical-resistant bench!
                    val dropHeightPx = (BENCH_SURFACE_Y - o.dropPeakYPx).coerceAtLeast(0f)
                    val impactEnergyApprox = 0.0028f * newVy * (1f + dropHeightPx * 0.004f)
                    val mat = spec?.material ?: EquipmentMaterial.STAINLESS_STEEL
                    if (mat.isGlassware && !o.isBroken && (newVy > HARD_DROP_BREAK_SPEED_PX || impactEnergyApprox > mat.baseImpactStrengthJ)) {
                        o = o.copy(yPx = BENCH_SURFACE_Y, vyPx = 0f, vxPx = 0f)
                        newlyBrokenIds.add(o.id to BreakageCause.MECHANICAL_IMPACT)
                    } else {
                        o = o.copy(yPx = BENCH_SURFACE_Y, vyPx = 0f, vxPx = 0f, dropPeakYPx = BENCH_SURFACE_Y)
                        if (newVy > 80f) {
                            acousticEngine?.play(
                                if (mat.isGlassware) LabSoundEffect.GLASS_CLINK else LabSoundEffect.PLACEMENT_THUD,
                                intensity = (newVy / 500f).coerceIn(0.25f, 0.9f)
                            )
                        }
                    }
                } else {
                    o = o.copy(yPx = nextY, vyPx = newVy)
                }
            }

            // 1D Shallow-water wave solver inside intact vessels holding liquid
            if (!o.isBroken && o.liquidVolumeMl > 1f) {
                val h = o.waveHeights.copyOf()
                val v = o.waveVel.copyOf()
                val n = h.size
                val stiffness = 120f
                val damping = (3.4f * o.viscosityFactor).coerceIn(1.5f, 12f)
                for (k in 0 until n) {
                    val left = if (k == 0) h[0] else h[k - 1]
                    val right = if (k == n - 1) h[n - 1] else h[k + 1]
                    val laplacian = (left + right - 2f * h[k])
                    v[k] = (v[k] + (stiffness * laplacian - 14f * h[k]) * dt) * expFactor(damping * dt)
                }
                for (k in 0 until n) {
                    h[k] = (h[k] + v[k] * dt).coerceIn(-10f, 10f)
                }
                o = o.copy(waveHeights = h, waveVel = v)
            }

            // Pendulum SHM angular step
            if (spec?.id == "phys_pendulum_bob" || spec?.id == "phys_air_track") {
                val alpha = -(state.gravityMps2 / o.pendulumLengthM.coerceAtLeast(0.2)) * sin(o.pendulumAngleRad)
                val nextOmega = (o.pendulumOmegaRad + alpha * dt) * kotlin.math.exp(-PENDULUM_DAMPING_PER_S * dt)
                val nextTheta = o.pendulumAngleRad + nextOmega * dt
                val periodT = LabMotion.pendulumPeriodSec(o.pendulumLengthM, state.gravityMps2, nextTheta, nextOmega)
                o = o.copy(
                    pendulumOmegaRad = nextOmega,
                    pendulumAngleRad = nextTheta,
                    readingDisplay = String.format(Locale.US, "T=%.2fs", periodT)
                )
            }

            // Thermal transfer from connected active heat source below
            if (spec?.role == EquipmentRole.VESSEL && !o.isBroken) {
                val connectedHeat = adj[o.id]?.mapNotNull { edge ->
                    val otherId = if (edge.fromObjectId == o.id) edge.toObjectId else edge.fromObjectId
                    objs.firstOrNull { it.id == otherId }?.takeIf { it.spec?.role == EquipmentRole.HEAT_SOURCE }
                }.orEmpty()

                val activeBurner = connectedHeat.firstOrNull { it.burnerOn && it.flameLevel > 0f }
                val powerW = if (activeBurner != null) {
                    val baseW = when (activeBurner.specId) {
                        "chem_bunsen_burner" -> 950.0
                        "chem_heating_mantle" -> 650.0
                        "chem_spirit_lamp" -> 420.0
                        "chem_water_bath" -> 500.0
                        else -> 600.0
                    }
                    baseW * activeBurner.flameLevel
                } else 0.0

                val massKg = (o.liquidVolumeMl * 0.001).coerceAtLeast(0.03)
                val cp = 4184.0
                val coolingW = 3.2 * (o.tempC - 25.0)
                val targetCapC = if (o.liquidVolumeMl > 2f) o.boilingPointC else 420.0
                var nextTemp = o.tempC + ((powerW - coolingW) / (massKg * cp)) * dt
                nextTemp = nextTemp.coerceIn(2.0, targetCapC)
                val nextWallTemp = o.vesselWallTempC + ((o.tempC - o.vesselWallTempC) * 1.4 + if (activeBurner != null && o.liquidVolumeMl < 2f) 18.0 else 0.0) * dt

                // Thermochromic cobalt chloride shift on heating/cooling!
                var nextSolColor = o.solutionColorHex
                if (o.chemicalLots.any { it.formula.equals("CoCl2", ignoreCase = true) }) {
                    nextSolColor = if (nextTemp >= 62.0) 0xCC1D4ED8 else 0xBBEC4899
                }

                // Boiling evaporation + Condenser distillation recovery
                var nextVol = o.liquidVolumeMl
                if (nextVol > 1f && nextTemp >= o.boilingPointC - 1.5 && powerW > 50.0) {
                    // Surplus heat boils off water: dm = Q / latent heat (about 1 g per mL)
                    val surplusW = (powerW - coolingW).coerceAtLeast(0.0)
                    val evap = (surplusW / WATER_LATENT_HEAT_J_PER_G * dt).toFloat().coerceAtMost(nextVol - 0.5f)
                    nextVol -= evap
                    if (o.waveVel.isNotEmpty()) {
                        val bIdx = ((state.simTimeSec * 27.0).toInt()) % o.waveVel.size
                        o.waveVel[bIdx] = (o.waveVel[bIdx] + 0.35f).coerceAtMost(3.5f)
                    }
                    if (nextBubbles.size < 32 && LabMotion.isEventDue(state.simTimeSec, dt, 10.0)) {
                        nextBubbles.add(
                            FluidBubble(
                                id = UUID.randomUUID().toString(),
                                vesselId = o.id,
                                normX = (0.2f + ((nextBubbles.size * 37) % 60) / 100f),
                                normY = 0.05f,
                                radiusPx = 3.2f,
                                speedNorm = 0.72f,
                                gasLabel = "H2O(g)"
                            )
                        )
                    }
                    if (nextSteam.size < 18 && LabMotion.isEventDue(state.simTimeSec, dt, 6.0)) {
                        nextSteam.add(
                            SteamPlume(
                                id = UUID.randomUUID().toString(),
                                vesselId = o.id,
                                normX = 0.35f + ((nextSteam.size * 23) % 30) / 100f,
                                heightAboveRimPx = 4f,
                                alpha = 0.55f,
                                radiusPx = 7f
                            )
                        )
                    }
                    acousticEngine?.play(LabSoundEffect.BOILING_SIMMER, intensity = 0.35f)
                }

                // Dry-heating soda-lime thermal shock check
                if (spec.material == EquipmentMaterial.SODA_LIME_GLASS && activeBurner != null && o.liquidVolumeMl < 1.5f && nextWallTemp > 180.0) {
                    newlyBrokenIds.add(o.id to BreakageCause.THERMAL_SHOCK)
                }

                o = o.copy(
                    tempC = nextTemp,
                    vesselWallTempC = nextWallTemp,
                    liquidVolumeMl = nextVol,
                    solutionColorHex = nextSolColor
                )
            }

            objs[i] = o
        }

        // 2. Second Pass: Connected Thermometers (thermal equilibrium lag), Condenser drip, Stopper Gas bubbles
        for (i in objs.indices) {
            val o = objs[i]
            val spec = o.spec ?: continue
            if (spec.role == EquipmentRole.THERMOMETER && !o.isBroken) {
                val hostEdge = adj[o.id]?.firstOrNull {
                    it.fromPort == ConnectionPortType.DIP_PROBE || it.toPort == ConnectionPortType.DIP_PROBE
                }
                val hostVessel = hostEdge?.let { edge ->
                    val otherId = if (edge.fromObjectId == o.id) edge.toObjectId else edge.fromObjectId
                    objs.firstOrNull { it.id == otherId && !it.isBroken }
                }
                val mediumTemp = hostVessel?.tempC ?: 25.0
                val tau = if (hostVessel != null) 0.85 else 2.4 // immersed equilibrates faster than air!
                val nextProbeTemp = o.probeMeasuredTempC + (mediumTemp - o.probeMeasuredTempC) * (1.0 - kotlin.math.exp(-dt / tau))
                objs[i] = o.copy(
                    probeMeasuredTempC = nextProbeTemp,
                    readingDisplay = formatTemperature(nextProbeTemp)
                )
            } else if (spec.role == EquipmentRole.VESSEL && o.gasLabel.isNotBlank() && !o.isBroken) {
                if (nextBubbles.size < 32 && LabMotion.isEventDue(state.simTimeSec, dt, 7.5)) {
                    nextBubbles.add(
                        FluidBubble(
                            id = UUID.randomUUID().toString(),
                            vesselId = o.id,
                            normX = 0.25f + ((nextBubbles.size * 19) % 50) / 100f,
                            normY = 0.08f,
                            radiusPx = 2.8f,
                            speedNorm = 0.65f,
                            gasLabel = o.gasLabel
                        )
                    )
                }
            } else if (spec.id == "chem_ph_meter") {
                val hostEdge = adj[o.id]?.firstOrNull()
                val host = hostEdge?.let { edge ->
                    val otherId = if (edge.fromObjectId == o.id) edge.toObjectId else edge.fromObjectId
                    objs.firstOrNull { it.id == otherId && !it.isBroken }
                }
                val ph = host?.phValue ?: 7.0
                objs[i] = o.copy(phValue = ph, readingDisplay = String.format(Locale.US, "pH %.2f", ph))
            }
        }

        // 3. Advance rising bubbles & steam plumes
        val advancedBubbles = nextBubbles.mapNotNull { b ->
            val ny = b.normY + b.speedNorm * dt
            if (ny >= 1.0f) null else b.copy(normY = ny)
        }
        val advancedSteam = nextSteam.mapNotNull { s ->
            val nh = s.heightAboveRimPx + 34f * dt
            val na = s.alpha - 0.35f * dt
            if (na <= 0.03f) null else s.copy(heightAboveRimPx = nh, alpha = na, radiusPx = s.radiusPx + 4f * dt)
        }

        // 4. Advance bouncing broken glass fragments under gravity
        val nextFrags = state.glassFragments.map { f ->
            var nx = f.x + f.vx * dt
            var ny = f.y + f.vy * dt
            var nvx = f.vx * kotlin.math.exp(-SHARD_AIR_DRAG_PER_S * dt)
            var nvy = f.vy + gravityPx * dt
            var nAngle = f.angleDeg + f.omegaDegPerSec * dt
            if (ny >= BENCH_SURFACE_Y) {
                ny = BENCH_SURFACE_Y
                if (abs(nvy) > 45f) {
                    nvy = -nvy * 0.36f
                    nvx *= 0.72f
                } else {
                    nvy = 0f
                    nvx *= 0.85f
                }
                nAngle = f.angleDeg
            }
            f.copy(x = nx, y = ny, vx = nvx, vy = nvy, angleDeg = nAngle)
        }

        state = state.copy(
            objects = objs,
            bubbles = advancedBubbles,
            steamPlumes = advancedSteam,
            glassFragments = nextFrags,
            simTimeSec = state.simTimeSec + dt
        )

        for ((brokenId, cause) in newlyBrokenIds) {
            shatterGlassObject(brokenId, cause)
        }
        recomputePhysicsNetworks()
    }

    private fun shatterGlassObject(objectId: String, cause: BreakageCause) {
        val target = state.objects.firstOrNull { it.id == objectId } ?: return
        if (target.isBroken) return

        val spilledMl = target.liquidVolumeMl
        val cracks = listOf(
            CrackLine(-0.28f, -0.35f, 0.04f, -0.02f),
            CrackLine(0.04f, -0.02f, -0.22f, 0.32f),
            CrackLine(0.04f, -0.02f, 0.30f, 0.24f),
            CrackLine(-0.08f, -0.20f, 0.26f, -0.28f)
        )
        val frags = (0 until 10).map { k ->
            val spreadAngle = -PI * 0.85 + k * (PI * 0.7 / 9.0)
            val speed = 130f + (k % 3) * 55f
            GlassFragment(
                id = "${objectId}_frag_$k",
                x = target.xPx + (k - 4.5f) * 3.5f,
                y = target.yPx - 12f,
                vx = (cos(spreadAngle) * speed).toFloat(),
                vy = (sin(spreadAngle) * speed - 60f).toFloat(),
                angleDeg = k * 36f,
                omegaDegPerSec = (if (k % 2 == 0) 240f else -210f),
                sizePx = 6f + (k % 4) * 2.2f,
                tintHex = 0xCCBAE6FD
            )
        }

        val puddles = if (spilledMl > 0.5f) {
            state.liquidPuddles + LiquidPuddle(
                id = UUID.randomUUID().toString(),
                x = target.xPx,
                y = BENCH_SURFACE_Y,
                widthPx = (44f + spilledMl * 0.5f).coerceIn(44f, 150f),
                volumeMl = spilledMl,
                colorHex = target.solutionColorHex
            )
        } else state.liquidPuddles

        state = state.copy(
            objects = state.objects.map { obj ->
                if (obj.id == objectId) {
                    obj.copy(
                        isBroken = true,
                        breakageCause = cause,
                        crackLines = cracks,
                        liquidVolumeMl = 0f,
                        gasPressureAtm = 1.0,
                        hazardWarning = "GLASS SHATTERED: ${cause.label}"
                    )
                } else obj
            },
            glassFragments = (state.glassFragments + frags).takeLast(36),
            liquidPuddles = puddles.takeLast(12),
            statusBanner = "${target.label} shattered (${cause.label})! Tap Clean Up to sweep shards."
        )
        if (cause == BreakageCause.OVERPRESSURE) {
            acousticEngine?.play(LabSoundEffect.PRESSURE_POP, intensity = 0.95f)
        }
        acousticEngine?.play(LabSoundEffect.GLASS_BREAK, intensity = 0.95f)
        if (spilledMl > 0.5f) {
            acousticEngine?.play(LabSoundEffect.WATER_SPLASH, intensity = 0.8f)
        }
    }

    private fun recomputePhysicsNetworks() {
        val objs = state.objects.toMutableList()
        val conns = state.connections
        if (objs.isEmpty()) return

        // Connected components for Circuits & Optics
        val adj = HashMap<String, MutableList<String>>()
        for (e in conns) {
            adj.getOrPut(e.fromObjectId) { mutableListOf() }.add(e.toObjectId)
            adj.getOrPut(e.toObjectId) { mutableListOf() }.add(e.fromObjectId)
        }

        val visited = HashSet<String>()
        for (o in objs) {
            if (o.id in visited) continue
            val comp = mutableListOf<Int>()
            val q = ArrayDeque<String>()
            q.add(o.id)
            visited.add(o.id)
            while (q.isNotEmpty()) {
                val cur = q.removeFirst()
                val idx = objs.indexOfFirst { it.id == cur }
                if (idx >= 0) comp.add(idx)
                for (nb in adj[cur].orEmpty()) {
                    if (visited.add(nb)) q.add(nb)
                }
            }

            // Electrical loop check
            val compObjs = comp.map { objs[it] }
            val sources = compObjs.filter { it.spec?.role == EquipmentRole.ELECTRICAL_SOURCE }
            if (sources.isNotEmpty()) {
                val allSwitchesClosed = compObjs
                    .filter { it.spec?.id == "phys_plug_key" }
                    .all { it.switchClosed }
                val totalV = sources.sumOf { it.voltageSettingV }
                val loadRes = compObjs
                    .filter { it.spec?.id in setOf("phys_resistor_box", "phys_rheostat", "phys_light_bulb", "phys_inductor_coil") }
                    .sumOf { it.resistanceSettingOhm }
                    .coerceAtLeast(1.0)
                val currentA = if (allSwitchesClosed && compObjs.size >= 2) totalV / loadRes else 0.0
                for (idx in comp) {
                    val item = objs[idx]
                    val specId = item.specId
                    val itemV = when (specId) {
                        "phys_battery_pack", "phys_signal_generator" -> item.voltageSettingV
                        "phys_voltmeter", "phys_multimeter", "phys_oscilloscope" -> totalV * (if (allSwitchesClosed) 1.0 else 0.0)
                        else -> currentA * item.resistanceSettingOhm
                    }
                    val pW = currentA * itemV
                    val disp = when (specId) {
                        "phys_ammeter", "phys_galvanometer" -> String.format(Locale.US, "%.2f A", currentA)
                        "phys_voltmeter", "phys_multimeter" -> String.format(Locale.US, "%.2f V", itemV)
                        "phys_light_bulb" -> if (pW > 0.05) String.format(Locale.US, "%.1f W ON", pW) else "OFF"
                        "phys_battery_pack" -> String.format(Locale.US, "%.1f V", item.voltageSettingV)
                        "phys_plug_key" -> if (item.switchClosed) "CLOSED" else "OPEN"
                        "phys_rheostat" -> String.format(Locale.US, "%.0f Ω", item.resistanceSettingOhm)
                        else -> item.readingDisplay
                    }
                    objs[idx] = item.copy(
                        measuredCurrentA = currentA,
                        measuredVoltageV = itemV,
                        measuredPowerW = pW,
                        readingDisplay = disp
                    )
                }
            }

            // Optical Bench focal law check (1/f = 1/v - 1/u)
            val rayBox = compObjs.firstOrNull { it.specId == "phys_ray_box" }
            val lenses = compObjs.filter { it.spec?.role == EquipmentRole.OPTICAL_ELEMENT }
            if (rayBox != null && lenses.isNotEmpty()) {
                for (lens in lenses) {
                    val lIdx = objs.indexOfFirst { it.id == lens.id }
                    if (lIdx < 0) continue
                    val uCm = -((abs(lens.xPx - rayBox.xPx) * 0.2f).coerceIn(6f, 90f)).toDouble()
                    val fCm = if (lens.specId == "phys_concave_lens") -abs(lens.focalLengthCm) else abs(lens.focalLengthCm)
                    val invV = (1.0 / fCm) + (1.0 / uCm)
                    val vStr = if (abs(invV) < 1e-4) "∞" else String.format(Locale.US, "v=%.1f cm", 1.0 / invV)
                    objs[lIdx] = lens.copy(
                        readingDisplay = if (lens.specId == "phys_glass_prism") "Dispersion δ" else vStr
                    )
                }
            }
        }
        state = state.copy(objects = objs)
    }

    // ==================== REPORT EXPORT FOR PDF / NOTES ====================

    fun buildBenchLabReport(tier: LabTier): LabExperimentReport {
        val activeVessels = state.objects.filter { !it.isBroken && (it.liquidVolumeMl > 0f || it.chemicalLots.isNotEmpty()) }
        val rows = state.objects.map { o ->
            LabTelemetryRow(
                listOf(
                    o.label,
                    if (o.isBroken) "BROKEN" else "${o.liquidVolumeMl.roundToInt()} mL",
                    formatTemperature(o.tempC),
                    o.readingDisplay.ifBlank { o.lastReactionEquation.ifBlank { "Standby" } }
                )
            )
        }
        val autoRes = state.lastAutoReaction
        val series = state.objects.mapIndexed { idx, obj ->
            idx.toFloat() to obj.tempC.toFloat()
        }
        return LabExperimentReport(
            title = "3D Practical Bench Experiment",
            discipline = if (activeVessels.isNotEmpty()) LabDiscipline.CHEMISTRY else LabDiscipline.PHYSICS,
            tier = tier,
            summaryParagraph = buildString {
                append("Interactive connected workbench session with ${state.objects.size} instrument(s) and ${state.connections.size} physical connection(s). ")
                if (autoRes != null) {
                    append("Auto-calc: ${autoRes.balancedEquation} (Limiting: ${autoRes.limitingReagent}). ")
                }
                append(state.statusBanner)
            },
            equationsUsed = (state.reactionLog + listOfNotNull(autoRes?.balancedEquation)).distinct().ifEmpty {
                listOf("PV = nRT", "Q = m*c*ΔT", "V = I*R", "1/f = 1/v - 1/u")
            },
            keyMetrics = listOf(
                "Active Instruments" to "${state.objects.size}",
                "Connected Links" to "${state.connections.size}",
                "Temp Scale" to state.temperatureScale.suffix,
                "Peak Vessel Temp" to formatTemperature(state.objects.maxOfOrNull { it.tempC } ?: 25.0),
                "Shattered Vessels" to "${state.objects.count { it.isBroken }}"
            ),
            tableHeaders = listOf("Instrument", "Volume", "Temp", "State / Equation"),
            tableRows = rows,
            graphTitle = "Instrument Thermal Profile",
            graphXLabel = "Station #",
            graphYLabel = "Temp (°C)",
            graphSeriesA = if (series.size >= 2) series else listOf(0f to 25f, 1f to 25f),
            graphSeriesALabel = "Temp (°C)"
        )
    }

    private fun mergeLots(existing: List<ChemicalLot>, incoming: List<ChemicalLot>): List<ChemicalLot> {
        val map = LinkedHashMap<String, ChemicalLot>()
        for (l in existing) map[l.formula.lowercase(Locale.US)] = l
        for (l in incoming) {
            val k = l.formula.lowercase(Locale.US)
            val prev = map[k]
            map[k] = if (prev == null) l else prev.copy(
                massGrams = prev.massGrams + l.massGrams,
                moles = prev.moles + l.moles
            )
        }
        return map.values.toList()
    }

    private fun blendColors(c1: Long, c2: Long, w1: Float, w2: Float): Long {
        val total = (w1 + w2).coerceAtLeast(0.01f)
        val a1 = ((c1 ushr 24) and 0xFF) / 255f
        val r1 = ((c1 ushr 16) and 0xFF) / 255f
        val g1 = ((c1 ushr 8) and 0xFF) / 255f
        val b1 = (c1 and 0xFF) / 255f

        val a2 = ((c2 ushr 24) and 0xFF) / 255f
        val r2 = ((c2 ushr 16) and 0xFF) / 255f
        val g2 = ((c2 ushr 8) and 0xFF) / 255f
        val b2 = (c2 and 0xFF) / 255f

        val t1 = w1 / total
        val t2 = w2 / total
        val a = ((a1 * t1 + a2 * t2) * 255f).roundToInt().coerceIn(55, 255)
        val r = ((r1 * t1 + r2 * t2) * 255f).roundToInt().coerceIn(0, 255)
        val g = ((g1 * t1 + g2 * t2) * 255f).roundToInt().coerceIn(0, 255)
        val b = ((b1 * t1 + b2 * t2) * 255f).roundToInt().coerceIn(0, 255)
        return ((a.toLong() shl 24) or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong())
    }

    private fun expFactor(k: Float): Float = kotlin.math.exp(-k.coerceIn(0f, 5f))
}
