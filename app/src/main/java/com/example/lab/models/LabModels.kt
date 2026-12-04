package com.example.lab.models

import java.util.Locale

/**
 * Academic complexity tier governing solver numerical order, UI instrumentation depth,
 * and editable scientific parameters across all STEM disciplines.
 */
enum class LabTier(
    val displayName: String,
    val shortLabel: String,
    val subtitle: String
) {
    FOUNDATIONAL(
        displayName = "Foundational",
        shortLabel = "School",
        subtitle = "Core concepts, guided presets & intuitive visuals"
    ),
    HONOURS(
        displayName = "Undergraduate / Honours",
        shortLabel = "Honours",
        subtitle = "RK4 dynamics, kinetics, 3D surfaces & digital circuits"
    ),
    RESEARCH_NASA(
        displayName = "Research / PhD & NASA",
        shortLabel = "PhD / NASA",
        subtitle = "Adaptive RK45, multi-stage orbital telemetry & sweeps"
    )
}

/**
 * Core practical lab disciplines inside Folio Science & ICT Lab.
 */
enum class LabDiscipline(
    val displayName: String,
    val accentHex: Long
) {
    PHYSICS("Physics & Aerospace", 0xFF0EA5E9),
    CHEMISTRY("Chemistry & Reactor", 0xFF10B981),
    MATH("Math & 3D Calculus", 0xFF8B5CF6),
    ICT("ICT & Computing", 0xFFF59E0B)
}

/**
 * Explicit SI physical & chemical constants used across all simulation engines.
 */
object PhysicalConstants {
    /** Standard gravitational acceleration at sea level (m/s^2). */
    const val G0_STANDARD: Double = 9.80665

    /** Universal gravitational constant (m^3 / (kg * s^2)). */
    const val G_UNIVERSAL: Double = 6.67430e-11

    /** Mass of Earth (kg). */
    const val EARTH_MASS_KG: Double = 5.97219e24

    /** Mean volumetric radius of Earth (m). */
    const val EARTH_RADIUS_M: Double = 6_371_000.0

    /** Standard gravitational parameter mu = G * M_earth (m^3 / s^2). */
    const val MU_EARTH: Double = 3.986004418e14

    /** Sea-level atmospheric density (kg / m^3). */
    const val SEA_LEVEL_DENSITY_KG_M3: Double = 1.225

    /** Sea-level standard atmospheric pressure (Pa). */
    const val SEA_LEVEL_PRESSURE_PA: Double = 101_325.0

    /** Standard atmospheric scale height (m) for exponential density model. */
    const val ATMOSPHERE_SCALE_HEIGHT_M: Double = 8_500.0

    /** Ratio of specific heats for dry diatomic air. */
    const val GAMMA_AIR: Double = 1.4

    /** Specific gas constant for dry air (J / (kg * K)). */
    const val R_SPECIFIC_AIR: Double = 287.058

    /** Universal ideal gas constant (J / (mol * K)). */
    const val R_GAS_CONSTANT: Double = 8.314462618

    /** Avogadro constant (mol^-1). */
    const val AVOGADRO: Double = 6.02214076e23
}

// ==================== PHYSICS: ROCKET ENGINE & TRAJECTORY MODELS ====================

data class RocketStageSpec(
    val name: String,
    val dryMassKg: Double,
    val propellantMassKg: Double,
    val thrustSeaLevelN: Double,
    val thrustVacuumN: Double,
    val ispSeaLevelSec: Double,
    val ispVacuumSec: Double,
    val burnTimeSec: Double,
    val diameterM: Double,
    val dragCoefficient: Double = 0.34
) {
    val crossSectionAreaM2: Double
        get() = Math.PI * (diameterM * 0.5) * (diameterM * 0.5)

    val massFlowRateKgPerSec: Double
        get() = if (ispVacuumSec > 1.0 && thrustVacuumN > 0.0) {
            thrustVacuumN / (ispVacuumSec * PhysicalConstants.G0_STANDARD)
        } else 0.0
}

data class RocketSimulationConfig(
    val presetName: String,
    val tier: LabTier,
    val payloadMassKg: Double,
    val stage1: RocketStageSpec,
    val stage2: RocketStageSpec?,
    val pitchOverStartAltM: Double = 800.0,
    val pitchAngleDeg: Double = 78.0, // Angle from horizontal (90 deg = pure vertical)
    val enableAtmosphereDrag: Boolean = true,
    val maxSimulationSec: Double = 420.0
)

