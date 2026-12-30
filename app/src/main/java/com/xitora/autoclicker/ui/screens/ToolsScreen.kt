package com.xitora.autoclicker.ui.screens

import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.xitora.autoclicker.model.ClickPreset
import com.xitora.autoclicker.model.OverlayRuntimeState
import com.xitora.autoclicker.ui.components.IrisCompactButton
import com.xitora.autoclicker.ui.components.IrisStatusPill
import com.xitora.autoclicker.ui.icons.SolarIcons
import com.xitora.autoclicker.ui.theme.iris.IrisContainerCard
import com.xitora.autoclicker.ui.theme.iris.IrisDesign
import com.xitora.autoclicker.ui.theme.iris.IrisHairlineGroup
import com.xitora.autoclicker.ui.theme.iris.IrisHeroCard
import com.xitora.autoclicker.ui.theme.rememberAppSemanticColors
import dev.irisui.buttons.IrisPrimaryButton
import dev.irisui.content.IrisIconTile
import dev.irisui.content.IrisListIcon
import dev.irisui.content.IrisListItem
import dev.irisui.content.IrisSectionHeader
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme

@Composable
fun ToolsScreen(
    runtime: OverlayRuntimeState,
    listState: LazyListState,
    contentPadding: PaddingValues,
    largeTitle: @Composable () -> Unit,
    onOpenTouchTest: () -> Unit,
    onOpenGuide: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenSettings: () -> Unit,
    onImportJson: (String) -> Result<ClickPreset>,
    onRefresh: () -> Unit,
    onFeedback: (String) -> Unit,
) {
    val context = LocalContext.current
    val colors = IrisTheme.colors
    val surfaces = IrisDesign.surfaces
    val spacing = IrisDesign.spacing
    val semantic = rememberAppSemanticColors()

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
    ) {
        item(key = "large_title") {
            largeTitle()
        }

        // 1) Hero Touch Test card (Emerald action)
        item(key = "touch_test_hero") {
            Box(Modifier.padding(horizontal = spacing.md)) {
                IrisHeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    glowColor = surfaces.actionStart,
                    borderColor = surfaces.actionStart.copy(alpha = 0.28f),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        IrisIconTile(
                            icon = SolarIcons.Touch,
                            color = surfaces.actionStart,
                            size = 44.dp,
                            shape = IrisDesign.shapes.xs,
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                        ) {
                            IrisText(text = "터치 테스트", style = IrisDesign.type.titleMedium)
                            IrisText(
                                text = "오버레이 반응 속도와 터치 좌표를 직접 확인하세요",
                                style = IrisDesign.type.bodySmall,
                                color = colors.contentSecondary,
                            )
                        }
                    }
                    Spacer(Modifier.height(spacing.md))
                    IrisPrimaryButton(
                        text = "테스트 시작",
                        leadingIcon = SolarIcons.Touch,
                        color = surfaces.actionStart,
                        onClick = onOpenTouchTest,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // 2) Accessibility permission & guide card
        item(key = "permission_card") {
            Box(Modifier.padding(start = spacing.md, end = spacing.md, top = spacing.sm)) {
                val enabled = runtime.isAccessibilityEnabled
                IrisContainerCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = if (enabled) surfaces.surfaceBase else surfaces.actionWarningSoft,
                    borderColor = if (enabled) surfaces.hairline else surfaces.actionWarning.copy(alpha = 0.36f),
                    borderWidth = if (enabled) 0.5.dp else 1.dp,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        IrisIconTile(
                            icon = if (enabled) SolarIcons.CheckCircle else SolarIcons.Warning,
                            color = if (enabled) semantic.success else surfaces.actionWarning,
                            size = 40.dp,
                            shape = IrisDesign.shapes.xs,
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                            ) {
                                IrisText(text = "접근성 권한", style = IrisDesign.type.headline)
                                IrisStatusPill(
                                    text = if (enabled) "활성" else "꺼짐",
                                    containerColor = if (enabled) semantic.successSoft else surfaces.actionWarningSoft,
                                    contentColor = if (enabled) semantic.success else surfaces.actionWarning,
                                )
                            }
                            IrisText(
                                text = if (enabled) "오버레이와 자동 터치가 정상 동작할 준비가 되었습니다."
                                else "자동 클릭을 실행하려면 접근성 서비스를 켜주세요.",
                                style = IrisDesign.type.bodySmall,
                                color = colors.contentSecondary,
                            )
                        }
                    }
                    Spacer(Modifier.height(spacing.sm))
                    if (enabled) {
                        IrisCompactButton(
                            text = "권한 가이드 보기",
                            leadingIcon = SolarIcons.Guide,
                            onClick = onOpenGuide,
                            modifier = Modifier.fillMaxWidth().height(42.dp),
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            IrisCompactButton(
                                text = "권한 설정",
                                isPrimary = true,
                                containerColor = surfaces.actionWarning,
                                onClick = onOpenAccessibilitySettings,
                                modifier = Modifier.weight(1.2f).height(42.dp),
                            )
                            IrisCompactButton(
                                text = "가이드",
                                leadingIcon = SolarIcons.Guide,
                                onClick = onOpenGuide,
                                modifier = Modifier.weight(1f).height(42.dp),
                            )
                        }
                    }
                }
            }
        }

        // 3) Quick Tools Group
        item(key = "section_quick_tools") {
            IrisSectionHeader("빠른 도구", topPadding = spacing.lg)
        }
        item(key = "quick_tools_group") {
            Box(Modifier.padding(horizontal = spacing.md)) {
                IrisHairlineGroup(dividerStart = 56.dp) {
                    item {
                        IrisListItem(
                            headline = "클립보드에서 프리셋 불러오기",
                            supporting = "복사한 프리셋 JSON을 바로 추가합니다",
                            leading = { IrisListIcon(SolarIcons.Paste, colors.accent) },
                            showChevron = true,
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                val clip = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
                                if (clip.isBlank() || !clip.startsWith("{")) {
                                    onFeedback("클립보드에 유효한 프리셋 JSON이 없습니다.")
                                    return@IrisListItem
                                }
                                onImportJson(clip)
                                    .onSuccess { imported ->
                                        onFeedback("'${imported.name}' 프리셋을 가져왔습니다.")
                                    }
                                    .onFailure { err ->
                                        onFeedback(err.message ?: "JSON 분석에 실패했습니다.")
                                    }
                            },
                        )
                    }
                    item {
                        IrisListItem(
                            headline = "상태 새로고침",
                            supporting = "접근성 권한 및 오버레이 상태를 다시 확인합니다",
                            leading = { IrisListIcon(SolarIcons.Refresh, semantic.success) },
                            showChevron = true,
                            onClick = onRefresh,
                        )
                    }
                    item {
                        IrisListItem(
                            headline = "앱 설정",
                            supporting = "테마, 오버레이 표시, 안전 제한 및 백업",
                            leading = { IrisListIcon(SolarIcons.Settings, colors.contentSecondary) },
                            showChevron = true,
                            onClick = onOpenSettings,
                        )
                    }
                }
            }
        }
    }
}
