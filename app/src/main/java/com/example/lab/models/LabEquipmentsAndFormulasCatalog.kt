package com.example.lab.models

import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cbrt
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.cosh
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.math.tanh

/**
 * Semantic material & mechanical breakage resilience classes for lab instruments.
 */
enum class EquipmentMaterial(
    val label: String,
    val isGlassware: Boolean,
    val baseImpactStrengthJ: Float,
    val thermalShockDeltaK: Float,
    val maxPressureAtm: Float
) {
    BOROSILICATE_GLASS("Borosilicate Glass", true, 1.45f, 165f, 2.2f),
    SODA_LIME_GLASS("Soda-Lime Glass", true, 0.90f, 75f, 1.4f),
    OPTICAL_CROWN_GLASS("Optical Crown Glass", true, 1.15f, 80f, 1.2f),
    PORCELAIN_CERAMIC("Porcelain Ceramic", false, 2.2f, 280f, 3.0f),
    STAINLESS_STEEL("Stainless Steel", false, 45f, 900f, 15f),
    BRASS_ALLOY("Machined Brass", false, 35f, 650f, 10f),
    COPPER_METAL("Copper Conductor", false, 30f, 700f, 8f),
    POLYMER_ABS("Lab Polymer", false, 18f, 95f, 2.5f),
    DIGITAL_SENSOR("Sealed Instrument", false, 12f, 80f, 4.0f),
    SILICONE_RUBBER("Lab Tubing / Stopper", false, 60f, 150f, 3.5f)
}

enum class LabEquipmentDomain {
    CHEMISTRY,
    PHYSICS
}

enum class EquipmentRole {
    VESSEL,
    THERMOMETER,
    HEAT_SOURCE,
    DISPENSER,
    STIRRER,
    SUPPORT_STAND,
    CONDENSER_TUBE,
    FUNNEL,
    SENSOR_METER,
    OPTICAL_ELEMENT,
    OPTICAL_SOURCE,
    OPTICAL_BENCH,
    ELECTRICAL_SOURCE,
    ELECTRICAL_LOAD,
    ELECTRICAL_METER,
    ELECTRICAL_WIRE,
    MECHANICS_RIG,
    MEASUREMENT_TOOL,
    SOLID_ACCESSORY
}

enum class ConnectionPortType(val label: String) {
    TOP_MOUTH("Top Mouth"),
    SIDE_CLAMP("Stand Clamp"),
    BOTTOM_HEAT("Heated Base"),
    SUPPORT_MOUNT("Support Mount"),
    DELIVERY_LINE("Delivery / Tube"),
    DIP_PROBE("Liquid Probe"),
    ELECTRICAL_POS("Terminal (+)"),
    ELECTRICAL_NEG("Terminal (-)"),
    OPTIC_AXIS("Optical Axis"),
    HOOK_LOAD("Mass Hook")
}

data class LabEquipmentSpec(
    val id: String,
    val catalogNumber: Int,
    val name: String,
    val domain: LabEquipmentDomain,
    val category: String,
    val role: EquipmentRole,
    val material: EquipmentMaterial,
    val capacityMl: Float = 0f,
    val measurementUnit: String? = null,
    val precisionStep: Float = 0.1f,
    val connectionPorts: List<ConnectionPortType>,
    val accentColorHex: Long,
    val description: String
)

enum class FormulaSubject {
    PHYSICS,
    CHEMISTRY
}

data class FormulaVariable(
    val symbol: String,
    val label: String,
    val unit: String,
    val defaultValue: Double
)

data class LabFormulaSpec(
    val id: String,
    val title: String,
    val subject: FormulaSubject,
    val chapter: String,
    val topic: String,
    val equationDisplay: String,
    val expression: String,
    val targetSymbol: String,
    val targetUnit: String,
    val variables: List<FormulaVariable>,
    val rearrangedForms: List<String>,
    val applicabilityNote: String,
    val workedExample: String
)

data class CustomFormulaSpec(
    val id: String,
    val name: String,
    val subject: FormulaSubject,
    val chapter: String,
    val targetSymbol: String,
    val targetUnit: String,
    val expression: String,
    val variables: List<FormulaVariable>,
    val notes: String = ""
)

data class PhysicalChemicalQuantitySpec(
    val id: String,
    val index: Int,
    val name: String,
    val symbol: String,
    val domain: FormulaSubject,
    val siUnit: String,
    val unitSymbol: String,
    val dimensions: String,
    val alternateUnits: List<String>
)

data class UnitDefinition(
    val symbol: String,
    val label: String,
    val factorToBase: Double,
    val offsetToBase: Double = 0.0
)

data class UnitCategorySpec(
    val id: String,
    val name: String,
    val units: List<UnitDefinition>
)

object LabEquipmentCatalog {

