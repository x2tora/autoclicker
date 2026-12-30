package com.xitora.autoclicker.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.xitora.autoclicker.BuildConfig
import com.xitora.autoclicker.domain.ReportCalculator
import com.xitora.autoclicker.model.AutoClickerDataState
import com.xitora.autoclicker.model.BackupSnapshotMeta
import com.xitora.autoclicker.model.ThemeOption
import com.xitora.autoclicker.ui.components.AppUpdateUiState
import com.xitora.autoclicker.ui.components.IrisCompactButton
import com.xitora.autoclicker.ui.icons.SolarIcons
import com.xitora.autoclicker.ui.theme.iris.IrisDesign
import com.xitora.autoclicker.ui.theme.iris.IrisHairlineDivider
import com.xitora.autoclicker.ui.theme.iris.IrisHairlineGroup
import com.xitora.autoclicker.ui.theme.iris.IrisHeroCard
import com.xitora.autoclicker.ui.theme.iris.IrisShimmerSkeleton
import com.xitora.autoclicker.ui.theme.rememberAppSemanticColors
import dev.irisui.content.IrisListIcon
import dev.irisui.content.IrisListItem
import dev.irisui.content.IrisSectionHeader
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.inputs.IrisSlider
import dev.irisui.inputs.IrisSwitch
import dev.irisui.navigation.IrisBackButton
import dev.irisui.navigation.IrisLargeTitleScaffold
import dev.irisui.navigation.IrisSegmentedTabs
import dev.irisui.navigation.titleScrollOffset
import dev.irisui.popups.IrisDialog
import dev.irisui.popups.IrisMenuItem
import dev.irisui.popups.IrisPopupMenuBox
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun MoreSettingsScreen(
    state: AutoClickerDataState,
    snapshots: List<BackupSnapshotMeta>,
    updateUiState: AppUpdateUiState,
    onBack: () -> Unit,
    onUpdateTheme: (ThemeOption) -> Unit,
    onUpdateAmoledBlack: (Boolean) -> Unit,
    onUpdateTargetSize: (Int) -> Unit,
    onUpdateTargetOpacity: (Int) -> Unit,
    onUpdateAntiBotGuide: (Boolean) -> Unit,
    onUpdateOverlayLocked: (Boolean) -> Unit,
    onUpdateKeepScreenOn: (Boolean) -> Unit,
    onUpdateMaxRunMinutes: (Int) -> Unit,
    onUpdateBatteryStop: (Int) -> Unit,
    onUpdateVolumeKey: (Boolean) -> Unit,
    onUpdateAutoSwitchApp: (Boolean) -> Unit,
    onCreateSnapshot: () -> Unit,
    onRestoreSnapshot: (Long) -> Unit,
    onExportAllJson: () -> String,
    onImportAllJson: (String) -> Result<Unit>,
    onResetAllData: () -> Unit,
    onCheckUpdate: () -> Unit,
    onFeedback: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = IrisTheme.colors
    val spacing = IrisDesign.spacing
    val semantic = rememberAppSemanticColors()
    val listState = rememberLazyListState()
    val settings = state.settings

    var maxRunMenuOpen by remember { mutableStateOf(false) }
    var batteryMenuOpen by remember { mutableStateOf(false) }
    var showLicenseDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var showRestoreConfirm by remember { mutableStateOf(false) }
    var restoreTarget by remember { mutableStateOf<BackupSnapshotMeta?>(null) }

    val importFileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val readResult = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: error("파일을 읽을 수 없습니다.")
                }
            }
            readResult.onSuccess { raw ->
                withContext(Dispatchers.IO) { onImportAllJson(raw) }
                    .onSuccess { onFeedback("전체 백업 JSON을 가져왔습니다.") }
                    .onFailure { onFeedback("가져오기 실패: ${it.message}") }
            }.onFailure {
                onFeedback("파일 읽기 오류: ${it.message}")
            }
        }
    }

    val exportFileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val writeResult = withContext(Dispatchers.IO) {
                runCatching {
                    val payload = onExportAllJson().toByteArray(Charsets.UTF_8)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(payload)
                    } ?: error("파일에 쓸 수 없습니다.")
                }
            }
            writeResult.onSuccess {
                onFeedback("백업 JSON 파일을 저장했습니다.")
            }.onFailure {
                onFeedback("저장 오류: ${it.message}")
            }
        }
    }

    val maxRunOptions = listOf(0 to "제한 없음", 30 to "30분", 60 to "60분", 180 to "3시간")
    val batteryOptions = listOf(0 to "사용 안 함", 15 to "15% 이하", 20 to "20% 이하", 30 to "30% 이하")

    IrisLargeTitleScaffold(
        title = "설정",
        subtitle = "AutoClicker v${BuildConfig.VERSION_NAME}",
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

            // 1) Theme
            item(key = "section_theme") {
                IrisSectionHeader("화면 및 테마", topPadding = spacing.sm)
            }
            item(key = "card_theme") {
                Box(Modifier.padding(horizontal = spacing.md)) {
                    IrisHeroCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                            IrisText(text = "테마 모드", style = IrisDesign.type.headline)
                            IrisSegmentedTabs(
                                options = listOf("시스템", "라이트", "다크"),
                                selectedIndex = settings.themeOption.ordinal,
                                onSelectedChange = { onUpdateTheme(ThemeOption.entries[it]) },
                            )
                            IrisText(
                                text = "라이트·다크·AMOLED 순수 블랙 테마를 #6038FF 브랜드 팔레트로 최적화합니다.",
                                style = IrisDesign.type.caption,
                                color = colors.contentSecondary,
                            )
                            IrisHairlineDivider()
                            IrisListItem(
                                headline = "AMOLED 순수 블랙",
                                supporting = "다크 모드에서 #000000 순수 블랙 배경 사용",
                                trailing = {
                                    IrisSwitch(
                                        checked = settings.amoledBlackEnabled,
                                        onCheckedChange = onUpdateAmoledBlack,
                                    )
                                },
                                onClick = { onUpdateAmoledBlack(!settings.amoledBlackEnabled) },
                            )
                        }
                    }
                }
            }

            // 2) Overlay appearance
            item(key = "section_overlay") {
                IrisSectionHeader("오버레이 표시")
            }
            item(key = "group_overlay") {
                Box(Modifier.padding(horizontal = spacing.md)) {
                    var targetSizeDraft by remember(settings.targetSizeDp) { mutableIntStateOf(settings.targetSizeDp) }
                    var targetOpacityDraft by remember(settings.targetOpacityPercent) { mutableIntStateOf(settings.targetOpacityPercent) }
                    IrisHairlineGroup {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = spacing.md, vertical = spacing.sm),
                                verticalArrangement = Arrangement.spacedBy(spacing.xs),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    IrisText("타겟 크기", style = IrisDesign.type.body)
                                    IrisText(
                                        "${targetSizeDraft}dp",
                                        style = IrisDesign.type.numericBodySmall,
                                        color = colors.accentText,
                                    )
                                }
                                IrisSlider(
                                    value = targetSizeDraft.toFloat(),
                                    onValueChange = { targetSizeDraft = it.roundToInt() },
                                    onValueChangeFinished = { onUpdateTargetSize(targetSizeDraft) },
                                    valueRange = 34f..72f,
                                )
                            }
                        }
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = spacing.md, vertical = spacing.sm),
                                verticalArrangement = Arrangement.spacedBy(spacing.xs),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    IrisText("타겟 투명도", style = IrisDesign.type.body)
                                    IrisText(
                                        "${targetOpacityDraft}%",
                                        style = IrisDesign.type.numericBodySmall,
                                        color = colors.accentText,
                                    )
                                }
                                IrisSlider(
                                    value = targetOpacityDraft.toFloat(),
                                    onValueChange = { targetOpacityDraft = it.roundToInt() },
                                    onValueChangeFinished = { onUpdateTargetOpacity(targetOpacityDraft) },
                                    valueRange = 30f..100f,
                                )
                            }
                        }
                        item {
                            IrisListItem(
                                headline = "랜덤 터치 범위 표시",
                                supporting = "랜덤으로 터치되는 범위를 점선 원으로 표시합니다.",
                                trailing = {
                                    IrisSwitch(
                                        checked = settings.showAntiBotZoneGuide,
                                        onCheckedChange = onUpdateAntiBotGuide,
                                    )
                                },
                            )
                        }
                        item {
                            IrisListItem(
                                headline = "오버레이 타겟 잠금",
                                supporting = "실수로 타겟 위치가 드래그되지 않도록 잠급니다.",
                                trailing = {
                                    IrisSwitch(
                                        checked = settings.isOverlayLocked,
                                        onCheckedChange = onUpdateOverlayLocked,
                                    )
                                },
                            )
                        }
                    }
                }
            }

            // 3) Safety & Control
            item(key = "section_safety") {
                IrisSectionHeader("안전 및 제어")
            }
            item(key = "group_safety") {
                Box(Modifier.padding(horizontal = spacing.md)) {
                    IrisHairlineGroup {
                        item {
                            IrisListItem(
                                headline = "실행 중 화면 켜짐 유지",
                                supporting = "자동 클릭 동안 화면 절전을 방지합니다.",
                                trailing = {
                                    IrisSwitch(
                                        checked = settings.keepScreenOnWhileRunning,
                                        onCheckedChange = onUpdateKeepScreenOn,
                                    )
                                },
                            )
                        }
                        item {
                            IrisListItem(
                                headline = "볼륨키 두 번 눌러 제어",
                                supporting = "볼륨↓ 2회: 시작/정지 · 볼륨↑ 2회: 타겟 잠금",
                                trailing = {
                                    IrisSwitch(
                                        checked = settings.volumeKeyControlEnabled,
                                        onCheckedChange = onUpdateVolumeKey,
                                    )
                                },
                            )
                        }
                        item {
                            IrisListItem(
                                headline = "앱별 자동 프리셋 전환",
                                supporting = "연결된 앱이 열리면 해당 프리셋을 자동으로 불러옵니다.",
                                trailing = {
                                    IrisSwitch(
                                        checked = settings.autoSwitchPresetByApp,
                                        onCheckedChange = onUpdateAutoSwitchApp,
                                    )
                                },
                            )
                        }
                        item {
                            IrisPopupMenuBox(
                                expanded = maxRunMenuOpen,
                                onDismissRequest = { maxRunMenuOpen = false },
                                menu = {
                                    maxRunOptions.forEach { (minutes, label) ->
                                        IrisMenuItem(
                                            text = label,
                                            checked = settings.maxRunMinutes == minutes,
                                            onClick = { onUpdateMaxRunMinutes(minutes) },
                                        )
                                    }
                                },
                            ) {
                                IrisListItem(
                                    headline = "최대 연속 실행 시간",
                                    value = maxRunOptions.firstOrNull { it.first == settings.maxRunMinutes }?.second
                                        ?: "${settings.maxRunMinutes}분",
                                    showDropdown = true,
                                    highlighted = maxRunMenuOpen,
                                    onClick = { maxRunMenuOpen = true },
                                )
                            }
                        }
                        item {
                            IrisPopupMenuBox(
                                expanded = batteryMenuOpen,
                                onDismissRequest = { batteryMenuOpen = false },
                                menu = {
                                    batteryOptions.forEach { (percent, label) ->
                                        IrisMenuItem(
                                            text = label,
                                            checked = settings.batteryStopPercent == percent,
                                            onClick = { onUpdateBatteryStop(percent) },
                                        )
                                    }
                                },
                            ) {
                                IrisListItem(
                                    headline = "배터리 보호 자동 중지",
                                    value = batteryOptions.firstOrNull { it.first == settings.batteryStopPercent }?.second
                                        ?: "${settings.batteryStopPercent}% 이하",
                                    showDropdown = true,
                                    highlighted = batteryMenuOpen,
                                    onClick = { batteryMenuOpen = true },
                                )
                            }
                        }
                    }
                }
            }

            // 4) Data & Backup
            item(key = "section_data") {
                IrisSectionHeader("데이터 · 백업")
            }
            item(key = "group_data") {
                Box(Modifier.padding(horizontal = spacing.md)) {
                    IrisHairlineGroup(dividerStart = 56.dp) {
                        item {
                            IrisListItem(
                                headline = "현재 상태 백업",
                                supporting = "현재 설정과 프리셋을 기기에 백업합니다.",
                                leading = { IrisListIcon(SolarIcons.Database, colors.accent) },
                                showChevron = true,
                                onClick = onCreateSnapshot,
                            )
                        }
                        item {
                            IrisListItem(
                                headline = "JSON 파일 내보내기",
                                leading = { IrisListIcon(SolarIcons.Export, colors.accent) },
                                showChevron = true,
                                onClick = {
                                    exportFileLauncher.launch(
                                        "autoclicker_backup_${ReportCalculator.formatDateKey(System.currentTimeMillis())}.json",
                                    )
                                },
                            )
                        }
                        item {
                            IrisListItem(
                                headline = "JSON 파일 가져오기",
                                leading = { IrisListIcon(SolarIcons.Import, colors.accent) },
                                showChevron = true,
                                onClick = { importFileLauncher.launch(arrayOf("application/json", "text/*")) },
                            )
                        }
                        item {
                            IrisListItem(
                                headline = "백업 JSON 클립보드 복사",
                                leading = { IrisListIcon(SolarIcons.Copy, colors.contentSecondary) },
                                showChevron = true,
                                onClick = {
                                    scope.launch {
                                        val raw = withContext(Dispatchers.IO) { onExportAllJson() }
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("app_backup", raw))
                                        onFeedback("전체 백업 JSON을 클립보드에 복사했습니다.")
                                    }
                                },
                            )
                        }
                        item {
                            IrisListItem(
                                headline = "모든 데이터 초기화",
                                supporting = "초기화 직전 자동 백업이 저장됩니다.",
                                leading = { IrisListIcon(SolarIcons.Trash, colors.destructive) },
                                onClick = { showResetConfirm = true },
                            )
                        }
                    }
                }
            }

            // 5) Auto backups (recent 7)
            item(key = "section_snapshots") {
                IrisSectionHeader("자동 백업 (최근 7개)")
            }
            item(key = "group_snapshots") {
                Box(Modifier.padding(horizontal = spacing.md)) {
                    IrisHairlineGroup {
                        if (snapshots.isEmpty()) {
                            item {
                                IrisListItem(
                                    headline = "저장된 자동 백업이 없습니다.",
                                    enabled = false,
                                )
                            }
                        } else {
                            snapshots.forEach { snap ->
                                item {
                                    IrisListItem(
                                        headline = snap.reason,
                                        supporting = "${ReportCalculator.formatShortDateTime(snap.createdAtMs)} · 프리셋 ${snap.presetCount}개 · 기록 ${snap.runCount}건",
                                        trailing = {
                                            IrisCompactButton(
                                                text = "복원",
                                                containerColor = semantic.accentSoft,
                                                contentColor = colors.accentText,
                                                onClick = {
                                                    restoreTarget = snap
                                                    showRestoreConfirm = true
                                                },
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 6) App Info
            item(key = "section_about") {
                IrisSectionHeader("앱 정보")
            }
            item(key = "group_about") {
                Box(Modifier.padding(start = spacing.md, end = spacing.md, bottom = spacing.md)) {
                    IrisHairlineGroup {
                        item {
                            IrisListItem(
                                headline = "버전 v${BuildConfig.VERSION_NAME}",
                                supporting = if (updateUiState.isChecking) "최신 버전 확인 중..."
                                else updateUiState.lastStatusNote ?: "탭하여 최신 업데이트 확인",
                                trailing = if (updateUiState.isChecking) {
                                    {
                                        IrisShimmerSkeleton(
                                            modifier = Modifier.width(56.dp).height(16.dp),
                                            shape = IrisDesign.shapes.pill,
                                        )
                                    }
                                } else null,
                                showChevron = !updateUiState.isChecking,
                                onClick = onCheckUpdate,
                            )
                        }
                        item {
                            IrisListItem(
                                headline = "오픈소스 라이선스",
                                supporting = "Iris UI Kit (ColorOS 17) · Solar Icons · ZXing · Jetpack Compose",
                                showChevron = true,
                                onClick = { showLicenseDialog = true },
                            )
                        }
                    }
                }
            }
        }
    }

    IrisDialog(
        visible = showLicenseDialog,
        onDismissRequest = { showLicenseDialog = false },
        title = "오픈소스 라이선스",
        message = "AutoClicker v${BuildConfig.VERSION_NAME}에 포함된 오픈소스",
        confirmText = "닫기",
        dismissText = null,
        onConfirm = { showLicenseDialog = false },
        content = {
            Column(
                modifier = Modifier.padding(top = spacing.sm),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                LicenseRow("Iris UI Kit (ColorOS 17)", "Apache License 2.0", "Markus-Q/ColorOS-17-Jetpack-Compose")
                IrisHairlineDivider()
                LicenseRow("Solar Icons", "CC BY 4.0", "480-Design/Solar-Icon-Set")
                IrisHairlineDivider()
                LicenseRow("ZXing Core", "Apache License 2.0", "QR code matrix encoding")
                IrisHairlineDivider()
                LicenseRow("Jetpack Compose & Kotlinx", "Apache License 2.0", "Google / JetBrains")
            }
        },
    )

    IrisDialog(
        visible = showRestoreConfirm,
        onDismissRequest = { showRestoreConfirm = false },
        title = "백업 복원",
        message = restoreTarget?.let {
            "'${it.reason}' (${ReportCalculator.formatShortDateTime(it.createdAtMs)}) 시점으로 데이터를 복원합니다."
        },
        confirmText = "복원",
        dismissText = "취소",
        onConfirm = {
            restoreTarget?.let { onRestoreSnapshot(it.id) }
            showRestoreConfirm = false
        },
    )

    IrisDialog(
        visible = showResetConfirm,
        onDismissRequest = { showResetConfirm = false },
        title = "전체 데이터 초기화",
        message = "저장된 모든 프리셋과 기본 설정이 초기화됩니다. 초기화 직전 자동 백업이 저장됩니다.",
        confirmText = "초기화",
        dismissText = "취소",
        destructive = true,
        onConfirm = {
            showResetConfirm = false
            onResetAllData()
        },
    )
}

@Composable
private fun LicenseRow(name: String, license: String, note: String) {
    val colors = IrisTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IrisText(text = name, style = IrisTheme.typography.body)
            IrisText(text = license, style = IrisTheme.typography.caption, color = colors.accentText)
        }
        IrisText(text = note, style = IrisTheme.typography.caption, color = colors.contentSecondary)
    }
}
