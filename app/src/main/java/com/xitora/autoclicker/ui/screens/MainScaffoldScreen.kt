package com.xitora.autoclicker.ui.screens

import android.app.Activity
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xitora.autoclicker.domain.MonthKey
import com.xitora.autoclicker.domain.ReportCalculator
import com.xitora.autoclicker.model.ClickMode
import com.xitora.autoclicker.ui.components.AppUpdateDialog
import com.xitora.autoclicker.ui.components.IrisToastBanner
import com.xitora.autoclicker.ui.components.QuickRegisterBottomSheet
import com.xitora.autoclicker.ui.components.rememberIrisToastState
import com.xitora.autoclicker.ui.icons.SolarIcons
import com.xitora.autoclicker.ui.theme.iris.IrisDesign
import com.xitora.autoclicker.util.ShareCardGenerator
import com.xitora.autoclicker.viewmodel.AutoClickerViewModel
import dev.irisui.buttons.IconButtonStyle
import dev.irisui.buttons.IrisIconButton
import dev.irisui.buttons.IrisRoundPlusButton
import dev.irisui.buttons.IrisTextButton
import dev.irisui.core.IrisTheme
import kotlinx.coroutines.launch
import dev.irisui.navigation.IrisBottomNavPill
import dev.irisui.navigation.IrisLargeTitleScaffold
import dev.irisui.navigation.IrisPageHost
import dev.irisui.navigation.NavItem
import dev.irisui.navigation.rememberPageStack
import dev.irisui.navigation.titleScrollOffset
import dev.irisui.popups.IrisDialog
import dev.irisui.popups.IrisFloatingToolbar
import dev.irisui.popups.IrisMenuDivider
import dev.irisui.popups.IrisMenuItem
import dev.irisui.popups.IrisPopupMenuBox
import dev.irisui.popups.ToolbarAction
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

sealed interface DetailTarget {
    data class Preset(val presetId: String) : DetailTarget
    data class Workspace(val mode: ClickMode) : DetailTarget
}

sealed interface AppScreenRoute {
    data object Main : AppScreenRoute
    data class Detail(val target: DetailTarget) : AppScreenRoute
    data object Settings : AppScreenRoute
    data object TouchTest : AppScreenRoute
    data object Guide : AppScreenRoute
}

