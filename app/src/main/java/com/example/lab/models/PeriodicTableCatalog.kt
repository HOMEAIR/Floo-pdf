package com.example.lab.models

import androidx.compose.runtime.Immutable

/**
 * Scientifically structured periodic table categories with distinct, accessible colors.
 */
enum class ElementCategory(
    val displayName: String,
    val badgeColorArgb: Int
) {
    ALKALI_METAL("Alkali Metal", 0xFFEF4444.toInt()),
    ALKALINE_EARTH("Alkaline Earth", 0xFFF97316.toInt()),
    TRANSITION_METAL("Transition Metal", 0xFF0EA5E9.toInt()),
    POST_TRANSITION("Post-Transition Metal", 0xFF14B8A6.toInt()),
    METALLOID("Metalloid", 0xFF84CC16.toInt()),
    REACTIVE_NONMETAL("Reactive Nonmetal", 0xFF10B981.toInt()),
    HALOGEN("Halogen", 0xFFEAB308.toInt()),
    NOBLE_GAS("Noble Gas", 0xFF8B5CF6.toInt()),
    LANTHANIDE("Lanthanide", 0xFFEC4899.toInt()),
    ACTINIDE("Actinide", 0xFFA855F7.toInt()),
    SYNTHETIC_HEAVY("Superheavy Synthetic", 0xFF64748B.toInt())
}

enum class MatterState(val label: String) {
    SOLID("Solid"),
    LIQUID("Liquid"),
    GAS("Gas"),
    SYNTHETIC_TRACE("Synthetic / Trace")
}

@Immutable
data class PeriodicElement(
    val atomicNumber: Int,
    val symbol: String,
    val name: String,
    val atomicMassU: Double,
    val group: Int,
    val period: Int,
    val block: String,
    val category: ElementCategory,
    val electronConfig: String,
    val valenceElectrons: Int,
    val oxidationStates: String,
    val electronegativityPauling: Double?,
    val standardState: MatterState,
    val densityGcm3: Double?,
    val meltingPointK: Double?,
    val boilingPointK: Double?,
    val atomicRadiusPm: Int?,
    val appearanceColorArgb: Int,
    val flameEmissionArgb: Int? = null,
    val propertiesSummary: String,
    val isSyntheticOrUnstable: Boolean = false
)

/**
 * Complete Periodic Table of all 118 IUPAC-recognized chemical elements (Z = 1..118),
 * preserving authentic standard-condition physical colors, emission spectra, atomic masses,
 * electron configurations, and thermophysical reference values.
 */
object PeriodicTableCatalog {

    private fun e(
        z: Int,
        sym: String,
        name: String,
        mass: Double,
        grp: Int,
        per: Int,
        blk: String,
        cat: ElementCategory,
        cfg: String,
        valE: Int,
        ox: String,
        en: Double?,
        st: MatterState,
        dens: Double?,
        mp: Double?,
        bp: Double?,
        rad: Int?,
        appColor: Long,
        flame: Long? = null,
        desc: String,
        synthetic: Boolean = false
    ) = PeriodicElement(
        atomicNumber = z,
        symbol = sym,
        name = name,
        atomicMassU = mass,
        group = grp,
        period = per,
        block = blk,
        category = cat,
        electronConfig = cfg,
        valenceElectrons = valE,
        oxidationStates = ox,
        electronegativityPauling = en,
        standardState = st,
        densityGcm3 = dens,
        meltingPointK = mp,
        boilingPointK = bp,
        atomicRadiusPm = rad,
        appearanceColorArgb = appColor.toInt(),
        flameEmissionArgb = flame?.toInt(),
        propertiesSummary = desc,
        isSyntheticOrUnstable = synthetic
    )

