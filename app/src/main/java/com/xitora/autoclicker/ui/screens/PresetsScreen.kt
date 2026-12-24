package com.xitora.autoclicker.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xitora.autoclicker.domain.ClickEngineCalculator
import com.xitora.autoclicker.model.AutoClickerDataState
import com.xitora.autoclicker.model.ClickMode
import com.xitora.autoclicker.model.ClickPreset
import com.xitora.autoclicker.ui.components.IrisCompactButton
import com.xitora.autoclicker.ui.components.IrisEmptyStateCard
import com.xitora.autoclicker.ui.components.IrisStatusPill
import com.xitora.autoclicker.ui.components.QrShareDialog
import com.xitora.autoclicker.ui.icons.AppIcons
import com.xitora.autoclicker.ui.theme.rememberAppSemanticColors
import com.xitora.autoclicker.util.ShareCardGenerator
import dev.irisui.buttons.IconButtonStyle
import dev.irisui.buttons.IrisIconButton
import dev.irisui.buttons.IrisPrimaryButton
import dev.irisui.buttons.IrisSecondaryButton
import dev.irisui.content.IrisCard
import dev.irisui.content.IrisIconTile
import dev.irisui.content.IrisSectionHeader
import dev.irisui.core.IrisIcons
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.inputs.IrisSearchBar
import dev.irisui.navigation.IrisChip
import dev.irisui.navigation.IrisChipRow
import dev.irisui.popups.IrisDialog
import dev.irisui.popups.IrisInputDialog
import dev.irisui.popups.IrisMenuDivider
import dev.irisui.popups.IrisMenuItem
import dev.irisui.popups.IrisPopupMenuBox

private enum class PresetFilter(val label: String, val mode: ClickMode?) {
    ALL("전체", null),
    SINGLE("단일", ClickMode.SINGLE),
    MULTI("다중", ClickMode.MULTI),
    SCENARIO("시나리오", ClickMode.SCENARIO),
}

