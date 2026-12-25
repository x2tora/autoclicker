package com.xitora.autoclicker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.xitora.autoclicker.ui.components.IrisOdometerText
import com.xitora.autoclicker.ui.icons.SolarIcons
import com.xitora.autoclicker.ui.theme.rememberAppSemanticColors
import dev.irisui.buttons.IrisSecondaryButton
import dev.irisui.content.IrisCard
import dev.irisui.content.IrisGroupedList
import dev.irisui.content.IrisIconTile
import dev.irisui.content.IrisListItem
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.effects.touchGlow
import dev.irisui.navigation.IrisBackButton
import dev.irisui.navigation.IrisLargeTitleScaffold

@Composable
fun TouchTestScreen(
    onBack: () -> Unit,
) {
    val colors = IrisTheme.colors
    val semantic = rememberAppSemanticColors()

    var tapCount by remember { mutableIntStateOf(0) }
    var lastTapMs by remember { mutableLongStateOf(0L) }
    var lastIntervalMs by remember { mutableLongStateOf(0L) }
    var lastCoord by remember { mutableStateOf("-") }

    IrisLargeTitleScaffold(
        title = "터치 테스트",
        subtitle = "오버레이 반응 속도와 좌표를 점검하세요",
        scrollOffset = { 0f },
        navigationIcon = { IrisBackButton(onBack) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            LargeTitle()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(start = 16.dp, end = 16.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    IrisCard(modifier = Modifier.weight(1f), contentPadding = PaddingValues(14.dp)) {
                        IrisText(
                            text = "누적 터치",
                            style = IrisTheme.typography.caption,
                            color = colors.contentSecondary,
                        )
                        Spacer(Modifier.height(4.dp))
                        IrisOdometerText(
                            text = tapCount.toString(),
                            style = IrisTheme.typography.numeric.copy(fontWeight = FontWeight.Bold),
                            color = colors.accentText,
                        )
                    }
                    IrisCard(modifier = Modifier.weight(1f), contentPadding = PaddingValues(14.dp)) {
                        IrisText(
                            text = "최근 간격",
                            style = IrisTheme.typography.caption,
                            color = colors.contentSecondary,
                        )
                        Spacer(Modifier.height(4.dp))
                        IrisOdometerText(
                            text = if (lastIntervalMs > 0L) "${lastIntervalMs}ms" else "-",
                            style = IrisTheme.typography.numeric.copy(fontWeight = FontWeight.Bold),
                            color = semantic.success,
                        )
                    }
                }

                IrisGroupedList {
                    item {
                        IrisListItem(
                            headline = "마지막 터치 좌표",
                            value = lastCoord,
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(IrisTheme.shapes.card)
                        .background(colors.surface)
                        .touchGlow(strength = 0.22f, radius = 140.dp)
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                val now = System.currentTimeMillis()
                                if (lastTapMs > 0L) lastIntervalMs = now - lastTapMs
                                lastTapMs = now
                                tapCount++
                                lastCoord = "${offset.x.toInt()}, ${offset.y.toInt()}"
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        IrisIconTile(
                            icon = SolarIcons.Touch,
                            color = colors.accent,
                            size = 56.dp,
                            shape = IrisTheme.shapes.pill,
                        )
                        IrisText(
                            text = "이 영역을 터치하거나 오버레이를 실행해 테스트하세요",
                            style = IrisTheme.typography.bodySmall,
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
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
