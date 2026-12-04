package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.automirrored.filled.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.filled.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatAlignJustify
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.FormatStrikethrough
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.InsertPageBreak
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.database.DocumentEntity
import com.example.ui.theme.rememberSilkyFlingBehavior
import com.example.word.WORD_HIGHLIGHT_SWATCHES
import com.example.word.WORD_INK_SWATCHES
import com.example.word.WordDocumentData
import com.example.word.WordDocumentStats
import com.example.word.WordFontOption
import com.example.word.WordListType
import com.example.word.WordMarginPreset
import com.example.word.WordPageSize
import com.example.word.WordPaperTheme
import com.example.word.WordParagraph
import com.example.word.WordParagraphStyle
import com.example.word.WordTemplateKind
import com.example.word.WordTextAlign
import com.example.word.WordTextSpan
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun WordDocsDashboardTab(
    wordDocuments: List<DocumentEntity>,
    headerContent: @Composable () -> Unit,
    onCreateFromTemplate: (WordTemplateKind) -> Unit,
    onImportExternalWordDoc: () -> Unit,
    onOpenWordDoc: (DocumentEntity) -> Unit,
    onToggleStar: (DocumentEntity) -> Unit,
    onRenameDoc: (DocumentEntity) -> Unit,
    onDeleteDoc: (DocumentEntity) -> Unit,
    bottomContentPadding: Dp = 22.dp
) {
    LazyColumn(
        contentPadding = PaddingValues(top = 2.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        flingBehavior = rememberSilkyFlingBehavior(),
        modifier = Modifier
            .fillMaxSize()
            .testTag("word_docs_dashboard_tab")
    ) {
        item(key = "word_scrollable_subheader") {
            headerContent()
        }

        // Studio Hero Actions Banner (New Blank + Open .DOCX / .DOC / .RTF / .TXT)
        item(key = "word_hero_actions") {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .border(
                        width = 1.2.dp,
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFF2563EB).copy(alpha = 0.72f),
                                Color(0xFF38BDF8).copy(alpha = 0.55f),
                                Color(0xFF8B5CF6).copy(alpha = 0.50f)
                            )
                        ),
                        shape = RoundedCornerShape(18.dp)
                    )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF2563EB)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "W",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Folio Word Studio",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Write, format & export DOCX / PDF with 9 Studio fonts",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            onClick = { onCreateFromTemplate(WordTemplateKind.BLANK) },
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF2563EB),
                            contentColor = Color.White,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("word_new_blank_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "New Blank Doc",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        Surface(
                            onClick = onImportExternalWordDoc,
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("word_import_docx_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Open .DOCX/.TXT",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }

        // Templates Row
        item(key = "word_templates_strip") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Templates",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    flingBehavior = rememberSilkyFlingBehavior()
                ) {
                    items(WordTemplateKind.entries) { tpl ->
                        val accent = Color(tpl.accentHex)
                        Surface(
                            onClick = { onCreateFromTemplate(tpl) },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.80f),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .width(136.dp)
                                .testTag("word_tpl_${tpl.name.lowercase()}")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(accent.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Description,
                                        contentDescription = tpl.displayName,
                                        tint = accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = tpl.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = tpl.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "word_saved_header") {
            Text(
                text = "Word Documents (${wordDocuments.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp)
            )
        }

        if (wordDocuments.isEmpty()) {
            item(key = "word_empty_state") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.70f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Article,
                            contentDescription = null,
                            tint = Color(0xFF2563EB),
                            modifier = Modifier.size(38.dp)
                        )
                        Text(
                            text = "No Word Documents Yet",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Tap New Blank Doc, choose a template above, or open any .docx file.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(wordDocuments, key = { it.id }) { doc ->
                var showMenu by remember { mutableStateOf(false) }
                Surface(
                    onClick = { onOpenWordDoc(doc) },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                    border = BorderStroke(
                        1.dp,
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFF2563EB).copy(alpha = 0.48f),
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                            )
                        )
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .testTag("word_doc_item_${doc.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp, 58.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF2563EB).copy(alpha = 0.14f))
                                .border(1.dp, Color(0xFF2563EB).copy(alpha = 0.4f), RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "W",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF2563EB)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = doc.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Word Doc • ~${doc.pageCount}P • ${formatWordShortDate(doc.lastOpenedAt)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { onToggleStar(doc) }, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = if (doc.isStarred) Icons.Default.Star else Icons.Outlined.StarBorder,
                                contentDescription = "Favorite",
                                tint = if (doc.isStarred) Color(0xFFFACC15) else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Box {
                            IconButton(onClick = { showMenu = true }, modifier = Modifier.size(36.dp)) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "Word document menu",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Edit in Word Studio") },
                                    onClick = { showMenu = false; onOpenWordDoc(doc) }
                                )
                                DropdownMenuItem(
                                    text = { Text("Rename") },
                                    onClick = { showMenu = false; onRenameDoc(doc) }
                                )
                                DropdownMenuItem(
                                    text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                                    onClick = { showMenu = false; onDeleteDoc(doc) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WordFormattingRibbon(
    docData: WordDocumentData,
    stats: WordDocumentStats,
    activeParagraph: WordParagraph,
    activeCursorStyle: WordTextSpan,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    canDeleteParagraph: Boolean,
    hasActiveClipboard: Boolean,
    onSelectFont: (WordFontOption) -> Unit,
    onChangeFontSize: (Float) -> Unit,
    onToggleBold: () -> Unit,
    onToggleItalic: () -> Unit,
    onToggleUnderline: () -> Unit,
    onToggleStrike: () -> Unit,
    onSelectTextColor: (Int) -> Unit,
    onSelectHighlightColor: (Int?) -> Unit,
    onSelectParagraphStyle: (WordParagraphStyle) -> Unit,
    onSelectAlignment: (WordTextAlign) -> Unit,
    onSelectListType: (WordListType) -> Unit,
    onAdjustIndent: (Int) -> Unit,
    onSelectLineSpacing: (Float) -> Unit,
    onMoveParagraph: (Int) -> Unit,
    onDeleteParagraph: () -> Unit,
    onPasteClipboard: () -> Unit,
    onInsertPhoto: () -> Unit,
    onInsertTable: () -> Unit,
    onInsertChecklist: () -> Unit,
    onInsertQuote: () -> Unit,
    onInsertDivider: () -> Unit,
    onInsertPageBreak: () -> Unit,
    onSelectPageSize: (WordPageSize) -> Unit,
    onSelectPaperTheme: (WordPaperTheme) -> Unit,
    onSelectMargins: (WordMarginPreset) -> Unit,
    onAdjustZoom: (Float) -> Unit,
    onTogglePageNumbers: (Boolean) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var isCollapsed by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = 12.dp,
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.38f)),
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .imePadding()
            .testTag("word_formatting_ribbon")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Top Ribbon Tab Row (Text | Paragraph | Insert | Page) + Collapse Pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val tabs = listOf("Text", "Paragraph", "Insert", "Page")
                tabs.forEachIndexed { idx, title ->
                    val selected = selectedTab == idx && !isCollapsed
                    Surface(
                        onClick = {
                            if (selectedTab == idx && !isCollapsed) {
                                isCollapsed = true
                            } else {
                                selectedTab = idx
                                isCollapsed = false
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("word_ribbon_tab_${title.lowercase()}")
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
                        )
                    }
                }
                IconButton(
                    onClick = { isCollapsed = !isCollapsed },
                    modifier = Modifier.size(34.dp).testTag("word_ribbon_collapse_button")
                ) {
                    Icon(
                        imageVector = if (isCollapsed) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = if (isCollapsed) "Expand toolbar" else "Collapse toolbar",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (!isCollapsed) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                when (selectedTab) {
                    // TAB 0: TYPOGRAPHY, FONTS, BOLD/ITALIC/UNDERLINE/STRIKE, COLORS & HIGHLIGHTS
                    0 -> {
                        val effectiveSize = activeCursorStyle.fontSizeSp ?: activeParagraph.style.defaultSizeSp
                        val effectiveFont = activeCursorStyle.fontFamily ?: docData.defaultFont
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // 9 Bundled Google Fonts Picker
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                contentPadding = PaddingValues(horizontal = 2.dp)
                            ) {
                                items(WordFontOption.entries) { fontOpt ->
                                    val isSel = effectiveFont == fontOpt
                                    Surface(
                                        onClick = { onSelectFont(fontOpt) },
                                        shape = RoundedCornerShape(9.dp),
                                        color = if (isSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                        border = if (isSel) BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary) else null
                                    ) {
                                        Text(
                                            text = fontOpt.displayName,
                                            fontFamily = fontOpt.composeFontFamily(),
                                            fontSize = 12.sp,
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSel) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }

                            // B / I / U / S + Size - / +
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                item {
                                    RibbonToggleIcon(
                                        icon = Icons.Default.FormatBold,
                                        label = "Bold",
                                        selected = activeCursorStyle.isBold,
                                        onClick = onToggleBold,
                                        testTag = "word_fmt_bold"
                                    )
                                }
                                item {
                                    RibbonToggleIcon(
                                        icon = Icons.Default.FormatItalic,
                                        label = "Italic",
                                        selected = activeCursorStyle.isItalic,
                                        onClick = onToggleItalic,
                                        testTag = "word_fmt_italic"
                                    )
                                }
                                item {
                                    RibbonToggleIcon(
                                        icon = Icons.Default.FormatUnderlined,
                                        label = "Underline",
                                        selected = activeCursorStyle.isUnderline,
                                        onClick = onToggleUnderline,
                                        testTag = "word_fmt_underline"
                                    )
                                }
                                item {
                                    RibbonToggleIcon(
                                        icon = Icons.Default.FormatStrikethrough,
                                        label = "Strikethrough",
                                        selected = activeCursorStyle.isStrikethrough,
                                        onClick = onToggleStrike,
                                        testTag = "word_fmt_strike"
                                    )
                                }
                                item {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = "A-",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier
                                                    .clickable { onChangeFontSize((effectiveSize - 1f).coerceIn(8f, 44f)) }
                                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                                            )
                                            Text(
                                                text = "${effectiveSize.toInt()}pt",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = "A+",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier
                                                    .clickable { onChangeFontSize((effectiveSize + 1f).coerceIn(8f, 44f)) }
                                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Ink Color Swatches + Highlighter Swatches
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                item {
                                    Text(
                                        text = "Ink",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                items(WORD_INK_SWATCHES) { c ->
                                    val argb = c.toArgb()
                                    val selected = activeCursorStyle.colorArgb == argb
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(c)
                                            .border(
                                                width = if (selected) 2.5.dp else 1.dp,
                                                color = if (selected) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.5f),
                                                shape = CircleShape
                                            )
                                            .clickable { onSelectTextColor(argb) }
                                    )
                                }
                                item {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Mark",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                items(WORD_HIGHLIGHT_SWATCHES) { hiColor ->
                                    val argb = hiColor?.toArgb()
                                    val selected = activeCursorStyle.highlightArgb == argb
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(hiColor ?: MaterialTheme.colorScheme.surfaceVariant)
                                            .border(
                                                width = if (selected) 2.2.dp else 1.dp,
                                                color = if (selected) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.5f),
                                                shape = RoundedCornerShape(6.dp)
                                            )
                                            .clickable { onSelectHighlightColor(argb) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (hiColor == null) {
                                            Icon(
                                                Icons.Default.Close,
                                                contentDescription = "Clear highlight",
                                                modifier = Modifier.size(13.dp),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // TAB 1: PARAGRAPH STYLES, ALIGNMENT, LISTS, INDENT, LINE SPACING, BLOCK ORDER
                    1 -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(WordParagraphStyle.entries) { styleOpt ->
                                    val isSel = activeParagraph.style == styleOpt
                                    FilterChip(
                                        selected = isSel,
                                        onClick = { onSelectParagraphStyle(styleOpt) },
                                        label = { Text(styleOpt.displayName, maxLines = 1, softWrap = false) }
                                    )
                                }
                            }

                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                item {
                                    RibbonToggleIcon(
                                        icon = Icons.AutoMirrored.Filled.FormatAlignLeft,
                                        label = "Align Left",
                                        selected = activeParagraph.alignment == WordTextAlign.LEFT,
                                        onClick = { onSelectAlignment(WordTextAlign.LEFT) }
                                    )
                                }
                                item {
                                    RibbonToggleIcon(
                                        icon = Icons.Default.FormatAlignCenter,
                                        label = "Align Center",
                                        selected = activeParagraph.alignment == WordTextAlign.CENTER,
                                        onClick = { onSelectAlignment(WordTextAlign.CENTER) }
                                    )
                                }
                                item {
                                    RibbonToggleIcon(
                                        icon = Icons.AutoMirrored.Filled.FormatAlignRight,
                                        label = "Align Right",
                                        selected = activeParagraph.alignment == WordTextAlign.RIGHT,
                                        onClick = { onSelectAlignment(WordTextAlign.RIGHT) }
                                    )
                                }
                                item {
                                    RibbonToggleIcon(
                                        icon = Icons.Default.FormatAlignJustify,
                                        label = "Justify",
                                        selected = activeParagraph.alignment == WordTextAlign.JUSTIFY,
                                        onClick = { onSelectAlignment(WordTextAlign.JUSTIFY) }
                                    )
                                }
                                item {
                                    RibbonToggleIcon(
                                        icon = Icons.AutoMirrored.Filled.FormatListBulleted,
                                        label = "Bullet List",
                                        selected = activeParagraph.listType == WordListType.BULLET,
                                        onClick = {
                                            onSelectListType(
                                                if (activeParagraph.listType == WordListType.BULLET) WordListType.NONE else WordListType.BULLET
                                            )
                                        }
                                    )
                                }
                                item {
                                    RibbonToggleIcon(
                                        icon = Icons.Default.FormatListNumbered,
                                        label = "Numbered List",
                                        selected = activeParagraph.listType == WordListType.NUMBERED,
                                        onClick = {
                                            onSelectListType(
                                                if (activeParagraph.listType == WordListType.NUMBERED) WordListType.NONE else WordListType.NUMBERED
                                            )
                                        }
                                    )
                                }
                                item {
                                    RibbonToggleIcon(
                                        icon = Icons.Default.CheckBox,
                                        label = "Checklist",
                                        selected = activeParagraph.listType == WordListType.CHECKBOX,
                                        onClick = {
                                            onSelectListType(
                                                if (activeParagraph.listType == WordListType.CHECKBOX) WordListType.NONE else WordListType.CHECKBOX
                                            )
                                        }
                                    )
                                }
                            }

                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                item {
                                    RibbonToggleIcon(
                                        icon = Icons.AutoMirrored.Filled.FormatIndentDecrease,
                                        label = "Decrease Indent",
                                        selected = false,
                                        onClick = { onAdjustIndent(-1) }
                                    )
                                }
                                item {
                                    RibbonToggleIcon(
                                        icon = Icons.AutoMirrored.Filled.FormatIndentIncrease,
                                        label = "Increase Indent",
                                        selected = false,
                                        onClick = { onAdjustIndent(1) }
                                    )
                                }
                                items(listOf(1.0f, 1.25f, 1.5f, 2.0f)) { mult ->
                                    val sel = kotlin.math.abs(activeParagraph.lineSpacingMult - mult) < 0.06f
                                    FilterChip(
                                        selected = sel,
                                        onClick = { onSelectLineSpacing(mult) },
                                        label = { Text("${mult}x", maxLines = 1, softWrap = false) }
                                    )
                                }
                                item {
                                    IconButton(
                                        onClick = { onMoveParagraph(-1) },
                                        enabled = canMoveUp,
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(Icons.Default.ArrowUpward, contentDescription = "Move Up", modifier = Modifier.size(18.dp))
                                    }
                                }
                                item {
                                    IconButton(
                                        onClick = { onMoveParagraph(1) },
                                        enabled = canMoveDown,
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(Icons.Default.ArrowDownward, contentDescription = "Move Down", modifier = Modifier.size(18.dp))
                                    }
                                }
                                item {
                                    IconButton(
                                        onClick = onDeleteParagraph,
                                        enabled = canDeleteParagraph,
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.DeleteOutline,
                                            contentDescription = "Delete block",
                                            tint = if (canDeleteParagraph) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // TAB 2: INSERT OBJECTS (CLIPBOARD TEXT/SCREENSHOT, PHOTO, TABLE, CHECKLIST, QUOTE, RULE, PAGE BREAK)
                    2 -> {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item {
                                WordInsertTile(
                                    icon = Icons.Default.ContentPaste,
                                    label = if (hasActiveClipboard) "Paste PDF Clip" else "Paste Text",
                                    highlighted = hasActiveClipboard,
                                    onClick = onPasteClipboard,
                                    testTag = "word_insert_paste_clip"
                                )
                            }
                            item {
                                WordInsertTile(
                                    icon = Icons.Default.Image,
                                    label = "Photo",
                                    highlighted = false,
                                    onClick = onInsertPhoto,
                                    testTag = "word_insert_photo"
                                )
                            }
                            item {
                                WordInsertTile(
                                    icon = Icons.Default.TableChart,
                                    label = "3×3 Table",
                                    highlighted = false,
                                    onClick = onInsertTable,
                                    testTag = "word_insert_table"
                                )
                            }
                            item {
                                WordInsertTile(
                                    icon = Icons.Default.CheckBox,
                                    label = "Checklist",
                                    highlighted = false,
                                    onClick = onInsertChecklist,
                                    testTag = "word_insert_checklist"
                                )
                            }
                            item {
                                WordInsertTile(
                                    icon = Icons.Default.FormatQuote,
                                    label = "Quote",
                                    highlighted = false,
                                    onClick = onInsertQuote,
                                    testTag = "word_insert_quote"
                                )
                            }
                            item {
                                WordInsertTile(
                                    icon = Icons.Default.HorizontalRule,
                                    label = "Divider",
                                    highlighted = false,
                                    onClick = onInsertDivider,
                                    testTag = "word_insert_divider"
                                )
                            }
                            item {
                                WordInsertTile(
                                    icon = Icons.Default.InsertPageBreak,
                                    label = "Page Break",
                                    highlighted = false,
                                    onClick = onInsertPageBreak,
                                    testTag = "word_insert_page_break"
                                )
                            }
                        }
                    }

                    // TAB 3: PAGE LAYOUT, PAPER THEME, MARGINS, ZOOM, STATS
                    else -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                items(WordPaperTheme.entries) { theme ->
                                    val selected = docData.paperTheme == theme
                                    Surface(
                                        onClick = { onSelectPaperTheme(theme) },
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color(theme.pageColorArgb),
                                        border = BorderStroke(
                                            width = if (selected) 2.2.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.5f)
                                        )
                                    ) {
                                        Text(
                                            text = theme.displayName,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(theme.defaultTextColorArgb),
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }

                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                items(WordPageSize.entries) { sz ->
                                    FilterChip(
                                        selected = docData.pageSize == sz,
                                        onClick = { onSelectPageSize(sz) },
                                        label = { Text(sz.displayName, maxLines = 1, softWrap = false) }
                                    )
                                }
                                items(WordMarginPreset.entries) { m ->
                                    FilterChip(
                                        selected = docData.marginPreset == m,
                                        onClick = { onSelectMargins(m) },
                                        label = { Text("${m.displayName} Margin", maxLines = 1, softWrap = false) }
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "${stats.wordCount}w • ${stats.charCount}c • ~${stats.estimatedPages}P",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(9.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = "−",
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier
                                                    .clickable { onAdjustZoom((docData.zoomScale - 0.1f).coerceIn(0.75f, 1.5f)) }
                                                    .padding(horizontal = 9.dp, vertical = 4.dp)
                                            )
                                            Text(
                                                text = "${(docData.zoomScale * 100).toInt()}%",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "+",
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier
                                                    .clickable { onAdjustZoom((docData.zoomScale + 0.1f).coerceIn(0.75f, 1.5f)) }
                                                    .padding(horizontal = 9.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "Page #",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                        Switch(
                                            checked = docData.showPageNumbers,
                                            onCheckedChange = onTogglePageNumbers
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
}

@Composable
private fun RibbonToggleIcon(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String? = null
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(9.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = if (testTag != null) Modifier.size(36.dp).testTag(testTag) else Modifier.size(36.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(imageVector = icon, contentDescription = label, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun WordInsertTile(
    icon: ImageVector,
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (highlighted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        contentColor = if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        border = if (highlighted) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(imageVector = icon, contentDescription = label, modifier = Modifier.size(19.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

private fun formatWordShortDate(ms: Long): String {
    return runCatching {
        SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(ms))
    }.getOrDefault("")
}
