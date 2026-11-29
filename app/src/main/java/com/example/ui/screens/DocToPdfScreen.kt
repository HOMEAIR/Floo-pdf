package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.converter.DocumentConverters
import com.example.converter.PdfPageSizeOption
import com.example.viewmodel.FolioViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocToPdfScreen(
    viewModel: FolioViewModel,
    title: String,
    bodyText: String,
    onRequestImportDocFile: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    var author by remember { mutableStateOf("Folio Editorial Studio") }
    var selectedFont by remember { mutableStateOf(DocumentConverters.DocFontStyle.SERIF) }
    var fontSizePt by remember { mutableFloatStateOf(12f) }
    var selectedPageSize by remember { mutableStateOf(PdfPageSizeOption.A4) }
    var includePageNumbers by remember { mutableStateOf(true) }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("doc_to_pdf_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Text(
                        text = "Document to PDF",
                        style = MaterialTheme.typography.headlineSmall
                    )
                }

                Button(
                    onClick = {
                        viewModel.convertDocumentTextToPdf(
                            title = title,
                            author = author,
                            body = bodyText,
                            fontStyle = selectedFont,
                            fontSizePt = fontSizePt,
                            pageSize = selectedPageSize,
                            includePageNumbers = includePageNumbers
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("convert_doc_to_pdf_button")
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Convert to PDF")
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Import External DOC / DOCX / TXT / RTF Button
            OutlinedButton(
                onClick = onRequestImportDocFile,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("import_doc_file_button")
            ) {
                Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Import DOC, DOCX, RTF, or TXT File")
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { viewModel.updateDocToPdfTitle(it) },
                    label = { Text("Document Title") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1.2f).testTag("doc_title_input")
                )
                OutlinedTextField(
                    value = author,
                    onValueChange = { author = it },
                    label = { Text("Author") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(0.9f)
                )
            }

            // Document Content Editor (supports # Headings and Paragraphs)
            OutlinedTextField(
                value = bodyText,
                onValueChange = { viewModel.updateDocToPdfBody(it) },
                label = { Text("Document Content (Use '#' for chapter headings)") },
                shape = RoundedCornerShape(14.dp),
                minLines = 10,
                maxLines = 16,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("doc_body_input")
            )

            // Typography & Layout Configuration
            Text("Typography & Font Family", style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(DocumentConverters.DocFontStyle.entries) { font ->
                    FilterChip(
                        selected = selectedFont == font,
                        onClick = { selectedFont = font },
                        label = { Text(font.displayName) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Font Size (${fontSizePt.toInt()} pt)", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = fontSizePt,
                    onValueChange = { fontSizePt = it },
                    valueRange = 9f..18f,
                    modifier = Modifier.weight(1f)
                )
            }

            Text("Target Page Dimensions", style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val sizes = listOf(PdfPageSizeOption.A4, PdfPageSizeOption.LETTER, PdfPageSizeOption.LEGAL)
                items(sizes) { sz ->
                    FilterChip(
                        selected = selectedPageSize == sz,
                        onClick = { selectedPageSize = sz },
                        label = { Text(sz.displayName) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Include Running Footer Page Numbers", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = includePageNumbers,
                    onCheckedChange = { includePageNumbers = it }
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
