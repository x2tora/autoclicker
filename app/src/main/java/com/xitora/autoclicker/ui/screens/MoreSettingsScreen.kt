package com.xitora.autoclicker.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.xitora.autoclicker.BuildConfig
import com.xitora.autoclicker.domain.ReportCalculator
import com.xitora.autoclicker.model.AutoClickerDataState
import com.xitora.autoclicker.model.BackupSnapshotMeta
import com.xitora.autoclicker.model.ThemeOption
import com.xitora.autoclicker.ui.components.AppUpdateUiState
import com.xitora.autoclicker.ui.components.tora.CollapsingTopBar
import com.xitora.autoclicker.ui.components.tora.ConfirmActionDialog
import com.xitora.autoclicker.ui.components.tora.ToraButton
import com.xitora.autoclicker.ui.components.tora.ToraButtonStyle
import com.xitora.autoclicker.ui.components.tora.ToraCard
import com.xitora.autoclicker.ui.components.tora.ToraChip
import com.xitora.autoclicker.ui.components.tora.ToraDialog
import com.xitora.autoclicker.ui.components.tora.ToraDivider
import com.xitora.autoclicker.ui.components.tora.ToraSegmentedTabs
import com.xitora.autoclicker.ui.components.tora.ToraSwitch
import com.xitora.autoclicker.ui.icons.ToraDuotoneIcon
import com.xitora.autoclicker.ui.icons.ToraIcons
import com.xitora.autoclicker.ui.theme.ToraTheme
import com.xitora.autoclicker.ui.theme.elasticOverscroll

