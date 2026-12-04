package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.hypot

/**
 * Adaptive Frosted Glassy Plate Backdrop helpers for Landscape Trays, Pills, and Split Panes.
 * Combines a translucent multi-stop glass fill with a diagonal specular rim highlight
 * so controls stay legible over bright white PDF pages as well as dark/night pages.
 */
@Composable
fun folioGlassContainerColor(
    isAccent: Boolean = false,
    alphaBoost: Float = 0f
): Color {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.45f
    return when {
        isAccent && isDark -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = (0.86f + alphaBoost).coerceIn(0.6f, 0.96f))
        isAccent -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = (0.88f + alphaBoost).coerceIn(0.6f, 0.96f))
        isDark -> Color(0xFF151922).copy(alpha = (0.76f + alphaBoost).coerceIn(0.6f, 0.94f))
        else -> MaterialTheme.colorScheme.surface.copy(alpha = (0.78f + alphaBoost).coerceIn(0.6f, 0.94f))
    }
}

@Composable
fun folioGlassBrush(
    accentHighlighted: Boolean = false
): Brush {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.45f
    val primary = MaterialTheme.colorScheme.primary
    return if (isDark) {
        val top = if (accentHighlighted) {
            primary.copy(alpha = 0.26f)
        } else {
            Color(0xFF232936).copy(alpha = 0.80f)
        }
        val mid = Color(0xFF141821).copy(alpha = 0.74f)
        val bot = Color(0xFF0E1218).copy(alpha = 0.82f)
        Brush.verticalGradient(listOf(top, mid, bot))
    } else {
        val top = if (accentHighlighted) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.84f)
        } else {
            Color.White.copy(alpha = 0.84f)
        }
        val mid = MaterialTheme.colorScheme.surface.copy(alpha = 0.76f)
        val bot = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f)
        Brush.verticalGradient(listOf(top, mid, bot))
    }
}

@Composable
fun folioGlassBorderBrush(
    isFocusedOrSelected: Boolean = false
): Brush {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.45f
    val primary = MaterialTheme.colorScheme.primary
    return if (isFocusedOrSelected) {
        Brush.linearGradient(
            listOf(
                primary.copy(alpha = 0.90f),
                Color.White.copy(alpha = if (isDark) 0.42f else 0.75f),
                primary.copy(alpha = 0.65f)
            )
        )
    } else {
        Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = if (isDark) 0.26f else 0.78f),
                MaterialTheme.colorScheme.outline.copy(alpha = if (isDark) 0.28f else 0.22f),
                Color.White.copy(alpha = if (isDark) 0.12f else 0.36f)
            )
        )
    }
}

@Composable
fun FolioGlassySurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(18.dp),
    shadowElevation: Dp = 10.dp,
    accentHighlighted: Boolean = false,
    borderWidth: Dp = if (accentHighlighted) 1.4.dp else 1.0.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val glassBg = folioGlassBrush(accentHighlighted = accentHighlighted)
    val rimBrush = folioGlassBorderBrush(isFocusedOrSelected = accentHighlighted)
    Box(
        modifier = modifier
            .shadow(
                elevation = shadowElevation.coerceAtLeast(0.dp),
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.22f),
                spotColor = Color.Black.copy(alpha = 0.28f)
            )
            .clip(shape)
            .background(glassBg)
            .border(width = borderWidth, brush = rimBrush, shape = shape),
        content = content
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FolioGlassyPillButton(
    onClick: () -> Unit,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    shape: Shape = RoundedCornerShape(12.dp),
    selectedColor: Color = MaterialTheme.colorScheme.primary,
    unselectedColor: Color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.56f),
    selectedContentColor: Color = MaterialTheme.colorScheme.onPrimary,
    unselectedContentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    content: @Composable () -> Unit
) {
    val bg by animateColorAsState(
        targetValue = if (selected) selectedColor else unselectedColor,
        animationSpec = tween(160),
        label = "glassyPillBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) selectedContentColor else unselectedContentColor,
        animationSpec = tween(160),
        label = "glassyPillFg"
    )
    val elev by animateDpAsState(
        targetValue = if (selected) 5.dp else 0.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "glassyPillElev"
    )
    Surface(
        shape = shape,
        color = bg,
        contentColor = fg,
        shadowElevation = elev.coerceAtLeast(0.dp),
        modifier = modifier
            .border(
                width = if (selected) 1.dp else 0.6.dp,
                color = if (selected) Color.White.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.16f),
                shape = shape
            )
            .clip(shape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        content()
    }
}

@Composable
fun rememberSpringSelectionScale(
    selected: Boolean,
    selectedScale: Float = 1.07f
): State<Float> = animateFloatAsState(
    targetValue = if (selected) selectedScale else 1f,
    animationSpec = spring(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMediumLow
    ),
    label = "springSelectionScale"
)

