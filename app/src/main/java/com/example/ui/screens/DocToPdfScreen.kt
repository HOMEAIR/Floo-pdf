package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.converter.DocumentConverters
import com.example.converter.PdfPageSizeOption
import com.example.viewmodel.FolioViewModel

@Composable
fun DocToPdfScreen(
    viewModel: FolioViewModel,
    title: String,
    bodyText: String,
    onRequestImportDocFile: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    var author by remember { mutableStateOf("Folio Editorial") }
    var fontStyle by remember { mutableStateOf(DocumentConverters.DocFontStyle.BANGLA_SANS) }
    var fontSize by remember { mutableFloatStateOf(12f) }
    var pageSize by remember { mutableStateOf(PdfPageSizeOption.A4) }
    var includePageNumbers by remember { mutableStateOf(true) }

    val wordCount = remember(bodyText) {
        bodyText.trim().split(Regex("\\s+")).count { it.isNotBlank() }
    }
    val hasBangla = remember(title, bodyText) {
        (title + bodyText).any { it in '\u0980'..'\u09FF' }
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
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("doc_pdf_back")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Document to PDF",
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (hasBangla) "বাংলা & English Vector PDF • $wordCount words" else "DOCX / TXT / Bangla • $wordCount words",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Button(
                        onClick = {
                            viewModel.convertDocumentTextToPdf(
                                title = title,
                                author = author,
                                body = bodyText,
                                fontStyle = fontStyle,
                                fontSizePt = fontSize,
                                pageSize = pageSize,
                                includePageNumbers = includePageNumbers
                            )
                        },
                        enabled = bodyText.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("convert_doc_to_pdf_button")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Convert", maxLines = 1, softWrap = false)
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
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Import + Quick Bangla Sample Action Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onRequestImportDocFile,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).testTag("import_doc_file_button")
                ) {
                    Icon(Icons.Default.FileOpen, contentDescription = null, tint = Color(0xFFD97706), modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Import DOCX/TXT", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }

                OutlinedButton(
                    onClick = {
                        viewModel.updateDocToPdfTitle("বাংলা নোটস ও প্রবন্ধ")
                        viewModel.updateDocToPdfBody(
                            "# অধ্যায় ১: তথ্য ও যোগাযোগ প্রযুক্তি\n\n" +
                                "## মূল ধারণা\n" +
                                "আধুনিক বিশ্বে তথ্য ও যোগাযোগ প্রযুক্তি আমাদের শিক্ষা, গবেষণা এবং দৈনন্দিন জীবনকে সহজ ও গতিশীল করেছে।\n\n" +
                                "• দ্রুত ও নির্ভুল তথ্য আদান-প্রদান\n" +
                                "• ডিজিটাল ডকুমেন্ট ও ই-বুক সংরক্ষণ\n" +
                                "• বাংলা ও ইংরেজি ইউনিকোড ফন্টের নিখুঁত মুদ্রণ\n\n" +
                                "---\n" +
                                "Folio PDF-এ বাংলা ও ইংরেজি উভয় ভাষাতেই ক্রিস্প ভেক্টর PDF তৈরি করা যায়।"
                        )
                        fontStyle = DocumentConverters.DocFontStyle.BANGLA_SERIF
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("insert_bangla_template_button")
                ) {
                    Icon(Icons.Default.Translate, contentDescription = null, tint = Color(0xFF059669), modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("বাংলা নমুনা", maxLines = 1, softWrap = false)
                }
            }

            // Document Details Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { viewModel.updateDocToPdfTitle(it) },
                        label = { Text("Document Title (Bangla / English)", maxLines = 1, softWrap = false) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("doc_title_input")
                    )

                    OutlinedTextField(
                        value = author,
                        onValueChange = { author = it },
                        label = { Text("Author / Subtitle", maxLines = 1, softWrap = false) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Quick Formatting Insert Toolbar
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val snippets = listOf(
                            "# Heading" to "\n# শিরোনাম / Heading\n",
                            "## Subhead" to "\n## উপশিরোনাম\n",
                            "• Bullet" to "\n• ",
                            "— Divider" to "\n---\n",
                            "। Dari" to "।"
                        )
                        items(snippets) { (label, insertText) ->
                            Surface(
                                onClick = { viewModel.updateDocToPdfBody(bodyText + insertText) },
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = bodyText,
                        onValueChange = { viewModel.updateDocToPdfBody(it) },
                        label = { Text("Manuscript Content (Supports Full বাংলা & English)", maxLines = 1, softWrap = false) },
                        minLines = 8,
                        maxLines = 18,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("doc_body_input")
                    )
                }
            }

            HorizontalDivider()

            // Typography & Page Layout Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Typography & Page Styling",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )

                    Text("Font Family", style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(DocumentConverters.DocFontStyle.entries) { style ->
                            FilterChip(
                                selected = fontStyle == style,
                                onClick = { fontStyle = style },
                                label = { Text(style.displayName, maxLines = 1, softWrap = false) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Font ${fontSize.toInt()}pt",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.width(86.dp)
                        )
                        Slider(
                            value = fontSize,
                            onValueChange = { fontSize = it },
                            valueRange = 9f..22f,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text("Page Size", style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf(PdfPageSizeOption.A4, PdfPageSizeOption.LETTER, PdfPageSizeOption.LEGAL)) { opt ->
                            FilterChip(
                                selected = pageSize == opt,
                                onClick = { pageSize = opt },
                                label = { Text(opt.displayName, maxLines = 1, softWrap = false) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Footer Page Numbers", style = MaterialTheme.typography.titleSmall, maxLines = 1, softWrap = false)
                        Switch(checked = includePageNumbers, onCheckedChange = { includePageNumbers = it })
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Spacer(modifier = Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
        }
    }
}
