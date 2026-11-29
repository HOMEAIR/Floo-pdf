package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.converter.PdfPageSizeOption
import com.example.core.database.NotebookPaperStyle
import com.example.viewmodel.FolioViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateNotebookScreen(
    viewModel: FolioViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    var title by remember { mutableStateOf("Architectural Field Journal") }
    var folderName by remember { mutableStateOf("Notebooks") }
    var selectedPaperStyle by remember { mutableStateOf(NotebookPaperStyle.DOTTED_MATRIX) }
    var selectedPageSize by remember { mutableStateOf(PdfPageSizeOption.A4) }
    var isLandscape by remember { mutableStateOf(false) }
    var initialPageCount by remember { mutableIntStateOf(6) }
    var selectedCoverHex by remember { mutableLongStateOf(0xFFEA580C) }

    val coverColors = remember {
        listOf(
            0xFFEA580C, // Burnt Orange
            0xFF27221D, // Espresso Leather
            0xFF1E3A8A, // Oxford Navy
            0xFF065F46, // Forest Pine
            0xFF7C2D12, // Terracotta Clay
            0xFF4C1D95  // Aubergine
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = Color.Transparent,
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("notebook_back_button")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                        Text(
                            text = "New Notebook",
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            softWrap = false,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        onClick = {
                            viewModel.createNewDigitalNotebook(
                                title = title,
                                folderName = folderName,
                                paperStyle = selectedPaperStyle,
                                pageSizeOption = selectedPageSize,
                                isLandscape = isLandscape,
                                initialPageCount = initialPageCount,
                                coverColorHex = selectedCoverHex
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("create_notebook_submit_button")
                    ) {
                        Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Create", maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Live Tactile Paper Template Preview
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(if (isLandscape) 250.dp else 185.dp)
                        .aspectRatio(if (isLandscape) 1.414f else 0.707f)
                        .shadow(10.dp, RoundedCornerShape(12.dp))
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(selectedPaperStyle.bgColorHex))
                        .border(1.5.dp, Color(selectedCoverHex), RoundedCornerShape(12.dp))
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height

                        // Left binding spine
                        drawRect(
                            color = Color(selectedCoverHex),
                            topLeft = Offset.Zero,
                            size = androidx.compose.ui.geometry.Size(14.dp.toPx(), h)
                        )

                        when (selectedPaperStyle) {
                            NotebookPaperStyle.LINED_RULED -> {
                                val step = 18.dp.toPx()
                                var y = 28.dp.toPx()
                                while (y < h - 20.dp.toPx()) {
                                    drawLine(
                                        color = Color(0xFFD6CFC2),
                                        start = Offset(22.dp.toPx(), y),
                                        end = Offset(w - 14.dp.toPx(), y),
                                        strokeWidth = 1.2f
                                    )
                                    y += step
                                }
                                drawLine(
                                    color = Color(0xFFEA580C).copy(alpha = 0.55f),
                                    start = Offset(38.dp.toPx(), 16.dp.toPx()),
                                    end = Offset(38.dp.toPx(), h - 16.dp.toPx()),
                                    strokeWidth = 1.5f
                                )
                            }
                            NotebookPaperStyle.GRID_GRAPH -> {
                                val step = 16.dp.toPx()
                                var x = 24.dp.toPx()
                                while (x < w - 12.dp.toPx()) {
                                    drawLine(
                                        color = Color(0xFFE2E8F0),
                                        start = Offset(x, 16.dp.toPx()),
                                        end = Offset(x, h - 16.dp.toPx()),
                                        strokeWidth = 1.1f
                                    )
                                    x += step
                                }
                                var y = 16.dp.toPx()
                                while (y < h - 16.dp.toPx()) {
                                    drawLine(
                                        color = Color(0xFFE2E8F0),
                                        start = Offset(24.dp.toPx(), y),
                                        end = Offset(w - 12.dp.toPx(), y),
                                        strokeWidth = 1.1f
                                    )
                                    y += step
                                }
                            }
                            NotebookPaperStyle.DOTTED_MATRIX -> {
                                val step = 16.dp.toPx()
                                var x = 26.dp.toPx()
                                while (x < w - 14.dp.toPx()) {
                                    var y = 20.dp.toPx()
                                    while (y < h - 18.dp.toPx()) {
                                        drawCircle(
                                            color = Color(0xFFC2B5A3),
                                            radius = 1.8f,
                                            center = Offset(x, y)
                                        )
                                        y += step
                                    }
                                    x += step
                                }
                            }
                            else -> {}
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(selectedCoverHex),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = "${selectedPaperStyle.displayName} • ${initialPageCount}P",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Notebook Title & Folder
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Notebook Title") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1.3f).testTag("notebook_title_input")
                )
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    label = { Text("Folder") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(0.9f)
                )
            }

            // Paper Template Picker
            Text("Paper Template", style = MaterialTheme.typography.titleMedium)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(NotebookPaperStyle.entries) { style ->
                    val selected = selectedPaperStyle == style
                    FilterChip(
                        selected = selected,
                        onClick = { selectedPaperStyle = style },
                        label = { Text(style.displayName) },
                        leadingIcon = if (selected) {
                            { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        modifier = Modifier.testTag("paper_style_${style.name.lowercase()}")
                    )
                }
            }

            // Paper Size & Orientation
            Text("Paper Dimensions & Orientation", style = MaterialTheme.typography.titleMedium)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val sizes = listOf(PdfPageSizeOption.A4, PdfPageSizeOption.LETTER, PdfPageSizeOption.LEGAL)
                items(sizes) { sz ->
                    FilterChip(
                        selected = selectedPageSize == sz,
                        onClick = { selectedPageSize = sz },
                        label = { Text(sz.displayName) }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(
                    selected = !isLandscape,
                    onClick = { isLandscape = false },
                    label = { Text("Portrait Binding") }
                )
                FilterChip(
                    selected = isLandscape,
                    onClick = { isLandscape = true },
                    label = { Text("Landscape Spread") }
                )
            }

            // Initial Page Count & Spine Color
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Initial Pages", style = MaterialTheme.typography.titleMedium)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconButton(
                        onClick = { initialPageCount = (initialPageCount - 1).coerceAtLeast(1) }
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "Fewer pages")
                    }
                    Text(
                        text = "$initialPageCount pages",
                        style = MaterialTheme.typography.titleMedium
                    )
                    IconButton(
                        onClick = { initialPageCount = (initialPageCount + 2).coerceAtMost(60) }
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "More pages")
                    }
                }
            }

            Text("Spine & Cover Color", style = MaterialTheme.typography.titleMedium)
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                coverColors.forEach { hex ->
                    val isSelected = selectedCoverHex == hex
                    Box(
                        modifier = Modifier
                            .size(if (isSelected) 38.dp else 32.dp)
                            .clip(CircleShape)
                            .background(Color(hex))
                            .border(
                                width = if (isSelected) 3.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.outline,
                                shape = CircleShape
                            )
                            .clickable { selectedCoverHex = hex }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Spacer(modifier = Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
        }
    }
}
