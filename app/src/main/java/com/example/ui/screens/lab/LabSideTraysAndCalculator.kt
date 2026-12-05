package com.example.ui.screens.lab

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Functions
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.lab.models.LabFormulaSpec
import com.example.lab.models.LabQuantitiesCatalog
import com.example.lab.models.LabUnitConverter
import com.example.lab.models.PeriodicElement
import com.example.lab.models.PeriodicTableCatalog
import com.example.lab.models.SafeMathExpressionEvaluator
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// ==================== LEFT TRAY: 118 ELEMENTS + 50 CHEM EQUIP + REACTION AUTO-CALC ====================

@Composable
fun LabLeftSideTray(
    visible: Boolean,
    hasSelectedVessel: Boolean,
    lastAutoReaction: AutoReactionCalculationResult?,
    onSpawnEquipment: (LabEquipmentSpec) -> Unit,
    onAddElementToBench: (PeriodicElement, Double) -> Unit,
    onAddReagentToBench: (String) -> Unit,
    onAutoCalculateReaction: (List<ReactionInputEntry>) -> Unit,
    onOpenPeriodicTableDialog: () -> Unit,
    onCloseTray: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(visible = visible, modifier = modifier) {
        var tabIndex by remember { mutableIntStateOf(0) } // 0=Elements, 1=Chem50+Reagents, 2=ReactionCalc
        var searchQuery by remember { mutableStateOf("") }
        var inspectedElement by remember { mutableStateOf<PeriodicElement?>(null) }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            tonalElevation = 6.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .width(282.dp)
                .fillMaxHeight()
                .testTag("lab_left_tray")
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Science, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text("Chemistry Tray", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = onCloseTray, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Collapse left tray", modifier = Modifier.size(16.dp))
                    }
                }

                // Sub-tabs
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("118 Elem", "50 Equip", "Auto-Rxn").forEachIndexed { idx, label ->
                        FilterChip(
                            selected = tabIndex == idx,
                            onClick = { tabIndex = idx },
                            label = { Text(label, fontSize = 11.sp, maxLines = 1, softWrap = false) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (tabIndex < 2) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(if (tabIndex == 0) "Search H, Fe, Au, 29..." else "Search beaker, HCl...", fontSize = 12.sp) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                when (tabIndex) {
                    0 -> {
                        // All 118 Periodic Elements Grid + Full Periodic Grid Dialog button
                        OutlinedButton(
                            onClick = onOpenPeriodicTableDialog,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.fillMaxWidth().testTag("open_full_periodic_table_button")
                        ) {
                            Text("Open Full 18-Col Periodic Table", fontSize = 11.sp, maxLines = 1)
                        }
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
                                    color = tileColor.copy(alpha = 0.20f),
                                    border = BorderStroke(1.dp, tileColor.copy(alpha = 0.72f)),
                                    modifier = Modifier.testTag("pt_tile_${el.symbol}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text("${el.atomicNumber}", fontSize = 9.sp, color = tileColor, fontWeight = FontWeight.SemiBold)
                                        Text(el.symbol, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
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

                    1 -> {
                        val q = searchQuery.trim().lowercase(Locale.US)
                        val chemList = remember(q) {
                            LabEquipmentCatalog.CHEMISTRY_EQUIPMENTS.filter {
                                q.isEmpty() || it.name.lowercase(Locale.US).contains(q) || it.category.lowercase(Locale.US).contains(q)
                            }
                        }
                        val reagentList = remember(q) {
                            LabReagentStock.REAGENTS.filter {
                                q.isEmpty() || it.name.lowercase(Locale.US).contains(q) || it.formula.lowercase(Locale.US).contains(q)
                            }
                        }
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (reagentList.isNotEmpty()) {
                                item {
                                    Text("Stock Reagents (Pour Into Vessel)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                }
                                items(reagentList, key = { it.formula }) { r ->
                                    Surface(
                                        onClick = { onAddReagentToBench(r.formula) },
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                        border = BorderStroke(0.8.dp, Color(r.colorHex).copy(alpha = 0.85f))
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(Color(r.colorHex)).border(1.dp, Color.White.copy(alpha = 0.6f), CircleShape))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(r.name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text("${r.formula} · M=${String.format(Locale.US, "%.2f", r.molarMass)}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            Text(if (hasSelectedVessel) "+Add" else "Pour", fontSize = 10.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                            item {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("50 Chemistry Equipments (${chemList.size})", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                            items(chemList, key = { it.id }) { equip ->
                                Surface(
                                    onClick = { onSpawnEquipment(equip) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    modifier = Modifier.testTag("spawn_${equip.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color(equip.accentColorHex).copy(alpha = 0.24f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("${equip.catalogNumber}", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(equip.accentColorHex))
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(equip.name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${equip.category} · ${equip.material.label}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        Icon(Icons.Default.Add, contentDescription = "Place ${equip.name}", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        // Left-to-Right Reaction Stoichiometry Auto-Calculation Panel
                        var r1Formula by remember { mutableStateOf("Zn") }
                        var r1Amount by remember { mutableStateOf("6.54") }
                        var r2Formula by remember { mutableStateOf("HCl") }
                        var r2Amount by remember { mutableStateOf("10.0") }

                        Column(
                            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Left-Side Reactants (Mass g)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(value = r1Formula, onValueChange = { r1Formula = it }, label = { Text("Reactant 1", fontSize = 10.sp) }, singleLine = true, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = r1Amount, onValueChange = { r1Amount = it }, label = { Text("Grams (g)", fontSize = 10.sp) }, singleLine = true, modifier = Modifier.weight(0.9f))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(value = r2Formula, onValueChange = { r2Formula = it }, label = { Text("Reactant 2", fontSize = 10.sp) }, singleLine = true, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = r2Amount, onValueChange = { r2Amount = it }, label = { Text("Grams (g)", fontSize = 10.sp) }, singleLine = true, modifier = Modifier.weight(0.9f))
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
                                modifier = Modifier.fillMaxWidth().testTag("lab_auto_calculate_reaction_button")
                            ) {
                                Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("AUTO CALCULATE", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }

                            lastAutoReaction?.let { res ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                                ) {
                                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(res.balancedEquation, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                        Text("Limiting: ${res.limitingReagent}" + (res.excessReagent?.let { " | Excess rem: ${String.format(Locale.US, "%.2f", res.remainingExcessGrams)}g $it" } ?: ""), fontSize = 11.sp)
                                        res.products.forEach { p ->
                                            Text("-> ${p.formula}: ${String.format(Locale.US, "%.2f", p.massGrams)} g (${String.format(Locale.US, "%.3f", p.moles)} mol)", fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                        }
                                        Text(String.format(Locale.US, "ΔH = %.1f kJ · Gas = %.2f L · pH %.1f", res.deltaHKJ, res.gasVolumeLitersStp, res.estimatedPh), fontSize = 10.sp)
                                        Text(res.classification.label, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.tertiary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Periodic Element Inspector Modal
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
}

// ==================== RIGHT TRAY: 50 PHYS EQUIP + FORMULAS + CUSTOM BUILDER + 25/30 UNITS ====================

@Composable
fun LabRightSideTray(
    visible: Boolean,
    customFormulas: List<CustomFormulaSpec>,
    onSpawnEquipment: (LabEquipmentSpec) -> Unit,
    onSaveCustomFormula: (CustomFormulaSpec) -> Unit,
    onLoadIntoCalculator: (String, Map<String, Double>) -> Unit,
    onCloseTray: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(visible = visible, modifier = modifier) {
        var tabIndex by remember { mutableIntStateOf(0) } // 0=Phys50, 1=Formulas+Builder, 2=Quantities&Units
        var searchQuery by remember { mutableStateOf("") }
        var showFormulaBuilder by remember { mutableStateOf(false) }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            tonalElevation = 6.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .width(282.dp)
                .fillMaxHeight()
                .testTag("lab_right_tray")
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Functions, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text("Physics & Formulas", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = onCloseTray, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Collapse right tray", modifier = Modifier.size(16.dp))
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("50 Phys", "Formulas", "Units/SI").forEachIndexed { idx, label ->
                        FilterChip(
                            selected = tabIndex == idx,
                            onClick = { tabIndex = idx },
                            label = { Text(label, fontSize = 11.sp, maxLines = 1, softWrap = false) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (tabIndex < 2) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(if (tabIndex == 0) "Search lens, ammeter..." else "Search Ohm, PV=nRT, pH...", fontSize = 12.sp) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                when (tabIndex) {
                    0 -> {
                        val q = searchQuery.trim().lowercase(Locale.US)
                        val physList = remember(q) {
                            LabEquipmentCatalog.PHYSICS_EQUIPMENTS.filter {
                                q.isEmpty() || it.name.lowercase(Locale.US).contains(q) || it.category.lowercase(Locale.US).contains(q)
                            }
                        }
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            item {
                                Text("50 Physics Equipments (${physList.size})", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                            items(physList, key = { it.id }) { equip ->
                                Surface(
                                    onClick = { onSpawnEquipment(equip) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    modifier = Modifier.testTag("spawn_${equip.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color(equip.accentColorHex).copy(alpha = 0.24f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("${equip.catalogNumber}", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(equip.accentColorHex))
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(equip.name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${equip.category}${equip.measurementUnit?.let { " · $it" } ?: ""}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        Icon(Icons.Default.Add, contentDescription = "Place ${equip.name}", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        Button(
                            onClick = { showFormulaBuilder = true },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.fillMaxWidth().testTag("lab_formula_builder_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Free-Hand Formula Builder", fontSize = 12.sp, maxLines = 1)
                        }

                        val formulas = remember(searchQuery) { LabFormulaCatalog.search(searchQuery) }
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (customFormulas.isNotEmpty()) {
                                item { Text("My Custom Formulas", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.tertiary) }
                                items(customFormulas, key = { it.id }) { cf ->
                                    Surface(
                                        onClick = {
                                            onLoadIntoCalculator(cf.expression, cf.variables.associate { it.symbol to it.defaultValue })
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
                                    ) {
                                        Column(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
                                            Text(cf.name, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            Text("${cf.targetSymbol} = ${cf.expression} (${cf.targetUnit})", fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                                        }
                                    }
                                }
                            }
                            items(formulas, key = { it.id }) { f ->
                                Surface(
                                    onClick = {
                                        onLoadIntoCalculator(f.expression, f.variables.associate { it.symbol to it.defaultValue })
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("${f.title} (${f.chapter})", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(f.equationDisplay, fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary)
                                        Text("${f.applicabilityNote} · Tap to load & solve", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        // Unit Converter + 25 Chem + 30 Phys SI Quantities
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
                                Text("Unit Converter", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    items(LabUnitConverter.CATEGORIES.indices.toList()) { idx ->
                                        FilterChip(
                                            selected = catIndex == idx,
                                            onClick = {
                                                catIndex = idx
                                                fromIdx = 0
                                                toIdx = minOf(1, LabUnitConverter.CATEGORIES[idx].units.lastIndex)
                                            },
                                            label = { Text(LabUnitConverter.CATEGORIES[idx].name, fontSize = 10.sp, maxLines = 1) }
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(value = inputStr, onValueChange = { inputStr = it }, label = { Text(cat.units.getOrNull(fromIdx)?.symbol ?: "", fontSize = 10.sp) }, singleLine = true, modifier = Modifier.weight(1f))
                                    IconButton(onClick = {
                                        val tmp = fromIdx; fromIdx = toIdx; toIdx = tmp
                                    }, modifier = Modifier.size(32.dp)) {
                                        Icon(Icons.Default.SwapHoriz, contentDescription = "Swap units")
                                    }
                                    Text(
                                        text = if (convertedVal.isFinite()) "${String.format(Locale.US, "%.4g", convertedVal)} ${cat.units.getOrNull(toIdx)?.symbol ?: ""}" else "—",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                Text("25 Chemical Quantities & Units", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                            items(LabQuantitiesCatalog.CHEMICAL_QUANTITIES_25, key = { it.id }) { q ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${q.index}. ${q.name} (${q.symbol})", fontSize = 11.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${q.unitSymbol} [${q.dimensions}]", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.secondary)
                                }
                            }
                            item {
                                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                Text("30 Physical Quantities & SI Units", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                            items(LabQuantitiesCatalog.PHYSICAL_QUANTITIES_30, key = { it.id }) { q ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${q.index}. ${q.name} (${q.symbol})", fontSize = 11.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${q.unitSymbol} [${q.dimensions}]", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.secondary)
                                }
                            }
                        }
                    }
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
    val history = remember { mutableStateListOf<String>() }

    fun evaluateNow(recordHistory: Boolean = false) {
        val out = SafeMathExpressionEvaluator.evaluate(expression, variables, useDegrees)
        if (out.isSuccess) {
            lastError = null
            lastEvaluatedDisplay = String.format(Locale.US, "%.8g", out.value)
            if (recordHistory && expression.isNotBlank()) {
                history.add(0, "$expression = $lastEvaluatedDisplay")
                if (history.size > 8) history.removeAt(history.lastIndex)
            }
        } else {
            lastError = out.errorMessage
            lastEvaluatedDisplay = "ERR"
        }
    }

    LaunchedEffect(expression, variables.entries.toList(), autoCalcEnabled, useDegrees) {
        if (autoCalcEnabled && expression.isNotBlank()) {
            evaluateNow(recordHistory = false)
        }
    }

    val widthDp = if (wideMode) 356.dp else 284.dp

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        shadowElevation = 10.dp,
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = modifier
            .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
            .width(widthDp)
            .testTag("lab_sci_calc_window")
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // Draggable Window Header Bar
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
                    Icon(Icons.Default.Calculate, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    Text("Scientific Equation Calc", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(
                        selected = autoCalcEnabled,
                        onClick = { onToggleAutoCalc(!autoCalcEnabled) },
                        label = { Text(if (autoCalcEnabled) "Auto ON" else "Manual", fontSize = 10.sp) },
                        modifier = Modifier.height(26.dp).testTag("lab_sci_calc_autocalc_button")
                    )
                    IconButton(onClick = { wideMode = !wideMode }, modifier = Modifier.size(26.dp)) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = "Resize calculator", modifier = Modifier.size(14.dp))
                    }
                    IconButton(onClick = { collapsed = !collapsed }, modifier = Modifier.size(26.dp)) {
                        Icon(if (collapsed) Icons.Default.ExpandMore else Icons.Default.ExpandLess, contentDescription = "Collapse calculator", modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onClose, modifier = Modifier.size(26.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close calculator", modifier = Modifier.size(14.dp))
                    }
                }
            }

            // Live Input & Readout Display
            OutlinedTextField(
                value = expression,
                onValueChange = onExpressionChange,
                placeholder = { Text("e.g. m*g*sin(30) or n*R*T/V", fontSize = 11.sp) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                modifier = Modifier.fillMaxWidth().testTag("lab_sci_calc_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = lastError ?: "= $lastEvaluatedDisplay",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                    color = if (lastError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
                FilterChip(
                    selected = useDegrees,
                    onClick = { useDegrees = !useDegrees },
                    label = { Text(if (useDegrees) "DEG" else "RAD", fontSize = 10.sp) },
                    modifier = Modifier.height(24.dp)
                )
            }

            // Variable Input Row if formula contains custom variables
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
                            modifier = Modifier.width(74.dp)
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
                                        "=" -> evaluateNow(recordHistory = true)
                                        else -> onExpressionChange(expression + key)
                                    }
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = if (key == "=") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                                modifier = Modifier.weight(1f).height(30.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = key,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (key == "=") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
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

// ==================== FULL PERIODIC ELEMENT INSPECTOR & CUSTOM FORMULA BUILDER ====================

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
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp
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
                        Text("${element.atomicNumber} · ${element.name} (${element.symbol})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("${element.category.displayName} · Mass ${element.atomicMassU} u", style = MaterialTheme.typography.labelMedium, color = Color(element.category.badgeColorArgb))
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                // Visual Bohr Shell Rings + True Physical Swatch
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Canvas(modifier = Modifier.size(88.dp)) {
                        val center = Offset(size.width * 0.5f, size.height * 0.5f)
                        drawCircle(color = Color(element.appearanceColorArgb), radius = 10f, center = center)
                        val maxR = size.minDimension * 0.44f
                        for (idx in 0 until shellOrbitCount) {
                            val r = maxR * ((idx + 1f) / shellOrbitCount)
                            drawCircle(color = Color(element.category.badgeColorArgb).copy(alpha = 0.5f), radius = r, center = center, style = Stroke(width = 1.4f))
                            val eCount = if (idx == shellOrbitCount - 1) element.valenceElectrons.coerceIn(1, 8) else 4
                            for (e in 0 until eCount) {
                                val ang = e * (2.0 * kotlin.math.PI / eCount)
                                drawCircle(
                                    color = Color(0xFF38BDF8),
                                    radius = 2.6f,
                                    center = Offset(center.x + (cos(ang) * r).toFloat(), center.y + (sin(ang) * r).toFloat())
                                )
                            }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Period ${element.period} · Valence e⁻: ${element.valenceElectrons}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Text("Config: ${element.electronConfig}", fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        Text("Oxidation: ${element.oxidationStates}", fontSize = 11.sp)
                        Text("State (STP): ${element.standardState.label} · ${element.propertiesSummary}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        val flameCol = element.flameEmissionArgb
                        if (flameCol != null) {
                            Text("Flame Test Emission: Active!", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(flameCol))
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = massGramsStr,
                        onValueChange = { massGramsStr = it },
                        label = { Text("Sample Mass (g)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { onAddToVessel((massGramsStr.toDoubleOrNull() ?: 2.0).coerceIn(0.05, 100.0)) },
                        modifier = Modifier.testTag("drop_element_${element.symbol}_button")
                    ) {
                        Text("Drop in Vessel")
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
        Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 8.dp) {
            Column(modifier = Modifier.padding(18.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Free-Hand Formula Builder", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Formula Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = targetSym, onValueChange = { targetSym = it }, label = { Text("Result Symbol") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = targetUnit, onValueChange = { targetUnit = it }, label = { Text("Unit") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = expr, onValueChange = { expr = it }, label = { Text("RHS Equation (+ - * / ^ sin cos log ln sqrt)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                Text(
                    text = if (preview.isSuccess) "Live Test Output: $targetSym = ${String.format(Locale.US, "%.4g", preview.value)} $targetUnit" else "Status: ${preview.errorMessage}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (preview.isSuccess) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Cancel") }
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
                        modifier = Modifier.weight(1.2f)
                    ) { Text("Save & Solve") }
                }
            }
        }
    }
}