    val CHEMISTRY_EQUIPMENTS: List<LabEquipmentSpec> = listOf(
        // 1 - 12 Glassware & Vessels
        LabEquipmentSpec(
            id = "chem_test_tube", catalogNumber = 1, name = "Test Tube",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Glassware", role = EquipmentRole.VESSEL,
            material = EquipmentMaterial.BOROSILICATE_GLASS, capacityMl = 25f, measurementUnit = "mL", precisionStep = 0.5f,
            connectionPorts = listOf(ConnectionPortType.TOP_MOUTH, ConnectionPortType.SIDE_CLAMP, ConnectionPortType.BOTTOM_HEAT, ConnectionPortType.DIP_PROBE),
            accentColorHex = 0xFF38BDF8, description = "25 mL borosilicate tube for small reactions and flame heating."
        ),
        LabEquipmentSpec(
            id = "chem_boiling_tube", catalogNumber = 2, name = "Boiling Tube",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Glassware", role = EquipmentRole.VESSEL,
            material = EquipmentMaterial.BOROSILICATE_GLASS, capacityMl = 50f, measurementUnit = "mL", precisionStep = 1f,
            connectionPorts = listOf(ConnectionPortType.TOP_MOUTH, ConnectionPortType.SIDE_CLAMP, ConnectionPortType.BOTTOM_HEAT, ConnectionPortType.DELIVERY_LINE),
            accentColorHex = 0xFF0EA5E9, description = "Thick-walled 50 mL Pyrex tube built for vigorous boiling."
        ),
        LabEquipmentSpec(
            id = "chem_beaker", catalogNumber = 3, name = "Beaker (250 mL)",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Glassware", role = EquipmentRole.VESSEL,
            material = EquipmentMaterial.BOROSILICATE_GLASS, capacityMl = 250f, measurementUnit = "mL", precisionStep = 5f,
            connectionPorts = listOf(ConnectionPortType.TOP_MOUTH, ConnectionPortType.BOTTOM_HEAT, ConnectionPortType.DIP_PROBE),
            accentColorHex = 0xFF0284C7, description = "Graduated 250 mL borosilicate beaker for mixing, heating & titration."
        ),
        LabEquipmentSpec(
            id = "chem_conical_flask", catalogNumber = 4, name = "Conical Flask (Erlenmeyer)",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Glassware", role = EquipmentRole.VESSEL,
            material = EquipmentMaterial.BOROSILICATE_GLASS, capacityMl = 250f, measurementUnit = "mL", precisionStep = 5f,
            connectionPorts = listOf(ConnectionPortType.TOP_MOUTH, ConnectionPortType.SIDE_CLAMP, ConnectionPortType.BOTTOM_HEAT, ConnectionPortType.DELIVERY_LINE),
            accentColorHex = 0xFF2563EB, description = "Narrow-neck swirling flask reducing splash during titrations."
        ),
        LabEquipmentSpec(
            id = "chem_round_bottom_flask", catalogNumber = 5, name = "Round-Bottom Flask",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Glassware", role = EquipmentRole.VESSEL,
            material = EquipmentMaterial.BOROSILICATE_GLASS, capacityMl = 250f, measurementUnit = "mL", precisionStep = 5f,
            connectionPorts = listOf(ConnectionPortType.TOP_MOUTH, ConnectionPortType.SIDE_CLAMP, ConnectionPortType.BOTTOM_HEAT, ConnectionPortType.DELIVERY_LINE),
            accentColorHex = 0xFF4F46E5, description = "Spherical distillation & reflux flask for uniform thermal stress distribution."
        ),
        LabEquipmentSpec(
            id = "chem_flat_bottom_flask", catalogNumber = 6, name = "Flat-Bottom Flask",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Glassware", role = EquipmentRole.VESSEL,
            material = EquipmentMaterial.BOROSILICATE_GLASS, capacityMl = 250f, measurementUnit = "mL", precisionStep = 5f,
            connectionPorts = listOf(ConnectionPortType.TOP_MOUTH, ConnectionPortType.BOTTOM_HEAT, ConnectionPortType.DELIVERY_LINE),
            accentColorHex = 0xFF6366F1, description = "Stable flat-base Florence flask for bench reactions and wash bottles."
        ),
        LabEquipmentSpec(
            id = "chem_volumetric_flask", catalogNumber = 7, name = "Volumetric Flask",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Volumetric", role = EquipmentRole.VESSEL,
            material = EquipmentMaterial.BOROSILICATE_GLASS, capacityMl = 100f, measurementUnit = "mL", precisionStep = 0.08f,
            connectionPorts = listOf(ConnectionPortType.TOP_MOUTH, ConnectionPortType.DIP_PROBE),
            accentColorHex = 0xFF06B6D4, description = "Class-A 100.0 mL standard molarity preparation flask."
        ),
        LabEquipmentSpec(
            id = "chem_measuring_cylinder", catalogNumber = 8, name = "Measuring Cylinder",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Volumetric", role = EquipmentRole.VESSEL,
            material = EquipmentMaterial.SODA_LIME_GLASS, capacityMl = 100f, measurementUnit = "mL", precisionStep = 0.5f,
            connectionPorts = listOf(ConnectionPortType.TOP_MOUTH, ConnectionPortType.DIP_PROBE),
            accentColorHex = 0xFF14B8A6, description = "Tall 100 mL graduated cylinder with meniscus reading scale."
        ),
        LabEquipmentSpec(
            id = "chem_burette", catalogNumber = 9, name = "Burette (50 mL)",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Volumetric", role = EquipmentRole.DISPENSER,
            material = EquipmentMaterial.BOROSILICATE_GLASS, capacityMl = 50f, measurementUnit = "mL", precisionStep = 0.05f,
            connectionPorts = listOf(ConnectionPortType.TOP_MOUTH, ConnectionPortType.SIDE_CLAMP, ConnectionPortType.DELIVERY_LINE),
            accentColorHex = 0xFF0D9488, description = "PTFE-stopcock titration burette reading 0.05 mL increments."
        ),
        LabEquipmentSpec(
            id = "chem_pipette", catalogNumber = 10, name = "Pipette",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Volumetric", role = EquipmentRole.DISPENSER,
            material = EquipmentMaterial.BOROSILICATE_GLASS, capacityMl = 25f, measurementUnit = "mL", precisionStep = 0.05f,
            connectionPorts = listOf(ConnectionPortType.TOP_MOUTH, ConnectionPortType.DELIVERY_LINE, ConnectionPortType.DIP_PROBE),
            accentColorHex = 0xFF10B981, description = "Calibrated transfer pipette for exact liquid aliquots."
        ),
        LabEquipmentSpec(
            id = "chem_dropper", catalogNumber = 11, name = "Dropper (Pasteur)",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Volumetric", role = EquipmentRole.DISPENSER,
            material = EquipmentMaterial.SODA_LIME_GLASS, capacityMl = 5f, measurementUnit = "drops", precisionStep = 0.05f,
            connectionPorts = listOf(ConnectionPortType.DELIVERY_LINE, ConnectionPortType.DIP_PROBE),
            accentColorHex = 0xFF34D399, description = "Delivers 0.05 mL micro-drops of indicator or reagent."
        ),
        LabEquipmentSpec(
            id = "chem_funnel", catalogNumber = 12, name = "Funnel",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Glassware", role = EquipmentRole.FUNNEL,
            material = EquipmentMaterial.BOROSILICATE_GLASS, capacityMl = 80f, measurementUnit = null, precisionStep = 1f,
            connectionPorts = listOf(ConnectionPortType.TOP_MOUTH, ConnectionPortType.DELIVERY_LINE, ConnectionPortType.SIDE_CLAMP),
            accentColorHex = 0xFF22D3EE, description = "60° glass filtration and liquid transfer funnel."
        ),
        LabEquipmentSpec(
            id = "chem_separating_funnel", catalogNumber = 13, name = "Separating Funnel",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Glassware", role = EquipmentRole.DISPENSER,
            material = EquipmentMaterial.BOROSILICATE_GLASS, capacityMl = 250f, measurementUnit = "mL", precisionStep = 1f,
            connectionPorts = listOf(ConnectionPortType.TOP_MOUTH, ConnectionPortType.SIDE_CLAMP, ConnectionPortType.DELIVERY_LINE),
            accentColorHex = 0xFF0891B2, description = "Pear-shaped immiscible liquid-liquid extraction funnel."
        ),
        LabEquipmentSpec(
            id = "chem_thistle_funnel", catalogNumber = 14, name = "Thistle Funnel",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Glassware", role = EquipmentRole.FUNNEL,
            material = EquipmentMaterial.SODA_LIME_GLASS, capacityMl = 40f, measurementUnit = null, precisionStep = 1f,
            connectionPorts = listOf(ConnectionPortType.TOP_MOUTH, ConnectionPortType.DELIVERY_LINE),
            accentColorHex = 0xFF06B6D4, description = "Long-stem acid addition funnel for gas generation flasks."
        ),
        LabEquipmentSpec(
            id = "chem_watch_glass", catalogNumber = 15, name = "Watch Glass",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Glassware", role = EquipmentRole.VESSEL,
            material = EquipmentMaterial.SODA_LIME_GLASS, capacityMl = 15f, measurementUnit = "g", precisionStep = 0.01f,
            connectionPorts = listOf(ConnectionPortType.TOP_MOUTH, ConnectionPortType.BOTTOM_HEAT),
            accentColorHex = 0xFF94A3B8, description = "Concave weighing dish, evaporation tray, and beaker lid."
        ),
        LabEquipmentSpec(
            id = "chem_evaporating_dish", catalogNumber = 16, name = "Evaporating Dish",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Porcelain", role = EquipmentRole.VESSEL,
            material = EquipmentMaterial.PORCELAIN_CERAMIC, capacityMl = 75f, measurementUnit = "mL", precisionStep = 1f,
            connectionPorts = listOf(ConnectionPortType.TOP_MOUTH, ConnectionPortType.BOTTOM_HEAT),
            accentColorHex = 0xFFF8FAFC, description = "Glazed porcelain dish for salt crystallization over flame."
        ),
        LabEquipmentSpec(
            id = "chem_crucible_lid", catalogNumber = 17, name = "Crucible with Lid",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Porcelain", role = EquipmentRole.VESSEL,
            material = EquipmentMaterial.PORCELAIN_CERAMIC, capacityMl = 30f, measurementUnit = "g", precisionStep = 0.001f,
            connectionPorts = listOf(ConnectionPortType.TOP_MOUTH, ConnectionPortType.BOTTOM_HEAT),
            accentColorHex = 0xFFE2E8F0, description = "High-temperature ceramic crucible for roasting solids up to 1100°C."
        ),
        LabEquipmentSpec(
            id = "chem_mortar_pestle", catalogNumber = 18, name = "Mortar and Pestle",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Porcelain", role = EquipmentRole.SOLID_ACCESSORY,
            material = EquipmentMaterial.PORCELAIN_CERAMIC, capacityMl = 100f,
            connectionPorts = listOf(ConnectionPortType.TOP_MOUTH),
            accentColorHex = 0xFFCBD5E1, description = "Grinds crystalline solids into fine high-surface-area powder."
        ),
        LabEquipmentSpec(
            id = "chem_reagent_bottle", catalogNumber = 19, name = "Reagent Bottle",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Storage", role = EquipmentRole.VESSEL,
            material = EquipmentMaterial.SODA_LIME_GLASS, capacityMl = 500f, measurementUnit = "mL", precisionStep = 5f,
            connectionPorts = listOf(ConnectionPortType.TOP_MOUTH, ConnectionPortType.DELIVERY_LINE),
            accentColorHex = 0xFFB45309, description = "Amber/clear glass bottle for acids, bases, and stock solutions."
        ),
        LabEquipmentSpec(
            id = "chem_wash_bottle", catalogNumber = 20, name = "Wash Bottle",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Dispenser", role = EquipmentRole.DISPENSER,
            material = EquipmentMaterial.POLYMER_ABS, capacityMl = 250f, measurementUnit = "mL", precisionStep = 1f,
            connectionPorts = listOf(ConnectionPortType.DELIVERY_LINE),
            accentColorHex = 0xFFE0F2FE, description = "Squeeze bottle for distilled deionized H2O rinsing."
        ),
        LabEquipmentSpec(
            id = "chem_petri_dish", catalogNumber = 21, name = "Petri Dish",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Glassware", role = EquipmentRole.VESSEL,
            material = EquipmentMaterial.SODA_LIME_GLASS, capacityMl = 35f,
            connectionPorts = listOf(ConnectionPortType.TOP_MOUTH),
            accentColorHex = 0xFFBAE6FD, description = "Shallow circular culture and crystal precipitation dish."
        ),
        LabEquipmentSpec(
            id = "chem_gas_jar", catalogNumber = 22, name = "Gas Jar",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Glassware", role = EquipmentRole.VESSEL,
            material = EquipmentMaterial.SODA_LIME_GLASS, capacityMl = 300f, measurementUnit = "kPa", precisionStep = 0.5f,
            connectionPorts = listOf(ConnectionPortType.TOP_MOUTH, ConnectionPortType.DELIVERY_LINE),
            accentColorHex = 0xFF7DD3FC, description = "Thick-walled cylinder for upward/downward gas collection."
        ),
        LabEquipmentSpec(
            id = "chem_desiccator", catalogNumber = 23, name = "Desiccator",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Storage", role = EquipmentRole.VESSEL,
            material = EquipmentMaterial.SODA_LIME_GLASS, capacityMl = 1000f,
            connectionPorts = listOf(ConnectionPortType.TOP_MOUTH),
            accentColorHex = 0xFF64748B, description = "Vacuum-grease sealed silica gel drying chamber."
        ),
        LabEquipmentSpec(
            id = "chem_condenser", catalogNumber = 24, name = "Condenser (Liebig)",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Distillation", role = EquipmentRole.CONDENSER_TUBE,
            material = EquipmentMaterial.BOROSILICATE_GLASS, capacityMl = 45f,
            connectionPorts = listOf(ConnectionPortType.DELIVERY_LINE, ConnectionPortType.SIDE_CLAMP),
            accentColorHex = 0xFF38BDF8, description = "Water-jacketed tube condensing hot vapor back into pure distillate."
        ),
        LabEquipmentSpec(
            id = "chem_distillation_flask", catalogNumber = 25, name = "Distillation Flask",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Distillation", role = EquipmentRole.VESSEL,
            material = EquipmentMaterial.BOROSILICATE_GLASS, capacityMl = 250f, measurementUnit = "mL", precisionStep = 2f,
            connectionPorts = listOf(ConnectionPortType.TOP_MOUTH, ConnectionPortType.SIDE_CLAMP, ConnectionPortType.BOTTOM_HEAT, ConnectionPortType.DELIVERY_LINE),
            accentColorHex = 0xFF0284C7, description = "Side-arm flask routing vapor directly into a Liebig condenser."
        ),
        LabEquipmentSpec(
            id = "chem_retort", catalogNumber = 26, name = "Retort",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Distillation", role = EquipmentRole.VESSEL,
            material = EquipmentMaterial.BOROSILICATE_GLASS, capacityMl = 250f,
            connectionPorts = listOf(ConnectionPortType.SIDE_CLAMP, ConnectionPortType.BOTTOM_HEAT, ConnectionPortType.DELIVERY_LINE),
            accentColorHex = 0xFF0EA5E9, description = "Classical long-necked glass vessel for HNO3 / dry distillation."
        ),
        LabEquipmentSpec(
            id = "chem_kipp_apparatus", catalogNumber = 27, name = "Kipp's Apparatus",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Gas Gen", role = EquipmentRole.DISPENSER,
            material = EquipmentMaterial.SODA_LIME_GLASS, capacityMl = 400f, measurementUnit = "kPa",
            connectionPorts = listOf(ConnectionPortType.TOP_MOUTH, ConnectionPortType.DELIVERY_LINE),
            accentColorHex = 0xFF0369A1, description = "Three-globe intermittent H2, H2S, or CO2 gas generator."
        ),
        LabEquipmentSpec(
            id = "chem_delivery_tube", catalogNumber = 28, name = "Delivery Tube",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Distillation", role = EquipmentRole.CONDENSER_TUBE,
            material = EquipmentMaterial.BOROSILICATE_GLASS,
            connectionPorts = listOf(ConnectionPortType.DELIVERY_LINE),
            accentColorHex = 0xFF93C5FD, description = "Bent glass/silicone tube routing gas or distillate between vessels."
        ),
        LabEquipmentSpec(
            id = "chem_cork_stopper", catalogNumber = 29, name = "Cork / Rubber Stopper",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Hardware", role = EquipmentRole.SOLID_ACCESSORY,
            material = EquipmentMaterial.SILICONE_RUBBER,
            connectionPorts = listOf(ConnectionPortType.TOP_MOUTH, ConnectionPortType.DELIVERY_LINE),
            accentColorHex = 0xFF475569, description = "Seals flask neck to build gas pressure or route bored tubes."
        ),
        LabEquipmentSpec(
            id = "chem_glass_rod", catalogNumber = 30, name = "Glass Rod (Stirrer)",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Glassware", role = EquipmentRole.STIRRER,
            material = EquipmentMaterial.BOROSILICATE_GLASS,
            connectionPorts = listOf(ConnectionPortType.DIP_PROBE, ConnectionPortType.TOP_MOUTH),
            accentColorHex = 0xFFBAE6FD, description = "Generates fluid ripples & speeds solute dissolution upon stirring."
        ),
        LabEquipmentSpec(
            id = "chem_spatula", catalogNumber = 31, name = "Spatula",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Handling", role = EquipmentRole.SOLID_ACCESSORY,
            material = EquipmentMaterial.STAINLESS_STEEL, measurementUnit = "g", precisionStep = 0.05f,
            connectionPorts = listOf(ConnectionPortType.TOP_MOUTH),
            accentColorHex = 0xFF94A3B8, description = "Scoops solid reagents accurately into weighing trays or flasks."
        ),
        LabEquipmentSpec(
            id = "chem_forceps", catalogNumber = 32, name = "Forceps / Tweezers",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Handling", role = EquipmentRole.SOLID_ACCESSORY,
            material = EquipmentMaterial.STAINLESS_STEEL,
            connectionPorts = listOf(ConnectionPortType.TOP_MOUTH),
            accentColorHex = 0xFFCBD5E1, description = "Serrated steel forceps for handling reactive metals (Na, Mg, Zn)."
        ),
        LabEquipmentSpec(
            id = "chem_test_tube_holder", catalogNumber = 33, name = "Test Tube Holder",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Supports", role = EquipmentRole.SUPPORT_STAND,
            material = EquipmentMaterial.STAINLESS_STEEL,
            connectionPorts = listOf(ConnectionPortType.SIDE_CLAMP, ConnectionPortType.SUPPORT_MOUNT),
            accentColorHex = 0xFFD97706, description = "Insulated spring clamp holding hot test tubes over burner flames."
        ),
        LabEquipmentSpec(
            id = "chem_test_tube_rack", catalogNumber = 34, name = "Test Tube Rack",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Supports", role = EquipmentRole.SUPPORT_STAND,
            material = EquipmentMaterial.POLYMER_ABS,
            connectionPorts = listOf(ConnectionPortType.SUPPORT_MOUNT),
            accentColorHex = 0xFF92400E, description = "Multi-slot rack keeping upright test tubes organized and secure."
        ),
        LabEquipmentSpec(
            id = "chem_crucible_tongs", catalogNumber = 35, name = "Crucible Tongs",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Handling", role = EquipmentRole.SOLID_ACCESSORY,
            material = EquipmentMaterial.STAINLESS_STEEL,
            connectionPorts = listOf(ConnectionPortType.SIDE_CLAMP),
            accentColorHex = 0xFF64748B, description = "Long-jaw tongs for moving glowing crucibles and hot beakers."
        ),
        LabEquipmentSpec(
            id = "chem_retort_stand", catalogNumber = 36, name = "Retort Stand",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Supports", role = EquipmentRole.SUPPORT_STAND,
            material = EquipmentMaterial.STAINLESS_STEEL,
            connectionPorts = listOf(ConnectionPortType.SUPPORT_MOUNT, ConnectionPortType.SIDE_CLAMP),
            accentColorHex = 0xFF334155, description = "Heavy cast-iron & steel vertical rod supporting clamps & burettes."
        ),
        LabEquipmentSpec(
            id = "chem_bosshead_clamp", catalogNumber = 37, name = "Bosshead & Clamp",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Supports", role = EquipmentRole.SUPPORT_STAND,
            material = EquipmentMaterial.BRASS_ALLOY,
            connectionPorts = listOf(ConnectionPortType.SUPPORT_MOUNT, ConnectionPortType.SIDE_CLAMP),
            accentColorHex = 0xFF475569, description = "Cork-lined three-prong clamp locking flasks and burettes onto stands."
        ),
        LabEquipmentSpec(
            id = "chem_tripod_stand", catalogNumber = 38, name = "Tripod Stand",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Heating", role = EquipmentRole.SUPPORT_STAND,
            material = EquipmentMaterial.STAINLESS_STEEL,
            connectionPorts = listOf(ConnectionPortType.BOTTOM_HEAT, ConnectionPortType.SUPPORT_MOUNT),
            accentColorHex = 0xFF1E293B, description = "Three-legged steel stand holding beakers directly above a burner."
        ),
        LabEquipmentSpec(
            id = "chem_wire_gauze", catalogNumber = 39, name = "Wire Gauze",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Heating", role = EquipmentRole.SUPPORT_STAND,
            material = EquipmentMaterial.STAINLESS_STEEL,
            connectionPorts = listOf(ConnectionPortType.BOTTOM_HEAT, ConnectionPortType.SUPPORT_MOUNT),
            accentColorHex = 0xFF64748B, description = "Ceramic-center mesh diffusing localized flame heat to prevent thermal shock."
        ),
        LabEquipmentSpec(
            id = "chem_pipeclay_triangle", catalogNumber = 40, name = "Clay Triangle",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Heating", role = EquipmentRole.SUPPORT_STAND,
            material = EquipmentMaterial.PORCELAIN_CERAMIC,
            connectionPorts = listOf(ConnectionPortType.BOTTOM_HEAT, ConnectionPortType.SUPPORT_MOUNT),
            accentColorHex = 0xFFE2E8F0, description = "Refractory triangle cradling crucibles in intense direct flame."
        ),
        LabEquipmentSpec(
            id = "chem_bunsen_burner", catalogNumber = 41, name = "Bunsen Burner",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Heating", role = EquipmentRole.HEAT_SOURCE,
            material = EquipmentMaterial.BRASS_ALLOY, measurementUnit = "°C", precisionStep = 10f,
            connectionPorts = listOf(ConnectionPortType.BOTTOM_HEAT),
            accentColorHex = 0xFFF97316, description = "Adjustable air-collar gas burner delivering 900–1500°C flame & flame tests."
        ),
        LabEquipmentSpec(
            id = "chem_spirit_lamp", catalogNumber = 42, name = "Spirit Lamp",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Heating", role = EquipmentRole.HEAT_SOURCE,
            material = EquipmentMaterial.SODA_LIME_GLASS, capacityMl = 100f, measurementUnit = "°C", precisionStep = 10f,
            connectionPorts = listOf(ConnectionPortType.BOTTOM_HEAT),
            accentColorHex = 0xFFFB923C, description = "Ethanol wick burner giving gentle ~650°C flame."
        ),
        LabEquipmentSpec(
            id = "chem_heating_mantle", catalogNumber = 43, name = "Heating Mantle",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Heating", role = EquipmentRole.HEAT_SOURCE,
            material = EquipmentMaterial.DIGITAL_SENSOR, measurementUnit = "°C", precisionStep = 5f,
            connectionPorts = listOf(ConnectionPortType.BOTTOM_HEAT),
            accentColorHex = 0xFFEA580C, description = "Flameless insulated electric heater for volatile organic flasks."
        ),
        LabEquipmentSpec(
            id = "chem_water_bath", catalogNumber = 44, name = "Water Bath",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Heating", role = EquipmentRole.HEAT_SOURCE,
            material = EquipmentMaterial.STAINLESS_STEEL, capacityMl = 800f, measurementUnit = "°C", precisionStep = 1f,
            connectionPorts = listOf(ConnectionPortType.BOTTOM_HEAT),
            accentColorHex = 0xFF0EA5E9, description = "Thermostatic 25–100°C bath for uniform gentle heating."
        ),
        LabEquipmentSpec(
            id = "chem_thermometer", catalogNumber = 45, name = "Thermometer (-10..200°C)",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Measurement", role = EquipmentRole.THERMOMETER,
            material = EquipmentMaterial.SODA_LIME_GLASS, measurementUnit = "°C", precisionStep = 0.1f,
            connectionPorts = listOf(ConnectionPortType.DIP_PROBE, ConnectionPortType.TOP_MOUTH, ConnectionPortType.SIDE_CLAMP),
            accentColorHex = 0xFFEF4444, description = "Calibrated alcohol/mercury column thermometer (°C / K / °F) with thermal lag."
        ),
        LabEquipmentSpec(
            id = "chem_ph_meter", catalogNumber = 46, name = "pH Meter / Litmus",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Measurement", role = EquipmentRole.SENSOR_METER,
            material = EquipmentMaterial.DIGITAL_SENSOR, measurementUnit = "pH", precisionStep = 0.01f,
            connectionPorts = listOf(ConnectionPortType.DIP_PROBE, ConnectionPortType.TOP_MOUTH),
            accentColorHex = 0xFF8B5CF6, description = "High-impedance glass-electrode digital pH 0.00–14.00 analyzer."
        ),
        LabEquipmentSpec(
            id = "chem_digital_balance", catalogNumber = 47, name = "Electronic Balance",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Measurement", role = EquipmentRole.SENSOR_METER,
            material = EquipmentMaterial.DIGITAL_SENSOR, measurementUnit = "g", precisionStep = 0.001f,
            connectionPorts = listOf(ConnectionPortType.SUPPORT_MOUNT),
            accentColorHex = 0xFF10B981, description = "Analytical 0.001 g balance weighing empty vessels & added reactants."
        ),
        LabEquipmentSpec(
            id = "chem_centrifuge", catalogNumber = 48, name = "Centrifuge",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Apparatus", role = EquipmentRole.STIRRER,
            material = EquipmentMaterial.DIGITAL_SENSOR, measurementUnit = "RPM", precisionStep = 100f,
            connectionPorts = listOf(ConnectionPortType.SUPPORT_MOUNT),
            accentColorHex = 0xFF3B82F6, description = "High-G rotor separating dense precipitates from supernatant."
        ),
        LabEquipmentSpec(
            id = "chem_filter_paper", catalogNumber = 49, name = "Filter Paper Cone",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Consumable", role = EquipmentRole.FUNNEL,
            material = EquipmentMaterial.SILICONE_RUBBER,
            connectionPorts = listOf(ConnectionPortType.TOP_MOUTH),
            accentColorHex = 0xFFF1F5F9, description = "Cellulose membrane trapping solid precipitates inside funnels."
        ),
        LabEquipmentSpec(
            id = "chem_magnetic_stirrer", catalogNumber = 50, name = "Magnetic Stirrer & Hot Plate",
            domain = LabEquipmentDomain.CHEMISTRY, category = "Heating", role = EquipmentRole.HEAT_SOURCE,
            material = EquipmentMaterial.DIGITAL_SENSOR, measurementUnit = "RPM / °C", precisionStep = 5f,
            connectionPorts = listOf(ConnectionPortType.BOTTOM_HEAT, ConnectionPortType.SUPPORT_MOUNT),
            accentColorHex = 0xFF6366F1, description = "Dual heated ceramic top & PTFE stir-bar vortex mixer."
        )
    )

