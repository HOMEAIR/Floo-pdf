package com.example.lab.engine

import com.example.lab.models.ChemicalReactionSpec
import com.example.lab.models.ChemistrySimulationResult
import com.example.lab.models.ChemistryTimePoint
import com.example.lab.models.IctSimulationState
import com.example.lab.models.LabDiscipline
import com.example.lab.models.LabExperimentReport
import com.example.lab.models.LabTelemetryRow
import com.example.lab.models.LabTier
import com.example.lab.models.LogicGateKind
import com.example.lab.models.MathSurfaceGrid
import com.example.lab.models.MathSurfacePreset
import com.example.lab.models.NetworkLinkMetric
import com.example.lab.models.NetworkNodeMetric
import com.example.lab.models.PhysicalConstants
import com.example.lab.models.ReactionHazardLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min

/**
 * Pure-Kotlin background simulation engines for Chemistry, 3D Math Calculus, and ICT Systems.
 * All heavy numerical evaluations run on [Dispatchers.Default] decoupled from UI & 3D rendering.
 */
object StemLabsEngine {

    // ==================== CHEMISTRY ENGINE ====================

    /**
     * Simulates chemical stoichiometry, limiting reagent, Arrhenius kinetics,
     * enthalpy calorimetry, pH estimate, STP gas evolution, and hazard warnings.
     */
    suspend fun simulateReaction(
        spec: ChemicalReactionSpec,
        gramsA: Double,
        gramsB: Double,
        initialTempC: Double,
        solutionVolumeL: Double,
        tier: LabTier,
        lowRamMode: Boolean = false
    ): ChemistrySimulationResult = withContext(Dispatchers.Default) {
        val safeGramsA = gramsA.coerceAtLeast(0.1)
        val safeGramsB = gramsB.coerceAtLeast(0.1)
        val safeVolL = solutionVolumeL.coerceIn(0.05, 10.0)

        val molesA = safeGramsA / spec.molarMassAGPerMol
        val molesB = safeGramsB / spec.molarMassBGPerMol

        val extentA = molesA / spec.stoichA
        val extentB = molesB / spec.stoichB
        val limitingExtent = min(extentA, extentB)
        val limitingName = if (extentA <= extentB) spec.reactantAName else spec.reactantBName

        val tempKelvin = initialTempC + 273.15
        // Arrhenius equation: k(T) = A * exp(-Ea / (R * T))
        val rateK = spec.preExponentialFactor * exp(
            -spec.activationEnergyJPerMol / (PhysicalConstants.R_GAS_CONSTANT * tempKelvin)
        )
        // Effective apparent 1st-order kinetic relaxation rate for 60s reactor window
        val effectiveRatePerSec = (rateK * 0.08 + 0.035).coerceIn(0.02, 0.35)

        // Total enthalpy change Q_rxn = extent * deltaH (kJ)
        val deltaHKJ = limitingExtent * spec.enthalpyKJPerMol
        // Specific heat capacity of aqueous/reactor medium ~ 4.184 J/(g*K)
        val thermalMassGrams = safeVolL * 1_000.0 + safeGramsA + safeGramsB
        val deltaTempC = (-deltaHKJ * 1_000.0) / (thermalMassGrams * 4.184)
        val finalEquilibriumTemp = (initialTempC + deltaTempC).coerceIn(-25.0, 420.0)

        val steps = if (lowRamMode) 20 else when (tier) {
            LabTier.FOUNDATIONAL -> 30
            LabTier.HONOURS -> 45
            LabTier.RESEARCH_NASA -> 60
        }
        val totalTimeSec = 60.0
        val initialConcA = molesA / safeVolL
        val reactedConc = (limitingExtent * spec.stoichA) / safeVolL

        val curve = ArrayList<ChemistryTimePoint>(steps + 1)
        var peakTemp = initialTempC
        for (i in 0..steps) {
            val t = (i.toDouble() / steps) * totalTimeSec
            val fractionComplete = 1.0 - exp(-effectiveRatePerSec * t)
            val concA = (initialConcA - reactedConc * fractionComplete).coerceAtLeast(0.0)
            val prodConc = (limitingExtent / safeVolL) * fractionComplete
            val tempNow = initialTempC + deltaTempC * fractionComplete
            if (tempNow > peakTemp) peakTemp = tempNow
            if (deltaTempC < 0.0 && tempNow < peakTemp) {
                // Track extremum smoothly; final peak reflects maximum excursion for exothermic
            }
            curve.add(
                ChemistryTimePoint(
                    timeSec = t,
                    reactantAConcM = concA,
                    productConcM = prodConc,
                    tempCelsius = tempNow
                )
            )
        }
        val extremeTemp = if (deltaTempC >= 0.0) {
            curve.maxOfOrNull { it.tempCelsius } ?: finalEquilibriumTemp
        } else {
            curve.minOfOrNull { it.tempCelsius } ?: finalEquilibriumTemp
        }

        val conversionPct = ((1.0 - exp(-effectiveRatePerSec * totalTimeSec)) * 100.0).coerceIn(0.0, 100.0)
        val gasVolumeL = if (spec.producesGas) {
            // Ideal gas molar volume at STP (22.414 L/mol) scaled for gas stoichiometry
            val gasStoich = if (spec.id == "haber_bosch") 2.0 else 1.0
            limitingExtent * gasStoich * (conversionPct / 100.0) * 22.414
        } else 0.0

        val phEstimate = when (spec.id) {
            "neutralization" -> {
                val excessH = (molesA - molesB) / safeVolL
                when {
                    abs(excessH) < 1e-6 -> 7.0
                    excessH > 0.0 -> (-log10(excessH.coerceIn(1e-7, 10.0))).coerceIn(0.0, 6.99)
                    else -> (14.0 + log10((-excessH).coerceIn(1e-7, 10.0))).coerceIn(7.01, 14.0)
                }
            }
            "zinc_hcl" -> {
                val remainingAcid = (molesB - 2.0 * limitingExtent).coerceAtLeast(1e-6) / safeVolL
                (-log10(remainingAcid.coerceIn(1e-7, 10.0))).coerceIn(0.2, 6.9)
            }
            else -> 7.0
        }

        val hazardMsg = when {
            spec.hazardLevel == ReactionHazardLevel.HIGH_EXOTHERMIC && (extremeTemp > 65.0 || gasVolumeL > 2.0) ->
                "ALERT: Peak ${String.format(Locale.US, "%.1f°C", extremeTemp)}, gas ${String.format(Locale.US, "%.2f L", gasVolumeL)} ${spec.gasFormula} — Use ventilation!"
            extremeTemp > 85.0 ->
                "THERMAL WARNING: Solution approaching boiling threshold (${String.format(Locale.US, "%.1f°C", extremeTemp)})."
            else -> null
        }

        ChemistrySimulationResult(
            reaction = spec,
            molesAInitial = molesA,
            molesBInitial = molesB,
            limitingReagentName = limitingName,
            maxProductMoles = limitingExtent,
            conversionPercent = conversionPct,
            deltaHKJ = deltaHKJ,
            peakTempCelsius = extremeTemp,
            phEstimate = phEstimate,
            rateConstantK = rateK,
            gasVolumeLitersAtSTP = gasVolumeL,
            hazardTriggered = hazardMsg,
            curve = curve
        )
    }

