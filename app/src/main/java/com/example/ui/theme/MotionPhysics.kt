package com.example.ui.theme

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Ultra-smooth 120fps-tuned motion physics for Folio PDF.
 * Uses Emphasized Decelerate curves and critically damped springs so every
 * screen open, screen close, card tap, and list scroll feels weightless and fluid.
 */
object FolioMotion {
    // Material 3 Emphasized Decelerate / iOS Fluid Deceleration curve
    val FluidEaseOut = CubicBezierEasing(0.18f, 0.92f, 0.24f, 1.0f)
    val FluidEaseInOut = CubicBezierEasing(0.32f, 0.0f, 0.16f, 1.0f)

    fun <T> silkySpring() = spring<T>(
        dampingRatio = 0.88f,
        stiffness = 380f
    )

    fun <T> snappyBouncySpring() = spring<T>(
        dampingRatio = 0.72f,
        stiffness = 460f
    )

    fun <T> softSettleSpring() = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 320f
    )

    /**
     * Ultra-smooth screen Open / Close transition:
     * - Opening a screen: gently glides in from 8% right + scales from 0.965f -> 1f with fade.
     * - Closing back to Dashboard: gracefully recedes to 6% right + scales 1f -> 0.955f while Dashboard expands back from 0.97f -> 1f.
     */
    fun screenOpenCloseTransition(isOpeningChild: Boolean): ContentTransform {
        val enterDuration = 340
        val exitDuration = 260
        return if (isOpeningChild) {
            (slideInHorizontally(
                animationSpec = tween(enterDuration, easing = FluidEaseOut),
                initialOffsetX = { (it * 0.08f).toInt() }
            ) + scaleIn(
                animationSpec = tween(enterDuration, easing = FluidEaseOut),
                initialScale = 0.965f
            ) + fadeIn(
                animationSpec = tween(220, easing = FluidEaseOut)
            )) togetherWith (scaleOut(
                animationSpec = tween(exitDuration, easing = FluidEaseInOut),
                targetScale = 0.975f
            ) + fadeOut(
                animationSpec = tween(200, easing = FluidEaseInOut)
            ))
        } else {
            (scaleIn(
                animationSpec = tween(enterDuration, easing = FluidEaseOut),
                initialScale = 0.972f
            ) + fadeIn(
                animationSpec = tween(240, easing = FluidEaseOut)
            )) togetherWith (slideOutHorizontally(
                animationSpec = tween(exitDuration, easing = FluidEaseInOut),
                targetOffsetX = { (it * 0.08f).toInt() }
            ) + scaleOut(
                animationSpec = tween(exitDuration, easing = FluidEaseInOut),
                targetScale = 0.955f
            ) + fadeOut(
                animationSpec = tween(200, easing = FluidEaseInOut)
            ))
        }
    }
}

/**
 * Adds ultra-smooth physical press-scale feedback to any interactive surface/card.
 */
fun Modifier.smoothPressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.965f
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = FolioMotion.snappyBouncySpring(),
        label = "press_scale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun rememberSilkyFlingBehavior(): FlingBehavior {
    val decaySpec = rememberSplineBasedDecay<Float>()
    return androidx.compose.runtime.remember(decaySpec) {
        object : FlingBehavior {
            override suspend fun androidx.compose.foundation.gestures.ScrollScope.performFling(
                initialVelocity: Float
            ): Float {
                if (kotlin.math.abs(initialVelocity) <= 1f) return initialVelocity
                var velocityLeft = initialVelocity
                var lastValue = 0f
                val state = androidx.compose.animation.core.AnimationState(
                    initialValue = 0f,
                    initialVelocity = initialVelocity
                )
                state.animateDecay(decaySpec) {
                    val delta = value - lastValue
                    val consumed = scrollBy(delta)
                    lastValue = value
                    velocityLeft = this.velocity
                    if (kotlin.math.abs(delta - consumed) > 0.5f) {
                        cancelAnimation()
                    }
                }
                return velocityLeft
            }
        }
    }
}