    val PHYSICS_EQUIPMENTS: List<LabEquipmentSpec> = listOf(
        // 1 - 6 Precision Length & Mass Measurement
        LabEquipmentSpec(
            id = "phys_meter_scale", catalogNumber = 1, name = "Meter Scale",
            domain = LabEquipmentDomain.PHYSICS, category = "Measurement", role = EquipmentRole.MEASUREMENT_TOOL,
            material = EquipmentMaterial.BRASS_ALLOY, measurementUnit = "cm", precisionStep = 0.1f,
            connectionPorts = listOf(ConnectionPortType.OPTIC_AXIS, ConnectionPortType.SUPPORT_MOUNT),
            accentColorHex = 0xFFF59E0B, description = "0–100 cm graduated scale with 1 mm divisions."
        ),
        LabEquipmentSpec(
            id = "phys_vernier_calipers", catalogNumber = 2, name = "Vernier Calipers",
            domain = LabEquipmentDomain.PHYSICS, category = "Measurement", role = EquipmentRole.MEASUREMENT_TOOL,
            material = EquipmentMaterial.STAINLESS_STEEL, measurementUnit = "mm", precisionStep = 0.02f,
            connectionPorts = listOf(ConnectionPortType.SUPPORT_MOUNT),
            accentColorHex = 0xFF94A3B8, description = "Internal/external/depth caliper accurate to 0.02 mm."
        ),
        LabEquipmentSpec(
            id = "phys_screw_gauge", catalogNumber = 3, name = "Screw Gauge (Micrometer)",
            domain = LabEquipmentDomain.PHYSICS, category = "Measurement", role = EquipmentRole.MEASUREMENT_TOOL,
            material = EquipmentMaterial.STAINLESS_STEEL, measurementUnit = "mm", precisionStep = 0.01f,
            connectionPorts = listOf(ConnectionPortType.SUPPORT_MOUNT),
            accentColorHex = 0xFF64748B, description = "Precision 0.01 mm micrometer for wire radius and sheet thickness."
        ),
        LabEquipmentSpec(
            id = "phys_spherometer", catalogNumber = 4, name = "Spherometer",
            domain = LabEquipmentDomain.PHYSICS, category = "Measurement", role = EquipmentRole.MEASUREMENT_TOOL,
            material = EquipmentMaterial.BRASS_ALLOY, measurementUnit = "mm", precisionStep = 0.01f,
            connectionPorts = listOf(ConnectionPortType.OPTIC_AXIS),
            accentColorHex = 0xFFD97706, description = "Measures radius of curvature R of spherical lenses and mirrors."
        ),
        LabEquipmentSpec(
            id = "phys_spring_balance", catalogNumber = 5, name = "Spring Balance",
            domain = LabEquipmentDomain.PHYSICS, category = "Mechanics", role = EquipmentRole.MECHANICS_RIG,
            material = EquipmentMaterial.STAINLESS_STEEL, measurementUnit = "N", precisionStep = 0.1f,
            connectionPorts = listOf(ConnectionPortType.HOOK_LOAD, ConnectionPortType.SUPPORT_MOUNT),
            accentColorHex = 0xFF0EA5E9, description = "Hooke's Law dynamometer reading weight & tension in Newtons."
        ),
        LabEquipmentSpec(
            id = "phys_beam_balance", catalogNumber = 6, name = "Physical / Beam Balance",
            domain = LabEquipmentDomain.PHYSICS, category = "Measurement", role = EquipmentRole.SENSOR_METER,
            material = EquipmentMaterial.BRASS_ALLOY, measurementUnit = "g", precisionStep = 0.01f,
            connectionPorts = listOf(ConnectionPortType.HOOK_LOAD),
            accentColorHex = 0xFFEAB308, description = "Knife-edge equal-arm comparison balance."
        ),
        // 7 - 15 Mechanics & Fluid Motion
        LabEquipmentSpec(
            id = "phys_slotted_weights", catalogNumber = 7, name = "Slotted Weights & Hanger",
            domain = LabEquipmentDomain.PHYSICS, category = "Mechanics", role = EquipmentRole.MECHANICS_RIG,
            material = EquipmentMaterial.BRASS_ALLOY, measurementUnit = "g", precisionStep = 10f,
            connectionPorts = listOf(ConnectionPortType.HOOK_LOAD),
            accentColorHex = 0xFFCA8A04, description = "Stackable 50 g calibrated brass masses for mechanics rigs."
        ),
        LabEquipmentSpec(
            id = "phys_stopwatch", catalogNumber = 8, name = "Stopwatch",
            domain = LabEquipmentDomain.PHYSICS, category = "Measurement", role = EquipmentRole.SENSOR_METER,
            material = EquipmentMaterial.DIGITAL_SENSOR, measurementUnit = "s", precisionStep = 0.01f,
            connectionPorts = listOf(ConnectionPortType.SUPPORT_MOUNT),
            accentColorHex = 0xFF10B981, description = "0.01 s digital chronograph for pendulum periods & cooling curves."
        ),
        LabEquipmentSpec(
            id = "phys_pendulum_bob", catalogNumber = 9, name = "Pendulum Setup",
            domain = LabEquipmentDomain.PHYSICS, category = "Mechanics", role = EquipmentRole.MECHANICS_RIG,
            material = EquipmentMaterial.BRASS_ALLOY, measurementUnit = "s", precisionStep = 0.01f,
            connectionPorts = listOf(ConnectionPortType.SUPPORT_MOUNT, ConnectionPortType.HOOK_LOAD),
            accentColorHex = 0xFFF59E0B, description = "Simple pendulum measuring g via T = 2pi*sqrt(L/g)."
        ),
        LabEquipmentSpec(
            id = "phys_inclined_plane", catalogNumber = 10, name = "Inclined Plane",
            domain = LabEquipmentDomain.PHYSICS, category = "Mechanics", role = EquipmentRole.MECHANICS_RIG,
            material = EquipmentMaterial.STAINLESS_STEEL, measurementUnit = "°", precisionStep = 1f,
            connectionPorts = listOf(ConnectionPortType.SUPPORT_MOUNT, ConnectionPortType.HOOK_LOAD),
            accentColorHex = 0xFF475569, description = "Adjustable 5–60° friction & normal-force ramp."
        ),
        LabEquipmentSpec(
            id = "phys_pulley_system", catalogNumber = 11, name = "Pulley System",
            domain = LabEquipmentDomain.PHYSICS, category = "Mechanics", role = EquipmentRole.MECHANICS_RIG,
            material = EquipmentMaterial.BRASS_ALLOY, measurementUnit = "N",
            connectionPorts = listOf(ConnectionPortType.HOOK_LOAD, ConnectionPortType.SUPPORT_MOUNT),
            accentColorHex = 0xFF64748B, description = "Low-friction Atwood & mechanical advantage pulley block."
        ),
        LabEquipmentSpec(
            id = "phys_friction_block", catalogNumber = 12, name = "Friction Block",
            domain = LabEquipmentDomain.PHYSICS, category = "Mechanics", role = EquipmentRole.MECHANICS_RIG,
            material = EquipmentMaterial.PORCELAIN_CERAMIC, measurementUnit = "μ", precisionStep = 0.01f,
            connectionPorts = listOf(ConnectionPortType.HOOK_LOAD),
            accentColorHex = 0xFFD97706, description = "Wooden/rubber slider block determining static & kinetic mu."
        ),
        LabEquipmentSpec(
            id = "phys_helical_spring", catalogNumber = 13, name = "Helical Spring",
            domain = LabEquipmentDomain.PHYSICS, category = "Mechanics", role = EquipmentRole.MECHANICS_RIG,
            material = EquipmentMaterial.STAINLESS_STEEL, measurementUnit = "N/m", precisionStep = 0.5f,
            connectionPorts = listOf(ConnectionPortType.HOOK_LOAD, ConnectionPortType.SUPPORT_MOUNT),
            accentColorHex = 0xFF94A3B8, description = "SHM oscillation spring obeying F = -kx."
        ),
        LabEquipmentSpec(
            id = "phys_overflow_can", catalogNumber = 14, name = "Overflow / Eureka Can",
            domain = LabEquipmentDomain.PHYSICS, category = "Fluids", role = EquipmentRole.VESSEL,
            material = EquipmentMaterial.STAINLESS_STEEL, capacityMl = 250f, measurementUnit = "mL",
            connectionPorts = listOf(ConnectionPortType.TOP_MOUTH, ConnectionPortType.DELIVERY_LINE, ConnectionPortType.DIP_PROBE),
            accentColorHex = 0xFF0EA5E9, description = "Archimedes displacement vessel channeling overflow to cylinder."
        ),
        LabEquipmentSpec(
            id = "phys_hydrometer", catalogNumber = 15, name = "Hydrometer",
            domain = LabEquipmentDomain.PHYSICS, category = "Fluids", role = EquipmentRole.THERMOMETER,
            material = EquipmentMaterial.SODA_LIME_GLASS, measurementUnit = "g/cm³", precisionStep = 0.005f,
            connectionPorts = listOf(ConnectionPortType.DIP_PROBE),
            accentColorHex = 0xFF06B6D4, description = "Buoyancy-calibrated glass float reading liquid relative density."
        ),
        // 16 - 24 Sound, Waves & Thermodynamics
        LabEquipmentSpec(
            id = "phys_tuning_fork", catalogNumber = 16, name = "Tuning Fork",
            domain = LabEquipmentDomain.PHYSICS, category = "Waves", role = EquipmentRole.SENSOR_METER,
            material = EquipmentMaterial.STAINLESS_STEEL, measurementUnit = "Hz", precisionStep = 1f,
            connectionPorts = listOf(ConnectionPortType.SUPPORT_MOUNT),
            accentColorHex = 0xFF38BDF8, description = "Resonance acoustic fork (256 / 440 / 512 Hz) with real tone output."
        ),
        LabEquipmentSpec(
            id = "phys_resonance_tube", catalogNumber = 17, name = "Resonance Tube",
            domain = LabEquipmentDomain.PHYSICS, category = "Waves", role = EquipmentRole.VESSEL,
            material = EquipmentMaterial.BOROSILICATE_GLASS, capacityMl = 300f, measurementUnit = "cm", precisionStep = 0.2f,
            connectionPorts = listOf(ConnectionPortType.TOP_MOUTH, ConnectionPortType.SIDE_CLAMP),
            accentColorHex = 0xFF0284C7, description = "Standing air-column tube measuring speed of sound c_air."
        ),
        LabEquipmentSpec(
            id = "phys_sonometer", catalogNumber = 18, name = "Sonometer",
            domain = LabEquipmentDomain.PHYSICS, category = "Waves", role = EquipmentRole.MECHANICS_RIG,
            material = EquipmentMaterial.BRASS_ALLOY, measurementUnit = "Hz",
            connectionPorts = listOf(ConnectionPortType.HOOK_LOAD),
            accentColorHex = 0xFFB45309, description = "Vibrating wire laws verifying f = (1/2L)*sqrt(T/mu)."
        ),
        LabEquipmentSpec(
            id = "phys_calorimeter", catalogNumber = 19, name = "Calorimeter",
            domain = LabEquipmentDomain.PHYSICS, category = "Thermodynamics", role = EquipmentRole.VESSEL,
            material = EquipmentMaterial.COPPER_METAL, capacityMl = 200f, measurementUnit = "°C", precisionStep = 0.1f,
            connectionPorts = listOf(ConnectionPortType.TOP_MOUTH, ConnectionPortType.DIP_PROBE, ConnectionPortType.BOTTOM_HEAT),
            accentColorHex = 0xFFD97706, description = "Insulated copper calorimeter for specific heat & latent heat."
        ),
        LabEquipmentSpec(
            id = "phys_lab_thermometer", catalogNumber = 20, name = "Physics Thermometer",
            domain = LabEquipmentDomain.PHYSICS, category = "Thermodynamics", role = EquipmentRole.THERMOMETER,
            material = EquipmentMaterial.SODA_LIME_GLASS, measurementUnit = "°C", precisionStep = 0.1f,
            connectionPorts = listOf(ConnectionPortType.DIP_PROBE, ConnectionPortType.TOP_MOUTH, ConnectionPortType.SIDE_CLAMP),
            accentColorHex = 0xFFEF4444, description = "Dual °C/K immersion probe with realistic thermal lag curve."
        ),
        LabEquipmentSpec(
            id = "phys_manometer", catalogNumber = 21, name = "Manometer",
            domain = LabEquipmentDomain.PHYSICS, category = "Fluids", role = EquipmentRole.SENSOR_METER,
            material = EquipmentMaterial.BOROSILICATE_GLASS, measurementUnit = "kPa", precisionStep = 0.1f,
            connectionPorts = listOf(ConnectionPortType.DELIVERY_LINE, ConnectionPortType.SIDE_CLAMP),
            accentColorHex = 0xFF0EA5E9, description = "U-tube pressure gauge reading P_gas = P_atm + rho*g*h."
        ),
        LabEquipmentSpec(
            id = "phys_barometer", catalogNumber = 22, name = "Barometer",
            domain = LabEquipmentDomain.PHYSICS, category = "Fluids", role = EquipmentRole.SENSOR_METER,
            material = EquipmentMaterial.BRASS_ALLOY, measurementUnit = "atm", precisionStep = 0.001f,
            connectionPorts = listOf(ConnectionPortType.SUPPORT_MOUNT),
            accentColorHex = 0xFFEAB308, description = "Precision atmospheric barometer displaying Pa / kPa / atm / mmHg."
        ),
        LabEquipmentSpec(
            id = "phys_magnet_bar", catalogNumber = 23, name = "Bar & Horseshoe Magnet",
            domain = LabEquipmentDomain.PHYSICS, category = "Magnetism", role = EquipmentRole.MECHANICS_RIG,
            material = EquipmentMaterial.STAINLESS_STEEL, measurementUnit = "mT",
            connectionPorts = listOf(ConnectionPortType.SUPPORT_MOUNT),
            accentColorHex = 0xFFEF4444, description = "Alnico dipole magnet inducing eddy currents, compass deflection & flux."
        ),
        LabEquipmentSpec(
            id = "phys_magnetic_compass", catalogNumber = 24, name = "Magnetic Compass",
            domain = LabEquipmentDomain.PHYSICS, category = "Magnetism", role = EquipmentRole.SENSOR_METER,
            material = EquipmentMaterial.BRASS_ALLOY, measurementUnit = "°", precisionStep = 1f,
            connectionPorts = listOf(ConnectionPortType.SUPPORT_MOUNT),
            accentColorHex = 0xFF14B8A6, description = "Low-friction magnetized needle mapping B-field vectors."
        ),
        // 25 - 39 Electricity & Circuits
        LabEquipmentSpec(
            id = "phys_galvanometer", catalogNumber = 25, name = "Galvanometer",
            domain = LabEquipmentDomain.PHYSICS, category = "Electricity", role = EquipmentRole.ELECTRICAL_METER,
            material = EquipmentMaterial.DIGITAL_SENSOR, measurementUnit = "mA", precisionStep = 0.1f,
            connectionPorts = listOf(ConnectionPortType.ELECTRICAL_POS, ConnectionPortType.ELECTRICAL_NEG),
            accentColorHex = 0xFFF59E0B, description = "Center-zero microammeter detecting bridge null & EM induction."
        ),
        LabEquipmentSpec(
            id = "phys_ammeter", catalogNumber = 26, name = "Ammeter (0–5 A)",
            domain = LabEquipmentDomain.PHYSICS, category = "Electricity", role = EquipmentRole.ELECTRICAL_METER,
            material = EquipmentMaterial.DIGITAL_SENSOR, measurementUnit = "A", precisionStep = 0.01f,
            connectionPorts = listOf(ConnectionPortType.ELECTRICAL_POS, ConnectionPortType.ELECTRICAL_NEG),
            accentColorHex = 0xFFEF4444, description = "Series low-resistance meter reading circuit current I in Amperes."
        ),
        LabEquipmentSpec(
            id = "phys_voltmeter", catalogNumber = 27, name = "Voltmeter (0–20 V)",
            domain = LabEquipmentDomain.PHYSICS, category = "Electricity", role = EquipmentRole.ELECTRICAL_METER,
            material = EquipmentMaterial.DIGITAL_SENSOR, measurementUnit = "V", precisionStep = 0.01f,
            connectionPorts = listOf(ConnectionPortType.ELECTRICAL_POS, ConnectionPortType.ELECTRICAL_NEG),
            accentColorHex = 0xFF3B82F6, description = "Parallel high-impedance voltmeter measuring potential difference V."
        ),
        LabEquipmentSpec(
            id = "phys_multimeter", catalogNumber = 28, name = "Digital Multimeter",
            domain = LabEquipmentDomain.PHYSICS, category = "Electricity", role = EquipmentRole.ELECTRICAL_METER,
            material = EquipmentMaterial.DIGITAL_SENSOR, measurementUnit = "V/A/Ω", precisionStep = 0.01f,
            connectionPorts = listOf(ConnectionPortType.ELECTRICAL_POS, ConnectionPortType.ELECTRICAL_NEG),
            accentColorHex = 0xFFEAB308, description = "True-RMS meter measuring DC/AC Volts, Current & Resistance."
        ),
        LabEquipmentSpec(
            id = "phys_battery_pack", catalogNumber = 29, name = "Battery / DC Power Supply",
            domain = LabEquipmentDomain.PHYSICS, category = "Electricity", role = EquipmentRole.ELECTRICAL_SOURCE,
            material = EquipmentMaterial.DIGITAL_SENSOR, measurementUnit = "V", precisionStep = 0.5f,
            connectionPorts = listOf(ConnectionPortType.ELECTRICAL_POS, ConnectionPortType.ELECTRICAL_NEG),
            accentColorHex = 0xFF10B981, description = "Variable 1.5–24 V regulated DC source driving connected loops."
        ),
        LabEquipmentSpec(
            id = "phys_resistor_box", catalogNumber = 30, name = "Resistor & Resistance Box",
            domain = LabEquipmentDomain.PHYSICS, category = "Electricity", role = EquipmentRole.ELECTRICAL_LOAD,
            material = EquipmentMaterial.BRASS_ALLOY, measurementUnit = "Ω", precisionStep = 1f,
            connectionPorts = listOf(ConnectionPortType.ELECTRICAL_POS, ConnectionPortType.ELECTRICAL_NEG),
            accentColorHex = 0xFFD97706, description = "Precision 1–1000 Ω decade load obeying V = IR."
        ),
        LabEquipmentSpec(
            id = "phys_rheostat", catalogNumber = 31, name = "Rheostat (Variable Resistor)",
            domain = LabEquipmentDomain.PHYSICS, category = "Electricity", role = EquipmentRole.ELECTRICAL_LOAD,
            material = EquipmentMaterial.PORCELAIN_CERAMIC, measurementUnit = "Ω", precisionStep = 0.5f,
            connectionPorts = listOf(ConnectionPortType.ELECTRICAL_POS, ConnectionPortType.ELECTRICAL_NEG),
            accentColorHex = 0xFFF97316, description = "Sliding wire-wound resistor controlling circuit current smoothly."
        ),
        LabEquipmentSpec(
            id = "phys_plug_key", catalogNumber = 32, name = "Plug Key / Switch",
            domain = LabEquipmentDomain.PHYSICS, category = "Electricity", role = EquipmentRole.ELECTRICAL_LOAD,
            material = EquipmentMaterial.BRASS_ALLOY,
            connectionPorts = listOf(ConnectionPortType.ELECTRICAL_POS, ConnectionPortType.ELECTRICAL_NEG),
            accentColorHex = 0xFF64748B, description = "Tactile ON/OFF circuit breaker with mechanical click."
        ),
        LabEquipmentSpec(
            id = "phys_connecting_wires", catalogNumber = 33, name = "Connecting Wires",
            domain = LabEquipmentDomain.PHYSICS, category = "Electricity", role = EquipmentRole.ELECTRICAL_WIRE,
            material = EquipmentMaterial.COPPER_METAL,
            connectionPorts = listOf(ConnectionPortType.ELECTRICAL_POS, ConnectionPortType.ELECTRICAL_NEG),
            accentColorHex = 0xFFEF4444, description = "Low-resistance insulated copper leads linking electrical terminals."
        ),
        LabEquipmentSpec(
            id = "phys_meter_bridge", catalogNumber = 34, name = "Meter Bridge",
            domain = LabEquipmentDomain.PHYSICS, category = "Electricity", role = EquipmentRole.ELECTRICAL_LOAD,
            material = EquipmentMaterial.BRASS_ALLOY, measurementUnit = "cm", precisionStep = 0.1f,
            connectionPorts = listOf(ConnectionPortType.ELECTRICAL_POS, ConnectionPortType.ELECTRICAL_NEG),
            accentColorHex = 0xFFB45309, description = "100 cm Wheatstone bridge finding unknown resistance R_x."
        ),
        LabEquipmentSpec(
            id = "phys_potentiometer", catalogNumber = 35, name = "Potentiometer",
            domain = LabEquipmentDomain.PHYSICS, category = "Electricity", role = EquipmentRole.ELECTRICAL_LOAD,
            material = EquipmentMaterial.BRASS_ALLOY, measurementUnit = "V", precisionStep = 0.01f,
            connectionPorts = listOf(ConnectionPortType.ELECTRICAL_POS, ConnectionPortType.ELECTRICAL_NEG),
            accentColorHex = 0xFFCA8A04, description = "Zero-current null method comparing cell EMF and internal r."
        ),
        LabEquipmentSpec(
            id = "phys_capacitor", catalogNumber = 36, name = "Capacitor",
            domain = LabEquipmentDomain.PHYSICS, category = "Electricity", role = EquipmentRole.ELECTRICAL_LOAD,
            material = EquipmentMaterial.COPPER_METAL, measurementUnit = "μF", precisionStep = 10f,
            connectionPorts = listOf(ConnectionPortType.ELECTRICAL_POS, ConnectionPortType.ELECTRICAL_NEG),
            accentColorHex = 0xFF38BDF8, description = "RC time-constant charge/discharge storage element."
        ),
        LabEquipmentSpec(
            id = "phys_inductor_coil", catalogNumber = 37, name = "Inductor Coil / Solenoid",
            domain = LabEquipmentDomain.PHYSICS, category = "Electricity", role = EquipmentRole.ELECTRICAL_LOAD,
            material = EquipmentMaterial.COPPER_METAL, measurementUnit = "mH", precisionStep = 5f,
            connectionPorts = listOf(ConnectionPortType.ELECTRICAL_POS, ConnectionPortType.ELECTRICAL_NEG),
            accentColorHex = 0xFFEA580C, description = "Copper-wound solenoid creating axial magnetic field B = mu_0*n*I."
        ),
        LabEquipmentSpec(
            id = "phys_oscilloscope", catalogNumber = 38, name = "Oscilloscope (CRO)",
            domain = LabEquipmentDomain.PHYSICS, category = "Electronics", role = EquipmentRole.ELECTRICAL_METER,
            material = EquipmentMaterial.DIGITAL_SENSOR, measurementUnit = "ms/div", precisionStep = 0.1f,
            connectionPorts = listOf(ConnectionPortType.ELECTRICAL_POS, ConnectionPortType.ELECTRICAL_NEG),
            accentColorHex = 0xFF10B981, description = "Live waveform analyzer plotting V(t) across connected circuits."
        ),
        LabEquipmentSpec(
            id = "phys_signal_generator", catalogNumber = 39, name = "Signal Generator",
            domain = LabEquipmentDomain.PHYSICS, category = "Electronics", role = EquipmentRole.ELECTRICAL_SOURCE,
            material = EquipmentMaterial.DIGITAL_SENSOR, measurementUnit = "Hz", precisionStep = 10f,
            connectionPorts = listOf(ConnectionPortType.ELECTRICAL_POS, ConnectionPortType.ELECTRICAL_NEG),
            accentColorHex = 0xFF6366F1, description = "Programmable Sine / Square / Triangle wave AC excitation source."
        ),
        // 40 - 50 Optics & Lab Dynamics
        LabEquipmentSpec(
            id = "phys_light_bulb", catalogNumber = 40, name = "Light Bulb / Lamp",
            domain = LabEquipmentDomain.PHYSICS, category = "Electricity", role = EquipmentRole.ELECTRICAL_LOAD,
            material = EquipmentMaterial.SODA_LIME_GLASS, measurementUnit = "W",
            connectionPorts = listOf(ConnectionPortType.ELECTRICAL_POS, ConnectionPortType.ELECTRICAL_NEG),
            accentColorHex = 0xFFFACC15, description = "Incandescent/LED test load glowing proportionally to power V*I."
        ),
        LabEquipmentSpec(
            id = "phys_optical_bench", catalogNumber = 41, name = "Optical Bench",
            domain = LabEquipmentDomain.PHYSICS, category = "Optics", role = EquipmentRole.OPTICAL_BENCH,
            material = EquipmentMaterial.STAINLESS_STEEL, measurementUnit = "cm", precisionStep = 0.5f,
            connectionPorts = listOf(ConnectionPortType.OPTIC_AXIS, ConnectionPortType.SUPPORT_MOUNT),
            accentColorHex = 0xFF475569, description = "Graduated linear track aligning sources, lenses, mirrors & screens."
        ),
        LabEquipmentSpec(
            id = "phys_convex_lens", catalogNumber = 42, name = "Convex Lens (f = 15 cm)",
            domain = LabEquipmentDomain.PHYSICS, category = "Optics", role = EquipmentRole.OPTICAL_ELEMENT,
            material = EquipmentMaterial.OPTICAL_CROWN_GLASS, measurementUnit = "cm", precisionStep = 1f,
            connectionPorts = listOf(ConnectionPortType.OPTIC_AXIS),
            accentColorHex = 0xFF7DD3FC, description = "Converging biconvex glass lens solving 1/f = 1/v - 1/u."
        ),
        LabEquipmentSpec(
            id = "phys_concave_lens", catalogNumber = 43, name = "Concave Lens (f = -15 cm)",
            domain = LabEquipmentDomain.PHYSICS, category = "Optics", role = EquipmentRole.OPTICAL_ELEMENT,
            material = EquipmentMaterial.OPTICAL_CROWN_GLASS, measurementUnit = "cm", precisionStep = 1f,
            connectionPorts = listOf(ConnectionPortType.OPTIC_AXIS),
            accentColorHex = 0xFF93C5FD, description = "Diverging biconcave lens forming virtual diminished rays."
        ),
        LabEquipmentSpec(
            id = "phys_concave_mirror", catalogNumber = 44, name = "Concave Mirror",
            domain = LabEquipmentDomain.PHYSICS, category = "Optics", role = EquipmentRole.OPTICAL_ELEMENT,
            material = EquipmentMaterial.OPTICAL_CROWN_GLASS, measurementUnit = "cm", precisionStep = 1f,
            connectionPorts = listOf(ConnectionPortType.OPTIC_AXIS),
            accentColorHex = 0xFFE2E8F0, description = "Silvered converging spherical mirror solving 1/f = 1/v + 1/u."
        ),
        LabEquipmentSpec(
            id = "phys_convex_mirror", catalogNumber = 45, name = "Convex Mirror",
            domain = LabEquipmentDomain.PHYSICS, category = "Optics", role = EquipmentRole.OPTICAL_ELEMENT,
            material = EquipmentMaterial.OPTICAL_CROWN_GLASS, measurementUnit = "cm", precisionStep = 1f,
            connectionPorts = listOf(ConnectionPortType.OPTIC_AXIS),
            accentColorHex = 0xFFCBD5E1, description = "Wide-angle diverging spherical mirror."
        ),
        LabEquipmentSpec(
            id = "phys_glass_prism", catalogNumber = 46, name = "Glass Prism (60°)",
            domain = LabEquipmentDomain.PHYSICS, category = "Optics", role = EquipmentRole.OPTICAL_ELEMENT,
            material = EquipmentMaterial.OPTICAL_CROWN_GLASS, measurementUnit = "°", precisionStep = 0.5f,
            connectionPorts = listOf(ConnectionPortType.OPTIC_AXIS),
            accentColorHex = 0xFF38BDF8, description = "Equilateral crown prism dispersing white light into VIBGYOR spectrum."
        ),
        LabEquipmentSpec(
            id = "phys_glass_slab", catalogNumber = 47, name = "Rectangular Glass Slab",
            domain = LabEquipmentDomain.PHYSICS, category = "Optics", role = EquipmentRole.OPTICAL_ELEMENT,
            material = EquipmentMaterial.OPTICAL_CROWN_GLASS, measurementUnit = "n", precisionStep = 0.01f,
            connectionPorts = listOf(ConnectionPortType.OPTIC_AXIS),
            accentColorHex = 0xFF67E8F9, description = "Parallel-sided glass block demonstrating Snell's law & lateral shift."
        ),
        LabEquipmentSpec(
            id = "phys_ray_box", catalogNumber = 48, name = "Light Source / Ray Box",
            domain = LabEquipmentDomain.PHYSICS, category = "Optics", role = EquipmentRole.OPTICAL_SOURCE,
            material = EquipmentMaterial.DIGITAL_SENSOR, measurementUnit = "nm",
            connectionPorts = listOf(ConnectionPortType.OPTIC_AXIS, ConnectionPortType.ELECTRICAL_POS),
            accentColorHex = 0xFFFDE047, description = "Collimated white/laser ray emitter illuminating aligned optical elements."
        ),
        LabEquipmentSpec(
            id = "phys_electroscope", catalogNumber = 49, name = "Gold-Leaf Electroscope",
            domain = LabEquipmentDomain.PHYSICS, category = "Electrostatics", role = EquipmentRole.SENSOR_METER,
            material = EquipmentMaterial.SODA_LIME_GLASS, measurementUnit = "kV",
            connectionPorts = listOf(ConnectionPortType.TOP_MOUTH),
            accentColorHex = 0xFFFACC15, description = "Delicate gold leaves diverging proportionally to electrostatic charge."
        ),
        LabEquipmentSpec(
            id = "phys_air_track", catalogNumber = 50, name = "Pendulum / Air Track Rig",
            domain = LabEquipmentDomain.PHYSICS, category = "Mechanics", role = EquipmentRole.MECHANICS_RIG,
            material = EquipmentMaterial.STAINLESS_STEEL, measurementUnit = "m/s", precisionStep = 0.01f,
            connectionPorts = listOf(ConnectionPortType.SUPPORT_MOUNT),
            accentColorHex = 0xFF0EA5E9, description = "Air-cushioned near-frictionless track for elastic & inelastic collisions."
        )
    )

