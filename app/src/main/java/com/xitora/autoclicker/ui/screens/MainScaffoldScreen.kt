package com.xitora.autoclicker.ui.screens

import android.app.Activity
import android.os.SystemClock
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xitora.autoclicker.model.ClickMode
import com.xitora.autoclicker.ui.components.AppUpdateDialog
import com.xitora.autoclicker.ui.components.tora.ToraButton
import com.xitora.autoclicker.ui.components.tora.ToraButtonStyle
import com.xitora.autoclicker.ui.components.tora.ToraDialog
import com.xitora.autoclicker.ui.components.tora.ToraSnackbarHost
import com.xitora.autoclicker.ui.components.tora.ToraTextField
import com.xitora.autoclicker.ui.icons.DuotoneIconSpec
import com.xitora.autoclicker.ui.icons.ToraDuotoneIcon
import com.xitora.autoclicker.ui.icons.ToraIcons
import com.xitora.autoclicker.ui.theme.ToraTheme
import com.xitora.autoclicker.ui.theme.toraPressScale
import com.xitora.autoclicker.viewmodel.AutoClickerViewModel
import kotlinx.coroutines.launch

sealed interface AppScreenRoute {
    data object Main : AppScreenRoute
    data object Settings : AppScreenRoute
}

@Composable
fun MainScaffoldScreen(
    viewModel: AutoClickerViewModel
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val runtime by viewModel.runtime.collectAsStateWithLifecycle()
    val snapshots by viewModel.snapshots.collectAsStateWithLifecycle()
    val updateUiState by viewModel.updateUiState.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val colors = ToraTheme.colors
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val backStack = remember { mutableStateListOf<AppScreenRoute>(AppScreenRoute.Main) }
    val currentRoute = backStack.lastOrNull() ?: AppScreenRoute.Main

    // Original v3.0.1 4-tab layout: 0=홈, 1=프리셋, 2=테스트, 3=가이드
    var selectedTab by remember { mutableIntStateOf(0) }
    var homeScrollTopTrigger by remember { mutableIntStateOf(0) }
    var presetsScrollTopTrigger by remember { mutableIntStateOf(0) }
    var lastBackPressMs by remember { mutableLongStateOf(0L) }

    var showAccessibilityDialog by remember { mutableStateOf(false) }
    var presetSaveMode by remember { mutableStateOf<ClickMode?>(null) }

    fun showToast(message: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    fun openSettings() {
        backStack.add(AppScreenRoute.Settings)
    }

    fun popBack() {
        if (backStack.size > 1) {
            backStack.removeAt(backStack.lastIndex)
        }
    }

    fun toggleOrLaunchOverlay(mode: ClickMode) {
        val ok = viewModel.toggleOverlay(mode)
        if (!ok) {
            showAccessibilityDialog = true
        }
    }

    fun launchPresetOverlay(preset: com.xitora.autoclicker.model.ClickPreset, startOverlay: Boolean) {
        viewModel.applyPreset(preset)
        if (startOverlay) {
            val ok = viewModel.startOverlay(preset.mode, preset.id)
            if (!ok) {
                showAccessibilityDialog = true
            } else {
                showToast("'${preset.name}' 프리셋으로 오버레이를 실행했습니다.")
            }
        } else {
            showToast("'${preset.name}' 설정을 불러왔습니다.")
        }
    }

    BackHandler {
        when {
            currentRoute is AppScreenRoute.Settings -> popBack()
            selectedTab != 0 -> {
                selectedTab = 0
                lastBackPressMs = 0L
            }
            else -> {
                val now = SystemClock.elapsedRealtime()
                if (now - lastBackPressMs <= 2_000L) {
                    (context as? Activity)?.finish()
                } else {
                    lastBackPressMs = now
                    showToast("한 번 더 누르면 종료됩니다.")
                }
            }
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
            label = "mainRouteTransition"
        ) { route ->
            when (route) {
                AppScreenRoute.Main -> {
                    AnimatedContent(
                        targetState = selectedTab,
                        transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) },
                        label = "tabTransition"
                    ) { tab ->
                        when (tab) {
                            0 -> HomeScreen(
                                state = state,
                                runtime = runtime,
                                scrollToTopTrigger = homeScrollTopTrigger,
                                onLaunchMode = { toggleOrLaunchOverlay(it) },
                                onToggleClicking = {
                                    if (!viewModel.toggleOverlayClicking()) showAccessibilityDialog = true
                                },
                                onCloseOverlay = { viewModel.hideOverlay() },
                                onOpenAccessibilitySettings = { viewModel.openAccessibilitySettings() },
                                onOpenAppInfoSettings = { viewModel.openAppInfoSettings() },
                                onOpenSettings = { openSettings() },
                                onUpdateSingleConfig = { viewModel.updateSingleConfig(it) },
                                onUpdateMultiConfig = { viewModel.updateMultiConfig(it, true) },
                                onAddTarget = { viewModel.addMultiTarget() },
                                onUpdateTarget = { viewModel.updateMultiTarget(it) },
                                onDeleteTarget = { viewModel.removeMultiTargetById(it) },
                                onUpdateScenarioConfig = { viewModel.updateScenarioConfig(it) },
                                onAddScenarioStep = { viewModel.addScenarioStep(it) },
                                onUpdateScenarioStep = { viewModel.updateScenarioStep(it) },
                                onDeleteScenarioStep = { viewModel.removeScenarioStepById(it) },
                                onMoveScenarioStep = { id, up -> viewModel.moveScenarioStep(id, up) },
                                onDuplicateScenarioStep = { viewModel.duplicateScenarioStep(it) },
                                onToggleScenarioStepEnabled = { viewModel.toggleScenarioStepEnabled(it) },
                                onResetScenarioSteps = { viewModel.clearScenarioSteps() },
                                onSavePresetClick = { mode -> presetSaveMode = mode },
                                onLaunchPreset = { preset -> launchPresetOverlay(preset, startOverlay = true) },
                                onNavigateTab = { idx -> selectedTab = idx.coerceIn(0, 3) },
                                onRefresh = { viewModel.refreshAll() },
                                onNotify = { showToast(it) }
                            )
                            1 -> PresetsScreen(
                                state = state,
                                scrollToTopTrigger = presetsScrollTopTrigger,
                                onOpenSettings = { openSettings() },
                                onApplyPreset = { preset, startOverlay -> launchPresetOverlay(preset, startOverlay) },
                                onRenamePreset = { id, newName ->
                                    viewModel.renamePreset(id, newName)
                                    showToast("프리셋 이름을 변경했습니다.")
                                },
                                onDeletePreset = { id ->
                                    viewModel.deletePreset(id)
                                    showToast("프리셋을 삭제했습니다.")
                                },
                                onSaveCurrentSingle = { presetSaveMode = ClickMode.SINGLE },
                                onSaveCurrentMulti = { presetSaveMode = ClickMode.MULTI },
                                onSaveCurrentScenario = { presetSaveMode = ClickMode.SCENARIO },
                                onExportPreset = { id, includeImg -> viewModel.exportSinglePresetJson(id, includeImg) },
                                onImportPreset = { raw -> viewModel.importSinglePresetJson(raw) },
                                onUpdatePresetBoundPackage = { id, pkg ->
                                    viewModel.updatePresetBoundPackage(id, pkg)
                                    showToast(if (pkg.isNullOrBlank()) "연결 앱을 해제했습니다." else "연결 앱을 저장했습니다.")
                                },
                                onNotify = { showToast(it) }
                            )
                            2 -> TouchTestScreen(
                                onBack = null,
                                onOpenSettings = { openSettings() }
                            )
                            else -> GuideScreen(
                                isAccessibilityEnabled = runtime.isAccessibilityEnabled,
                                onBack = null,
                                onOpenSettings = { openSettings() },
                                onOpenAccessibilitySettings = { viewModel.openAccessibilitySettings() },
                                onOpenAppInfoSettings = { viewModel.openAppInfoSettings() }
                            )
                        }
                    }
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
            }
        }

        // Fixed 4-Tab ToraDS 2.0 Bottom Navigation Bar matching v3.0.1 IA
        AnimatedVisibility(
            visible = currentRoute is AppScreenRoute.Main,
            enter = slideInVertically { it } + fadeIn(tween(180)),
            exit = slideOutVertically { it } + fadeOut(tween(150)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            ToraFourTabBottomBar(
                selectedTab = selectedTab,
                onSelectTab = { index ->
                    if (selectedTab == index) {
                        when (index) {
                            0 -> homeScrollTopTrigger++
                            1 -> presetsScrollTopTrigger++
                        }
                    } else {
                        selectedTab = index
                    }
                }
            )
        }

        // Snackbar positioned above bottom navigation bar
        ToraSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = if (currentRoute is AppScreenRoute.Main) 78.dp else 16.dp)
        )
    }

    presetSaveMode?.let { mode ->
        SavePresetDialog(
            mode = mode,
            onDismiss = { presetSaveMode = null },
            onSave = { name ->
                val saved = viewModel.savePreset(name, mode)
                presetSaveMode = null
                showToast("'${saved.name}' 프리셋을 저장했습니다.")
            }
        )
    }

    if (showAccessibilityDialog) {
        ToraDialog(
            onDismissRequest = { showAccessibilityDialog = false },
            title = "접근성 권한 필요",
            subtitle = "자동 클릭 오버레이를 표시하고 터치 제스처를 실행하려면 접근성 서비스 활성화가 필요합니다.",
            content = {
                BasicText(
                    text = "설정 > 접근성 > 설치된 앱 > 오토 클리커 항목을 켜주세요.",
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
                        text = "설정 열기",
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

    AppUpdateDialog(
        uiState = updateUiState,
        onDismiss = { viewModel.dismissUpdateDialog() },
        onDownload = { viewModel.startUpdateDownloadAndInstall() },
        onRetryInstall = { viewModel.retryApkInstall() },
        onOpenInstallPermission = { viewModel.openInstallUnknownSourcesSettings() }
    )
}

@Composable
private fun ToraFourTabBottomBar(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit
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
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val items = listOf(
                0 to ("홈" to ToraIcons.Home),
                1 to ("프리셋" to ToraIcons.FolderOpen),
                2 to ("테스트" to ToraIcons.Touch),
                3 to ("가이드" to ToraIcons.Shield)
            )
            items.forEach { (idx, pair) ->
                BottomTabItem(
                    label = pair.first,
                    icon = pair.second,
                    selected = selectedTab == idx,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectTab(idx)
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun BottomTabItem(
    label: String,
    icon: DuotoneIconSpec,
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
private fun SavePresetDialog(
    mode: ClickMode,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    ToraDialog(
        onDismissRequest = onDismiss,
        title = "${mode.shortLabel} 프리셋 저장",
        subtitle = "현재 ${mode.label} 설정을 프리셋으로 저장합니다.",
        content = {
            ToraTextField(
                value = name,
                onValueChange = { name = it },
                placeholder = "예: 출석 체크 자동 클릭"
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
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
                ToraButton(
                    text = "저장",
                    style = ToraButtonStyle.PRIMARY,
                    onClick = { onSave(name) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    )
}