@Composable
fun PresetsScreen(
    state: AutoClickerDataState,
    listState: LazyListState,
    contentPadding: PaddingValues,
    largeTitle: @Composable () -> Unit,
    onApplyPreset: (ClickPreset, Boolean) -> Unit,
    onRenamePreset: (String, String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onSaveCurrentSingle: () -> Unit,
    onSaveCurrentMulti: () -> Unit,
    onSaveCurrentScenario: () -> Unit,
    onExportPreset: (String, Boolean) -> String?,
    onImportPreset: (String) -> Result<ClickPreset>,
    onUpdatePresetBoundPackage: (String, String?) -> Unit,
    onNotify: (String) -> Unit,
) {
    val context = LocalContext.current
    val colors = IrisTheme.colors
    val semantic = rememberAppSemanticColors()

    var selectedFilter by remember { mutableStateOf(PresetFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }

    var showImportDialog by remember { mutableStateOf(false) }

    var showRenameDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<ClickPreset?>(null) }
    var renameDraft by remember { mutableStateOf("") }

    var showBindDialog by remember { mutableStateOf(false) }
    var bindTarget by remember { mutableStateOf<ClickPreset?>(null) }
    var bindDraft by remember { mutableStateOf("") }

    var showDeleteDialog by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<ClickPreset?>(null) }

    var showQrDialog by remember { mutableStateOf(false) }
    var qrTarget by remember { mutableStateOf<ClickPreset?>(null) }

    var pendingExportJson by remember { mutableStateOf<String?>(null) }

    val exportPresetLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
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
        contract = ActivityResultContracts.OpenDocument(),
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

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
    ) {
        item(key = "large_title") {
            largeTitle()
        }

        // 1) Search bar
        item(key = "preset_search") {
            IrisSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "프리셋 이름 검색",
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        // 2) Filter chips
        item(key = "preset_chips") {
            Box(Modifier.padding(top = 12.dp)) {
                IrisChipRow(contentPadding = PaddingValues(horizontal = 16.dp)) {
                    PresetFilter.entries.forEach { filter ->
                        item(key = filter.name) {
                            val cnt = if (filter.mode == null) state.presets.size
                            else state.presets.count { it.mode == filter.mode }
                            IrisChip(
                                text = if (cnt > 0) "${filter.label} $cnt" else filter.label,
                                selected = selectedFilter == filter,
                                onClick = { selectedFilter = filter },
                            )
                        }
                    }
                }
            }
        }

        // 3) Quick save & import card
        item(key = "section_quick_save") {
            IrisSectionHeader("새 프리셋 저장 · 가져오기", topPadding = 18.dp)
        }
        item(key = "preset_quick_actions") {
            Box(Modifier.padding(horizontal = 16.dp)) {
                IrisCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            IrisCompactButton(
                                text = "단일",
                                leadingIcon = AppIcons.SingleTarget,
                                containerColor = semantic.accentSoft,
                                contentColor = colors.accentText,
                                onClick = onSaveCurrentSingle,
                                modifier = Modifier.weight(1f),
                            )
                            IrisCompactButton(
                                text = "다중",
                                leadingIcon = AppIcons.MultiTarget,
                                containerColor = semantic.successSoft,
                                contentColor = semantic.success,
                                onClick = onSaveCurrentMulti,
                                modifier = Modifier.weight(1f),
                            )
                            IrisCompactButton(
                                text = "시나리오",
                                leadingIcon = AppIcons.Scenario,
                                containerColor = semantic.warningSoft,
                                contentColor = semantic.warning,
                                onClick = onSaveCurrentScenario,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        IrisSecondaryButton(
                            text = "JSON / 클립보드에서 가져오기",
                            leadingIcon = AppIcons.Import,
                            onClick = { showImportDialog = true },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        // 4) Presets list
        item(key = "section_presets") {
            IrisSectionHeader("저장된 프리셋 (${filteredPresets.size})", topPadding = 22.dp)
        }

        if (filteredPresets.isEmpty()) {
            item(key = "presets_empty") {
                Box(Modifier.padding(horizontal = 16.dp)) {
                    IrisEmptyStateCard(
                        icon = AppIcons.Presets,
                        title = if (state.presets.isEmpty()) "저장된 프리셋이 없습니다" else "조건에 맞는 프리셋이 없습니다",
                        description = if (state.presets.isEmpty()) {
                            "위 버튼으로 현재 단일·다중·시나리오 설정을 저장하거나 JSON 파일을 가져오세요."
                        } else {
                            "다른 필터를 선택하거나 검색어를 지워보세요."
                        },
                    )
                }
            }
        } else {
            items(filteredPresets, key = { it.id }) { preset ->
                Box(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp)) {
                    PresetItemCard(
                        preset = preset,
                        onLaunchNow = { onApplyPreset(preset, true) },
                        onApplyOnly = { onApplyPreset(preset, false) },
                        onRename = {
                            renameTarget = preset
                            renameDraft = preset.name
                            showRenameDialog = true
                        },
                        onBindApp = {
                            bindTarget = preset
                            bindDraft = preset.boundPackageName.orEmpty()
                            showBindDialog = true
                        },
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
                        onShareQr = {
                            qrTarget = preset
                            showQrDialog = true
                        },
                        onDelete = {
                            deleteTarget = preset
                            showDeleteDialog = true
                        },
                    )
                }
            }
        }
    }

    // Always-mounted popups driven by visible Boolean for smooth Iris exit animations
    IrisDialog(
        visible = showImportDialog,
        onDismissRequest = { showImportDialog = false },
        title = "개별 프리셋 가져오기",
        message = "내보낸 프리셋 JSON 파일 또는 클립보드 내용을 불러옵니다.",
        confirmText = "닫기",
        dismissText = null,
        onConfirm = { showImportDialog = false },
        content = {
            Column(
                modifier = Modifier.padding(top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IrisPrimaryButton(
                    text = "JSON 파일 선택",
                    leadingIcon = AppIcons.Import,
                    onClick = { importPresetLauncher.launch(arrayOf("application/json", "text/*")) },
                    modifier = Modifier.fillMaxWidth(),
                )
                IrisSecondaryButton(
                    text = "클립보드 JSON 붙여넣기",
                    leadingIcon = AppIcons.Paste,
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        val raw = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
                        if (raw.isBlank() || !raw.startsWith("{")) {
                            onNotify("클립보드에 유효한 프리셋 JSON이 없습니다.")
                            return@IrisSecondaryButton
                        }
                        onImportPreset(raw).onSuccess { imported ->
                            showImportDialog = false
                            onNotify("'${imported.name}' 프리셋을 가져왔습니다.")
                        }.onFailure { err ->
                            onNotify("가져오기 실패: ${err.message}")
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
    )

    IrisInputDialog(
        visible = showRenameDialog,
        onDismissRequest = { showRenameDialog = false },
        title = "프리셋 이름 변경",
        value = renameDraft,
        onValueChange = { renameDraft = it },
        placeholder = "새 이름 입력",
        confirmText = "저장",
        dismissText = "취소",
        onConfirm = { name ->
            renameTarget?.let { onRenamePreset(it.id, name) }
            showRenameDialog = false
        },
    )

    IrisInputDialog(
        visible = showBindDialog,
        onDismissRequest = { showBindDialog = false },
        title = "연결 앱 패키지 설정",
        message = "해당 앱이 열리면 자동으로 이 프리셋으로 전환합니다. 비워두면 해제됩니다.",
        value = bindDraft,
        onValueChange = { bindDraft = it },
        placeholder = "예: com.example.game",
        confirmText = "저장",
        dismissText = "취소",
        allowEmpty = true,
        onConfirm = { pkg ->
            bindTarget?.let { onUpdatePresetBoundPackage(it.id, pkg.trim().ifBlank { null }) }
            showBindDialog = false
        },
    )

    IrisDialog(
        visible = showDeleteDialog,
        onDismissRequest = { showDeleteDialog = false },
        title = "프리셋 삭제",
        message = deleteTarget?.let { "'${it.name}'을(를) 삭제하시겠습니까? 삭제 직전 자동 스냅샷에서 복원할 수 있습니다." },
        confirmText = "삭제",
        dismissText = "취소",
        destructive = true,
        onConfirm = {
            deleteTarget?.let { onDeletePreset(it.id) }
            showDeleteDialog = false
        },
    )

    QrShareDialog(
        visible = showQrDialog,
        preset = qrTarget,
        fullJson = qrTarget?.let { onExportPreset(it.id, true).orEmpty() }.orEmpty(),
        compactJson = qrTarget?.let { onExportPreset(it.id, false).orEmpty() }.orEmpty(),
        onDismiss = { showQrDialog = false },
        onFeedback = onNotify,
    )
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
    onDelete: () -> Unit,
) {
    val colors = IrisTheme.colors
    val semantic = rememberAppSemanticColors()
    var menuOpen by remember { mutableStateOf(false) }
    val (icon, tileColor) = modeVisual(preset.mode)
    val intervalMs = ClickEngineCalculator.toMillis(preset.timing.intervalValue, preset.timing.intervalUnit)

    IrisCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                IrisIconTile(icon = icon, color = tileColor, size = 40.dp, shape = IrisTheme.shapes.small)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    IrisText(
                        text = preset.name,
                        style = IrisTheme.typography.headline,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    IrisText(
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
                        style = IrisTheme.typography.caption.copy(fontFeatureSettings = "tnum"),
                        color = colors.contentSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IrisPopupMenuBox(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    menu = {
                        IrisMenuItem("이름 변경", onClick = onRename, icon = AppIcons.Edit)
                        IrisMenuItem("연결 앱 설정", onClick = onBindApp, icon = AppIcons.Settings)
                        IrisMenuDivider()
                        IrisMenuItem("JSON 파일 내보내기", onClick = onExportFile, icon = AppIcons.Export)
                        IrisMenuItem("JSON 클립보드 복사", onClick = onCopyJson, icon = AppIcons.Copy)
                        IrisMenuItem("PNG 요약 카드 공유", onClick = onSharePngCard, icon = AppIcons.ImageCard)
                        IrisMenuItem("QR 코드 공유", onClick = onShareQr, icon = AppIcons.QrCode)
                        IrisMenuDivider()
                        IrisMenuItem("삭제", onClick = onDelete, icon = IrisIcons.Trash, destructive = true)
                    },
                ) {
                    IrisIconButton(
                        icon = IrisIcons.More,
                        onClick = { menuOpen = true },
                        contentDescription = "프리셋 메뉴",
                        style = IconButtonStyle.Plain,
                        size = 36.dp,
                        tint = colors.contentSecondary,
                    )
                }
            }

            if (!preset.boundPackageName.isNullOrBlank()) {
                IrisStatusPill(
                    text = "연결 앱: ${preset.boundPackageName}",
                    containerColor = semantic.accentSoft,
                    contentColor = colors.accentText,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IrisCompactButton(
                    text = "불러와 실행",
                    leadingIcon = AppIcons.Play,
                    isPrimary = true,
                    onClick = onLaunchNow,
                    modifier = Modifier.weight(1.25f),
                )
                IrisCompactButton(
                    text = "불러오기",
                    onClick = onApplyOnly,
                    modifier = Modifier.weight(0.85f),
                )
            }
        }
    }
}