    val ALL_EQUIPMENTS: List<LabEquipmentSpec> by lazy { CHEMISTRY_EQUIPMENTS + PHYSICS_EQUIPMENTS }

    fun findById(id: String): LabEquipmentSpec? = ALL_EQUIPMENTS.firstOrNull { it.id == id }
}

// ==================== 25 CHEMICAL & 30 PHYSICAL QUANTITIES + SI UNITS ====================

object LabQuantitiesCatalog {

    val CHEMICAL_QUANTITIES_25: List<PhysicalChemicalQuantitySpec> = listOf(
        PhysicalChemicalQuantitySpec("cq_1", 1, "Amount of Substance", "n", FormulaSubject.CHEMISTRY, "mole", "mol", "N", listOf("mmol", "kmol")),
        PhysicalChemicalQuantitySpec("cq_2", 2, "Molar Mass", "M", FormulaSubject.CHEMISTRY, "kilogram per mole", "g/mol", "M N^-1", listOf("kg/mol")),
        PhysicalChemicalQuantitySpec("cq_3", 3, "Atomic / Molecular Mass", "m_a", FormulaSubject.CHEMISTRY, "unified atomic mass unit", "u", "M", listOf("Da", "kg")),
        PhysicalChemicalQuantitySpec("cq_4", 4, "Molarity (Molar Conc.)", "M, c", FormulaSubject.CHEMISTRY, "mole per cubic meter", "mol/L", "N L^-3", listOf("M", "mmol/L")),
        PhysicalChemicalQuantitySpec("cq_5", 5, "Molality", "m, b", FormulaSubject.CHEMISTRY, "mole per kilogram", "mol/kg", "N M^-1", listOf("m")),
        PhysicalChemicalQuantitySpec("cq_6", 6, "Normality", "N", FormulaSubject.CHEMISTRY, "equivalent per liter", "eq/L", "N L^-3", listOf("N")),
        PhysicalChemicalQuantitySpec("cq_7", 7, "Mole Fraction", "X", FormulaSubject.CHEMISTRY, "dimensionless", "1", "1", listOf("% mol")),
        PhysicalChemicalQuantitySpec("cq_8", 8, "Mass Percent", "% w/w", FormulaSubject.CHEMISTRY, "percent", "%", "1", listOf("mg/g")),
        PhysicalChemicalQuantitySpec("cq_9", 9, "Volume Percent", "% v/v", FormulaSubject.CHEMISTRY, "percent", "%", "1", listOf("mL/L")),
        PhysicalChemicalQuantitySpec("cq_10", 10, "Parts per Million", "ppm", FormulaSubject.CHEMISTRY, "milligram per kilogram", "mg/kg", "1", listOf("mg/L", "ppb")),
        PhysicalChemicalQuantitySpec("cq_11", 11, "Enthalpy Change", "ΔH", FormulaSubject.CHEMISTRY, "joule per mole", "kJ/mol", "M L^2 T^-2 N^-1", listOf("J", "kcal/mol")),
        PhysicalChemicalQuantitySpec("cq_12", 12, "Entropy Change", "ΔS", FormulaSubject.CHEMISTRY, "joule per mole kelvin", "J/(mol·K)", "M L^2 T^-2 Θ^-1 N^-1", listOf("kJ/(mol·K)")),
        PhysicalChemicalQuantitySpec("cq_13", 13, "Gibbs Free Energy", "ΔG", FormulaSubject.CHEMISTRY, "joule per mole", "kJ/mol", "M L^2 T^-2 N^-1", listOf("J/mol")),
        PhysicalChemicalQuantitySpec("cq_14", 14, "Activation Energy", "E_a", FormulaSubject.CHEMISTRY, "joule per mole", "kJ/mol", "M L^2 T^-2 N^-1", listOf("J/mol")),
        PhysicalChemicalQuantitySpec("cq_15", 15, "Rate of Reaction", "r", FormulaSubject.CHEMISTRY, "mole per liter second", "mol/(L·s)", "N L^-3 T^-1", listOf("M/min")),
        PhysicalChemicalQuantitySpec("cq_16", 16, "Rate Constant (1st Order)", "k", FormulaSubject.CHEMISTRY, "reciprocal second", "s^-1", "T^-1", listOf("min^-1", "L/(mol·s)")),
        PhysicalChemicalQuantitySpec("cq_17", 17, "Equilibrium Constant", "K_c / K_p", FormulaSubject.CHEMISTRY, "concentration ratio", "dimensionless", "1", listOf("atm^Δn")),
        PhysicalChemicalQuantitySpec("cq_18", 18, "pH / pOH Value", "pH", FormulaSubject.CHEMISTRY, "logarithmic H+ scale", "pH", "1", listOf("pOH")),
        PhysicalChemicalQuantitySpec("cq_19", 19, "Acid Dissociation Const.", "K_a", FormulaSubject.CHEMISTRY, "mole per liter", "mol/L", "N L^-3", listOf("pK_a")),
        PhysicalChemicalQuantitySpec("cq_20", 20, "Solubility Product", "K_sp", FormulaSubject.CHEMISTRY, "concentration product", "(mol/L)^n", "(N L^-3)^n", listOf("M^2", "M^3")),
        PhysicalChemicalQuantitySpec("cq_21", 21, "Standard Electrode Potential", "E°", FormulaSubject.CHEMISTRY, "volt", "V", "M L^2 T^-3 I^-1", listOf("mV")),
        PhysicalChemicalQuantitySpec("cq_22", 22, "Faraday Constant / Charge", "F, Q", FormulaSubject.CHEMISTRY, "coulomb per mole", "C/mol", "T I N^-1", listOf("96485 C/mol")),
        PhysicalChemicalQuantitySpec("cq_23", 23, "Osmotic Pressure", "Π", FormulaSubject.CHEMISTRY, "pascal", "Pa", "M L^-1 T^-2", listOf("kPa", "atm")),
        PhysicalChemicalQuantitySpec("cq_24", 24, "Molar Volume (STP)", "V_m", FormulaSubject.CHEMISTRY, "cubic meter per mole", "L/mol", "L^3 N^-1", listOf("22.414 L/mol")),
        PhysicalChemicalQuantitySpec("cq_25", 25, "Percentage Yield", "% Yield", FormulaSubject.CHEMISTRY, "percent", "%", "1", listOf("ratio"))
    )

