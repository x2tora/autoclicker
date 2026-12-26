package com.xitora.autoclicker.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.xitora.autoclicker.ui.components.IrisOdometerText
import com.xitora.autoclicker.ui.icons.SolarIcons
import com.xitora.autoclicker.ui.theme.iris.IrisContainerCard
import com.xitora.autoclicker.ui.theme.iris.IrisDesign
import com.xitora.autoclicker.ui.theme.iris.IrisHairlineGroup
import com.xitora.autoclicker.ui.theme.rememberAppSemanticColors
import dev.irisui.buttons.IrisSecondaryButton
import dev.irisui.content.IrisIconTile
import dev.irisui.content.IrisListItem
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.effects.IrisHaptic
import dev.irisui.effects.LocalColorOSHaptics
import dev.irisui.effects.persistentGlow
import dev.irisui.effects.softShadow
import dev.irisui.effects.touchGlow
import dev.irisui.navigation.IrisBackButton
import dev.irisui.navigation.IrisLargeTitleScaffold
import kotlinx.coroutines.launch

@Composable
fun TouchTestScreen(
    onBack: () -> Unit,
) {
    val colors = IrisTheme.colors
    val surfaces = IrisDesign.surfaces
    val spacing = IrisDesign.spacing
    val motion = IrisDesign.motion
    val semantic = rememberAppSemanticColors()
    val haptics = LocalColorOSHaptics.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    var tapCount by remember { mutableIntStateOf(0) }
    var lastTapMs by remember { mutableLongStateOf(0L) }
    var lastIntervalMs by remember { mutableLongStateOf(0L) }
    var lastCoord by remember { mutableStateOf("-") }
    var lastTapOffset by remember { mutableStateOf(Offset.Unspecified) }

    val iconPulse = remember { Animatable(1f) }
    val rippleProgress = remember { Animatable(1f) }

    val padShape = IrisDesign.shapes.xl

    IrisLargeTitleScaffold(
        title = "터치 테스트",
        subtitle = "오버레이 반응 속도와 좌표를 점검하세요",
        scrollOffset = { scrollState.value.toFloat() },
        navigationIcon = { IrisBackButton(onBack) },
    ) { padding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            val padHeight = (maxHeight - 336.dp).coerceAtLeast(240.dp)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(bottom = spacing.lg),
            ) {
                LargeTitle()

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.md),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        IrisContainerCard(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(spacing.sm),
                        ) {
                            IrisText(
                                text = "누적 터치",
                                style = IrisDesign.type.caption,
                                color = colors.contentSecondary,
                            )
                            Spacer(Modifier.height(spacing.xs))
                            IrisOdometerText(
                                text = tapCount.toString(),
                                style = IrisDesign.type.numericDisplay.copy(fontWeight = FontWeight.Bold),
                                color = colors.accentText,
                            )
                        }
                        IrisContainerCard(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(spacing.sm),
                        ) {
                            IrisText(
                                text = "최근 간격",
                                style = IrisDesign.type.caption,
                                color = colors.contentSecondary,
                            )
                            Spacer(Modifier.height(spacing.xs))
                            IrisOdometerText(
                                text = if (lastIntervalMs > 0L) "${lastIntervalMs}ms" else "-",
                                style = IrisDesign.type.numericDisplay.copy(fontWeight = FontWeight.Bold),
                                color = semantic.success,
                            )
                        }
                    }

                    IrisHairlineGroup {
                        item {
                            IrisListItem(
                                headline = "마지막 터치 좌표",
                                trailing = {
                                    IrisText(
                                        text = lastCoord,
                                        style = IrisDesign.type.numericBodySmall,
                                        color = colors.contentSecondary,
                                    )
                                },
                            )
                        }
                    }

                    val padAmbient = when {
                        tapCount > 0 -> Modifier.persistentGlow(
                            color = colors.accent,
                            spread = 14.dp,
                            offsetY = 4.dp,
                            alpha = if (surfaces.isDark) 0.22f else 0.14f,
                        )
                        !surfaces.isDark -> Modifier.softShadow(
                            shape = padShape,
                            blur = 14.dp,
                            color = surfaces.shadowAmbient,
                            offsetY = 4.dp,
                            cutOut = false,
                        )
                        else -> Modifier
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(padHeight)
                            .then(padAmbient)
                            .clip(padShape)
                            .background(surfaces.surfaceBase)
                            .border(
                                width = 0.75.dp,
                                brush = Brush.verticalGradient(listOf(surfaces.heroRimTop, surfaces.heroRimBottom)),
                                shape = padShape,
                            )
                            .touchGlow(strength = 0.22f, radius = 140.dp)
                            .pointerInput(Unit) {
                                detectTapGestures { offset ->
                                    val now = System.currentTimeMillis()
                                    if (lastTapMs > 0L) lastIntervalMs = now - lastTapMs
                                    lastTapMs = now
                                    tapCount++
                                    lastCoord = "${offset.x.toInt()}, ${offset.y.toInt()}"
                                    lastTapOffset = offset
                                    haptics.perform(IrisHaptic.Tap)
                                    scope.launch {
                                        iconPulse.snapTo(0.88f)
                                        iconPulse.animateTo(1f, animationSpec = motion.bouncyFloat)
                                    }
                                    scope.launch {
                                        rippleProgress.snapTo(0f)
                                        rippleProgress.animateTo(1f, animationSpec = motion.smoothFloat)
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val p = rippleProgress.value
                            if (lastTapOffset != Offset.Unspecified && p < 1f) {
                                val radius = 16.dp.toPx() + p * 96.dp.toPx()
                                drawCircle(
                                    color = colors.accent.copy(alpha = (1f - p) * 0.12f),
                                    radius = radius,
                                    center = lastTapOffset,
                                )
                                drawCircle(
                                    color = colors.accent.copy(alpha = (1f - p) * 0.36f),
                                    radius = radius,
                                    center = lastTapOffset,
                                    style = Stroke(width = (1f - p) * 3.dp.toPx() + 0.5.dp.toPx()),
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.padding(spacing.xl),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            IrisIconTile(
                                icon = SolarIcons.Touch,
                                color = colors.accent,
                                size = 56.dp,
                                shape = IrisDesign.shapes.pill,
                                modifier = Modifier.graphicsLayer {
                                    val s = iconPulse.value
                                    scaleX = s
                                    scaleY = s
                                },
                            )
                            IrisText(
                                text = "이 영역을 터치하거나 오버레이를 실행해 테스트하세요",
                                style = IrisDesign.type.bodySmall,
                                color = colors.contentSecondary,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }

                    IrisSecondaryButton(
                        text = "카운터 초기화",
                        leadingIcon = SolarIcons.Refresh,
                        onClick = {
                            tapCount = 0
                            lastTapMs = 0L
                            lastIntervalMs = 0L
                            lastCoord = "-"
                            lastTapOffset = Offset.Unspecified
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
