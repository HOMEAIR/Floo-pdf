package com.example.lab.engine

import com.example.lab.models.LabDiscipline
import com.example.lab.models.LabExperimentReport
import com.example.lab.models.LabTelemetryRow
import com.example.lab.models.LabTier
import com.example.lab.models.PhysicalConstants
import com.example.lab.models.RocketParameterSweepPoint
import com.example.lab.models.RocketSimulationConfig
import com.example.lab.models.RocketSimulationResult
import com.example.lab.models.RocketStageSpec
import com.example.lab.models.RocketTelemetrySample
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-Kotlin SI-unit Rocket Propulsion & Trajectory Simulation Engine.
 * Decoupled from Jetpack Compose and runs off the main thread on [Dispatchers.Default].
 */
object RocketSimulationEngine {

    private data class SimState(
        val x: Double,   // Downrange arc distance (m)
        val y: Double,   // Altitude above sea level (m)
        val vx: Double,  // Horizontal velocity component (m/s)
        val vy: Double,  // Vertical velocity component (m/s)
        val m: Double    // Total instantaneous vehicle mass (kg)
    )

    private data class SimDerivative(
        val dx: Double,
        val dy: Double,
        val dvx: Double,
        val dvy: Double,
        val dm: Double
    )

    /**
     * Standard Atmosphere piecewise temperature profile (Kelvin) up to 86 km.
     */
    fun temperatureKelvin(altitudeM: Double): Double {
        val h = altitudeM.coerceAtLeast(0.0)
        return when {
            h < 11_000.0 -> 288.15 - 0.0065 * h
            h < 20_000.0 -> 216.65
            h < 32_000.0 -> 216.65 + 0.0010 * (h - 20_000.0)
            h < 47_000.0 -> 228.65 + 0.0028 * (h - 32_000.0)
            h < 51_000.0 -> 270.65
            h < 71_000.0 -> 270.65 - 0.0028 * (h - 51_000.0)
            h < 86_000.0 -> 214.65 - 0.0020 * (h - 71_000.0)
            else -> 186.87
        }
    }

    /**
     * Exponential atmospheric pressure model (Pascals).
     */
    fun pressurePa(altitudeM: Double): Double {
        val h = altitudeM.coerceAtLeast(0.0)
        if (h > 140_000.0) return 0.0
        return PhysicalConstants.SEA_LEVEL_PRESSURE_PA * exp(-h / PhysicalConstants.ATMOSPHERE_SCALE_HEIGHT_M)
    }

    /**
     * Exponential atmospheric density model (kg / m^3).
     */
    fun densityKgM3(altitudeM: Double): Double {
        val h = altitudeM.coerceAtLeast(0.0)
        if (h > 140_000.0) return 0.0
        return PhysicalConstants.SEA_LEVEL_DENSITY_KG_M3 * exp(-h / PhysicalConstants.ATMOSPHERE_SCALE_HEIGHT_M)
    }

    /**
     * Local speed of sound a = sqrt(gamma * R_air * T) in m/s.
     */
    fun speedOfSound(altitudeM: Double): Double {
        val tempK = temperatureKelvin(altitudeM)
        return sqrt(PhysicalConstants.GAMMA_AIR * PhysicalConstants.R_SPECIFIC_AIR * tempK)
    }

    /**
     * Inverse-square Newtonian gravity g(h) = mu / (R_earth + h)^2.
     */
    fun gravityAtAlt(altitudeM: Double): Double {
        val r = PhysicalConstants.EARTH_RADIUS_M + altitudeM.coerceAtLeast(0.0)
        return PhysicalConstants.MU_EARTH / (r * r)
    }

    /**
     * Ambient-pressure-interpolated specific impulse (s).
     */
    fun ispAtAlt(ispSL: Double, ispVac: Double, altitudeM: Double): Double {
        val pRatio = (pressurePa(altitudeM) / PhysicalConstants.SEA_LEVEL_PRESSURE_PA).coerceIn(0.0, 1.0)
        return ispVac - (ispVac - ispSL) * pRatio
    }

    /**
     * Ambient-pressure-interpolated thrust (N).
     */
    fun thrustAtAlt(thrustSL: Double, thrustVac: Double, altitudeM: Double): Double {
        val pRatio = (pressurePa(altitudeM) / PhysicalConstants.SEA_LEVEL_PRESSURE_PA).coerceIn(0.0, 1.0)
        return thrustVac - (thrustVac - thrustSL) * pRatio
    }