    val PHYSICAL_QUANTITIES_30: List<PhysicalChemicalQuantitySpec> = listOf(
        PhysicalChemicalQuantitySpec("pq_1", 1, "Length / Displacement", "l, d, s", FormulaSubject.PHYSICS, "meter", "m", "L", listOf("mm", "cm", "km", "in")),
        PhysicalChemicalQuantitySpec("pq_2", 2, "Mass", "m", FormulaSubject.PHYSICS, "kilogram", "kg", "M", listOf("mg", "g", "t")),
        PhysicalChemicalQuantitySpec("pq_3", 3, "Time", "t", FormulaSubject.PHYSICS, "second", "s", "T", listOf("ms", "min", "h")),
        PhysicalChemicalQuantitySpec("pq_4", 4, "Velocity", "v", FormulaSubject.PHYSICS, "meter per second", "m/s", "L T^-1", listOf("km/h")),
        PhysicalChemicalQuantitySpec("pq_5", 5, "Acceleration", "a", FormulaSubject.PHYSICS, "meter per second²", "m/s²", "L T^-2", listOf("g_0")),
        PhysicalChemicalQuantitySpec("pq_6", 6, "Force", "F", FormulaSubject.PHYSICS, "newton", "N", "M L T^-2", listOf("kN", "dyne")),
        PhysicalChemicalQuantitySpec("pq_7", 7, "Linear Momentum", "p", FormulaSubject.PHYSICS, "kilogram meter per sec", "kg·m/s", "M L T^-1", listOf("N·s")),
        PhysicalChemicalQuantitySpec("pq_8", 8, "Impulse", "J", FormulaSubject.PHYSICS, "newton second", "N·s", "M L T^-1", listOf("kg·m/s")),
        PhysicalChemicalQuantitySpec("pq_9", 9, "Work / Energy", "W, E", FormulaSubject.PHYSICS, "joule", "J", "M L^2 T^-2", listOf("kJ", "cal", "eV", "kWh")),
        PhysicalChemicalQuantitySpec("pq_10", 10, "Power", "P", FormulaSubject.PHYSICS, "watt", "W", "M L^2 T^-3", listOf("kW", "hp")),
        PhysicalChemicalQuantitySpec("pq_11", 11, "Pressure / Stress", "P, σ", FormulaSubject.PHYSICS, "pascal", "Pa", "M L^-1 T^-2", listOf("kPa", "atm", "bar")),
        PhysicalChemicalQuantitySpec("pq_12", 12, "Density", "ρ", FormulaSubject.PHYSICS, "kilogram per meter³", "kg/m³", "M L^-3", listOf("g/cm³", "g/mL")),
        PhysicalChemicalQuantitySpec("pq_13", 13, "Torque / Moment", "τ", FormulaSubject.PHYSICS, "newton meter", "N·m", "M L^2 T^-2", listOf("N·cm")),
        PhysicalChemicalQuantitySpec("pq_14", 14, "Angular Velocity", "ω", FormulaSubject.PHYSICS, "radian per second", "rad/s", "T^-1", listOf("rpm", "deg/s")),
        PhysicalChemicalQuantitySpec("pq_15", 15, "Moment of Inertia", "I", FormulaSubject.PHYSICS, "kilogram meter²", "kg·m²", "M L^2", listOf("g·cm²")),
        PhysicalChemicalQuantitySpec("pq_16", 16, "Frequency", "f, ν", FormulaSubject.PHYSICS, "hertz", "Hz", "T^-1", listOf("kHz", "MHz")),
        PhysicalChemicalQuantitySpec("pq_17", 17, "Wavelength", "λ", FormulaSubject.PHYSICS, "meter", "m", "L", listOf("nm", "mm")),
        PhysicalChemicalQuantitySpec("pq_18", 18, "Temperature", "T", FormulaSubject.PHYSICS, "kelvin", "K", "Θ", listOf("°C", "°F")),
        PhysicalChemicalQuantitySpec("pq_19", 19, "Heat Capacity / Specific Heat", "c", FormulaSubject.PHYSICS, "joule per kg kelvin", "J/(kg·K)", "L^2 T^-2 Θ^-1", listOf("J/(g·°C)")),
        PhysicalChemicalQuantitySpec("pq_20", 20, "Electric Charge", "q, Q", FormulaSubject.PHYSICS, "coulomb", "C", "I T", listOf("mC", "μC", "e")),
        PhysicalChemicalQuantitySpec("pq_21", 21, "Electric Current", "I", FormulaSubject.PHYSICS, "ampere", "A", "I", listOf("mA", "μA")),
        PhysicalChemicalQuantitySpec("pq_22", 22, "Voltage / EMF", "V, ε", FormulaSubject.PHYSICS, "volt", "V", "M L^2 T^-3 I^-1", listOf("mV", "kV")),
        PhysicalChemicalQuantitySpec("pq_23", 23, "Electrical Resistance", "R", FormulaSubject.PHYSICS, "ohm", "Ω", "M L^2 T^-3 I^-2", listOf("kΩ", "MΩ")),
        PhysicalChemicalQuantitySpec("pq_24", 24, "Capacitance", "C", FormulaSubject.PHYSICS, "farad", "F", "M^-1 L^-2 T^4 I^2", listOf("μF", "nF", "pF")),
        PhysicalChemicalQuantitySpec("pq_25", 25, "Inductance", "L", FormulaSubject.PHYSICS, "henry", "H", "M L^2 T^-2 I^-2", listOf("mH", "μH")),
        PhysicalChemicalQuantitySpec("pq_26", 26, "Magnetic Field", "B", FormulaSubject.PHYSICS, "tesla", "T", "M T^-2 I^-1", listOf("mT", "G")),
        PhysicalChemicalQuantitySpec("pq_27", 27, "Magnetic Flux", "Φ_B", FormulaSubject.PHYSICS, "weber", "Wb", "M L^2 T^-2 I^-1", listOf("mWb")),
        PhysicalChemicalQuantitySpec("pq_28", 28, "Luminous Intensity", "I_v", FormulaSubject.PHYSICS, "candela", "cd", "J", listOf("lm/sr")),
        PhysicalChemicalQuantitySpec("pq_29", 29, "Refractive Index", "n", FormulaSubject.PHYSICS, "dimensionless", "1", "1", listOf("c/v")),
        PhysicalChemicalQuantitySpec("pq_30", 30, "Young's Modulus", "Y", FormulaSubject.PHYSICS, "pascal", "Pa", "M L^-1 T^-2", listOf("GPa", "N/mm²"))
    )
}

object LabUnitConverter {

    val CATEGORIES: List<UnitCategorySpec> = listOf(
        UnitCategorySpec(
            "length", "Length", listOf(
                UnitDefinition("m", "Meter", 1.0),
                UnitDefinition("cm", "Centimeter", 0.01),
                UnitDefinition("mm", "Millimeter", 0.001),
                UnitDefinition("km", "Kilometer", 1000.0),
                UnitDefinition("nm", "Nanometer", 1e-9),
                UnitDefinition("in", "Inch", 0.0254),
                UnitDefinition("ft", "Foot", 0.3048)
            )
        ),
        UnitCategorySpec(
            "area", "Area", listOf(
                UnitDefinition("m²", "Square meter", 1.0),
                UnitDefinition("cm²", "Square cm", 1e-4),
                UnitDefinition("mm²", "Square mm", 1e-6),
                UnitDefinition("km²", "Square km", 1e6)
            )
        ),
        UnitCategorySpec(
            "volume", "Volume", listOf(
                UnitDefinition("L", "Liter", 1.0),
                UnitDefinition("mL", "Milliliter / cm³", 0.001),
                UnitDefinition("m³", "Cubic meter", 1000.0),
                UnitDefinition("μL", "Microliter", 1e-6)
            )
        ),
        UnitCategorySpec(
            "mass", "Mass", listOf(
                UnitDefinition("kg", "Kilogram", 1.0),
                UnitDefinition("g", "Gram", 0.001),
                UnitDefinition("mg", "Milligram", 1e-6),
                UnitDefinition("μg", "Microgram", 1e-9),
                UnitDefinition("t", "Metric ton", 1000.0),
                UnitDefinition("u", "Dalton (u)", 1.6605390666e-27)
            )
        ),
        UnitCategorySpec(
            "time", "Time", listOf(
                UnitDefinition("s", "Second", 1.0),
                UnitDefinition("ms", "Millisecond", 0.001),
                UnitDefinition("min", "Minute", 60.0),
                UnitDefinition("h", "Hour", 3600.0)
            )
        ),
        UnitCategorySpec(
            "temperature", "Temperature", listOf(
                // Base unit = Kelvin
                UnitDefinition("K", "Kelvin", 1.0, 0.0),
                UnitDefinition("°C", "Celsius", 1.0, 273.15),
                UnitDefinition("°F", "Fahrenheit", 5.0 / 9.0, 273.15 - 32.0 * (5.0 / 9.0))
            )
        ),
        UnitCategorySpec(
            "pressure", "Pressure", listOf(
                UnitDefinition("Pa", "Pascal", 1.0),
                UnitDefinition("kPa", "Kilopascal", 1000.0),
                UnitDefinition("atm", "Atmosphere", 101_325.0),
                UnitDefinition("bar", "Bar", 100_000.0),
                UnitDefinition("mmHg", "Torr / mmHg", 133.322368)
            )
        ),
        UnitCategorySpec(
            "force", "Force", listOf(
                UnitDefinition("N", "Newton", 1.0),
                UnitDefinition("kN", "Kilonewton", 1000.0),
                UnitDefinition("dyne", "Dyne", 1e-5)
            )
        ),
        UnitCategorySpec(
            "energy", "Energy", listOf(
                UnitDefinition("J", "Joule", 1.0),
                UnitDefinition("kJ", "Kilojoule", 1000.0),
                UnitDefinition("cal", "Calorie", 4.184),
                UnitDefinition("kcal", "Kilocalorie", 4184.0),
                UnitDefinition("eV", "Electron-volt", 1.602176634e-19),
                UnitDefinition("kWh", "Kilowatt-hour", 3_600_000.0)
            )
        ),
        UnitCategorySpec(
            "power", "Power", listOf(
                UnitDefinition("W", "Watt", 1.0),
                UnitDefinition("kW", "Kilowatt", 1000.0),
                UnitDefinition("mW", "Milliwatt", 0.001),
                UnitDefinition("hp", "Horsepower", 745.7)
            )
        ),
        UnitCategorySpec(
            "density", "Density", listOf(
                UnitDefinition("kg/m³", "kg/m³", 1.0),
                UnitDefinition("g/cm³", "g/cm³ (g/mL)", 1000.0)
            )
        ),
        UnitCategorySpec(
            "velocity", "Velocity", listOf(
                UnitDefinition("m/s", "Meter/sec", 1.0),
                UnitDefinition("km/h", "km/hour", 1.0 / 3.6)
            )
        ),
        UnitCategorySpec(
            "acceleration", "Acceleration", listOf(
                UnitDefinition("m/s²", "m/s²", 1.0),
                UnitDefinition("g₀", "Standard g", 9.80665)
            )
        ),
        UnitCategorySpec(
            "frequency", "Frequency", listOf(
                UnitDefinition("Hz", "Hertz", 1.0),
                UnitDefinition("kHz", "Kilohertz", 1000.0),
                UnitDefinition("MHz", "Megahertz", 1_000_000.0)
            )
        ),
        UnitCategorySpec(
            "electrical", "Electrical (V / A / Ω)", listOf(
                UnitDefinition("V", "Volt", 1.0),
                UnitDefinition("mV", "Millivolt", 0.001),
                UnitDefinition("kV", "Kilovolt", 1000.0)
            )
        ),
        UnitCategorySpec(
            "current", "Current", listOf(
                UnitDefinition("A", "Ampere", 1.0),
                UnitDefinition("mA", "Milliampere", 0.001),
                UnitDefinition("μA", "Microampere", 1e-6)
            )
        ),
        UnitCategorySpec(
            "resistance", "Resistance", listOf(
                UnitDefinition("Ω", "Ohm", 1.0),
                UnitDefinition("kΩ", "Kilohm", 1000.0),
                UnitDefinition("MΩ", "Megohm", 1e6)
            )
        ),
        UnitCategorySpec(
            "magnetic", "Magnetic Field", listOf(
                UnitDefinition("T", "Tesla", 1.0),
                UnitDefinition("mT", "Millitesla", 0.001),
                UnitDefinition("G", "Gauss", 1e-4)
            )
        ),
        UnitCategorySpec(
            "concentration", "Concentration", listOf(
                UnitDefinition("mol/L", "Molar (M)", 1.0),
                UnitDefinition("mmol/L", "Millimolar (mM)", 0.001),
                UnitDefinition("mol/m³", "mol/m³", 0.001)
            )
        ),
        UnitCategorySpec(
            "amount", "Amount", listOf(
                UnitDefinition("mol", "Mole", 1.0),
                UnitDefinition("mmol", "Millimole", 0.001),
                UnitDefinition("kmol", "Kilomole", 1000.0)
            )
        )
    )