    fun buildChemistryReport(result: ChemistrySimulationResult): LabExperimentReport {
        val sampleStep = max(1, result.curve.size / 10)
        val rows = result.curve
            .filterIndexed { i, _ -> i % sampleStep == 0 || i == result.curve.lastIndex }
            .take(10)
            .map { pt ->
                LabTelemetryRow(
                    listOf(
                        String.format(Locale.US, "%.1fs", pt.timeSec),
                        String.format(Locale.US, "%.3f M", pt.reactantAConcM),
                        String.format(Locale.US, "%.3f M", pt.productConcM),
                        String.format(Locale.US, "%.2f °C", pt.tempCelsius)
                    )
                )
            }

        return LabExperimentReport(
            title = "Chemistry Reactor: ${result.reaction.title}",
            discipline = LabDiscipline.CHEMISTRY,
            tier = LabTier.HONOURS,
            summaryParagraph = "Reaction ${result.reaction.equation} executed with limiting reagent " +
                "${result.limitingReagentName} (${String.format(Locale.US, "%.3f mol", result.maxProductMoles)} theoretical extent). " +
                "Enthalpy shift deltaH = ${String.format(Locale.US, "%.2f kJ", result.deltaHKJ)}, peak temperature ${String.format(Locale.US, "%.1f °C", result.peakTempCelsius)}.",
            equationsUsed = listOf(
                "Arrhenius Kinetics: k = A * exp(-Ea / (R * T))",
                "Calorimetry: Q = -n_lim * deltaH = m * c * deltaT",
                "Ideal Gas Evolution: V = n * R * T / P (22.414 L/mol at STP)"
            ),
            keyMetrics = listOf(
                "Equation" to result.reaction.equation,
                "Limiting Reagent" to result.limitingReagentName,
                "Theoretical Yield" to String.format(Locale.US, "%.3f mol (%.1f%%)", result.maxProductMoles, result.conversionPercent),
                "Delta H" to String.format(Locale.US, "%.2f kJ", result.deltaHKJ),
                "Peak Temp" to String.format(Locale.US, "%.2f °C", result.peakTempCelsius),
                "Estimated pH" to String.format(Locale.US, "%.2f", result.phEstimate),
                "Rate Constant k" to String.format(Locale.US, "%.3e", result.rateConstantK),
                "Gas Volume (STP)" to String.format(Locale.US, "%.2f L", result.gasVolumeLitersAtSTP)
            ),
            tableHeaders = listOf("Time", "[Reactant A]", "[Product]", "Temp"),
            tableRows = rows,
            graphTitle = "Concentration (M) & Temperature (°C) Profile",
            graphXLabel = "Time (s)",
            graphYLabel = "Product (M) / Temp (°C)",
            graphSeriesA = result.curve.map { it.timeSec.toFloat() to it.tempCelsius.toFloat() },
            graphSeriesB = result.curve.map { it.timeSec.toFloat() to it.productConcM.toFloat() },
            graphSeriesALabel = "Temp (°C)",
            graphSeriesBLabel = "[Product] (M)"
        )
    }

