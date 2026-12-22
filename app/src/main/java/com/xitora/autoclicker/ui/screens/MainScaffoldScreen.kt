package com.xitora.autoclicker.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xitora.autoclicker.model.ClickMode
import com.xitora.autoclicker.ui.components.AppUpdateDialog
import com.xitora.autoclicker.ui.components.QuickRegisterBottomSheet
import com.xitora.autoclicker.ui.components.tora.ConfirmActionDialog
import com.xitora.autoclicker.ui.components.tora.ToraButton
import com.xitora.autoclicker.ui.components.tora.ToraButtonStyle
import com.xitora.autoclicker.ui.components.tora.ToraDialog
import com.xitora.autoclicker.ui.components.tora.ToraIconButton
import com.xitora.autoclicker.ui.components.tora.ToraSnackbarHost
import com.xitora.autoclicker.ui.icons.ToraDuotoneIcon
import com.xitora.autoclicker.ui.icons.ToraIcons
import com.xitora.autoclicker.ui.theme.ToraMotion
import com.xitora.autoclicker.ui.theme.ToraTheme
import com.xitora.autoclicker.ui.theme.toraPressScale
import com.xitora.autoclicker.viewmodel.AutoClickerViewModel
import kotlinx.coroutines.launch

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
    viewModel: AutoClickerViewModel
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val runtime by viewModel.runtime.collectAsStateWithLifecycle()
    val executionRuns by viewModel.executionRuns.collectAsStateWithLifecycle()
    val snapshots by viewModel.snapshots.collectAsStateWithLifecycle()
    val updateUiState by viewModel.updateUiState.collectAsStateWithLifecycle()

    val colors = ToraTheme.colors
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val backStack = remember { mutableStateListOf<AppScreenRoute>(AppScreenRoute.Main) }
    val currentRoute = backStack.lastOrNull() ?: AppScreenRoute.Main

    // 0 = Home Inbox, 1 = History & Reports
    var activeTab by remember { mutableIntStateOf(0) }
    var homeScrollTopTrigger by remember { mutableIntStateOf(0) }
    var historyScrollTopTrigger by remember { mutableIntStateOf(0) }

    var showQuickRegisterSheet by remember { mutableStateOf(false) }
    var showAccessibilityDialog by remember { mutableStateOf(false) }
    var showBatchDeleteConfirm by remember { mutableStateOf(false) }

    // Multi-select state on Home Inbox
    var selectedIds by remember { mutableStateOf(setOf<String>()) }
    val isMultiSelectActive = currentRoute is AppScreenRoute.Main && activeTab == 0 && selectedIds.isNotEmpty()

    fun showToast(message: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    fun navigateTo(route: AppScreenRoute) {
        selectedIds = emptySet()
        backStack.add(route)
    }

    fun popBack() {
        if (backStack.size > 1) {
            backStack.removeAt(backStack.lastIndex)
        }
    }

    fun launchOverlaySafely(mode: ClickMode, presetId: String? = null) {
        val ok = viewModel.startOverlay(mode, presetId)
        if (!ok) {
            showAccessibilityDialog = true
        } else {
            showToast("${mode.label} 오버레이를 실행했습니다.")
        }
    }

    BackHandler(enabled = isMultiSelectActive || backStack.size > 1) {
        if (isMultiSelectActive) {
            selectedIds = emptySet()
        } else {
            popBack()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
    ) {
        AnimatedContent(
            targetState = currentRoute,
            transitionSpec = {
                if (targetState is AppScreenRoute.Main) {
                    (slideInHorizontally { -it / 4 } + fadeIn(tween(200)))
                        .togetherWith(slideOutHorizontally { it / 3 } + fadeOut(tween(150)))
                } else {
                    (slideInHorizontally { it / 3 } + fadeIn(tween(220)))
                        .togetherWith(slideOutHorizontally { -it / 5 } + fadeOut(tween(150)))
                }
            },
            label = "appRouteTransition"
        ) { route ->
            when (route) {
                AppScreenRoute.Main -> {
                    if (activeTab == 0) {
                        HomeScreen(
                            state = state,
                            runtime = runtime,
                            executionRuns = executionRuns,
                            scrollToTopTrigger = homeScrollTopTrigger,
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
                            onOpenSettings = { navigateTo(AppScreenRoute.Settings) },
                            onOpenTouchTest = { navigateTo(AppScreenRoute.TouchTest) },
                            onOpenGuide = { navigateTo(AppScreenRoute.Guide) },
                            onOpenQuickRegister = { showQuickRegisterSheet = true },
                            onTogglePin = { viewModel.togglePresetPinned(it) },
                            onToggleArchive = { viewModel.togglePresetArchived(it) },
                            onDeletePreset = { viewModel.deletePreset(it) },
                            onExportPresetJson = { id, includeImg -> viewModel.exportSinglePresetJson(id, includeImg) },
                            onRefresh = { viewModel.refreshAll() },
                            onFeedback = { showToast(it) }
                        )
                    } else {
                        HistoryReportScreen(
                            state = state,
                            executionRuns = executionRuns,
                            scrollToTopTrigger = historyScrollTopTrigger,
                            onOpenSettings = { navigateTo(AppScreenRoute.Settings) },
                            onRestoreArchived = { presetId ->
                                viewModel.togglePresetArchived(presetId)
                                showToast("프리셋을 인박스로 복원했습니다.")
                            },
                            onDeletePreset = { presetId ->
                                viewModel.deletePreset(presetId)
                                showToast("프리셋을 삭제했습니다.")
                            },
                            onDeleteRun = { runId ->
                                viewModel.deleteExecutionRun(runId)
                                showToast("실행 기록을 삭제했습니다.")
                            },
                            onBuildCsv = { viewModel.buildExecutionHistoryCsv() },
                            onFeedback = { showToast(it) }
                        )
                    }
                }
                is AppScreenRoute.Detail -> {
                    MacroDetailScreen(
                        target = route.target,
                        state = state,
                        runtime = runtime,
                        executionRuns = executionRuns,
                        onBack = { popBack() },
                        onLaunchOverlay = { mode, presetId -> launchOverlaySafely(mode, presetId) },
                        onApplyPreset = { viewModel.applyPreset(it) },
                        onUpdateSingleConfig = { viewModel.updateSingleConfig(it) },
                        onUpdateMultiConfig = { cfg -> viewModel.updateMultiConfig(cfg, true) },
                        onAddMultiTarget = { viewModel.addMultiTarget() },
                        onRemoveMultiTarget = { viewModel.removeMultiTargetById(it) },
                        onUpdateScenarioConfig = { viewModel.updateScenarioConfig(it) },
                        onAddScenarioStep = { viewModel.addScenarioStep(it) },
                        onUpdateScenarioStep = { viewModel.updateScenarioStep(it) },
                        onRemoveScenarioStep = { viewModel.removeScenarioStepById(it) },
                        onToggleScenarioStepEnabled = { viewModel.toggleScenarioStepEnabled(it) },
                        onUpdatePreset = { viewModel.updatePreset(it) },
                        onTogglePin = { viewModel.togglePresetPinned(it) },
                        onToggleArchive = {
                            viewModel.togglePresetArchived(it)
                            showToast("보관 상태가 변경되었습니다.")
                        },
                        onDeletePreset = {
                            viewModel.deletePreset(it)
                            popBack()
                            showToast("프리셋을 삭제했습니다.")
                        },
                        onExportPresetJson = { id, includeImg -> viewModel.exportSinglePresetJson(id, includeImg) },
                        onOpenAccessibilitySettings = { viewModel.openAccessibilitySettings() },
                        onFeedback = { showToast(it) }
                    )
                }
                AppScreenRoute.Settings -> {
                    MoreSettingsScreen(
                        state = state,
                        snapshots = snapshots,
                        updateUiState = updateUiState,
                        onBack = { popBack() },
                        onUpdateTheme = { viewModel.updateTheme(it) },
                        onUpdateAmoled = { viewModel.updateAmoledBlack(it) },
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
                            showToast("현재 상태를 스냅샷으로 저장했습니다.")
                        },
                        onRestoreSnapshot = { id ->
                            viewModel.restoreSnapshot(id)
                                .onSuccess { showToast("선택한 스냅샷으로 복원했습니다.") }
                                .onFailure { showToast(it.message ?: "복원에 실패했습니다.") }
                        },
                        onExportAllJson = { viewModel.exportBackupJson() },
                        onImportAllJson = { viewModel.importBackupJson(it) },
                        onResetAllData = {
                            viewModel.resetAllData()
                            showToast("모든 데이터를 초기화했습니다.")
                        },
                        onCheckUpdate = {
                            viewModel.checkForUpdate(manual = true, onFeedback = { showToast(it) })
                        },
                        onFeedback = { showToast(it) }
                    )
                }
                AppScreenRoute.TouchTest -> {
                    TouchTestScreen(onBack = { popBack() })
                }
                AppScreenRoute.Guide -> {
                    GuideScreen(
                        isAccessibilityEnabled = runtime.isAccessibilityEnabled,
                        onBack = { popBack() },
                        onOpenAccessibilitySettings = { viewModel.openAccessibilitySettings() },
                        onOpenAppInfoSettings = { viewModel.openAppInfoSettings() }
                    )
                }
            }
        }

        // Fixed 3-Slot Bottom Navigation Bar (only on Main route and not in Multi-Select mode)
        AnimatedVisibility(
            visible = currentRoute is AppScreenRoute.Main && !isMultiSelectActive,
            enter = slideInVertically { it } + fadeIn(tween(180)),
            exit = slideOutVertically { it } + fadeOut(tween(150)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            ToraFixedBottomBar(
                activeTab = activeTab,
                onSelectHome = {
                    if (activeTab == 0) homeScrollTopTrigger++
                    else activeTab = 0
                },
                onQuickRegister = { showQuickRegisterSheet = true },
                onSelectHistory = {
                    if (activeTab == 1) historyScrollTopTrigger++
                    else activeTab = 1
                }
            )
        }

        // Spring Floating Action Bar replacing bottom bar during Multi-Select Mode
        AnimatedVisibility(
            visible = isMultiSelectActive,
            enter = slideInVertically(
                initialOffsetY = { it * 2 },
                animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.78f, stiffness = 360f)
            ) + fadeIn(tween(160)),
            exit = slideOutVertically(
                targetOffsetY = { it * 2 },
                animationSpec = tween(160)
            ) + fadeOut(tween(140)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            val activeIds = state.presets.filterNot { it.isArchived }.map { it.id }.toSet()
            MultiSelectFloatingBar(
                selectedCount = selectedIds.size,
                allSelected = selectedIds.size >= activeIds.size && activeIds.isNotEmpty(),
                onClose = { selectedIds = emptySet() },
                onToggleSelectAll = {
                    selectedIds = if (selectedIds.size >= activeIds.size) emptySet() else activeIds
                },
                onPinSelected = {
                    viewModel.batchPinPresets(selectedIds, true)
                    showToast("${selectedIds.size}개 항목을 고정했습니다.")
                    selectedIds = emptySet()
                },
                onArchiveSelected = {
                    viewModel.batchArchivePresets(selectedIds, true)
                    showToast("${selectedIds.size}개 항목을 보관함으로 이동했습니다.")
                    selectedIds = emptySet()
                },
                onDeleteSelected = { showBatchDeleteConfirm = true }
            )
        }

        // Snackbar positioned cleanly above bottom bar / floating bar
        ToraSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = if (currentRoute is AppScreenRoute.Main) 82.dp else 16.dp)
        )
    }

    if (showQuickRegisterSheet) {
        QuickRegisterBottomSheet(
            onDismiss = { showQuickRegisterSheet = false },
            onCreatePreset = { name, mode, timing, tags, launchNow ->
                val created = viewModel.savePreset(name, mode, timing, tags)
                if (launchNow) {
                    viewModel.applyPreset(created)
                    launchOverlaySafely(created.mode, created.id)
                } else {
                    showToast("'${created.name}' 프리셋을 등록했습니다.")
                }
            },
            onImportJson = { raw -> viewModel.importSinglePresetJson(raw) },
            onFeedback = { showToast(it) }
        )
    }

    if (showAccessibilityDialog) {
        ToraDialog(
            onDismissRequest = { showAccessibilityDialog = false },
            title = "접근성 권한 필요",
            subtitle = "자동 클릭 오버레이를 표시하고 터치 제스처를 실행하려면 접근성 서비스 활성화가 필요합니다.",
            content = {
                BasicText(
                    text = "설정 > 접근성 > 설치된 앱 > AutoClicker 항목을 켜주세요.",
                    style = ToraTheme.typography.bodyMedium.copy(color = colors.textSecondary)
                )
            },
            footer = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ToraButton(
                        text = "취소",
                        style = ToraButtonStyle.SECONDARY,
                        onClick = { showAccessibilityDialog = false },
                        modifier = Modifier.weight(1f)
                    )
                    ToraButton(
                        text = "설정으로 이동",
                        style = ToraButtonStyle.PRIMARY,
                        onClick = {
                            showAccessibilityDialog = false
                            viewModel.openAccessibilitySettings()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        )
    }

    if (showBatchDeleteConfirm) {
        ConfirmActionDialog(
            title = "선택 항목 삭제",
            message = "선택한 ${selectedIds.size}개 프리셋을 삭제합니다. 삭제 전 자동 스냅샷이 저장됩니다.",
            confirmText = "삭제",
            isDestructive = true,
            onConfirm = {
                val count = selectedIds.size
                viewModel.batchDeletePresets(selectedIds)
                selectedIds = emptySet()
                showToast("${count}개 프리셋을 삭제했습니다.")
            },
            onDismiss = { showBatchDeleteConfirm = false }
        )
    }

    AppUpdateDialog(
        uiState = updateUiState,
        onDismiss = { viewModel.dismissUpdateDialog() },
        onDownload = { viewModel.startUpdateDownloadAndInstall() },
        onRetryInstall = { viewModel.retryApkInstall() },
        onOpenInstallPermission = { viewModel.openInstallUnknownSourcesSettings() }
    )
}

@Composable
private fun ToraFixedBottomBar(
    activeTab: Int,
    onSelectHome: () -> Unit,
    onQuickRegister: () -> Unit,
    onSelectHistory: () -> Unit
) {
    val colors = ToraTheme.colors
    val haptic = LocalHapticFeedback.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(colors.divider)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(64.dp)
                .padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            BottomTabItem(
                label = "매크로",
                icon = ToraIcons.Home,
                selected = activeTab == 0,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelectHome()
                },
                modifier = Modifier.weight(1f)
            )

            // Center thumb-zone '+' quick registration slot
            val plusInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .toraPressScale(plusInteraction, targetScale = 0.90f)
                        .clip(CircleShape)
                        .background(colors.brand, CircleShape)
                        .clickable(
                            interactionSource = plusInteraction,
                            indication = null
                        ) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onQuickRegister()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    ToraDuotoneIcon(
                        icon = ToraIcons.PlusBare,
                        tint = colors.onBrand,
                        size = 24.dp,
                        contentDescription = "빠른 등록"
                    )
                }
            }

            BottomTabItem(
                label = "기록·리포트",
                icon = ToraIcons.History,
                selected = activeTab == 1,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelectHistory()
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun BottomTabItem(
    label: String,
    icon: com.xitora.autoclicker.ui.icons.DuotoneIconSpec,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ToraTheme.colors
    val tint = if (selected) colors.brand else colors.textTertiary
    val interaction = remember { MutableInteractionSource() }

    Column(
        modifier = modifier
            .toraPressScale(interaction, targetScale = 0.94f)
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        ToraDuotoneIcon(
            icon = icon,
            tint = tint,
            size = 22.dp,
            secondaryAlpha = if (selected) 0.45f else 0.30f
        )
        BasicText(
            text = label,
            style = ToraTheme.typography.labelSmall.copy(
                color = tint,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun MultiSelectFloatingBar(
    selectedCount: Int,
    allSelected: Boolean,
    onClose: () -> Unit,
    onToggleSelectAll: () -> Unit,
    onPinSelected: () -> Unit,
    onArchiveSelected: () -> Unit,
    onDeleteSelected: () -> Unit
) {
    val colors = ToraTheme.colors
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(14.dp, shape, ambientColor = Color.Black.copy(alpha = 0.22f))
            .clip(shape)
            .background(if (colors.isDark) colors.surfaceElevated else Color(0xFF111827), shape)
            .border(1.dp, colors.border, shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        val fg = Color.White
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ToraIconButton(
                icon = ToraIcons.Close,
                tint = fg,
                size = 36.dp,
                iconSize = 18.dp,
                onClick = onClose,
                contentDescription = "선택 닫기"
            )
            BasicText(
                text = "${selectedCount}개 선택",
                style = ToraTheme.typography.titleSmall.copy(
                    color = fg,
                    fontFeatureSettings = "tnum"
                )
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
            BasicText(
                text = if (allSelected) "해제" else "전체",
                style = ToraTheme.typography.labelMedium.copy(color = colors.brand.copy(alpha = 0.95f)),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onToggleSelectAll)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
            Spacer(Modifier.width(2.dp))
            ToraIconButton(
                icon = ToraIcons.Pin,
                tint = fg,
                size = 36.dp,
                iconSize = 18.dp,
                onClick = onPinSelected,
                contentDescription = "고정"
            )
            ToraIconButton(
                icon = ToraIcons.Archive,
                tint = fg,
                size = 36.dp,
                iconSize = 18.dp,
                onClick = onArchiveSelected,
                contentDescription = "보관"
            )
            ToraIconButton(
                icon = ToraIcons.Trash,
                tint = Color(0xFFFCA5A5),
                size = 36.dp,
                iconSize = 18.dp,
                onClick = onDeleteSelected,
                contentDescription = "삭제"
            )
        }
    }
}
