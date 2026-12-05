package com.example.ui.screens

import android.graphics.Paint
import android.graphics.Path
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Approval
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerticalSplit
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.FindReplace
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatStrikethrough
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.example.R
import com.example.core.database.AnnotationEntity
import com.example.core.database.AnnotationToolType
import com.example.core.database.NormalizedPoint
import com.example.core.database.PdfRenderQuality
import com.example.core.database.PencilGrade
import com.example.core.database.RefreshRateMode
import com.example.core.database.SavedSignatureEntity
import com.example.core.database.StampFrameShape
import com.example.core.database.StampPayload
import com.example.core.database.StampStyle
import com.example.core.database.StickyNotePayload
import com.example.core.database.StickyNoteShape
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import com.example.core.database.TextEditAlignment
import com.example.core.database.TextEditFontFamily
import com.example.core.database.TextEditPayload
import com.example.core.database.UserSettingsState
import com.example.core.database.WordStyleOverride
import com.example.editor.AssetKind
import com.example.editor.TransparentAssetProcessor
import com.example.pdf.engine.PositionedTextLine
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min

data class PendingTextLineEdit(
    val existingAnnotationId: Long? = null,
    val leftNorm: Float,
    val topNorm: Float,
    val rightNorm: Float,
    val bottomNorm: Float,
    val initialText: String,
    val fontSizePt: Float,
    val fontFamily: TextEditFontFamily,
    val isBold: Boolean,
    val isItalic: Boolean,
    val textColorArgb: Int,
    val bgColorArgb: Int,
    val originalFontHint: String,
    val alignment: TextEditAlignment = TextEditAlignment.LEFT,
    val isUnderline: Boolean = false,
    val isStrikethrough: Boolean = false,
    val letterSpacingEm: Float = 0f,
    val lineSpacingMult: Float = 1.08f,
    val offsetXNorm: Float = 0f,
    val offsetYNorm: Float = 0f,
    val widthExpandNorm: Float = 0f,
    val bgFeatherPad: Float = 1.0f,
    val highlightColorArgb: Int = 0,
    val wordStyles: List<WordStyleOverride> = emptyList(),
    val isRichTextBox: Boolean = false,
    val targetPageIndex: Int? = null
)

data class TextEditSaveResult(
    val existingAnnotationId: Long?,
    val payload: TextEditPayload,
    val fontSizePt: Float,
    val inkColorArgb: Int
)

/**
 * Pro In-Place Bangla & English PDF Text Line / Word Editor Dialog.
 * Includes Live WYSIWYG Preview, Word Find & Replace, Bangla Quick-Assist, Typography Match,
 * Alignment, Underline/Strike, Fine Position Nudge, and Auto-Matched Paper Blend.
 */