    // ==================== MATH 3D SURFACE & CALCULUS ENGINE ====================

    suspend fun evaluateSurfaceGrid(
        preset: MathSurfacePreset,
        amplitudeScale: Float,
        frequencyScale: Float,
        tier: LabTier,
        lowRamMode: Boolean = false
    ): MathSurfaceGrid = withContext(Dispatchers.Default) {
        val n = when {
            lowRamMode -> 15
            tier == LabTier.FOUNDATIONAL -> 19
            tier == LabTier.HONOURS -> 23
            else -> 29
        }
        val minCoord = -3.2f
        val maxCoord = 3.2f
        val step = (maxCoord - minCoord) / (n - 1)

        fun evalZ(x: Float, y: Float): Float {
            val sx = x * frequencyScale
            val sy = y * frequencyScale
            val raw = when (preset) {
                MathSurfacePreset.PARABOLOID -> 0.38f * (sx * sx + sy * sy) - 1.2f
                MathSurfacePreset.SADDLE -> 0.46f * (sx * sx - sy * sy)
                MathSurfacePreset.WAVE_RIPPLE -> {
                    val r = hypot(sx, sy)
                    1.25f * cos(2.2f * r) * exp(-0.18f * r)
                }
                MathSurfacePreset.GAUSSIAN_BELL -> {
                    1.75f * exp(-0.42f * (sx * sx + sy * sy)) - 0.45f
                }
            }
            return raw * amplitudeScale
        }

        val heights = Array(n) { FloatArray(n) }
        var zMin = Float.POSITIVE_INFINITY
        var zMax = Float.NEGATIVE_INFINITY
        var integralSum = 0.0
        val cellArea = (step * step).toDouble()

        for (i in 0 until n) {
            val x = minCoord + i * step
            for (j in 0 until n) {
                val y = minCoord + j * step
                val z = evalZ(x, y)
                heights[i][j] = z
                if (z < zMin) zMin = z
                if (z > zMax) zMax = z
                integralSum += z * cellArea
            }
        }

        val eps = 0.01f
        val dzDx = (evalZ(eps, 0f) - evalZ(-eps, 0f)) / (2f * eps)
        val dzDy = (evalZ(0f, eps) - evalZ(0f, -eps)) / (2f * eps)

        MathSurfaceGrid(
            preset = preset,
            gridResolution = n,
            rangeMin = minCoord,
            rangeMax = maxCoord,
            heights = heights,
            zMin = zMin,
            zMax = zMax,
            gradientAtOrigin = dzDx to dzDy,
            numericVolumeIntegral = integralSum
        )
    }

