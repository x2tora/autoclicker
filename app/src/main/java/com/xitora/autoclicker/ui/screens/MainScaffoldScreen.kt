package com.xitora.autoclicker.ui.screens

import android.app.Activity
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xitora.autoclicker.model.ClickMode
import com.xitora.autoclicker.model.ClickPreset
import com.xitora.autoclicker.ui.components.AppUpdateDialog
import com.xitora.autoclicker.ui.components.IrisToastBanner
import com.xitora.autoclicker.ui.components.rememberIrisToastState
import com.xitora.autoclicker.ui.icons.AppIcons
import com.xitora.autoclicker.viewmodel.AutoClickerViewModel
import dev.irisui.buttons.IrisIconButton
import dev.irisui.core.IrisIcons
import dev.irisui.navigation.IrisBottomNavPill
import dev.irisui.navigation.IrisLargeTitleScaffold
import dev.irisui.navigation.IrisPageHost
import dev.irisui.navigation.NavItem
import dev.irisui.navigation.rememberPageStack
import dev.irisui.navigation.titleScrollOffset
import dev.irisui.popups.IrisDialog
import dev.irisui.popups.IrisInputDialog

sealed interface AppScreenRoute {
    data object Main : AppScreenRoute
    data object Settings : AppScreenRoute
}

