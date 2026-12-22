package com.xitora.autoclicker.ui.components.tora

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.xitora.autoclicker.ui.icons.ToraDuotoneIcon
import com.xitora.autoclicker.ui.icons.ToraIcons
import com.xitora.autoclicker.ui.theme.ToraTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class RefreshPhase {
    IDLE,
    PULLING,
    READY,
    REFRESHING,
    DONE
}

/**
 * Pure Compose Foundation PullToRefresh:
 * - Rotating Canvas ring + status text + completion checkmark
 * - Minimum 320ms settle guard so fast local refreshes feel composed
 * - 20s timeout guard so spinner never gets stuck indefinitely
 */
@Composable
fun ToraPullToRefresh(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val colors = ToraTheme.colors
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val triggerPx = with(density) { 68.dp.toPx() }
    val maxPullPx = with(density) { 108.dp.toPx() }

    var pullDistance by remember { mutableFloatStateOf(0f) }
    var phase by remember { mutableStateOf(RefreshPhase.IDLE) }
    var refreshStartMs by remember { mutableStateOf(0L) }
    var wasHapticFired by remember { mutableStateOf(false) }

    // Manage transitions when external isRefreshing toggles + 320ms min settle + 20s timeout guard
    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            phase = RefreshPhase.REFRESHING
            refreshStartMs = System.currentTimeMillis()
            pullDistance = triggerPx
            // 20-second safety timeout
            delay(20_000L)
            if (phase == RefreshPhase.REFRESHING) {
                phase = RefreshPhase.IDLE
                pullDistance = 0f
            }
        } else if (phase == RefreshPhase.REFRESHING) {
            val elapsed = System.currentTimeMillis() - refreshStartMs
            val waitMs = (320L - elapsed).coerceAtLeast(0L)
            if (waitMs > 0L) delay(waitMs)
            phase = RefreshPhase.DONE
            delay(380L)
            phase = RefreshPhase.IDLE
            pullDistance = 0f
            wasHapticFired = false
        }
    }

    var spinAngle by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(phase) {
        while (phase == RefreshPhase.REFRESHING) {
            spinAngle = (spinAngle + 14f) % 360f
            delay(16L)
        }
    }

    val nestedScrollConnection = remember(triggerPx, maxPullPx, isRefreshing) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y < 0f && pullDistance > 0f &&
                    phase != RefreshPhase.REFRESHING
                ) {
                    val consumed = available.y.coerceAtLeast(-pullDistance)
                    pullDistance = (pullDistance + consumed).coerceAtLeast(0f)
                    phase = when {
                        pullDistance >= triggerPx -> RefreshPhase.READY
                        pullDistance > 6f -> RefreshPhase.PULLING
                        else -> RefreshPhase.IDLE
                    }
                    return Offset(0f, consumed)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f &&
                    phase != RefreshPhase.REFRESHING && phase != RefreshPhase.DONE
                ) {
                    val damp = 1f - (pullDistance / maxPullPx).coerceIn(0f, 0.72f)
                    pullDistance = (pullDistance + available.y * 0.55f * damp).coerceIn(0f, maxPullPx)
                    val nextPhase = if (pullDistance >= triggerPx) RefreshPhase.READY else RefreshPhase.PULLING
                    if (nextPhase == RefreshPhase.READY && !wasHapticFired) {
                        wasHapticFired = true
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    } else if (nextPhase == RefreshPhase.PULLING) {
                        wasHapticFired = false
                    }
                    phase = nextPhase
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (phase == RefreshPhase.READY && !isRefreshing) {
                    phase = RefreshPhase.REFRESHING
                    refreshStartMs = System.currentTimeMillis()
                    pullDistance = triggerPx
                    onRefresh()
                    // Local fallback guard in case caller finishes synchronously without toggling flag
                    scope.launch {
                        delay(380L)
                        if (phase == RefreshPhase.REFRESHING && !isRefreshing) {
                            phase = RefreshPhase.DONE
                            delay(340L)
                            phase = RefreshPhase.IDLE
                            pullDistance = 0f
                            wasHapticFired = false
                        }
                    }
                } else if (phase == RefreshPhase.PULLING) {
                    pullDistance = 0f
                    phase = RefreshPhase.IDLE
                    wasHapticFired = false
                }
                return Velocity.Zero
            }
        }
    }

    val progress = (pullDistance / triggerPx).coerceIn(0f, 1f)
    val indicatorVisible = pullDistance > 8f || phase == RefreshPhase.REFRESHING || phase == RefreshPhase.DONE

    Box(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(nestedScrollConnection)
    ) {
        if (indicatorVisible) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .align(Alignment.TopCenter)
                    .graphicsLayer {
                        alpha = if (phase == RefreshPhase.DONE || phase == RefreshPhase.REFRESHING) 1f else progress
                        translationY = (pullDistance - with(density) { 46.dp.toPx() }).coerceAtLeast(with(density) { 4.dp.toPx() })
                    },
                contentAlignment = Alignment.Center
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AnimatedContent(
                        targetState = phase == RefreshPhase.DONE,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "ptrIcon"
                    ) { isDone ->
                        if (isDone) {
                            ToraDuotoneIcon(
                                icon = ToraIcons.CheckCircle,
                                tint = colors.success,
                                size = 20.dp
                            )
                        } else {
                            Canvas(modifier = Modifier.size(18.dp)) {
                                val stroke = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                                drawCircle(
                                    color = colors.border,
                                    style = stroke
                                )
                                val sweep = if (phase == RefreshPhase.REFRESHING) 220f else 320f * progress
                                val start = if (phase == RefreshPhase.REFRESHING) spinAngle else -90f
                                drawArc(
                                    color = colors.brand,
                                    startAngle = start,
                                    sweepAngle = sweep,
                                    useCenter = false,
                                    style = stroke
                                )
                            }
                        }
                    }

                    val label = when (phase) {
                        RefreshPhase.PULLING -> "당겨서 새로고침"
                        RefreshPhase.READY -> "놓으면 새로고침"
                        RefreshPhase.REFRESHING -> "동기화 중..."
                        RefreshPhase.DONE -> "완료"
                        RefreshPhase.IDLE -> ""
                    }
                    BasicText(
                        text = label,
                        style = ToraTheme.typography.labelMedium.copy(color = colors.textSecondary)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset { IntOffset(0, pullDistance.roundToInt()) }
        ) {
            content()
        }
    }
}
