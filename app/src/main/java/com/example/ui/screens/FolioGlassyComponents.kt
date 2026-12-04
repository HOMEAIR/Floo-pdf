package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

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
                elevation = shadowElevation,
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

@Composable
fun FolioGlassyPillButton(
    onClick: () -> Unit,
    selected: Boolean,
    modifier: Modifier = Modifier,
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
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "glassyPillElev"
    )
    Surface(
        onClick = onClick,
        shape = shape,
        color = bg,
        contentColor = fg,
        shadowElevation = elev,
        modifier = modifier.border(
            width = if (selected) 1.dp else 0.6.dp,
            color = if (selected) Color.White.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.16f),
            shape = shape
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
