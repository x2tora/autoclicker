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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xitora.autoclicker.MainActivity
import com.xitora.autoclicker.R
import com.xitora.autoclicker.domain.ReportCalculator
import com.xitora.autoclicker.model.ClickMode
import com.xitora.autoclicker.ui.components.AppUpdateDialog
import com.xitora.autoclicker.ui.components.IrisToastBanner
import com.xitora.autoclicker.ui.components.QuickRegisterBottomSheet
import com.xitora.autoclicker.ui.components.rememberIrisToastState
import com.xitora.autoclicker.ui.icons.SolarIcons
import com.xitora.autoclicker.ui.theme.iris.IrisDesign
import com.xitora.autoclicker.ui.theme.iris.titleRes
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
    data object Onboarding : AppScreenRoute
}

@Composable
fun MainScaffoldScreen(
    viewModel: AutoClickerViewModel,
    shortcutAction: String? = null,
    shortcutPresetId: String? = null,
    onShortcutHandled: () -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isLoaded by viewModel.isLoaded.collectAsStateWithLifecycle()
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
    var onboardingGateChecked by rememberSaveable { mutableStateOf(false) }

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
            toastState.show(context.getString(R.string.toast_overlay_started, context.getString(mode.titleRes())))
        }
    }

    LaunchedEffect(isLoaded) {
        if (isLoaded && !onboardingGateChecked) {
            onboardingGateChecked = true
            if (!state.settings.onboardingCompleted && state.presets.isEmpty() && shortcutAction == null) {
                pageStack.push(AppScreenRoute.Onboarding)
            }
        }
    }

    LaunchedEffect(shortcutAction, shortcutPresetId, isLoaded) {
        when (shortcutAction) {
            MainActivity.ACTION_SINGLE_OVERLAY -> {
                launchOverlaySafely(ClickMode.SINGLE)
                onShortcutHandled()
            }
            MainActivity.ACTION_MULTI_OVERLAY -> {
                launchOverlaySafely(ClickMode.MULTI)
                onShortcutHandled()
            }
            MainActivity.ACTION_OPEN_PRESETS -> {
                while (pageStack.canPop) pageStack.pop()
                activeTab = 1
                onShortcutHandled()
            }
            MainActivity.ACTION_LAUNCH_PRESET -> {
                if (!isLoaded) return@LaunchedEffect
                val targetPreset = shortcutPresetId?.let { id ->
                    state.presets.firstOrNull { it.id == id && !it.isArchived }
                }
                if (targetPreset != null) {
                    launchOverlaySafely(targetPreset.mode, targetPreset.id)
                } else {
                    launchOverlaySafely(ClickMode.SINGLE)
                }
                onShortcutHandled()
            }
        }
    }

    fun exportExecutionCsv() {
        if (executionRuns.isEmpty()) {
            toastState.show(context.getString(R.string.toast_no_history_export))
            return
        }
        coroutineScope.launch {
            val file = withContext(Dispatchers.IO) {
                val csv = viewModel.buildExecutionHistoryCsv()
                val fname = "autoclicker_history_${ReportCalculator.formatDateKey(System.currentTimeMillis())}.csv"
                ShareCardGenerator.writeCsvFile(context, csv, fname)
            }
            ShareCardGenerator.shareFile(context, file, "text/csv", context.getString(R.string.share_csv_title))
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
                    toastState.show(context.getString(R.string.toast_press_back_again))
                }
            }
        }
    }

    val navHome = stringResource(R.string.nav_home)
    val navPresets = stringResource(R.string.nav_presets)
    val navHistory = stringResource(R.string.nav_history)
    val navTools = stringResource(R.string.nav_tools)
    val navItems = remember(navHome, navPresets, navHistory, navTools) {
        listOf(
            NavItem(navHome, SolarIcons.Home, SolarIcons.HomeFilled),
            NavItem(navPresets, SolarIcons.PresetsOutline, SolarIcons.Presets),
            NavItem(navHistory, SolarIcons.History, SolarIcons.HistoryFilled),
            NavItem(navTools, SolarIcons.ToolsOutline, SolarIcons.Tools),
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
                        isMultiSelectActive -> stringResource(R.string.main_selected_count, selectedIds.size)
                        activeTab == 0 -> navHome
                        activeTab == 1 -> navPresets
                        activeTab == 2 -> navHistory
                        else -> navTools
                    }
                    val subtitle = when {
                        isMultiSelectActive -> null
                        activeTab == 0 -> if (runtime.isAccessibilityEnabled) {
                            stringResource(R.string.main_subtitle_accessibility_on)
                        } else {
                            stringResource(R.string.main_subtitle_accessibility_off)
                        }
                        activeTab == 1 -> stringResource(R.string.main_subtitle_presets, singleCount, multiCount, scenarioCount)
                        activeTab == 2 -> stringResource(R.string.main_subtitle_history, executionRuns.size)
                        else -> stringResource(R.string.main_subtitle_tools)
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
                                    contentDescription = stringResource(R.string.action_deselect),
                                    style = IconButtonStyle.Glass,
                                )
                            }
                        } else null,
                        actions = {
                            if (isMultiSelectActive) {
                                IrisTextButton(
                                    text = if (allSelected) {
                                        stringResource(R.string.action_release_all)
                                    } else {
                                        stringResource(R.string.action_select_all)
                                    },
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
                                        contentDescription = stringResource(R.string.action_search),
                                    )
                                } else if (activeTab == 1) {
                                    IrisIconButton(
                                        icon = SolarIcons.Search,
                                        onClick = {
                                            presetsSearchExpanded = !presetsSearchExpanded
                                            if (!presetsSearchExpanded) presetsSearchQuery = ""
                                        },
                                        tint = if (presetsSearchExpanded) colors.accent else colors.content,
                                        contentDescription = stringResource(R.string.action_search),
                                    )
                                }
                                IrisIconButton(
                                    icon = SolarIcons.Settings,
                                    onClick = { navigateTo(AppScreenRoute.Settings) },
                                    contentDescription = stringResource(R.string.action_settings),
                                )
                            }
                        },
                        bottomBar = {
                            if (isMultiSelectActive) {
                                IrisFloatingToolbar(
                                    actions = listOf(
                                        ToolbarAction(
                                            label = stringResource(R.string.action_pin),
                                            icon = SolarIcons.Pin,
                                            onClick = {
                                                val count = selectedIds.size
                                                viewModel.batchPinPresets(selectedIds, true)
                                                toastState.show(context.getString(R.string.toast_pinned_count, count))
                                                selectedIds = emptySet()
                                            },
                                        ),
                                        ToolbarAction(
                                            label = stringResource(R.string.action_archive),
                                            icon = SolarIcons.Archive,
                                            onClick = {
                                                val count = selectedIds.size
                                                viewModel.batchArchivePresets(selectedIds, true)
                                                toastState.show(context.getString(R.string.toast_archived_count, count))
                                                selectedIds = emptySet()
                                            },
                                        ),
                                        ToolbarAction(
                                            label = stringResource(R.string.action_delete),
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
                                        contentDescription = stringResource(R.string.action_new_preset),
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
                                        toastState.show(context.getString(R.string.toast_preset_restored))
                                    },
                                    onDeletePreset = { viewModel.deletePreset(it) },
                                    onExportPresetJson = { id, includeImg -> viewModel.exportSinglePresetJson(id, includeImg) },
                                    onFeedback = { toastState.show(it) },
                                    detailPane = { presetId, embeddedPadding, onDeleted ->
                                        MacroDetailScreen(
                                            target = DetailTarget.Preset(presetId),
                                            state = state,
                                            existingTemplatePaths = existingTemplatePaths,
                                            runtime = runtime,
                                            executionRuns = executionRuns,
                                            onBack = {},
                                            onLaunchOverlay = { mode, id -> launchOverlaySafely(mode, id) },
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
                                                toastState.show(context.getString(R.string.toast_archive_changed))
                                            },
                                            onDeletePreset = {
                                                viewModel.deletePreset(it)
                                                onDeleted()
                                                toastState.show(context.getString(R.string.toast_preset_deleted))
                                            },
                                            onExportPresetJson = { id, includeImg -> viewModel.exportSinglePresetJson(id, includeImg) },
                                            onOpenAccessibilitySettings = { viewModel.openAccessibilitySettings() },
                                            onFeedback = { toastState.show(it) },
                                            embedded = true,
                                            embeddedContentPadding = embeddedPadding,
                                            onUpdateScenarioStep = { viewModel.updateScenarioStep(it) },
                                        )
                                    },
                                )
                                2 -> RunHistoryScreen(
                                    executionRuns = executionRuns,
                                    listState = historyListState,
                                    contentPadding = padding,
                                    largeTitle = { LargeTitle() },
                                    onExportCsv = { exportExecutionCsv() },
                                    onDeleteRun = { runId ->
                                        viewModel.deleteExecutionRun(runId)
                                        toastState.show(context.getString(R.string.toast_run_deleted))
                                    },
                                    onClearAllRuns = { viewModel.clearExecutionRuns() },
                                    onRestoreRuns = { runs ->
                                        viewModel.restoreExecutionRuns(runs)
                                        toastState.show(context.getString(R.string.history_undo_done))
                                    },
                                    onUndoableMessage = { msg, actionLabel, onAction ->
                                        toastState.show(msg, actionLabel, onAction)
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
                                        toastState.show(context.getString(R.string.toast_status_refreshed))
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
                            toastState.show(context.getString(R.string.toast_archive_changed))
                        },
                        onDeletePreset = {
                            viewModel.deletePreset(it)
                            pageStack.pop()
                            toastState.show(context.getString(R.string.toast_preset_deleted))
                        },
                        onExportPresetJson = { id, includeImg -> viewModel.exportSinglePresetJson(id, includeImg) },
                        onOpenAccessibilitySettings = { viewModel.openAccessibilitySettings() },
                        onFeedback = { toastState.show(it) },
                        onUpdateScenarioStep = { viewModel.updateScenarioStep(it) },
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
                        onUpdateAppLanguage = { tag -> viewModel.updateAppLanguage(tag) },
                        onUpdateWideDualLayout = { viewModel.updateWideDualLayoutEnabled(it) },
                        onUpdateTargetSize = { viewModel.updateTargetSizeDp(it) },
                        onUpdateTargetOpacity = { viewModel.updateTargetOpacity(it) },
                        onUpdateAntiBotGuide = { viewModel.updateShowAntiBotZoneGuide(it) },
                        onUpdateOverlayLocked = { viewModel.updateOverlayLocked(it) },
                        onUpdateKeepScreenOn = { viewModel.updateKeepScreenOn(it) },
                        onUpdateMaxRunMinutes = { viewModel.updateMaxRunMinutes(it) },
                        onUpdateBatteryStop = { viewModel.updateBatteryStopPercent(it) },
                        onUpdateVolumeKey = { viewModel.updateVolumeKeyControlEnabled(it) },
                        onUpdateAutoSwitchApp = { viewModel.updateAutoSwitchPresetByApp(it) },
                        onSetAutoBackupTreeUri = { viewModel.setAutoBackupTreeUri(it) },
                        onTriggerAutoBackupNow = { viewModel.triggerAutoBackupNow() },
                        onReadLatestAutoBackup = { viewModel.readLatestAutoBackupJson() },
                        onComputeRestoreDiff = { viewModel.computeRestoreDiff(it) },
                        onRestoreBackupJson = { raw, mode -> viewModel.restoreBackupJson(raw, mode) },
                        onCreateSnapshot = {
                            viewModel.createManualSnapshot("수동 백업")
                            toastState.show(context.getString(R.string.toast_backup_created))
                        },
                        onRestoreSnapshot = { id ->
                            viewModel.restoreSnapshot(id)
                                .onSuccess { toastState.show(context.getString(R.string.toast_backup_restored)) }
                                .onFailure { toastState.show(it.message ?: context.getString(R.string.toast_restore_failed)) }
                        },
                        onExportAllJson = { viewModel.exportBackupJson() },
                        onResetAllData = {
                            viewModel.resetAllData()
                            toastState.show(context.getString(R.string.toast_all_data_reset))
                        },
                        onCheckUpdate = {
                            viewModel.checkForUpdate(manual = true, onFeedback = { toastState.show(it) })
                        },
                        onFeedback = { toastState.show(it) },
                        onOpenOnboarding = { navigateTo(AppScreenRoute.Onboarding) },
                    )
                }
                AppScreenRoute.TouchTest -> {
                    TouchTestScreen(
                        onBack = { pageStack.pop() },
                        onTestOverlay = { launchOverlaySafely(ClickMode.SINGLE) },
                    )
                }
                AppScreenRoute.Guide -> {
                    GuideScreen(
                        isAccessibilityEnabled = runtime.isAccessibilityEnabled,
                        onBack = { pageStack.pop() },
                        onOpenAccessibilitySettings = { viewModel.openAccessibilitySettings() },
                        onOpenAppInfoSettings = { viewModel.openAppInfoSettings() },
                        onOpenOnboarding = { navigateTo(AppScreenRoute.Onboarding) },
                    )
                }
                AppScreenRoute.Onboarding -> {
                    OnboardingScreen(
                        isAccessibilityEnabled = runtime.isAccessibilityEnabled,
                        onOpenAccessibilitySettings = { viewModel.openAccessibilitySettings() },
                        onCreateQuickPreset = { mode, name ->
                            if (mode == ClickMode.SCENARIO && state.scenarioSteps.isEmpty()) {
                                viewModel.addScenarioStep()
                            }
                            val created = viewModel.savePreset(name, mode)
                            viewModel.applyPreset(created)
                            toastState.show(context.getString(R.string.onboarding_created_toast, created.name))
                        },
                        onComplete = {
                            viewModel.updateOnboardingCompleted(true)
                            pageStack.pop()
                        },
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
                toastState.show(context.getString(R.string.toast_preset_saved, created.name))
            }
        },
        onImportJson = { raw -> viewModel.importSinglePresetJson(raw) },
        onFeedback = { toastState.show(it) },
    )

    IrisDialog(
        visible = showAccessibilityDialog,
        onDismissRequest = { showAccessibilityDialog = false },
        title = stringResource(R.string.dialog_accessibility_title),
        message = stringResource(R.string.dialog_accessibility_message),
        confirmText = stringResource(R.string.action_open_settings),
        dismissText = stringResource(R.string.action_cancel),
        onConfirm = {
            showAccessibilityDialog = false
            viewModel.openAccessibilitySettings()
        },
    )

    IrisDialog(
        visible = showBatchDeleteConfirm,
        onDismissRequest = { showBatchDeleteConfirm = false },
        title = stringResource(R.string.dialog_batch_delete_title),
        message = stringResource(R.string.dialog_batch_delete_message, selectedIds.size),
        confirmText = stringResource(R.string.action_delete),
        dismissText = stringResource(R.string.action_cancel),
        destructive = true,
        onConfirm = {
            val count = selectedIds.size
            viewModel.batchDeletePresets(selectedIds)
            selectedIds = emptySet()
            showBatchDeleteConfirm = false
            toastState.show(context.getString(R.string.toast_deleted_count, count))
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