    fun convert(value: Double, from: UnitDefinition, to: UnitDefinition): Double {
        if (!value.isFinite()) return Double.NaN
        // Special exact affine mapping for Temperature
        if (from.symbol == "°F" || to.symbol == "°F" || from.symbol == "°C" || to.symbol == "°C") {
            val kelvin = when (from.symbol) {
                "°C" -> value + 273.15
                "°F" -> (value - 32.0) * (5.0 / 9.0) + 273.15
                "K" -> value
                else -> value * from.factorToBase + from.offsetToBase
            }
            return when (to.symbol) {
                "°C" -> kelvin - 273.15
                "°F" -> (kelvin - 273.15) * (9.0 / 5.0) + 32.0
                "K" -> kelvin
                else -> (kelvin - to.offsetToBase) / to.factorToBase
            }
        }
        val base = value * from.factorToBase + from.offsetToBase
        return (base - to.offsetToBase) / to.factorToBase
    }

    fun convertBySymbol(value: Double, categoryId: String, fromSymbol: String, toSymbol: String): Double {
        val cat = CATEGORIES.firstOrNull { it.id == categoryId } ?: return Double.NaN
        val f = cat.units.firstOrNull { it.symbol.equals(fromSymbol, ignoreCase = true) } ?: return Double.NaN
        val t = cat.units.firstOrNull { it.symbol.equals(toSymbol, ignoreCase = true) } ?: return Double.NaN
        return convert(value, f, t)
    }
}

// ==================== COMPREHENSIVE FORMULA LIBRARY ====================

object LabFormulaCatalog {