data class RocketTelemetrySample(
    val timeSec: Double,
    val downrangeX_m: Double,
    val altitudeY_m: Double,
    val vx_mPerSec: Double,
    val vy_mPerSec: Double,
    val speedMPerSec: Double,
    val massKg: Double,
    val thrustN: Double,
    val dragN: Double,
    val dynamicPressurePa: Double,
    val machNumber: Double,
    val accelG: Double,
    val ispEffectiveSec: Double,
    val massFlowKgPerSec: Double,
    val activeStageIndex: Int, // 1 = Stage 1, 2 = Stage 2, 0 = Coasting
    val pitchDegFromHorizon: Double
)

data class RocketParameterSweepPoint(
    val paramValue: Double,
    val peakAltitudeKm: Double,
    val peakSpeedMPerSec: Double
)

data class RocketSimulationResult(
    val config: RocketSimulationConfig,
    val solverLabel: String,
    val telemetry: List<RocketTelemetrySample>,
    val theoreticalDeltaVMps: Double,
    val achievedDeltaVMps: Double,
    val apogeeAltitudeM: Double,
    val maxSpeedMPerSec: Double,
    val maxQPa: Double,
    val maxQTimeSec: Double,
    val maxMach: Double,
    val maxAccelG: Double,
    val downrangeDistanceM: Double,
    val stage1SepTimeSec: Double?,
    val burnOutTimeSec: Double,
    val reachedSpaceKarmanLine: Boolean,
    val pitchSweepCurve: List<RocketParameterSweepPoint> = emptyList()
)

object RocketPresets {
    fun forTier(tier: LabTier): RocketSimulationConfig {
        return when (tier) {
            LabTier.FOUNDATIONAL -> RocketSimulationConfig(
                presetName = "Water / Solid Model Rocket",
                tier = tier,
                payloadMassKg = 2.0,
                stage1 = RocketStageSpec(
                    name = "Single Solid Motor",
                    dryMassKg = 12.0,
                    propellantMassKg = 28.0,
                    thrustSeaLevelN = 1_450.0,
                    thrustVacuumN = 1_620.0,
                    ispSeaLevelSec = 195.0,
                    ispVacuumSec = 215.0,
                    burnTimeSec = 37.0,
                    diameterM = 0.24,
                    dragCoefficient = 0.42
                ),
                stage2 = null,
                pitchOverStartAltM = 200.0,
                pitchAngleDeg = 85.0,
                enableAtmosphereDrag = true,
                maxSimulationSec = 140.0
            )

            LabTier.HONOURS -> RocketSimulationConfig(
                presetName = "Electron-Class Sounding & Orbital Launcher",
                tier = tier,
                payloadMassKg = 300.0,
                stage1 = RocketStageSpec(
                    name = "Stage 1 · Rutherford Cluster",
                    dryMassKg = 950.0,
                    propellantMassKg = 9_250.0,
                    thrustSeaLevelN = 190_000.0,
                    thrustVacuumN = 224_000.0,
                    ispSeaLevelSec = 295.0,
                    ispVacuumSec = 311.0,
                    burnTimeSec = 126.0,
                    diameterM = 1.2,
                    dragCoefficient = 0.34
                ),
                stage2 = RocketStageSpec(
                    name = "Stage 2 · Vacuum Kick",
                    dryMassKg = 250.0,
                    propellantMassKg = 2_050.0,
                    thrustSeaLevelN = 20_000.0,
                    thrustVacuumN = 25_800.0,
                    ispSeaLevelSec = 260.0,
                    ispVacuumSec = 343.0,
                    burnTimeSec = 265.0,
                    diameterM = 1.2,
                    dragCoefficient = 0.30
                ),
                pitchOverStartAltM = 900.0,
                pitchAngleDeg = 76.0,
                enableAtmosphereDrag = true,
                maxSimulationSec = 430.0
            )

            LabTier.RESEARCH_NASA -> RocketSimulationConfig(
                presetName = "NASA-Grade Two-Stage Heavy Lift (RP-1/LOX)",
                tier = tier,
                payloadMassKg = 14_500.0,
                stage1 = RocketStageSpec(
                    name = "Booster · 9x Kerolox",
                    dryMassKg = 22_200.0,
                    propellantMassKg = 395_700.0,
                    thrustSeaLevelN = 7_607_000.0,
                    thrustVacuumN = 8_227_000.0,
                    ispSeaLevelSec = 282.0,
                    ispVacuumSec = 311.0,
                    burnTimeSec = 162.0,
                    diameterM = 3.7,
                    dragCoefficient = 0.29
                ),
                stage2 = RocketStageSpec(
                    name = "Upper Stage · M-Vac",
                    dryMassKg = 4_000.0,
                    propellantMassKg = 107_500.0,
                    thrustSeaLevelN = 750_000.0,
                    thrustVacuumN = 981_000.0,
                    ispSeaLevelSec = 240.0,
                    ispVacuumSec = 348.0,
                    burnTimeSec = 374.0,
                    diameterM = 3.7,
                    dragCoefficient = 0.25
                ),
                pitchOverStartAltM = 1_200.0,
                pitchAngleDeg = 72.0,
                enableAtmosphereDrag = true,
                maxSimulationSec = 580.0
            )
        }
    }
}

