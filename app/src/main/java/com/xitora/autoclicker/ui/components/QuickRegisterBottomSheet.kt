package com.xitora.autoclicker.ui.components

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.xitora.autoclicker.model.ClickMode
import com.xitora.autoclicker.model.ClickPreset
import com.xitora.autoclicker.model.ClickTimingConfig
import com.xitora.autoclicker.model.TimeUnitOption
import com.xitora.autoclicker.ui.icons.SolarIcons
import com.xitora.autoclicker.ui.theme.iris.IrisDesign
import com.xitora.autoclicker.ui.theme.iris.tabular
import dev.irisui.buttons.IrisSecondaryButton
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.inputs.IrisTextField
import dev.irisui.navigation.IrisChip
import dev.irisui.navigation.IrisChipRow
import dev.irisui.navigation.IrisSegmentedTabs
import dev.irisui.popups.IrisBottomSheet

@Composable
fun QuickRegisterBottomSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    onCreatePreset: (name: String, mode: ClickMode, timing: ClickTimingConfig, tags: List<String>, launchNow: Boolean) -> Unit,
    onImportJson: (rawJson: String) -> Result<ClickPreset>,
    onFeedback: (String) -> Unit,
) {
    val context = LocalContext.current
    val colors = IrisTheme.colors
    val spacing = IrisDesign.spacing

    var name by remember { mutableStateOf("") }
    var selectedModeIndex by remember { mutableIntStateOf(0) }
    var intervalMs by remember { mutableLongStateOf(100L) }
    var tagsRaw by remember { mutableStateOf("") }
    var clipboardError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(visible) {
        if (visible) {
            name = ""
            selectedModeIndex = 0
            intervalMs = 100L
            tagsRaw = ""
            clipboardError = null
        }
    }

    val modes = ClickMode.entries
    val selectedMode = modes[selectedModeIndex.coerceIn(modes.indices)]
    val quickIntervals = listOf(50L to "50ms", 100L to "100ms", 300L to "300ms", 1000L to "1초")

    IrisBottomSheet(
        visible = visible,
        onDismissRequest = onDismiss,
        showHandle = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.lg, vertical = spacing.sm),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            IrisText(text = "빠른 매크로 등록", style = IrisDesign.type.titleLarge)

            IrisSecondaryButton(
                text = "클립보드에서 JSON 자동 가져오기",
                leadingIcon = SolarIcons.Paste,
                onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    val clip = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
                    if (clip.isBlank() || !clip.startsWith("{")) {
                        clipboardError = "클립보드에 유효한 프리셋 JSON이 없습니다."
                        return@IrisSecondaryButton
                    }
                    clipboardError = null
                    onImportJson(clip).onSuccess { imported ->
                        onFeedback("'${imported.name}' 프리셋을 가져왔습니다.")
                        onDismiss()
                    }.onFailure { err ->
                        clipboardError = err.message ?: "JSON 분석에 실패했습니다."
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            AnimatedVisibility(
                visible = clipboardError != null,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                IrisText(
                    text = clipboardError.orEmpty(),
                    style = IrisDesign.type.caption,
                    color = colors.destructive,
                    modifier = Modifier.padding(horizontal = spacing.xxs),
                )
            }

            IrisTextField(
                value = name,
                onValueChange = { name = it },
                label = "매크로 이름",
                placeholder = "예: 출석 체크 자동 클릭",
            )

            Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                IrisText(
                    text = "실행 모드",
                    style = IrisDesign.type.sectionHeader,
                    color = colors.contentSecondary,
                    modifier = Modifier.padding(start = spacing.xxs),
                )
                IrisSegmentedTabs(
                    options = modes.map { it.shortLabel },
                    selectedIndex = selectedModeIndex,
                    onSelectedChange = { selectedModeIndex = it },
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                IrisText(
                    text = "클릭 간격 (${intervalMs}ms)",
                    style = IrisDesign.type.sectionHeader.tabular(),
                    color = colors.contentSecondary,
                    modifier = Modifier.padding(start = spacing.xxs),
                )
                IrisChipRow(contentPadding = PaddingValues(horizontal = 0.dp)) {
                    quickIntervals.forEach { (ms, label) ->
                        item(key = ms) {
                            IrisChip(
                                text = label,
                                selected = intervalMs == ms,
                                onClick = { intervalMs = ms },
                            )
                        }
                    }
                }
            }

            IrisTextField(
                value = tagsRaw,
                onValueChange = { tagsRaw = it },
                label = "태그 (쉼표로 구분, 선택)",
                placeholder = "예: 게임, 일일퀘스트",
                leadingIcon = SolarIcons.Tag,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            )

            Spacer(Modifier.height(spacing.xxs))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                val parsedTags = tagsRaw.split(',', ' ')
                    .map { it.trim().removePrefix("#") }
                    .filter { it.isNotEmpty() }
                    .distinct()
                val timing = ClickTimingConfig(
                    intervalValue = if (intervalMs >= 1000L && intervalMs % 1000L == 0L) intervalMs / 1000L else intervalMs,
                    intervalUnit = if (intervalMs >= 1000L && intervalMs % 1000L == 0L) TimeUnitOption.SEC else TimeUnitOption.MS,
                )

                IrisCompactButton(
                    text = "저장",
                    onClick = {
                        onCreatePreset(name, selectedMode, timing, parsedTags, false)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f).height(48.dp),
                )
                IrisCompactButton(
                    text = "저장 후 실행",
                    leadingIcon = SolarIcons.Play,
                    isPrimary = true,
                    onClick = {
                        onCreatePreset(name, selectedMode, timing, parsedTags, true)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1.2f).height(48.dp),
                )
            }
            Spacer(Modifier.height(spacing.xs))
        }
    }
}
