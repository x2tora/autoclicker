package com.xitora.autoclicker.ui.components

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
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
import com.xitora.autoclicker.ui.components.tora.ToraBottomSheet
import com.xitora.autoclicker.ui.components.tora.ToraButton
import com.xitora.autoclicker.ui.components.tora.ToraButtonStyle
import com.xitora.autoclicker.ui.components.tora.ToraChip
import com.xitora.autoclicker.ui.components.tora.ToraSegmentedTabs
import com.xitora.autoclicker.ui.components.tora.ToraTextField
import com.xitora.autoclicker.ui.icons.ToraIcons
import com.xitora.autoclicker.ui.theme.ToraTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickRegisterBottomSheet(
    onDismiss: () -> Unit,
    onCreatePreset: (name: String, mode: ClickMode, timing: ClickTimingConfig, tags: List<String>, launchNow: Boolean) -> Unit,
    onImportJson: (rawJson: String) -> Result<ClickPreset>,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val colors = ToraTheme.colors

    var name by remember { mutableStateOf("") }
    var selectedModeIndex by remember { mutableIntStateOf(0) }
    var intervalMs by remember { mutableLongStateOf(100L) }
    var tagsRaw by remember { mutableStateOf("") }
    var clipboardError by remember { mutableStateOf<String?>(null) }

    val modes = ClickMode.entries
    val selectedMode = modes[selectedModeIndex.coerceIn(modes.indices)]

    val quickIntervals = listOf(50L to "50ms", 100L to "100ms", 300L to "300ms", 1000L to "1초")

    ToraBottomSheet(
        onDismissRequest = onDismiss,
        title = "빠른 매크로 등록"
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // One-tap clipboard JSON import detection
            ToraButton(
                text = "클립보드에서 JSON 자동 가져오기",
                icon = ToraIcons.Paste,
                style = ToraButtonStyle.TONAL,
                height = 42.dp,
                onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    val clip = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
                    if (clip.isBlank() || !clip.startsWith("{")) {
                        clipboardError = "클립보드에 유효한 프리셋 JSON이 없습니다."
                        return@ToraButton
                    }
                    clipboardError = null
                    onImportJson(clip).onSuccess { imported ->
                        onFeedback("'${imported.name}' 프리셋을 가져왔습니다.")
                        onDismiss()
                    }.onFailure { err ->
                        clipboardError = err.message ?: "JSON 분석에 실패했습니다."
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            if (clipboardError != null) {
                BasicText(
                    text = clipboardError!!,
                    style = ToraTheme.typography.bodySmall.copy(color = colors.error)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                BasicText(
                    text = "매크로 이름",
                    style = ToraTheme.typography.labelMedium.copy(color = colors.textSecondary)
                )
                ToraTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = "예: 출석 체크 자동 클릭"
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                BasicText(
                    text = "실행 모드",
                    style = ToraTheme.typography.labelMedium.copy(color = colors.textSecondary)
                )
                ToraSegmentedTabs(
                    tabs = modes.map { it.shortLabel },
                    selectedIndex = selectedModeIndex,
                    onSelect = { selectedModeIndex = it }
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                BasicText(
                    text = "클릭 간격 (${intervalMs}ms)",
                    style = ToraTheme.typography.labelMedium.copy(
                        color = colors.textSecondary,
                        fontFeatureSettings = "tnum"
                    )
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickIntervals.forEach { (ms, label) ->
                        ToraChip(
                            label = label,
                            selected = intervalMs == ms,
                            onClick = { intervalMs = ms }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                BasicText(
                    text = "태그 (쉼표로 구분, 선택)",
                    style = ToraTheme.typography.labelMedium.copy(color = colors.textSecondary)
                )
                ToraTextField(
                    value = tagsRaw,
                    onValueChange = { tagsRaw = it },
                    placeholder = "예: 게임, 일일퀘스트",
                    leadingIcon = ToraIcons.Tag,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
                )
            }

            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val parsedTags = tagsRaw.split(',', ' ')
                    .map { it.trim().removePrefix("#") }
                    .filter { it.isNotEmpty() }
                    .distinct()
                val timing = ClickTimingConfig(
                    intervalValue = if (intervalMs >= 1000L && intervalMs % 1000L == 0L) intervalMs / 1000L else intervalMs,
                    intervalUnit = if (intervalMs >= 1000L && intervalMs % 1000L == 0L) TimeUnitOption.SEC else TimeUnitOption.MS
                )

                ToraButton(
                    text = "저장",
                    style = ToraButtonStyle.SECONDARY,
                    onClick = {
                        onCreatePreset(name, selectedMode, timing, parsedTags, false)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                )
                ToraButton(
                    text = "저장 후 실행",
                    icon = ToraIcons.Play,
                    style = ToraButtonStyle.PRIMARY,
                    onClick = {
                        onCreatePreset(name, selectedMode, timing, parsedTags, true)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