@Composable
fun MainScaffoldScreen(
    viewModel: AutoClickerViewModel,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val runtime by remember(viewModel) {
        viewModel.runtime.map {
            it.copy(
                elapsedMs = 0L,
                clickCount = 0L,
                lastDetectScore = null,
                controlPanelX = 0,
                controlPanelY = 0,
            )
        }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(
        initialValue = viewModel.runtime.value.copy(
            elapsedMs = 0L,
            clickCount = 0L,
            lastDetectScore = null,
            controlPanelX = 0,
            controlPanelY = 0,
        ),
    )
    val executionRuns by viewModel.executionRuns.collectAsStateWithLifecycle()
    val snapshots by viewModel.snapshots.collectAsStateWithLifecycle()
    val updateUiState by viewModel.updateUiState.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val colors = IrisTheme.colors
    val toastState = rememberIrisToastState()
    val coroutineScope = rememberCoroutineScope()

    val pageStack = rememberPageStack<AppScreenRoute>(AppScreenRoute.Main)
    var activeTab by rememberSaveable { mutableIntStateOf(0) } // 0 = 매크로, 1 = 기록·리포트
    var historyModeTab by rememberSaveable { mutableIntStateOf(0) } // 0 = 기록, 1 = 월별 리포트
    var selectedMonth by remember { mutableStateOf(MonthKey.current()) }

    var searchExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var toolsMenuOpen by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }

    var showQuickRegisterSheet by remember { mutableStateOf(false) }
    var showAccessibilityDialog by remember { mutableStateOf(false) }
    var showBatchDeleteConfirm by remember { mutableStateOf(false) }
    var lastBackPressMs by remember { mutableLongStateOf(0L) }

    val isMultiSelectActive = !pageStack.canPop && activeTab == 0 && selectedIds.isNotEmpty()

    fun navigateTo(route: AppScreenRoute) {
        selectedIds = emptySet()
        pageStack.push(route)
    }

    fun launchOverlaySafely(mode: ClickMode, presetId: String? = null) {
        val ok = viewModel.startOverlay(mode, presetId)
        if (!ok) {
            showAccessibilityDialog = true
        } else {
            toastState.show("${mode.label} 오버레이를 실행했습니다.")
        }
    }

    // Only intercept back at root so IrisPageHost's PredictiveBackHandler drives pushed pages.
    BackHandler(enabled = !pageStack.canPop) {
        when {
            isMultiSelectActive -> selectedIds = emptySet()
            activeTab != 0 -> {
                activeTab = 0
                lastBackPressMs = 0L
            }
            else -> {
                val now = SystemClock.elapsedRealtime()
                if (now - lastBackPressMs <= 2_000L) {
                    (context as? Activity)?.finish()
                } else {
                    lastBackPressMs = now
                    toastState.show("한 번 더 누르면 종료됩니다.")
                }
            }
        }
    }

    val navItems = remember {
        listOf(
            NavItem("매크로", SolarIcons.Home, SolarIcons.HomeFilled),
            NavItem("기록·리포트", SolarIcons.History, SolarIcons.HistoryFilled),
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        IrisPageHost(pageStack) { route ->
            when (route) {
                AppScreenRoute.Main -> {
                    val homeListState = rememberLazyListState()
                    val historyListState = rememberLazyListState()

                    val activeIds = state.presets.filterNot { it.isArchived }.map { it.id }.toSet()
                    val allSelected = selectedIds.size >= activeIds.size && activeIds.isNotEmpty()

                    val title = when {
                        isMultiSelectActive -> "${selectedIds.size}개 선택"
                        activeTab == 0 -> "매크로"
                        else -> "기록 · 리포트"
                    }
                    val subtitle = when {
                        isMultiSelectActive -> null
                        activeTab == 0 -> if (runtime.isAccessibilityEnabled) "접근성 준비됨" else "접근성 권한 필요"
                        historyModeTab == 0 -> "실행 기록 ${executionRuns.size}건 · 보관 ${state.presets.count { it.isArchived }}개"
                        else -> selectedMonth.label()
                    }
                    val scrollOffset = if (activeTab == 0) {
                        homeListState.titleScrollOffset()
                    } else {
                        historyListState.titleScrollOffset()
                    }

                    IrisLargeTitleScaffold(
                        title = title,
                        subtitle = subtitle,
                        scrollOffset = scrollOffset,
                        navigationIcon = if (isMultiSelectActive) {
                            {
                                IrisIconButton(
                                    icon = SolarIcons.Close,
                                    onClick = { selectedIds = emptySet() },
                                    contentDescription = "선택 취소",
                                    style = IconButtonStyle.Glass,
                                )
                            }
                        } else null,
                        actions = {
                            if (isMultiSelectActive) {
                                IrisTextButton(
                                    text = if (allSelected) "해제" else "전체",
                                    onClick = {
                                        selectedIds = if (allSelected) emptySet() else activeIds
                                    },
                                    color = colors.accentText,
                                )
                            } else if (activeTab == 0) {
                                IrisIconButton(
                                    icon = SolarIcons.Search,
                                    onClick = {
                                        searchExpanded = !searchExpanded
                                        if (!searchExpanded) searchQuery = ""
                                    },
                                    tint = if (searchExpanded) colors.accent else colors.content,
                                    contentDescription = "검색",
                                )
                                IrisPopupMenuBox(
                                    expanded = toolsMenuOpen,
                                    onDismissRequest = { toolsMenuOpen = false },
                                    menu = {
                                        IrisMenuItem(
                                            text = "터치 테스트",
                                            icon = SolarIcons.Touch,
                                            onClick = { navigateTo(AppScreenRoute.TouchTest) },
                                        )
                                        IrisMenuItem(
                                            text = "권한 가이드",
                                            icon = SolarIcons.Guide,
                                            onClick = { navigateTo(AppScreenRoute.Guide) },
                                        )
                                        IrisMenuDivider()
                                        IrisMenuItem(
                                            text = "상태 새로고침",
                                            icon = SolarIcons.Refresh,
                                            onClick = {
                                                viewModel.refreshAll()
                                                toastState.show("상태를 동기화했습니다.")
                                            },
                                        )
                                    },
                                ) {
                                    IrisIconButton(
                                        icon = SolarIcons.Tools,
                                        onClick = { toolsMenuOpen = true },
                                        contentDescription = "빠른 도구",
                                    )
                                }
                                IrisIconButton(
                                    icon = SolarIcons.Settings,
                                    onClick = { navigateTo(AppScreenRoute.Settings) },
                                    contentDescription = "설정",
                                )
                            } else {
                                if (historyModeTab == 0) {
                                    IrisIconButton(
                                        icon = SolarIcons.Export,
                                        onClick = {
                                            if (executionRuns.isEmpty()) {
                                                toastState.show("내보낼 실행 기록이 없습니다.")
                                                return@IrisIconButton
                                            }
                                            val csv = viewModel.buildExecutionHistoryCsv()
                                            val fname = "autoclicker_history_${ReportCalculator.formatDateKey(System.currentTimeMillis())}.csv"
                                            val file = ShareCardGenerator.writeCsvFile(context, csv, fname)
                                            ShareCardGenerator.shareFile(context, file, "text/csv", "CSV 내보내기")
                                        },
                                        contentDescription = "CSV 내보내기",
                                    )
                                }
                                IrisIconButton(
                                    icon = SolarIcons.Settings,
                                    onClick = { navigateTo(AppScreenRoute.Settings) },
                                    contentDescription = "설정",
                                )
                            }
                        },
                        bottomBar = {
                            if (isMultiSelectActive) {
                                IrisFloatingToolbar(
                                    actions = listOf(
                                        ToolbarAction(
                                            label = "고정",
                                            icon = SolarIcons.Pin,
                                            onClick = {
                                                viewModel.batchPinPresets(selectedIds, true)
                                                toastState.show("${selectedIds.size}개 항목을 고정했습니다.")
                                                selectedIds = emptySet()
                                            },
                                        ),
                                        ToolbarAction(
                                            label = "보관",
                                            icon = SolarIcons.Archive,
                                            onClick = {
                                                viewModel.batchArchivePresets(selectedIds, true)
                                                toastState.show("${selectedIds.size}개 항목을 보관함으로 이동했습니다.")
                                                selectedIds = emptySet()
                                            },
                                        ),
                                        ToolbarAction(
                                            label = "삭제",
                                            icon = SolarIcons.Trash,
                                            destructive = true,
                                            onClick = { showBatchDeleteConfirm = true },
                                        ),
                                    ),
                                    visible = true,
                                )
                            } else {
                                IrisBottomNavPill(
                                    items = navItems,
                                    selectedIndex = activeTab,
                                    onSelectedChange = {
                                        selectedIds = emptySet()
                                        activeTab = it
                                    },
                                    onReselect = { tab ->
                                        coroutineScope.launch {
                                            if (tab == 0) homeListState.animateScrollToItem(0)
                                            else historyListState.animateScrollToItem(0)
                                        }
                                    },
                                )
                            }
                        },
                        floatingActionButton = if (isMultiSelectActive) {
                            null
                        } else {
                            {
                                IrisRoundPlusButton(
                                    onClick = { showQuickRegisterSheet = true },
                                    contentDescription = "빠른 등록",
                                )
                            }
                        },
                    ) { padding ->
                        val motion = IrisDesign.motion
                        AnimatedContent(
                            targetState = activeTab,
                            transitionSpec = { motion.stateTransition() },
                            label = "mainTabContent",
                        ) { tab ->
                            if (tab == 0) {
                                HomeScreen(
                                    state = state,
                                    runtime = runtime,
                                    liveRuntimeFlow = viewModel.runtime,
                                    executionRuns = executionRuns,
                                    listState = homeListState,
                                    contentPadding = padding,
                                    largeTitle = { LargeTitle() },
                                    searchExpanded = searchExpanded,
                                    searchQuery = searchQuery,
                                    onSearchQueryChange = { searchQuery = it },
                                    selectedIds = selectedIds,
                                    isMultiSelectActive = isMultiSelectActive,
                                    onToggleSelect = { id ->
                                        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
                                    },
                                    onEnterMultiSelect = { id ->
                                        selectedIds = selectedIds + id
                                    },
                                    onOpenDetailPreset = { presetId ->
                                        navigateTo(AppScreenRoute.Detail(DetailTarget.Preset(presetId)))
                                    },
                                    onOpenDetailWorkspace = { mode ->
                                        navigateTo(AppScreenRoute.Detail(DetailTarget.Workspace(mode)))
                                    },
                                    onLaunchOverlay = { mode, presetId -> launchOverlaySafely(mode, presetId) },
                                    onToggleClicking = {
                                        if (!viewModel.toggleOverlayClicking()) showAccessibilityDialog = true
                                    },
                                    onHideOverlay = { viewModel.hideOverlay() },
                                    onOpenAccessibilitySettings = { viewModel.openAccessibilitySettings() },
                                    onOpenQuickRegister = { showQuickRegisterSheet = true },
                                    onTogglePin = { viewModel.togglePresetPinned(it) },
                                    onToggleArchive = { viewModel.togglePresetArchived(it) },
                                    onDeletePreset = { viewModel.deletePreset(it) },
                                    onExportPresetJson = { id, includeImg -> viewModel.exportSinglePresetJson(id, includeImg) },
                                    onFeedback = { toastState.show(it) },
                                )
                            } else {
                                HistoryReportScreen(
                                    state = state,
                                    executionRuns = executionRuns,
                                    listState = historyListState,
                                    contentPadding = padding,
                                    largeTitle = { LargeTitle() },
                                    modeTab = historyModeTab,
                                    onModeTabChange = { historyModeTab = it },
                                    selectedMonth = selectedMonth,
                                    onSelectMonth = { selectedMonth = it },
                                    onRestoreArchived = { presetId ->
                                        viewModel.togglePresetArchived(presetId)
                                        toastState.show("프리셋을 인박스로 복원했습니다.")
                                    },
                                    onDeletePreset = { presetId ->
                                        viewModel.deletePreset(presetId)
                                        toastState.show("프리셋을 삭제했습니다.")
                                    },
                                    onDeleteRun = { runId ->
                                        viewModel.deleteExecutionRun(runId)
                                        toastState.show("실행 기록을 삭제했습니다.")
                                    },
                                )
                            }
                        }
                    }
                }
                is AppScreenRoute.Detail -> {
                    MacroDetailScreen(
                        target = route.target,
                        state = state,
                        runtime = runtime,
                        executionRuns = executionRuns,
                        onBack = { pageStack.pop() },
                        onLaunchOverlay = { mode, presetId -> launchOverlaySafely(mode, presetId) },
                        onApplyPreset = { viewModel.applyPreset(it) },
                        onUpdateSingleConfig = { viewModel.updateSingleConfig(it) },
                        onUpdateMultiConfig = { cfg -> viewModel.updateMultiConfig(cfg, true) },
                        onAddMultiTarget = { viewModel.addMultiTarget() },
                        onRemoveMultiTarget = { viewModel.removeMultiTargetById(it) },
                        onUpdateScenarioConfig = { viewModel.updateScenarioConfig(it) },
                        onAddScenarioStep = { viewModel.addScenarioStep(it) },
                        onRemoveScenarioStep = { viewModel.removeScenarioStepById(it) },
                        onToggleScenarioStepEnabled = { viewModel.toggleScenarioStepEnabled(it) },
                        onUpdatePreset = { viewModel.updatePreset(it) },
                        onTogglePin = { viewModel.togglePresetPinned(it) },
                        onToggleArchive = {
                            viewModel.togglePresetArchived(it)
                            toastState.show("보관 상태가 변경되었습니다.")
                        },
                        onDeletePreset = {
                            viewModel.deletePreset(it)
                            pageStack.pop()
                            toastState.show("프리셋을 삭제했습니다.")
                        },
                        onExportPresetJson = { id, includeImg -> viewModel.exportSinglePresetJson(id, includeImg) },
                        onOpenAccessibilitySettings = { viewModel.openAccessibilitySettings() },
                        onFeedback = { toastState.show(it) },
                    )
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
                AppScreenRoute.TouchTest -> {
                    TouchTestScreen(onBack = { pageStack.pop() })
                }
                AppScreenRoute.Guide -> {
                    GuideScreen(
                        isAccessibilityEnabled = runtime.isAccessibilityEnabled,
                        onBack = { pageStack.pop() },
                        onOpenAccessibilitySettings = { viewModel.openAccessibilitySettings() },
                        onOpenAppInfoSettings = { viewModel.openAppInfoSettings() },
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

    QuickRegisterBottomSheet(
        visible = showQuickRegisterSheet,
        onDismiss = { showQuickRegisterSheet = false },
        onCreatePreset = { name, mode, timing, tags, launchNow ->
            val created = viewModel.savePreset(name, mode, timing, tags)
            if (launchNow) {
                viewModel.applyPreset(created)
                launchOverlaySafely(created.mode, created.id)
            } else {
                toastState.show("'${created.name}' 프리셋을 등록했습니다.")
            }
        },
        onImportJson = { raw -> viewModel.importSinglePresetJson(raw) },
        onFeedback = { toastState.show(it) },
    )

    IrisDialog(
        visible = showAccessibilityDialog,
        onDismissRequest = { showAccessibilityDialog = false },
        title = "접근성 권한 필요",
        message = "자동 클릭 오버레이를 표시하고 터치 제스처를 실행하려면 접근성 서비스 활성화가 필요합니다.\n\n설정 > 접근성 > 설치된 앱 > AutoClicker 항목을 켜주세요.",
        confirmText = "설정 열기",
        dismissText = "취소",
        onConfirm = {
            showAccessibilityDialog = false
            viewModel.openAccessibilitySettings()
        },
    )

    IrisDialog(
        visible = showBatchDeleteConfirm,
        onDismissRequest = { showBatchDeleteConfirm = false },
        title = "선택 항목 삭제",
        message = "선택한 ${selectedIds.size}개 프리셋을 삭제합니다. 삭제 전 자동 스냅샷이 저장됩니다.",
        confirmText = "삭제",
        dismissText = "취소",
        destructive = true,
        onConfirm = {
            val count = selectedIds.size
            viewModel.batchDeletePresets(selectedIds)
            selectedIds = emptySet()
            showBatchDeleteConfirm = false
            toastState.show("${count}개 프리셋을 삭제했습니다.")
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