    fun buildMathReport(
        grid: MathSurfaceGrid,
        tier: LabTier,
        amplitude: Float,
        frequency: Float
    ): LabExperimentReport {
        val mid = grid.gridResolution / 2
        val sliceRows = (0 until grid.gridResolution step max(1, grid.gridResolution / 8))
            .take(8)
            .map { idx ->
                val xVal = grid.rangeMin + idx * ((grid.rangeMax - grid.rangeMin) / (grid.gridResolution - 1))
                val zCenter = grid.heights[idx][mid]
                LabTelemetryRow(
                    listOf(
                        String.format(Locale.US, "%.2f", xVal),
                        "0.00",
                        String.format(Locale.US, "%.3f", zCenter)
                    )
                )
            }
        val sliceSeries = (0 until grid.gridResolution).map { idx ->
            val xVal = grid.rangeMin + idx * ((grid.rangeMax - grid.rangeMin) / (grid.gridResolution - 1))
            xVal to grid.heights[idx][mid]
        }

        return LabExperimentReport(
            title = "3D Surface Analysis: ${grid.preset.title}",
            discipline = LabDiscipline.MATH,
            tier = tier,
            summaryParagraph = "${grid.preset.description}. Evaluated over [${grid.rangeMin}, ${grid.rangeMax}]^2 " +
                "at ${grid.gridResolution}x${grid.gridResolution} mesh resolution (Amplitude ${String.format(Locale.US, "%.2f", amplitude)}, " +
                "Freq ${String.format(Locale.US, "%.2f", frequency)}). Numeric Riemann volume integral = ${String.format(Locale.US, "%.3f", grid.numericVolumeIntegral)}.",
            equationsUsed = listOf(
                grid.preset.formula,
                "Gradient: grad(f) = (df/dx, df/dy)",
                "2D Numeric Integral: V = sum_i sum_j f(x_i, y_j) * dx * dy"
            ),
            keyMetrics = listOf(
                "Surface" to grid.preset.title,
                "Resolution" to "${grid.gridResolution} x ${grid.gridResolution}",
                "Z Min / Max" to String.format(Locale.US, "%.3f / %.3f", grid.zMin, grid.zMax),
                "Origin Gradient" to String.format(Locale.US, "(%.3f, %.3f)", grid.gradientAtOrigin.first, grid.gradientAtOrigin.second),
                "Double Integral" to String.format(Locale.US, "%.3f", grid.numericVolumeIntegral)
            ),
            tableHeaders = listOf("x", "y (slice)", "z = f(x,0)"),
            tableRows = sliceRows,
            graphTitle = "Cross-Section Slice z = f(x, 0)",
            graphXLabel = "x",
            graphYLabel = "z",
            graphSeriesA = sliceSeries,
            graphSeriesALabel = "z(x, 0)"
        )
    }

