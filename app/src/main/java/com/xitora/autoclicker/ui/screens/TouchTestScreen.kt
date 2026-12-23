package com.xitora.autoclicker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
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
import androidx.compose.ui.unit.dp
import com.xitora.autoclicker.ui.components.tora.CollapsingTopBar
import com.xitora.autoclicker.ui.components.tora.OdometerText
import com.xitora.autoclicker.ui.components.tora.ToraButton
import com.xitora.autoclicker.ui.components.tora.ToraButtonStyle
import com.xitora.autoclicker.ui.components.tora.ToraCard
import com.xitora.autoclicker.ui.components.tora.ToraIconButton
import com.xitora.autoclicker.ui.icons.ToraDuotoneIcon
import com.xitora.autoclicker.ui.icons.ToraIcons
import com.xitora.autoclicker.ui.theme.ToraTheme

@Composable
fun TouchTestScreen(
    onBack: (() -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null
) {
    val colors = ToraTheme.colors
    var tapCount by remember { mutableIntStateOf(0) }
    var lastTapMs by remember { mutableLongStateOf(0L) }
    var lastIntervalMs by remember { mutableLongStateOf(0L) }
    var lastCoord by remember { mutableStateOf("-") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
    ) {
        CollapsingTopBar(
            title = "터치 테스트",
            subtitle = "오버레이 반응 속도와 좌표를 점검하세요",
            collapsedFraction = 0f,
            onBackClick = onBack,
            actions = {
                if (onOpenSettings != null) {
                    ToraIconButton(
                        icon = ToraIcons.Settings,
                        onClick = onOpenSettings,
                        contentDescription = "설정"
                    )
                }
            }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = if (onBack == null) 96.dp else 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ToraCard(modifier = Modifier.weight(1f), contentPadding = PaddingValues(14.dp)) {
                    BasicText(
                        text = "누적 터치",
                        style = ToraTheme.typography.labelSmall.copy(color = colors.textTertiary)
                    )
                    Spacer(Modifier.height(4.dp))
                    OdometerText(
                        text = tapCount.toString(),
                        style = ToraTheme.typography.metricLarge,
                        color = colors.brand
                    )
                }
                ToraCard(modifier = Modifier.weight(1f), contentPadding = PaddingValues(14.dp)) {
                    BasicText(
                        text = "최근 간격",
                        style = ToraTheme.typography.labelSmall.copy(color = colors.textTertiary)
                    )
                    Spacer(Modifier.height(4.dp))
                    OdometerText(
                        text = if (lastIntervalMs > 0L) "${lastIntervalMs}ms" else "-",
                        style = ToraTheme.typography.metricLarge,
                        color = colors.success
                    )
                }
            }

            ToraCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BasicText(
                        text = "마지막 터치 좌표",
                        style = ToraTheme.typography.bodyMedium.copy(color = colors.textSecondary)
                    )
                    BasicText(
                        text = lastCoord,
                        style = ToraTheme.typography.code.copy(color = colors.textPrimary)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.border, RoundedCornerShape(20.dp))
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val now = System.currentTimeMillis()
                            if (lastTapMs > 0L) lastIntervalMs = now - lastTapMs
                            lastTapMs = now
                            tapCount++
                            lastCoord = "${offset.x.toInt()}, ${offset.y.toInt()}"
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(colors.brandSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        ToraDuotoneIcon(
                            icon = ToraIcons.Touch,
                            tint = colors.onBrandSoft,
                            size = 30.dp
                        )
                    }
                    BasicText(
                        text = "이 영역을 터치하거나 오버레이를 실행해 테스트하세요",
                        style = ToraTheme.typography.bodyMedium.copy(color = colors.textSecondary)
                    )
                }
            }

            ToraButton(
                text = "카운터 초기화",
                icon = ToraIcons.Refresh,
                style = ToraButtonStyle.SECONDARY,
                onClick = {
                    tapCount = 0
                    lastTapMs = 0L
                    lastIntervalMs = 0L
                    lastCoord = "-"
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