@Composable
fun MoreSettingsScreen(
    state: AutoClickerDataState,
    snapshots: List<BackupSnapshotMeta>,
    updateUiState: AppUpdateUiState,
    onBack: () -> Unit,
    onUpdateTheme: (ThemeOption) -> Unit,
    onUpdateAmoled: (Boolean) -> Unit,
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
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val colors = ToraTheme.colors
    val listState = rememberLazyListState()
    val settings = state.settings

    val collapsedFraction by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / 120f).coerceIn(0f, 1f)
        }
    }

    var showLicenseDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var pendingRestoreSnapshot by remember { mutableStateOf<BackupSnapshotMeta?>(null) }

    val importFileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                ?: error("파일을 읽을 수 없습니다.")
        }.onSuccess { raw ->
            onImportAllJson(raw)
                .onSuccess { onFeedback("전체 백업 JSON을 가져왔습니다.") }
                .onFailure { onFeedback("가져오기 실패: ${it.message}") }
        }.onFailure {
            onFeedback("파일 읽기 오류: ${it.message}")
        }
    }

    val exportFileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(onExportAllJson().toByteArray(Charsets.UTF_8))
            } ?: error("파일에 쓸 수 없습니다.")
        }.onSuccess {
            onFeedback("백업 JSON 파일을 저장했습니다.")
        }.onFailure {
            onFeedback("저장 오류: ${it.message}")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
    ) {
        CollapsingTopBar(
            title = "설정",
            subtitle = "AutoClicker v${BuildConfig.VERSION_NAME} · ToraDS 2.0",
            collapsedFraction = collapsedFraction,
            onBackClick = onBack
        )

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .elasticOverscroll(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1) 화면 및 테마 (Light / Dark / AMOLED Pure Black)
            item(key = "section_theme") {
                SettingsSectionHeader("화면 및 테마")
                Spacer(Modifier.height(8.dp))
                ToraCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            BasicText(
                                text = "테마 모드",
                                style = ToraTheme.typography.titleSmall.copy(color = colors.textPrimary)
                            )
                            ToraSegmentedTabs(
                                tabs = listOf("시스템", "라이트", "다크"),
                                selectedIndex = settings.themeOption.ordinal,
                                onSelect = { onUpdateTheme(ThemeOption.entries[it]) }
                            )
                        }
                        ToraDivider()
                        SettingSwitchRow(
                            title = "AMOLED 순수 블랙",
                            subtitle = "다크 모드에서 배경을 #000000 순수 블랙으로 표시합니다.",
                            checked = settings.amoledBlackEnabled,
                            onCheckedChange = onUpdateAmoled
                        )
                    }
                }
            }

            // 2) 오버레이 표시 및 타겟
            item(key = "section_overlay") {
                SettingsSectionHeader("오버레이 표시")
                Spacer(Modifier.height(8.dp))
                ToraCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                BasicText(
                                    text = "타겟 크기",
                                    style = ToraTheme.typography.titleSmall.copy(color = colors.textPrimary)
                                )
                                BasicText(
                                    text = "${settings.targetSizeDp}dp",
                                    style = ToraTheme.typography.code.copy(color = colors.brand)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(38, 46, 54, 64).forEach { sz ->
                                    ToraChip(
                                        label = "${sz}dp",
                                        selected = settings.targetSizeDp == sz,
                                        onClick = { onUpdateTargetSize(sz) }
                                    )
                                }
                            }
                        }
                        ToraDivider()
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                BasicText(
                                    text = "타겟 투명도",
                                    style = ToraTheme.typography.titleSmall.copy(color = colors.textPrimary)
                                )
                                BasicText(
                                    text = "${settings.targetOpacityPercent}%",
                                    style = ToraTheme.typography.code.copy(color = colors.brand)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(50, 75, 92, 100).forEach { pct ->
                                    ToraChip(
                                        label = "$pct%",
                                        selected = settings.targetOpacityPercent == pct,
                                        onClick = { onUpdateTargetOpacity(pct) }
                                    )
                                }
                            }
                        }
                        ToraDivider()
                        SettingSwitchRow(
                            title = "안티봇 반경 가이드 표시",
                            subtitle = "랜덤 클릭 범위를 점선 원으로 표시합니다.",
                            checked = settings.showAntiBotZoneGuide,
                            onCheckedChange = onUpdateAntiBotGuide
                        )
                        ToraDivider()
                        SettingSwitchRow(
                            title = "오버레이 타겟 잠금",
                            subtitle = "실수로 타겟 위치가 드래그되지 않도록 잠급니다.",
                            checked = settings.isOverlayLocked,
                            onCheckedChange = onUpdateOverlayLocked
                        )
                    }
                }
            }

            // 3) 안전 및 제어
            item(key = "section_safety") {
                SettingsSectionHeader("안전 및 제어")
                Spacer(Modifier.height(8.dp))
                ToraCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        SettingSwitchRow(
                            title = "실행 중 화면 켜짐 유지",
                            subtitle = "자동 클릭 동안 화면 절전을 방지합니다.",
                            checked = settings.keepScreenOnWhileRunning,
                            onCheckedChange = onUpdateKeepScreenOn
                        )
                        ToraDivider()
                        SettingSwitchRow(
                            title = "볼륨키 두 번 눌러 제어",
                            subtitle = "볼륨↓ 2회: 시작/정지 · 볼륨↑ 2회: 타겟 잠금",
                            checked = settings.volumeKeyControlEnabled,
                            onCheckedChange = onUpdateVolumeKey
                        )
                        ToraDivider()
                        SettingSwitchRow(
                            title = "앱별 자동 프리셋 전환",
                            subtitle = "연결된 앱이 열리면 해당 프리셋을 자동으로 불러옵니다.",
                            checked = settings.autoSwitchPresetByApp,
                            onCheckedChange = onUpdateAutoSwitchApp
                        )
                        ToraDivider()
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                BasicText(
                                    text = "최대 연속 실행 시간",
                                    style = ToraTheme.typography.titleSmall.copy(color = colors.textPrimary)
                                )
                                BasicText(
                                    text = if (settings.maxRunMinutes <= 0) "제한 없음" else "${settings.maxRunMinutes}분",
                                    style = ToraTheme.typography.code.copy(color = colors.brand)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(0 to "없음", 30 to "30분", 60 to "60분", 180 to "3시간").forEach { (m, label) ->
                                    ToraChip(
                                        label = label,
                                        selected = settings.maxRunMinutes == m,
                                        onClick = { onUpdateMaxRunMinutes(m) }
                                    )
                                }
                            }
                        }
                        ToraDivider()
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                BasicText(
                                    text = "배터리 보호 자동 중지",
                                    style = ToraTheme.typography.titleSmall.copy(color = colors.textPrimary)
                                )
                                BasicText(
                                    text = if (settings.batteryStopPercent <= 0) "사용 안 함" else "${settings.batteryStopPercent}% 이하",
                                    style = ToraTheme.typography.code.copy(color = colors.brand)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(0 to "끔", 15 to "15%", 20 to "20%", 30 to "30%").forEach { (p, label) ->
                                    ToraChip(
                                        label = label,
                                        selected = settings.batteryStopPercent == p,
                                        onClick = { onUpdateBatteryStop(p) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4) 데이터 · SQLite 7-스냅샷 백업
            item(key = "section_data") {
                SettingsSectionHeader("데이터 · 자동 스냅샷 (최근 7개)")
                Spacer(Modifier.height(8.dp))
                ToraCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ToraButton(
                                text = "스냅샷 저장",
                                icon = ToraIcons.Database,
                                style = ToraButtonStyle.TONAL,
                                height = 40.dp,
                                onClick = onCreateSnapshot,
                                modifier = Modifier.weight(1f)
                            )
                            ToraButton(
                                text = "JSON 내보내기",
                                icon = ToraIcons.Export,
                                style = ToraButtonStyle.SECONDARY,
                                height = 40.dp,
                                onClick = {
                                    exportFileLauncher.launch("autoclicker_backup_${ReportCalculator.formatDateKey(System.currentTimeMillis())}.json")
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ToraButton(
                                text = "JSON 파일 가져오기",
                                icon = ToraIcons.FolderOpen,
                                style = ToraButtonStyle.SECONDARY,
                                height = 40.dp,
                                onClick = { importFileLauncher.launch(arrayOf("application/json", "text/*")) },
                                modifier = Modifier.weight(1f)
                            )
                            ToraButton(
                                text = "초기화",
                                icon = ToraIcons.Trash,
                                style = ToraButtonStyle.DESTRUCTIVE,
                                height = 40.dp,
                                onClick = { showResetConfirm = true },
                                modifier = Modifier.weight(0.7f)
                            )
                        }

                        ToraDivider()
                        if (snapshots.isEmpty()) {
                            BasicText(
                                text = "저장된 로컬 스냅샷이 없습니다.",
                                style = ToraTheme.typography.bodySmall.copy(color = colors.textTertiary)
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                snapshots.forEach { snap ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(colors.surfaceSecondary)
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            BasicText(
                                                text = snap.reason,
                                                style = ToraTheme.typography.labelLarge.copy(color = colors.textPrimary),
                                                maxLines = 1
                                            )
                                            BasicText(
                                                text = "${ReportCalculator.formatShortDateTime(snap.createdAtMs)} · 프리셋 ${snap.presetCount}개 · 이력 ${snap.runCount}건",
                                                style = ToraTheme.typography.code.copy(color = colors.textTertiary)
                                            )
                                        }
                                        ToraButton(
                                            text = "복원",
                                            style = ToraButtonStyle.TONAL,
                                            height = 30.dp,
                                            contentPadding = PaddingValues(horizontal = 10.dp),
                                            onClick = { pendingRestoreSnapshot = snap }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5) 앱 정보 & 오픈소스 라이선스
            item(key = "section_about") {
                SettingsSectionHeader("앱 정보")
                Spacer(Modifier.height(8.dp))
                ToraCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onCheckUpdate)
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                BasicText(
                                    text = "버전 v${BuildConfig.VERSION_NAME}",
                                    style = ToraTheme.typography.titleSmall.copy(
                                        color = colors.textPrimary,
                                        fontFeatureSettings = "tnum"
                                    )
                                )
                                BasicText(
                                    text = updateUiState.lastStatusNote ?: "탭하여 최신 업데이트 확인",
                                    style = ToraTheme.typography.bodySmall.copy(color = colors.textTertiary)
                                )
                            }
                            ToraDuotoneIcon(
                                icon = ToraIcons.Refresh,
                                tint = colors.brand,
                                size = 20.dp
                            )
                        }
                        ToraDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showLicenseDialog = true }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                BasicText(
                                    text = "오픈소스 라이선스",
                                    style = ToraTheme.typography.titleSmall.copy(color = colors.textPrimary)
                                )
                                BasicText(
                                    text = "Solar Icons · Wanted Sans · ZXing · Jetpack Compose",
                                    style = ToraTheme.typography.bodySmall.copy(color = colors.textTertiary)
                                )
                            }
                            ToraDuotoneIcon(
                                icon = ToraIcons.ChevronRight,
                                tint = colors.textTertiary,
                                size = 18.dp
                            )
                        }
                        ToraDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("app_backup", onExportAllJson()))
                                    onFeedback("전체 백업 JSON을 클립보드에 복사했습니다.")
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            BasicText(
                                text = "백업 JSON 클립보드 복사",
                                style = ToraTheme.typography.titleSmall.copy(color = colors.textPrimary)
                            )
                            ToraDuotoneIcon(
                                icon = ToraIcons.Copy,
                                tint = colors.textTertiary,
                                size = 18.dp
                            )
                        }
                    }
                }
            }
        }
    }

    if (showLicenseDialog) {
        ToraDialog(
            onDismissRequest = { showLicenseDialog = false },
            title = "오픈소스 라이선스",
            subtitle = "AutoClicker v${BuildConfig.VERSION_NAME}에 포함된 오픈소스 및 에셋",
            content = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LicenseRow("Solar Icons (Bold Duotone)", "CC BY 4.0", "2-layer duotone icon system")
                    ToraDivider()
                    LicenseRow("Wanted Sans", "SIL Open Font License 1.1", "Copyright (c) Wanted Lab, Inc.")
                    ToraDivider()
                    LicenseRow("ZXing Core", "Apache License 2.0", "QR code matrix encoding")
                    ToraDivider()
                    LicenseRow("Jetpack Compose & Kotlinx", "Apache License 2.0", "Google / JetBrains")
                }
            },
            footer = {
                ToraButton(
                    text = "닫기",
                    style = ToraButtonStyle.PRIMARY,
                    onClick = { showLicenseDialog = false },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        )
    }

    pendingRestoreSnapshot?.let { snap ->
        ConfirmActionDialog(
            title = "스냅샷 복원",
            message = "'${snap.reason}' (${ReportCalculator.formatShortDateTime(snap.createdAtMs)}) 시점으로 데이터를 복원합니다.",
            confirmText = "복원",
            onConfirm = { onRestoreSnapshot(snap.id) },
            onDismiss = { pendingRestoreSnapshot = null }
        )
    }

    if (showResetConfirm) {
        ConfirmActionDialog(
            title = "전체 데이터 초기화",
            message = "저장된 모든 프리셋과 워크스페이스 설정이 초기화됩니다. 초기화 직전 자동 스냅샷이 저장됩니다.",
            confirmText = "초기화",
            isDestructive = true,
            onConfirm = onResetAllData,
            onDismiss = { showResetConfirm = false }
        )
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    BasicText(
        text = title,
        style = ToraTheme.typography.labelLarge.copy(
            color = ToraTheme.colors.textTertiary,
            fontWeight = FontWeight.SemiBold
        ),
        modifier = Modifier.padding(horizontal = 4.dp)
    )
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = ToraTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            BasicText(
                text = title,
                style = ToraTheme.typography.titleSmall.copy(color = colors.textPrimary)
            )
            BasicText(
                text = subtitle,
                style = ToraTheme.typography.bodySmall.copy(color = colors.textTertiary)
            )
        }
        ToraSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun LicenseRow(name: String, license: String, note: String) {
    val colors = ToraTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicText(
                text = name,
                style = ToraTheme.typography.titleSmall.copy(color = colors.textPrimary)
            )
            BasicText(
                text = license,
                style = ToraTheme.typography.labelSmall.copy(color = colors.brand)
            )
        }
        BasicText(
            text = note,
            style = ToraTheme.typography.bodySmall.copy(color = colors.textTertiary)
        )
    }
}
