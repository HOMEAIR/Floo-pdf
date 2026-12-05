package com.example.ui.screens.lab

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Biotech
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Functions
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Hardware
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.lab.engine.AutoReactionCalculationResult
import com.example.lab.engine.LabReagentStock
import com.example.lab.engine.ReactionInputEntry
import com.example.lab.models.CustomFormulaSpec
import com.example.lab.models.FormulaSubject
import com.example.lab.models.FormulaVariable
import com.example.lab.models.LabEquipmentCatalog
import com.example.lab.models.LabEquipmentSpec
import com.example.lab.models.LabFormulaCatalog
import com.example.lab.models.LabQuantitiesCatalog
import com.example.lab.models.LabUnitConverter
import com.example.lab.models.PeriodicElement
import com.example.lab.models.PeriodicTableCatalog
import com.example.lab.models.SafeMathExpressionEvaluator
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// ==================== HIGH-CONTRAST SCIENTIFIC LAB THEME TOKENS ====================

internal object LabPalette {
    val BgDeep = Color(0xFF0A1324)
    val GlassSurface = Color(0xF013223B)
    val GlassElevated = Color(0xF5192D4E)
    val CardSurface = Color(0xFF1D3357)
    val RailSurface = Color(0xEB0F1C33)
    val BorderSubtle = Color(0xFF33507A)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFFCBD5E1)
    val AccentCyan = Color(0xFF38BDF8)
    val AccentEmerald = Color(0xFF10B981)
    val AccentAmber = Color(0xFFF59E0B)
    val AccentCoral = Color(0xFFF87171)
}

internal val LabStudioDarkColorScheme = darkColorScheme(
    primary = LabPalette.AccentCyan,
    onPrimary = Color(0xFF042033),
    primaryContainer = Color(0xFF0C4A6E),
    onPrimaryContainer = Color(0xFFE0F2FE),
    secondary = LabPalette.AccentEmerald,
    onSecondary = Color(0xFF052E22),
    secondaryContainer = Color(0xFF064E3B),
    onSecondaryContainer = Color(0xFFD1FAE5),
    tertiary = LabPalette.AccentAmber,
    onTertiary = Color(0xFF2E1A02),
    tertiaryContainer = Color(0xFF78350F),
    onTertiaryContainer = Color(0xFFFEF3C7),
    background = LabPalette.BgDeep,
    onBackground = LabPalette.TextPrimary,
    surface = LabPalette.GlassSurface,
    onSurface = LabPalette.TextPrimary,
    surfaceVariant = LabPalette.CardSurface,
    onSurfaceVariant = LabPalette.TextSecondary,
    outline = LabPalette.BorderSubtle,
    outlineVariant = Color(0xFF284166),
    error = LabPalette.AccentCoral,
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2)
)

@Composable
private fun labTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = LabPalette.TextPrimary,
    unfocusedTextColor = LabPalette.TextPrimary,
    focusedBorderColor = LabPalette.AccentCyan,
    unfocusedBorderColor = LabPalette.BorderSubtle,
    focusedLabelColor = LabPalette.AccentCyan,
    unfocusedLabelColor = LabPalette.TextSecondary,
    focusedPlaceholderColor = LabPalette.TextSecondary,
    unfocusedPlaceholderColor = LabPalette.TextSecondary,
    cursorColor = LabPalette.AccentCyan
)

@Composable
private fun labChipColors() = FilterChipDefaults.filterChipColors(
    containerColor = LabPalette.CardSurface,
    labelColor = LabPalette.TextSecondary,
    iconColor = LabPalette.TextSecondary,
    selectedContainerColor = Color(0xFF0E7490),
    selectedLabelColor = Color.White,
    selectedLeadingIconColor = Color.White
)

@Composable
private fun LabRailIconButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) accent.copy(alpha = 0.28f) else Color.Transparent,
        contentColor = if (selected) Color.White else LabPalette.TextSecondary,
        border = if (selected) BorderStroke(1.dp, accent.copy(alpha = 0.85f)) else null,
        modifier = Modifier
            .width(46.dp)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) accent else LabPalette.TextSecondary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                fontSize = 9.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Color.White else LabPalette.TextSecondary,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

// ==================== LEFT NOTEPAD RAIL + COLLAPSIBLE CHEMISTRY DRAWER ====================

enum class ChemTrayTab { ELEMENTS, EQUIP_AND_REAGENTS, AUTO_REACTION }

