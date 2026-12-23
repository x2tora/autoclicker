package com.xitora.autoclicker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.xitora.autoclicker.ui.components.tora.CollapsingTopBar
import com.xitora.autoclicker.ui.components.tora.ToraBadge
import com.xitora.autoclicker.ui.components.tora.ToraButton
import com.xitora.autoclicker.ui.components.tora.ToraButtonStyle
import com.xitora.autoclicker.ui.components.tora.ToraCard
import com.xitora.autoclicker.ui.components.tora.ToraIconButton
import com.xitora.autoclicker.ui.icons.ToraDuotoneIcon
import com.xitora.autoclicker.ui.icons.ToraIcons
import com.xitora.autoclicker.ui.theme.ToraTheme
import com.xitora.autoclicker.ui.theme.elasticOverscroll

@Composable
fun GuideScreen(
    isAccessibilityEnabled: Boolean,
    onBack: (() -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenAppInfoSettings: () -> Unit
) {
    val colors = ToraTheme.colors

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
    ) {
        CollapsingTopBar(
            title = "가이드",
            subtitle = "안정적인 자동 클릭 동작을 위한 필수 설정",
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

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .elasticOverscroll(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = if (onBack == null) 104.dp else 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ToraCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isAccessibilityEnabled) colors.successSoft else colors.warningSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                ToraDuotoneIcon(
                                    icon = if (isAccessibilityEnabled) ToraIcons.CheckCircle else ToraIcons.Warning,
                                    tint = if (isAccessibilityEnabled) colors.onSuccessSoft else colors.onWarningSoft,
                                    size = 20.dp
                                )
                            }
                            Column {
                                BasicText(
                                    text = "접근성 서비스",
                                    style = ToraTheme.typography.titleSmall.copy(color = colors.textPrimary)
                                )
                                BasicText(
                                    text = "화면 위 터치·스크롤·이미지 감지에 필수",
                                    style = ToraTheme.typography.bodySmall.copy(color = colors.textTertiary)
                                )
                            }
                        }
                        ToraBadge(
                            text = if (isAccessibilityEnabled) "활성" else "꺼짐",
                            backgroundColor = if (isAccessibilityEnabled) colors.successSoft else colors.warningSoft,
                            contentColor = if (isAccessibilityEnabled) colors.onSuccessSoft else colors.onWarningSoft
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    ToraButton(
                        text = "접근성 설정 열기",
                        style = ToraButtonStyle.PRIMARY,
                        onClick = onOpenAccessibilitySettings,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                ToraCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        BasicText(
                            text = "제한된 설정이 표시되는 경우",
                            style = ToraTheme.typography.titleSmall.copy(color = colors.textPrimary)
                        )
                        BasicText(
                            text = "Android 13 이상에서 APK로 직접 설치한 앱은 앱 정보 화면 우측 상단 메뉴(⋮)에서 '제한된 설정 허용'을 먼저 켜야 합니다.",
                            style = ToraTheme.typography.bodyMedium.copy(color = colors.textSecondary)
                        )
                        ToraButton(
                            text = "앱 정보 열기",
                            style = ToraButtonStyle.SECONDARY,
                            onClick = onOpenAppInfoSettings,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            item {
                ToraCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        BasicText(
                            text = "배터리 최적화 예외 권장",
                            style = ToraTheme.typography.titleSmall.copy(color = colors.textPrimary)
                        )
                        BasicText(
                            text = "장시간 실행 시 OS가 서비스를 강제 종료하지 않도록 배터리 사용 설정을 '제한 없음'으로 변경하는 것을 권장합니다.",
                            style = ToraTheme.typography.bodyMedium.copy(color = colors.textSecondary)
                        )
                    }
                }
            }
        }
    }
}