@Composable
fun MainScaffoldScreen(
    viewModel: AutoClickerViewModel,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val runtime by viewModel.runtime.collectAsStateWithLifecycle()
    val snapshots by viewModel.snapshots.collectAsStateWithLifecycle()
    val updateUiState by viewModel.updateUiState.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val toastState = rememberIrisToastState()

    val pageStack = rememberPageStack<AppScreenRoute>(AppScreenRoute.Main)
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var lastBackPressMs by remember { mutableLongStateOf(0L) }

    var showAccessibilityDialog by remember { mutableStateOf(false) }
    var showSavePresetDialog by remember { mutableStateOf(false) }
    var lastSavePresetMode by remember { mutableStateOf(ClickMode.SINGLE) }
    var savePresetName by remember { mutableStateOf("") }

    fun openSavePresetDialog(mode: ClickMode) {
        lastSavePresetMode = mode
        savePresetName = ""
        showSavePresetDialog = true
    }

    fun toggleOrLaunchOverlay(mode: ClickMode) {
        val ok = viewModel.toggleOverlay(mode)
        if (!ok) {
            showAccessibilityDialog = true
        }
    }

    fun launchPresetOverlay(preset: ClickPreset, startOverlay: Boolean) {
        viewModel.applyPreset(preset)
        if (startOverlay) {
            val ok = viewModel.startOverlay(preset.mode, preset.id)
            if (!ok) {
                showAccessibilityDialog = true
            } else {
                toastState.show("'${preset.name}' 프리셋으로 오버레이를 실행했습니다.")
            }
        } else {
            toastState.show("'${preset.name}' 설정을 불러왔습니다.")
        }
    }

    // Only intercept back at root so IrisPageHost's PredictiveBackHandler drives Settings pop gesture.
    BackHandler(enabled = !pageStack.canPop) {
        if (selectedTab != 0) {
            selectedTab = 0
            lastBackPressMs = 0L
        } else {
            val now = SystemClock.elapsedRealtime()
            if (now - lastBackPressMs <= 2_000L) {
                (context as? Activity)?.finish()
            } else {
                lastBackPressMs = now
                toastState.show("한 번 더 누르면 종료됩니다.")
            }
        }
    }

    val navItems = remember {
        listOf(
            NavItem("홈", IrisIcons.Home, IrisIcons.HomeFilled),
            NavItem("프리셋", AppIcons.Presets, AppIcons.PresetsFilled),
            NavItem("테스트", AppIcons.Touch, AppIcons.TouchFilled),
            NavItem("가이드", AppIcons.Guide, AppIcons.GuideFilled),
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        IrisPageHost(pageStack) { route ->
            when (route) {
                AppScreenRoute.Main -> {
                    val homeListState = rememberLazyListState()
                    val presetsListState = rememberLazyListState()
                    val guideListState = rememberLazyListState()

                    val activeTitle = when (selectedTab) {
                        0 -> "AutoClicker"
                        1 -> "프리셋"
                        2 -> "터치 테스트"
                        else -> "가이드"
                    }
                    val activeSubtitle = when (selectedTab) {
                        0 -> if (runtime.isAccessibilityEnabled) "접근성 준비됨" else "접근성 권한 필요"
                        1 -> "저장됨 ${state.presets.size}개"
                        2 -> "오버레이 반응 속도와 좌표를 점검하세요"
                        else -> "안정적인 자동 클릭 동작을 위한 필수 설정"
                    }
                    val activeScrollOffset: () -> Float = when (selectedTab) {
                        0 -> homeListState.titleScrollOffset()
                        1 -> presetsListState.titleScrollOffset()
                        2 -> ({ 0f })
                        else -> guideListState.titleScrollOffset()
                    }

                    IrisLargeTitleScaffold(
                        title = activeTitle,
                        subtitle = activeSubtitle,
                        scrollOffset = activeScrollOffset,
                        actions = {
                            if (selectedTab == 0) {
                                IrisIconButton(
                                    icon = AppIcons.Refresh,
                                    onClick = {
                                        viewModel.refreshAll()
                                        toastState.show("상태를 동기화했습니다.")
                                    },
                                    contentDescription = "새로고침",
                                )
                            }
                            IrisIconButton(
                                icon = AppIcons.Settings,
                                onClick = { pageStack.push(AppScreenRoute.Settings) },
                                contentDescription = "설정",
                            )
                        },
                        bottomBar = {
                            IrisBottomNavPill(
                                items = navItems,
                                selectedIndex = selectedTab,
                                onSelectedChange = { selectedTab = it },
                            )
                        },
                    ) { padding ->
                        when (selectedTab) {
                            0 -> HomeScreen(
                                state = state,
                                runtime = runtime,
                                listState = homeListState,
                                contentPadding = padding,
                                largeTitle = { LargeTitle() },
                                onLaunchMode = { toggleOrLaunchOverlay(it) },
                                onToggleClicking = {
                                    if (!viewModel.toggleOverlayClicking()) showAccessibilityDialog = true
                                },
                                onCloseOverlay = { viewModel.hideOverlay() },
                                onOpenAccessibilitySettings = { viewModel.openAccessibilitySettings() },
                                onOpenAppInfoSettings = { viewModel.openAppInfoSettings() },
                                onUpdateSingleConfig = { viewModel.updateSingleConfig(it) },
                                onUpdateMultiConfig = { viewModel.updateMultiConfig(it, true) },
                                onAddTarget = { viewModel.addMultiTarget() },
                                onDeleteTarget = { viewModel.removeMultiTargetById(it) },
                                onUpdateScenarioConfig = { viewModel.updateScenarioConfig(it) },
                                onAddScenarioStep = { viewModel.addScenarioStep(it) },
                                onDeleteScenarioStep = { viewModel.removeScenarioStepById(it) },
                                onMoveScenarioStep = { id, up -> viewModel.moveScenarioStep(id, up) },
                                onDuplicateScenarioStep = { viewModel.duplicateScenarioStep(it) },
                                onToggleScenarioStepEnabled = { viewModel.toggleScenarioStepEnabled(it) },
                                onResetScenarioSteps = { viewModel.clearScenarioSteps() },
                                onSavePresetClick = { mode -> openSavePresetDialog(mode) },
                                onLaunchPreset = { preset -> launchPresetOverlay(preset, startOverlay = true) },
                                onNavigateTab = { idx -> selectedTab = idx.coerceIn(0, 3) },
                                onNotify = { toastState.show(it) },
                            )
                            1 -> PresetsScreen(
                                state = state,
                                listState = presetsListState,
                                contentPadding = padding,
                                largeTitle = { LargeTitle() },
                                onApplyPreset = { preset, startOverlay -> launchPresetOverlay(preset, startOverlay) },
                                onRenamePreset = { id, newName ->
                                    viewModel.renamePreset(id, newName)
                                    toastState.show("프리셋 이름을 변경했습니다.")
                                },
                                onDeletePreset = { id ->
                                    viewModel.deletePreset(id)
                                    toastState.show("프리셋을 삭제했습니다.")
                                },
                                onSaveCurrentSingle = { openSavePresetDialog(ClickMode.SINGLE) },
                                onSaveCurrentMulti = { openSavePresetDialog(ClickMode.MULTI) },
                                onSaveCurrentScenario = { openSavePresetDialog(ClickMode.SCENARIO) },
                                onExportPreset = { id, includeImg -> viewModel.exportSinglePresetJson(id, includeImg) },
                                onImportPreset = { raw -> viewModel.importSinglePresetJson(raw) },
                                onUpdatePresetBoundPackage = { id, pkg ->
                                    viewModel.updatePresetBoundPackage(id, pkg)
                                    toastState.show(if (pkg.isNullOrBlank()) "연결 앱을 해제했습니다." else "연결 앱을 저장했습니다.")
                                },
                                onNotify = { toastState.show(it) },
                            )
                            2 -> TouchTestScreen(
                                contentPadding = padding,
                                largeTitle = { LargeTitle() },
                            )
                            else -> GuideScreen(
                                isAccessibilityEnabled = runtime.isAccessibilityEnabled,
                                listState = guideListState,
                                contentPadding = padding,
                                largeTitle = { LargeTitle() },
                                onOpenAccessibilitySettings = { viewModel.openAccessibilitySettings() },
                                onOpenAppInfoSettings = { viewModel.openAppInfoSettings() },
                            )
                        }
                    }
                }
                AppScreenRoute.Settings -> {
                    MoreSettingsScreen(
                        state = state,
                        snapshots = snapshots,
                        updateUiState = updateUiState,
                        onBack = { pageStack.pop() },
                        onUpdateTheme = { viewModel.updateTheme(it) },
                        onUpdateTargetSize = { viewModel.updateTargetSizeDp(it) },
                        onUpdateTargetOpacity = { viewModel.updateTargetOpacity(it) },
                        onUpdateAntiBotGuide = { viewModel.updateShowAntiBotZoneGuide(it) },
                        onUpdateOverlayLocked = { viewModel.updateOverlayLocked(it) },
                        onUpdateKeepScreenOn = { viewModel.updateKeepScreenOn(it) },
                        onUpdateMaxRunMinutes = { viewModel.updateMaxRunMinutes(it) },
                        onUpdateBatteryStop = { viewModel.updateBatteryStopPercent(it) },
                        onUpdateVolumeKey = { viewModel.updateVolumeKeyControlEnabled(it) },
                        onUpdateAutoSwitchApp = { viewModel.updateAutoSwitchPresetByApp(it) },
                        onCreateSnapshot = {
                            viewModel.createManualSnapshot("수동 스냅샷 백업")
                            toastState.show("현재 상태를 스냅샷으로 저장했습니다.")
                        },
                        onRestoreSnapshot = { id ->
                            viewModel.restoreSnapshot(id)
                                .onSuccess { toastState.show("선택한 스냅샷으로 복원했습니다.") }
                                .onFailure { toastState.show(it.message ?: "복원에 실패했습니다.") }
                        },
                        onExportAllJson = { viewModel.exportBackupJson() },
                        onImportAllJson = { viewModel.importBackupJson(it) },
                        onResetAllData = {
                            viewModel.resetAllData()
                            toastState.show("모든 데이터를 초기화했습니다.")
                        },
                        onCheckUpdate = {
                            viewModel.checkForUpdate(manual = true, onFeedback = { toastState.show(it) })
                        },
                        onFeedback = { toastState.show(it) },
                    )
                }
            }
        }

        IrisToastBanner(
            state = toastState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = if (!pageStack.canPop) 84.dp else 20.dp),
        )
    }

    IrisInputDialog(
        visible = showSavePresetDialog,
        onDismissRequest = { showSavePresetDialog = false },
        title = "${lastSavePresetMode.shortLabel} 프리셋 저장",
        message = "현재 ${lastSavePresetMode.label} 설정을 프리셋으로 저장합니다.",
        value = savePresetName,
        onValueChange = { savePresetName = it },
        placeholder = "예: 출석 체크 자동 클릭",
        confirmText = "저장",
        dismissText = "취소",
        allowEmpty = true,
        onConfirm = { name ->
            val saved = viewModel.savePreset(name, lastSavePresetMode)
            showSavePresetDialog = false
            toastState.show("'${saved.name}' 프리셋을 저장했습니다.")
        },
    )

    IrisDialog(
        visible = showAccessibilityDialog,
        onDismissRequest = { showAccessibilityDialog = false },
        title = "접근성 권한 필요",
        message = "자동 클릭 오버레이를 표시하고 터치 제스처를 실행하려면 접근성 서비스 활성화가 필요합니다.\n\n설정 > 접근성 > 설치된 앱 > 오토 클리커 항목을 켜주세요.",
        confirmText = "설정 열기",
        dismissText = "취소",
        onConfirm = {
            showAccessibilityDialog = false
            viewModel.openAccessibilitySettings()
        },
    )

    AppUpdateDialog(
        uiState = updateUiState,
        onDismiss = { viewModel.dismissUpdateDialog() },
        onDownload = { viewModel.startUpdateDownloadAndInstall() },
        onRetryInstall = { viewModel.retryApkInstall() },
        onOpenInstallPermission = { viewModel.openInstallUnknownSourcesSettings() },
    )
}