@Composable
fun LabLeftChemistryDock(
    activeTab: ChemTrayTab?,
    onSelectTab: (ChemTrayTab?) -> Unit,
    drawerWidth: Dp,
    hasSelectedVessel: Boolean,
    lastAutoReaction: AutoReactionCalculationResult?,
    onSpawnEquipment: (LabEquipmentSpec, Float) -> Unit,
    onAddElementToBench: (PeriodicElement, Double) -> Unit,
    onAddReagentToBench: (String) -> Unit,
    onAutoCalculateReaction: (List<ReactionInputEntry>) -> Unit,
    onOpenPeriodicTableDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    var inspectedElement by remember { mutableStateOf<PeriodicElement?>(null) }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Slim 52dp Notepad-style edge rail (always accessible, never crowds center bench!)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = LabPalette.RailSurface,
            contentColor = LabPalette.TextPrimary,
            border = BorderStroke(1.dp, LabPalette.BorderSubtle),
            shadowElevation = 6.dp,
            modifier = Modifier
                .width(52.dp)
                .testTag("lab_left_rail")
        ) {
            Column(
                modifier = Modifier
                    .padding(vertical = 6.dp, horizontal = 3.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                LabRailIconButton(
                    icon = Icons.Default.Biotech,
                    label = "118",
                    selected = activeTab == ChemTrayTab.ELEMENTS,
                    accent = LabPalette.AccentCyan,
                    testTag = "lab_left_tab_elements",
                    onClick = {
                        onSelectTab(if (activeTab == ChemTrayTab.ELEMENTS) null else ChemTrayTab.ELEMENTS)
                    }
                )
                LabRailIconButton(
                    icon = Icons.Default.Science,
                    label = "Chem",
                    selected = activeTab == ChemTrayTab.EQUIP_AND_REAGENTS,
                    accent = LabPalette.AccentEmerald,
                    testTag = "lab_left_tab_equip",
                    onClick = {
                        onSelectTab(if (activeTab == ChemTrayTab.EQUIP_AND_REAGENTS) null else ChemTrayTab.EQUIP_AND_REAGENTS)
                    }
                )
                LabRailIconButton(
                    icon = Icons.Default.AutoFixHigh,
                    label = "Rxn",
                    selected = activeTab == ChemTrayTab.AUTO_REACTION,
                    accent = LabPalette.AccentAmber,
                    testTag = "lab_left_tab_rxn",
                    onClick = {
                        onSelectTab(if (activeTab == ChemTrayTab.AUTO_REACTION) null else ChemTrayTab.AUTO_REACTION)
                    }
                )
                HorizontalDivider(color = LabPalette.BorderSubtle.copy(alpha = 0.6f), modifier = Modifier.padding(horizontal = 6.dp))
                LabRailIconButton(
                    icon = Icons.Default.GridView,
                    label = "PT",
                    selected = false,
                    accent = LabPalette.AccentCyan,
                    testTag = "open_full_periodic_table_button",
                    onClick = onOpenPeriodicTableDialog
                )
            }
        }

        // Expandable Chemistry Drawer beside the rail
        AnimatedVisibility(
            visible = activeTab != null,
            enter = fadeIn() + expandHorizontally(expandFrom = Alignment.Start),
            exit = fadeOut() + shrinkHorizontally(shrinkTowards = Alignment.Start)
        ) {
            val currentTab = activeTab ?: ChemTrayTab.ELEMENTS
            var searchQuery by remember(currentTab) { mutableStateOf("") }
            var chemCategoryFilter by remember { mutableStateOf("All") }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = LabPalette.GlassSurface,
                contentColor = LabPalette.TextPrimary,
                border = BorderStroke(1.dp, LabPalette.BorderSubtle),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .width(drawerWidth)
                    .fillMaxHeight()
                    .testTag("lab_left_tray")
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when (currentTab) {
                                ChemTrayTab.ELEMENTS -> "Periodic Elements (118)"
                                ChemTrayTab.EQUIP_AND_REAGENTS -> "Chemistry & Reagents"
                                ChemTrayTab.AUTO_REACTION -> "Reaction Auto-Calc"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = LabPalette.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(onClick = { onSelectTab(null) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Collapse Chemistry tray", tint = LabPalette.TextSecondary, modifier = Modifier.size(16.dp))
                        }
                    }

                    if (currentTab != ChemTrayTab.AUTO_REACTION) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = {
                                Text(
                                    if (currentTab == ChemTrayTab.ELEMENTS) "Search H, Na, Fe, Au, 29..." else "Search beaker, HCl, CuSO4...",
                                    fontSize = 11.sp
                                )
                            },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = LabPalette.TextSecondary, modifier = Modifier.size(16.dp)) },
                            singleLine = true,
                            colors = labTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    when (currentTab) {
                        ChemTrayTab.ELEMENTS -> {
                            val filtered = remember(searchQuery) { PeriodicTableCatalog.search(searchQuery) }
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(4),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                items(filtered, key = { it.atomicNumber }) { el ->
                                    val tileColor = Color(el.category.badgeColorArgb)
                                    Surface(
                                        onClick = { inspectedElement = el },
                                        shape = RoundedCornerShape(8.dp),
                                        color = tileColor.copy(alpha = 0.22f),
                                        contentColor = LabPalette.TextPrimary,
                                        border = BorderStroke(1.dp, tileColor.copy(alpha = 0.78f)),
                                        modifier = Modifier.testTag("pt_tile_${el.symbol}")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(4.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text("${el.atomicNumber}", fontSize = 9.sp, color = tileColor, fontWeight = FontWeight.Bold)
                                            Text(el.symbol, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = LabPalette.TextPrimary)
                                            Box(
                                                modifier = Modifier
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(el.appearanceColorArgb))
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        ChemTrayTab.EQUIP_AND_REAGENTS -> {
                            val cats = listOf("All", "Reagents", "Glassware", "Heating", "Measuring")
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                items(cats) { c ->
                                    FilterChip(
                                        selected = chemCategoryFilter == c,
                                        onClick = { chemCategoryFilter = c },
                                        colors = labChipColors(),
                                        label = { Text(c, fontSize = 10.sp, maxLines = 1) },
                                        modifier = Modifier.height(28.dp)
                                    )
                                }
                            }

                            val q = searchQuery.trim().lowercase(Locale.US)
                            val showReagents = chemCategoryFilter == "All" || chemCategoryFilter == "Reagents"
                            val showEquip = chemCategoryFilter != "Reagents"
                            val reagentList = remember(q, showReagents) {
                                if (!showReagents) emptyList()
                                else LabReagentStock.REAGENTS.filter {
                                    q.isEmpty() || it.name.lowercase(Locale.US).contains(q) || it.formula.lowercase(Locale.US).contains(q)
                                }
                            }
                            val chemList = remember(q, chemCategoryFilter, showEquip) {
                                if (!showEquip) emptyList()
                                else LabEquipmentCatalog.CHEMISTRY_EQUIPMENTS.filter { eq ->
                                    val catMatch = when (chemCategoryFilter) {
                                        "Glassware" -> eq.category.contains("Glass", true) || eq.category.contains("Vessel", true) || eq.category.contains("Distill", true)
                                        "Heating" -> eq.category.contains("Heat", true)
                                        "Measuring" -> eq.category.contains("Measur", true) || eq.category.contains("Titration", true) || eq.category.contains("Sensor", true)
                                        else -> true
                                    }
                                    catMatch && (q.isEmpty() || eq.name.lowercase(Locale.US).contains(q) || eq.category.lowercase(Locale.US).contains(q))
                                }
                            }

                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                if (reagentList.isNotEmpty()) {
                                    item {
                                        Text("Stock Reagents (Tap to Pour)", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = LabPalette.AccentCyan)
                                    }
                                    items(reagentList, key = { it.formula }) { r ->
                                        Surface(
                                            onClick = { onAddReagentToBench(r.formula) },
                                            shape = RoundedCornerShape(10.dp),
                                            color = LabPalette.CardSurface,
                                            contentColor = LabPalette.TextPrimary,
                                            border = BorderStroke(0.8.dp, Color(r.colorHex).copy(alpha = 0.85f))
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                                            ) {
                                                Box(modifier = Modifier.size(13.dp).clip(CircleShape).background(Color(r.colorHex)).border(1.dp, Color.White.copy(alpha = 0.65f), CircleShape))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(r.name, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = LabPalette.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text("${r.formula} · M=${String.format(Locale.US, "%.1f", r.molarMass)}", fontSize = 9.5.sp, color = LabPalette.TextSecondary)
                                                }
                                                Text(if (hasSelectedVessel) "+Add" else "Pour", fontSize = 10.sp, color = LabPalette.AccentCyan, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                                if (chemList.isNotEmpty()) {
                                    item {
                                        Text("Chem Instruments (${chemList.size}) · Tap or Drag", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = LabPalette.AccentEmerald)
                                    }
                                    items(chemList, key = { it.id }) { equip ->
                                        var dragAccX by remember(equip.id) { mutableFloatStateOf(0f) }
                                        Surface(
                                            onClick = { onSpawnEquipment(equip, 0f) },
                                            shape = RoundedCornerShape(10.dp),
                                            color = LabPalette.CardSurface,
                                            contentColor = LabPalette.TextPrimary,
                                            modifier = Modifier
                                                .pointerInput(equip.id) {
                                                    detectDragGestures(
                                                        onDragStart = { dragAccX = 0f },
                                                        onDrag = { ch, drag -> ch.consume(); dragAccX += drag.x },
                                                        onDragEnd = {
                                                            if (dragAccX > 48f) {
                                                                onSpawnEquipment(equip, 85f)
                                                            }
                                                            dragAccX = 0f
                                                        }
                                                    )
                                                }
                                                .testTag("spawn_${equip.id}")
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(22.dp)
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(Color(equip.accentColorHex).copy(alpha = 0.25f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text("${equip.catalogNumber}", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(equip.accentColorHex))
                                                }
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(equip.name, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = LabPalette.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text("${equip.category} · ${equip.material.label}", fontSize = 9.5.sp, color = LabPalette.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                                Icon(Icons.Default.Add, contentDescription = "Place ${equip.name}", modifier = Modifier.size(16.dp), tint = LabPalette.AccentCyan)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        ChemTrayTab.AUTO_REACTION -> {
                            var r1Formula by remember { mutableStateOf("Zn") }
                            var r1Amount by remember { mutableStateOf("6.54") }
                            var r2Formula by remember { mutableStateOf("HCl") }
                            var r2Amount by remember { mutableStateOf("10.0") }

                            Column(
                                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Text("Left-Side Reactants (Mass g)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = LabPalette.TextPrimary)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedTextField(value = r1Formula, onValueChange = { r1Formula = it }, label = { Text("Reactant 1", fontSize = 10.sp) }, singleLine = true, colors = labTextFieldColors(), modifier = Modifier.weight(1f))
                                    OutlinedTextField(value = r1Amount, onValueChange = { r1Amount = it }, label = { Text("Mass (g)", fontSize = 10.sp) }, singleLine = true, colors = labTextFieldColors(), modifier = Modifier.weight(0.9f))
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedTextField(value = r2Formula, onValueChange = { r2Formula = it }, label = { Text("Reactant 2", fontSize = 10.sp) }, singleLine = true, colors = labTextFieldColors(), modifier = Modifier.weight(1f))
                                    OutlinedTextField(value = r2Amount, onValueChange = { r2Amount = it }, label = { Text("Mass (g)", fontSize = 10.sp) }, singleLine = true, colors = labTextFieldColors(), modifier = Modifier.weight(0.9f))
                                }
                                Button(
                                    onClick = {
                                        onAutoCalculateReaction(
                                            listOf(
                                                ReactionInputEntry(r1Formula, r1Amount.toDoubleOrNull() ?: 0.0, "g"),
                                                ReactionInputEntry(r2Formula, r2Amount.toDoubleOrNull() ?: 0.0, "g")
                                            )
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = LabPalette.AccentCyan, contentColor = Color(0xFF042033)),
                                    modifier = Modifier.fillMaxWidth().testTag("lab_auto_calculate_reaction_button")
                                ) {
                                    Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("AUTO CALCULATE", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                }

                                lastAutoReaction?.let { res ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFF0C4A6E),
                                        contentColor = Color.White,
                                        border = BorderStroke(1.dp, LabPalette.AccentCyan.copy(alpha = 0.65f))
                                    ) {
                                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text(res.balancedEquation, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE0F2FE))
                                            Text("Limiting: ${res.limitingReagent}" + (res.excessReagent?.let { " | Excess rem: ${String.format(Locale.US, "%.2f", res.remainingExcessGrams)}g $it" } ?: ""), fontSize = 10.5.sp, color = LabPalette.TextPrimary)
                                            res.products.forEach { p ->
                                                Text("-> ${p.formula}: ${String.format(Locale.US, "%.2f", p.massGrams)} g (${String.format(Locale.US, "%.3f", p.moles)} mol)", fontSize = 10.5.sp, fontWeight = FontWeight.Medium, color = Color(0xFFD1FAE5))
                                            }
                                            Text(String.format(Locale.US, "ΔH = %.1f kJ · Gas = %.2f L · pH %.1f", res.deltaHKJ, res.gasVolumeLitersStp, res.estimatedPh), fontSize = 10.sp, color = LabPalette.TextSecondary)
                                            Text(res.classification.label, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, color = LabPalette.AccentAmber)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    inspectedElement?.let { el ->
        PeriodicElementInspectorDialog(
            element = el,
            onAddToVessel = { grams ->
                onAddElementToBench(el, grams)
                inspectedElement = null
            },
            onDismiss = { inspectedElement = null }
        )
    }
}

// ==================== RIGHT NOTEPAD RAIL + COLLAPSIBLE PHYSICS & FORMULA DRAWER ====================

enum class PhysTrayTab { EQUIP, FORMULAS, UNITS_SI }

@Composable
fun LabRightPhysicsDock(
    activeTab: PhysTrayTab?,
    onSelectTab: (PhysTrayTab?) -> Unit,
    drawerWidth: Dp,
    calcVisible: Boolean,
    onToggleCalc: () -> Unit,
    customFormulas: List<CustomFormulaSpec>,
    onSpawnEquipment: (LabEquipmentSpec, Float) -> Unit,
    onSaveCustomFormula: (CustomFormulaSpec) -> Unit,
    onLoadIntoCalculator: (String, Map<String, Double>) -> Unit,
    modifier: Modifier = Modifier
) {
    var showFormulaBuilder by remember { mutableStateOf(false) }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        AnimatedVisibility(
            visible = activeTab != null,
            enter = fadeIn() + expandHorizontally(expandFrom = Alignment.End),
            exit = fadeOut() + shrinkHorizontally(shrinkTowards = Alignment.End)
        ) {
            val currentTab = activeTab ?: PhysTrayTab.EQUIP
            var searchQuery by remember(currentTab) { mutableStateOf("") }
            var physCategoryFilter by remember { mutableStateOf("All") }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = LabPalette.GlassSurface,
                contentColor = LabPalette.TextPrimary,
                border = BorderStroke(1.dp, LabPalette.BorderSubtle),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .width(drawerWidth)
                    .fillMaxHeight()
                    .testTag("lab_right_tray")
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when (currentTab) {
                                PhysTrayTab.EQUIP -> "Physics Equipment (50)"
                                PhysTrayTab.FORMULAS -> "Formulas & Solver"
                                PhysTrayTab.UNITS_SI -> "25+30 SI & Units"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = LabPalette.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(onClick = { onSelectTab(null) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Collapse Physics tray", tint = LabPalette.TextSecondary, modifier = Modifier.size(16.dp))
                        }
                    }

                    if (currentTab != PhysTrayTab.UNITS_SI) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text(if (currentTab == PhysTrayTab.EQUIP) "Search lens, ammeter, coil..." else "Search Ohm, PV=nRT, pH...", fontSize = 11.sp) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = LabPalette.TextSecondary, modifier = Modifier.size(16.dp)) },
                            singleLine = true,
                            colors = labTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    when (currentTab) {
                        PhysTrayTab.EQUIP -> {
                            val cats = listOf("All", "Electric", "Optics", "Mechanics", "Thermal")
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                items(cats) { c ->
                                    FilterChip(
                                        selected = physCategoryFilter == c,
                                        onClick = { physCategoryFilter = c },
                                        colors = labChipColors(),
                                        label = { Text(c, fontSize = 10.sp, maxLines = 1) },
                                        modifier = Modifier.height(28.dp)
                                    )
                                }
                            }
                            val q = searchQuery.trim().lowercase(Locale.US)
                            val physList = remember(q, physCategoryFilter) {
                                LabEquipmentCatalog.PHYSICS_EQUIPMENTS.filter { eq ->
                                    val catOk = when (physCategoryFilter) {
                                        "Electric" -> eq.category.contains("Elec", true) || eq.category.contains("Magnet", true) || eq.category.contains("Circuit", true)
                                        "Optics" -> eq.category.contains("Optic", true) || eq.category.contains("Wave", true)
                                        "Mechanics" -> eq.category.contains("Mech", true) || eq.category.contains("Measur", true)
                                        "Thermal" -> eq.category.contains("Therm", true) || eq.category.contains("Heat", true)
                                        else -> true
                                    }
                                    catOk && (q.isEmpty() || eq.name.lowercase(Locale.US).contains(q) || eq.category.lowercase(Locale.US).contains(q))
                                }
                            }
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                items(physList, key = { it.id }) { equip ->
                                    var dragAccX by remember(equip.id) { mutableFloatStateOf(0f) }
                                    Surface(
                                        onClick = { onSpawnEquipment(equip, 0f) },
                                        shape = RoundedCornerShape(10.dp),
                                        color = LabPalette.CardSurface,
                                        contentColor = LabPalette.TextPrimary,
                                        modifier = Modifier
                                            .pointerInput(equip.id) {
                                                detectDragGestures(
                                                    onDragStart = { dragAccX = 0f },
                                                    onDrag = { ch, drag -> ch.consume(); dragAccX += drag.x },
                                                    onDragEnd = {
                                                        if (dragAccX < -48f) {
                                                            onSpawnEquipment(equip, -85f)
                                                        }
                                                        dragAccX = 0f
                                                    }
                                                )
                                            }
                                            .testTag("spawn_${equip.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(Color(equip.accentColorHex).copy(alpha = 0.25f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text("${equip.catalogNumber}", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(equip.accentColorHex))
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(equip.name, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = LabPalette.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text("${equip.category}${equip.measurementUnit?.let { " · $it" } ?: ""}", fontSize = 9.5.sp, color = LabPalette.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            Icon(Icons.Default.Add, contentDescription = "Place ${equip.name}", modifier = Modifier.size(16.dp), tint = LabPalette.AccentCyan)
                                        }
                                    }
                                }
                            }
                        }

                        PhysTrayTab.FORMULAS -> {
                            Button(
                                onClick = { showFormulaBuilder = true },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = LabPalette.AccentCyan, contentColor = Color(0xFF042033)),
                                modifier = Modifier.fillMaxWidth().testTag("lab_formula_builder_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Free-Hand Formula Builder", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }

                            val formulas = remember(searchQuery) { LabFormulaCatalog.search(searchQuery) }
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                if (customFormulas.isNotEmpty()) {
                                    item { Text("My Custom Formulas", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = LabPalette.AccentAmber) }
                                    items(customFormulas, key = { it.id }) { cf ->
                                        Surface(
                                            onClick = { onLoadIntoCalculator(cf.expression, cf.variables.associate { it.symbol to it.defaultValue }) },
                                            shape = RoundedCornerShape(10.dp),
                                            color = Color(0xFF451A03),
                                            contentColor = Color(0xFFFEF3C7)
                                        ) {
                                            Column(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
                                                Text(cf.name, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                                Text("${cf.targetSymbol} = ${cf.expression} (${cf.targetUnit})", fontSize = 10.5.sp, fontFamily = FontFamily.Monospace, color = LabPalette.AccentAmber)
                                            }
                                        }
                                    }
                                }
                                items(formulas, key = { it.id }) { f ->
                                    Surface(
                                        onClick = { onLoadIntoCalculator(f.expression, f.variables.associate { it.symbol to it.defaultValue }) },
                                        shape = RoundedCornerShape(10.dp),
                                        color = LabPalette.CardSurface,
                                        contentColor = LabPalette.TextPrimary
                                    ) {
                                        Column(modifier = Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text("${f.title} (${f.chapter})", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = LabPalette.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(f.equationDisplay, fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = LabPalette.AccentCyan)
                                            Text("${f.applicabilityNote} · Tap to solve", fontSize = 9.5.sp, color = LabPalette.TextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }

                        PhysTrayTab.UNITS_SI -> {
                            var catIndex by remember { mutableIntStateOf(0) }
                            val cat = LabUnitConverter.CATEGORIES[catIndex]
                            var fromIdx by remember { mutableIntStateOf(0) }
                            var toIdx by remember { mutableIntStateOf(minOf(1, cat.units.lastIndex)) }
                            var inputStr by remember { mutableStateOf("100") }

                            val convertedVal = remember(catIndex, fromIdx, toIdx, inputStr) {
                                val v = inputStr.toDoubleOrNull() ?: Double.NaN
                                val f = cat.units.getOrElse(fromIdx) { cat.units.first() }
                                val t = cat.units.getOrElse(toIdx) { cat.units.last() }
                                LabUnitConverter.convert(v, f, t)
                            }

                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                item {
                                    Text("Unit Converter", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = LabPalette.AccentCyan)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        items(LabUnitConverter.CATEGORIES.indices.toList()) { idx ->
                                            FilterChip(
                                                selected = catIndex == idx,
                                                onClick = {
                                                    catIndex = idx
                                                    fromIdx = 0
                                                    toIdx = minOf(1, LabUnitConverter.CATEGORIES[idx].units.lastIndex)
                                                },
                                                colors = labChipColors(),
                                                label = { Text(LabUnitConverter.CATEGORIES[idx].name, fontSize = 10.sp, maxLines = 1) },
                                                modifier = Modifier.height(28.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        OutlinedTextField(
                                            value = inputStr,
                                            onValueChange = { inputStr = it },
                                            label = { Text(cat.units.getOrNull(fromIdx)?.symbol ?: "", fontSize = 10.sp) },
                                            singleLine = true,
                                            colors = labTextFieldColors(),
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(onClick = {
                                            val tmp = fromIdx; fromIdx = toIdx; toIdx = tmp
                                        }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Default.SwapHoriz, contentDescription = "Swap units", tint = LabPalette.AccentCyan)
                                        }
                                        Text(
                                            text = if (convertedVal.isFinite()) "${String.format(Locale.US, "%.4g", convertedVal)} ${cat.units.getOrNull(toIdx)?.symbol ?: ""}" else "—",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = LabPalette.AccentEmerald,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    HorizontalDivider(color = LabPalette.BorderSubtle, modifier = Modifier.padding(vertical = 4.dp))
                                    Text("25 Chemical Quantities", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = LabPalette.AccentCyan)
                                }
                                items(LabQuantitiesCatalog.CHEMICAL_QUANTITIES_25, key = { it.id }) { q ->
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${q.index}. ${q.name} (${q.symbol})", fontSize = 10.5.sp, color = LabPalette.TextPrimary, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${q.unitSymbol} [${q.dimensions}]", fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, color = LabPalette.AccentEmerald)
                                    }
                                }
                                item {
                                    HorizontalDivider(color = LabPalette.BorderSubtle, modifier = Modifier.padding(vertical = 4.dp))
                                    Text("30 Physical SI Quantities", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = LabPalette.AccentCyan)
                                }
                                items(LabQuantitiesCatalog.PHYSICAL_QUANTITIES_30, key = { it.id }) { q ->
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${q.index}. ${q.name} (${q.symbol})", fontSize = 10.5.sp, color = LabPalette.TextPrimary, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${q.unitSymbol} [${q.dimensions}]", fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, color = LabPalette.AccentAmber)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Slim 52dp Notepad-style right rail
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = LabPalette.RailSurface,
            contentColor = LabPalette.TextPrimary,
            border = BorderStroke(1.dp, LabPalette.BorderSubtle),
            shadowElevation = 6.dp,
            modifier = Modifier
                .width(52.dp)
                .testTag("lab_right_rail")
        ) {
            Column(
                modifier = Modifier
                    .padding(vertical = 6.dp, horizontal = 3.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                LabRailIconButton(
                    icon = Icons.Default.Hardware,
                    label = "Phys",
                    selected = activeTab == PhysTrayTab.EQUIP,
                    accent = LabPalette.AccentCyan,
                    testTag = "lab_right_tab_equip",
                    onClick = {
                        onSelectTab(if (activeTab == PhysTrayTab.EQUIP) null else PhysTrayTab.EQUIP)
                    }
                )
                LabRailIconButton(
                    icon = Icons.Default.Functions,
                    label = "Form",
                    selected = activeTab == PhysTrayTab.FORMULAS,
                    accent = LabPalette.AccentEmerald,
                    testTag = "lab_right_tab_formulas",
                    onClick = {
                        onSelectTab(if (activeTab == PhysTrayTab.FORMULAS) null else PhysTrayTab.FORMULAS)
                    }
                )
                LabRailIconButton(
                    icon = Icons.Default.Straighten,
                    label = "SI",
                    selected = activeTab == PhysTrayTab.UNITS_SI,
                    accent = LabPalette.AccentAmber,
                    testTag = "lab_right_tab_units",
                    onClick = {
                        onSelectTab(if (activeTab == PhysTrayTab.UNITS_SI) null else PhysTrayTab.UNITS_SI)
                    }
                )
                HorizontalDivider(color = LabPalette.BorderSubtle.copy(alpha = 0.6f), modifier = Modifier.padding(horizontal = 6.dp))
                LabRailIconButton(
                    icon = Icons.Default.Calculate,
                    label = "Calc",
                    selected = calcVisible,
                    accent = LabPalette.AccentCyan,
                    testTag = "lab_toggle_calc_rail_button",
                    onClick = onToggleCalc
                )
            }
        }
    }

    if (showFormulaBuilder) {
        CustomFormulaBuilderDialog(
            onSave = {
                onSaveCustomFormula(it)
                onLoadIntoCalculator(it.expression, it.variables.associate { v -> v.symbol to v.defaultValue })
                showFormulaBuilder = false
            },
            onDismiss = { showFormulaBuilder = false }
        )
    }
}

// ==================== FLOATING DRAGGABLE & RESIZABLE SCIENTIFIC CALCULATOR MINI-WINDOW ====================

@Composable
fun ScientificCalculatorMiniWindow(
    visible: Boolean,
    expression: String,
    onExpressionChange: (String) -> Unit,
    variables: Map<String, Double>,
    onVariableChange: (String, Double) -> Unit,
    autoCalcEnabled: Boolean,
    onToggleAutoCalc: (Boolean) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!visible) return

    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var collapsed by remember { mutableStateOf(false) }
    var useDegrees by remember { mutableStateOf(true) }
    var wideMode by remember { mutableStateOf(false) }
    var lastEvaluatedDisplay by remember { mutableStateOf("0") }
    var lastError by remember { mutableStateOf<String?>(null) }

    fun evaluateNow() {
        val out = SafeMathExpressionEvaluator.evaluate(expression, variables, useDegrees)
        if (out.isSuccess) {
            lastError = null
            lastEvaluatedDisplay = String.format(Locale.US, "%.8g", out.value)
        } else {
            lastError = out.errorMessage
            lastEvaluatedDisplay = "ERR"
        }
    }

    LaunchedEffect(expression, variables.entries.toList(), autoCalcEnabled, useDegrees) {
        if (autoCalcEnabled && expression.isNotBlank()) {
            evaluateNow()
        }
    }

    val widthDp = if (wideMode) 338.dp else 268.dp

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = LabPalette.GlassElevated,
        contentColor = LabPalette.TextPrimary,
        shadowElevation = 12.dp,
        border = BorderStroke(1.2.dp, LabPalette.AccentCyan.copy(alpha = 0.6f)),
        modifier = modifier
            .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
            .width(widthDp)
            .testTag("lab_sci_calc_window")
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        detectDragGestures { change, drag ->
                            change.consume()
                            offsetX += drag.x
                            offsetY += drag.y
                        }
                    },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(Icons.Default.Calculate, contentDescription = null, tint = LabPalette.AccentCyan, modifier = Modifier.size(16.dp))
                    Text("Equation Calc", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = LabPalette.TextPrimary)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(
                        selected = autoCalcEnabled,
                        onClick = { onToggleAutoCalc(!autoCalcEnabled) },
                        colors = labChipColors(),
                        label = { Text(if (autoCalcEnabled) "Auto ON" else "Manual", fontSize = 9.5.sp) },
                        modifier = Modifier.height(26.dp).testTag("lab_sci_calc_autocalc_button")
                    )
                    IconButton(onClick = { wideMode = !wideMode }, modifier = Modifier.size(26.dp)) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = "Resize calculator", tint = LabPalette.TextSecondary, modifier = Modifier.size(14.dp))
                    }
                    IconButton(onClick = { collapsed = !collapsed }, modifier = Modifier.size(26.dp)) {
                        Icon(if (collapsed) Icons.Default.ExpandMore else Icons.Default.ExpandLess, contentDescription = "Collapse calculator", tint = LabPalette.TextSecondary, modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onClose, modifier = Modifier.size(26.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close calculator", tint = LabPalette.TextSecondary, modifier = Modifier.size(14.dp))
                    }
                }
            }

            OutlinedTextField(
                value = expression,
                onValueChange = onExpressionChange,
                placeholder = { Text("m*g*sin(30) or n*R*T/V", fontSize = 11.sp) },
                singleLine = true,
                colors = labTextFieldColors(),
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, color = LabPalette.TextPrimary),
                modifier = Modifier.fillMaxWidth().testTag("lab_sci_calc_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = lastError ?: "= $lastEvaluatedDisplay",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                    color = if (lastError != null) LabPalette.AccentCoral else LabPalette.AccentCyan
                )
                FilterChip(
                    selected = useDegrees,
                    onClick = { useDegrees = !useDegrees },
                    colors = labChipColors(),
                    label = { Text(if (useDegrees) "DEG" else "RAD", fontSize = 9.5.sp) },
                    modifier = Modifier.height(24.dp)
                )
            }

            val detectedVars = remember(expression) { SafeMathExpressionEvaluator.extractVariableNames(expression) }
            if (!collapsed && detectedVars.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    detectedVars.forEach { vName ->
                        val valStr = variables[vName]?.toString() ?: "1.0"
                        OutlinedTextField(
                            value = valStr,
                            onValueChange = { txt -> txt.toDoubleOrNull()?.let { onVariableChange(vName, it) } },
                            label = { Text(vName, fontSize = 9.sp) },
                            singleLine = true,
                            colors = labTextFieldColors(),
                            modifier = Modifier.width(72.dp)
                        )
                    }
                }
            }

            if (!collapsed) {
                val buttons = listOf(
                    listOf("sin(", "cos(", "tan(", "ln(", "log("),
                    listOf("sqrt(", "^", "(", ")", "pi"),
                    listOf("7", "8", "9", "/", "R"),
                    listOf("4", "5", "6", "*", "g"),
                    listOf("1", "2", "3", "-", "DEL"),
                    listOf("0", ".", "C", "+", "=")
                )
                buttons.forEach { rowBtns ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        rowBtns.forEach { key ->
                            Surface(
                                onClick = {
                                    when (key) {
                                        "C" -> {
                                            onExpressionChange("")
                                            lastEvaluatedDisplay = "0"
                                            lastError = null
                                        }
                                        "DEL" -> if (expression.isNotEmpty()) onExpressionChange(expression.dropLast(1))
                                        "=" -> evaluateNow()
                                        else -> onExpressionChange(expression + key)
                                    }
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = if (key == "=") LabPalette.AccentCyan else LabPalette.CardSurface,
                                contentColor = if (key == "=") Color(0xFF042033) else LabPalette.TextPrimary,
                                modifier = Modifier.weight(1f).height(28.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = key,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (key == "=") Color(0xFF042033) else LabPalette.TextPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==================== ELEMENT INSPECTOR & CUSTOM FORMULA BUILDER ====================

@Composable
private fun PeriodicElementInspectorDialog(
    element: PeriodicElement,
    onAddToVessel: (Double) -> Unit,
    onDismiss: () -> Unit
) {
    var massGramsStr by remember { mutableStateOf("2.0") }
    val shellOrbitCount = remember(element.period) { element.period.coerceIn(1, 7) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = LabPalette.GlassElevated,
            contentColor = LabPalette.TextPrimary,
            border = BorderStroke(1.dp, LabPalette.BorderSubtle)
        ) {
            Column(
                modifier = Modifier.padding(18.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("${element.atomicNumber} · ${element.name} (${element.symbol})", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = LabPalette.TextPrimary)
                        Text("${element.category.displayName} · Mass ${element.atomicMassU} u", fontSize = 11.sp, color = Color(element.category.badgeColorArgb), fontWeight = FontWeight.SemiBold)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = LabPalette.TextSecondary)
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Canvas(modifier = Modifier.size(86.dp)) {
                        val center = Offset(size.width * 0.5f, size.height * 0.5f)
                        drawCircle(color = Color(element.appearanceColorArgb), radius = 10f, center = center)
                        val maxR = size.minDimension * 0.44f
                        for (idx in 0 until shellOrbitCount) {
                            val r = maxR * ((idx + 1f) / shellOrbitCount)
                            drawCircle(color = Color(element.category.badgeColorArgb).copy(alpha = 0.55f), radius = r, center = center, style = Stroke(width = 1.5f))
                            val eCount = if (idx == shellOrbitCount - 1) element.valenceElectrons.coerceIn(1, 8) else 4
                            for (e in 0 until eCount) {
                                val ang = e * (2.0 * kotlin.math.PI / eCount)
                                drawCircle(
                                    color = LabPalette.AccentCyan,
                                    radius = 2.6f,
                                    center = Offset(center.x + (cos(ang) * r).toFloat(), center.y + (sin(ang) * r).toFloat())
                                )
                            }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Period ${element.period} · Valence e⁻: ${element.valenceElectrons}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = LabPalette.TextPrimary)
                        Text("Config: ${element.electronConfig}", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = LabPalette.AccentCyan)
                        Text("Oxidation: ${element.oxidationStates}", fontSize = 11.sp, color = LabPalette.TextPrimary)
                        Text("STP: ${element.standardState.label} · ${element.propertiesSummary}", fontSize = 10.5.sp, color = LabPalette.TextSecondary)
                        element.flameEmissionArgb?.let { flameCol ->
                            Text("Flame Test Emission Active", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(flameCol))
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = massGramsStr,
                        onValueChange = { massGramsStr = it },
                        label = { Text("Sample Mass (g)") },
                        singleLine = true,
                        colors = labTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { onAddToVessel((massGramsStr.toDoubleOrNull() ?: 2.0).coerceIn(0.05, 100.0)) },
                        colors = ButtonDefaults.buttonColors(containerColor = LabPalette.AccentCyan, contentColor = Color(0xFF042033)),
                        modifier = Modifier.testTag("drop_element_${element.symbol}_button")
                    ) {
                        Text("Drop in Vessel", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomFormulaBuilderDialog(
    onSave: (CustomFormulaSpec) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("Ideal Gas Pressure") }
    var targetSym by remember { mutableStateOf("P") }
    var targetUnit by remember { mutableStateOf("kPa") }
    var expr by remember { mutableStateOf("(n * R * T) / V") }
    val detected = remember(expr) { SafeMathExpressionEvaluator.extractVariableNames(expr) }
    val varDefaults = remember { mutableStateMapOf<String, Double>() }
    val preview = remember(expr, varDefaults.entries.toList()) {
        SafeMathExpressionEvaluator.evaluate(expr, detected.associateWith { varDefaults[it] ?: 1.0 })
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = LabPalette.GlassElevated,
            contentColor = LabPalette.TextPrimary,
            border = BorderStroke(1.dp, LabPalette.BorderSubtle)
        ) {
            Column(modifier = Modifier.padding(18.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Free-Hand Formula Builder", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = LabPalette.TextPrimary)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Formula Name") }, singleLine = true, colors = labTextFieldColors(), modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = targetSym, onValueChange = { targetSym = it }, label = { Text("Result Symbol") }, singleLine = true, colors = labTextFieldColors(), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = targetUnit, onValueChange = { targetUnit = it }, label = { Text("Unit") }, singleLine = true, colors = labTextFieldColors(), modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = expr, onValueChange = { expr = it }, label = { Text("RHS Equation (+ - * / ^ sin cos log ln sqrt)") }, singleLine = true, colors = labTextFieldColors(), modifier = Modifier.fillMaxWidth())

                Text(
                    text = if (preview.isSuccess) "Live Test Output: $targetSym = ${String.format(Locale.US, "%.4g", preview.value)} $targetUnit" else "Status: ${preview.errorMessage}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (preview.isSuccess) LabPalette.AccentCyan else LabPalette.AccentCoral
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Cancel", color = LabPalette.TextPrimary) }
                    Button(
                        onClick = {
                            onSave(
                                CustomFormulaSpec(
                                    id = "custom_${System.currentTimeMillis()}",
                                    name = name.ifBlank { "Custom Formula" },
                                    subject = FormulaSubject.PHYSICS,
                                    chapter = "User Defined",
                                    targetSymbol = targetSym.ifBlank { "Y" },
                                    targetUnit = targetUnit,
                                    expression = expr,
                                    variables = detected.map { FormulaVariable(it, it, "", varDefaults[it] ?: 1.0) }
                                )
                            )
                        },
                        enabled = expr.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = LabPalette.AccentCyan, contentColor = Color(0xFF042033)),
                        modifier = Modifier.weight(1.2f)
                    ) { Text("Save & Solve", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}
