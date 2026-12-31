package com.xitora.autoclicker.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.xitora.autoclicker.R
import com.xitora.autoclicker.ui.components.IrisStatusPill
import com.xitora.autoclicker.ui.icons.SolarIcons
import com.xitora.autoclicker.ui.theme.iris.IrisContainerCard
import com.xitora.autoclicker.ui.theme.iris.IrisDesign
import com.xitora.autoclicker.ui.theme.iris.IrisHairlineDivider
import com.xitora.autoclicker.ui.theme.iris.IrisHeroCard
import com.xitora.autoclicker.ui.theme.rememberAppSemanticColors
import dev.irisui.buttons.IrisPrimaryButton
import dev.irisui.buttons.IrisSecondaryButton
import dev.irisui.content.IrisIconTile
import dev.irisui.content.IrisSectionHeader
import dev.irisui.core.IrisIcon
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.navigation.IrisBackButton
import dev.irisui.navigation.IrisLargeTitleScaffold
import dev.irisui.navigation.titleScrollOffset

@Composable
fun GuideScreen(
    isAccessibilityEnabled: Boolean,
    onBack: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenAppInfoSettings: () -> Unit,
    onOpenOnboarding: () -> Unit = {},
) {
    val context = LocalContext.current
    val colors = IrisTheme.colors
    val surfaces = IrisDesign.surfaces
    val spacing = IrisDesign.spacing
    val semantic = rememberAppSemanticColors()
    val listState = rememberLazyListState()

    var isIgnoringBattery by remember { mutableStateOf(checkBatteryExempt(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        isIgnoringBattery = checkBatteryExempt(context)
    }

    var expandedOemIdx by remember { mutableStateOf<Int?>(0) }

    val oemGuides = listOf(
        R.string.guide_oem_samsung_title to R.string.guide_oem_samsung_body,
        R.string.guide_oem_xiaomi_title to R.string.guide_oem_xiaomi_body,
        R.string.guide_oem_pixel_title to R.string.guide_oem_pixel_body,
    )

    IrisLargeTitleScaffold(
        title = stringResource(R.string.guide_title),
        subtitle = stringResource(R.string.guide_subtitle),
        scrollOffset = listState.titleScrollOffset(),
        navigationIcon = { IrisBackButton(onBack) },
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = padding,
        ) {
            item(key = "large_title") {
                LargeTitle()
            }

            item(key = "section_permission") {
                IrisSectionHeader("필수 권한", topPadding = spacing.sm)
            }
            item(key = "accessibility_card") {
                Box(Modifier.padding(horizontal = spacing.md)) {
                    IrisHeroCard(
                        modifier = Modifier.fillMaxWidth(),
                        glowColor = if (isAccessibilityEnabled) semantic.success else semantic.warning,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f),
                            ) {
                                IrisIconTile(
                                    icon = if (isAccessibilityEnabled) SolarIcons.CheckCircle else SolarIcons.Warning,
                                    color = if (isAccessibilityEnabled) IrisDesign.surfaces.actionStart else IrisDesign.surfaces.actionWarning,
                                    size = 40.dp,
                                    shape = IrisDesign.shapes.xs,
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                                    IrisText(text = "접근성 서비스", style = IrisDesign.type.headline)
                                    IrisText(
                                        text = "화면 위 터치·스크롤·이미지 감지에 필수",
                                        style = IrisDesign.type.bodySmall,
                                        color = colors.contentSecondary,
                                    )
                                }
                            }
                            IrisStatusPill(
                                text = if (isAccessibilityEnabled) "활성" else "꺼짐",
                                containerColor = if (isAccessibilityEnabled) semantic.successSoft else semantic.warningSoft,
                                contentColor = if (isAccessibilityEnabled) semantic.success else semantic.warning,
                            )
                        }
                        Spacer(Modifier.height(spacing.md))
                        if (!isAccessibilityEnabled) {
                            IrisPrimaryButton(
                                text = "접근성 설정 열기",
                                color = surfaces.actionWarning,
                                onClick = onOpenAccessibilitySettings,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            IrisSecondaryButton(
                                text = "접근성 설정 다시 열기",
                                onClick = onOpenAccessibilitySettings,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            item(key = "section_restricted") {
                IrisSectionHeader("제한된 설정 해결")
            }
            item(key = "restricted_card") {
                Box(Modifier.padding(horizontal = spacing.md)) {
                    IrisContainerCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                            IrisText(
                                text = "제한된 설정이 표시되는 경우",
                                style = IrisDesign.type.headline,
                            )
                            IrisText(
                                text = "Android 13 이상에서 APK로 직접 설치한 앱은 앱 정보 화면 우측 상단 메뉴(⋮)에서 '제한된 설정 허용'을 먼저 켜야 합니다.",
                                style = IrisDesign.type.bodySmall,
                                color = colors.contentSecondary,
                            )
                            IrisSecondaryButton(
                                text = "앱 정보 열기",
                                onClick = onOpenAppInfoSettings,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            item(key = "section_battery") {
                IrisSectionHeader("배터리 최적화")
            }
            item(key = "battery_card") {
                Box(Modifier.padding(horizontal = spacing.md)) {
                    IrisContainerCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IrisText(
                                    text = "배터리 최적화 예외 권장",
                                    style = IrisDesign.type.headline,
                                    modifier = Modifier.weight(1f),
                                )
                                IrisStatusPill(
                                    text = stringResource(
                                        if (isIgnoringBattery) R.string.guide_battery_status_on
                                        else R.string.guide_battery_status_off,
                                    ),
                                    containerColor = if (isIgnoringBattery) semantic.successSoft else surfaces.accentSoft,
                                    contentColor = if (isIgnoringBattery) semantic.success else colors.accentText,
                                )
                            }
                            IrisText(
                                text = "장시간 실행 시 OS가 서비스를 강제 종료하지 않도록 배터리 사용 설정을 '제한 없음'으로 변경하는 것을 권장합니다.",
                                style = IrisDesign.type.bodySmall,
                                color = colors.contentSecondary,
                            )
                            if (isIgnoringBattery) {
                                IrisSecondaryButton(
                                    text = stringResource(R.string.guide_battery_btn_open),
                                    onClick = { openBatteryExemptionSettings(context) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            } else {
                                IrisPrimaryButton(
                                    text = stringResource(R.string.guide_battery_btn_request),
                                    onClick = { openBatteryExemptionSettings(context) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }

            item(key = "section_oem") {
                IrisSectionHeader(stringResource(R.string.guide_oem_section))
            }
            item(key = "oem_cards") {
                val expandedState = stringResource(R.string.home_state_expanded)
                val collapsedState = stringResource(R.string.home_state_collapsed)
                Box(Modifier.padding(horizontal = spacing.md)) {
                    IrisContainerCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize(),
                    ) {
                        oemGuides.forEachIndexed { idx, (titleRes, bodyRes) ->
                            val isExpanded = expandedOemIdx == idx
                            val arrowRot by animateFloatAsState(if (isExpanded) 90f else 0f, label = "oemArrow_$idx")
                            if (idx > 0) {
                                IrisHairlineDivider(modifier = Modifier.padding(vertical = spacing.xs))
                            }
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            expandedOemIdx = if (isExpanded) null else idx
                                        }
                                        .semantics {
                                            role = Role.Button
                                            stateDescription = if (isExpanded) expandedState else collapsedState
                                        }
                                        .padding(vertical = spacing.xs),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    IrisText(
                                        text = stringResource(titleRes),
                                        style = IrisDesign.type.body,
                                        color = colors.content,
                                        modifier = Modifier.weight(1f),
                                    )
                                    IrisIcon(
                                        imageVector = SolarIcons.ChevronRight,
                                        contentDescription = null,
                                        tint = colors.contentTertiary,
                                        size = 18.dp,
                                        modifier = Modifier.rotate(arrowRot),
                                    )
                                }
                                AnimatedVisibility(
                                    visible = isExpanded,
                                    enter = expandVertically() + fadeIn(),
                                    exit = shrinkVertically() + fadeOut(),
                                ) {
                                    IrisText(
                                        text = stringResource(bodyRes),
                                        style = IrisDesign.type.bodySmall,
                                        color = colors.contentSecondary,
                                        modifier = Modifier.padding(top = spacing.xxs, bottom = spacing.xs),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "reopen_onboarding") {
                Box(Modifier.padding(start = spacing.md, end = spacing.md, top = spacing.md, bottom = spacing.lg)) {
                    IrisSecondaryButton(
                        text = stringResource(R.string.guide_onboarding_btn),
                        leadingIcon = SolarIcons.Guide,
                        onClick = onOpenOnboarding,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