@Composable
fun InPlaceTextEditDialog(
    initial: PendingTextLineEdit,
    onSave: (TextEditSaveResult) -> Unit,
    onDeleteExisting: ((Long) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var text by remember(initial) { mutableStateOf(initial.initialText) }
    var fontFamily by remember(initial) { mutableStateOf(initial.fontFamily) }
    var isBold by remember(initial) { mutableStateOf(initial.isBold) }
    var isItalic by remember(initial) { mutableStateOf(initial.isItalic) }
    var isUnderline by remember(initial) { mutableStateOf(initial.isUnderline) }
    var isStrike by remember(initial) { mutableStateOf(initial.isStrikethrough) }
    var alignment by remember(initial) { mutableStateOf(initial.alignment) }
    var fontSize by remember(initial) { mutableFloatStateOf(initial.fontSizePt.coerceIn(6f, 48f)) }
    var inkColor by remember(initial) { mutableIntStateOf(initial.textColorArgb) }
    var bgColor by remember(initial) { mutableIntStateOf(initial.bgColorArgb) }
    var letterSpacingEm by remember(initial) { mutableFloatStateOf(initial.letterSpacingEm) }
    var lineSpacingMult by remember(initial) { mutableFloatStateOf(initial.lineSpacingMult) }
    var offsetXNorm by remember(initial) { mutableFloatStateOf(initial.offsetXNorm) }
    var offsetYNorm by remember(initial) { mutableFloatStateOf(initial.offsetYNorm) }
    var widthExpandNorm by remember(initial) { mutableFloatStateOf(initial.widthExpandNorm) }
    var bgFeatherPad by remember(initial) { mutableFloatStateOf(initial.bgFeatherPad) }
    var highlightColor by remember(initial) { mutableIntStateOf(initial.highlightColorArgb) }
    var wordStylesMap by remember(initial) {
        mutableStateOf(initial.wordStyles.associateBy { it.wordIndex })
    }
    // null = edit whole line/sentence; non-null = edit exact tapped word!
    var selectedWordIndex by remember(initial) { mutableStateOf<Int?>(null) }

    var showFindReplace by remember { mutableStateOf(false) }
    var findWord by remember { mutableStateOf("") }
    var replaceWord by remember { mutableStateOf("") }
    var showFineAdjust by remember { mutableStateOf(false) }

    val wordTokens = remember(text) {
        Regex("\\S+").findAll(text).toList()
    }
    val safeSelectedWordIndex = selectedWordIndex?.takeIf { it in wordTokens.indices }

    fun updateSelectedWord(transform: (WordStyleOverride) -> WordStyleOverride) {
        val idx = safeSelectedWordIndex ?: return
        val existing = wordStylesMap[idx] ?: WordStyleOverride(wordIndex = idx)
        val updated = transform(existing)
        wordStylesMap = if (updated.isEmpty()) {
            wordStylesMap - idx
        } else {
            wordStylesMap + (idx to updated)
        }
    }

    val activeWordOverride = safeSelectedWordIndex?.let { wordStylesMap[it] }
    val effectiveBold = activeWordOverride?.isBold ?: isBold
    val effectiveItalic = activeWordOverride?.isItalic ?: isItalic
    val effectiveInkColor = activeWordOverride?.inkColorArgb ?: inkColor
    val effectiveWordOrLineHighlight = if (safeSelectedWordIndex != null) {
        activeWordOverride?.bgColorArgb ?: 0
    } else {
        highlightColor
    }
    val effectiveWordScale = activeWordOverride?.sizeScale ?: 1.0f

    val containsBengali = remember(text, fontFamily) {
        text.any { it in '\u0980'..'\u09FF' } ||
            fontFamily == TextEditFontFamily.BENGALI_SANS ||
            fontFamily == TextEditFontFamily.BENGALI_SERIF
    }

    val previewFontFamily = remember(fontFamily, containsBengali) {
        when (fontFamily) {
            TextEditFontFamily.BENGALI_SANS -> FontFamily(Font(R.font.noto_sans_bengali))
            TextEditFontFamily.BENGALI_SERIF -> FontFamily(Font(R.font.noto_serif_bengali))
            TextEditFontFamily.ENGLISH_SERIF -> FontFamily(Font(R.font.playfair_display))
            TextEditFontFamily.ENGLISH_SANS -> FontFamily(Font(R.font.plus_jakarta_sans))
            TextEditFontFamily.MONO -> FontFamily(Font(R.font.jetbrains_mono))
            TextEditFontFamily.MATCH_AUTO -> {
                if (containsBengali) FontFamily(Font(R.font.noto_sans_bengali))
                else FontFamily(Font(R.font.plus_jakarta_sans))
            }
        }
    }

    val inkPalette = listOf(
        initial.textColorArgb,
        0xFF111827.toInt(),
        0xFF1E3A8A.toInt(),
        0xFF2563EB.toInt(),
        0xFFDC2626.toInt(),
        0xFFEA580C.toInt(),
        0xFF15803D.toInt(),
        0xFF0D9488.toInt(),
        0xFF7C3AED.toInt(),
        0xFFDB2777.toInt(),
        0xFFB45309.toInt(),
        0xFFFFFFFF.toInt()
    ).distinct()

    val highlightPalette = listOf(
        0x00000000,            // None
        0x77FDE047,            // Luminous Yellow
        0x7786EFAC,            // Fresh Mint Green
        0x777DD3FC,            // Sky Cyan
        0x77FDA4AF,            // Soft Rose Pink
        0x77FDBA74,            // Warm Peach Amber
        0x77D8B4FE,            // Soft Lavender
        0x77BEF264,            // Lime Glow
        0x99F59E0B.toInt(),    // Gold Highlight
        0x9938BDF8.toInt()     // Vivid Ice Blue
    )

    val bgPalette = listOf(
        initial.bgColorArgb,
        0x00000000,
        0xFFFFFFFF.toInt(),
        0xFFFDF8EE.toInt(),
        0xFFFEF3C7.toInt(),
        0xFFDCFCE7.toInt(),
        0xFFEFF6FF.toInt(),
        0xFFDBEAFE.toInt(),
        0xFFFCE7F3.toInt(),
        0xFFF3E8FF.toInt(),
        0xFF1E293B.toInt()
    ).distinct()

    val banglaQuickSymbols = remember {
        listOf("।", "—", "‘", "’", "“", "”", "৳", "ঃ", "ং", "ঁ", "০", "১", "২", "৩", "৪", "৫", "৬", "৭", "৮", "৯")
    }

    FolioBottomModalPlate(
        onDismissRequest = onDismiss,
        title = if (initial.existingAnnotationId != null) "Edit PDF Patch" else "PDF Text Editor",
        subtitle = if (initial.existingAnnotationId != null) "Fine-tune text & word styling" else "Format & place text on page",
        icon = Icons.Default.TextFields,
        trailingHeaderContent = {
            IconButton(
                onClick = { showFindReplace = !showFindReplace },
                modifier = Modifier.size(34.dp).testTag("toggle_find_replace_word")
            ) {
                Icon(
                    imageVector = Icons.Default.FindReplace,
                    contentDescription = "Find & replace word",
                    tint = if (showFindReplace) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        },
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (initial.existingAnnotationId != null && onDeleteExisting != null) {
                    TextButton(onClick = { onDeleteExisting(initial.existingAnnotationId) }) {
                        Text("Remove", color = MaterialTheme.colorScheme.error, maxLines = 1, softWrap = false)
                    }
                }
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel", maxLines = 1, softWrap = false)
                }
                Button(
                    onClick = {
                        val payload = TextEditPayload(
                            editedText = text,
                            fontFamily = fontFamily,
                            isBold = isBold,
                            isItalic = isItalic,
                            bgColorArgb = bgColor,
                            originalFontHint = initial.originalFontHint,
                            alignment = alignment,
                            isUnderline = isUnderline,
                            isStrikethrough = isStrike,
                            letterSpacingEm = letterSpacingEm,
                            lineSpacingMult = lineSpacingMult,
                            offsetXNorm = offsetXNorm,
                            offsetYNorm = offsetYNorm,
                            widthExpandNorm = widthExpandNorm,
                            bgFeatherPad = bgFeatherPad,
                            highlightColorArgb = highlightColor,
                            wordStyles = wordStylesMap.values.filter { !it.isEmpty() }.sortedBy { it.wordIndex }
                        )
                        onSave(
                            TextEditSaveResult(
                                existingAnnotationId = initial.existingAnnotationId,
                                payload = payload,
                                fontSizePt = fontSize,
                                inkColorArgb = inkColor
                            )
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1.3f).testTag("inplace_text_edit_confirm")
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Apply Edit", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                }
            }
        }
    ) {
                // Live WYSIWYG Preview Box with Exact Per-Word & Whole-Line Rich Styling!
                val previewAnnotated = remember(
                    text, isBold, isItalic, fontSize, inkColor, highlightColor, wordStylesMap, wordTokens
                ) {
                    val baseSize = fontSize.coerceIn(11f, 22f)
                    buildAnnotatedString {
                        append(text.ifBlank { "Preview appears here…" })
                        if (text.isNotBlank()) {
                            if (highlightColor != 0) {
                                addStyle(SpanStyle(background = Color(highlightColor)), 0, text.length)
                            }
                            for ((idx, match) in wordTokens.withIndex()) {
                                val ws = wordStylesMap[idx] ?: continue
                                val st = match.range.first
                                val en = (match.range.last + 1).coerceAtMost(text.length)
                                if (st < en) {
                                    addStyle(
                                        SpanStyle(
                                            fontWeight = when (ws.isBold) {
                                                true -> FontWeight.Bold
                                                false -> FontWeight.Normal
                                                null -> null
                                            },
                                            fontStyle = when (ws.isItalic) {
                                                true -> FontStyle.Italic
                                                false -> FontStyle.Normal
                                                null -> null
                                            },
                                            fontSize = if (kotlin.math.abs(ws.sizeScale - 1f) >= 0.02f) {
                                                (baseSize * ws.sizeScale).coerceIn(8f, 30f).sp
                                            } else {
                                                androidx.compose.ui.unit.TextUnit.Unspecified
                                            },
                                            color = ws.inkColorArgb?.let { Color(it) } ?: Color.Unspecified,
                                            background = ws.bgColorArgb?.takeIf { it != 0 }?.let { Color(it) } ?: Color.Unspecified
                                        ),
                                        st,
                                        en
                                    )
                                }
                            }
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (bgColor == 0) MaterialTheme.colorScheme.surfaceVariant else Color(bgColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                ) {
                    Text(
                        text = previewAnnotated,
                        fontFamily = previewFontFamily,
                        fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
                        fontStyle = if (isItalic) FontStyle.Italic else FontStyle.Normal,
                        fontSize = fontSize.coerceIn(11f, 22f).sp,
                        letterSpacing = (letterSpacingEm * 10f).sp,
                        lineHeight = (fontSize.coerceIn(11f, 22f) * lineSpacingMult).sp,
                        textDecoration = when {
                            isUnderline && isStrike -> TextDecoration.combine(listOf(TextDecoration.Underline, TextDecoration.LineThrough))
                            isUnderline -> TextDecoration.Underline
                            isStrike -> TextDecoration.LineThrough
                            else -> TextDecoration.None
                        },
                        textAlign = when (alignment) {
                            TextEditAlignment.CENTER -> TextAlign.Center
                            TextEditAlignment.RIGHT -> TextAlign.End
                            TextEditAlignment.LEFT -> TextAlign.Start
                        },
                        color = Color(inkColor),
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }

                // Optional Quick Word Find & Replace Bar (great for rapid Bangla/English spelling fixes!)
                AnimatedVisibility(visible = showFindReplace) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(
                                    value = findWord,
                                    onValueChange = { findWord = it },
                                    placeholder = { Text("Find word", style = MaterialTheme.typography.labelSmall) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = replaceWord,
                                    onValueChange = { replaceWord = it },
                                    placeholder = { Text("Replace", style = MaterialTheme.typography.labelSmall) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Button(
                                    onClick = {
                                        if (findWord.isNotEmpty()) {
                                            text = text.replace(findWord, replaceWord)
                                            findWord = ""
                                            replaceWord = ""
                                        }
                                    },
                                    enabled = findWord.isNotEmpty(),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    Text("Replace Word", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }

                // Main Bangla / English Editable Input
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Edit Bangla / English text", maxLines = 1, softWrap = false) },
                    minLines = 2,
                    maxLines = 5,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("inplace_text_edit_input")
                )

                // Quick Bangla Punctuation & Digit Assist Bar
                if (containsBengali) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        items(banglaQuickSymbols) { sym ->
                            Surface(
                                onClick = { text += sym },
                                shape = RoundedCornerShape(7.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            ) {
                                Text(
                                    text = sym,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                // Interactive Word / Whole-Line Target Selector (Style Whole Sentence OR Any Individual Word!)
                if (wordTokens.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (safeSelectedWordIndex == null) {
                                "Styling: Whole Line (tap word to target)"
                            } else {
                                "Styling Word: \"${wordTokens[safeSelectedWordIndex].value}\""
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (wordStylesMap.isNotEmpty()) {
                            TextButton(
                                onClick = {
                                    wordStylesMap = emptyMap()
                                    selectedWordIndex = null
                                },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                            ) {
                                Text("Reset Words", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        item {
                            FilterChip(
                                selected = safeSelectedWordIndex == null,
                                onClick = { selectedWordIndex = null },
                                label = { Text("All Line", maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("target_whole_line_chip")
                            )
                        }
                        itemsIndexed(wordTokens) { idx, token ->
                            val isSel = safeSelectedWordIndex == idx
                            val hasCustomStyle = wordStylesMap.containsKey(idx)
                            FilterChip(
                                selected = isSel,
                                onClick = { selectedWordIndex = if (isSel) null else idx },
                                label = {
                                    Text(
                                        text = if (hasCustomStyle) "${token.value} •" else token.value,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            )
                        }
                    }
                }

                // Font Family Selector (Bangla Sans / Bangla Serif / Serif / Sans / Mono)
                Text("Typography Match", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(TextEditFontFamily.entries) { fam ->
                        FilterChip(
                            selected = fontFamily == fam,
                            onClick = { fontFamily = fam },
                            label = { Text(fam.displayName, maxLines = 1, softWrap = false) }
                        )
                    }
                }

                // Style & Alignment Compact Strip (Applies to Whole Line OR Selected Word!)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = effectiveBold,
                            onClick = {
                                if (safeSelectedWordIndex != null) {
                                    updateSelectedWord { it.copy(isBold = !effectiveBold) }
                                } else {
                                    isBold = !isBold
                                }
                            },
                            label = { Text("B", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) },
                            leadingIcon = { Icon(Icons.Default.FormatBold, contentDescription = "Bold", modifier = Modifier.size(16.dp)) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = effectiveItalic,
                            onClick = {
                                if (safeSelectedWordIndex != null) {
                                    updateSelectedWord { it.copy(isItalic = !effectiveItalic) }
                                } else {
                                    isItalic = !isItalic
                                }
                            },
                            label = { Text("I", fontStyle = FontStyle.Italic, maxLines = 1, softWrap = false) },
                            leadingIcon = { Icon(Icons.Default.FormatItalic, contentDescription = "Italic", modifier = Modifier.size(16.dp)) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = isUnderline,
                            onClick = { isUnderline = !isUnderline },
                            label = { Text("U", textDecoration = TextDecoration.Underline, maxLines = 1, softWrap = false) },
                            leadingIcon = { Icon(Icons.Default.FormatUnderlined, contentDescription = "Underline", modifier = Modifier.size(16.dp)) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = isStrike,
                            onClick = { isStrike = !isStrike },
                            label = { Text("S", textDecoration = TextDecoration.LineThrough, maxLines = 1, softWrap = false) },
                            leadingIcon = { Icon(Icons.Default.FormatStrikethrough, contentDescription = "Strikethrough", modifier = Modifier.size(16.dp)) }
                        )
                    }
                    items(TextEditAlignment.entries) { alignOpt ->
                        val alignIcon = when (alignOpt) {
                            TextEditAlignment.LEFT -> Icons.AutoMirrored.Filled.FormatAlignLeft
                            TextEditAlignment.CENTER -> Icons.Default.FormatAlignCenter
                            TextEditAlignment.RIGHT -> Icons.AutoMirrored.Filled.FormatAlignRight
                        }
                        FilterChip(
                            selected = alignment == alignOpt,
                            onClick = { alignment = alignOpt },
                            label = { Text(alignOpt.displayName, maxLines = 1, softWrap = false) },
                            leadingIcon = { Icon(alignIcon, contentDescription = alignOpt.displayName, modifier = Modifier.size(15.dp)) }
                        )
                    }
                }

                // Precision Font Size Stepper + Slider (Whole Line pt OR Selected Word Big/Small scale!)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (safeSelectedWordIndex != null) {
                        Text(
                            text = "${(effectiveWordScale * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.width(42.dp)
                        )
                        IconButton(
                            onClick = { updateSelectedWord { it.copy(sizeScale = (it.sizeScale - 0.12f).coerceAtLeast(0.6f)) } },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = "Smaller word", modifier = Modifier.size(16.dp))
                        }
                        Slider(
                            value = effectiveWordScale,
                            onValueChange = { sc -> updateSelectedWord { it.copy(sizeScale = sc) } },
                            valueRange = 0.6f..2.2f,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { updateSelectedWord { it.copy(sizeScale = (it.sizeScale + 0.12f).coerceAtMost(2.2f)) } },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Larger word", modifier = Modifier.size(16.dp))
                        }
                    } else {
                        Text(
                            text = "${fontSize.toInt()}pt",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.width(42.dp)
                        )
                        IconButton(
                            onClick = { fontSize = (fontSize - 1f).coerceAtLeast(6f) },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = "Smaller font", modifier = Modifier.size(16.dp))
                        }
                        Slider(
                            value = fontSize,
                            onValueChange = { fontSize = it },
                            valueRange = 6f..48f,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { fontSize = (fontSize + 1f).coerceAtMost(48f) },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Larger font", modifier = Modifier.size(16.dp))
                        }
                    }
                }

                // Ink Color Swatches (Whole Line OR Selected Word!)
                Text(
                    text = if (safeSelectedWordIndex != null) "Selected Word Ink Color" else "Text Ink Color",
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    softWrap = false
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(inkPalette) { col ->
                        val selected = effectiveInkColor == col
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color(col))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else Color.Gray,
                                    shape = CircleShape
                                )
                                .clickable {
                                    if (safeSelectedWordIndex != null) {
                                        updateSelectedWord { it.copy(inkColorArgb = col) }
                                    } else {
                                        inkColor = col
                                    }
                                }
                        )
                    }
                }

                // Word / Sentence Highlight Color Swatches
                Text(
                    text = if (safeSelectedWordIndex != null) "Selected Word Highlight / Bg" else "Line / Sentence Highlight Color",
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    softWrap = false
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(highlightPalette) { col ->
                        val selected = effectiveWordOrLineHighlight == col
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(if (col == 0) Color.LightGray.copy(alpha = 0.25f) else Color(col))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else Color.Gray,
                                    shape = CircleShape
                                )
                                .clickable {
                                    if (safeSelectedWordIndex != null) {
                                        updateSelectedWord { it.copy(bgColorArgb = if (col == 0) null else col) }
                                    } else {
                                        highlightColor = col
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (col == 0) {
                                Text("∅", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                // Background Patch / Sentence Box Background Color
                Text("Sentence / Patch Background Color", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(bgPalette) { col ->
                        val selected = bgColor == col
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(if (col == 0) Color.LightGray.copy(alpha = 0.25f) else Color(col))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else Color.Gray,
                                    shape = CircleShape
                                )
                                .clickable { bgColor = col },
                            contentAlignment = Alignment.Center
                        ) {
                            if (col == 0) {
                                Text("∅", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                // Collapsible Fine Position, Spacing & Box-Width Controls
                Surface(
                    onClick = { showFineAdjust = !showFineAdjust },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Fine Position, Spacing & Width",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Text(
                            text = if (showFineAdjust) "Hide" else "Adjust",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                AnimatedVisibility(visible = showFineAdjust) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        // Position Nudge Buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Nudge", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                IconButton(onClick = { offsetXNorm = (offsetXNorm - 0.005f).coerceAtLeast(-0.10f) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "Move left", modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { offsetXNorm = (offsetXNorm + 0.005f).coerceAtMost(0.10f) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Default.KeyboardArrowRight, contentDescription = "Move right", modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { offsetYNorm = (offsetYNorm - 0.004f).coerceAtLeast(-0.10f) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Default.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(16.dp))
                                }
                                IconButton(onClick = { offsetYNorm = (offsetYNorm + 0.004f).coerceAtMost(0.10f) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Default.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(16.dp))
                                }
                                TextButton(
                                    onClick = {
                                        offsetXNorm = 0f
                                        offsetYNorm = 0f
                                        widthExpandNorm = 0f
                                        letterSpacingEm = 0f
                                        lineSpacingMult = 1.08f
                                        bgFeatherPad = 1.0f
                                    },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text("Reset", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                                }
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Track", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(52.dp), maxLines = 1, softWrap = false)
                            Slider(value = letterSpacingEm, onValueChange = { letterSpacingEm = it }, valueRange = -0.04f..0.22f, modifier = Modifier.weight(1f))
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Box W", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(52.dp), maxLines = 1, softWrap = false)
                            Slider(value = widthExpandNorm, onValueChange = { widthExpandNorm = it }, valueRange = -0.05f..0.40f, modifier = Modifier.weight(1f))
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Mask", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(52.dp), maxLines = 1, softWrap = false)
                            Slider(value = bgFeatherPad, onValueChange = { bgFeatherPad = it }, valueRange = 0.5f..2.2f, modifier = Modifier.weight(1f))
                        }
                    }
                }
    }
}

/**
 * Pick any detected Bangla or English text line on the current PDF page for exact word editing,
 * with live search filter and script badges.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PageTextLinesPickerSheet(
    lines: List<PositionedTextLine>,
    onSelectLine: (PositionedTextLine) -> Unit,
    onDismiss: () -> Unit
) {
    var filterQuery by remember { mutableStateOf("") }
    val visibleLines = remember(lines, filterQuery) {
        if (filterQuery.isBlank()) lines
        else lines.filter { it.text.contains(filterQuery, ignoreCase = true) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val sheetMaxH = (maxHeight * 0.85f).coerceIn(220.dp, 480.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = sheetMaxH)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 20.dp)
            ) {
            Text(
                text = "Tap Any Line to Edit Words (${visibleLines.size}/${lines.size})",
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(8.dp))

            if (lines.isNotEmpty()) {
                OutlinedTextField(
                    value = filterQuery,
                    onValueChange = { filterQuery = it },
                    placeholder = { Text("Search Bangla or English word on page…", maxLines = 1, softWrap = false) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            if (visibleLines.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (lines.isEmpty()) "No embedded text on this page" else "No matching lines",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(visibleLines, key = { it.id }) { line ->
                        Surface(
                            onClick = {
                                onDismiss()
                                onSelectLine(line)
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = line.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = if (line.isBengali) Color(0xFF10B981).copy(alpha = 0.16f) else MaterialTheme.colorScheme.primaryContainer
                                        ) {
                                            Text(
                                                text = if (line.isBengali) "বাংলা" else "English",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (line.isBengali) Color(0xFF047857) else MaterialTheme.colorScheme.onPrimaryContainer,
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        Text(
                                            text = "${line.fontSizePt.toInt()}pt${if (line.isBold) " • Bold" else ""}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Edit line",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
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

@Composable
private fun MiniCheckerboardBackground(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val cell = 7.dp.toPx()
        val light = Color(0xFFF3F4F6)
        val dark = Color(0xFFDCE0E6)
        drawRect(light)
        var row = 0
        var y = 0f
        while (y < size.height) {
            var x = (row % 2) * cell
            while (x < size.width) {
                drawRect(
                    color = dark,
                    topLeft = Offset(x, y),
                    size = Size(min(cell, size.width - x), min(cell, size.height - y))
                )
                x += cell * 2f
            }
            y += cell
            row++
        }
    }
}

/**
 * WPS Office-style Rubber Stamp Configurator + Custom Uploaded Transparent PNG Stamp Studio.
 */
@Composable
fun StampPickerDialog(
    initialStyle: StampStyle,
    initialLabel: String,
    initialIncludeDate: Boolean,
    initialFrameShape: StampFrameShape = StampFrameShape.RECTANGLE,
    initialColorArgb: Int? = null,
    customStampFiles: List<File> = emptyList(),
    activeCustomStampPath: String? = null,
    onApplyStampConfig: (StampStyle, String, Boolean, StampFrameShape, Int) -> Unit,
    onSelectCustomStamp: (String) -> Unit = {},
    onSaveCustomStamp: (File, String) -> Unit = { _, _ -> },
    onDeleteCustomStamp: (File) -> Unit = {},
    onDismiss: () -> Unit
) {
    var selectedStyle by remember(initialStyle) { mutableStateOf(initialStyle) }
    var customLabel by remember(initialStyle, initialLabel) { mutableStateOf(initialLabel) }
    var includeDate by remember(initialIncludeDate) { mutableStateOf(initialIncludeDate) }
    var selectedShape by remember(initialFrameShape) { mutableStateOf(initialFrameShape) }
    var stampColorArgb by remember(initialColorArgb, initialStyle) {
        mutableIntStateOf(initialColorArgb ?: initialStyle.defaultColorArgb)
    }
    var pendingUploadUri by remember { mutableStateOf<Uri?>(null) }

    val pickStampImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingUploadUri = uri
        }
    }

    val dateStr = remember { SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date()) }

    FolioBottomModalPlate(
        onDismissRequest = onDismiss,
        title = "Stamp & Seal Studio",
        subtitle = "Upload transparent seals or customize stamps",
        icon = Icons.Default.Approval,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel", maxLines = 1, softWrap = false)
                }
                Button(
                    onClick = {
                        onApplyStampConfig(selectedStyle, customLabel, includeDate, selectedShape, stampColorArgb)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1.3f).testTag("confirm_stamp_config_button")
                ) {
                    Icon(Icons.Default.Approval, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Use Stamp", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                }
            }
        }
    ) {
                // Prominent Manual Stamp Image Upload + Auto Transparent BG Remover Studio
                Surface(
                    onClick = {
                        pickStampImageLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .testTag("upload_custom_stamp_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddPhotoAlternate,
                                contentDescription = "Upload stamp image",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = "Upload Custom Stamp",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Default.AutoFixHigh,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Saved Uploaded Transparent Stamps Strip
                if (customStampFiles.isNotEmpty()) {
                    Text(
                        text = "Uploaded Stamps (Tap to Place)",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        softWrap = false
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(customStampFiles, key = { it.absolutePath }) { stampFile ->
                            val isSelected = activeCustomStampPath == stampFile.absolutePath
                            val thumbBmp = remember(stampFile.absolutePath, stampFile.lastModified()) {
                                runCatching {
                                    val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                                    BitmapFactory.decodeFile(stampFile.absolutePath, opts)
                                }.getOrNull()
                            }
                            Surface(
                                onClick = {
                                    onSelectCustomStamp(stampFile.absolutePath)
                                    onDismiss()
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = Color.Transparent,
                                modifier = Modifier
                                    .size(86.dp, 72.dp)
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    MiniCheckerboardBackground(modifier = Modifier.fillMaxSize())
                                    if (thumbBmp != null && !thumbBmp.isRecycled) {
                                        Image(
                                            bitmap = thumbBmp.asImageBitmap(),
                                            contentDescription = "Uploaded stamp",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(6.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteCustomStamp(stampFile) },
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(24.dp)
                                            .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                                    ) {
                                        Icon(
                                            Icons.Default.DeleteOutline,
                                            contentDescription = "Delete stamp",
                                            tint = Color.White,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    HorizontalDivider()
                }

                // Live Built-In Rubber Stamp Preview Box
                Text("Built-In Rubber Stamp", style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
                val previewShape = when (selectedShape) {
                    StampFrameShape.RECTANGLE -> RoundedCornerShape(8.dp)
                    StampFrameShape.PILL -> RoundedCornerShape(50)
                    StampFrameShape.CIRCLE -> CircleShape
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (selectedShape == StampFrameShape.CIRCLE) 104.dp else 78.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = previewShape,
                        color = Color(stampColorArgb).copy(alpha = 0.1f),
                        modifier = Modifier
                            .then(if (selectedShape == StampFrameShape.CIRCLE) Modifier.size(90.dp) else Modifier)
                            .border(
                                2.dp,
                                Color(stampColorArgb),
                                previewShape
                            )
                    ) {
                        Column(
                            modifier = Modifier
                                .then(if (selectedShape == StampFrameShape.CIRCLE) Modifier.fillMaxSize() else Modifier)
                                .padding(horizontal = if (selectedShape == StampFrameShape.CIRCLE) 6.dp else 18.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = customLabel.ifBlank { selectedStyle.defaultText }.uppercase(Locale.US),
                                style = if (selectedShape == StampFrameShape.CIRCLE) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(stampColorArgb),
                                maxLines = 1,
                                softWrap = false
                            )
                            if (includeDate) {
                                Text(
                                    text = dateStr,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(stampColorArgb),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                // Stamp Preset Chips
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(StampStyle.entries) { style ->
                        FilterChip(
                            selected = selectedStyle == style,
                            onClick = {
                                selectedStyle = style
                                stampColorArgb = style.defaultColorArgb
                                if (style != StampStyle.CUSTOM) {
                                    customLabel = style.defaultText
                                }
                            },
                            label = { Text(style.displayName, maxLines = 1, softWrap = false) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(style.defaultColorArgb))
                                )
                            }
                        )
                    }
                }

                // Frame Shape Selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StampFrameShape.entries.forEach { shapeOpt ->
                        FilterChip(
                            selected = selectedShape == shapeOpt,
                            onClick = { selectedShape = shapeOpt },
                            label = { Text(shapeOpt.displayName, maxLines = 1, softWrap = false) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Stamp Color Swatches
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(
                        listOf(
                            0xFF15803D.toInt(), 0xFFDC2626.toInt(), 0xFF2563EB.toInt(),
                            0xFFEA580C.toInt(), 0xFF7C3AED.toInt(), 0xFF0F766E.toInt(),
                            0xFF1C1917.toInt(), 0xFFBE185D.toInt()
                        )
                    ) { col ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(col))
                                .border(
                                    width = if (stampColorArgb == col) 2.5.dp else 1.dp,
                                    color = if (stampColorArgb == col) MaterialTheme.colorScheme.onSurface else Color.White,
                                    shape = CircleShape
                                )
                                .clickable { stampColorArgb = col }
                        )
                    }
                }

                OutlinedTextField(
                    value = customLabel,
                    onValueChange = { customLabel = it },
                    label = { Text("Stamp Text") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Include Today's Date", style = MaterialTheme.typography.bodyMedium, maxLines = 1, softWrap = false)
                    Switch(checked = includeDate, onCheckedChange = { includeDate = it })
                }
    }

    // Full-Screen Transparent Background Remover & Refine Studio for Uploaded Stamp
    pendingUploadUri?.let { uri ->
        TransparentAssetEditorDialog(
            imageUri = uri,
            kind = AssetKind.STAMP,
            onSavedTransparentPng = { file, label ->
                pendingUploadUri = null
                onSaveCustomStamp(file, label)
                onDismiss()
            },
            onDismiss = { pendingUploadUri = null }
        )
    }
}

/**
 * Handwritten Signature Pad, Reusable Signature Library & Uploaded Transparent Signature Studio.
 */
@Composable
fun SignaturePadAndLibraryDialog(
    savedSignatures: List<SavedSignatureEntity>,
    activeSignatureId: Long?,
    onSelectSignature: (Long) -> Unit,
    onSaveNewSignature: (label: String, strokes: List<List<NormalizedPoint>>, colorArgb: Int) -> Unit,
    onSaveUploadedImageSignature: (label: String, file: File) -> Unit = { _, _ -> },
    onDeleteSignature: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var signatureLabel by remember { mutableStateOf("My Signature") }
    var inkColorArgb by remember { mutableIntStateOf(0xFF111827.toInt()) }
    val strokes = remember { mutableStateListOf<List<NormalizedPoint>>() }
    val liveStroke = remember { mutableStateListOf<NormalizedPoint>() }
    var pendingUploadUri by remember { mutableStateOf<Uri?>(null) }

    val pickSignatureImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingUploadUri = uri
        }
    }

    val sigColors = listOf(
        0xFF111827.toInt(),
        0xFF1D4ED8.toInt(),
        0xFFDC2626.toInt(),
        0xFFEA580C.toInt()
    )

    FolioBottomModalPlate(
        onDismissRequest = onDismiss,
        title = "Signature Studio",
        subtitle = "Draw signature or import transparent photo",
        icon = Icons.Default.Draw,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Close", maxLines = 1, softWrap = false)
                }
                Button(
                    onClick = {
                        onSaveNewSignature(signatureLabel, strokes.toList(), inkColorArgb)
                        onDismiss()
                    },
                    enabled = strokes.isNotEmpty(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1.3f).testTag("save_signature_button")
                ) {
                    Icon(Icons.Default.Draw, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save & Place", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                }
            }
        }
    ) {
                // Prominent Manual Signature Image Upload + Auto Transparent BG Remover Studio
                Surface(
                    onClick = {
                        pickSignatureImageLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .testTag("upload_custom_signature_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddPhotoAlternate,
                                contentDescription = "Upload signature image",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = "Upload Signature Photo",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Default.AutoFixHigh,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Saved Reusable Signatures Strip (Supports BOTH Drawn Vectors AND Uploaded Transparent PNGs!)
                if (savedSignatures.isNotEmpty()) {
                    Text("Saved Signatures (Tap to Use)", style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(savedSignatures, key = { it.id }) { sig ->
                            val isSelected = activeSignatureId == sig.id
                            val isImageSig = TransparentAssetProcessor.isImageEncoded(sig.strokesEncoded)
                            Surface(
                                onClick = {
                                    onSelectSignature(sig.id)
                                    onDismiss()
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isImageSig) Color.Transparent else Color.White,
                                modifier = Modifier
                                    .size(118.dp, 66.dp)
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    if (isImageSig) {
                                        val imgPath = TransparentAssetProcessor.extractImagePath(sig.strokesEncoded)
                                        val thumbBmp = remember(imgPath) {
                                            runCatching {
                                                val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                                                BitmapFactory.decodeFile(imgPath, opts)
                                            }.getOrNull()
                                        }
                                        MiniCheckerboardBackground(modifier = Modifier.fillMaxSize())
                                        if (thumbBmp != null && !thumbBmp.isRecycled) {
                                            Image(
                                                bitmap = thumbBmp.asImageBitmap(),
                                                contentDescription = sig.label,
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(6.dp)
                                            )
                                        }
                                    } else {
                                        val parsed = remember(sig.strokesEncoded) {
                                            NormalizedPoint.decodeMultiStrokes(sig.strokesEncoded)
                                        }
                                        Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                                            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                                color = sig.colorArgb
                                                style = Paint.Style.STROKE
                                                strokeWidth = 3.2f
                                                strokeCap = Paint.Cap.ROUND
                                                strokeJoin = Paint.Join.ROUND
                                            }
                                            for (st in parsed) {
                                                if (st.size < 2) continue
                                                val p = Path()
                                                p.moveTo(st.first().x * size.width, st.first().y * size.height)
                                                for (i in 1 until st.size) {
                                                    p.lineTo(st[i].x * size.width, st[i].y * size.height)
                                                }
                                                drawContext.canvas.nativeCanvas.drawPath(p, paint)
                                            }
                                        }
                                    }
                                    IconButton(
                                        onClick = { onDeleteSignature(sig.id) },
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(24.dp)
                                            .background(Color.Black.copy(alpha = 0.42f), CircleShape)
                                    ) {
                                        Icon(
                                            Icons.Default.DeleteOutline,
                                            contentDescription = "Delete signature",
                                            tint = Color.White,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    HorizontalDivider()
                }

                // Draw New Signature Pad
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Or Sign Below", style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        sigColors.forEach { col ->
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(Color(col))
                                    .border(
                                        width = if (inkColorArgb == col) 2.5.dp else 1.dp,
                                        color = if (inkColorArgb == col) MaterialTheme.colorScheme.primary else Color.Gray,
                                        shape = CircleShape
                                    )
                                    .clickable { inkColorArgb = col }
                            )
                        }
                        IconButton(
                            onClick = {
                                strokes.clear()
                                liveStroke.clear()
                            },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Clear pad", modifier = Modifier.size(18.dp))
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 96.dp, max = 142.dp)
                        .height(112.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFFFFDF9))
                        .border(1.5.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val h = size.height.toFloat().coerceAtLeast(1f)
                                liveStroke.clear()
                                liveStroke.add(NormalizedPoint((down.position.x / w).coerceIn(0f, 1f), (down.position.y / h).coerceIn(0f, 1f), down.pressure.coerceIn(0.4f, 1f)))
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    val c = ev.changes.firstOrNull() ?: break
                                    if (!c.pressed) {
                                        c.consume()
                                        break
                                    }
                                    c.consume()
                                    liveStroke.add(NormalizedPoint((c.position.x / w).coerceIn(0f, 1f), (c.position.y / h).coerceIn(0f, 1f), c.pressure.coerceIn(0.4f, 1f)))
                                }
                                if (liveStroke.size >= 2) {
                                    strokes.add(liveStroke.toList())
                                }
                                liveStroke.clear()
                            }
                        }
                        .testTag("signature_draw_pad")
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val baseY = size.height * 0.78f
                        drawLine(
                            color = Color.LightGray,
                            start = Offset(24f, baseY),
                            end = Offset(size.width - 24f, baseY),
                            strokeWidth = 1.5f
                        )

                        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = inkColorArgb
                            style = Paint.Style.STROKE
                            strokeWidth = 5.5f
                            strokeCap = Paint.Cap.ROUND
                            strokeJoin = Paint.Join.ROUND
                        }

                        val all = strokes + listOfNotNull(liveStroke.takeIf { it.size >= 2 })
                        for (st in all) {
                            val path = Path()
                            path.moveTo(st.first().x * size.width, st.first().y * size.height)
                            for (i in 1 until st.size) {
                                val prev = st[i - 1]
                                val curr = st[i]
                                path.quadTo(
                                    prev.x * size.width,
                                    prev.y * size.height,
                                    ((prev.x + curr.x) * 0.5f) * size.width,
                                    ((prev.y + curr.y) * 0.5f) * size.height
                                )
                            }
                            path.lineTo(st.last().x * size.width, st.last().y * size.height)
                            drawContext.canvas.nativeCanvas.drawPath(path, paint)
                        }
                    }
                }

                OutlinedTextField(
                    value = signatureLabel,
                    onValueChange = { signatureLabel = it },
                    label = { Text("Signature Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
    }

    // Full-Screen Transparent Background Remover & Refine Studio for Uploaded Signature
    pendingUploadUri?.let { uri ->
        TransparentAssetEditorDialog(
            imageUri = uri,
            kind = AssetKind.SIGNATURE,
            onSavedTransparentPng = { file, label ->
                pendingUploadUri = null
                onSaveUploadedImageSignature(label, file)
                onDismiss()
            },
            onDismiss = { pendingUploadUri = null }
        )
    }
}

/**
 * Prompt shown when exiting Reader Mode after adding pen/pencil/highlight/text/stamp/signature edits:
 * Lets the user save a brand-new annotated PDF copy (preserving the original), keep editable draft, or overwrite original.
 */
@Composable
fun SaveAnnotatedCopyOnExitDialog(
    documentTitle: String,
    annotationCount: Int,
    onSaveAsNewCopy: (customCopyTitle: String) -> Unit,
    onOverwriteOriginal: () -> Unit,
    onKeepDraftAndExit: () -> Unit,
    onDiscardChangesAndExit: () -> Unit,
    onStayInReader: () -> Unit
) {
    var copyTitle by remember(documentTitle) { mutableStateOf("$documentTitle (Annotated)") }

    FolioBottomModalPlate(
        onDismissRequest = onStayInReader,
        title = "Save Changes",
        subtitle = if (annotationCount > 0) "$annotationCount edit(s) in $documentTitle" else documentTitle,
        icon = Icons.Default.Save,
        trailingHeaderContent = {
            if (annotationCount > 0) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "$annotationCount",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }
        },
        footer = {
            OutlinedButton(
                onClick = onStayInReader,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Stay in Reader", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
            }
        }
    ) {
        if (annotationCount > 0) {
            FolioPlateSectionCard {
                OutlinedTextField(
                    value = copyTitle,
                    onValueChange = { copyTitle = it },
                    label = { Text("New PDF Copy Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("exit_copy_title_input")
                )
                Button(
                    onClick = { onSaveAsNewCopy(copyTitle) },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp),
                    modifier = Modifier.fillMaxWidth().testTag("exit_save_new_copy_button")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Save as New PDF Copy", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                }
            }
        }
        FolioPlateSectionCard(contentPadding = PaddingValues(10.dp)) {
            OutlinedButton(
                onClick = onKeepDraftAndExit,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier.fillMaxWidth().testTag("exit_keep_draft_button")
            ) {
                Text("Keep Draft & Exit", fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
            }
            if (annotationCount > 0) {
                OutlinedButton(
                    onClick = onOverwriteOriginal,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Overwrite Original PDF", fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
                }
            }
            OutlinedButton(
                onClick = onDiscardChangesAndExit,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.7f)),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier.fillMaxWidth().testTag("exit_discard_changes_button")
            ) {
                Icon(
                    Icons.Default.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Discard & Exit",
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

/**
 * WPS Office & Google Drive-style Reader Tools & Quick Settings Sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WpsDriveToolsSheet(
    settings: UserSettingsState,
    autoScrollActive: Boolean,
    isBookmarked: Boolean = false,
    onToggleBookmark: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onOpenTocBookmarks: () -> Unit = {},
    onOpenDisplaySettings: () -> Unit = {},
    onToggleAutoScroll: () -> Unit,
    onToggleLandscapeSpread: (Boolean) -> Unit,
    onSelectRenderQuality: (PdfRenderQuality) -> Unit,
    onSelectRefreshRate: (RefreshRateMode) -> Unit,
    onToggleMasterSound: (Boolean) -> Unit,
    onExportPagePng: () -> Unit,
    onOpenReflowView: () -> Unit,
    onOpenPdfStudio: () -> Unit,
    onPasteFromClipboard: () -> Unit = {},
    onClearSystemClipboard: () -> Unit = {},
    isSplitPdfMode: Boolean = false,
    onToggleSplitPdf: () -> Unit = {},
    onPrint: () -> Unit,
    onShare: () -> Unit,
    onShowDocInfo: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Reader Menu & Tools", style = MaterialTheme.typography.headlineSmall, maxLines = 1, softWrap = false)

            // Primary Navigation & Display Actions (Moved cleanly from Header into 3-dot Menu)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ProToolActionTile(
                    icon = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                    label = if (isBookmarked) "Bookmarked" else "Bookmark",
                    highlighted = isBookmarked,
                    onClick = { onDismiss(); onToggleBookmark() },
                    modifier = Modifier.weight(1f).testTag("menu_bookmark_tile")
                )
                ProToolActionTile(
                    icon = Icons.Default.Search,
                    label = "Search",
                    onClick = { onDismiss(); onOpenSearch() },
                    modifier = Modifier.weight(1f).testTag("menu_search_tile")
                )
                ProToolActionTile(
                    icon = Icons.AutoMirrored.Filled.FormatListBulleted,
                    label = "Contents",
                    onClick = { onDismiss(); onOpenTocBookmarks() },
                    modifier = Modifier.weight(1f).testTag("menu_toc_tile")
                )
                ProToolActionTile(
                    icon = Icons.Default.Tune,
                    label = "Display",
                    onClick = { onDismiss(); onOpenDisplaySettings() },
                    modifier = Modifier.weight(1f).testTag("menu_display_tile")
                )
            }

            // Quick Action Tiles Row 1
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ProToolActionTile(
                    icon = Icons.Default.Image,
                    label = "Page → PNG",
                    onClick = { onDismiss(); onExportPagePng() },
                    modifier = Modifier.weight(1f)
                )
                ProToolActionTile(
                    icon = Icons.Default.TextFields,
                    label = "Reflow Mode",
                    onClick = { onDismiss(); onOpenReflowView() },
                    modifier = Modifier.weight(1f)
                )
                ProToolActionTile(
                    icon = Icons.Default.SlowMotionVideo,
                    label = if (autoScrollActive) "Stop Scroll" else "Auto Scroll",
                    highlighted = autoScrollActive,
                    onClick = { onDismiss(); onToggleAutoScroll() },
                    modifier = Modifier.weight(1f)
                )
                ProToolActionTile(
                    icon = Icons.Default.ContentPaste,
                    label = "Paste Clip",
                    onClick = { onDismiss(); onPasteFromClipboard() },
                    modifier = Modifier.weight(1f).testTag("menu_paste_clip_tile")
                )
            }

            // Quick Action Tiles Row 2
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ProToolActionTile(
                    icon = Icons.Default.VerticalSplit,
                    label = if (isSplitPdfMode) "Manage Split" else "Split 2 PDFs",
                    highlighted = isSplitPdfMode,
                    onClick = { onDismiss(); onToggleSplitPdf() },
                    modifier = Modifier.weight(1f).testTag("menu_split_pdf_tile")
                )
                ProToolActionTile(
                    icon = Icons.Default.DeleteSweep,
                    label = "Clear Clip",
                    onClick = { onDismiss(); onClearSystemClipboard() },
                    modifier = Modifier.weight(1f).testTag("menu_clear_clipboard_tile")
                )
                ProToolActionTile(
                    icon = Icons.Default.Build,
                    label = "PDF Studio",
                    onClick = { onDismiss(); onOpenPdfStudio() },
                    modifier = Modifier.weight(1f)
                )
                ProToolActionTile(
                    icon = Icons.Default.Info,
                    label = "File Info",
                    onClick = { onDismiss(); onShowDocInfo() },
                    modifier = Modifier.weight(1f)
                )
            }

            // Quick Action Tiles Row 3
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ProToolActionTile(
                    icon = Icons.Default.Share,
                    label = "Share PDF",
                    onClick = { onDismiss(); onShare() },
                    modifier = Modifier.weight(1f)
                )
                ProToolActionTile(
                    icon = Icons.Default.Print,
                    label = "Print PDF",
                    onClick = { onDismiss(); onPrint() },
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.weight(2f))
            }

            HorizontalDivider()

            // Landscape 1-Page vs 2-Page Spread Switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Landscape 2-Page Spread",
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = settings.landscapeTwoPageSpread,
                    onCheckedChange = onToggleLandscapeSpread
                )
            }

            // Master Sound On/Off Switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (settings.masterSoundEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text("All App Sounds", style = MaterialTheme.typography.titleSmall, maxLines = 1, softWrap = false)
                }
                Switch(
                    checked = settings.masterSoundEnabled,
                    onCheckedChange = onToggleMasterSound
                )
            }

            // PDF Render Quality Selector
            Text("PDF Render Sharpness", style = MaterialTheme.typography.titleSmall, maxLines = 1, softWrap = false)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PdfRenderQuality.entries) { q ->
                    FilterChip(
                        selected = settings.pdfRenderQuality == q,
                        onClick = { onSelectRenderQuality(q) },
                        label = { Text(q.displayName, maxLines = 1, softWrap = false) }
                    )
                }
            }

            // Adaptive Refresh Rate Selector (120Hz / 90Hz / 60Hz / Auto)
            Text("Display Refresh Rate", style = MaterialTheme.typography.titleSmall, maxLines = 1, softWrap = false)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(RefreshRateMode.entries) { hzMode ->
                    FilterChip(
                        selected = settings.refreshRateMode == hzMode,
                        onClick = { onSelectRefreshRate(hzMode) },
                        label = { Text(hzMode.displayName, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("wps_refresh_rate_${hzMode.name.lowercase()}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ProToolActionTile(
    icon: ImageVector,
    label: String,
    highlighted: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (highlighted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Clean Reflow Text Reader Modal (WPS-style mobile reflow reading view with adjustable font size).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CleanReflowTextReaderSheet(
    pageIndex: Int,
    pageText: String,
    onCopyAll: () -> Unit,
    onDismiss: () -> Unit
) {
    var fontSizeSp by remember { mutableFloatStateOf(17f) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(480.dp)
                .padding(horizontal = 22.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Reflow Reader • Page ${pageIndex + 1}", style = MaterialTheme.typography.titleMedium, maxLines = 1, softWrap = false)
                TextButton(onClick = onCopyAll) {
                    Text("Copy All", maxLines = 1, softWrap = false)
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("A-", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = fontSizeSp,
                    onValueChange = { fontSizeSp = it },
                    valueRange = 13f..28f,
                    modifier = Modifier.weight(1f)
                )
                Text("A+", style = MaterialTheme.typography.titleMedium)
            }
            HorizontalDivider()
            Spacer(modifier = Modifier.height(10.dp))
            SelectionContainer {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 24.dp)
                ) {
                    Text(
                        text = pageText.ifBlank { "No embedded selectable text found on this page." },
                        fontSize = fontSizeSp.sp,
                        lineHeight = (fontSizeSp * 1.55f).sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

/**
 * Full Sticky Note Studio Dialog (Create & Post-Placement Edit):
 * - Auto-fit compact box around short text + adjustable size scale & opacity
 * - 8 pastel/vivid note backgrounds, 6 ink text colors, 7 geometric shapes
 * - Logic-Gate Wire Binding to any PDF text line on the page
 */
@Composable
fun StickyNoteEditorDialog(
    initialPayload: StickyNotePayload,
    initialScale: Float = 1.0f,
    initialOpacity: Float = 0.96f,
    isEditingExisting: Boolean = false,
    pageIndexLabel: Int = 1,
    bindableLines: List<PositionedTextLine> = emptyList(),
    onSave: (payload: StickyNotePayload, scaleFactor: Float, opacity: Float) -> Unit,
    onDeleteExisting: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var noteText by remember(initialPayload) { mutableStateOf(initialPayload.text) }
    var bgColorArgb by remember(initialPayload) { mutableIntStateOf(initialPayload.bgColorArgb) }
    var textColorArgb by remember(initialPayload) { mutableIntStateOf(initialPayload.textColorArgb) }
    var shape by remember(initialPayload) { mutableStateOf(initialPayload.shape) }
    var scaleFactor by remember(initialScale) { mutableFloatStateOf(initialScale.coerceIn(0.6f, 2.5f)) }
    var opacity by remember(initialOpacity) { mutableFloatStateOf(initialOpacity.coerceIn(0.25f, 1.0f)) }
    var hasConnector by remember(initialPayload) { mutableStateOf(initialPayload.hasConnector) }
    var anchorXNorm by remember(initialPayload) { mutableFloatStateOf(initialPayload.anchorXNorm) }
    var anchorYNorm by remember(initialPayload) { mutableFloatStateOf(initialPayload.anchorYNorm) }
    var connectorColorArgb by remember(initialPayload) { mutableIntStateOf(initialPayload.connectorColorArgb) }
    var boundLinePreview by remember(initialPayload) { mutableStateOf(initialPayload.boundLinePreview) }
    var boxWidthNorm by remember(initialPayload) { mutableStateOf(initialPayload.boxWidthNorm) }
    var boxHeightNorm by remember(initialPayload) { mutableStateOf(initialPayload.boxHeightNorm) }

    val noteBgPalette = listOf(
        0xFFFEF08A.toInt(), // Classic Yellow
        0xFFFDE68A.toInt(), // Warm Amber
        0xFFBBF7D0.toInt(), // Mint Green
        0xFFBFDBFE.toInt(), // Sky Blue
        0xFFE9D5FF.toInt(), // Lavender
        0xFFFBCFE8.toInt(), // Rose Pink
        0xFFFECACA.toInt(), // Soft Coral
        0xFF1E293B.toInt()  // Slate Dark
    )
    val noteTextPalette = listOf(
        0xFF1C1917.toInt(), // Charcoal
        0xFF1E3A8A.toInt(), // Deep Navy
        0xFFB91C1C.toInt(), // Crimson
        0xFF065F46.toInt(), // Forest Green
        0xFF5B21B6.toInt(), // Royal Violet
        0xFFFFFFFF.toInt()  // White Ink
    )
    val wireColors = listOf(
        0xFF2563EB.toInt(),
        0xFFDC2626.toInt(),
        0xFF059669.toInt(),
        0xFFEA580C.toInt(),
        0xFF7C3AED.toInt(),
        0xFF111827.toInt()
    )

    FolioBottomModalPlate(
        onDismissRequest = onDismiss,
        title = if (isEditingExisting) "Edit Sticky Note" else "New Sticky Note",
        subtitle = "Page $pageIndexLabel · Shape, colors & logic-gate link",
        icon = Icons.Default.Edit,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isEditingExisting && onDeleteExisting != null) {
                    OutlinedButton(
                        onClick = onDeleteExisting,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("sticky_note_delete_button")
                    ) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = "Delete note",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) { Text("Cancel", maxLines = 1, softWrap = false) }
                Button(
                    onClick = {
                        val trimmed = noteText.trim()
                        if (trimmed.isNotEmpty()) {
                            onSave(
                                StickyNotePayload(
                                    text = trimmed,
                                    bgColorArgb = bgColorArgb,
                                    textColorArgb = textColorArgb,
                                    shape = shape,
                                    boxWidthNorm = boxWidthNorm,
                                    boxHeightNorm = boxHeightNorm,
                                    hasConnector = hasConnector,
                                    anchorXNorm = anchorXNorm,
                                    anchorYNorm = anchorYNorm,
                                    connectorColorArgb = connectorColorArgb,
                                    boundLinePreview = boundLinePreview
                                ),
                                scaleFactor,
                                opacity
                            )
                        }
                    },
                    enabled = noteText.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1.35f).testTag("annotation_text_confirm")
                ) {
                    Text(
                        if (isEditingExisting) "Update" else "Place Note",
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    ) {
        // Live Sticky Preview Card
        val previewShape = when (shape) {
            StickyNoteShape.FOLDED, StickyNoteShape.RECTANGLE -> RoundedCornerShape(6.dp)
            StickyNoteShape.ROUNDED, StickyNoteShape.CALLOUT -> RoundedCornerShape(14.dp)
            StickyNoteShape.PILL -> RoundedCornerShape(50)
            StickyNoteShape.CIRCLE -> CircleShape
            StickyNoteShape.HEXAGON -> RoundedCornerShape(18.dp)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                .padding(vertical = 10.dp, horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = previewShape,
                color = Color(bgColorArgb).copy(alpha = opacity),
                shadowElevation = 4.dp,
                modifier = Modifier.border(
                    1.2.dp,
                    if (hasConnector) Color(connectorColorArgb) else Color.Black.copy(alpha = 0.2f),
                    previewShape
                )
            ) {
                Text(
                    text = noteText.ifBlank { "Sample note" },
                    color = Color(textColorArgb),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Note Text Field
        FolioPlateSectionCard {
            OutlinedTextField(
                value = noteText,
                onValueChange = {
                    noteText = it
                    // Reset custom manual dimensions when user changes text length significantly so auto-fit stays snug
                    if (!isEditingExisting) {
                        boxWidthNorm = null
                        boxHeightNorm = null
                    }
                },
                placeholder = { Text("Write concise or detailed note…") },
                minLines = 2,
                maxLines = 5,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("annotation_text_input")
            )
            if (isEditingExisting && (boxWidthNorm != null || boxHeightNorm != null)) {
                TextButton(
                    onClick = {
                        boxWidthNorm = null
                        boxHeightNorm = null
                        scaleFactor = 1.0f
                    }
                ) {
                    Text("Auto-Fit Box to Text", maxLines = 1, softWrap = false)
                }
            }
        }

        // Background Color & Ink Color
        FolioPlateSectionCard(title = "Note Color & Text Ink", icon = Icons.Default.Tune) {
            Text("Background", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                items(noteBgPalette) { col ->
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(col))
                            .border(
                                width = if (bgColorArgb == col) 2.6.dp else 1.dp,
                                color = if (bgColorArgb == col) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.45f),
                                shape = CircleShape
                            )
                            .clickable {
                                bgColorArgb = col
                                if (col == 0xFF1E293B.toInt() && textColorArgb == 0xFF1C1917.toInt()) {
                                    textColorArgb = 0xFFFFFFFF.toInt()
                                } else if (col != 0xFF1E293B.toInt() && textColorArgb == 0xFFFFFFFF.toInt()) {
                                    textColorArgb = 0xFF1C1917.toInt()
                                }
                            }
                            .testTag("sticky_bg_color_$col")
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text("Text Color", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                items(noteTextPalette) { col ->
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Color(col))
                            .border(
                                width = if (textColorArgb == col) 2.6.dp else 1.dp,
                                color = if (textColorArgb == col) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.55f),
                                shape = CircleShape
                            )
                            .clickable { textColorArgb = col }
                            .testTag("sticky_text_color_$col")
                    )
                }
            }
        }

        // Shape, Size & Opacity
        FolioPlateSectionCard(title = "Shape & Size", icon = Icons.Default.Tune) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                items(StickyNoteShape.entries) { sh ->
                    FilterChip(
                        selected = shape == sh,
                        onClick = { shape = sh },
                        label = { Text(sh.displayName, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("sticky_shape_${sh.name.lowercase()}")
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Size", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(44.dp))
                Slider(
                    value = scaleFactor,
                    onValueChange = { scaleFactor = it },
                    valueRange = 0.6f..2.5f,
                    modifier = Modifier.weight(1f)
                )
                Text("${String.format(Locale.US, "%.1fx", scaleFactor)}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Alpha", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(44.dp))
                Slider(
                    value = opacity,
                    onValueChange = { opacity = it },
                    valueRange = 0.25f..1.0f,
                    modifier = Modifier.weight(1f)
                )
                Text("${(opacity * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
        }

        // Logic-Gate Wire Binding to any Line on the PDF Page
        FolioPlateSectionCard(title = "Logic-Gate Wire Connector", icon = Icons.Default.FindReplace) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (hasConnector) "Connected to target word/line" else "Link note to text line with elbow wire",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = hasConnector,
                    onCheckedChange = { enabled ->
                        hasConnector = enabled
                        if (enabled && boundLinePreview.isBlank() && bindableLines.isNotEmpty()) {
                            val firstLine = bindableLines.first()
                            anchorXNorm = ((firstLine.leftNorm + firstLine.rightNorm) * 0.5f).coerceIn(0.03f, 0.97f)
                            anchorYNorm = ((firstLine.topNorm + firstLine.bottomNorm) * 0.5f).coerceIn(0.03f, 0.97f)
                            boundLinePreview = firstLine.text.take(40)
                        }
                    },
                    modifier = Modifier.testTag("sticky_wire_switch")
                )
            }

            if (hasConnector) {
                if (boundLinePreview.isNotBlank()) {
                    Text(
                        text = "Bound target: \"$boundLinePreview\"",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(connectorColorArgb),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(wireColors) { wc ->
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color(wc))
                                .border(
                                    width = if (connectorColorArgb == wc) 2.5.dp else 1.dp,
                                    color = if (connectorColorArgb == wc) MaterialTheme.colorScheme.onSurface else Color.White,
                                    shape = CircleShape
                                )
                                .clickable { connectorColorArgb = wc }
                        )
                    }
                }
                if (bindableLines.isEmpty()) {
                    Text(
                        text = "No embedded PDF lines on this page; you can drag the cyan wire handle directly on the canvas.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = "Tap a line to wire (${bindableLines.size} found):",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(145.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        itemsIndexed(bindableLines) { idx, line ->
                            val cx = ((line.leftNorm + line.rightNorm) * 0.5f).coerceIn(0.03f, 0.97f)
                            val cy = ((line.topNorm + line.bottomNorm) * 0.5f).coerceIn(0.03f, 0.97f)
                            val isChosen = kotlin.math.abs(anchorXNorm - cx) < 0.02f && kotlin.math.abs(anchorYNorm - cy) < 0.02f
                            Surface(
                                onClick = {
                                    anchorXNorm = cx
                                    anchorYNorm = cy
                                    boundLinePreview = line.text.take(40)
                                    hasConnector = true
                                },
                                shape = RoundedCornerShape(9.dp),
                                color = if (isChosen) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("sticky_wire_line_$idx")
                            ) {
                                Text(
                                    text = line.text,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isChosen) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Post-Placement Stamp Editor Dialog: lets users edit an already-placed Stamp's text, date/subtext,
 * preset style, frame shape, color, scale, and opacity without deleting and recreating it.
 */
@Composable
fun StampEditorDialog(
    annotation: AnnotationEntity,
    onSave: (updated: AnnotationEntity) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val isImageStamp = TransparentAssetProcessor.isImageEncoded(annotation.textContent)
    val initialPayload = remember(annotation.id, annotation.textContent) {
        if (isImageStamp) StampPayload(label = "Custom Image") else StampPayload.decode(annotation.textContent)
    }
    var label by remember(annotation.id) { mutableStateOf(initialPayload.label) }
    var subLabel by remember(annotation.id) { mutableStateOf(initialPayload.subLabel) }
    var style by remember(annotation.id) { mutableStateOf(initialPayload.style) }
    var frameShape by remember(annotation.id) { mutableStateOf(initialPayload.frameShape) }
    var colorArgb by remember(annotation.id) { mutableIntStateOf(annotation.colorArgb) }
    var scaleFactor by remember(annotation.id) { mutableFloatStateOf(annotation.scaleFactor.coerceIn(0.45f, 2.8f)) }
    var opacity by remember(annotation.id) { mutableFloatStateOf(annotation.opacity.coerceIn(0.2f, 1.0f)) }

    FolioBottomModalPlate(
        onDismissRequest = onDismiss,
        title = "Edit Placed Stamp",
        subtitle = "Adjust stamp text, color, shape & size",
        icon = Icons.Default.Approval,
        footer = {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onDelete, shape = RoundedCornerShape(14.dp)) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Stamp", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                }
                OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f)) {
                    Text("Cancel", maxLines = 1, softWrap = false)
                }
                Button(
                    onClick = {
                        val updatedText = if (isImageStamp) {
                            annotation.textContent
                        } else {
                            StampPayload(
                                label = label.ifBlank { style.defaultText },
                                subLabel = subLabel,
                                style = style,
                                frameShape = frameShape
                            ).encode()
                        }
                        onSave(
                            annotation.copy(
                                colorArgb = colorArgb,
                                scaleFactor = scaleFactor,
                                opacity = opacity,
                                textContent = updatedText
                            )
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1.3f).testTag("edit_stamp_save_button")
                ) {
                    Text("Save Stamp", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                }
            }
        }
    ) {
        if (!isImageStamp) {
            FolioPlateSectionCard {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Stamp Label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = subLabel,
                    onValueChange = { subLabel = it },
                    label = { Text("Date / Sub-Label (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(StampStyle.entries) { st ->
                        FilterChip(
                            selected = style == st,
                            onClick = {
                                style = st
                                colorArgb = st.defaultColorArgb
                                if (st != StampStyle.CUSTOM) label = st.defaultText
                            },
                            label = { Text(st.displayName, maxLines = 1, softWrap = false) }
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StampFrameShape.entries.forEach { fs ->
                        FilterChip(
                            selected = frameShape == fs,
                            onClick = { frameShape = fs },
                            label = { Text(fs.displayName, maxLines = 1, softWrap = false) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    items(
                        listOf(
                            0xFF15803D.toInt(), 0xFFDC2626.toInt(), 0xFF2563EB.toInt(),
                            0xFFEA580C.toInt(), 0xFF7C3AED.toInt(), 0xFF0F766E.toInt(),
                            0xFF1C1917.toInt(), 0xFFBE185D.toInt()
                        )
                    ) { col ->
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color(col))
                                .border(
                                    width = if (colorArgb == col) 2.5.dp else 1.dp,
                                    color = if (colorArgb == col) MaterialTheme.colorScheme.onSurface else Color.White,
                                    shape = CircleShape
                                )
                                .clickable { colorArgb = col }
                        )
                    }
                }
            }
        }
        FolioPlateSectionCard(title = "Size & Transparency", icon = Icons.Default.Tune) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Size", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(44.dp))
                Slider(value = scaleFactor, onValueChange = { scaleFactor = it }, valueRange = 0.45f..2.8f, modifier = Modifier.weight(1f))
                Text("${String.format(Locale.US, "%.1fx", scaleFactor)}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Alpha", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(44.dp))
                Slider(value = opacity, onValueChange = { opacity = it }, valueRange = 0.2f..1.0f, modifier = Modifier.weight(1f))
                Text("${(opacity * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * Post-Placement Signature Editor Dialog: lets users recolor, resize, or adjust opacity on any placed signature.
 */
@Composable
fun SignatureEditorDialog(
    annotation: AnnotationEntity,
    onSave: (updated: AnnotationEntity) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val isImageSig = TransparentAssetProcessor.isImageEncoded(annotation.textContent)
    var colorArgb by remember(annotation.id) { mutableIntStateOf(annotation.colorArgb) }
    var scaleFactor by remember(annotation.id) { mutableFloatStateOf(annotation.scaleFactor.coerceIn(0.45f, 3.0f)) }
    var strokeWidth by remember(annotation.id) { mutableFloatStateOf(annotation.strokeWidth.coerceIn(1.5f, 12f)) }
    var opacity by remember(annotation.id) { mutableFloatStateOf(annotation.opacity.coerceIn(0.25f, 1.0f)) }

    FolioBottomModalPlate(
        onDismissRequest = onDismiss,
        title = "Edit Placed Signature",
        subtitle = "Adjust ink color, weight, size & opacity",
        icon = Icons.Default.Draw,
        scrollable = false,
        footer = {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onDelete, shape = RoundedCornerShape(14.dp)) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Signature", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                }
                OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f)) {
                    Text("Cancel", maxLines = 1, softWrap = false)
                }
                Button(
                    onClick = {
                        onSave(
                            annotation.copy(
                                colorArgb = colorArgb,
                                strokeWidth = strokeWidth,
                                scaleFactor = scaleFactor,
                                opacity = opacity
                            )
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1.3f).testTag("edit_signature_save_button")
                ) {
                    Text("Save Sign", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                }
            }
        }
    ) {
        if (!isImageSig) {
            FolioPlateSectionCard(title = "Signature Ink Color", icon = Icons.Default.Draw) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(
                        listOf(
                            0xFF111827.toInt(), 0xFF1D4ED8.toInt(), 0xFFDC2626.toInt(),
                            0xFF059669.toInt(), 0xFFEA580C.toInt(), 0xFF7C3AED.toInt()
                        )
                    ) { col ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(col))
                                .border(
                                    width = if (colorArgb == col) 2.5.dp else 1.dp,
                                    color = if (colorArgb == col) MaterialTheme.colorScheme.primary else Color.White,
                                    shape = CircleShape
                                )
                                .clickable { colorArgb = col }
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Stroke", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(44.dp))
                    Slider(value = strokeWidth, onValueChange = { strokeWidth = it }, valueRange = 1.5f..12f, modifier = Modifier.weight(1f))
                    Text("${strokeWidth.toInt()}pt", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }
        }
        FolioPlateSectionCard(title = "Size & Opacity", icon = Icons.Default.Tune) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Size", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(44.dp))
                Slider(value = scaleFactor, onValueChange = { scaleFactor = it }, valueRange = 0.45f..3.0f, modifier = Modifier.weight(1f))
                Text("${String.format(Locale.US, "%.1fx", scaleFactor)}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Alpha", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(44.dp))
                Slider(value = opacity, onValueChange = { opacity = it }, valueRange = 0.25f..1.0f, modifier = Modifier.weight(1f))
                Text("${(opacity * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * Interactive Tool Editor Bottom Plate opened by Touch-and-Hold on any Pen/Pencil/Highlighter/
 * Eraser/Shape/Note tray button or via the middle Editor button in Portrait mode.
 */
@Composable
fun ToolEditorBottomPlate(
    activeTool: AnnotationToolType,
    activeColorArgb: Int,
    activeStrokeWidth: Float,
    activeOpacity: Float,
    activePencilGrade: PencilGrade,
    autoStraightHighlight: Boolean,
    paletteColors: List<Color>,
    onSelectColor: (Int) -> Unit,
    onStrokeWidthChange: (Float) -> Unit,
    onOpacityChange: (Float) -> Unit,
    onSelectPencilGrade: (PencilGrade) -> Unit,
    onToggleAutoStraightHighlight: () -> Unit,
    onOpenProPadSheet: () -> Unit,
    onDismiss: () -> Unit,
    activeGradientId: String? = null,
    onSelectGradient: (String?) -> Unit = {}
) {
    val isEraser = activeTool == AnnotationToolType.ERASER
    val maxWidthVal = if (isEraser) 72f else 36f
    val eraserPct = ((activeStrokeWidth / 36f) * 100f).toInt().coerceIn(5, 200)
    val transparencyPct = ((1f - activeOpacity.coerceIn(0.01f, 1.0f)) * 100f).toInt().coerceIn(0, 99)
    val activeGradientPreset = remember(activeGradientId) { com.example.core.database.InkGradientPreset.fromId(activeGradientId) }

    FolioBottomModalPlate(
        onDismissRequest = onDismiss,
        title = "${activeTool.displayName} Editor",
        subtitle = if (isEraser) "Rubber diameter up to 200%" else "Nib thickness, transparency & ink color",
        icon = Icons.Default.Tune,
        footer = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tool_editor_bottom_plate"),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenProPadSheet()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pro Pad", maxLines = 1, softWrap = false)
                }
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1.2f).testTag("tool_editor_done_button")
                ) {
                    Text("Done", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                }
            }
        }
    ) {
        FolioPlateSectionCard(
            title = if (isEraser) "Eraser Size ($eraserPct%)" else "Stroke Size (${activeStrokeWidth.toInt()}pt)",
            icon = Icons.Default.Tune
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier.size(30.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val dotSize = (7f + (activeStrokeWidth / maxWidthVal) * 21f).coerceIn(7f, 28f).dp
                    val dotModifier = if (!isEraser && activeGradientPreset != null) {
                        Modifier.background(
                            androidx.compose.ui.graphics.Brush.linearGradient(
                                activeGradientPreset.colorsArgb.map { Color(it).copy(alpha = activeOpacity.coerceIn(0.08f, 1.0f)) }
                            )
                        )
                    } else {
                        Modifier.background(
                            if (isEraser) Color(0xFF38BDF8).copy(alpha = 0.65f)
                            else Color(activeColorArgb).copy(alpha = activeOpacity.coerceIn(0.08f, 1.0f))
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(dotSize)
                            .clip(CircleShape)
                            .then(dotModifier)
                            .border(1.2.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), CircleShape)
                    )
                }
                Slider(
                    value = activeStrokeWidth.coerceIn(1.5f, maxWidthVal),
                    onValueChange = onStrokeWidthChange,
                    valueRange = 1.5f..maxWidthVal,
                    modifier = Modifier.weight(1f)
                )
            }
            if (isEraser) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(25 to 9f, 50 to 18f, 100 to 36f, 150 to 54f, 200 to 72f).forEach { (pct, wVal) ->
                        val isSel = kotlin.math.abs(eraserPct - pct) <= 6
                        Surface(
                            onClick = { onStrokeWidthChange(wVal) },
                            shape = RoundedCornerShape(9.dp),
                            color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            contentColor = if (isSel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "$pct%",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        if (!isEraser) {
            FolioPlateSectionCard(
                title = "Transparency ($transparencyPct% · Density ${(100 - transparencyPct)}%)",
                icon = Icons.Default.Tune
            ) {
                Slider(
                    value = (1f - activeOpacity).coerceIn(0f, 0.99f),
                    onValueChange = { transp -> onOpacityChange((1f - transp).coerceIn(0.01f, 1.0f)) },
                    valueRange = 0f..0.99f,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(0, 10, 40, 75, 90).forEach { pct ->
                        val sel = kotlin.math.abs(transparencyPct - pct) <= 2
                        Surface(
                            onClick = { onOpacityChange((1f - pct / 100f).coerceIn(0.01f, 1.0f)) },
                            shape = RoundedCornerShape(9.dp),
                            color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            contentColor = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "$pct%",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            FolioPlateSectionCard(title = "Ink Color & Gradient Ink", icon = Icons.Default.Draw) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(paletteColors, key = { it.toArgb() }) { color ->
                        val argb = color.toArgb()
                        val sel = activeGradientPreset == null && activeColorArgb == argb
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (sel) 2.5.dp else 1.dp,
                                    color = if (sel) MaterialTheme.colorScheme.primary else Color.White,
                                    shape = CircleShape
                                )
                                .clickable {
                                    onSelectGradient(null)
                                    onSelectColor(argb)
                                }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(com.example.core.database.InkGradientPreset.entries, key = { it.name }) { preset ->
                        val isGradSel = activeGradientPreset == preset
                        Surface(
                            onClick = { onSelectGradient(if (isGradSel) null else preset.name) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isGradSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            modifier = Modifier.border(
                                width = if (isGradSel) 1.6.dp else 0.8.dp,
                                color = if (isGradSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                                shape = RoundedCornerShape(10.dp)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(
                                            androidx.compose.ui.graphics.Brush.linearGradient(
                                                preset.colorsArgb.map { Color(it) }
                                            )
                                        )
                                        .border(0.8.dp, Color.White, CircleShape)
                                )
                                Text(
                                    text = preset.shortLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isGradSel) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }

        if (activeTool == AnnotationToolType.PENCIL) {
            FolioPlateSectionCard(title = "Pencil Lead Density (${activePencilGrade.displayName})") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PencilGrade.entries, key = { it.name }) { grade ->
                        val gSel = grade == activePencilGrade
                        Surface(
                            onClick = { onSelectPencilGrade(grade) },
                            shape = RoundedCornerShape(9.dp),
                            color = if (gSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            contentColor = if (gSel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        ) {
                            Text(
                                text = grade.code,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        if (activeTool == AnnotationToolType.HIGHLIGHTER || activeTool == AnnotationToolType.UNDERLINE) {
            FolioPlateSectionCard(title = "Highlight Precision") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Auto-Straight & Snap to Text",
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = autoStraightHighlight,
                        onCheckedChange = { onToggleAutoStraightHighlight() }
                    )
                }
            }
        }
    }
}

