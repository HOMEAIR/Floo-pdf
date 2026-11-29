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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Approval
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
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
import com.example.R
import com.example.core.database.NormalizedPoint
import com.example.core.database.PdfRenderQuality
import com.example.core.database.RefreshRateMode
import com.example.core.database.SavedSignatureEntity
import com.example.core.database.StampStyle
import com.example.core.database.TextEditAlignment
import com.example.core.database.TextEditFontFamily
import com.example.core.database.TextEditPayload
import com.example.core.database.UserSettingsState
import com.example.pdf.engine.PositionedTextLine
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
    val bgFeatherPad: Float = 1.0f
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

    var showFindReplace by remember { mutableStateOf(false) }
    var findWord by remember { mutableStateOf("") }
    var replaceWord by remember { mutableStateOf("") }
    var showFineAdjust by remember { mutableStateOf(false) }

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
        0xFFDC2626.toInt(),
        0xFFEA580C.toInt(),
        0xFF15803D.toInt(),
        0xFF7C3AED.toInt(),
        0xFFFFFFFF.toInt()
    ).distinct()

    val bgPalette = listOf(
        initial.bgColorArgb,
        0xFFFFFFFF.toInt(),
        0xFFFDF8EE.toInt(),
        0xFFEFF6FF.toInt(),
        0xFFDBEAFE.toInt(),
        0xFFFEF3C7.toInt(),
        0xFF1D4ED8.toInt(),
        0x00000000
    ).distinct()

    val banglaQuickSymbols = remember {
        listOf("।", "—", "‘", "’", "“", "”", "৳", "ঃ", "ং", "ঁ", "০", "১", "২", "৩", "৪", "৫", "৬", "৭", "৮", "৯")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (initial.existingAnnotationId != null) "Edit PDF Patch" else "Pro PDF Text Editor",
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append(if (containsBengali) "বাংলা • Unicode HarfBuzz" else "English • Vector Patch")
                            if (initial.originalFontHint.isNotBlank()) {
                                append(" • ")
                                append(initial.originalFontHint.take(18))
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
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
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Live WYSIWYG Preview Box on Exact Matched Paper Background
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (bgColor == 0) MaterialTheme.colorScheme.surfaceVariant else Color(bgColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                ) {
                    Text(
                        text = text.ifBlank { "Preview appears here…" },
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
                        maxLines = 3,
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

                // Style & Alignment Compact Strip
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = isBold,
                            onClick = { isBold = !isBold },
                            label = { Text("B", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) },
                            leadingIcon = { Icon(Icons.Default.FormatBold, contentDescription = "Bold", modifier = Modifier.size(16.dp)) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = isItalic,
                            onClick = { isItalic = !isItalic },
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

                // Precision Font Size Stepper + Slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "${fontSize.toInt()}pt",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.width(38.dp)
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

                // Ink Color Swatches
                Text("Text Ink Color", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(inkPalette) { col ->
                        val selected = inkColor == col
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
                                .clickable { inkColor = col }
                        )
                    }
                }

                // Background Cover Swatches (Auto-matched from PDF!)
                Text("Paper Background Blend (Auto-Matched)", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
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
        },
        confirmButton = {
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
                        bgFeatherPad = bgFeatherPad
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
                modifier = Modifier.testTag("inplace_text_edit_confirm")
            ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Apply Edit", maxLines = 1, softWrap = false)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (initial.existingAnnotationId != null && onDeleteExisting != null) {
                    TextButton(onClick = { onDeleteExisting(initial.existingAnnotationId) }) {
                        Text("Remove", color = MaterialTheme.colorScheme.error, maxLines = 1, softWrap = false)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel", maxLines = 1, softWrap = false)
                }
            }
        }
    )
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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(480.dp)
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
                        text = if (lines.isEmpty()) {
                            "No embedded text detected on this page (it may be a scanned image). Tap anywhere on the page with 'Edit Text' active to place a Bangla or English text patch."
                        } else {
                            "No lines match \"$filterQuery\"."
                        },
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

/**
 * WPS Office-style Rubber Stamp Configurator Dialog.
 */
@Composable
fun StampPickerDialog(
    initialStyle: StampStyle,
    initialLabel: String,
    initialIncludeDate: Boolean,
    onApplyStampConfig: (StampStyle, String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedStyle by remember { mutableStateOf(initialStyle) }
    var customLabel by remember { mutableStateOf(initialLabel) }
    var includeDate by remember { mutableStateOf(initialIncludeDate) }

    val dateStr = remember { SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("WPS Rubber Stamp", maxLines = 1, softWrap = false) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Live Stamp Preview Box
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(84.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(selectedStyle.defaultColorArgb).copy(alpha = 0.1f),
                        modifier = Modifier.border(
                            2.dp,
                            Color(selectedStyle.defaultColorArgb),
                            RoundedCornerShape(8.dp)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = customLabel.ifBlank { selectedStyle.defaultText }.uppercase(Locale.US),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(selectedStyle.defaultColorArgb),
                                maxLines = 1,
                                softWrap = false
                            )
                            if (includeDate) {
                                Text(
                                    text = dateStr,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(selectedStyle.defaultColorArgb),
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
        },
        confirmButton = {
            Button(
                onClick = {
                    onApplyStampConfig(selectedStyle, customLabel, includeDate)
                    onDismiss()
                },
                modifier = Modifier.testTag("confirm_stamp_config_button")
            ) {
                Icon(Icons.Default.Approval, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Use Stamp", maxLines = 1, softWrap = false)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", maxLines = 1, softWrap = false)
            }
        }
    )
}

/**
 * Handwritten Signature Pad & Reusable Signature Library Dialog.
 */
@Composable
fun SignaturePadAndLibraryDialog(
    savedSignatures: List<SavedSignatureEntity>,
    activeSignatureId: Long?,
    onSelectSignature: (Long) -> Unit,
    onSaveNewSignature: (label: String, strokes: List<List<NormalizedPoint>>, colorArgb: Int) -> Unit,
    onDeleteSignature: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var signatureLabel by remember { mutableStateOf("My Signature") }
    var inkColorArgb by remember { mutableIntStateOf(0xFF111827.toInt()) }
    val strokes = remember { mutableStateListOf<List<NormalizedPoint>>() }
    val liveStroke = remember { mutableStateListOf<NormalizedPoint>() }

    val sigColors = listOf(
        0xFF111827.toInt(),
        0xFF1D4ED8.toInt(),
        0xFFDC2626.toInt(),
        0xFFEA580C.toInt()
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Handwritten Signature", maxLines = 1, softWrap = false) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Saved Reusable Signatures Strip
                if (savedSignatures.isNotEmpty()) {
                    Text("Saved Signatures (Tap to Use)", style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(savedSignatures, key = { it.id }) { sig ->
                            val isSelected = activeSignatureId == sig.id
                            val parsed = remember(sig.strokesEncoded) {
                                NormalizedPoint.decodeMultiStrokes(sig.strokesEncoded)
                            }
                            Surface(
                                onClick = {
                                    onSelectSignature(sig.id)
                                    onDismiss()
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White,
                                modifier = Modifier
                                    .size(116.dp, 64.dp)
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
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
                                    IconButton(
                                        onClick = { onDeleteSignature(sig.id) },
                                        modifier = Modifier.align(Alignment.TopEnd).size(24.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.DeleteOutline,
                                            contentDescription = "Delete signature",
                                            tint = Color.Gray,
                                            modifier = Modifier.size(14.dp)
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
                    Text("Sign Below", style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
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
                        .height(155.dp)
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
                        // Subtle signature baseline
                        val baseY = size.height * 0.78f
                        drawLine(
                            color = Color.LightGray,
                            start = androidx.compose.ui.geometry.Offset(24f, baseY),
                            end = androidx.compose.ui.geometry.Offset(size.width - 24f, baseY),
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
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSaveNewSignature(signatureLabel, strokes.toList(), inkColorArgb)
                    onDismiss()
                },
                enabled = strokes.isNotEmpty(),
                modifier = Modifier.testTag("save_signature_button")
            ) {
                Icon(Icons.Default.Draw, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Save & Place", maxLines = 1, softWrap = false)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", maxLines = 1, softWrap = false)
            }
        }
    )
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
    onStayInReader: () -> Unit
) {
    var copyTitle by remember(documentTitle) { mutableStateOf("$documentTitle (Annotated)") }

    AlertDialog(
        onDismissRequest = onStayInReader,
        title = { Text("Save Annotated PDF?", maxLines = 1, softWrap = false) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "You made edits ($annotationCount items). Save a separate annotated PDF copy so your original file stays untouched?",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = copyTitle,
                    onValueChange = { copyTitle = it },
                    label = { Text("New PDF Copy Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("exit_copy_title_input")
                )
                Button(
                    onClick = { onSaveAsNewCopy(copyTitle) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("exit_save_new_copy_button")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Save as New PDF Copy", maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    onClick = onKeepDraftAndExit,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("exit_keep_draft_button")
                ) {
                    Text("Keep Editable Draft & Exit", maxLines = 1, softWrap = false)
                }
                TextButton(
                    onClick = onOverwriteOriginal,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Overwrite Original PDF", color = MaterialTheme.colorScheme.error, maxLines = 1, softWrap = false)
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onStayInReader) {
                Text("Cancel", maxLines = 1, softWrap = false)
            }
        }
    )
}

/**
 * WPS Office & Google Drive-style Reader Tools & Quick Settings Sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WpsDriveToolsSheet(
    settings: UserSettingsState,
    autoScrollActive: Boolean,
    onToggleAutoScroll: () -> Unit,
    onToggleLandscapeSpread: (Boolean) -> Unit,
    onSelectRenderQuality: (PdfRenderQuality) -> Unit,
    onSelectRefreshRate: (RefreshRateMode) -> Unit,
    onToggleMasterSound: (Boolean) -> Unit,
    onExportPagePng: () -> Unit,
    onOpenReflowView: () -> Unit,
    onOpenPdfStudio: () -> Unit,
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
            Text("Reader Pro Tools", style = MaterialTheme.typography.headlineSmall, maxLines = 1, softWrap = false)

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
            }

            // Quick Action Tiles Row 2
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ProToolActionTile(
                    icon = Icons.Default.Build,
                    label = "PDF Studio",
                    onClick = { onDismiss(); onOpenPdfStudio() },
                    modifier = Modifier.weight(1f)
                )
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
                ProToolActionTile(
                    icon = Icons.Default.Info,
                    label = "File Info",
                    onClick = { onDismiss(); onShowDocInfo() },
                    modifier = Modifier.weight(1f)
                )
            }

            HorizontalDivider()

            // Landscape 1-Page vs 2-Page Spread Switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Landscape 2-Page Spread", style = MaterialTheme.typography.titleSmall, maxLines = 1, softWrap = false)
                    Text(
                        text = if (settings.landscapeTwoPageSpread) "2 pages side-by-side" else "1 full-width page",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }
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