    val ALL_FORMULAS: List<LabFormulaSpec> = listOf(
        // ---------- PHYSICS: MECHANICS & KINEMATICS ----------
        LabFormulaSpec(
            id = "phys_kin_disp", title = "Uniform Acceleration Displacement",
            subject = FormulaSubject.PHYSICS, chapter = "Mechanics", topic = "Kinematics",
            equationDisplay = "s = u*t + 0.5*a*t^2", expression = "u*t + 0.5*a*t^2",
            targetSymbol = "s", targetUnit = "m",
            variables = listOf(
                FormulaVariable("u", "Initial Velocity", "m/s", 5.0),
                FormulaVariable("t", "Time", "s", 4.0),
                FormulaVariable("a", "Acceleration", "m/s²", 9.81)
            ),
            rearrangedForms = listOf("a = 2*(s - u*t)/t^2", "u = (s - 0.5*a*t^2)/t"),
            applicabilityNote = "Valid for constant linear acceleration in 1D.",
            workedExample = "u=0, t=3 s, a=9.8 m/s² -> s = 44.1 m"
        ),
        LabFormulaSpec(
            id = "phys_kin_vel", title = "Velocity-Displacement Equation",
            subject = FormulaSubject.PHYSICS, chapter = "Mechanics", topic = "Kinematics",
            equationDisplay = "v = sqrt(u^2 + 2*a*s)", expression = "sqrt(max(0, u^2 + 2*a*s))",
            targetSymbol = "v", targetUnit = "m/s",
            variables = listOf(
                FormulaVariable("u", "Initial Velocity", "m/s", 0.0),
                FormulaVariable("a", "Acceleration", "m/s²", 9.81),
                FormulaVariable("s", "Displacement", "m", 20.0)
            ),
            rearrangedForms = listOf("s = (v^2 - u^2)/(2*a)", "a = (v^2 - u^2)/(2*s)"),
            applicabilityNote = "Time-independent constant-acceleration kinematics.",
            workedExample = "u=0, a=9.81, s=20 -> v = 19.81 m/s"
        ),
        LabFormulaSpec(
            id = "phys_newton2", title = "Newton's Second Law",
            subject = FormulaSubject.PHYSICS, chapter = "Dynamics", topic = "Newton's Laws",
            equationDisplay = "F = m * a", expression = "m * a",
            targetSymbol = "F", targetUnit = "N",
            variables = listOf(
                FormulaVariable("m", "Mass", "kg", 2.5),
                FormulaVariable("a", "Acceleration", "m/s²", 9.81)
            ),
            rearrangedForms = listOf("a = F / m", "m = F / a"),
            applicabilityNote = "Constant mass system in an inertial frame.",
            workedExample = "m=2 kg, a=5 m/s² -> F = 10 N"
        ),
        LabFormulaSpec(
            id = "phys_friction", title = "Kinetic Friction Force",
            subject = FormulaSubject.PHYSICS, chapter = "Dynamics", topic = "Newton's Laws",
            equationDisplay = "f_k = mu * m * g * cos(theta)", expression = "mu * m * g * cos(theta)",
            targetSymbol = "f_k", targetUnit = "N",
            variables = listOf(
                FormulaVariable("mu", "Friction Coeff", "1", 0.3),
                FormulaVariable("m", "Block Mass", "kg", 1.5),
                FormulaVariable("theta", "Incline Angle (deg)", "deg", 30.0)
            ),
            rearrangedForms = listOf("mu = f_k / (m * g * cos(theta))"),
            applicabilityNote = "Flat surface sets theta = 0 deg.",
            workedExample = "mu=0.3, m=1 kg, theta=0 -> f_k = 2.94 N"
        ),
        LabFormulaSpec(
            id = "phys_ke", title = "Kinetic Energy",
            subject = FormulaSubject.PHYSICS, chapter = "Work & Energy", topic = "Work, Energy & Power",
            equationDisplay = "K = 0.5 * m * v^2", expression = "0.5 * m * v^2",
            targetSymbol = "K", targetUnit = "J",
            variables = listOf(
                FormulaVariable("m", "Mass", "kg", 4.0),
                FormulaVariable("v", "Speed", "m/s", 12.0)
            ),
            rearrangedForms = listOf("v = sqrt(2*K/m)", "m = 2*K/v^2"),
            applicabilityNote = "Non-relativistic classical speeds (v << c).",
            workedExample = "m=4 kg, v=10 m/s -> K = 200 J"
        ),
        LabFormulaSpec(
            id = "phys_power", title = "Mechanical Work & Power",
            subject = FormulaSubject.PHYSICS, chapter = "Work & Energy", topic = "Work, Energy & Power",
            equationDisplay = "P = (F * d * cos(theta)) / t", expression = "(F * d * cos(theta)) / t",
            targetSymbol = "P", targetUnit = "W",
            variables = listOf(
                FormulaVariable("F", "Force", "N", 50.0),
                FormulaVariable("d", "Distance", "m", 10.0),
                FormulaVariable("theta", "Angle (deg)", "deg", 0.0),
                FormulaVariable("t", "Time", "s", 5.0)
            ),
            rearrangedForms = listOf("W = F*d*cos(theta)", "P = F*v"),
            applicabilityNote = "Average power delivered over interval t.",
            workedExample = "50 N over 10 m in 5 s -> P = 100 W"
        ),
        LabFormulaSpec(
            id = "phys_gravity", title = "Universal Gravitation",
            subject = FormulaSubject.PHYSICS, chapter = "Gravitation", topic = "Orbital & Gravity",
            equationDisplay = "F_g = G * m1 * m2 / r^2", expression = "G * m1 * m2 / (r^2)",
            targetSymbol = "F_g", targetUnit = "N",
            variables = listOf(
                FormulaVariable("m1", "Body 1 Mass", "kg", 5.972e24),
                FormulaVariable("m2", "Body 2 Mass", "kg", 1000.0),
                FormulaVariable("r", "Center Distance", "m", 6.771e6)
            ),
            rearrangedForms = listOf("g = G*M/r^2", "v_orb = sqrt(G*M/r)"),
            applicabilityNote = "Point masses or spherically symmetric bodies outside r.",
            workedExample = "1000 kg at 400 km ISS orbit -> F_g = 8686 N"
        ),
        LabFormulaSpec(
            id = "phys_rotational_ke", title = "Rotational Torque & Energy",
            subject = FormulaSubject.PHYSICS, chapter = "Rotational Motion", topic = "Rigid Bodies",
            equationDisplay = "E_rot = 0.5 * I * omega^2", expression = "0.5 * I * omega^2",
            targetSymbol = "E_rot", targetUnit = "J",
            variables = listOf(
                FormulaVariable("I", "Moment of Inertia", "kg·m²", 0.45),
                FormulaVariable("omega", "Angular Velocity", "rad/s", 12.0)
            ),
            rearrangedForms = listOf("tau = I * alpha", "L = I * omega"),
            applicabilityNote = "Rotation about a fixed principal axis.",
            workedExample = "I=0.5 kg·m², omega=10 rad/s -> E_rot = 25 J"
        ),
        LabFormulaSpec(
            id = "phys_pendulum", title = "Simple Pendulum Period",
            subject = FormulaSubject.PHYSICS, chapter = "Oscillations", topic = "SHM",
            equationDisplay = "T = 2 * pi * sqrt(L / g_loc)", expression = "2 * pi * sqrt(L / g_loc)",
            targetSymbol = "T", targetUnit = "s",
            variables = listOf(
                FormulaVariable("L", "Pendulum Length", "m", 1.0),
                FormulaVariable("g_loc", "Gravity", "m/s²", 9.80665)
            ),
            rearrangedForms = listOf("g = 4 * pi^2 * L / T^2", "L = g * T^2 / (4*pi^2)"),
            applicabilityNote = "Small-angle approximation (< 15 deg).",
            workedExample = "L=1.0 m -> T = 2.006 s"
        ),
        LabFormulaSpec(
            id = "phys_hooke", title = "Hooke's Law & Young's Modulus",
            subject = FormulaSubject.PHYSICS, chapter = "Elasticity", topic = "Stress & Strain",
            equationDisplay = "deltaL = (F * L) / (A * Y)", expression = "(F * L) / (A * Y)",
            targetSymbol = "deltaL", targetUnit = "m",
            variables = listOf(
                FormulaVariable("F", "Tensile Force", "N", 500.0),
                FormulaVariable("L", "Wire Length", "m", 2.0),
                FormulaVariable("A", "Cross-Section Area", "m²", 1e-6),
                FormulaVariable("Y", "Young's Modulus", "Pa", 2e11)
            ),
            rearrangedForms = listOf("Y = (F*L)/(A*deltaL)", "F_spring = k*x"),
            applicabilityNote = "Linear elastic region below yield limit.",
            workedExample = "500 N on 2 m steel wire (1 mm²) -> deltaL = 5 mm"
        ),
        LabFormulaSpec(
            id = "phys_bernoulli", title = "Hydrostatic & Fluid Pressure",
            subject = FormulaSubject.PHYSICS, chapter = "Fluids", topic = "Fluid Mechanics",
            equationDisplay = "P = P0 + rho * g * h", expression = "P0 + rho * g * h",
            targetSymbol = "P", targetUnit = "Pa",
            variables = listOf(
                FormulaVariable("P0", "Surface Pressure", "Pa", 101325.0),
                FormulaVariable("rho", "Fluid Density", "kg/m³", 1000.0),
                FormulaVariable("h", "Depth", "m", 0.25)
            ),
            rearrangedForms = listOf("h = (P - P0)/(rho*g)", "F_buoy = rho*V*g"),
            applicabilityNote = "Incompressible static fluid.",
            workedExample = "Water depth 10 m -> P ≈ 199,391 Pa"
        ),
        LabFormulaSpec(
            id = "phys_capillary", title = "Capillary Rise (Surface Tension)",
            subject = FormulaSubject.PHYSICS, chapter = "Fluids", topic = "Surface Tension & Viscosity",
            equationDisplay = "h_cap = (2 * gamma * cos(theta)) / (rho * g * r)", expression = "(2 * gamma * cos(theta)) / (rho * g * r)",
            targetSymbol = "h_cap", targetUnit = "m",
            variables = listOf(
                FormulaVariable("gamma", "Surface Tension", "N/m", 0.0728),
                FormulaVariable("theta", "Contact Angle (deg)", "deg", 0.0),
                FormulaVariable("rho", "Fluid Density", "kg/m³", 1000.0),
                FormulaVariable("r", "Tube Radius", "m", 0.0005)
            ),
            rearrangedForms = listOf("gamma = h*rho*g*r/(2*cos(theta))", "F_stokes = 6*pi*eta*r*v"),
            applicabilityNote = "Clean glass-water capillary tube (theta ≈ 0°).",
            workedExample = "Water in 1 mm diameter tube -> h ≈ 2.97 cm"
        ),
        // ---------- PHYSICS: THERMODYNAMICS & WAVES ----------
        LabFormulaSpec(
            id = "phys_calorimetry", title = "Specific Heat & Calorimetry",
            subject = FormulaSubject.PHYSICS, chapter = "Thermodynamics", topic = "Heat Transfer",
            equationDisplay = "Q = m * cp * deltaT", expression = "m * cp * deltaT",
            targetSymbol = "Q", targetUnit = "J",
            variables = listOf(
                FormulaVariable("m", "Mass", "kg", 0.25),
                FormulaVariable("cp", "Specific Heat", "J/(kg·K)", 4184.0),
                FormulaVariable("deltaT", "Temp Change", "K", 55.0)
            ),
            rearrangedForms = listOf("deltaT = Q/(m*cp)", "cp = Q/(m*deltaT)"),
            applicabilityNote = "No phase change inside interval ΔT.",
            workedExample = "250 g water heated +55°C -> Q = 57,530 J"
        ),
        LabFormulaSpec(
            id = "phys_carnot", title = "Carnot Heat Engine Efficiency",
            subject = FormulaSubject.PHYSICS, chapter = "Thermodynamics", topic = "Thermodynamics & Kinetic Theory",
            equationDisplay = "eta = (1 - T_c / T_h) * 100", expression = "(1 - T_c / T_h) * 100",
            targetSymbol = "eta", targetUnit = "%",
            variables = listOf(
                FormulaVariable("T_c", "Cold Sink (K)", "K", 300.0),
                FormulaVariable("T_h", "Hot Source (K)", "K", 600.0)
            ),
            rearrangedForms = listOf("v_rms = sqrt(3*R*T/M)", "T_c = T_h*(1 - eta/100)"),
            applicabilityNote = "Temperatures MUST be entered in Kelvin.",
            workedExample = "T_c=300 K, T_h=600 K -> eta = 50%"
        ),
        LabFormulaSpec(
            id = "phys_doppler", title = "Wave Equation & Sound Speed",
            subject = FormulaSubject.PHYSICS, chapter = "Waves & Sound", topic = "Acoustic Waves",
            equationDisplay = "v_wave = f * lambda", expression = "f * lambda",
            targetSymbol = "v_wave", targetUnit = "m/s",
            variables = listOf(
                FormulaVariable("f", "Frequency", "Hz", 440.0),
                FormulaVariable("lambda", "Wavelength", "m", 0.7795)
            ),
            rearrangedForms = listOf("lambda = v/f", "f_string = (1/(2*L))*sqrt(T/mu)"),
            applicabilityNote = "Speed of sound in dry 20°C air ≈ 343 m/s.",
            workedExample = "440 Hz tuning fork -> lambda = 0.78 m"
        ),
        // ---------- PHYSICS: OPTICS ----------
        LabFormulaSpec(
            id = "phys_lens", title = "Thin Lens Focal Equation",
            subject = FormulaSubject.PHYSICS, chapter = "Optics", topic = "Geometric Optics",
            equationDisplay = "v_img = 1 / ((1 / f) + (1 / u))", expression = "1 / ((1 / f) + (1 / u))",
            targetSymbol = "v_img", targetUnit = "cm",
            variables = listOf(
                FormulaVariable("f", "Focal Length", "cm", 15.0),
                FormulaVariable("u", "Object Distance (signed)", "cm", -30.0)
            ),
            rearrangedForms = listOf("1/f = 1/v - 1/u", "m = v / u"),
            applicabilityNote = "Cartesian sign convention: u is negative in front of lens.",
            workedExample = "f=+15 cm, u=-30 cm -> v = +30 cm (m = -1)"
        ),
        LabFormulaSpec(
            id = "phys_snell", title = "Snell's Law of Refraction",
            subject = FormulaSubject.PHYSICS, chapter = "Optics", topic = "Refraction",
            equationDisplay = "theta2 = asin(min(1, (n1 / n2) * sin(theta1)))", expression = "asin(min(1, max(-1, (n1 / n2) * sin(theta1))))",
            targetSymbol = "theta2", targetUnit = "deg",
            variables = listOf(
                FormulaVariable("n1", "Index 1 (Air)", "1", 1.0),
                FormulaVariable("n2", "Index 2 (Glass)", "1", 1.52),
                FormulaVariable("theta1", "Incident Angle (deg)", "deg", 45.0)
            ),
            rearrangedForms = listOf("n1*sin(theta1) = n2*sin(theta2)", "sin(theta_c) = n2/n1"),
            applicabilityNote = "Real solution exists below critical angle.",
            workedExample = "Air->Glass 45° -> theta2 = 27.7°"
        ),
        // ---------- PHYSICS: ELECTRICITY, MAGNETISM & MODERN ----------
        LabFormulaSpec(
            id = "phys_coulomb", title = "Coulomb Electrostatic Force",
            subject = FormulaSubject.PHYSICS, chapter = "Electrostatics", topic = "Electrostatics",
            equationDisplay = "F_e = 8.98755e9 * q1 * q2 / r^2", expression = "8.98755e9 * q1 * q2 / (r^2)",
            targetSymbol = "F_e", targetUnit = "N",
            variables = listOf(
                FormulaVariable("q1", "Charge 1", "C", 2e-6),
                FormulaVariable("q2", "Charge 2", "C", 3e-6),
                FormulaVariable("r", "Separation", "m", 0.3)
            ),
            rearrangedForms = listOf("E = k*q/r^2", "V = k*q/r"),
            applicabilityNote = "Point charges in vacuum / air.",
            workedExample = "2 μC and 3 μC at 0.3 m -> F_e = 0.599 N"
        ),
        LabFormulaSpec(
            id = "phys_ohms", title = "Ohm's Law & DC Power",
            subject = FormulaSubject.PHYSICS, chapter = "Current Electricity", topic = "Circuits",
            equationDisplay = "I = V / R", expression = "V / R",
            targetSymbol = "I", targetUnit = "A",
            variables = listOf(
                FormulaVariable("V", "Voltage", "V", 12.0),
                FormulaVariable("R", "Resistance", "Ω", 24.0)
            ),
            rearrangedForms = listOf("V = I * R", "P = I^2 * R = V^2 / R"),
            applicabilityNote = "Linear ohmic conductors at constant temperature.",
            workedExample = "12 V across 24 Ω -> I = 0.5 A, P = 6 W"
        ),
        LabFormulaSpec(
            id = "phys_solenoid", title = "Solenoid Magnetic Field & Lorentz Force",
            subject = FormulaSubject.PHYSICS, chapter = "Magnetism & EMI", topic = "Electromagnetism",
            equationDisplay = "B = 1.256637e-6 * n * I", expression = "1.256637e-6 * n * I",
            targetSymbol = "B", targetUnit = "T",
            variables = listOf(
                FormulaVariable("n", "Turns per Meter", "1/m", 1000.0),
                FormulaVariable("I", "Current", "A", 2.0)
            ),
            rearrangedForms = listOf("F_lorentz = q*v*B*sin(theta)", "emf = -N * dPhi/dt"),
            applicabilityNote = "Long air-core solenoid far from ends.",
            workedExample = "1000 turns/m, 2 A -> B = 2.51 mT"
        ),
        LabFormulaSpec(
            id = "phys_ac_impedance", title = "AC Series RLC Impedance",
            subject = FormulaSubject.PHYSICS, chapter = "AC Circuits", topic = "Impedance",
            equationDisplay = "Z = sqrt(R^2 + (2*pi*f*L - 1/(2*pi*f*C))^2)", expression = "sqrt(R^2 + (2*pi*f*L - 1/(2*pi*f*C))^2)",
            targetSymbol = "Z", targetUnit = "Ω",
            variables = listOf(
                FormulaVariable("R", "Resistance", "Ω", 50.0),
                FormulaVariable("f", "AC Frequency", "Hz", 50.0),
                FormulaVariable("L", "Inductance", "H", 0.2),
                FormulaVariable("C", "Capacitance", "F", 50e-6)
            ),
            rearrangedForms = listOf("f_0 = 1/(2*pi*sqrt(L*C))", "cos(phi) = R/Z"),
            applicabilityNote = "Sinusoidal steady-state AC response.",
            workedExample = "50 Hz RLC -> compute Z and resonant frequency f0"
        ),
        LabFormulaSpec(
            id = "phys_photon", title = "Photoelectric & De Broglie Wavelength",
            subject = FormulaSubject.PHYSICS, chapter = "Modern Physics", topic = "Quantum Physics",
            equationDisplay = "E_eV = (h * c / lambda) / 1.6021766e-19", expression = "(h * c / lambda) / 1.6021766e-19",
            targetSymbol = "E_eV", targetUnit = "eV",
            variables = listOf(
                FormulaVariable("lambda", "Wavelength", "m", 450e-9)
            ),
            rearrangedForms = listOf("K_max = h*f - phi", "lambda_dB = h / (m*v)"),
            applicabilityNote = "Blue 450 nm photon carries ≈ 2.75 eV.",
            workedExample = "lambda=450e-9 m -> E = 2.755 eV"
        ),
        LabFormulaSpec(
            id = "phys_nuclear", title = "Radioactive Decay & Mass-Energy",
            subject = FormulaSubject.PHYSICS, chapter = "Nuclear Physics", topic = "Radioactivity",
            equationDisplay = "N_t = N0 * 0.5^(t / t_half)", expression = "N0 * (0.5^(t / t_half))",
            targetSymbol = "N_t", targetUnit = "atoms",
            variables = listOf(
                FormulaVariable("N0", "Initial Nuclei", "atoms", 1000.0),
                FormulaVariable("t", "Elapsed Time", "s", 10.0),
                FormulaVariable("t_half", "Half-Life", "s", 5.0)
            ),
            rearrangedForms = listOf("lambda = ln(2)/t_half", "E = delta_m * c^2"),
            applicabilityNote = "First-order nuclear decay kinetics.",
            workedExample = "After 2 half-lives: 1000 -> 250 atoms"
        ),
        LabFormulaSpec(
            id = "phys_diode", title = "Diode / Transistor Current Gain",
            subject = FormulaSubject.PHYSICS, chapter = "Semiconductors", topic = "Electronics",
            equationDisplay = "I_C = beta * I_B", expression = "beta * I_B",
            targetSymbol = "I_C", targetUnit = "mA",
            variables = listOf(
                FormulaVariable("beta", "DC Gain (h_FE)", "1", 120.0),
                FormulaVariable("I_B", "Base Current", "mA", 0.15)
            ),
            rearrangedForms = listOf("I_E = I_C + I_B", "alpha = beta/(1+beta)"),
            applicabilityNote = "BJT active-mode linear amplification.",
            workedExample = "beta=120, I_B=0.15 mA -> I_C = 18 mA"
        ),
        // ---------- CHEMISTRY: MOLE, GAS LAWS, CONCENTRATION & EQUILIBRIUM ----------
        LabFormulaSpec(
            id = "chem_moles", title = "Mole Concept & Molar Mass",
            subject = FormulaSubject.CHEMISTRY, chapter = "Mole Concept", topic = "Basic Stoichiometry",
            equationDisplay = "n = m / M", expression = "m / M",
            targetSymbol = "n", targetUnit = "mol",
            variables = listOf(
                FormulaVariable("m", "Sample Mass", "g", 18.015),
                FormulaVariable("M", "Molar Mass", "g/mol", 18.015)
            ),
            rearrangedForms = listOf("m = n * M", "N_particles = n * NA"),
            applicabilityNote = "Fundamental bridge between weighed mass and moles.",
            workedExample = "36.03 g H2O / 18.015 = 2.00 mol"
        ),
        LabFormulaSpec(
            id = "chem_bohr_energy", title = "Hydrogen Atomic Orbit Energy",
            subject = FormulaSubject.CHEMISTRY, chapter = "Atomic Structure", topic = "Quantum Levels",
            equationDisplay = "E_n = -13.6 * Z^2 / n^2", expression = "-13.6 * (Z^2) / (n^2)",
            targetSymbol = "E_n", targetUnit = "eV",
            variables = listOf(
                FormulaVariable("Z", "Atomic Number", "1", 1.0),
                FormulaVariable("n", "Principal Quantum n", "1", 2.0)
            ),
            rearrangedForms = listOf("1/lambda = R_H * Z^2 * (1/n1^2 - 1/n2^2)"),
            applicabilityNote = "Exact for single-electron hydrogenic species (H, He+, Li2+).",
            workedExample = "H (Z=1, n=2) -> -3.40 eV"
        ),
        LabFormulaSpec(
            id = "chem_ideal_gas", title = "Ideal Gas Law (PV = nRT)",
            subject = FormulaSubject.CHEMISTRY, chapter = "Gas Laws", topic = "Gaseous State",
            equationDisplay = "P_kPa = (n * R * T) / V_L", expression = "(n * R * T) / V_L",
            targetSymbol = "P_kPa", targetUnit = "kPa",
            variables = listOf(
                FormulaVariable("n", "Gas Moles", "mol", 1.0),
                FormulaVariable("T", "Temperature", "K", 298.15),
                FormulaVariable("V_L", "Volume", "L", 24.465)
            ),
            rearrangedForms = listOf("V_L = n*R*T/P_kPa", "P1*V1/T1 = P2*V2/T2"),
            applicabilityNote = "T in Kelvin, R = 8.3145 J/(mol·K) gives kPa when V is in Liters.",
            workedExample = "1 mol at 298.15 K in 24.465 L -> P = 101.3 kPa (1 atm)"
        ),
        LabFormulaSpec(
            id = "chem_molarity", title = "Molarity & Equivalent Strength",
            subject = FormulaSubject.CHEMISTRY, chapter = "Solutions", topic = "Molarity / Normality",
            equationDisplay = "M_conc = (m / M_w) / V_L", expression = "(m / M_w) / V_L",
            targetSymbol = "M_conc", targetUnit = "mol/L",
            variables = listOf(
                FormulaVariable("m", "Solute Mass", "g", 5.844),
                FormulaVariable("M_w", "Molar Mass", "g/mol", 58.44),
                FormulaVariable("V_L", "Solution Volume", "L", 0.5)
            ),
            rearrangedForms = listOf("N = M_conc * n_factor", "m = M_conc * M_w * V_L"),
            applicabilityNote = "V_L is total final solution volume in Liters.",
            workedExample = "5.844 g NaCl in 0.5 L -> 0.20 M"
        ),
        LabFormulaSpec(
            id = "chem_dilution", title = "Dilution & Acid-Base Titration",
            subject = FormulaSubject.CHEMISTRY, chapter = "Volumetric Analysis", topic = "Dilution & Titration",
            equationDisplay = "C2 = (C1 * V1) / V2", expression = "(C1 * V1) / V2",
            targetSymbol = "C2", targetUnit = "mol/L",
            variables = listOf(
                FormulaVariable("C1", "Stock / Acid Molarity", "mol/L", 1.0),
                FormulaVariable("V1", "Volume Added", "mL", 25.0),
                FormulaVariable("V2", "Final / Titre Volume", "mL", 50.0)
            ),
            rearrangedForms = listOf("M1*V1/n1 = M2*V2/n2", "V1 = C2*V2/C1"),
            applicabilityNote = "Keep V1 & V2 in the same unit (mL or L).",
            workedExample = "25 mL of 1 M diluted to 50 mL -> 0.50 M"
        ),
        LabFormulaSpec(
            id = "chem_ph", title = "pH, pOH & Henderson-Hasselbalch Buffer",
            subject = FormulaSubject.CHEMISTRY, chapter = "Ionic Equilibrium", topic = "pH & Buffers",
            equationDisplay = "pH = pKa + log(A_minus / HA)", expression = "pKa + log(A_minus / HA)",
            targetSymbol = "pH", targetUnit = "pH",
            variables = listOf(
                FormulaVariable("pKa", "Acid pKa", "1", 4.76),
                FormulaVariable("A_minus", "Conjugate Base Conc", "M", 0.2),
                FormulaVariable("HA", "Weak Acid Conc", "M", 0.2)
            ),
            rearrangedForms = listOf("pH = -log([H+])", "pH + pOH = 14 (25°C)"),
            applicabilityNote = "Buffer ratio works best within pKa ± 1.",
            workedExample = "Equimolar acetate buffer -> pH = pKa = 4.76"
        ),
        LabFormulaSpec(
            id = "chem_thermo", title = "Gibbs Free Energy & Spontaneity",
            subject = FormulaSubject.CHEMISTRY, chapter = "Thermochemistry", topic = "Spontaneity",
            equationDisplay = "dG = dH - (T * dS / 1000)", expression = "dH - (T * dS / 1000)",
            targetSymbol = "dG", targetUnit = "kJ/mol",
            variables = listOf(
                FormulaVariable("dH", "Enthalpy ΔH", "kJ/mol", -92.4),
                FormulaVariable("T", "Temperature", "K", 298.15),
                FormulaVariable("dS", "Entropy ΔS", "J/(mol·K)", -198.0)
            ),
            rearrangedForms = listOf("dG° = -R*T*ln(K_eq)/1000", "Spontaneous when dG < 0"),
            applicabilityNote = "Converts J/(mol·K) entropy cleanly to kJ/mol.",
            workedExample = "dH=-92.4 kJ, T=298 K, dS=-198 J/K -> dG = -33.4 kJ/mol"
        ),
        LabFormulaSpec(
            id = "chem_arrhenius", title = "Arrhenius Reaction Rate Constant",
            subject = FormulaSubject.CHEMISTRY, chapter = "Chemical Kinetics", topic = "Rate Laws",
            equationDisplay = "k = A * exp(-(Ea * 1000) / (R * T))", expression = "A * exp(-(Ea * 1000) / (R * T))",
            targetSymbol = "k", targetUnit = "s^-1",
            variables = listOf(
                FormulaVariable("A", "Pre-exp Factor", "s^-1", 1e10),
                FormulaVariable("Ea", "Activation Energy", "kJ/mol", 55.0),
                FormulaVariable("T", "Temperature", "K", 310.0)
            ),
            rearrangedForms = listOf("t_half = ln(2)/k", "ln(k2/k1) = (Ea/R)*(1/T1 - 1/T2)"),
            applicabilityNote = "Rate doubles roughly every +10 K for typical Ea ≈ 50 kJ/mol.",
            workedExample = "Raising 300 K -> 310 K accelerates k sharply."
        ),
        LabFormulaSpec(
            id = "chem_nernst", title = "Nernst Cell Potential (25°C)",
            subject = FormulaSubject.CHEMISTRY, chapter = "Electrochemistry", topic = "Redox & Cells",
            equationDisplay = "E_cell = E0 - (0.05916 / n_e) * log(Q)", expression = "E0 - (0.05916 / n_e) * log(Q)",
            targetSymbol = "E_cell", targetUnit = "V",
            variables = listOf(
                FormulaVariable("E0", "Standard E°_cell", "V", 1.10),
                FormulaVariable("n_e", "Electrons Transferred", "1", 2.0),
                FormulaVariable("Q", "Reaction Quotient [Zn2+]/[Cu2+]", "1", 0.1)
            ),
            rearrangedForms = listOf("m_dep = (I*t*M)/(n_e*F)", "dG° = -n_e*F*E0"),
            applicabilityNote = "Daniell cell at 298.15 K.",
            workedExample = "E0=1.10 V, n=2, Q=0.1 -> E_cell = +1.13 V"
        ),
        LabFormulaSpec(
            id = "chem_yield", title = "Limiting Reagent & Percentage Yield",
            subject = FormulaSubject.CHEMISTRY, chapter = "Stoichiometry", topic = "Yield & Limiting",
            equationDisplay = "pct_yield = (actual / theoretical) * 100", expression = "(actual / theoretical) * 100",
            targetSymbol = "pct_yield", targetUnit = "%",
            variables = listOf(
                FormulaVariable("actual", "Actual Mass Isolated", "g", 8.5),
                FormulaVariable("theoretical", "Theoretical Stoich Mass", "g", 10.0)
            ),
            rearrangedForms = listOf("n_limit = min(nA/a, nB/b)", "theoretical = n_limit * coeff_P * M_P"),
            applicabilityNote = "Always divide moles by stoichiometric coefficient before finding limiting reactant.",
            workedExample = "8.5 g recovered / 10.0 g theoretical -> 85.0%"
        )
    )