    // ==================== ICT DIGITAL LOGIC, IEEE-754 & DIJKSTRA ROUTING ENGINE ====================

    val NETWORK_NODES: List<NetworkNodeMetric> = listOf(
        NetworkNodeMetric("R0", "Client", 0.12f, 0.50f),
        NetworkNodeMetric("R1", "Edge GW", 0.34f, 0.25f),
        NetworkNodeMetric("R2", "Core-A", 0.56f, 0.72f),
        NetworkNodeMetric("R3", "Core-B", 0.62f, 0.22f),
        NetworkNodeMetric("R4", "CloudSrv", 0.88f, 0.50f)
    )

    fun buildNetworkLinks(coreACongestion: Float, coreBCongestion: Float): List<NetworkLinkMetric> {
        val cA = coreACongestion.coerceIn(1f, 5f)
        val cB = coreBCongestion.coerceIn(1f, 5f)
        return listOf(
            NetworkLinkMetric("R0", "R1", 8, 1.0f),
            NetworkLinkMetric("R0", "R2", (14 * cA).toInt(), cA),
            NetworkLinkMetric("R1", "R3", (12 * cB).toInt(), cB),
            NetworkLinkMetric("R1", "R2", (10 * cA).toInt(), cA),
            NetworkLinkMetric("R2", "R4", (16 * cA).toInt(), cA),
            NetworkLinkMetric("R3", "R4", (15 * cB).toInt(), cB)
        )
    }

    fun evaluateIctState(
        gateKind: LogicGateKind,
        inputA: Boolean,
        inputB: Boolean,
        ieeeFloatValue: Float,
        coreACongestion: Float,
        coreBCongestion: Float
    ): IctSimulationState {
        val (primaryOut, carryOut) = when (gateKind) {
            LogicGateKind.AND -> (inputA && inputB) to false
            LogicGateKind.OR -> (inputA || inputB) to false
            LogicGateKind.XOR -> (inputA xor inputB) to false
            LogicGateKind.NAND -> (!(inputA && inputB)) to false
            LogicGateKind.NOR -> (!(inputA || inputB)) to false
            LogicGateKind.HALF_ADDER -> (inputA xor inputB) to (inputA && inputB)
        }

        val rawBits = java.lang.Float.floatToRawIntBits(ieeeFloatValue)
        val bitStr = Integer.toBinaryString(rawBits).padStart(32, '0')
        val formattedBits = "${bitStr.substring(0, 1)} | ${bitStr.substring(1, 9)} | ${bitStr.substring(9)}"
        val hexStr = "0x" + Integer.toHexString(rawBits).uppercase(Locale.US).padStart(8, '0')

        // Dijkstra shortest path from R0 to R4
        val links = buildNetworkLinks(coreACongestion, coreBCongestion)
        val nodeIds = NETWORK_NODES.map { it.id }
        val dist = mutableMapOf<String, Int>().apply {
            nodeIds.forEach { put(it, Int.MAX_VALUE / 4) }
            put("R0", 0)
        }
        val prev = mutableMapOf<String, String>()
        val unvisited = nodeIds.toMutableSet()

        while (unvisited.isNotEmpty()) {
            val u = unvisited.minByOrNull { dist[it] ?: Int.MAX_VALUE } ?: break
            unvisited.remove(u)
            if (u == "R4") break
            val uDist = dist[u] ?: continue
            links.filter { it.fromId == u || it.toId == u }.forEach { edge ->
                val v = if (edge.fromId == u) edge.toId else edge.fromId
                if (v in unvisited) {
                    val alt = uDist + edge.latencyMs
                    if (alt < (dist[v] ?: Int.MAX_VALUE)) {
                        dist[v] = alt
                        prev[v] = u
                    }
                }
            }
        }

        val path = mutableListOf<String>()
        var cursor: String? = "R4"
        while (cursor != null) {
            path.add(0, cursor)
            cursor = prev[cursor]
        }
        if (path.firstOrNull() != "R0") {
            path.clear()
            path.addAll(listOf("R0", "R1", "R3", "R4"))
        }

        val rtt = (dist["R4"] ?: 40) * 2
        val lossPct = (((coreACongestion + coreBCongestion - 2f) * 0.45).coerceIn(0.0, 12.5))

        return IctSimulationState(
            gateKind = gateKind,
            inputA = inputA,
            inputB = inputB,
            outputPrimary = primaryOut,
            outputCarry = carryOut,
            ieeeFloatValue = ieeeFloatValue,
            ieeeBinary32 = formattedBits,
            ieeeHex = hexStr,
            shortestPathNodes = path,
            totalRttMs = rtt,
            packetLossPct = lossPct
        )
    }

