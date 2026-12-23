package com.xitora.autoclicker.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xitora.autoclicker.domain.ClickEngineCalculator
import com.xitora.autoclicker.domain.ReportCalculator
import com.xitora.autoclicker.model.AutoClickerDataState
import com.xitora.autoclicker.model.ClickMode
import com.xitora.autoclicker.model.ClickPreset
import com.xitora.autoclicker.ui.components.QrShareDialog
import com.xitora.autoclicker.ui.components.tora.CollapsingTopBar
import com.xitora.autoclicker.ui.components.tora.ConfirmActionDialog
import com.xitora.autoclicker.ui.components.tora.ToraAnchoredMenuBox
import com.xitora.autoclicker.ui.components.tora.ToraBadge
import com.xitora.autoclicker.ui.components.tora.ToraButton
import com.xitora.autoclicker.ui.components.tora.ToraButtonStyle
import com.xitora.autoclicker.ui.components.tora.ToraCard
import com.xitora.autoclicker.ui.components.tora.ToraChip
import com.xitora.autoclicker.ui.components.tora.ToraDialog
import com.xitora.autoclicker.ui.components.tora.ToraEmptyState
import com.xitora.autoclicker.ui.components.tora.ToraIconButton
import com.xitora.autoclicker.ui.components.tora.ToraMenuItem
import com.xitora.autoclicker.ui.components.tora.ToraTextField
import com.xitora.autoclicker.ui.icons.ToraDuotoneIcon
import com.xitora.autoclicker.ui.icons.ToraIcons
import com.xitora.autoclicker.ui.theme.ToraTheme
import com.xitora.autoclicker.ui.theme.elasticOverscroll
import com.xitora.autoclicker.util.ShareCardGenerator

private enum class PresetFilter(val label: String, val mode: ClickMode?) {
    ALL("전체", null),
    SINGLE("단일", ClickMode.SINGLE),
    MULTI("다중", ClickMode.MULTI),
    SCENARIO("시나리오", ClickMode.SCENARIO)
}

