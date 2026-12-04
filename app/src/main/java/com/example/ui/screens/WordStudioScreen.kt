package com.example.ui.screens

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.FindReplace
import androidx.compose.material.icons.filled.InsertPageBreak
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.rememberSilkyFlingBehavior
import com.example.viewmodel.FolioViewModel
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.text.font.FontFamily
import com.example.word.WordDocumentData
import com.example.word.WordFontOption
import com.example.word.WordListType
import com.example.word.WordPaperTheme
import com.example.word.WordParagraph
import com.example.word.WordParagraphStyle
import com.example.word.WordSpanTransform
import com.example.word.WordTableCell
import com.example.word.WordTextAlign
import com.example.word.WordTextSpan
import com.example.word.isWordDarkColorArgb
import com.example.word.nextWordParagraphId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun WordStudioScreen(
    viewModel: FolioViewModel,
    onRequestSaveDocx: (String) -> Unit,
    onRequestImportWordDoc: () -> Unit,
    onRequestPickWordPhoto: (Int?) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val docData by viewModel.activeWordDoc.collectAsStateWithLifecycle()
    val hasUnsavedEdits by viewModel.hasUnsavedWordEdits.collectAsStateWithLifecycle()
    val canUndo by viewModel.wordCanUndo.collectAsStateWithLifecycle()
    val canRedo by viewModel.wordCanRedo.collectAsStateWithLifecycle()
    val activeClipboard by viewModel.activeClipboardItem.collectAsStateWithLifecycle()

    val stats = remember(docData) { docData.computeStats() }

    var activeParagraphId by remember(docData.paragraphs.firstOrNull()?.id) {
        mutableStateOf(
            docData.paragraphs.firstOrNull { it.isRichTextParagraph }?.id
                ?: docData.paragraphs.firstOrNull()?.id
                ?: -1L
        )
    }
    val activeParagraphIndex = remember(docData.paragraphs, activeParagraphId) {
        docData.paragraphs.indexOfFirst { it.id == activeParagraphId }.let { idx ->
            if (idx >= 0) idx else 0
        }
    }
    val activeParagraph = docData.paragraphs.getOrElse(activeParagraphIndex) {
        WordParagraph()
    }

    val tfvByParaId = remember { mutableStateMapOf<Long, TextFieldValue>() }
    val focusRequesters = remember { mutableMapOf<Long, FocusRequester>() }
    var pendingFocusParaId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(docData.paragraphs) {
        docData.paragraphs.forEach { p ->
            val currentTfv = tfvByParaId[p.id]
            if (currentTfv == null || currentTfv.text != p.text) {
                val curSel = currentTfv?.selection ?: TextRange(p.text.length)
                val safeSel = TextRange(
                    curSel.start.coerceIn(0, p.text.length),
                    curSel.end.coerceIn(0, p.text.length)
                )
                tfvByParaId[p.id] = TextFieldValue(text = p.text, selection = safeSel)
            }
        }
        val validIds = docData.paragraphs.map { it.id }.toSet()
        tfvByParaId.keys.filter { it !in validIds }.forEach { tfvByParaId.remove(it) }
    }

    LaunchedEffect(pendingFocusParaId, docData.paragraphs) {
        val targetId = pendingFocusParaId ?: return@LaunchedEffect
        focusRequesters[targetId]?.let { req ->
            runCatching { req.requestFocus() }
            pendingFocusParaId = null
        }
    }

    val activeTfv = tfvByParaId[activeParagraph.id] ?: TextFieldValue(
        activeParagraph.text,
        TextRange(activeParagraph.text.length)
    )
    var activeTypingSpan by remember(activeParagraph.id) {
        mutableStateOf(
            WordSpanTransform.computeSpanAtCursor(
                paragraph = activeParagraph,
                cursorPos = activeTfv.selection.start,
                defaultFont = docData.defaultFont,
                paperTheme = docData.paperTheme
            )
        )
    }

    LaunchedEffect(activeParagraph.id, activeTfv.selection) {
        activeTypingSpan = WordSpanTransform.computeSpanAtCursor(
            paragraph = activeParagraph,
            cursorPos = activeTfv.selection.start,
            defaultFont = docData.defaultFont,
            paperTheme = docData.paperTheme
        )
    }

    val startsInReaderMode = remember(docData.title) {
        docData.paragraphs.size > 2 || docData.paragraphs.any {
            it.bgColorArgb != null || it.richTableRows != null || (it.tableRows?.size ?: 0) > 1
        }
    }
    var isPrintPreview by remember(docData.title) { mutableStateOf(startsInReaderMode) }
    var showFindReplaceBar by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showExportMenu by remember { mutableStateOf(false) }

    fun saveAndExit() {
        if (hasUnsavedEdits) {
            viewModel.saveActiveWordDocument(showToast = false)
        }
        onBack()
    }

    BackHandler { saveAndExit() }

    fun updateParagraphAt(index: Int, transform: (WordParagraph) -> WordParagraph, recordUndo: Boolean = true) {
        if (index !in docData.paragraphs.indices) return
        val list = docData.paragraphs.toMutableList()
        list[index] = transform(list[index])
        viewModel.updateActiveWordDoc(docData.copy(paragraphs = list), recordUndo = recordUndo)
    }

    fun applyInlineSpanTransform(transform: (WordTextSpan) -> WordTextSpan) {
        val p = activeParagraph
        if (!p.isRichTextParagraph) return
        val tfv = tfvByParaId[p.id] ?: TextFieldValue(p.text, TextRange(0))
        val selStart = minOf(tfv.selection.start, tfv.selection.end).coerceIn(0, p.text.length)
        val selEnd = maxOf(tfv.selection.start, tfv.selection.end).coerceIn(0, p.text.length)
        activeTypingSpan = transform(activeTypingSpan)

        if (selEnd > selStart) {
            val newSpans = WordSpanTransform.applyFormatToRange(
                currentSpans = p.spans,
                textLength = p.text.length,
                selStart = selStart,
                selEnd = selEnd,
                baseSpan = WordSpanTransform.computeSpanAtCursor(p, selStart + 1, docData.defaultFont, docData.paperTheme),
                transform = transform
            )
            updateParagraphAt(activeParagraphIndex, { it.copy(spans = newSpans) }, recordUndo = true)
        } else if (p.text.isEmpty()) {
            // Keep activeTypingSpan ready for immediate typing
        }
    }

    val findMatchCount = remember(docData.paragraphs, findQuery) {
        if (findQuery.isBlank()) 0
        else docData.paragraphs.sumOf { p ->
            var count = 0
            var idx = p.text.indexOf(findQuery, ignoreCase = true)
            while (idx >= 0) {
                count++
                idx = p.text.indexOf(findQuery, startIndex = idx + findQuery.length.coerceAtLeast(1), ignoreCase = true)
            }
            count
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Word Studio Bar
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(
                            onClick = { saveAndExit() },
                            modifier = Modifier.testTag("word_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }

                        // Editable Title Chip
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showRenameDialog = true }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(Color(0xFF2563EB)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "W",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = docData.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (hasUnsavedEdits) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary)
                                        )
                                    }
                                }
                                Text(
                                    text = "${stats.wordCount} words • ${docData.pageSize.displayName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = "Rename document",
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        IconButton(
                            onClick = { viewModel.undoWordEdit() },
                            enabled = canUndo,
                            modifier = Modifier.size(36.dp).testTag("word_undo_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Undo,
                                contentDescription = "Undo",
                                tint = if (canUndo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        IconButton(
                            onClick = { viewModel.redoWordEdit() },
                            enabled = canRedo,
                            modifier = Modifier.size(36.dp).testTag("word_redo_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Redo,
                                contentDescription = "Redo",
                                tint = if (canRedo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        IconButton(
                            onClick = { showFindReplaceBar = !showFindReplaceBar },
                            modifier = Modifier.size(36.dp).testTag("word_find_replace_button")
                        ) {
                            Icon(
                                Icons.Default.FindReplace,
                                contentDescription = "Find and replace",
                                tint = if (showFindReplaceBar) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Surface(
                            onClick = { isPrintPreview = !isPrintPreview },
                            shape = RoundedCornerShape(10.dp),
                            color = if (!isPrintPreview) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.testTag("word_print_preview_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (isPrintPreview) Icons.Default.Edit else Icons.Default.Visibility,
                                    contentDescription = if (isPrintPreview) "Switch to Edit Mode" else "Switch to Read Mode",
                                    tint = if (!isPrintPreview) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (isPrintPreview) "Edit" else "Read",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    color = if (!isPrintPreview) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(
                            onClick = { viewModel.saveActiveWordDocument(showToast = true) },
                            modifier = Modifier.size(36.dp).testTag("word_save_button")
                        ) {
                            Icon(
                                Icons.Default.Save,
                                contentDescription = "Save document",
                                tint = if (hasUnsavedEdits) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        Box {
                            IconButton(
                                onClick = { showExportMenu = true },
                                modifier = Modifier.size(36.dp).testTag("word_more_menu_button")
                            ) {
                                Icon(Icons.Default.MoreVert, contentDescription = "Export and Share")
                            }
                            DropdownMenu(expanded = showExportMenu, onDismissRequest = { showExportMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Save .DOCX File") },
                                    leadingIcon = { Icon(Icons.Default.Download, contentDescription = null) },
                                    onClick = {
                                        showExportMenu = false
                                        viewModel.saveActiveWordDocument(showToast = false)
                                        val safe = docData.title.replace(Regex("[^a-zA-Z0-9._\\- ]"), "_").ifBlank { "Document" }
                                        onRequestSaveDocx("$safe.docx")
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Share .DOCX") },
                                    leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                                    onClick = {
                                        showExportMenu = false
                                        viewModel.saveActiveWordDocument(showToast = false)
                                        viewModel.shareActiveWordDocAsDocx()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Export PDF & Read") },
                                    leadingIcon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null) },
                                    onClick = {
                                        showExportMenu = false
                                        viewModel.saveActiveWordDocument(showToast = false)
                                        viewModel.exportActiveWordToPdf(openInReader = true)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Print Document") },
                                    leadingIcon = { Icon(Icons.Default.Print, contentDescription = null) },
                                    onClick = {
                                        showExportMenu = false
                                        viewModel.printActiveWordDoc(context)
                                    }
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("Open Another .DOCX/.TXT") },
                                    leadingIcon = { Icon(Icons.Default.FileOpen, contentDescription = null) },
                                    onClick = {
                                        showExportMenu = false
                                        onRequestImportWordDoc()
                                    }
                                )
                            }
                        }
                    }

                    // Collapsible Find & Replace Strip
                    AnimatedVisibility(visible = showFindReplaceBar) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = findQuery,
                                    onValueChange = { findQuery = it },
                                    placeholder = { Text("Find text…") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("word_find_input")
                                )
                                Text(
                                    text = "$findMatchCount hits",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                IconButton(onClick = { showFindReplaceBar = false; findQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Close find")
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = replaceQuery,
                                    onValueChange = { replaceQuery = it },
                                    placeholder = { Text("Replace with…") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("word_replace_input")
                                )
                                Surface(
                                    onClick = {
                                        if (findQuery.isNotEmpty()) {
                                            val updatedParas = docData.paragraphs.map { p ->
                                                if (!p.isRichTextParagraph || !p.text.contains(findQuery, ignoreCase = true)) {
                                                    p
                                                } else {
                                                    val newText = p.text.replace(findQuery, replaceQuery, ignoreCase = true)
                                                    val newSpans = WordSpanTransform.spansAfterTextEdit(p.text, newText, p.spans, null)
                                                    p.copy(text = newText, spans = newSpans)
                                                }
                                            }
                                            viewModel.updateActiveWordDoc(docData.copy(paragraphs = updatedParas), recordUndo = true)
                                            viewModel.showBanner("Replaced matches across document")
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.testTag("word_replace_all_button")
                                ) {
                                    Text(
                                        text = "Replace All",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Document Paper Viewport
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color(0xFF0F172A).copy(alpha = 0.08f))
            ) {
                val horizPad = (docData.marginPreset.horizontalPt * 0.42f * docData.zoomScale).dp
                val vertPad = (docData.marginPreset.verticalPt * 0.42f * docData.zoomScale).dp
                val paperBg = Color(docData.paperTheme.pageColorArgb)
                val paperText = Color(docData.paperTheme.defaultTextColorArgb)
                val subtleLine = Color(docData.paperTheme.subtleLineColorArgb)

                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    flingBehavior = rememberSilkyFlingBehavior(),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item(key = "word_paper_sheet_container") {
                        Surface(
                            color = paperBg,
                            contentColor = paperText,
                            shadowElevation = 8.dp,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, subtleLine),
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 780.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = horizPad, vertical = vertPad),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                var numberedCounter = 0
                                docData.paragraphs.forEachIndexed { index, para ->
                                    if (para.listType == WordListType.NUMBERED) numberedCounter++ else numberedCounter = 0

                                    if (para.pageBreakBefore && index > 0) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            HorizontalDivider(modifier = Modifier.weight(1f), color = subtleLine)
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = subtleLine.copy(alpha = 0.4f)
                                            ) {
                                                Text(
                                                    text = "Page Break",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = paperText.copy(alpha = 0.65f),
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                            HorizontalDivider(modifier = Modifier.weight(1f), color = subtleLine)
                                        }
                                    }

                                    when {
                                        para.isHorizontalRule -> {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable(enabled = !isPrintPreview) { activeParagraphId = para.id }
                                                    .padding(vertical = 8.dp)
                                            ) {
                                                HorizontalDivider(
                                                    thickness = 1.5.dp,
                                                    color = para.borderColorArgb?.let { Color(it) } ?: subtleLine
                                                )
                                            }
                                        }

                                        para.imagePath != null -> {
                                            WordEmbeddedImageBlock(
                                                paragraph = para,
                                                isSelected = activeParagraphId == para.id && !isPrintPreview,
                                                paperTheme = docData.paperTheme,
                                                onSelect = { activeParagraphId = para.id },
                                                onCycleWidth = {
                                                    val nextFrac = when {
                                                        para.imageWidthFraction < 0.65f -> 0.85f
                                                        para.imageWidthFraction < 0.95f -> 1.0f
                                                        else -> 0.52f
                                                    }
                                                    updateParagraphAt(index, { it.copy(imageWidthFraction = nextFrac) })
                                                },
                                                onDelete = {
                                                    val next = docData.paragraphs.toMutableList()
                                                    next.removeAt(index)
                                                    if (next.isEmpty()) next.add(WordParagraph())
                                                    viewModel.updateActiveWordDoc(docData.copy(paragraphs = next))
                                                }
                                            )
                                        }

                                        para.tableRows != null || para.richTableRows != null -> {
                                            val richRows = para.effectiveRichTableRows().orEmpty()
                                            WordEditableTableBlock(
                                                paragraph = para,
                                                isSelected = activeParagraphId == para.id && !isPrintPreview,
                                                readOnly = isPrintPreview,
                                                paperTheme = docData.paperTheme,
                                                defaultFont = docData.defaultFont,
                                                zoomScale = docData.zoomScale,
                                                searchQuery = findQuery,
                                                onSelect = { activeParagraphId = para.id },
                                                onCellChange = { rIdx, cIdx, value ->
                                                    val updatedPlain = richRows.mapIndexed { ri, row ->
                                                        row.mapIndexed { ci, cell ->
                                                            if (ri == rIdx && ci == cIdx) value else cell.text
                                                        }
                                                    }
                                                    val updatedRich = richRows.mapIndexed { ri, row ->
                                                        if (ri != rIdx) row else row.mapIndexed { ci, cell ->
                                                            if (ci == cIdx) {
                                                                val adjustedSpans = WordSpanTransform.spansAfterTextEdit(
                                                                    cell.text, value, cell.spans, null
                                                                )
                                                                cell.copy(text = value, spans = adjustedSpans)
                                                            } else cell
                                                        }
                                                    }
                                                    updateParagraphAt(
                                                        index,
                                                        { it.copy(tableRows = updatedPlain, richTableRows = updatedRich) },
                                                        recordUndo = false
                                                    )
                                                },
                                                onAddRow = {
                                                    val cols = richRows.firstOrNull()?.size ?: 3
                                                    val updatedPlain = (para.tableRows ?: richRows.map { r -> r.map { it.text } }) + listOf(List(cols) { "" })
                                                    val updatedRich = richRows + listOf(List(cols) { WordTableCell() })
                                                    updateParagraphAt(
                                                        index,
                                                        { it.copy(tableRows = updatedPlain, richTableRows = updatedRich) },
                                                        recordUndo = true
                                                    )
                                                },
                                                onAddCol = {
                                                    val updatedPlain = (para.tableRows ?: richRows.map { r -> r.map { it.text } }).map { it + "" }
                                                    val updatedRich = richRows.map { it + WordTableCell() }
                                                    val updatedWeights = para.tableColumnWeights?.plus(1f)
                                                    updateParagraphAt(
                                                        index,
                                                        { it.copy(tableRows = updatedPlain, richTableRows = updatedRich, tableColumnWeights = updatedWeights) },
                                                        recordUndo = true
                                                    )
                                                }
                                            )
                                        }

                                        else -> {
                                            val freq = focusRequesters.getOrPut(para.id) { FocusRequester() }
                                            val tfv = tfvByParaId[para.id] ?: TextFieldValue(para.text, TextRange(para.text.length))
                                            val styledAnnotated = remember(para, docData.paperTheme, docData.defaultFont, docData.zoomScale, findQuery) {
                                                WordSpanTransform.buildStyledAnnotatedString(
                                                    paragraph = para,
                                                    paperTheme = docData.paperTheme,
                                                    defaultFont = docData.defaultFont,
                                                    searchQuery = findQuery,
                                                    zoomScale = docData.zoomScale
                                                )
                                            }
                                            val visualTransform = remember(styledAnnotated) {
                                                VisualTransformation {
                                                    TransformedText(styledAnnotated, OffsetMapping.Identity)
                                                }
                                            }
                                            val textAlign = when (para.alignment) {
                                                WordTextAlign.CENTER -> TextAlign.Center
                                                WordTextAlign.RIGHT -> TextAlign.End
                                                WordTextAlign.JUSTIFY -> TextAlign.Justify
                                                WordTextAlign.LEFT -> TextAlign.Start
                                            }
                                            val isQuote = para.style == WordParagraphStyle.QUOTE
                                            val isCode = para.style == WordParagraphStyle.CODE
                                            val indentDp = (para.indentLevel * 18).dp
                                            val isFocusedPara = activeParagraphId == para.id && !isPrintPreview
                                            val darkParaBg = para.bgColorArgb?.let { isWordDarkColorArgb(it) } == true
                                            val effectiveParaInk = if (darkParaBg) Color.White else paperText
                                            val hasCardDecoration = para.bgColorArgb != null || para.borderColorArgb != null || para.borderLeftColorArgb != null
                                            val topGapDp = (para.spaceBeforeDp ?: para.style.spaceBeforeDp).dp
                                            val bottomGapDp = (para.spaceAfterDp ?: para.style.spaceAfterDp).dp

                                            val cardBackground = when {
                                                para.bgColorArgb != null -> Color(para.bgColorArgb)
                                                isCode -> if (docData.paperTheme == WordPaperTheme.NIGHT_INK) Color(0xFF1F2430) else Color(0xFFF1F5F9)
                                                isFocusedPara -> Color(0xFF2563EB).copy(alpha = 0.045f)
                                                else -> Color.Transparent
                                            }

                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = indentDp, top = topGapDp, bottom = bottomGapDp)
                                                    .height(IntrinsicSize.Min)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(cardBackground)
                                                    .then(
                                                        if (para.borderColorArgb != null) {
                                                            Modifier.border(0.9.dp, Color(para.borderColorArgb), RoundedCornerShape(6.dp))
                                                        } else Modifier
                                                    )
                                                    .then(
                                                        when {
                                                            hasCardDecoration -> Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                                                            isCode -> Modifier.padding(8.dp)
                                                            isQuote -> Modifier.padding(start = 6.dp)
                                                            else -> Modifier
                                                        }
                                                    ),
                                                verticalAlignment = Alignment.Top
                                            ) {
                                                if (para.borderLeftColorArgb != null || isQuote) {
                                                    val barColor = para.borderLeftColorArgb?.let { Color(it) } ?: Color(0xFF2563EB)
                                                    Box(
                                                        modifier = Modifier
                                                            .width(3.5.dp)
                                                            .fillMaxHeight()
                                                            .background(barColor, RoundedCornerShape(2.dp))
                                                    )
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                }

                                                when (para.listType) {
                                                    WordListType.BULLET -> {
                                                        Text(
                                                            text = "•",
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = (para.style.defaultSizeSp * docData.zoomScale).sp,
                                                            color = effectiveParaInk,
                                                            modifier = Modifier.padding(end = 8.dp, top = 1.dp)
                                                        )
                                                    }
                                                    WordListType.NUMBERED -> {
                                                        Text(
                                                            text = "$numberedCounter.",
                                                            fontWeight = FontWeight.SemiBold,
                                                            fontSize = (para.style.defaultSizeSp * docData.zoomScale).sp,
                                                            color = effectiveParaInk,
                                                            modifier = Modifier.padding(end = 8.dp, top = 1.dp)
                                                        )
                                                    }
                                                    WordListType.CHECKBOX -> {
                                                        Icon(
                                                            imageVector = if (para.checked) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                                            contentDescription = "Toggle checklist item",
                                                            tint = if (para.checked) Color(0xFF2563EB) else effectiveParaInk.copy(alpha = 0.7f),
                                                            modifier = Modifier
                                                                .padding(end = 8.dp, top = 2.dp)
                                                                .size(20.dp)
                                                                .clickable {
                                                                    updateParagraphAt(index, { it.copy(checked = !it.checked) })
                                                                }
                                                        )
                                                    }
                                                    WordListType.NONE -> Unit
                                                }

                                                Box(modifier = Modifier.weight(1f)) {
                                                    if (isPrintPreview) {
                                                        if (para.text.isNotEmpty()) {
                                                            SelectionContainer {
                                                                Text(
                                                                    text = styledAnnotated,
                                                                    style = TextStyle(
                                                                        fontFamily = docData.defaultFont.composeFontFamily(),
                                                                        fontSize = (para.style.defaultSizeSp * docData.zoomScale).sp,
                                                                        lineHeight = (para.style.defaultSizeSp * docData.zoomScale * para.lineSpacingMult).sp,
                                                                        textAlign = textAlign
                                                                    ),
                                                                    modifier = Modifier.fillMaxWidth()
                                                                )
                                                            }
                                                        } else {
                                                            Spacer(modifier = Modifier.height(6.dp))
                                                        }
                                                    } else {
                                                        if (para.text.isEmpty()) {
                                                            Text(
                                                                text = if (index == 0) "Start writing your document…" else "Tap to type…",
                                                                style = TextStyle(
                                                                    fontFamily = docData.defaultFont.composeFontFamily(),
                                                                    fontSize = (para.style.defaultSizeSp * docData.zoomScale).sp,
                                                                    color = effectiveParaInk.copy(alpha = 0.35f),
                                                                    textAlign = textAlign
                                                                ),
                                                                modifier = Modifier.fillMaxWidth()
                                                            )
                                                        }

                                                        BasicTextField(
                                                            value = tfv,
                                                            onValueChange = { nextTfv ->
                                                                tfvByParaId[para.id] = nextTfv
                                                                if (nextTfv.text != para.text) {
                                                                    val nlIdx = nextTfv.text.indexOf('\n')
                                                                    if (nlIdx >= 0 && !para.text.contains('\n')) {
                                                                        val before = nextTfv.text.substring(0, nlIdx)
                                                                        val after = nextTfv.text.substring(nlIdx + 1)
                                                                        if (before.isEmpty() && para.listType != WordListType.NONE) {
                                                                            updateParagraphAt(index, {
                                                                                it.copy(text = after, listType = WordListType.NONE)
                                                                            })
                                                                        } else {
                                                                            val normBefore = WordSpanTransform.normalizeSpans(para.spans, before.length)
                                                                            val newParaId = nextWordParagraphId()
                                                                            val nextPara = WordParagraph(
                                                                                id = newParaId,
                                                                                text = after,
                                                                                alignment = para.alignment,
                                                                                listType = para.listType,
                                                                                indentLevel = para.indentLevel,
                                                                                lineSpacingMult = para.lineSpacingMult
                                                                            )
                                                                            val list = docData.paragraphs.toMutableList()
                                                                            list[index] = para.copy(text = before, spans = normBefore)
                                                                            list.add(index + 1, nextPara)
                                                                            tfvByParaId[para.id] = TextFieldValue(before, TextRange(before.length))
                                                                            tfvByParaId[newParaId] = TextFieldValue(after, TextRange(0))
                                                                            activeParagraphId = newParaId
                                                                            pendingFocusParaId = newParaId
                                                                            viewModel.updateActiveWordDoc(docData.copy(paragraphs = list), recordUndo = true)
                                                                        }
                                                                    } else {
                                                                        val updatedSpans = WordSpanTransform.spansAfterTextEdit(
                                                                            oldText = para.text,
                                                                            newText = nextTfv.text,
                                                                            oldSpans = para.spans,
                                                                            activeTypingSpan = activeTypingSpan
                                                                        )
                                                                        val significantChange =
                                                                            kotlin.math.abs(nextTfv.text.length - para.text.length) > 1 ||
                                                                                nextTfv.text.endsWith(" ")
                                                                        updateParagraphAt(
                                                                            index,
                                                                            { it.copy(text = nextTfv.text, spans = updatedSpans) },
                                                                            recordUndo = significantChange
                                                                        )
                                                                    }
                                                                }
                                                            },
                                                            readOnly = false,
                                                            visualTransformation = visualTransform,
                                                            cursorBrush = SolidColor(if (darkParaBg) Color(0xFF93C5FD) else Color(0xFF2563EB)),
                                                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                                            textStyle = TextStyle(
                                                                fontFamily = docData.defaultFont.composeFontFamily(),
                                                                fontSize = (para.style.defaultSizeSp * docData.zoomScale).sp,
                                                                lineHeight = (para.style.defaultSizeSp * docData.zoomScale * para.lineSpacingMult).sp,
                                                                color = effectiveParaInk,
                                                                textAlign = textAlign,
                                                                fontWeight = if (para.style.defaultBold) FontWeight.Bold else FontWeight.Normal,
                                                                fontStyle = if (para.style.defaultItalic) FontStyle.Italic else FontStyle.Normal
                                                            ),
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .focusRequester(freq)
                                                                .onFocusChanged { st ->
                                                                    if (st.isFocused) activeParagraphId = para.id
                                                                }
                                                                .testTag("word_paragraph_input_$index")
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                if (!isPrintPreview) {
                                    // Quick tap-to-append paragraph footer inside paper sheet
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                val newId = nextWordParagraphId()
                                                val list = docData.paragraphs + WordParagraph(id = newId, text = "")
                                                viewModel.updateActiveWordDoc(docData.copy(paragraphs = list), recordUndo = true)
                                                activeParagraphId = newId
                                                pendingFocusParaId = newId
                                            }
                                            .padding(vertical = 10.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.Add,
                                            contentDescription = null,
                                            tint = paperText.copy(alpha = 0.45f),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Tap to add paragraph",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = paperText.copy(alpha = 0.45f)
                                        )
                                    }
                                }

                                if (docData.showPageNumbers) {
                                    HorizontalDivider(color = subtleLine, modifier = Modifier.padding(top = 12.dp))
                                    Text(
                                        text = "${docData.title.take(28)}  •  Page 1 of ~${stats.estimatedPages}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = paperText.copy(alpha = 0.55f),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (isPrintPreview) {
                    Surface(
                        onClick = { isPrintPreview = false },
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shadowElevation = 8.dp,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 18.dp, bottom = 18.dp)
                            .testTag("word_enter_edit_mode_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("Edit Document", style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }

            // Bottom 4-Tab Word Formatting Ribbon
            if (!isPrintPreview) {
                WordFormattingRibbon(
                    docData = docData,
                    stats = stats,
                    activeParagraph = activeParagraph,
                    activeCursorStyle = activeTypingSpan,
                    canMoveUp = activeParagraphIndex > 0,
                    canMoveDown = activeParagraphIndex < docData.paragraphs.lastIndex,
                    canDeleteParagraph = docData.paragraphs.size > 1,
                    hasActiveClipboard = activeClipboard != null,
                    onSelectFont = { fontOpt ->
                        val tfv = tfvByParaId[activeParagraph.id]
                        if (tfv != null && !tfv.selection.collapsed) {
                            applyInlineSpanTransform { it.copy(fontFamily = fontOpt) }
                        } else {
                            activeTypingSpan = activeTypingSpan.copy(fontFamily = fontOpt)
                            viewModel.updateActiveWordDoc(docData.copy(defaultFont = fontOpt), recordUndo = true)
                        }
                    },
                    onChangeFontSize = { nextSize ->
                        val tfv = tfvByParaId[activeParagraph.id]
                        if (tfv != null && !tfv.selection.collapsed) {
                            applyInlineSpanTransform { it.copy(fontSizeSp = nextSize) }
                        } else {
                            activeTypingSpan = activeTypingSpan.copy(fontSizeSp = nextSize)
                            if (activeParagraph.isRichTextParagraph) {
                                val fullSpans = WordSpanTransform.applyFormatToRange(
                                    activeParagraph.spans,
                                    activeParagraph.text.length,
                                    0,
                                    activeParagraph.text.length,
                                    activeTypingSpan
                                ) { it.copy(fontSizeSp = nextSize) }
                                updateParagraphAt(activeParagraphIndex, { it.copy(spans = fullSpans) })
                            }
                        }
                    },
                    onToggleBold = {
                        applyInlineSpanTransform { it.copy(isBold = !it.isBold) }
                    },
                    onToggleItalic = {
                        applyInlineSpanTransform { it.copy(isItalic = !it.isItalic) }
                    },
                    onToggleUnderline = {
                        applyInlineSpanTransform { it.copy(isUnderline = !it.isUnderline) }
                    },
                    onToggleStrike = {
                        applyInlineSpanTransform { it.copy(isStrikethrough = !it.isStrikethrough) }
                    },
                    onSelectTextColor = { argb ->
                        applyInlineSpanTransform { it.copy(colorArgb = argb) }
                    },
                    onSelectHighlightColor = { argb ->
                        applyInlineSpanTransform { it.copy(highlightArgb = argb) }
                    },
                    onSelectParagraphStyle = { styleOpt ->
                        updateParagraphAt(activeParagraphIndex, { it.copy(style = styleOpt) })
                    },
                    onSelectAlignment = { align ->
                        updateParagraphAt(activeParagraphIndex, { it.copy(alignment = align) })
                    },
                    onSelectListType = { listType ->
                        updateParagraphAt(activeParagraphIndex, { it.copy(listType = listType) })
                    },
                    onAdjustIndent = { delta ->
                        updateParagraphAt(activeParagraphIndex, {
                            it.copy(indentLevel = (it.indentLevel + delta).coerceIn(0, 5))
                        })
                    },
                    onSelectLineSpacing = { mult ->
                        updateParagraphAt(activeParagraphIndex, { it.copy(lineSpacingMult = mult) })
                    },
                    onMoveParagraph = { dir ->
                        val target = activeParagraphIndex + dir
                        if (target in docData.paragraphs.indices) {
                            val list = docData.paragraphs.toMutableList()
                            val item = list.removeAt(activeParagraphIndex)
                            list.add(target, item)
                            viewModel.updateActiveWordDoc(docData.copy(paragraphs = list), recordUndo = true)
                        }
                    },
                    onDeleteParagraph = {
                        if (docData.paragraphs.size > 1) {
                            val list = docData.paragraphs.toMutableList()
                            list.removeAt(activeParagraphIndex)
                            val fallback = list.getOrElse((activeParagraphIndex - 1).coerceAtLeast(0)) { list.first() }
                            activeParagraphId = fallback.id
                            viewModel.updateActiveWordDoc(docData.copy(paragraphs = list), recordUndo = true)
                        }
                    },
                    onPasteClipboard = {
                        viewModel.pasteClipboardIntoActiveWordDoc(context, insertAfterIndex = activeParagraphIndex)
                    },
                    onInsertPhoto = {
                        onRequestPickWordPhoto(activeParagraphIndex)
                    },
                    onInsertTable = {
                        val list = docData.paragraphs.toMutableList()
                        val insertPos = (activeParagraphIndex + 1).coerceIn(0, list.size)
                        val newTable = WordParagraph(
                            tableRows = listOf(
                                listOf("Column 1", "Column 2", "Column 3"),
                                listOf("", "", ""),
                                listOf("", "", "")
                            )
                        )
                        list.add(insertPos, newTable)
                        activeParagraphId = newTable.id
                        viewModel.updateActiveWordDoc(docData.copy(paragraphs = list), recordUndo = true)
                    },
                    onInsertChecklist = {
                        val list = docData.paragraphs.toMutableList()
                        val insertPos = (activeParagraphIndex + 1).coerceIn(0, list.size)
                        val newPara = WordParagraph(text = "", listType = WordListType.CHECKBOX, checked = false)
                        list.add(insertPos, newPara)
                        activeParagraphId = newPara.id
                        pendingFocusParaId = newPara.id
                        viewModel.updateActiveWordDoc(docData.copy(paragraphs = list), recordUndo = true)
                    },
                    onInsertQuote = {
                        val list = docData.paragraphs.toMutableList()
                        val insertPos = (activeParagraphIndex + 1).coerceIn(0, list.size)
                        val newPara = WordParagraph(text = "", style = WordParagraphStyle.QUOTE)
                        list.add(insertPos, newPara)
                        activeParagraphId = newPara.id
                        pendingFocusParaId = newPara.id
                        viewModel.updateActiveWordDoc(docData.copy(paragraphs = list), recordUndo = true)
                    },
                    onInsertDivider = {
                        val list = docData.paragraphs.toMutableList()
                        val insertPos = (activeParagraphIndex + 1).coerceIn(0, list.size)
                        list.add(insertPos, WordParagraph(isHorizontalRule = true))
                        val afterPara = WordParagraph(text = "")
                        list.add(insertPos + 1, afterPara)
                        activeParagraphId = afterPara.id
                        pendingFocusParaId = afterPara.id
                        viewModel.updateActiveWordDoc(docData.copy(paragraphs = list), recordUndo = true)
                    },
                    onInsertPageBreak = {
                        val list = docData.paragraphs.toMutableList()
                        val insertPos = (activeParagraphIndex + 1).coerceIn(0, list.size)
                        val nextPara = WordParagraph(text = "", pageBreakBefore = true)
                        list.add(insertPos, nextPara)
                        activeParagraphId = nextPara.id
                        pendingFocusParaId = nextPara.id
                        viewModel.updateActiveWordDoc(docData.copy(paragraphs = list), recordUndo = true)
                    },
                    onSelectPageSize = { sz ->
                        viewModel.updateActiveWordDoc(docData.copy(pageSize = sz))
                    },
                    onSelectPaperTheme = { theme ->
                        viewModel.updateActiveWordDoc(docData.copy(paperTheme = theme))
                    },
                    onSelectMargins = { m ->
                        viewModel.updateActiveWordDoc(docData.copy(marginPreset = m))
                    },
                    onAdjustZoom = { z ->
                        viewModel.updateActiveWordDoc(docData.copy(zoomScale = z), recordUndo = false)
                    },
                    onTogglePageNumbers = { show ->
                        viewModel.updateActiveWordDoc(docData.copy(showPageNumbers = show))
                    }
                )
            }
        }
    }

    // Document Title Rename Bottom Modal Plate
    if (showRenameDialog) {
        var draftTitle by remember(docData.title) { mutableStateOf(docData.title) }
        FolioBottomModalPlate(
            onDismissRequest = { showRenameDialog = false },
            title = "Document Title",
            subtitle = "Word Studio Document",
            icon = Icons.Default.Edit,
            scrollable = false,
            footer = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showRenameDialog = false },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) { Text("Cancel", maxLines = 1, softWrap = false) }
                    Button(
                        onClick = {
                            val clean = draftTitle.trim().ifBlank { "Untitled Document" }
                            viewModel.updateActiveWordDoc(docData.copy(title = clean))
                            showRenameDialog = false
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1.3f)
                    ) { Text("Apply", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false) }
                }
            }
        ) {
            FolioPlateSectionCard {
                OutlinedTextField(
                    value = draftTitle,
                    onValueChange = { draftTitle = it },
                    label = { Text("Title") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("word_rename_title_input")
                )
            }
        }
    }
}

@Composable
private fun WordEmbeddedImageBlock(
    paragraph: WordParagraph,
    isSelected: Boolean,
    paperTheme: WordPaperTheme,
    onSelect: () -> Unit,
    onCycleWidth: () -> Unit,
    onDelete: () -> Unit
) {
    val path = paragraph.imagePath ?: return
    var bmp by remember(path) { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(path) {
        bmp = withContext(Dispatchers.IO) {
            runCatching { BitmapFactory.decodeFile(path) }.getOrNull()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .clickable { onSelect() },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(paragraph.imageWidthFraction.coerceIn(0.35f, 1.0f))
                .aspectRatio(paragraph.imageAspectRatio.coerceIn(0.4f, 3.0f))
                .clip(RoundedCornerShape(8.dp))
                .border(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = if (isSelected) Color(0xFF2563EB) else Color(paperTheme.subtleLineColorArgb),
                    shape = RoundedCornerShape(8.dp)
                )
        ) {
            val loaded = bmp
            if (loaded != null && !loaded.isRecycled) {
                Image(
                    bitmap = loaded.asImageBitmap(),
                    contentDescription = "Embedded document image",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxSize().background(Color.Gray.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Image", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        if (isSelected) {
            Row(
                modifier = Modifier.padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = onCycleWidth,
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = "Size ${(paragraph.imageWidthFraction * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
                Surface(
                    onClick = onDelete,
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Text(
                        text = "Remove",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun WordEditableTableBlock(
    paragraph: WordParagraph,
    isSelected: Boolean,
    readOnly: Boolean,
    paperTheme: WordPaperTheme,
    defaultFont: WordFontOption,
    zoomScale: Float,
    searchQuery: String,
    onSelect: () -> Unit,
    onCellChange: (Int, Int, String) -> Unit,
    onAddRow: () -> Unit,
    onAddCol: () -> Unit
) {
    val richRows = remember(paragraph) { paragraph.effectiveRichTableRows().orEmpty() }
    if (richRows.isEmpty()) return

    val logicalCols = remember(richRows) {
        richRows.maxOf { row ->
            row.sumOf { it.colSpan.coerceAtLeast(1) }.coerceAtLeast(row.size)
        }.coerceAtLeast(1)
    }
    val colWeights = remember(paragraph.tableColumnWeights, logicalCols) {
        val raw = paragraph.tableColumnWeights
        if (raw != null && raw.size == logicalCols && raw.all { it > 0f }) raw
        else List(logicalCols) { 1f }
    }

    val isCardStrip = remember(richRows, paragraph.tableBorderColorArgb) {
        richRows.size == 1 && richRows.first().size > 1 && richRows.first().any { it.bgColorArgb != null } &&
            paragraph.tableBorderColorArgb == 0
    }
    val isSingleBoxBanner = richRows.size == 1 && richRows.first().size == 1 && richRows.first().first().bgColorArgb != null
    val hasUniformBorder = paragraph.tableBorderColorArgb != 0 && !isCardStrip && !isSingleBoxBanner

    val defaultBorderColor = when {
        isSelected -> Color(0xFF2563EB)
        paragraph.tableBorderColorArgb != null && paragraph.tableBorderColorArgb != 0 -> Color(paragraph.tableBorderColorArgb)
        else -> Color(paperTheme.subtleLineColorArgb)
    }
    val defaultHeaderBg = if (paperTheme == WordPaperTheme.NIGHT_INK) Color(0xFF252B3B) else Color(0xFFEFF6FF)
    val defaultTextColor = Color(paperTheme.defaultTextColorArgb)
    val needsHorizontalScroll = logicalCols >= 6
    val outerShape = RoundedCornerShape(if (isSingleBoxBanner || isCardStrip) 8.dp else 4.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clickable(enabled = !readOnly) { onSelect() }
            .then(
                if (hasUniformBorder) Modifier.border(if (isSelected) 1.5.dp else 0.9.dp, defaultBorderColor, outerShape)
                else if (isSelected) Modifier.border(1.5.dp, Color(0xFF2563EB), outerShape)
                else Modifier
            )
            .clip(outerShape)
    ) {
        Box(
            modifier = if (needsHorizontalScroll) {
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
            } else {
                Modifier.fillMaxWidth()
            }
        ) {
            Column(
                modifier = if (needsHorizontalScroll) Modifier.widthIn(min = (logicalCols * 124).dp) else Modifier.fillMaxWidth(),
                verticalArrangement = if (isCardStrip) Arrangement.spacedBy(6.dp) else Arrangement.Top
            ) {
                richRows.forEachIndexed { rIdx, row ->
                    val rowHasAnyCustomBg = row.any { it.bgColorArgb != null }
                    var colCursor = 0
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = if (isCardStrip) Arrangement.spacedBy(5.dp) else Arrangement.Start
                    ) {
                        row.forEachIndexed { cIdx, cell ->
                            val spanCols = cell.colSpan.coerceIn(1, (logicalCols - colCursor).coerceAtLeast(1))
                            val cellWeight = colWeights.drop(colCursor).take(spanCols).sum().coerceAtLeast(0.35f)
                            colCursor += spanCols

                            val cellBg = when {
                                cell.bgColorArgb != null -> Color(cell.bgColorArgb)
                                !rowHasAnyCustomBg && rIdx == 0 && richRows.size > 1 -> defaultHeaderBg
                                else -> Color.Transparent
                            }
                            val cellDarkBg = cell.bgColorArgb?.let { isWordDarkColorArgb(it) } == true
                            val cellFallbackInk = if (cellDarkBg) Color.White else defaultTextColor
                            val cellBorder = when {
                                cell.borderColorArgb != null -> Color(cell.borderColorArgb)
                                hasUniformBorder -> defaultBorderColor.copy(alpha = 0.85f)
                                else -> null
                            }
                            val cellAlign = when (cell.alignment) {
                                WordTextAlign.CENTER -> TextAlign.Center
                                WordTextAlign.RIGHT -> TextAlign.End
                                WordTextAlign.JUSTIFY -> TextAlign.Justify
                                WordTextAlign.LEFT -> TextAlign.Start
                            }
                            val cellStyled = remember(cell, paperTheme, defaultFont, searchQuery, zoomScale) {
                                WordSpanTransform.buildStyledCellAnnotatedString(
                                    cell = cell,
                                    paperTheme = paperTheme,
                                    defaultFont = defaultFont,
                                    searchQuery = searchQuery,
                                    zoomScale = zoomScale
                                )
                            }
                            val cellShape = RoundedCornerShape(if (isCardStrip || isSingleBoxBanner) 7.dp else 0.dp)

                            Box(
                                modifier = Modifier
                                    .weight(cellWeight)
                                    .fillMaxHeight()
                                    .clip(cellShape)
                                    .background(cellBg)
                                    .then(
                                        if (cellBorder != null) Modifier.border(0.6.dp, cellBorder, cellShape) else Modifier
                                    )
                                    .padding(
                                        horizontal = if (isSingleBoxBanner) 12.dp else 7.dp,
                                        vertical = if (isSingleBoxBanner) 10.dp else 7.dp
                                    )
                            ) {
                                if (readOnly) {
                                    SelectionContainer {
                                        Text(
                                            text = cellStyled,
                                            style = TextStyle(
                                                fontFamily = defaultFont.composeFontFamily(),
                                                fontSize = (11f * zoomScale).sp,
                                                lineHeight = (14.5f * zoomScale).sp,
                                                textAlign = cellAlign,
                                                color = cellFallbackInk
                                            ),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                } else {
                                    val cellVt = remember(cellStyled) {
                                        VisualTransformation { TransformedText(cellStyled, OffsetMapping.Identity) }
                                    }
                                    BasicTextField(
                                        value = cell.text,
                                        onValueChange = { onCellChange(rIdx, cIdx, it) },
                                        readOnly = false,
                                        visualTransformation = cellVt,
                                        cursorBrush = SolidColor(if (cellDarkBg) Color(0xFF93C5FD) else Color(0xFF2563EB)),
                                        textStyle = TextStyle(
                                            fontFamily = defaultFont.composeFontFamily(),
                                            fontSize = (11f * zoomScale).sp,
                                            lineHeight = (14.5f * zoomScale).sp,
                                            fontWeight = if (cell.isHeader && cell.spans.none { it.isBold }) FontWeight.Bold else FontWeight.Normal,
                                            color = cellFallbackInk,
                                            textAlign = cellAlign
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .onFocusChanged { if (it.isFocused) onSelect() }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        if (isSelected && !readOnly) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = onAddRow,
                    shape = RoundedCornerShape(7.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "+ Row",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Surface(
                    onClick = onAddCol,
                    shape = RoundedCornerShape(7.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "+ Column",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}