    fun buildIctReport(state: IctSimulationState, tier: LabTier): LabExperimentReport {
        val truthRows = listOf(false to false, false to true, true to false, true to true).map { (a, b) ->
            val y = when (state.gateKind) {
                LogicGateKind.AND -> a && b
                LogicGateKind.OR -> a || b
                LogicGateKind.XOR -> a xor b
                LogicGateKind.NAND -> !(a && b)
                LogicGateKind.NOR -> !(a || b)
                LogicGateKind.HALF_ADDER -> a xor b
            }
            val c = if (state.gateKind == LogicGateKind.HALF_ADDER) (a && b) else false
            LabTelemetryRow(
                listOf(
                    if (a) "1" else "0",
                    if (b) "1" else "0",
                    if (y) "1" else "0",
                    if (state.gateKind == LogicGateKind.HALF_ADDER) (if (c) "1" else "0") else "-"
                )
            )
        }

        return LabExperimentReport(
            title = "ICT Logic & Network Report (${state.gateKind.label})",
            discipline = LabDiscipline.ICT,
            tier = tier,
            summaryParagraph = "Evaluated ${state.gateKind.label} combinational logic (${state.gateKind.booleanExpr}), " +
                "IEEE-754 32-bit binary representation for ${state.ieeeFloatValue} (${state.ieeeHex}), " +
                "and Dijkstra packet route ${state.shortestPathNodes.joinToString(" -> ")} with RTT ${state.totalRttMs} ms.",
            equationsUsed = listOf(
                "Boolean Expression: ${state.gateKind.booleanExpr}",
                "IEEE-754 Single Precision: (-1)^S * (1.M) * 2^(E - 127)",
                "Dijkstra Relaxation: dist[v] = min(dist[v], dist[u] + w(u, v))"
            ),
            keyMetrics = listOf(
                "Gate / Circuit" to state.gateKind.label,
                "Inputs (A, B)" to "(${if (state.inputA) 1 else 0}, ${if (state.inputB) 1 else 0})",
                "Output / Carry" to "${if (state.outputPrimary) 1 else 0} / ${if (state.outputCarry) 1 else 0}",
                "IEEE-754 Binary" to state.ieeeBinary32,
                "IEEE-754 Hex" to state.ieeeHex,
                "Optimal Route" to state.shortestPathNodes.joinToString(" -> "),
                "Estimated RTT" to "${state.totalRttMs} ms",
                "Est. Packet Loss" to String.format(Locale.US, "%.2f%%", state.packetLossPct)
            ),
            tableHeaders = listOf("A", "B", "Y / Sum", "Carry"),
            tableRows = truthRows,
            graphTitle = "Logic Output Voltage Levels (Truth States)",
            graphXLabel = "Input State Index (00..11)",
            graphYLabel = "Logic Level (0/1)",
            graphSeriesA = truthRows.mapIndexed { idx, row -> idx.toFloat() to row.columns[2].toFloat() },
            graphSeriesALabel = "Primary Output"
        )
    }
}