    /**
     * Drag coefficient with transonic wave-drag rise near Mach 1 for Honours & Research tiers.
     */
    fun effectiveCd(baseCd: Double, mach: Double, tier: LabTier): Double {
        if (tier == LabTier.FOUNDATIONAL) return baseCd
        val transonicBump = 0.85 * exp(-((mach - 1.05) / 0.38).pow(2.0))
        val supersonicDecay = if (mach > 1.35) -0.06 * min(1.0, (mach - 1.35) / 3.0) else 0.0
        return (baseCd * (1.0 + transonicBump + supersonicDecay)).coerceAtLeast(0.15)
    }

    /**
     * Computes ideal Tsiolkovsky vacuum Delta-V: sum(g0 * Isp_vac * ln(m0 / mf)).
     */
    fun computeTheoreticalDeltaV(config: RocketSimulationConfig): Double {
        var totalDv = 0.0
        val s1 = config.stage1
        val s2 = config.stage2
        val stage2Wet = s2?.let { it.dryMassKg + it.propellantMassKg } ?: 0.0

        val s1Initial = config.payloadMassKg + stage2Wet + s1.dryMassKg + s1.propellantMassKg
        val s1Final = config.payloadMassKg + stage2Wet + s1.dryMassKg
        if (s1Final > 0.0 && s1Initial > s1Final) {
            totalDv += PhysicalConstants.G0_STANDARD * s1.ispVacuumSec * ln(s1Initial / s1Final)
        }

        if (s2 != null) {
            val s2Initial = config.payloadMassKg + s2.dryMassKg + s2.propellantMassKg
            val s2Final = config.payloadMassKg + s2.dryMassKg
            if (s2Final > 0.0 && s2Initial > s2Final) {
                totalDv += PhysicalConstants.G0_STANDARD * s2.ispVacuumSec * ln(s2Initial / s2Final)
            }
        }
        return totalDv
    }

    /**
     * Runs the full multi-stage launch simulation on [Dispatchers.Default].
     */
    suspend fun simulate(
        config: RocketSimulationConfig,
        lowRamMode: Boolean = false
    ): RocketSimulationResult = withContext(Dispatchers.Default) {
        val core = runTrajectoryCore(
            config = config,
            lowRamMode = lowRamMode,
            includeSweep = config.tier == LabTier.RESEARCH_NASA && !lowRamMode
        )
        core
    }