    val ALL_118_ELEMENTS: List<PeriodicElement> = listOf(
        // Period 1
        e(1, "H", "Hydrogen", 1.008, 1, 1, "s", ElementCategory.REACTIVE_NONMETAL, "1s¹", 1, "-1, +1", 2.20, MatterState.GAS, 0.0000899, 13.99, 20.27, 53, 0xFFE2F1FF, 0xFF93C5FD, "Colorless diatomic gas; flammable, forms H₂O and acids."),
        e(2, "He", "Helium", 4.0026, 18, 1, "s", ElementCategory.NOBLE_GAS, "1s²", 2, "0", null, MatterState.GAS, 0.0001785, 0.95, 4.22, 31, 0xFFE0E7FF, null, "Inert monatomic gas; lowest boiling point of all elements."),

        // Period 2
        e(3, "Li", "Lithium", 6.94, 1, 2, "s", ElementCategory.ALKALI_METAL, "[He] 2s¹", 1, "+1", 0.98, MatterState.SOLID, 0.534, 453.65, 1603.0, 167, 0xFFD1D5DB, 0xFFEF4444, "Lightest solid metal; silvery-white, floats & reacts with water."),
        e(4, "Be", "Beryllium", 9.0122, 2, 2, "s", ElementCategory.ALKALINE_EARTH, "[He] 2s²", 2, "+2", 1.57, MatterState.SOLID, 1.85, 1560.0, 2742.0, 112, 0xFF9CA3AF, null, "Steel-gray light metal; rigid & high thermal conductivity."),
        e(5, "B", "Boron", 10.81, 13, 2, "p", ElementCategory.METALLOID, "[He] 2s² 2p¹", 3, "+3", 2.04, MatterState.SOLID, 2.34, 2349.0, 4200.0, 87, 0xFF4B5563, 0xFF22C55E, "Black-brown semiconductor metalloid; emerald-green flame."),
        e(6, "C", "Carbon", 12.011, 14, 2, "p", ElementCategory.REACTIVE_NONMETAL, "[He] 2s² 2p²", 4, "-4..+4", 2.55, MatterState.SOLID, 2.267, 3823.0, 4098.0, 67, 0xFF1F2937, null, "Graphite (black) & diamond allotropes; backbone of organic life."),
        e(7, "N", "Nitrogen", 14.007, 15, 2, "p", ElementCategory.REACTIVE_NONMETAL, "[He] 2s² 2p³", 5, "-3..+5", 3.04, MatterState.GAS, 0.00125, 63.15, 77.36, 56, 0xFFDBEAFE, null, "Colorless gas (78% of air); strong triple N≡N covalent bond."),
        e(8, "O", "Oxygen", 15.999, 16, 2, "p", ElementCategory.REACTIVE_NONMETAL, "[He] 2s² 2p⁴", 6, "-2, -1", 3.44, MatterState.GAS, 0.001429, 54.36, 90.20, 48, 0xFFBAE6FD, null, "Colorless gas (pale blue liquid); supports combustion & respiration."),
        e(9, "F", "Fluorine", 18.998, 17, 2, "p", ElementCategory.HALOGEN, "[He] 2s² 2p⁵", 7, "-1", 3.98, MatterState.GAS, 0.001696, 53.48, 85.03, 42, 0xFFFEF08A, null, "Pale yellow corrosive gas; highest electronegativity (3.98)."),
        e(10, "Ne", "Neon", 20.180, 18, 2, "p", ElementCategory.NOBLE_GAS, "[He] 2s² 2p⁶", 8, "0", null, MatterState.GAS, 0.00090, 24.56, 27.10, 38, 0xFFFECACA, 0xFFFF5722, "Colorless inert gas; glows intense reddish-orange under high voltage."),

        // Period 3
        e(11, "Na", "Sodium", 22.990, 1, 3, "s", ElementCategory.ALKALI_METAL, "[Ne] 3s¹", 1, "+1", 0.93, MatterState.SOLID, 0.968, 370.94, 1156.1, 190, 0xFFE5E7EB, 0xFFFACC15, "Soft silvery metal; reacts vigorously with H₂O forming NaOH + H₂."),
        e(12, "Mg", "Magnesium", 24.305, 2, 3, "s", ElementCategory.ALKALINE_EARTH, "[Ne] 3s²", 2, "+2", 1.31, MatterState.SOLID, 1.738, 923.0, 1363.0, 145, 0xFFD1D5DB, 0xFFF8FAFC, "Silvery light metal; burns with brilliant white light in O₂/CO₂."),
        e(13, "Al", "Aluminum", 26.982, 13, 3, "p", ElementCategory.POST_TRANSITION, "[Ne] 3s² 3p¹", 3, "+3", 1.61, MatterState.SOLID, 2.70, 933.47, 2743.0, 118, 0xFFCBD5E1, null, "Silvery ductile amphoteric metal; passivated by thin Al₂O₃ film."),
        e(14, "Si", "Silicon", 28.085, 14, 3, "p", ElementCategory.METALLOID, "[Ne] 3s² 3p²", 4, "-4, +4", 1.90, MatterState.SOLID, 2.329, 1687.0, 3538.0, 111, 0xFF64748B, null, "Lustrous blue-gray crystalline semiconductor."),
        e(15, "P", "Phosphorus", 30.974, 15, 3, "p", ElementCategory.REACTIVE_NONMETAL, "[Ne] 3s² 3p³", 5, "-3, +3, +5", 2.19, MatterState.SOLID, 1.823, 317.3, 553.7, 98, 0xFFDC2626, 0xFF86EFAC, "Waxy white/red solid allotropes; essential in ATP & nucleic acids."),
        e(16, "S", "Sulfur", 32.06, 16, 3, "p", ElementCategory.REACTIVE_NONMETAL, "[Ne] 3s² 3p⁴", 6, "-2, +4, +6", 2.58, MatterState.SOLID, 2.07, 388.36, 717.8, 88, 0xFFFACC15, 0xFF38BDF8, "Bright yellow crystalline solid; burns with a blue SO₂ flame."),
        e(17, "Cl", "Chlorine", 35.45, 17, 3, "p", ElementCategory.HALOGEN, "[Ne] 3s² 3p⁵", 7, "-1, +1, +5, +7", 3.16, MatterState.GAS, 0.0032, 171.6, 239.11, 79, 0xFFBEF264, null, "Yellow-green oxidizing halogen gas; forms Cl⁻ chlorides."),
        e(18, "Ar", "Argon", 39.948, 18, 3, "p", ElementCategory.NOBLE_GAS, "[Ne] 3s² 3p⁶", 8, "0", null, MatterState.GAS, 0.00178, 83.81, 87.30, 71, 0xFFDDD6FE, 0xFFA78BFA, "Third most abundant gas in air; inert shielding atmosphere."),

        // Period 4
        e(19, "K", "Potassium", 39.098, 1, 4, "s", ElementCategory.ALKALI_METAL, "[Ar] 4s¹", 1, "+1", 0.82, MatterState.SOLID, 0.862, 336.7, 1032.0, 243, 0xFFE5E7EB, 0xFFC084FC, "Soft silvery alkali metal; ignites in water with lilac flame."),
        e(20, "Ca", "Calcium", 40.078, 2, 4, "s", ElementCategory.ALKALINE_EARTH, "[Ar] 4s²", 2, "+2", 1.00, MatterState.SOLID, 1.55, 1115.0, 1757.0, 194, 0xFFD1D5DB, 0xFFFB7185, "Dull gray-silver metal; reacts with water to form Ca(OH)₂ + H₂."),
        e(21, "Sc", "Scandium", 44.956, 3, 4, "d", ElementCategory.TRANSITION_METAL, "[Ar] 3d¹ 4s²", 3, "+3", 1.36, MatterState.SOLID, 2.985, 1814.0, 3109.0, 184, 0xFFCBD5E1, null, "Silvery-white lightweight transition metal."),
        e(22, "Ti", "Titanium", 47.867, 4, 4, "d", ElementCategory.TRANSITION_METAL, "[Ar] 3d² 4s²", 4, "+2, +3, +4", 1.54, MatterState.SOLID, 4.506, 1941.0, 3560.0, 176, 0xFF94A3B8, null, "High-strength corrosion-resistant silvery aerospace metal."),
        e(23, "V", "Vanadium", 50.942, 5, 4, "d", ElementCategory.TRANSITION_METAL, "[Ar] 3d³ 4s²", 5, "+2..+5", 1.63, MatterState.SOLID, 6.11, 2183.0, 3680.0, 171, 0xFF94A3B8, null, "Silvery-gray metal with colorful aqueous +2/+3/+4/+5 ions."),
        e(24, "Cr", "Chromium", 51.996, 6, 4, "d", ElementCategory.TRANSITION_METAL, "[Ar] 3d⁵ 4s¹", 6, "+2, +3, +6", 1.66, MatterState.SOLID, 7.19, 2180.0, 2944.0, 166, 0xFFE2E8F0, null, "Lustrous steely metal; Cr(III) green & Cr₂O₇²⁻ orange compounds."),
        e(25, "Mn", "Manganese", 54.938, 7, 4, "d", ElementCategory.TRANSITION_METAL, "[Ar] 3d⁵ 4s²", 7, "+2, +4, +7", 1.55, MatterState.SOLID, 7.21, 1519.0, 2334.0, 161, 0xFF9CA3AF, null, "Hard gray-pink metal; forms purple permanganate MnO₄⁻."),
        e(26, "Fe", "Iron", 55.845, 8, 4, "d", ElementCategory.TRANSITION_METAL, "[Ar] 3d⁶ 4s²", 8, "+2, +3", 1.83, MatterState.SOLID, 7.874, 1811.0, 3134.0, 156, 0xFF6B7280, null, "Ferromagnetic gray metal; Fe²⁺ pale green & Fe³⁺ amber/rust."),
        e(27, "Co", "Cobalt", 58.933, 9, 4, "d", ElementCategory.TRANSITION_METAL, "[Ar] 3d⁷ 4s²", 9, "+2, +3", 1.88, MatterState.SOLID, 8.90, 1768.0, 3200.0, 152, 0xFF64748B, null, "Hard lustrous gray metal; CoCl₂ hydrated pink <-> dry blue."),
        e(28, "Ni", "Nickel", 58.693, 10, 4, "d", ElementCategory.TRANSITION_METAL, "[Ar] 3d⁸ 4s²", 10, "+2", 1.91, MatterState.SOLID, 8.908, 1728.0, 3003.0, 149, 0xFFCBD5E1, null, "Silvery-white metal with golden tinge; forms green Ni²⁺ salts."),
        e(29, "Cu", "Copper", 63.546, 11, 4, "d", ElementCategory.TRANSITION_METAL, "[Ar] 3d¹⁰ 4s¹", 11, "+1, +2", 1.90, MatterState.SOLID, 8.96, 1357.77, 2835.0, 145, 0xFFB87333, 0xFF10B981, "Reddish-orange ductile conductor; Cu²⁺ azure blue & green flame."),
        e(30, "Zn", "Zinc", 65.38, 12, 4, "d", ElementCategory.TRANSITION_METAL, "[Ar] 3d¹⁰ 4s²", 2, "+2", 1.65, MatterState.SOLID, 7.14, 692.68, 1180.0, 142, 0xFF94A3B8, 0xFF67E8F9, "Bluish-silver metal; reacts readily with HCl to release H₂."),
        e(31, "Ga", "Gallium", 69.723, 13, 4, "p", ElementCategory.POST_TRANSITION, "[Ar] 3d¹⁰ 4s² 4p¹", 3, "+3", 1.81, MatterState.SOLID, 5.91, 302.91, 2673.0, 136, 0xFFCBD5E1, null, "Silvery metal that melts just above room temperature (29.8 °C)."),
        e(32, "Ge", "Germanium", 72.630, 14, 4, "p", ElementCategory.METALLOID, "[Ar] 3d¹⁰ 4s² 4p²", 4, "+2, +4", 2.01, MatterState.SOLID, 5.323, 1211.4, 3106.0, 125, 0xFF9CA3AF, null, "Grayish-white lustrous metalloid semiconductor."),
        e(33, "As", "Arsenic", 74.922, 15, 4, "p", ElementCategory.METALLOID, "[Ar] 3d¹⁰ 4s² 4p³", 5, "-3, +3, +5", 2.18, MatterState.SOLID, 5.727, 1090.0, 887.0, 114, 0xFF6B7280, null, "Metallic gray toxic metalloid; sublimes cleanly."),
        e(34, "Se", "Selenium", 78.971, 16, 4, "p", ElementCategory.REACTIVE_NONMETAL, "[Ar] 3d¹⁰ 4s² 4p⁴", 6, "-2, +4, +6", 2.55, MatterState.SOLID, 4.81, 494.0, 958.0, 103, 0xFF7F1D1D, null, "Gray/red photoconductive nonmetal."),
        e(35, "Br", "Bromine", 79.904, 17, 4, "p", ElementCategory.HALOGEN, "[Ar] 3d¹⁰ 4s² 4p⁵", 7, "-1, +1, +5", 2.96, MatterState.LIQUID, 3.1028, 265.8, 332.0, 94, 0xFF991B1B, null, "Only nonmetallic liquid at 25 °C; fuming deep reddish-brown."),
        e(36, "Kr", "Krypton", 83.798, 18, 4, "p", ElementCategory.NOBLE_GAS, "[Ar] 3d¹⁰ 4s² 4p⁶", 8, "0, +2", 3.00, MatterState.GAS, 0.00375, 115.78, 119.93, 88, 0xFFE9D5FF, null, "Colorless noble gas used in high-intensity flash lamps."),

        // Period 5
        e(37, "Rb", "Rubidium", 85.468, 1, 5, "s", ElementCategory.ALKALI_METAL, "[Kr] 5s¹", 1, "+1", 0.82, MatterState.SOLID, 1.532, 312.45, 961.0, 265, 0xFFD1D5DB, 0xFFDC2626, "Very soft silvery-white metal; explosive in water."),
        e(38, "Sr", "Strontium", 87.62, 2, 5, "s", ElementCategory.ALKALINE_EARTH, "[Kr] 5s²", 2, "+2", 0.95, MatterState.SOLID, 2.64, 1050.0, 1650.0, 219, 0xFFE5E7EB, 0xFFEF4444, "Silvery metal that oxidizes yellow; deep crimson flame."),
        e(39, "Y", "Yttrium", 88.906, 3, 5, "d", ElementCategory.TRANSITION_METAL, "[Kr] 4d¹ 5s²", 3, "+3", 1.22, MatterState.SOLID, 4.472, 1799.0, 3203.0, 212, 0xFFD1D5DB, null, "Silvery rare-earth transition metal used in YBCO superconductors."),
        e(40, "Zr", "Zirconium", 91.224, 4, 5, "d", ElementCategory.TRANSITION_METAL, "[Kr] 4d² 5s²", 4, "+4", 1.33, MatterState.SOLID, 6.52, 2128.0, 4650.0, 206, 0xFF9CA3AF, null, "Grayish-white corrosion-resistant metal."),
        e(41, "Nb", "Niobium", 92.906, 5, 5, "d", ElementCategory.TRANSITION_METAL, "[Kr] 4d⁴ 5s¹", 5, "+5", 1.60, MatterState.SOLID, 8.57, 2750.0, 5017.0, 198, 0xFF94A3B8, null, "Ductile gray superconducting transition metal."),
        e(42, "Mo", "Molybdenum", 95.95, 6, 5, "d", ElementCategory.TRANSITION_METAL, "[Kr] 4d⁵ 5s¹", 6, "+4, +6", 2.16, MatterState.SOLID, 10.28, 2896.0, 4912.0, 190, 0xFF94A3B8, null, "High-melting silvery metal essential in nitrogenase enzymes."),
        e(43, "Tc", "Technetium", 98.0, 7, 5, "d", ElementCategory.TRANSITION_METAL, "[Kr] 4d⁵ 5s²", 7, "+4, +7", 1.90, MatterState.SYNTHETIC_TRACE, 11.0, 2430.0, 4538.0, 183, 0xFF9CA3AF, null, "Lightest purely radioactive element; medical imaging isotope.", synthetic = true),
        e(44, "Ru", "Ruthenium", 101.07, 8, 5, "d", ElementCategory.TRANSITION_METAL, "[Kr] 4d⁷ 5s¹", 8, "+3, +4, +8", 2.20, MatterState.SOLID, 12.45, 2607.0, 4423.0, 178, 0xFFCBD5E1, null, "Hard silvery platinum-group catalyst metal."),
        e(45, "Rh", "Rhodium", 102.91, 9, 5, "d", ElementCategory.TRANSITION_METAL, "[Kr] 4d⁸ 5s¹", 9, "+3", 2.28, MatterState.SOLID, 12.41, 2237.0, 3968.0, 173, 0xFFE2E8F0, null, "Highly reflective silvery-white catalytic converter metal."),
        e(46, "Pd", "Palladium", 106.42, 10, 5, "d", ElementCategory.TRANSITION_METAL, "[Kr] 4d¹⁰", 10, "+2, +4", 2.20, MatterState.SOLID, 12.023, 1828.05, 3236.0, 169, 0xFFE2E8F0, null, "Silvery-white metal that absorbs 900x its volume of H₂."),
        e(47, "Ag", "Silver", 107.87, 11, 5, "d", ElementCategory.TRANSITION_METAL, "[Kr] 4d¹⁰ 5s¹", 11, "+1", 1.93, MatterState.SOLID, 10.49, 1234.93, 2435.0, 165, 0xFFF1F5F9, null, "Highest electrical & thermal conductivity; Ag⁺ + Cl⁻ -> AgCl↓."),
        e(48, "Cd", "Cadmium", 112.41, 12, 5, "d", ElementCategory.TRANSITION_METAL, "[Kr] 4d¹⁰ 5s²", 2, "+2", 1.69, MatterState.SOLID, 8.65, 594.22, 1040.0, 161, 0xFFCBD5E1, null, "Soft bluish-white metal; forms yellow CdS pigment."),
        e(49, "In", "Indium", 114.82, 13, 5, "p", ElementCategory.POST_TRANSITION, "[Kr] 4d¹⁰ 5s² 5p¹", 3, "+3", 1.78, MatterState.SOLID, 7.31, 429.75, 2345.0, 156, 0xFFE2E8F0, 0xFF4F46E5, "Soft silvery-white metal; gives indigo-violet flame."),
        e(50, "Sn", "Tin", 118.71, 14, 5, "p", ElementCategory.POST_TRANSITION, "[Kr] 4d¹⁰ 5s² 5p²", 4, "+2, +4", 1.96, MatterState.SOLID, 7.365, 505.08, 2875.0, 145, 0xFFD1D5DB, null, "Malleable silvery metal used in bronze and Pb-free solder."),
        e(51, "Sb", "Antimony", 121.76, 15, 5, "p", ElementCategory.METALLOID, "[Kr] 4d¹⁰ 5s² 5p³", 5, "-3, +3, +5", 2.05, MatterState.SOLID, 6.697, 903.78, 1908.0, 133, 0xFF94A3B8, null, "Lustrous bluish-gray brittle metalloid."),
        e(52, "Te", "Tellurium", 127.60, 16, 5, "p", ElementCategory.METALLOID, "[Kr] 4d¹⁰ 5s² 5p⁴", 6, "-2, +4, +6", 2.10, MatterState.SOLID, 6.24, 722.66, 1261.0, 123, 0xFF9CA3AF, null, "Silvery-white brittle semiconductor metalloid."),
        e(53, "I", "Iodine", 126.90, 17, 5, "p", ElementCategory.HALOGEN, "[Kr] 4d¹⁰ 5s² 5p⁵", 7, "-1, +1, +5, +7", 2.66, MatterState.SOLID, 4.933, 386.85, 457.4, 115, 0xFF4C1D95, null, "Lustrous violet-black crystals; sublimes into purple vapor."),
        e(54, "Xe", "Xenon", 131.29, 18, 5, "p", ElementCategory.NOBLE_GAS, "[Kr] 4d¹⁰ 5s² 5p⁶", 8, "0, +2, +4, +6", 2.60, MatterState.GAS, 0.00589, 161.4, 165.05, 108, 0xFFC4B5FD, 0xFF60A5FA, "Dense noble gas used in ion thrusters; forms XeF₂/XeF₄."),

        // Period 6
        e(55, "Cs", "Cesium", 132.91, 1, 6, "s", ElementCategory.ALKALI_METAL, "[Xe] 6s¹", 1, "+1", 0.79, MatterState.SOLID, 1.93, 301.7, 944.0, 298, 0xFFFDE68A, 0xFF6366F1, "Pale gold soft alkali metal; explodes immediately in water."),
        e(56, "Ba", "Barium", 137.33, 2, 6, "s", ElementCategory.ALKALINE_EARTH, "[Xe] 6s²", 2, "+2", 0.89, MatterState.SOLID, 3.51, 1000.0, 2118.0, 253, 0xFFD1D5DB, 0xFF4ADE80, "Soft silvery metal; apple-green flame; forms insoluble BaSO₄."),
        e(57, "La", "Lanthanum", 138.91, 3, 6, "f", ElementCategory.LANTHANIDE, "[Xe] 5d¹ 6s²", 3, "+3", 1.10, MatterState.SOLID, 6.162, 1193.0, 3737.0, 195, 0xFFD1D5DB, null, "Silvery ductile lanthanide prototype."),
        e(58, "Ce", "Cerium", 140.12, 3, 6, "f", ElementCategory.LANTHANIDE, "[Xe] 4f¹ 5d¹ 6s²", 3, "+3, +4", 1.12, MatterState.SOLID, 6.77, 1068.0, 3716.0, 185, 0xFFCBD5E1, null, "Most abundant rare-earth metal; sparks when struck (ferrocerium)."),
        e(59, "Pr", "Praseodymium", 140.91, 3, 6, "f", ElementCategory.LANTHANIDE, "[Xe] 4f³ 6s²", 3, "+3", 1.13, MatterState.SOLID, 6.77, 1208.0, 3403.0, 247, 0xFFE2E8F0, null, "Silvery metal; green Pr³⁺ salts."),
        e(60, "Nd", "Neodymium", 144.24, 3, 6, "f", ElementCategory.LANTHANIDE, "[Xe] 4f⁴ 6s²", 3, "+3", 1.14, MatterState.SOLID, 7.01, 1297.0, 3347.0, 206, 0xFFD1D5DB, null, "Silvery metal; forms strongest Nd₂Fe₁₄B permanent magnets."),
        e(61, "Pm", "Promethium", 145.0, 3, 6, "f", ElementCategory.LANTHANIDE, "[Xe] 4f⁵ 6s²", 3, "+3", 1.13, MatterState.SYNTHETIC_TRACE, 7.26, 1315.0, 3273.0, 205, 0xFF9CA3AF, null, "Radioactive lanthanide with no stable isotopes.", synthetic = true),
        e(62, "Sm", "Samarium", 150.36, 3, 6, "f", ElementCategory.LANTHANIDE, "[Xe] 4f⁶ 6s²", 3, "+2, +3", 1.17, MatterState.SOLID, 7.52, 1345.0, 2173.0, 238, 0xFFD1D5DB, null, "Silvery metal used in SmCo high-temp magnets."),
        e(63, "Eu", "Europium", 151.96, 3, 6, "f", ElementCategory.LANTHANIDE, "[Xe] 4f⁷ 6s²", 2, "+2, +3", 1.20, MatterState.SOLID, 5.244, 1099.0, 1802.0, 231, 0xFFE5E7EB, null, "Most reactive lanthanide; red/blue phosphors."),
        e(64, "Gd", "Gadolinium", 157.25, 3, 6, "f", ElementCategory.LANTHANIDE, "[Xe] 4f⁷ 5d¹ 6s²", 3, "+3", 1.20, MatterState.SOLID, 7.90, 1585.0, 3273.0, 233, 0xFFD1D5DB, null, "Strongly paramagnetic lanthanide used in MRI contrast agents."),
        e(65, "Tb", "Terbium", 158.93, 3, 6, "f", ElementCategory.LANTHANIDE, "[Xe] 4f⁹ 6s²", 3, "+3", 1.20, MatterState.SOLID, 8.23, 1629.0, 3396.0, 225, 0xFFCBD5E1, null, "Silvery lanthanide producing vivid green luminescence."),
        e(66, "Dy", "Dysprosium", 162.50, 3, 6, "f", ElementCategory.LANTHANIDE, "[Xe] 4f¹⁰ 6s²", 3, "+3", 1.22, MatterState.SOLID, 8.54, 1680.0, 2840.0, 228, 0xFFCBD5E1, null, "High magnetic susceptibility rare-earth metal."),
        e(67, "Ho", "Holmium", 164.93, 3, 6, "f", ElementCategory.LANTHANIDE, "[Xe] 4f¹¹ 6s²", 3, "+3", 1.23, MatterState.SOLID, 8.79, 1734.0, 2873.0, 226, 0xFFD1D5DB, null, "Highest magnetic moment of any naturally occurring element."),
        e(68, "Er", "Erbium", 167.26, 3, 6, "f", ElementCategory.LANTHANIDE, "[Xe] 4f¹² 6s²", 3, "+3", 1.24, MatterState.SOLID, 9.066, 1802.0, 3141.0, 226, 0xFFD1D5DB, null, "Silvery metal; Er³⁺ gives pink coloration in fiber amplifiers."),
        e(69, "Tm", "Thulium", 168.93, 3, 6, "f", ElementCategory.LANTHANIDE, "[Xe] 4f¹³ 6s²", 3, "+3", 1.25, MatterState.SOLID, 9.32, 1818.0, 2223.0, 222, 0xFFD1D5DB, null, "Least abundant stable lanthanide; portable X-ray source."),
        e(70, "Yb", "Ytterbium", 173.05, 3, 6, "f", ElementCategory.LANTHANIDE, "[Xe] 4f¹⁴ 6s²", 2, "+2, +3", 1.10, MatterState.SOLID, 6.90, 1097.0, 1469.0, 222, 0xFFE5E7EB, null, "Soft silvery lanthanide used in optical lattice clocks."),
        e(71, "Lu", "Lutetium", 174.97, 3, 6, "d", ElementCategory.LANTHANIDE, "[Xe] 4f¹⁴ 5d¹ 6s²", 3, "+3", 1.27, MatterState.SOLID, 9.841, 1925.0, 3675.0, 217, 0xFFCBD5E1, null, "Densest & hardest lanthanide."),
        e(72, "Hf", "Hafnium", 178.49, 4, 6, "d", ElementCategory.TRANSITION_METAL, "[Xe] 4f¹⁴ 5d² 6s²", 4, "+4", 1.30, MatterState.SOLID, 13.31, 2506.0, 4876.0, 208, 0xFF94A3B8, null, "Silvery high-melting neutron-absorbing metal."),
        e(73, "Ta", "Tantalum", 180.95, 5, 6, "d", ElementCategory.TRANSITION_METAL, "[Xe] 4f¹⁴ 5d³ 6s²", 5, "+5", 1.50, MatterState.SOLID, 16.69, 3290.0, 5731.0, 200, 0xFF64748B, null, "Blue-gray ultra-corrosion-resistant capacitor metal."),
        e(74, "W", "Tungsten", 183.84, 6, 6, "d", ElementCategory.TRANSITION_METAL, "[Xe] 4f¹⁴ 5d⁴ 6s²", 6, "+4, +6", 2.36, MatterState.SOLID, 19.25, 3695.0, 6203.0, 193, 0xFF6B7280, null, "Highest melting point of all metals (3695 K / 3422 °C)."),
        e(75, "Re", "Rhenium", 186.21, 7, 6, "d", ElementCategory.TRANSITION_METAL, "[Xe] 4f¹⁴ 5d⁵ 6s²", 7, "+4, +7", 1.90, MatterState.SOLID, 21.02, 3459.0, 5869.0, 188, 0xFF9CA3AF, null, "Silvery-gray ultra-dense jet-turbine superalloy metal."),
        e(76, "Os", "Osmium", 190.23, 8, 6, "d", ElementCategory.TRANSITION_METAL, "[Xe] 4f¹⁴ 5d⁶ 6s²", 8, "+4, +8", 2.20, MatterState.SOLID, 22.59, 3306.0, 5285.0, 185, 0xFF475569, null, "Densest naturally occurring element (22.59 g/cm³); bluish-gray."),
        e(77, "Ir", "Iridium", 192.22, 9, 6, "d", ElementCategory.TRANSITION_METAL, "[Xe] 4f¹⁴ 5d⁷ 6s²", 9, "+3, +4", 2.20, MatterState.SOLID, 22.56, 2719.0, 4403.0, 180, 0xFFE2E8F0, null, "Most corrosion-resistant metal known; silvery-white."),
        e(78, "Pt", "Platinum", 195.08, 10, 6, "d", ElementCategory.TRANSITION_METAL, "[Xe] 4f¹⁴ 5d⁹ 6s¹", 10, "+2, +4", 2.28, MatterState.SOLID, 21.45, 2041.4, 4098.0, 177, 0xFFF1F5F9, null, "Silvery-white noble metal; inert standard hydrogen electrode."),
        e(79, "Au", "Gold", 196.97, 11, 6, "d", ElementCategory.TRANSITION_METAL, "[Xe] 4f¹⁴ 5d¹⁰ 6s¹", 11, "+1, +3", 2.54, MatterState.SOLID, 19.30, 1337.33, 3243.0, 174, 0xFFF59E0B, null, "Lustrous metallic yellow; unreactive except in aqua regia."),
        e(80, "Hg", "Mercury", 200.59, 12, 6, "d", ElementCategory.TRANSITION_METAL, "[Xe] 4f¹⁴ 5d¹⁰ 6s²", 2, "+1, +2", 2.00, MatterState.LIQUID, 13.534, 234.32, 629.88, 171, 0xFFE2E8F0, null, "Only metallic element liquid at room temperature (25 °C)."),
        e(81, "Tl", "Thallium", 204.38, 13, 6, "p", ElementCategory.POST_TRANSITION, "[Xe] 4f¹⁴ 5d¹⁰ 6s² 6p¹", 3, "+1, +3", 1.62, MatterState.SOLID, 11.85, 577.0, 1746.0, 156, 0xFF94A3B8, 0xFF22C55E, "Soft gray metal; bright green emission spectrum."),
        e(82, "Pb", "Lead", 207.2, 14, 6, "p", ElementCategory.POST_TRANSITION, "[Xe] 4f¹⁴ 5d¹⁰ 6s² 6p²", 4, "+2, +4", 1.87, MatterState.SOLID, 11.34, 600.61, 2022.0, 154, 0xFF475569, 0xFF93C5FD, "Dense bluish-gray soft metal; Pb²⁺ + 2I⁻ -> golden PbI₂↓."),
        e(83, "Bi", "Bismuth", 208.98, 15, 6, "p", ElementCategory.POST_TRANSITION, "[Xe] 4f¹⁴ 5d¹⁰ 6s² 6p³", 5, "+3, +5", 2.02, MatterState.SOLID, 9.78, 544.7, 1837.0, 143, 0xFFD8B4FE, null, "Diamagnetic silvery-pink metal forming iridescent oxide crystals."),
        e(84, "Po", "Polonium", 209.0, 16, 6, "p", ElementCategory.POST_TRANSITION, "[Xe] 4f¹⁴ 5d¹⁰ 6s² 6p⁴", 6, "+2, +4", 2.00, MatterState.SOLID, 9.196, 527.0, 1235.0, 135, 0xFF9CA3AF, null, "Intensely radioactive alpha-emitting silvery metal.", synthetic = false),
        e(85, "At", "Astatine", 210.0, 17, 6, "p", ElementCategory.HALOGEN, "[Xe] 4f¹⁴ 5d¹⁰ 6s² 6p⁵", 7, "-1, +1", 2.20, MatterState.SYNTHETIC_TRACE, 7.0, 575.0, 610.0, 127, 0xFF4B5563, null, "Rarest naturally occurring element; predicted dark metallic.", synthetic = true),
        e(86, "Rn", "Radon", 222.0, 18, 6, "p", ElementCategory.NOBLE_GAS, "[Xe] 4f¹⁴ 5d¹⁰ 6s² 6p⁶", 8, "0, +2", 2.20, MatterState.GAS, 0.00973, 202.0, 211.5, 120, 0xFFDDD6FE, null, "Dense colorless radioactive noble gas."),

        // Period 7
        e(87, "Fr", "Francium", 223.0, 1, 7, "s", ElementCategory.ALKALI_METAL, "[Rn] 7s¹", 1, "+1", 0.70, MatterState.SYNTHETIC_TRACE, 1.87, 300.0, 950.0, 348, 0xFF9CA3AF, null, "Short-lived radioactive alkali metal (half-life 22 min).", synthetic = true),
        e(88, "Ra", "Radium", 226.0, 2, 7, "s", ElementCategory.ALKALINE_EARTH, "[Rn] 7s²", 2, "+2", 0.90, MatterState.SOLID, 5.5, 973.0, 2010.0, 283, 0xFFE5E7EB, 0xFFFB7185, "Silvery-white glowing radioactive alkaline earth metal."),
        e(89, "Ac", "Actinium", 227.0, 3, 7, "f", ElementCategory.ACTINIDE, "[Rn] 6d¹ 7s²", 3, "+3", 1.10, MatterState.SOLID, 10.0, 1500.0, 3500.0, 195, 0xFFCBD5E1, null, "Silvery radioactive metal; glows pale blue in the dark."),
        e(90, "Th", "Thorium", 232.04, 3, 7, "f", ElementCategory.ACTINIDE, "[Rn] 6d² 7s²", 4, "+4", 1.30, MatterState.SOLID, 11.72, 2023.0, 5061.0, 180, 0xFF9CA3AF, null, "Silvery-white weakly radioactive fertile nuclear fuel."),
        e(91, "Pa", "Protactinium", 231.04, 3, 7, "f", ElementCategory.ACTINIDE, "[Rn] 5f² 6d¹ 7s²", 5, "+4, +5", 1.50, MatterState.SOLID, 15.37, 1841.0, 4300.0, 180, 0xFF9CA3AF, null, "Dense silvery-gray scarce actinide."),
        e(92, "U", "Uranium", 238.03, 3, 7, "f", ElementCategory.ACTINIDE, "[Rn] 5f³ 6d¹ 7s²", 6, "+4, +6", 1.38, MatterState.SOLID, 19.1, 1405.3, 4404.0, 175, 0xFF6B7280, null, "Dense silvery-gray actinide; UO₂²⁺ yellow-green fluorescent ions."),
        e(93, "Np", "Neptunium", 237.0, 3, 7, "f", ElementCategory.ACTINIDE, "[Rn] 5f⁴ 6d¹ 7s²", 7, "+3..+7", 1.36, MatterState.SOLID, 20.45, 912.0, 4447.0, 175, 0xFF94A3B8, null, "First synthetic transuranic silvery actinide.", synthetic = true),
        e(94, "Pu", "Plutonium", 244.0, 3, 7, "f", ElementCategory.ACTINIDE, "[Rn] 5f⁶ 7s²", 8, "+3..+6", 1.28, MatterState.SOLID, 19.816, 912.5, 3505.0, 175, 0xFF64748B, null, "Silvery actinide powering deep-space RTGs (Voyager/Perseverance).", synthetic = true),
        e(95, "Am", "Americium", 243.0, 3, 7, "f", ElementCategory.ACTINIDE, "[Rn] 5f⁷ 7s²", 3, "+3", 1.13, MatterState.SYNTHETIC_TRACE, 12.0, 1449.0, 2880.0, 175, 0xFF9CA3AF, null, "Silvery synthetic actinide used in smoke detectors.", synthetic = true),
        e(96, "Cm", "Curium", 247.0, 3, 7, "f", ElementCategory.ACTINIDE, "[Rn] 5f⁷ 6d¹ 7s²", 3, "+3", 1.28, MatterState.SYNTHETIC_TRACE, 13.51, 1613.0, 3383.0, 176, 0xFF9CA3AF, null, "Radioactive actinide used in Mars rover alpha-particle spectrometers.", synthetic = true),
        e(97, "Bk", "Berkelium", 247.0, 3, 7, "f", ElementCategory.ACTINIDE, "[Rn] 5f⁹ 7s²", 3, "+3, +4", 1.30, MatterState.SYNTHETIC_TRACE, 14.78, 1259.0, 2900.0, 176, 0xFF9CA3AF, null, "Silvery synthetic actinide.", synthetic = true),
        e(98, "Cf", "Californium", 251.0, 3, 7, "f", ElementCategory.ACTINIDE, "[Rn] 5f¹⁰ 7s²", 3, "+3", 1.30, MatterState.SYNTHETIC_TRACE, 15.1, 1173.0, 1743.0, 176, 0xFF9CA3AF, null, "Strong neutron-emitting synthetic actinide.", synthetic = true),
        e(99, "Es", "Einsteinium", 252.0, 3, 7, "f", ElementCategory.ACTINIDE, "[Rn] 5f¹¹ 7s²", 3, "+3", 1.30, MatterState.SYNTHETIC_TRACE, 8.84, 1133.0, 1269.0, null, 0xFF94A3B8, null, "Radioactive synthetic actinide (trace microgram scale).", synthetic = true),
        e(100, "Fm", "Fermium", 257.0, 3, 7, "f", ElementCategory.ACTINIDE, "[Rn] 5f¹² 7s²", 3, "+3", 1.30, MatterState.SYNTHETIC_TRACE, 9.7, 1800.0, null, null, 0xFF64748B, null, "Heavy synthetic element; no weighable bulk sample.", synthetic = true),
        e(101, "Md", "Mendelevium", 258.0, 3, 7, "f", ElementCategory.ACTINIDE, "[Rn] 5f¹³ 7s²", 3, "+2, +3", 1.30, MatterState.SYNTHETIC_TRACE, 10.3, 1100.0, null, null, 0xFF64748B, null, "Synthetic atom-at-a-time actinide.", synthetic = true),
        e(102, "No", "Nobelium", 259.0, 3, 7, "f", ElementCategory.ACTINIDE, "[Rn] 5f¹⁴ 7s²", 2, "+2, +3", 1.30, MatterState.SYNTHETIC_TRACE, 9.9, 1100.0, null, null, 0xFF64748B, null, "Synthetic actinide; stable +2 oxidation state in solution.", synthetic = true),
        e(103, "Lr", "Lawrencium", 266.0, 3, 7, "d", ElementCategory.ACTINIDE, "[Rn] 5f¹⁴ 7s² 7p¹", 3, "+3", 1.30, MatterState.SYNTHETIC_TRACE, 15.6, 1900.0, null, null, 0xFF64748B, null, "Final member of the actinide series (synthetic).", synthetic = true),
        e(104, "Rf", "Rutherfordium", 267.0, 4, 7, "d", ElementCategory.SYNTHETIC_HEAVY, "[Rn] 5f¹⁴ 6d² 7s²", 4, "+4", null, MatterState.SYNTHETIC_TRACE, 23.2, 2400.0, 5800.0, null, 0xFF64748B, null, "Synthetic transactinide; predicted silvery solid.", synthetic = true),
        e(105, "Db", "Dubnium", 268.0, 5, 7, "d", ElementCategory.SYNTHETIC_HEAVY, "[Rn] 5f¹⁴ 6d³ 7s²", 5, "+5", null, MatterState.SYNTHETIC_TRACE, 29.3, null, null, null, 0xFF64748B, null, "Synthetic Group 5 superheavy element.", synthetic = true),
        e(106, "Sg", "Seaborgium", 269.0, 6, 7, "d", ElementCategory.SYNTHETIC_HEAVY, "[Rn] 5f¹⁴ 6d⁴ 7s²", 6, "+6", null, MatterState.SYNTHETIC_TRACE, 35.0, null, null, null, 0xFF64748B, null, "Synthetic Group 6 element; forms volatile SgO₂Cl₂.", synthetic = true),
        e(107, "Bh", "Bohrium", 270.0, 7, 7, "d", ElementCategory.SYNTHETIC_HEAVY, "[Rn] 5f¹⁴ 6d⁵ 7s²", 7, "+7", null, MatterState.SYNTHETIC_TRACE, 37.1, null, null, null, 0xFF64748B, null, "Synthetic Group 7 superheavy element.", synthetic = true),
        e(108, "Hs", "Hassium", 277.0, 8, 7, "d", ElementCategory.SYNTHETIC_HEAVY, "[Rn] 5f¹⁴ 6d⁶ 7s²", 8, "+8", null, MatterState.SYNTHETIC_TRACE, 40.7, null, null, null, 0xFF64748B, null, "Synthetic Group 8 element; forms volatile HsO₄.", synthetic = true),
        e(109, "Mt", "Meitnerium", 278.0, 9, 7, "d", ElementCategory.SYNTHETIC_HEAVY, "[Rn] 5f¹⁴ 6d⁷ 7s²", 9, "+3 (pred)", null, MatterState.SYNTHETIC_TRACE, 37.4, null, null, null, 0xFF64748B, null, "Synthetic Group 9 superheavy element (milliseconds half-life).", synthetic = true),
        e(110, "Ds", "Darmstadtium", 281.0, 10, 7, "d", ElementCategory.SYNTHETIC_HEAVY, "[Rn] 5f¹⁴ 6d⁸ 7s²", 10, "+2, +4 (pred)", null, MatterState.SYNTHETIC_TRACE, 34.8, null, null, null, 0xFF64748B, null, "Synthetic Group 10 superheavy element.", synthetic = true),
        e(111, "Rg", "Roentgenium", 282.0, 11, 7, "d", ElementCategory.SYNTHETIC_HEAVY, "[Rn] 5f¹⁴ 6d⁹ 7s²", 11, "+3 (pred)", null, MatterState.SYNTHETIC_TRACE, 28.7, null, null, null, 0xFF64748B, null, "Synthetic Group 11 superheavy element.", synthetic = true),
        e(112, "Cn", "Copernicium", 285.0, 12, 7, "d", ElementCategory.SYNTHETIC_HEAVY, "[Rn] 5f¹⁴ 6d¹⁰ 7s²", 2, "+2 (pred)", null, MatterState.SYNTHETIC_TRACE, 14.0, null, 340.0, null, 0xFF64748B, null, "Synthetic Group 12 element; relativistic volatile metal.", synthetic = true),
        e(113, "Nh", "Nihonium", 286.0, 13, 7, "p", ElementCategory.SYNTHETIC_HEAVY, "[Rn] 5f¹⁴ 6d¹⁰ 7s² 7p¹", 3, "+1 (pred)", null, MatterState.SYNTHETIC_TRACE, 16.0, 700.0, 1430.0, null, 0xFF64748B, null, "Synthetic Group 13 element.", synthetic = true),
        e(114, "Fl", "Flerovium", 289.0, 14, 7, "p", ElementCategory.SYNTHETIC_HEAVY, "[Rn] 5f¹⁴ 6d¹⁰ 7s² 7p²", 4, "+2 (pred)", null, MatterState.SYNTHETIC_TRACE, 11.4, 200.0, 380.0, null, 0xFF64748B, null, "Synthetic Group 14 element near island of stability.", synthetic = true),
        e(115, "Mc", "Moscovium", 290.0, 15, 7, "p", ElementCategory.SYNTHETIC_HEAVY, "[Rn] 5f¹⁴ 6d¹⁰ 7s² 7p³", 5, "+1, +3 (pred)", null, MatterState.SYNTHETIC_TRACE, 13.5, 670.0, 1400.0, null, 0xFF64748B, null, "Synthetic Group 15 element.", synthetic = true),
        e(116, "Lv", "Livermorium", 293.0, 16, 7, "p", ElementCategory.SYNTHETIC_HEAVY, "[Rn] 5f¹⁴ 6d¹⁰ 7s² 7p⁴", 6, "+2 (pred)", null, MatterState.SYNTHETIC_TRACE, 12.9, 709.0, 1085.0, null, 0xFF64748B, null, "Synthetic Group 16 element.", synthetic = true),
        e(117, "Ts", "Tennessine", 294.0, 17, 7, "p", ElementCategory.SYNTHETIC_HEAVY, "[Rn] 5f¹⁴ 6d¹⁰ 7s² 7p⁵", 7, "-1, +1, +3 (pred)", null, MatterState.SYNTHETIC_TRACE, 7.2, 723.0, 883.0, null, 0xFF64748B, null, "Synthetic Group 17 element.", synthetic = true),
        e(118, "Og", "Oganesson", 294.0, 18, 7, "p", ElementCategory.SYNTHETIC_HEAVY, "[Rn] 5f¹⁴ 6d¹⁰ 7s² 7p⁶", 8, "0, +2 (pred)", null, MatterState.SYNTHETIC_TRACE, 7.2, 325.0, 450.0, null, 0xFF64748B, null, "Heaviest confirmed element (Z = 118); relativistic polarizable noble-group atom.", synthetic = true)
    )

    private val bySymbolMap: Map<String, PeriodicElement> = ALL_118_ELEMENTS.associateBy { it.symbol }
    private val byNumberMap: Map<Int, PeriodicElement> = ALL_118_ELEMENTS.associateBy { it.atomicNumber }

    fun findBySymbol(symbol: String): PeriodicElement? =
        bySymbolMap[symbol.trim()] ?: ALL_118_ELEMENTS.firstOrNull { it.symbol.equals(symbol.trim(), ignoreCase = true) }

    fun findByAtomicNumber(z: Int): PeriodicElement? = byNumberMap[z]

    fun search(query: String, categoryFilter: ElementCategory? = null): List<PeriodicElement> {
        val q = query.trim().lowercase()
        return ALL_118_ELEMENTS.filter { el ->
            (categoryFilter == null || el.category == categoryFilter) &&
                (q.isEmpty() ||
                    el.symbol.lowercase().contains(q) ||
                    el.name.lowercase().contains(q) ||
                    el.atomicNumber.toString() == q)
        }
    }
}