/**
 * Messenger-like Balloon Hold Gesture for the Eraser tool button:
 * - Short tap -> invokes [onTap]
 * - Dragging past touchSlop -> yields cleanly to parent LazyRow/LazyColumn scrolling
 * - Holding >= 260ms -> continuously inflates eraser width up to 200% (72f),
 *   pops down like an overfilled balloon to minimum (2.0f), and repeats while held;
 *   releasing stops immediately at whatever size was reached!
 */
fun Modifier.eraserBalloonHoldGesture(
    currentWidthProvider: () -> Float,
    onTap: () -> Unit,
    onBalloonStart: () -> Unit,
    onBalloonWidthChanged: (Float) -> Unit,
    onBalloonActiveChanged: (Boolean, Float) -> Unit
): Modifier = composed {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val latestOnTap by rememberUpdatedState(onTap)
    val latestOnBalloonStart by rememberUpdatedState(onBalloonStart)
    val latestOnWidthChanged by rememberUpdatedState(onBalloonWidthChanged)
    val latestOnActiveChanged by rememberUpdatedState(onBalloonActiveChanged)

    this.pointerInput(Unit) {
        val touchSlop = viewConfiguration.touchSlop
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val startPos = down.position
            val downTimeMs = System.currentTimeMillis()
            var isBalloonMode = false
            var cancelledByMove = false
            var currentW = currentWidthProvider().coerceIn(2f, 72f)
            var lastStepBucket = -1

            val balloonJob = scope.launch {
                delay(260L)
                isBalloonMode = true
                latestOnBalloonStart()
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                latestOnActiveChanged(true, currentW)

                while (isActive) {
                    delay(16L)
                    currentW += 0.84f // Smooth 2f -> 72f (200%) in ~1.35s
                    if (currentW >= 72f) {
                        currentW = 72f
                        latestOnWidthChanged(currentW)
                        latestOnActiveChanged(true, currentW)
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        delay(110L)
                        // Pop like an air-released balloon right back to minimum size!
                        currentW = 2.0f
                        lastStepBucket = -1
                        latestOnWidthChanged(currentW)
                        latestOnActiveChanged(true, currentW)
                        delay(110L)
                    } else {
                        val bucket = (currentW / 9f).toInt()
                        if (bucket != lastStepBucket) {
                            lastStepBucket = bucket
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        latestOnWidthChanged(currentW)
                        latestOnActiveChanged(true, currentW)
                    }
                }
            }

            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val ch = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                    if (ch == null || ch.changedToUpIgnoreConsumed() || !ch.pressed) {
                        if (isBalloonMode) {
                            ch?.consume()
                        } else if (!cancelledByMove && (System.currentTimeMillis() - downTimeMs) < 260L) {
                            latestOnTap()
                        }
                        break
                    }
                    if (!isBalloonMode) {
                        val moved = hypot(ch.position.x - startPos.x, ch.position.y - startPos.y)
                        if (moved > touchSlop) {
                            cancelledByMove = true
                            balloonJob.cancel()
                            break
                        }
                    } else {
                        ch.consume()
                    }
                }
            } finally {
                balloonJob.cancel()
                if (isBalloonMode) {
                    latestOnActiveChanged(false, currentW)
                }
            }
        }
    }
}

@Composable
fun EraserBalloonSizePopup(
    visible: Boolean,
    widthPt: Float,
    offset: IntOffset = IntOffset(0, -145)
) {
    if (!visible) return
    val pct = ((widthPt / 36f) * 100f).toInt().coerceIn(5, 200)
    val bubbleDiameter = (22f + (widthPt.coerceIn(2f, 72f) / 72f) * 48f).dp
    Popup(
        alignment = Alignment.TopCenter,
        offset = offset,
        properties = PopupProperties(focusable = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            shadowElevation = 12.dp,
            modifier = Modifier
                .border(1.4.dp, Color(0xFF38BDF8), RoundedCornerShape(22.dp))
                .testTag("eraser_balloon_indicator")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier.size(72.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(bubbleDiameter)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        Color(0xFFE0F2FE),
                                        Color(0xFF7DD3FC).copy(alpha = 0.72f),
                                        Color(0xFF0284C7).copy(alpha = 0.88f)
                                    )
                                )
                            )
                            .border(1.5.dp, Color(0xFF38BDF8), CircleShape)
                    )
                }
                Text(
                    text = if (pct >= 200) "MAX 200%" else "Eraser $pct%",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 12.sp,
                    color = if (pct >= 180) Color(0xFF0284C7) else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