    private fun runTrajectoryCore(
        config: RocketSimulationConfig,
        lowRamMode: Boolean,
        includeSweep: Boolean
    ): RocketSimulationResult {
        val s1 = config.stage1
        val s2 = config.stage2
        val s1BurnEnd = s1.burnTimeSec.coerceAtLeast(0.5)
        val s2BurnEnd = if (s2 != null) s1BurnEnd + s2.burnTimeSec.coerceAtLeast(0.5) else s1BurnEnd

        val stage2WetMass = s2?.let { it.dryMassKg + it.propellantMassKg } ?: 0.0
        var state = SimState(
            x = 0.0,
            y = 0.0,
            vx = 0.0,
            vy = 0.0,
            m = config.payloadMassKg + stage2WetMass + s1.dryMassKg + s1.propellantMassKg
        )

        var t = 0.0
        var dt = when (config.tier) {
            LabTier.FOUNDATIONAL -> if (lowRamMode) 0.5 else 0.25
            LabTier.HONOURS -> if (lowRamMode) 0.4 else 0.2
            LabTier.RESEARCH_NASA -> if (lowRamMode) 0.35 else 0.15
        }

        var stage1Separated = false
        var stage1SepTime: Double? = null
        var achievedDeltaV = 0.0
        var maxAlt = 0.0
        var maxSpeed = 0.0
        var maxQ = 0.0
        var maxQTime = 0.0
        var maxMach = 0.0
        var maxAccelG = 0.0
        var burnOutTime = s2BurnEnd

        val telemetry = ArrayList<RocketTelemetrySample>(if (lowRamMode) 160 else 360)
        val sampleMinGapSec = if (lowRamMode) 1.5 else 0.6
        var nextRecordT = 0.0

        fun activeStageAt(timeSec: Double): Pair<Int, RocketStageSpec?> {
            return when {
                timeSec < s1BurnEnd -> 1 to s1
                s2 != null && timeSec < s2BurnEnd -> 2 to s2
                else -> 0 to null
            }
        }

        fun pitchAngleRad(s: SimState, timeSec: Double): Double {
            if (s.y < config.pitchOverStartAltM) return PI * 0.5
            val targetRad = Math.toRadians(config.pitchAngleDeg.coerceIn(25.0, 90.0))
            val speed = hypot(s.vx, s.vy)
            return if (s.y > 18_000.0 && speed > 180.0 && config.tier != LabTier.FOUNDATIONAL) {
                // Smooth gravity-turn blend toward velocity vector
                val prograde = atan2(s.vy.coerceAtLeast(0.0), s.vx.coerceAtLeast(1.0))
                val blend = ((s.y - 18_000.0) / 35_000.0).coerceIn(0.0, 0.72)
                targetRad * (1.0 - blend) + prograde * blend
            } else {
                val ramp = ((s.y - config.pitchOverStartAltM) / 2_500.0).coerceIn(0.0, 1.0)
                (PI * 0.5) * (1.0 - ramp) + targetRad * ramp
            }
        }

        fun derivatives(s: SimState, timeSec: Double): SimDerivative {
            val (stageIdx, stageSpec) = activeStageAt(timeSec)
            val alt = max(0.0, s.y)
            val speed = hypot(s.vx, s.vy)
            val thrust = if (stageSpec != null) {
                thrustAtAlt(stageSpec.thrustSeaLevelN, stageSpec.thrustVacuumN, alt)
            } else 0.0
            val ispEff = if (stageSpec != null) {
                ispAtAlt(stageSpec.ispSeaLevelSec, stageSpec.ispVacuumSec, alt)
            } else 1.0
            val massFlow = if (stageSpec != null && ispEff > 1.0) {
                thrust / (ispEff * PhysicalConstants.G0_STANDARD)
            } else 0.0

            val pitchRad = pitchAngleRad(s, timeSec)
            val tx = thrust * cos(pitchRad)
            val ty = thrust * sin(pitchRad)

            var dragX = 0.0
            var dragY = 0.0
            if (config.enableAtmosphereDrag && speed > 0.01) {
                val rho = densityKgM3(alt)
                val q = 0.5 * rho * speed * speed
                val mach = speed / speedOfSound(alt).coerceAtLeast(1.0)
                val refStage = stageSpec ?: s2 ?: s1
                val cd = effectiveCd(refStage.dragCoefficient, mach, config.tier)
                val dragMag = q * cd * refStage.crossSectionAreaM2
                dragX = dragMag * (s.vx / speed)
                dragY = dragMag * (s.vy / speed)
            }

            val g = gravityAtAlt(alt)
            val safeMass = s.m.coerceAtLeast(config.payloadMassKg.coerceAtLeast(1.0))
            // Earth curvature centrifugal relief in orbital/sub-orbital flight
            val centrifugalRelief = if (config.tier != LabTier.FOUNDATIONAL) {
                (s.vx * s.vx) / (PhysicalConstants.EARTH_RADIUS_M + alt)
            } else 0.0

            val ax = (tx - dragX) / safeMass
            val ay = ((ty - dragY) / safeMass) - g + centrifugalRelief
            return SimDerivative(
                dx = s.vx,
                dy = s.vy,
                dvx = ax,
                dvy = ay,
                dm = -massFlow
            )
        }

        fun stepEuler(s: SimState, timeSec: Double, h: Double): SimState {
            val k1 = derivatives(s, timeSec)
            return SimState(
                x = s.x + k1.dx * h,
                y = s.y + k1.dy * h,
                vx = s.vx + k1.dvx * h,
                vy = s.vy + k1.dvy * h,
                m = max(config.payloadMassKg, s.m + k1.dm * h)
            )
        }

        fun stepRk4(s: SimState, timeSec: Double, h: Double): SimState {
            val k1 = derivatives(s, timeSec)
            val s2State = SimState(
                s.x + 0.5 * h * k1.dx,
                s.y + 0.5 * h * k1.dy,
                s.vx + 0.5 * h * k1.dvx,
                s.vy + 0.5 * h * k1.dvy,
                max(config.payloadMassKg, s.m + 0.5 * h * k1.dm)
            )
            val k2 = derivatives(s2State, timeSec + 0.5 * h)
            val s3State = SimState(
                s.x + 0.5 * h * k2.dx,
                s.y + 0.5 * h * k2.dy,
                s.vx + 0.5 * h * k2.dvx,
                s.vy + 0.5 * h * k2.dvy,
                max(config.payloadMassKg, s.m + 0.5 * h * k2.dm)
            )
            val k3 = derivatives(s3State, timeSec + 0.5 * h)
            val s4State = SimState(
                s.x + h * k3.dx,
                s.y + h * k3.dy,
                s.vx + h * k3.dvx,
                s.vy + h * k3.dvy,
                max(config.payloadMassKg, s.m + h * k3.dm)
            )
            val k4 = derivatives(s4State, timeSec + h)

            val h6 = h / 6.0
            return SimState(
                x = s.x + h6 * (k1.dx + 2.0 * k2.dx + 2.0 * k3.dx + k4.dx),
                y = s.y + h6 * (k1.dy + 2.0 * k2.dy + 2.0 * k3.dy + k4.dy),
                vx = s.vx + h6 * (k1.dvx + 2.0 * k2.dvx + 2.0 * k3.dvx + k4.dvx),
                vy = s.vy + h6 * (k1.dvy + 2.0 * k2.dvy + 2.0 * k3.dvy + k4.dvy),
                m = max(config.payloadMassKg, s.m + h6 * (k1.dm + 2.0 * k2.dm + 2.0 * k3.dm + k4.dm))
            )
        }

        fun recordSample(s: SimState, timeSec: Double) {
            val (stageIdx, stageSpec) = activeStageAt(timeSec)
            val alt = max(0.0, s.y)
            val speed = hypot(s.vx, s.vy)
            val rho = densityKgM3(alt)
            val dynQ = 0.5 * rho * speed * speed
            val mach = speed / speedOfSound(alt).coerceAtLeast(1.0)
            val thrust = if (stageSpec != null) {
                thrustAtAlt(stageSpec.thrustSeaLevelN, stageSpec.thrustVacuumN, alt)
            } else 0.0
            val ispEff = if (stageSpec != null) {
                ispAtAlt(stageSpec.ispSeaLevelSec, stageSpec.ispVacuumSec, alt)
            } else 0.0
            val massFlow = if (stageSpec != null && ispEff > 1.0) {
                thrust / (ispEff * PhysicalConstants.G0_STANDARD)
            } else 0.0
            val refStage = stageSpec ?: s2 ?: s1
            val drag = if (config.enableAtmosphereDrag) {
                dynQ * effectiveCd(refStage.dragCoefficient, mach, config.tier) * refStage.crossSectionAreaM2
            } else 0.0
            val d = derivatives(s, timeSec)
            val accelMag = hypot(d.dvx, d.dvy + gravityAtAlt(alt)) / PhysicalConstants.G0_STANDARD

            telemetry.add(
                RocketTelemetrySample(
                    timeSec = timeSec,
                    downrangeX_m = s.x,
                    altitudeY_m = alt,
                    vx_mPerSec = s.vx,
                    vy_mPerSec = s.vy,
                    speedMPerSec = speed,
                    massKg = s.m,
                    thrustN = thrust,
                    dragN = drag,
                    dynamicPressurePa = dynQ,
                    machNumber = mach,
                    accelG = accelMag,
                    ispEffectiveSec = ispEff,
                    massFlowKgPerSec = massFlow,
                    activeStageIndex = stageIdx,
                    pitchDegFromHorizon = Math.toDegrees(pitchAngleRad(s, timeSec))
                )
            )
        }

        recordSample(state, 0.0)
        nextRecordT = sampleMinGapSec

        var safetyCounter = 0
        while (t < config.maxSimulationSec && safetyCounter < 12_000) {
            safetyCounter++

            // Stage 1 separation event at booster burnout when Stage 2 exists
            if (!stage1Separated && s2 != null && t >= s1BurnEnd) {
                stage1Separated = true
                stage1SepTime = t
                val remainingS2AndPayload = config.payloadMassKg + s2.dryMassKg + s2.propellantMassKg
                state = state.copy(m = min(state.m, remainingS2AndPayload).coerceAtLeast(config.payloadMassKg + s2.dryMassKg))
            }

            // Clamp step across exact staging / burnout events
            val nextEvent = when {
                t < s1BurnEnd -> s1BurnEnd
                s2 != null && t < s2BurnEnd -> s2BurnEnd
                else -> config.maxSimulationSec
            }
            var stepH = min(dt, nextEvent - t).coerceAtLeast(0.02)

            val prevM = state.m
            val nextState = when (config.tier) {
                LabTier.FOUNDATIONAL -> stepEuler(state, t, stepH)
                LabTier.HONOURS -> stepRk4(state, t, stepH)
                LabTier.RESEARCH_NASA -> {
                    // Adaptive step-doubling RK4 for aerospace-grade error bound
                    val full = stepRk4(state, t, stepH)
                    val half1 = stepRk4(state, t, stepH * 0.5)
                    val half2 = stepRk4(half1, t + stepH * 0.5, stepH * 0.5)
                    val posErr = hypot(half2.x - full.x, half2.y - full.y)
                    val velErr = hypot(half2.vx - full.vx, half2.vy - full.vy)
                    val err = max(posErr * 0.05, velErr)
                    if (err > 0.25 && stepH > 0.05) {
                        dt = (stepH * 0.6).coerceAtLeast(0.05)
                        stepH = dt
                        stepRk4(state, t, stepH)
                    } else {
                        if (err < 0.02) {
                            dt = (stepH * 1.25).coerceAtMost(if (lowRamMode) 0.5 else 0.3)
                        }
                        half2
                    }
                }
            }

            // Accumulate vacuum-equivalent Delta-V generated while burning
            val (_, activeStg) = activeStageAt(t)
            if (activeStg != null && prevM > nextState.m && nextState.m > 0.0) {
                val isp = ispAtAlt(activeStg.ispSeaLevelSec, activeStg.ispVacuumSec, max(0.0, state.y))
                achievedDeltaV += PhysicalConstants.G0_STANDARD * isp * ln(prevM / nextState.m)
            }

            state = nextState
            t += stepH

            val alt = state.y
            val speed = hypot(state.vx, state.vy)
            val dynQ = 0.5 * densityKgM3(alt) * speed * speed
            val mach = speed / speedOfSound(alt).coerceAtLeast(1.0)
            val dNow = derivatives(state, t)
            val accelG = hypot(dNow.dvx, dNow.dvy + gravityAtAlt(alt)) / PhysicalConstants.G0_STANDARD

            if (alt > maxAlt) maxAlt = alt
            if (speed > maxSpeed) maxSpeed = speed
            if (dynQ > maxQ) {
                maxQ = dynQ
                maxQTime = t
            }
            if (mach > maxMach) maxMach = mach
            if (accelG > maxAccelG) maxAccelG = accelG

            if (t >= nextRecordT) {
                recordSample(state, t)
                nextRecordT = t + sampleMinGapSec
            }

            // Stop simulation once vehicle returns to ground after liftoff
            if (t > 2.5 && state.y <= 0.0 && state.vy < 0.0) {
                state = state.copy(y = 0.0, vy = 0.0, vx = 0.0)
                recordSample(state, t)
                break
            }
        }

        if (telemetry.lastOrNull()?.timeSec != t) {
            recordSample(state, t)
        }

        val sweepPoints = if (includeSweep) {
            listOf(52.0, 62.0, 72.0, 80.0, 88.0).map { angle ->
                val sweepCfg = config.copy(pitchAngleDeg = angle)
                val sweepRes = runTrajectoryCore(sweepCfg, lowRamMode = true, includeSweep = false)
                RocketParameterSweepPoint(
                    paramValue = angle,
                    peakAltitudeKm = sweepRes.apogeeAltitudeM / 1_000.0,
                    peakSpeedMPerSec = sweepRes.maxSpeedMPerSec
                )
            }
        } else {
            emptyList()
        }

        val solverLabel = when (config.tier) {
            LabTier.FOUNDATIONAL -> "Euler Fixed-Step (1st Order)"
            LabTier.HONOURS -> "Classical RK4 (4th Order)"
            LabTier.RESEARCH_NASA -> "Adaptive RK4 Step-Doubling + Mach Wave Drag"
        }

        return RocketSimulationResult(
            config = config,
            solverLabel = solverLabel,
            telemetry = telemetry,
            theoreticalDeltaVMps = computeTheoreticalDeltaV(config),
            achievedDeltaVMps = achievedDeltaV,
            apogeeAltitudeM = maxAlt,
            maxSpeedMPerSec = maxSpeed,
            maxQPa = maxQ,
            maxQTimeSec = maxQTime,
            maxMach = maxMach,
            maxAccelG = maxAccelG,
            downrangeDistanceM = state.x,
            stage1SepTimeSec = stage1SepTime,
            burnOutTimeSec = burnOutTime,
            reachedSpaceKarmanLine = maxAlt >= 100_000.0,
            pitchSweepCurve = sweepPoints
        )
    }