@Composable
fun PresetsScreen(
    state: AutoClickerDataState,
    scrollToTopTrigger: Int,
    onOpenSettings: () -> Unit,
    onApplyPreset: (ClickPreset, Boolean) -> Unit,
    onRenamePreset: (String, String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onSaveCurrentSingle: () -> Unit,
    onSaveCurrentMulti: () -> Unit,
    onSaveCurrentScenario: () -> Unit,
    onExportPreset: (String, Boolean) -> String?,
    onImportPreset: (String) -> Result<ClickPreset>,
    onUpdatePresetBoundPackage: (String, String?) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val colors = ToraTheme.colors
    val listState = rememberLazyListState()

    var selectedFilter by remember { mutableStateOf(PresetFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var deletingPreset by remember { mutableStateOf<ClickPreset?>(null) }
    var renamingPreset by remember { mutableStateOf<ClickPreset?>(null) }
    var bindingAppPreset by remember { mutableStateOf<ClickPreset?>(null) }
    var qrPreset by remember { mutableStateOf<ClickPreset?>(null) }
    var pendingExportJson by remember { mutableStateOf<String?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }

    LaunchedEffect(scrollToTopTrigger) {
        if (scrollToTopTrigger > 0) {
            listState.animateScrollToItem(0)
        }
    }

    val collapsedFraction by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / 150f).coerceIn(0f, 1f)
        }
    }

    val exportPresetLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val jsonText = pendingExportJson
        pendingExportJson = null
        if (uri != null && jsonText != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(jsonText.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                onNotify("개별 프리셋 JSON 파일로 내보냈습니다.")
            }.onFailure {
                onNotify("내보내기 실패: ${it.message}")
            }
        }
    }

    val importPresetLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                    it.readText()
                }.orEmpty()
                onImportPreset(raw).getOrThrow()
            }.onSuccess { imported ->
                showImportDialog = false
                onNotify("'${imported.name}' 프리셋을 가져왔습니다.")
            }.onFailure {
                onNotify("가져오기 실패: ${it.message ?: "올바른 프리셋 파일이 아닙니다."}")
            }
        }
    }

    val filteredPresets = remember(state.presets, selectedFilter, searchQuery) {
        val q = searchQuery.trim()
        state.presets.filter { preset ->
            val modeOk = selectedFilter.mode == null || preset.mode == selectedFilter.mode
            val queryOk = q.isEmpty() || preset.name.contains(q, ignoreCase = true) || preset.shortCode.contains(q, ignoreCase = true)
            modeOk && queryOk
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
    ) {
        CollapsingTopBar(
            title = "프리셋",
            subtitle = "저장됨 ${state.presets.size}개",
            collapsedFraction = collapsedFraction,
            actions = {
                ToraIconButton(
                    icon = ToraIcons.Settings,
                    onClick = onOpenSettings,
                    contentDescription = "설정"
                )
            }
        )

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .elasticOverscroll(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1) Quick Save & Individual Import Card (v3.0.1 structure)
            item(key = "preset_quick_actions") {
                ToraCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        BasicText(
                            text = "새 프리셋 저장 · 개별 가져오기",
                            style = ToraTheme.typography.titleSmall.copy(color = colors.textPrimary)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ToraButton(
                                text = "단일 저장",
                                icon = ToraIcons.SingleTarget,
                                style = ToraButtonStyle.TONAL,
                                height = 40.dp,
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                onClick = onSaveCurrentSingle,
                                modifier = Modifier.weight(1f)
                            )
                            ToraButton(
                                text = "다중 저장",
                                icon = ToraIcons.MultiTarget,
                                style = ToraButtonStyle.TONAL,
                                height = 40.dp,
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                onClick = onSaveCurrentMulti,
                                modifier = Modifier.weight(1f)
                            )
                            ToraButton(
                                text = "시나리오",
                                icon = ToraIcons.Scenario,
                                style = ToraButtonStyle.TONAL,
                                height = 40.dp,
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                onClick = onSaveCurrentScenario,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        ToraButton(
                            text = "개별 프리셋 가져오기 (JSON / 클립보드)",
                            icon = ToraIcons.FolderOpen,
                            style = ToraButtonStyle.SECONDARY,
                            height = 42.dp,
                            onClick = { showImportDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // 2) Search & Mode Filter Chips
            item(key = "preset_filters") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ToraTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = "프리셋 이름 검색",
                        leadingIcon = ToraIcons.Search,
                        trailingContent = if (searchQuery.isNotEmpty()) {
                            {
                                ToraIconButton(
                                    icon = ToraIcons.Close,
                                    size = 28.dp,
                                    iconSize = 16.dp,
                                    onClick = { searchQuery = "" }
                                )
                            }
                        } else null
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PresetFilter.entries.forEach { filter ->
                            val cnt = if (filter.mode == null) state.presets.size
                            else state.presets.count { it.mode == filter.mode }
                            ToraChip(
                                label = filter.label,
                                selected = selectedFilter == filter,
                                count = cnt,
                                onClick = { selectedFilter = filter }
                            )
                        }
                    }
                }
            }

            // 3) Presets List
            if (filteredPresets.isEmpty()) {
                item(key = "presets_empty") {
                    ToraCard(modifier = Modifier.fillMaxWidth()) {
                        ToraEmptyState(
                            icon = ToraIcons.FolderOpen,
                            title = if (state.presets.isEmpty()) "저장된 프리셋이 없습니다" else "조건에 맞는 프리셋이 없습니다",
                            description = if (state.presets.isEmpty()) {
                                "위 버튼으로 현재 단일·다중·시나리오 설정을 저장하거나 JSON 파일을 가져오세요."
                            } else {
                                "다른 필터를 선택하거나 검색어를 지워보세요."
                            }
                        )
                    }
                }
            } else {
                items(filteredPresets, key = { it.id }) { preset ->
                    PresetItemCard(
                        preset = preset,
                        onLaunchNow = { onApplyPreset(preset, true) },
                        onApplyOnly = { onApplyPreset(preset, false) },
                        onRename = { renamingPreset = preset },
                        onBindApp = { bindingAppPreset = preset },
                        onExportFile = {
                            val json = onExportPreset(preset.id, true)
                            if (json != null) {
                                pendingExportJson = json
                                val safeName = preset.name.replace(Regex("[^a-zA-Z0-9가-힣_-]"), "_").take(24)
                                exportPresetLauncher.launch("preset_${safeName}.json")
                            }
                        },
                        onCopyJson = {
                            val json = onExportPreset(preset.id, true)
                            if (json != null) {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("preset_json", json))
                                onNotify("프리셋 JSON을 클립보드에 복사했습니다.")
                            }
                        },
                        onSharePngCard = {
                            val file = ShareCardGenerator.renderPresetSummaryPng(context, preset, colors.isDark)
                            ShareCardGenerator.shareFile(context, file, "image/png", "요약 카드 공유")
                        },
                        onShareQr = { qrPreset = preset },
                        onDelete = { deletingPreset = preset }
                    )
                }
            }
        }
    }

    if (showImportDialog) {
        ToraDialog(
            onDismissRequest = { showImportDialog = false },
            title = "개별 프리셋 가져오기",
            subtitle = "내보낸 프리셋 JSON 파일 또는 클립보드 내용을 불러옵니다.",
            content = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ToraButton(
                        text = "JSON 파일 선택",
                        icon = ToraIcons.FolderOpen,
                        style = ToraButtonStyle.PRIMARY,
                        onClick = { importPresetLauncher.launch(arrayOf("application/json", "text/*")) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    ToraButton(
                        text = "클립보드 JSON 붙여넣기",
                        icon = ToraIcons.Paste,
                        style = ToraButtonStyle.TONAL,
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            val raw = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
                            if (raw.isBlank() || !raw.startsWith("{")) {
                                onNotify("클립보드에 유효한 프리셋 JSON이 없습니다.")
                                return@ToraButton
                            }
                            onImportPreset(raw).onSuccess { imported ->
                                showImportDialog = false
                                onNotify("'${imported.name}' 프리셋을 가져왔습니다.")
                            }.onFailure { err ->
                                onNotify("가져오기 실패: ${err.message}")
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            footer = {
                ToraButton(
                    text = "닫기",
                    style = ToraButtonStyle.SECONDARY,
                    onClick = { showImportDialog = false },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        )
    }

    renamingPreset?.let { preset ->
        var newName by remember(preset.id) { mutableStateOf(preset.name) }
        ToraDialog(
            onDismissRequest = { renamingPreset = null },
            title = "프리셋 이름 변경",
            content = {
                ToraTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    placeholder = "새 이름 입력"
                )
            },
            footer = {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    ToraButton(
                        text = "취소",
                        style = ToraButtonStyle.SECONDARY,
                        onClick = { renamingPreset = null },
                        modifier = Modifier.weight(1f)
                    )
                    ToraButton(
                        text = "저장",
                        style = ToraButtonStyle.PRIMARY,
                        onClick = {
                            onRenamePreset(preset.id, newName)
                            renamingPreset = null
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        )
    }

    bindingAppPreset?.let { preset ->
        var pkg by remember(preset.id) { mutableStateOf(preset.boundPackageName.orEmpty()) }
        ToraDialog(
            onDismissRequest = { bindingAppPreset = null },
            title = "연결 앱 패키지 설정",
            subtitle = "해당 앱이 열리면 자동으로 이 프리셋으로 전환합니다. 비워두면 해제됩니다.",
            content = {
                ToraTextField(
                    value = pkg,
                    onValueChange = { pkg = it },
                    placeholder = "예: com.example.game"
                )
            },
            footer = {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    ToraButton(
                        text = "취소",
                        style = ToraButtonStyle.SECONDARY,
                        onClick = { bindingAppPreset = null },
                        modifier = Modifier.weight(1f)
                    )
                    ToraButton(
                        text = "저장",
                        style = ToraButtonStyle.PRIMARY,
                        onClick = {
                            onUpdatePresetBoundPackage(preset.id, pkg.trim().ifBlank { null })
                            bindingAppPreset = null
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        )
    }

    deletingPreset?.let { preset ->
        ConfirmActionDialog(
            title = "프리셋 삭제",
            message = "'${preset.name}'을(를) 삭제하시겠습니까? 삭제 직전 자동 스냅샷에서 복원할 수 있습니다.",
            confirmText = "삭제",
            isDestructive = true,
            onConfirm = { onDeletePreset(preset.id) },
            onDismiss = { deletingPreset = null }
        )
    }

    qrPreset?.let { preset ->
        val fullJson = onExportPreset(preset.id, true).orEmpty()
        val compactJson = onExportPreset(preset.id, false).orEmpty()
        QrShareDialog(
            preset = preset,
            fullJson = fullJson,
            compactJson = compactJson,
            onDismiss = { qrPreset = null },
            onFeedback = onNotify
        )
    }
}

@Composable
private fun PresetItemCard(
    preset: ClickPreset,
    onLaunchNow: () -> Unit,
    onApplyOnly: () -> Unit,
    onRename: () -> Unit,
    onBindApp: () -> Unit,
    onExportFile: () -> Unit,
    onCopyJson: () -> Unit,
    onSharePngCard: () -> Unit,
    onShareQr: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = ToraTheme.colors
    var menuOpen by remember { mutableStateOf(false) }
    val (icon, tint, softBg) = modeVisual(preset.mode)
    val intervalMs = ClickEngineCalculator.toMillis(preset.timing.intervalValue, preset.timing.intervalUnit)

    ToraCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(softBg),
                    contentAlignment = Alignment.Center
                ) {
                    ToraDuotoneIcon(icon = icon, tint = tint, size = 20.dp)
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    BasicText(
                        text = preset.name,
                        style = ToraTheme.typography.titleMedium.copy(color = colors.textPrimary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    BasicText(
                        text = buildString {
                            append(preset.mode.shortLabel)
                            append(" · ${intervalMs}ms")
                            when (preset.mode) {
                                ClickMode.MULTI -> append(" · ${preset.targets.size}개")
                                ClickMode.SCENARIO -> append(" · ${preset.scenarioSteps.size}단계")
                                ClickMode.SINGLE -> Unit
                            }
                            if (preset.shortCode.isNotBlank()) append(" · ${preset.shortCode}")
                        },
                        style = ToraTheme.typography.code.copy(color = colors.textSecondary),
                        maxLines = 1
                    )
                }
                ToraAnchoredMenuBox(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    items = listOf(
                        ToraMenuItem("이름 변경", ToraIcons.Edit, onClick = onRename),
                        ToraMenuItem("연결 앱 설정", ToraIcons.Settings, onClick = onBindApp),
                        ToraMenuItem("JSON 파일 내보내기", ToraIcons.Export, onClick = onExportFile),
                        ToraMenuItem("JSON 클립보드 복사", ToraIcons.Copy, onClick = onCopyJson),
                        ToraMenuItem("PNG 요약 카드 공유", ToraIcons.ImageCard, onClick = onSharePngCard),
                        ToraMenuItem("QR 코드 공유", ToraIcons.QrCode, onClick = onShareQr),
                        ToraMenuItem("삭제", ToraIcons.Trash, isDestructive = true, onClick = onDelete)
                    )
                ) {
                    ToraIconButton(
                        icon = ToraIcons.More,
                        onClick = { menuOpen = true },
                        size = 34.dp,
                        iconSize = 18.dp,
                        contentDescription = "프리셋 메뉴"
                    )
                }
            }

            if (!preset.boundPackageName.isNullOrBlank()) {
                ToraBadge(
                    text = "연결 앱: ${preset.boundPackageName}",
                    backgroundColor = colors.brandSoft,
                    contentColor = colors.onBrandSoft
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ToraButton(
                    text = "불러와 실행",
                    icon = ToraIcons.Play,
                    style = ToraButtonStyle.PRIMARY,
                    height = 38.dp,
                    onClick = onLaunchNow,
                    modifier = Modifier.weight(1.2f)
                )
                ToraButton(
                    text = "불러오기",
                    style = ToraButtonStyle.SECONDARY,
                    height = 38.dp,
                    onClick = onApplyOnly,
                    modifier = Modifier.weight(0.9f)
                )
            }
        }
    }
}