// ==================== CHEMISTRY MODELS ====================

enum class ReactionHazardLevel(val label: String, val badgeColorHex: Long) {
    SAFE("Low Hazard", 0xFF10B981),
    CAUTION("Moderate Caution", 0xFFF59E0B),
    HIGH_EXOTHERMIC("High Exothermic / Gas", 0xFFEF4444)
}

data class ChemicalReactionSpec(
    val id: String,
    val title: String,
    val equation: String,
    val reactantAName: String,
    val reactantBName: String,
    val molarMassAGPerMol: Double,
    val molarMassBGPerMol: Double,
    val stoichA: Double,
    val stoichB: Double,
    val enthalpyKJPerMol: Double, // negative = exothermic, positive = endothermic
    val activationEnergyJPerMol: Double,
    val preExponentialFactor: Double,
    val solutionColorHex: Long,
    val producesGas: Boolean,
    val gasFormula: String,
    val hazardLevel: ReactionHazardLevel,
    val hazardNote: String
)

data class ChemistryTimePoint(
    val timeSec: Double,
    val reactantAConcM: Double,
    val productConcM: Double,
    val tempCelsius: Double
)

data class ChemistrySimulationResult(
    val reaction: ChemicalReactionSpec,
    val molesAInitial: Double,
    val molesBInitial: Double,
    val limitingReagentName: String,
    val maxProductMoles: Double,
    val conversionPercent: Double,
    val deltaHKJ: Double,
    val peakTempCelsius: Double,
    val phEstimate: Double,
    val rateConstantK: Double,
    val gasVolumeLitersAtSTP: Double,
    val hazardTriggered: String?,
    val curve: List<ChemistryTimePoint>
)

object ChemistryPresets {
    val ALL: List<ChemicalReactionSpec> = listOf(
        ChemicalReactionSpec(
            id = "neutralization",
            title = "Acid-Base Titration (HCl + NaOH)",
            equation = "HCl(aq) + NaOH(aq) -> NaCl(aq) + H2O(l)",
            reactantAName = "HCl",
            reactantBName = "NaOH",
            molarMassAGPerMol = 36.46,
            molarMassBGPerMol = 40.00,
            stoichA = 1.0,
            stoichB = 1.0,
            enthalpyKJPerMol = -57.3,
            activationEnergyJPerMol = 22_000.0,
            preExponentialFactor = 1.8e3,
            solutionColorHex = 0xFFEC4899,
            producesGas = false,
            gasFormula = "",
            hazardLevel = ReactionHazardLevel.CAUTION,
            hazardNote = "Corrosive strong acid & base; exothermic neutralization."
        ),
        ChemicalReactionSpec(
            id = "zinc_hcl",
            title = "Metal-Acid Hydrogen Evolution",
            equation = "Zn(s) + 2 HCl(aq) -> ZnCl2(aq) + H2(g)",
            reactantAName = "Zn",
            reactantBName = "HCl",
            molarMassAGPerMol = 65.38,
            molarMassBGPerMol = 36.46,
            stoichA = 1.0,
            stoichB = 2.0,
            enthalpyKJPerMol = -153.9,
            activationEnergyJPerMol = 38_000.0,
            preExponentialFactor = 6.5e5,
            solutionColorHex = 0xFF38BDF8,
            producesGas = true,
            gasFormula = "H2(g)",
            hazardLevel = ReactionHazardLevel.HIGH_EXOTHERMIC,
            hazardNote = "Flammable H2 gas + heat release! Ensure fume hood ventilation."
        ),
        ChemicalReactionSpec(
            id = "cold_pack",
            title = "Endothermic Dissolution (NH4NO3)",
            equation = "NH4NO3(s) + H2O(l) -> NH4+(aq) + NO3-(aq)",
            reactantAName = "NH4NO3",
            reactantBName = "H2O",
            molarMassAGPerMol = 80.04,
            molarMassBGPerMol = 18.015,
            stoichA = 1.0,
            stoichB = 1.0,
            enthalpyKJPerMol = +25.7,
            activationEnergyJPerMol = 18_500.0,
            preExponentialFactor = 4.2e2,
            solutionColorHex = 0xFF60A5FA,
            producesGas = false,
            gasFormula = "",
            hazardLevel = ReactionHazardLevel.SAFE,
            hazardNote = "Endothermic absorption drops solution temperature smoothly."
        ),
        ChemicalReactionSpec(
            id = "haber_bosch",
            title = "Haber-Bosch Equilibrium Reactor",
            equation = "N2(g) + 3 H2(g) <-> 2 NH3(g)",
            reactantAName = "N2",
            reactantBName = "H2",
            molarMassAGPerMol = 28.014,
            molarMassBGPerMol = 2.016,
            stoichA = 1.0,
            stoichB = 3.0,
            enthalpyKJPerMol = -92.4,
            activationEnergyJPerMol = 54_000.0,
            preExponentialFactor = 1.4e7,
            solutionColorHex = 0xFF10B981,
            producesGas = true,
            gasFormula = "NH3(g)",
            hazardLevel = ReactionHazardLevel.HIGH_EXOTHERMIC,
            hazardNote = "High pressure/temperature exothermic catalysis; monitor thermal runaway."
        )
    )
}

