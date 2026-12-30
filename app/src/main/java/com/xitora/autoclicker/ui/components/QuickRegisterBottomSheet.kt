package com.xitora.autoclicker.ui.components

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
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
import com.xitora.autoclicker.ui.theme.iris.uiTitle
import dev.irisui.buttons.IrisSecondaryButton
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.inputs.IrisTextField
import dev.irisui.navigation.IrisChip
import dev.irisui.navigation.IrisSegmentedTabs
import dev.irisui.popups.IrisBottomSheet

@Stable
private class QuickRegisterFormState(initialMode: ClickMode) {
    var name by mutableStateOf("")
    var selectedModeIndex by mutableIntStateOf(ClickMode.entries.indexOf(initialMode).coerceAtLeast(0))
    var intervalMs by mutableLongStateOf(100L)
    var tagsRaw by mutableStateOf("")
    var clipboardError by mutableStateOf<String?>(null)

    fun reset(initialMode: ClickMode) {
        name = ""
        selectedModeIndex = ClickMode.entries.indexOf(initialMode).coerceAtLeast(0)
        intervalMs = 100L
        tagsRaw = ""
        clipboardError = null
    }
}

@Composable
fun QuickRegisterBottomSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    onCreatePreset: (name: String, mode: ClickMode, timing: ClickTimingConfig, tags: List<String>, launchNow: Boolean) -> Unit,
    onImportJson: (rawJson: String) -> Result<ClickPreset>,
    onFeedback: (String) -> Unit,
    initialMode: ClickMode = ClickMode.SINGLE,
) {
    IrisBottomSheet(
        visible = visible,
        onDismissRequest = onDismiss,
        showHandle = true,
        floatingCard = true,
    ) {
        QuickRegisterSheetBody(
            visible = visible,
            initialMode = initialMode,
            onDismiss = onDismiss,
            onCreatePreset = onCreatePreset,
            onImportJson = onImportJson,
            onFeedback = onFeedback,
        )
    }
}

@Composable
private fun QuickRegisterSheetBody(
    visible: Boolean,
    initialMode: ClickMode,
    onDismiss: () -> Unit,
    onCreatePreset: (name: String, mode: ClickMode, timing: ClickTimingConfig, tags: List<String>, launchNow: Boolean) -> Unit,
    onImportJson: (rawJson: String) -> Result<ClickPreset>,
    onFeedback: (String) -> Unit,
) {
    val context = LocalContext.current
    val surfaces = IrisDesign.surfaces
    val spacing = IrisDesign.spacing
    val form = remember { QuickRegisterFormState(initialMode) }

    LaunchedEffect(visible, initialMode) {
        if (visible) form.reset(initialMode)
    }

    val modes = remember { ClickMode.entries }
    val modeOptions = remember(modes) { modes.map { it.uiTitle() } }

    fun submit(launchNow: Boolean) {
        val selectedMode = modes[form.selectedModeIndex.coerceIn(modes.indices)]
        val parsedTags = form.tagsRaw.split(',', ' ')
            .map { it.trim().removePrefix("#") }
            .filter { it.isNotEmpty() }
            .distinct()
        val ms = form.intervalMs
        val timing = ClickTimingConfig(
            intervalValue = if (ms >= 1000L && ms % 1000L == 0L) ms / 1000L else ms,
            intervalUnit = if (ms >= 1000L && ms % 1000L == 0L) TimeUnitOption.SEC else TimeUnitOption.MS,
        )
        onCreatePreset(form.name, selectedMode, timing, parsedTags, launchNow)
        onDismiss()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.lg, vertical = spacing.sm),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        IrisText(text = "새 프리셋 만들기", style = IrisDesign.type.titleLarge)

        IrisSecondaryButton(
            text = "클립보드에서 불러오기",
            leadingIcon = SolarIcons.Paste,
            onClick = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                val clip = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
                if (clip.isBlank() || !clip.startsWith("{")) {
                    form.clipboardError = "클립보드에 유효한 프리셋 JSON이 없습니다."
                    return@IrisSecondaryButton
                }
                form.clipboardError = null
                onImportJson(clip).onSuccess { imported ->
                    onFeedback("'${imported.name}' 프리셋을 가져왔습니다.")
                    onDismiss()
                }.onFailure { err ->
                    form.clipboardError = err.message ?: "JSON 분석에 실패했습니다."
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )

        ClipboardErrorSection(form)
        NameInputField(form)
        ModeSelectorSection(form = form, options = modeOptions)
        IntervalSelectorSection(form)
        TagsInputField(form)

        Spacer(Modifier.height(spacing.xxs))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            IrisCompactButton(
                text = "저장",
                onClick = { submit(launchNow = false) },
                modifier = Modifier.weight(1f).height(48.dp),
            )
            IrisCompactButton(
                text = "저장 후 실행",
                leadingIcon = SolarIcons.Play,
                isPrimary = true,
                containerColor = surfaces.actionStart,
                onClick = { submit(launchNow = true) },
                modifier = Modifier.weight(1.2f).height(48.dp),
            )
        }
        Spacer(Modifier.height(spacing.xs))
    }
}

@Composable
private fun ClipboardErrorSection(form: QuickRegisterFormState) {
    val colors = IrisTheme.colors
    val spacing = IrisDesign.spacing
    AnimatedVisibility(
        visible = form.clipboardError != null,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
    ) {
        IrisText(
            text = form.clipboardError.orEmpty(),
            style = IrisDesign.type.caption,
            color = colors.destructive,
            modifier = Modifier.padding(horizontal = spacing.xxs),
        )
    }
}

@Composable
private fun NameInputField(form: QuickRegisterFormState) {
    IrisTextField(
        value = form.name,
        onValueChange = { form.name = it },
        label = "프리셋 이름",
        placeholder = "예: 출석 체크 자동 클릭",
    )
}

@Composable
private fun ModeSelectorSection(
    form: QuickRegisterFormState,
    options: List<String>,
) {
    val colors = IrisTheme.colors
    val spacing = IrisDesign.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        IrisText(
            text = "실행 방식",
            style = IrisDesign.type.sectionHeader,
            color = colors.contentSecondary,
            modifier = Modifier.padding(start = spacing.xxs),
        )
        IrisSegmentedTabs(
            options = options,
            selectedIndex = form.selectedModeIndex,
            onSelectedChange = { form.selectedModeIndex = it },
        )
    }
}

@Composable
private fun IntervalSelectorSection(form: QuickRegisterFormState) {
    val colors = IrisTheme.colors
    val spacing = IrisDesign.spacing
    val quickIntervals = remember {
        listOf(50L to "50ms", 100L to "100ms", 300L to "300ms", 1000L to "1초")
    }
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        IrisText(
            text = "클릭 간격 (${form.intervalMs}ms)",
            style = IrisDesign.type.sectionHeader.tabular(),
            color = colors.contentSecondary,
            modifier = Modifier.padding(start = spacing.xxs),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            quickIntervals.forEach { (ms, label) ->
                IrisChip(
                    text = label,
                    selected = form.intervalMs == ms,
                    onClick = { form.intervalMs = ms },
                )
            }
        }
    }
}

@Composable
private fun TagsInputField(form: QuickRegisterFormState) {
    IrisTextField(
        value = form.tagsRaw,
        onValueChange = { form.tagsRaw = it },
        label = "태그 (쉼표로 구분, 선택)",
        placeholder = "예: 게임, 일일퀘스트",
        leadingIcon = SolarIcons.Tag,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
    )
}