    /**
     * Converts a completed rocket trajectory run into a structured PDF/Note Lab Report.
     */
    fun buildRocketLabReport(result: RocketSimulationResult): LabExperimentReport {
        val sampleStep = max(1, result.telemetry.size / 10)
        val tableRows = result.telemetry
            .filterIndexed { index, _ -> index % sampleStep == 0 || index == result.telemetry.lastIndex }
            .take(12)
            .map { s ->
                LabTelemetryRow(
                    listOf(
                        String.format(Locale.US, "%.1fs", s.timeSec),
                        String.format(Locale.US, "%.2f km", s.altitudeY_m / 1000.0),
                        String.format(Locale.US, "%.0f m/s", s.speedMPerSec),
                        String.format(Locale.US, "%.2f M", s.machNumber),
                        String.format(Locale.US, "%.1f kPa", s.dynamicPressurePa / 1000.0),
                        String.format(Locale.US, "%.1fg", s.accelG)
                    )
                )
            }

        val altSeries = result.telemetry.map { it.timeSec.toFloat() to (it.altitudeY_m / 1000.0).toFloat() }
        val speedSeries = result.telemetry.map { it.timeSec.toFloat() to (it.speedMPerSec / 100.0).toFloat() }

        return LabExperimentReport(
            title = "Rocket Flight Report: ${result.config.presetName}",
            discipline = LabDiscipline.PHYSICS,
            tier = result.config.tier,
            summaryParagraph = "Simulated multi-stage atmospheric ascent using ${result.solverLabel}. " +
                "Vehicle achieved peak altitude of ${String.format(Locale.US, "%.2f km", result.apogeeAltitudeM / 1000.0)} " +
                "and maximum velocity ${String.format(Locale.US, "%.0f m/s", result.maxSpeedMPerSec)} " +
                "(Mach ${String.format(Locale.US, "%.2f", result.maxMach)}). " +
                if (result.reachedSpaceKarmanLine) "Karman Line (100 km) exceeded." else "Sub-Karman atmospheric trajectory.",
            equationsUsed = listOf(
                "Tsiolkovsky: dv = g0 * Isp * ln(m0 / mf)",
                "Aerodynamic Drag: F_d = 0.5 * rho(h) * v^2 * C_d(M) * A",
                "Gravity & Centrifugal Relief: a_y = (T_y - D_y)/m - mu/(R_E+h)^2 + v_x^2/(R_E+h)",
                "Thrust & Isp Interpolation: Isp(h) = Isp_vac - (Isp_vac - Isp_SL) * (P(h)/P0)"
            ),
            keyMetrics = listOf(
                "Solver" to result.solverLabel,
                "Ideal Delta-V" to String.format(Locale.US, "%.0f m/s", result.theoreticalDeltaVMps),
                "Achieved Delta-V" to String.format(Locale.US, "%.0f m/s", result.achievedDeltaVMps),
                "Apogee Altitude" to String.format(Locale.US, "%.2f km", result.apogeeAltitudeM / 1000.0),
                "Max Speed / Mach" to String.format(Locale.US, "%.0f m/s (M %.2f)", result.maxSpeedMPerSec, result.maxMach),
                "Max-Q Pressure" to String.format(Locale.US, "%.1f kPa @ %.1fs", result.maxQPa / 1000.0, result.maxQTimeSec),
                "Peak Acceleration" to String.format(Locale.US, "%.2f g", result.maxAccelG),
                "Downrange Distance" to String.format(Locale.US, "%.2f km", result.downrangeDistanceM / 1000.0)
            ),
            tableHeaders = listOf("Time", "Alt", "Speed", "Mach", "Dyn-Q", "Accel"),
            tableRows = tableRows,
            graphTitle = "Ascent Altitude (km) & Speed (x100 m/s) vs Time",
            graphXLabel = "Mission Time (s)",
            graphYLabel = "Alt (km) / Vel (100 m/s)",
            graphSeriesA = altSeries,
            graphSeriesB = speedSeries,
            graphSeriesALabel = "Altitude (km)",
            graphSeriesBLabel = "Speed (x100 m/s)"
        )
    }
}
