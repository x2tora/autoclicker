package com.xitora.autoclicker.ui.screens

import android.app.Activity
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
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
import com.xitora.autoclicker.domain.ReportCalculator
import com.xitora.autoclicker.model.ClickMode
import com.xitora.autoclicker.ui.components.AppUpdateDialog
import com.xitora.autoclicker.ui.components.IrisToastBanner
import com.xitora.autoclicker.ui.components.QuickRegisterBottomSheet
import com.xitora.autoclicker.ui.components.rememberIrisToastState
import com.xitora.autoclicker.ui.icons.SolarIcons
import com.xitora.autoclicker.ui.theme.iris.IrisDesign
import com.xitora.autoclicker.ui.theme.iris.uiTitle
import com.xitora.autoclicker.util.ShareCardGenerator
import com.xitora.autoclicker.viewmodel.AutoClickerViewModel
import dev.irisui.buttons.IconButtonStyle
import dev.irisui.buttons.IrisIconButton
import dev.irisui.buttons.IrisTextButton
import dev.irisui.core.IrisTheme
import dev.irisui.navigation.IrisBottomNavPill
import dev.irisui.navigation.IrisLargeTitleScaffold
import dev.irisui.navigation.IrisPageHost
import dev.irisui.navigation.NavCenterAction
import dev.irisui.navigation.NavItem
import dev.irisui.navigation.rememberPageStack
import dev.irisui.navigation.titleScrollOffset
import dev.irisui.popups.IrisDialog
import dev.irisui.popups.IrisFloatingToolbar
import dev.irisui.popups.ToolbarAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    val existingTemplatePaths by viewModel.existingTemplatePaths.collectAsStateWithLifecycle()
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
    var activeTab by rememberSaveable { mutableIntStateOf(0) } // 0 = 홈, 1 = 프리셋, 2 = 기록, 3 = 도구

    var homeSearchExpanded by remember { mutableStateOf(false) }
    var homeSearchQuery by remember { mutableStateOf("") }
    var presetsSearchExpanded by remember { mutableStateOf(false) }
    var presetsSearchQuery by remember { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }

    var showQuickRegisterSheet by remember { mutableStateOf(false) }
    var quickRegisterInitialMode by remember { mutableStateOf(ClickMode.SINGLE) }
    var showAccessibilityDialog by remember { mutableStateOf(false) }
    var showBatchDeleteConfirm by remember { mutableStateOf(false) }
    var lastBackPressMs by remember { mutableLongStateOf(0L) }

    val isMultiSelectActive = !pageStack.canPop && activeTab == 0 && selectedIds.isNotEmpty()

    fun navigateTo(route: AppScreenRoute) {
        selectedIds = emptySet()
        pageStack.push(route)
    }

    fun openQuickRegister(mode: ClickMode = ClickMode.SINGLE) {
        quickRegisterInitialMode = mode
        showQuickRegisterSheet = true
    }

    fun launchOverlaySafely(mode: ClickMode, presetId: String? = null) {
        val ok = viewModel.startOverlay(mode, presetId)
        if (!ok) {
            showAccessibilityDialog = true
        } else {
            toastState.show("${mode.uiTitle()} 오버레이를 실행했습니다.")
        }
    }

    fun exportExecutionCsv() {
        if (executionRuns.isEmpty()) {
            toastState.show("내보낼 실행 기록이 없습니다.")
            return
        }
        coroutineScope.launch {
            val file = withContext(Dispatchers.IO) {
                val csv = viewModel.buildExecutionHistoryCsv()
                val fname = "autoclicker_history_${ReportCalculator.formatDateKey(System.currentTimeMillis())}.csv"
                ShareCardGenerator.writeCsvFile(context, csv, fname)
            }
            ShareCardGenerator.shareFile(context, file, "text/csv", "CSV 내보내기")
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
            NavItem("홈", SolarIcons.Home, SolarIcons.HomeFilled),
            NavItem("프리셋", SolarIcons.PresetsOutline, SolarIcons.Presets),
            NavItem("기록", SolarIcons.History, SolarIcons.HistoryFilled),
            NavItem("도구", SolarIcons.ToolsOutline, SolarIcons.Tools),
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        IrisPageHost(pageStack) { route ->
            when (route) {
                AppScreenRoute.Main -> {
                    val homeListState = rememberLazyListState()
                    val presetsListState = rememberLazyListState()
                    val historyListState = rememberLazyListState()
                    val toolsListState = rememberLazyListState()

                    val activePresets = remember(state.presets) { state.presets.filterNot { it.isArchived } }
                    val activeIds = remember(activePresets) { activePresets.map { it.id }.toSet() }
                    val allSelected = selectedIds.size >= activeIds.size && activeIds.isNotEmpty()
                    val singleCount = remember(activePresets) { activePresets.count { it.mode == ClickMode.SINGLE } }
                    val multiCount = remember(activePresets) { activePresets.count { it.mode == ClickMode.MULTI } }
                    val scenarioCount = remember(activePresets) { activePresets.count { it.mode == ClickMode.SCENARIO } }

                    val title = when {
                        isMultiSelectActive -> "${selectedIds.size}개 선택"
                        activeTab == 0 -> "홈"
                        activeTab == 1 -> "프리셋"
                        activeTab == 2 -> "기록"
                        else -> "도구"
                    }
                    val subtitle = when {
                        isMultiSelectActive -> null
                        activeTab == 0 -> if (runtime.isAccessibilityEnabled) "접근성 켜짐" else "접근성 권한 필요"
                        activeTab == 1 -> "단일 $singleCount · 다중 $multiCount · 시나리오 $scenarioCount"
                        activeTab == 2 -> "최근 실행 ${executionRuns.size}건"
                        else -> "테스트 · 권한 · 빠른 도구"
                    }
                    val scrollOffset = when (activeTab) {
                        0 -> homeListState.titleScrollOffset()
                        1 -> presetsListState.titleScrollOffset()
                        2 -> historyListState.titleScrollOffset()
                        else -> toolsListState.titleScrollOffset()
                    }

                    IrisLargeTitleScaffold(
                        title = title,
                        subtitle = subtitle,
                        scrollOffset = scrollOffset,
                        dockedBottomBar = !isMultiSelectActive,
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
                            } else {
                                if (activeTab == 0) {
                                    IrisIconButton(
                                        icon = SolarIcons.Search,
                                        onClick = {
                                            homeSearchExpanded = !homeSearchExpanded
                                            if (!homeSearchExpanded) homeSearchQuery = ""
                                        },
                                        tint = if (homeSearchExpanded) colors.accent else colors.content,
                                        contentDescription = "검색",
                                    )
                                } else if (activeTab == 1) {
                                    IrisIconButton(
                                        icon = SolarIcons.Search,
                                        onClick = {
                                            presetsSearchExpanded = !presetsSearchExpanded
                                            if (!presetsSearchExpanded) presetsSearchQuery = ""
                                        },
                                        tint = if (presetsSearchExpanded) colors.accent else colors.content,
                                        contentDescription = "검색",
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
                                    centerAction = NavCenterAction(
                                        onClick = { openQuickRegister(ClickMode.SINGLE) },
                                        contentDescription = "새 프리셋",
                                    ),
                                    onSelectedChange = { nextTab ->
                                        selectedIds = emptySet()
                                        activeTab = nextTab
                                    },
                                    onReselected = { tab ->
                                        coroutineScope.launch {
                                            when (tab) {
                                                0 -> homeListState.animateScrollToItem(0)
                                                1 -> presetsListState.animateScrollToItem(0)
                                                2 -> historyListState.animateScrollToItem(0)
                                                else -> toolsListState.animateScrollToItem(0)
                                            }
                                        }
                                    },
                                )
                            }
                        },
                        floatingActionButton = null,
                    ) { padding ->
                        val motion = IrisDesign.motion
                        AnimatedContent(
                            targetState = activeTab,
                            transitionSpec = { motion.stateTransition() },
                            label = "mainTabContent",
                        ) { tab ->
                            when (tab) {
                                0 -> HomeScreen(
                                    state = state,
                                    existingTemplatePaths = existingTemplatePaths,
                                    runtime = runtime,
                                    liveRuntimeFlow = viewModel.runtime,
                                    executionRuns = executionRuns,
                                    listState = homeListState,
                                    contentPadding = padding,
                                    largeTitle = { LargeTitle() },
                                    searchExpanded = homeSearchExpanded,
                                    searchQuery = homeSearchQuery,
                                    onSearchQueryChange = { homeSearchQuery = it },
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
                                    onOpenQuickRegister = { openQuickRegister(ClickMode.SINGLE) },
                                    onTogglePin = { viewModel.togglePresetPinned(it) },
                                    onToggleArchive = { viewModel.togglePresetArchived(it) },
                                    onDeletePreset = { viewModel.deletePreset(it) },
                                    onExportPresetJson = { id, includeImg -> viewModel.exportSinglePresetJson(id, includeImg) },
                                    onFeedback = { toastState.show(it) },
                                )
                                1 -> PresetsScreen(
                                    state = state,
                                    existingTemplatePaths = existingTemplatePaths,
                                    runtime = runtime,
                                    listState = presetsListState,
                                    contentPadding = padding,
                                    largeTitle = { LargeTitle() },
                                    searchExpanded = presetsSearchExpanded,
                                    searchQuery = presetsSearchQuery,
                                    onSearchQueryChange = { presetsSearchQuery = it },
                                    onOpenDetailPreset = { presetId ->
                                        navigateTo(AppScreenRoute.Detail(DetailTarget.Preset(presetId)))
                                    },
                                    onLaunchOverlay = { mode, presetId -> launchOverlaySafely(mode, presetId) },
                                    onCreatePresetForMode = { mode -> openQuickRegister(mode) },
                                    onTogglePin = { viewModel.togglePresetPinned(it) },
                                    onToggleArchive = { viewModel.togglePresetArchived(it) },
                                    onRestoreArchived = { presetId ->
                                        viewModel.togglePresetArchived(presetId)
                                        toastState.show("프리셋을 목록으로 복원했습니다.")
                                    },
                                    onDeletePreset = { viewModel.deletePreset(it) },
                                    onExportPresetJson = { id, includeImg -> viewModel.exportSinglePresetJson(id, includeImg) },
                                    onFeedback = { toastState.show(it) },
                                )
                                2 -> RunHistoryScreen(
                                    executionRuns = executionRuns,
                                    listState = historyListState,
                                    contentPadding = padding,
                                    largeTitle = { LargeTitle() },
                                    onExportCsv = { exportExecutionCsv() },
                                    onDeleteRun = { runId ->
                                        viewModel.deleteExecutionRun(runId)
                                        toastState.show("실행 기록을 삭제했습니다.")
                                    },
                                )
                                else -> ToolsScreen(
                                    runtime = runtime,
                                    listState = toolsListState,
                                    contentPadding = padding,
                                    largeTitle = { LargeTitle() },
                                    onOpenTouchTest = { navigateTo(AppScreenRoute.TouchTest) },
                                    onOpenGuide = { navigateTo(AppScreenRoute.Guide) },
                                    onOpenAccessibilitySettings = { viewModel.openAccessibilitySettings() },
                                    onOpenSettings = { navigateTo(AppScreenRoute.Settings) },
                                    onImportJson = { raw -> viewModel.importSinglePresetJson(raw) },
                                    onRefresh = {
                                        viewModel.refreshAll()
                                        toastState.show("상태를 새로고침했습니다.")
                                    },
                                    onFeedback = { toastState.show(it) },
                                )
                            }
                        }
                    }
                }
                is AppScreenRoute.Detail -> {
                    MacroDetailScreen(
                        target = route.target,
                        state = state,
                        existingTemplatePaths = existingTemplatePaths,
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
                        onUpdateAmoledBlack = { viewModel.updateAmoledBlackEnabled(it) },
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
                            viewModel.createManualSnapshot("수동 백업")
                            toastState.show("현재 상태를 백업했습니다.")
                        },
                        onRestoreSnapshot = { id ->
                            viewModel.restoreSnapshot(id)
                                .onSuccess { toastState.show("선택한 백업으로 복원했습니다.") }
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
                .padding(bottom = if (!pageStack.canPop) 112.dp else 20.dp),
        )
    }

    QuickRegisterBottomSheet(
        visible = showQuickRegisterSheet,
        initialMode = quickRegisterInitialMode,
        onDismiss = { showQuickRegisterSheet = false },
        onCreatePreset = { name, mode, timing, tags, launchNow ->
            val created = viewModel.savePreset(name, mode, timing, tags)
            if (launchNow) {
                viewModel.applyPreset(created)
                launchOverlaySafely(created.mode, created.id)
            } else {
                toastState.show("'${created.name}' 프리셋을 저장했습니다.")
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
        message = "선택한 ${selectedIds.size}개 프리셋을 삭제합니다. 삭제 전 자동 백업이 저장됩니다.",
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