// ==================== MATH MODELS ====================

enum class MathSurfacePreset(
    val title: String,
    val formula: String,
    val description: String
) {
    PARABOLOID("Elliptic Paraboloid", "z = 0.45 * (x^2 + y^2) - 1.2", "Convex energy well / optimization bowl"),
    SADDLE("Hyperbolic Saddle", "z = 0.55 * (x^2 - y^2)", "Minimax saddle point & critical gradient"),
    WAVE_RIPPLE("2D Bessel Ripple", "z = 1.2 * cos(2.2 * r) * exp(-0.18 * r)", "Damped cylindrical wave interference"),
    GAUSSIAN_BELL("Bivariate Gaussian", "z = 1.7 * exp(-0.42 * (x^2 + y^2)) - 0.5", "2D normal probability density surface")
}

data class MathSurfaceGrid(
    val preset: MathSurfacePreset,
    val gridResolution: Int,
    val rangeMin: Float,
    val rangeMax: Float,
    val heights: Array<FloatArray>,
    val zMin: Float,
    val zMax: Float,
    val gradientAtOrigin: Pair<Float, Float>,
    val numericVolumeIntegral: Double
)

// ==================== ICT MODELS ====================

enum class LogicGateKind(val label: String, val booleanExpr: String) {
    AND("AND", "Y = A · B"),
    OR("OR", "Y = A + B"),
    XOR("XOR", "Y = A ⊕ B"),
    NAND("NAND", "Y = ¬(A · B)"),
    NOR("NOR", "Y = ¬(A + B)"),
    HALF_ADDER("HALF ADDER", "S = A ⊕ B, C = A · B")
}

data class NetworkNodeMetric(
    val id: String,
    val label: String,
    val xNorm: Float,
    val yNorm: Float
)

data class NetworkLinkMetric(
    val fromId: String,
    val toId: String,
    val latencyMs: Int,
    val congestionFactor: Float
)

data class IctSimulationState(
    val gateKind: LogicGateKind,
    val inputA: Boolean,
    val inputB: Boolean,
    val outputPrimary: Boolean,
    val outputCarry: Boolean,
    val ieeeFloatValue: Float,
    val ieeeBinary32: String,
    val ieeeHex: String,
    val shortestPathNodes: List<String>,
    val totalRttMs: Int,
    val packetLossPct: Double
)

// ==================== PDF / STUDY NOTE EXPORT BRIDGE MODEL ====================

data class LabTelemetryRow(
    val columns: List<String>
)

data class LabExperimentReport(
    val title: String,
    val discipline: LabDiscipline,
    val tier: LabTier,
    val summaryParagraph: String,
    val equationsUsed: List<String>,
    val keyMetrics: List<Pair<String, String>>,
    val tableHeaders: List<String>,
    val tableRows: List<LabTelemetryRow>,
    val graphTitle: String,
    val graphXLabel: String,
    val graphYLabel: String,
    val graphSeriesA: List<Pair<Float, Float>>, // e.g., Altitude or Temp
    val graphSeriesB: List<Pair<Float, Float>> = emptyList(), // e.g., Velocity or Product
    val graphSeriesALabel: String = "Primary",
    val graphSeriesBLabel: String = "Secondary"
) {
    fun formatPlainNoteSummary(): String = buildString {
        appendLine("LAB REPORT: $title")
        appendLine("Discipline: ${discipline.displayName} | Tier: ${tier.displayName}")
        appendLine()
        appendLine(summaryParagraph)
        appendLine()
        appendLine("Key Telemetry:")
        keyMetrics.forEach { (k, v) ->
            appendLine(String.format(Locale.US, "• %s: %s", k, v))
        }
        appendLine()
        appendLine("Governing Equations:")
        equationsUsed.forEach { eq -> appendLine("• $eq") }
    }.trim()
}