    fun search(query: String, subjectFilter: FormulaSubject? = null): List<LabFormulaSpec> {
        val q = query.trim().lowercase(Locale.US)
        return ALL_FORMULAS.filter { f ->
            (subjectFilter == null || f.subject == subjectFilter) &&
                (q.isEmpty() ||
                    f.title.lowercase(Locale.US).contains(q) ||
                    f.chapter.lowercase(Locale.US).contains(q) ||
                    f.topic.lowercase(Locale.US).contains(q) ||
                    f.equationDisplay.lowercase(Locale.US).contains(q))
        }
    }
}

// ==================== SAFE RECURSIVE-DESCENT SCIENTIFIC EVALUATOR ====================

data class MathEvalOutcome(
    val value: Double,
    val resolvedVariables: Map<String, Double> = emptyMap(),
    val errorMessage: String? = null
) {
    val isSuccess: Boolean get() = errorMessage == null && value.isFinite()
}

/**
 * Pure Kotlin recursive-descent math expression parser and multi-equation variable solver.
 * Executes NO dynamic bytecode or scripting engines.
 */
object SafeMathExpressionEvaluator {

    private val BUILTIN_CONSTANTS: Map<String, Double> = mapOf(
        "pi" to PI,
        "e" to Math.E,
        "r" to PhysicalConstants.R_GAS_CONSTANT,
        "f" to 96_485.33212,
        "na" to PhysicalConstants.AVOGADRO,
        "g" to PhysicalConstants.G0_STANDARD,
        "c" to 299_792_458.0,
        "h" to 6.62607015e-34,
        "kb" to 1.380649e-23,
        "g_univ" to PhysicalConstants.G_UNIVERSAL
    )

    fun extractVariableNames(expression: String): List<String> {
        val tokens = tokenize(expression)
        val out = LinkedHashSet<String>()
        for (i in tokens.indices) {
            val tok = tokens[i]
            if (tok is Tok.Ident) {
                val lower = tok.text.lowercase(Locale.US)
                val nextIsParen = tokens.getOrNull(i + 1) is Tok.LParen
                if (!nextIsParen && lower !in BUILTIN_CONSTANTS && !isFunctionName(lower)) {
                    out.add(tok.text)
                }
            }
        }
        return out.toList()
    }

    /**
     * Evaluates single expressions ("2*sin(30) + m*g") OR semicolon/newline chained equations
     * ("a = m * 9.81; W = a * h").
     */
    fun evaluate(
        input: String,
        variables: Map<String, Double> = emptyMap(),
        useDegreesForTrig: Boolean = true
    ): MathEvalOutcome {
        val raw = input.trim()
        if (raw.isEmpty()) {
            return MathEvalOutcome(Double.NaN, variables, "Empty expression")
        }
        val scope = LinkedHashMap<String, Double>()
        for ((k, v) in variables) {
            scope[k] = v
            scope[k.lowercase(Locale.US)] = v
        }

        val statements = raw.split(';', '\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        var lastResult = Double.NaN
        for (stmt in statements) {
            val eqIdx = stmt.indexOf('=')
            val (lhsName, exprText) = if (eqIdx > 0) {
                val candidateLhs = stmt.substring(0, eqIdx).trim()
                val rhs = stmt.substring(eqIdx + 1).trim()
                if (candidateLhs.matches(Regex("[A-Za-z_][A-Za-z0-9_]*"))) {
                    candidateLhs to rhs
                } else {
                    null to stmt
                }
            } else {
                null to stmt
            }

            val parsed = evalSingle(exprText, scope, useDegreesForTrig)
            if (!parsed.isSuccess) {
                return parsed.copy(resolvedVariables = scope)
            }
            lastResult = parsed.value
            if (lhsName != null) {
                scope[lhsName] = lastResult
                scope[lhsName.lowercase(Locale.US)] = lastResult
            }
        }

        return MathEvalOutcome(value = lastResult, resolvedVariables = scope, errorMessage = null)
    }

    private fun evalSingle(
        expr: String,
        variables: Map<String, Double>,
        useDegreesForTrig: Boolean
    ): MathEvalOutcome {
        return try {
            val tokens = tokenize(expr)
            if (tokens.isEmpty()) {
                return MathEvalOutcome(Double.NaN, errorMessage = "Empty expression")
            }
            val parser = Parser(tokens, variables, useDegreesForTrig)
            val result = parser.parseExpression()
            if (parser.hasMore()) {
                return MathEvalOutcome(Double.NaN, errorMessage = "Unexpected token '${parser.peek()}'")
            }
            if (!result.isFinite()) {
                return MathEvalOutcome(Double.NaN, errorMessage = "Result undefined (div/0 or domain error)")
            }
            MathEvalOutcome(result)
        } catch (e: IllegalArgumentException) {
            MathEvalOutcome(Double.NaN, errorMessage = e.message ?: "Syntax error")
        }
    }

    private sealed interface Tok {
        data class Num(val value: Double) : Tok
        data class Ident(val text: String) : Tok
        data class Op(val symbol: Char) : Tok
        data object LParen : Tok
        data object RParen : Tok
        data object Comma : Tok
    }

    private fun tokenize(s: String): List<Tok> {
        val list = ArrayList<Tok>()
        var i = 0
        while (i < s.length) {
            val ch = s[i]
            when {
                ch.isWhitespace() -> i++
                ch.isDigit() || (ch == '.' && i + 1 < s.length && s[i + 1].isDigit()) -> {
                    val start = i
                    while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
                    // Scientific notation like 1.5e-6 or 6.02e23
                    if (i < s.length && (s[i] == 'e' || s[i] == 'E')) {
                        val expLookahead = if (i + 1 < s.length && (s[i + 1] == '+' || s[i + 1] == '-')) i + 2 else i + 1
                        if (expLookahead < s.length && s[expLookahead].isDigit()) {
                            i = expLookahead
                            while (i < s.length && s[i].isDigit()) i++
                        }
                    }
                    val numStr = s.substring(start, i)
                    val v = numStr.toDoubleOrNull() ?: throw IllegalArgumentException("Invalid number '$numStr'")
                    insertImplicitMulIfNeeded(list)
                    list.add(Tok.Num(v))
                }
                ch.isLetter() || ch == '_' || ch == 'π' || ch == '√' -> {
                    if (ch == 'π') {
                        insertImplicitMulIfNeeded(list)
                        list.add(Tok.Ident("pi"))
                        i++
                    } else if (ch == '√') {
                        insertImplicitMulIfNeeded(list)
                        list.add(Tok.Ident("sqrt"))
                        i++
                    } else {
                        val start = i
                        while (i < s.length && (s[i].isLetterOrDigit() || s[i] == '_')) i++
                        val word = s.substring(start, i)
                        insertImplicitMulIfNeeded(list)
                        list.add(Tok.Ident(word))
                    }
                }
                ch == '(' -> {
                    val prev = list.lastOrNull()
                    if (prev is Tok.Num || prev is Tok.RParen) {
                        list.add(Tok.Op('*'))
                    }
                    list.add(Tok.LParen)
                    i++
                }
                ch == ')' -> {
                    list.add(Tok.RParen)
                    i++
                }
                ch == ',' -> {
                    list.add(Tok.Comma)
                    i++
                }
                ch in charArrayOf('+', '-', '*', '/', '^', '%', '×', '÷') -> {
                    val normalized = when (ch) {
                        '×' -> '*'
                        '÷' -> '/'
                        else -> ch
                    }
                    list.add(Tok.Op(normalized))
                    i++
                }
                else -> throw IllegalArgumentException("Unsupported symbol '$ch'")
            }
        }
        return list
    }

    private fun insertImplicitMulIfNeeded(list: MutableList<Tok>) {
        val prev = list.lastOrNull()
        if (prev is Tok.Num || prev is Tok.RParen) {
            list.add(Tok.Op('*'))
        }
    }

    private fun isFunctionName(name: String): Boolean {
        return name in setOf(
            "sin", "cos", "tan", "asin", "acos", "atan",
            "sinh", "cosh", "tanh", "log", "log10", "ln", "log2",
            "exp", "sqrt", "cbrt", "abs", "floor", "ceil", "round", "pow", "min", "max"
        )
    }

    private class Parser(
        private val tokens: List<Tok>,
        private val variables: Map<String, Double>,
        private val useDegreesForTrig: Boolean
    ) {
        private var pos = 0

        fun hasMore(): Boolean = pos < tokens.size
        fun peek(): Tok? = tokens.getOrNull(pos)

        fun parseExpression(): Double = parseAddSub()

        private fun parseAddSub(): Double {
            var left = parseMulDiv()
            while (pos < tokens.size) {
                val tok = tokens[pos]
                if (tok is Tok.Op && (tok.symbol == '+' || tok.symbol == '-')) {
                    pos++
                    val right = parseMulDiv()
                    left = if (tok.symbol == '+') left + right else left - right
                } else break
            }
            return left
        }

        private fun parseMulDiv(): Double {
            var left = parsePower()
            while (pos < tokens.size) {
                val tok = tokens[pos]
                if (tok is Tok.Op && (tok.symbol == '*' || tok.symbol == '/' || tok.symbol == '%')) {
                    pos++
                    val right = parsePower()
                    left = when (tok.symbol) {
                        '*' -> left * right
                        '/' -> if (abs(right) < 1e-18) Double.NaN else left / right
                        '%' -> if (abs(right) < 1e-18) Double.NaN else left % right
                        else -> left
                    }
                } else break
            }
            return left
        }

        private fun parsePower(): Double {
            val base = parseUnary()
            val next = peek()
            if (next is Tok.Op && next.symbol == '^') {
                pos++
                val exponent = parsePower() // Right-associative: 2^3^2 = 512
                return base.pow(exponent)
            }
            return base
        }

        private fun parseUnary(): Double {
            val next = peek()
            if (next is Tok.Op && (next.symbol == '+' || next.symbol == '-')) {
                pos++
                val inner = parseUnary()
                return if (next.symbol == '-') -inner else inner
            }
            return parsePrimary()
        }

        private fun parsePrimary(): Double {
            val tok = peek() ?: throw IllegalArgumentException("Unexpected end of expression")
            return when (tok) {
                is Tok.Num -> {
                    pos++
                    tok.value
                }
                is Tok.LParen -> {
                    pos++
                    val value = parseExpression()
                    if (peek() !is Tok.RParen) {
                        throw IllegalArgumentException("Missing closing ')'")
                    }
                    pos++
                    value
                }
                is Tok.Ident -> {
                    pos++
                    val name = tok.text
                    val lower = name.lowercase(Locale.US)
                    if (peek() is Tok.LParen) {
                        pos++ // consume '('
                        val args = ArrayList<Double>()
                        if (peek() !is Tok.RParen) {
                            args.add(parseExpression())
                            while (peek() is Tok.Comma) {
                                pos++
                                args.add(parseExpression())
                            }
                        }
                        if (peek() !is Tok.RParen) {
                            throw IllegalArgumentException("Missing ')' after function $name")
                        }
                        pos++
                        evalFunction(lower, args)
                    } else {
                        variables[name]
                            ?: variables[lower]
                            ?: BUILTIN_CONSTANTS[lower]
                            ?: throw IllegalArgumentException("Unknown variable '$name'")
                    }
                }
                else -> throw IllegalArgumentException("Unexpected token '$tok'")
            }
        }

        private fun evalFunction(fn: String, args: List<Double>): Double {
            fun arg1(): Double = args.firstOrNull() ?: throw IllegalArgumentException("$fn() expects 1 argument")
            fun degToRad(x: Double): Double = if (useDegreesForTrig) Math.toRadians(x) else x
            fun radToDeg(x: Double): Double = if (useDegreesForTrig) Math.toDegrees(x) else x
            return when (fn) {
                "sin" -> sin(degToRad(arg1()))
                "cos" -> cos(degToRad(arg1()))
                "tan" -> tan(degToRad(arg1()))
                "asin" -> {
                    val v = arg1()
                    if (v < -1.0 || v > 1.0) Double.NaN else radToDeg(asin(v))
                }
                "acos" -> {
                    val v = arg1()
                    if (v < -1.0 || v > 1.0) Double.NaN else radToDeg(acos(v))
                }
                "atan" -> radToDeg(atan(arg1()))
                "sinh" -> sinh(arg1())
                "cosh" -> cosh(arg1())
                "tanh" -> tanh(arg1())
                "log", "log10" -> {
                    val v = arg1()
                    if (v <= 0.0) Double.NaN else log10(v)
                }
                "ln" -> {
                    val v = arg1()
                    if (v <= 0.0) Double.NaN else ln(v)
                }
                "log2" -> {
                    val v = arg1()
                    if (v <= 0.0) Double.NaN else log2(v)
                }
                "exp" -> exp(arg1())
                "sqrt" -> {
                    val v = arg1()
                    if (v < 0.0) Double.NaN else sqrt(v)
                }
                "cbrt" -> cbrt(arg1())
                "abs" -> abs(arg1())
                "floor" -> floor(arg1())
                "ceil" -> ceil(arg1())
                "round" -> arg1().roundToLong().toDouble()
                "pow" -> {
                    if (args.size < 2) throw IllegalArgumentException("pow(a, b) expects 2 arguments")
                    args[0].pow(args[1])
                }
                "min" -> if (args.isEmpty()) Double.NaN else args.min()
                "max" -> if (args.isEmpty()) Double.NaN else args.max()
                else -> throw IllegalArgumentException("Unknown function '$fn'")
            }
        }
    }
}
