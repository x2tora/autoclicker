package com.xitora.autoclicker.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * ToraDS 2.0 native motion tokens built purely on Compose Foundation physics.
 */
object ToraMotion {
    val SnappySpring: SpringSpec<Float> = spring(
        dampingRatio = 0.80f,
        stiffness = 420f
    )

    val PressSpring: SpringSpec<Float> = spring(
        dampingRatio = 0.72f,
        stiffness = 520f
    )

    val MenuSpring: SpringSpec<Float> = spring(
        dampingRatio = 0.78f,
        stiffness = 380f
    )

    val SheetSpring: SpringSpec<Float> = spring(
        dampingRatio = 0.84f,
        stiffness = 310f
    )

    val PillSpring: SpringSpec<Float> = spring(
        dampingRatio = 0.76f,
        stiffness = 360f
    )

    val OverscrollReturnSpring: SpringSpec<Float> = spring(
        dampingRatio = 0.68f,
        stiffness = 280f
    )

    val FadeInSpec = tween<Float>(durationMillis = 220, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f))
    val FadeOutSpec = tween<Float>(durationMillis = 150, easing = CubicBezierEasing(0.4f, 0f, 1f, 1f))

    const val PRESS_SCALE_DEFAULT = 0.97f
}

/**
 * Elastic press scale modifier driven by a [InteractionSource].
 */
fun Modifier.toraPressScale(
    interactionSource: InteractionSource,
    enabled: Boolean = true,
    targetScale: Float = ToraMotion.PRESS_SCALE_DEFAULT
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && pressed) targetScale else 1f,
        animationSpec = ToraMotion.PressSpring,
        label = "toraPressScale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Pure Compose vertical elastic overscroll using [NestedScrollConnection].
 * Adds subtle tactile resistance and spring-back without Android ripple stretch artifacts.
 */
fun Modifier.elasticOverscroll(maxOffsetPx: Float = 120f): Modifier = composed {
    val offsetY = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    val connection = remember(maxOffsetPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val current = offsetY.value
                if (current != 0f && source == NestedScrollSource.UserInput) {
                    val opposing = (current > 0f && available.y < 0f) || (current < 0f && available.y > 0f)
                    if (opposing) {
                        val next = (current + available.y * 0.6f).let {
                            if ((current > 0f && it < 0f) || (current < 0f && it > 0f)) 0f else it
                        }
                        scope.launch { offsetY.snapTo(next) }
                        val consumed = (next - current) / 0.6f
                        return Offset(0f, consumed)
                    }
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source == NestedScrollSource.UserInput && available.y != 0f) {
                    val current = offsetY.value
                    val damping = 1f - (abs(current) / maxOffsetPx).coerceIn(0f, 0.85f)
                    val delta = available.y * 0.36f * damping
                    val next = (current + delta).coerceIn(-maxOffsetPx, maxOffsetPx)
                    scope.launch { offsetY.snapTo(next) }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (offsetY.value != 0f) {
                    offsetY.animateTo(0f, animationSpec = ToraMotion.OverscrollReturnSpring)
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (abs(available.y) > 40f && offsetY.value == 0f) {
                    val bump = (available.y * 0.012f).coerceIn(-32f, 32f)
                    offsetY.snapTo(bump)
                }
                if (offsetY.value != 0f) {
                    offsetY.animateTo(0f, animationSpec = ToraMotion.OverscrollReturnSpring)
                }
                return Velocity.Zero
            }
        }
    }

    this
        .nestedScroll(connection)
        .graphicsLayer {
            translationY = offsetY.value
        }
}
