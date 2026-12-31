package com.xitora.autoclicker.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xitora.autoclicker.BuildConfig
import com.xitora.autoclicker.R
import com.xitora.autoclicker.data.AutoBackupManager
import com.xitora.autoclicker.data.ParsedBackupPayload
import com.xitora.autoclicker.domain.ReportCalculator
import com.xitora.autoclicker.model.AutoClickerDataState
import com.xitora.autoclicker.model.BackupDiffSummary
import com.xitora.autoclicker.model.BackupSnapshotMeta
import com.xitora.autoclicker.model.RestoreMode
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
import com.xitora.autoclicker.util.AppLocaleHelper
import dev.irisui.buttons.IrisPrimaryButton
import dev.irisui.buttons.IrisSecondaryButton
import dev.irisui.buttons.IrisTextButton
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
import dev.irisui.popups.IrisDialogContainer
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
    onUpdateAppLanguage: (String) -> Boolean,
    onUpdateWideDualLayout: (Boolean) -> Unit,
    onUpdateTargetSize: (Int) -> Unit,
    onUpdateTargetOpacity: (Int) -> Unit,
    onUpdateAntiBotGuide: (Boolean) -> Unit,
    onUpdateOverlayLocked: (Boolean) -> Unit,
    onUpdateKeepScreenOn: (Boolean) -> Unit,
    onUpdateMaxRunMinutes: (Int) -> Unit,
    onUpdateBatteryStop: (Int) -> Unit,
    onUpdateVolumeKey: (Boolean) -> Unit,
    onUpdateAutoSwitchApp: (Boolean) -> Unit,
    onSetAutoBackupTreeUri: (String?) -> Unit,
    onTriggerAutoBackupNow: suspend () -> Result<Long>,
    onReadLatestAutoBackup: suspend () -> Result<String>,
    onComputeRestoreDiff: suspend (String) -> Result<Pair<ParsedBackupPayload, BackupDiffSummary>>,
    onRestoreBackupJson: suspend (String, RestoreMode) -> Result<Unit>,
    onCreateSnapshot: () -> Unit,
    onRestoreSnapshot: (Long) -> Unit,
    onExportAllJson: () -> String,
    onResetAllData: () -> Unit,
    onCheckUpdate: () -> Unit,
    onFeedback: (String) -> Unit,
    onOpenOnboarding: () -> Unit = {},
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

    var pendingRestoreRawJson by remember { mutableStateOf<String?>(null) }
    var pendingRestoreDiff by remember { mutableStateOf<BackupDiffSummary?>(null) }
    var showDiffRestoreDialog by remember { mutableStateOf(false) }

    fun prepareRestoreDiff(rawJson: String) {
        scope.launch {
            onComputeRestoreDiff(rawJson)
                .onSuccess { (_, diff) ->
                    pendingRestoreRawJson = rawJson
                    pendingRestoreDiff = diff
                    showDiffRestoreDialog = true
                }
                .onFailure { err ->
                    onFeedback(context.getString(R.string.toast_import_failed, err.message ?: ""))
                }
        }
    }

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
                prepareRestoreDiff(raw)
            }.onFailure { err ->
                onFeedback(context.getString(R.string.toast_file_read_error, err.message ?: ""))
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
                onFeedback(context.getString(R.string.toast_file_exported))
            }.onFailure { err ->
                onFeedback(context.getString(R.string.toast_file_write_error, err.message ?: ""))
            }
        }
    }

    val pickBackupTreeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        if (AutoBackupManager.persistTreePermission(context, uri)) {
            onSetAutoBackupTreeUri(uri.toString())
            onFeedback(context.getString(R.string.toast_auto_backup_folder_set))
            scope.launch {
                onTriggerAutoBackupNow()
                    .onSuccess { onFeedback(context.getString(R.string.toast_auto_backup_done)) }
                    .onFailure { err ->
                        onFeedback(context.getString(R.string.toast_auto_backup_failed, err.message ?: ""))
                    }
            }
        } else {
            onFeedback(context.getString(R.string.toast_auto_backup_folder_failed))
        }
    }

    val maxRunOptions = listOf(
        0 to stringResource(R.string.settings_max_run_none),
        30 to stringResource(R.string.settings_max_run_minutes, 30),
        60 to stringResource(R.string.settings_max_run_minutes, 60),
        180 to stringResource(R.string.settings_max_run_3h),
    )
    val batteryOptions = listOf(
        0 to stringResource(R.string.settings_battery_stop_off),
        15 to stringResource(R.string.settings_battery_stop_pct, 15),
        20 to stringResource(R.string.settings_battery_stop_pct, 20),
        30 to stringResource(R.string.settings_battery_stop_pct, 30),
    )
    val languageTags = remember {
        listOf(AppLocaleHelper.LANG_SYSTEM, AppLocaleHelper.LANG_KO, AppLocaleHelper.LANG_EN)
    }
    val selectedLangIndex = languageTags.indexOf(
        AppLocaleHelper.normalizeLanguageTag(settings.appLanguage),
    ).coerceAtLeast(0)

    val safFolderLabel = remember(settings.autoBackupTreeUri) {
        settings.autoBackupTreeUri?.let { uriStr ->
            runCatching {
                val parsed = Uri.parse(uriStr)
                parsed.lastPathSegment?.substringAfterLast(':') ?: uriStr
            }.getOrDefault(uriStr)
        }
    }

    @Composable
    fun themeAndDisplaySection(modifier: Modifier = Modifier) {
        Column(modifier = modifier) {
            IrisSectionHeader(
                stringResource(R.string.settings_section_theme),
                topPadding = spacing.sm,
                horizontalPadding = spacing.md,
            )
            IrisHeroCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    IrisText(text = stringResource(R.string.settings_theme_mode), style = IrisDesign.type.headline)
                    IrisSegmentedTabs(
                        options = listOf(
                            stringResource(R.string.settings_theme_system),
                            stringResource(R.string.settings_theme_light),
                            stringResource(R.string.settings_theme_dark),
                        ),
                        selectedIndex = settings.themeOption.ordinal,
                        onSelectedChange = { onUpdateTheme(ThemeOption.entries[it]) },
                    )
                    IrisText(
                        text = stringResource(R.string.settings_theme_desc),
                        style = IrisDesign.type.caption,
                        color = colors.contentSecondary,
                    )
                    IrisHairlineDivider()
                    IrisText(text = stringResource(R.string.settings_language_title), style = IrisDesign.type.headline)
                    IrisSegmentedTabs(
                        options = listOf(
                            stringResource(R.string.settings_language_system),
                            stringResource(R.string.settings_language_ko),
                            stringResource(R.string.settings_language_en),
                        ),
                        selectedIndex = selectedLangIndex,
                        onSelectedChange = { idx ->
                            val tag = languageTags.getOrElse(idx) { AppLocaleHelper.LANG_SYSTEM }
                            val needsRecreate = onUpdateAppLanguage(tag)
                            if (needsRecreate) {
                                (context as? Activity)?.recreate()
                            }
                        },
                    )
                    IrisHairlineDivider()
                    IrisListItem(
                        headline = stringResource(R.string.settings_amoled_title),
                        supporting = stringResource(R.string.settings_amoled_desc),
                        trailing = {
                            IrisSwitch(
                                checked = settings.amoledBlackEnabled,
                                onCheckedChange = onUpdateAmoledBlack,
                            )
                        },
                        onClick = { onUpdateAmoledBlack(!settings.amoledBlackEnabled) },
                    )
                    IrisHairlineDivider()
                    IrisListItem(
                        headline = stringResource(R.string.settings_wide_dual_title),
                        supporting = stringResource(R.string.settings_wide_dual_desc),
                        trailing = {
                            IrisSwitch(
                                checked = settings.wideDualLayoutEnabled,
                                onCheckedChange = onUpdateWideDualLayout,
                            )
                        },
                        onClick = { onUpdateWideDualLayout(!settings.wideDualLayoutEnabled) },
                    )
                }
            }
        }
    }

    @Composable
    fun overlayDisplaySection(modifier: Modifier = Modifier) {
        Column(modifier = modifier) {
            IrisSectionHeader(
                stringResource(R.string.settings_section_overlay),
                topPadding = spacing.sm,
                horizontalPadding = spacing.md,
            )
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
                            IrisText(stringResource(R.string.settings_target_size), style = IrisDesign.type.body)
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
                            IrisText(stringResource(R.string.settings_target_opacity), style = IrisDesign.type.body)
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
                        headline = stringResource(R.string.settings_antibot_guide_title),
                        supporting = stringResource(R.string.settings_antibot_guide_desc),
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
                        headline = stringResource(R.string.settings_overlay_lock_title),
                        supporting = stringResource(R.string.settings_overlay_lock_desc),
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

    @Composable
    fun safetySection(modifier: Modifier = Modifier) {
        Column(modifier = modifier) {
            IrisSectionHeader(
                stringResource(R.string.settings_section_safety),
                horizontalPadding = spacing.md,
            )
            IrisHairlineGroup {
                item {
                    IrisListItem(
                        headline = stringResource(R.string.settings_keep_screen_on_title),
                        supporting = stringResource(R.string.settings_keep_screen_on_desc),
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
                        headline = stringResource(R.string.settings_volume_key_title),
                        supporting = stringResource(R.string.settings_volume_key_desc),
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
                        headline = stringResource(R.string.settings_auto_switch_title),
                        supporting = stringResource(R.string.settings_auto_switch_desc),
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
                            headline = stringResource(R.string.settings_max_run_title),
                            value = maxRunOptions.firstOrNull { it.first == settings.maxRunMinutes }?.second
                                ?: stringResource(R.string.settings_max_run_minutes, settings.maxRunMinutes),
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
                            headline = stringResource(R.string.settings_battery_stop_title),
                            value = batteryOptions.firstOrNull { it.first == settings.batteryStopPercent }?.second
                                ?: stringResource(R.string.settings_battery_stop_pct, settings.batteryStopPercent),
                            showDropdown = true,
                            highlighted = batteryMenuOpen,
                            onClick = { batteryMenuOpen = true },
                        )
                    }
                }
            }
        }
    }

    @Composable
    fun dataAndSafSection(modifier: Modifier = Modifier) {
        Column(modifier = modifier) {
            IrisSectionHeader(
                stringResource(R.string.settings_section_auto_backup),
                horizontalPadding = spacing.md,
            )
            IrisHairlineGroup(dividerStart = 56.dp) {
                item {
                    val lastLabel = if (settings.lastAutoBackupMillis > 0L) {
                        stringResource(
                            R.string.settings_auto_backup_last_time,
                            ReportCalculator.formatShortDateTime(settings.lastAutoBackupMillis),
                        )
                    } else {
                        stringResource(R.string.settings_auto_backup_last_none)
                    }
                    IrisListItem(
                        headline = stringResource(R.string.settings_auto_backup_folder_title),
                        supporting = if (safFolderLabel != null) {
                            "$safFolderLabel\n$lastLabel"
                        } else {
                            stringResource(R.string.settings_auto_backup_folder_unset)
                        },
                        leading = { IrisListIcon(SolarIcons.Database, colors.accent) },
                        showChevron = true,
                        onClick = { pickBackupTreeLauncher.launch(null) },
                    )
                }
                if (safFolderLabel != null) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = spacing.md, vertical = spacing.sm),
                            verticalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            IrisText(
                                text = stringResource(R.string.settings_auto_backup_policy),
                                style = IrisDesign.type.caption,
                                color = colors.contentSecondary,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                            ) {
                                IrisCompactButton(
                                    text = stringResource(R.string.settings_auto_backup_run_now),
                                    containerColor = semantic.accentSoft,
                                    contentColor = colors.accentText,
                                    onClick = {
                                        scope.launch {
                                            onTriggerAutoBackupNow()
                                                .onSuccess { onFeedback(context.getString(R.string.toast_auto_backup_done)) }
                                                .onFailure { err ->
                                                    onFeedback(
                                                        context.getString(
                                                            R.string.toast_auto_backup_failed,
                                                            err.message ?: "",
                                                        ),
                                                    )
                                                }
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                IrisCompactButton(
                                    text = stringResource(R.string.settings_auto_backup_restore_latest),
                                    onClick = {
                                        scope.launch {
                                            onReadLatestAutoBackup()
                                                .onSuccess { raw -> prepareRestoreDiff(raw) }
                                                .onFailure { err ->
                                                    onFeedback(
                                                        context.getString(
                                                            R.string.toast_auto_backup_read_failed,
                                                            err.message ?: "",
                                                        ),
                                                    )
                                                }
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            IrisTextButton(
                                text = stringResource(R.string.settings_auto_backup_disable),
                                onClick = {
                                    onSetAutoBackupTreeUri(null)
                                    onFeedback(context.getString(R.string.toast_auto_backup_folder_cleared))
                                },
                                color = colors.destructive,
                                modifier = Modifier.align(Alignment.End),
                            )
                        }
                    }
                }
            }

            IrisSectionHeader(
                stringResource(R.string.settings_section_data),
                horizontalPadding = spacing.md,
            )
            IrisHairlineGroup(dividerStart = 56.dp) {
                item {
                    IrisListItem(
                        headline = stringResource(R.string.settings_backup_now_title),
                        supporting = stringResource(R.string.settings_backup_now_desc),
                        leading = { IrisListIcon(SolarIcons.Database, colors.accent) },
                        showChevron = true,
                        onClick = onCreateSnapshot,
                    )
                }
                item {
                    IrisListItem(
                        headline = stringResource(R.string.settings_export_json),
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
                        headline = stringResource(R.string.settings_import_json),
                        leading = { IrisListIcon(SolarIcons.Import, colors.accent) },
                        showChevron = true,
                        onClick = { importFileLauncher.launch(arrayOf("application/json", "text/*")) },
                    )
                }
                item {
                    IrisListItem(
                        headline = stringResource(R.string.settings_copy_json),
                        leading = { IrisListIcon(SolarIcons.Copy, colors.contentSecondary) },
                        showChevron = true,
                        onClick = {
                            scope.launch {
                                val raw = withContext(Dispatchers.IO) { onExportAllJson() }
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("app_backup", raw))
                                onFeedback(context.getString(R.string.toast_backup_copied))
                            }
                        },
                    )
                }
                item {
                    IrisListItem(
                        headline = stringResource(R.string.settings_reset_all_title),
                        supporting = stringResource(R.string.settings_reset_all_desc),
                        leading = { IrisListIcon(SolarIcons.Trash, colors.destructive) },
                        onClick = { showResetConfirm = true },
                    )
                }
            }
        }
    }

    @Composable
    fun snapshotsSection(modifier: Modifier = Modifier) {
        Column(modifier = modifier) {
            IrisSectionHeader(
                stringResource(R.string.settings_section_snapshots),
                horizontalPadding = spacing.md,
            )
            IrisHairlineGroup {
                if (snapshots.isEmpty()) {
                    item {
                        IrisListItem(
                            headline = stringResource(R.string.settings_snapshots_empty),
                            enabled = false,
                        )
                    }
                } else {
                    snapshots.forEach { snap ->
                        item {
                            IrisListItem(
                                headline = snap.reason,
                                supporting = stringResource(
                                    R.string.settings_snapshot_meta,
                                    ReportCalculator.formatShortDateTime(snap.createdAtMs),
                                    snap.presetCount,
                                    snap.runCount,
                                ),
                                trailing = {
                                    IrisCompactButton(
                                        text = stringResource(R.string.action_restore),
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

    @Composable
    fun aboutSection(modifier: Modifier = Modifier) {
        Column(modifier = modifier) {
            IrisSectionHeader(
                stringResource(R.string.settings_section_about),
                horizontalPadding = spacing.md,
            )
            IrisHairlineGroup {
                item {
                    IrisListItem(
                        headline = stringResource(R.string.settings_version_title, BuildConfig.VERSION_NAME),
                        supporting = if (updateUiState.isChecking) {
                            stringResource(R.string.settings_version_checking)
                        } else {
                            updateUiState.lastStatusNote ?: stringResource(R.string.settings_version_check_hint)
                        },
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
                        headline = stringResource(R.string.onboarding_reopen),
                        supporting = stringResource(R.string.onboarding_reopen_desc),
                        showChevron = true,
                        onClick = onOpenOnboarding,
                    )
                }
                item {
                    IrisListItem(
                        headline = stringResource(R.string.settings_licenses_title),
                        supporting = stringResource(R.string.settings_licenses_desc),
                        showChevron = true,
                        onClick = { showLicenseDialog = true },
                    )
                }
            }
        }
    }

    IrisLargeTitleScaffold(
        title = stringResource(R.string.settings_title),
        subtitle = "AutoClicker v${BuildConfig.VERSION_NAME}",
        scrollOffset = listState.titleScrollOffset(),
        navigationIcon = { IrisBackButton(onBack) },
    ) { padding ->
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isDualColumn = maxWidth >= 600.dp && settings.wideDualLayoutEnabled

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = padding,
            ) {
                item(key = "large_title") {
                    LargeTitle()
                }

                if (isDualColumn) {
                    item(key = "dual_row_1") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = spacing.md),
                            horizontalArrangement = Arrangement.spacedBy(spacing.md),
                            verticalAlignment = Alignment.Top,
                        ) {
                            themeAndDisplaySection(Modifier.weight(1f))
                            overlayDisplaySection(Modifier.weight(1f))
                        }
                    }
                    item(key = "dual_row_2") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = spacing.md),
                            horizontalArrangement = Arrangement.spacedBy(spacing.md),
                            verticalAlignment = Alignment.Top,
                        ) {
                            safetySection(Modifier.weight(1f))
                            dataAndSafSection(Modifier.weight(1f))
                        }
                    }
                    item(key = "dual_row_3") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = spacing.md, end = spacing.md, bottom = spacing.md),
                            horizontalArrangement = Arrangement.spacedBy(spacing.md),
                            verticalAlignment = Alignment.Top,
                        ) {
                            snapshotsSection(Modifier.weight(1f))
                            aboutSection(Modifier.weight(1f))
                        }
                    }
                } else {
                    item(key = "single_theme") {
                        Box(Modifier.padding(horizontal = spacing.md)) { themeAndDisplaySection() }
                    }
                    item(key = "single_overlay") {
                        Box(Modifier.padding(horizontal = spacing.md)) { overlayDisplaySection() }
                    }
                    item(key = "single_safety") {
                        Box(Modifier.padding(horizontal = spacing.md)) { safetySection() }
                    }
                    item(key = "single_data") {
                        Box(Modifier.padding(horizontal = spacing.md)) { dataAndSafSection() }
                    }
                    item(key = "single_snapshots") {
                        Box(Modifier.padding(horizontal = spacing.md)) { snapshotsSection() }
                    }
                    item(key = "single_about") {
                        Box(Modifier.padding(start = spacing.md, end = spacing.md, bottom = spacing.md)) {
                            aboutSection()
                        }
                    }
                }
            }
        }
    }

    IrisDialog(
        visible = showLicenseDialog,
        onDismissRequest = { showLicenseDialog = false },
        title = stringResource(R.string.settings_licenses_title),
        message = stringResource(R.string.dialog_licenses_message, BuildConfig.VERSION_NAME),
        confirmText = stringResource(R.string.action_close),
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
        title = stringResource(R.string.dialog_restore_snapshot_title),
        message = restoreTarget?.let {
            stringResource(
                R.string.dialog_restore_snapshot_message,
                it.reason,
                ReportCalculator.formatShortDateTime(it.createdAtMs),
            )
        },
        confirmText = stringResource(R.string.action_restore),
        dismissText = stringResource(R.string.action_cancel),
        onConfirm = {
            restoreTarget?.let { onRestoreSnapshot(it.id) }
            showRestoreConfirm = false
        },
    )

    IrisDialogContainer(
        visible = showDiffRestoreDialog && pendingRestoreDiff != null && pendingRestoreRawJson != null,
        onDismissRequest = { showDiffRestoreDialog = false },
    ) {
        val diff = pendingRestoreDiff
        val raw = pendingRestoreRawJson
        if (diff != null && raw != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(spacing.lg),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                IrisText(
                    text = stringResource(R.string.dialog_restore_diff_title),
                    style = IrisDesign.type.titleMedium,
                    textAlign = TextAlign.Center,
                )
                IrisText(
                    text = stringResource(R.string.dialog_restore_diff_subtitle),
                    style = IrisDesign.type.bodySmall,
                    color = colors.contentSecondary,
                    textAlign = TextAlign.Center,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    DiffStatCell(
                        label = stringResource(R.string.dialog_restore_diff_added),
                        value = "+${diff.added}",
                        accentColor = semantic.success,
                        modifier = Modifier.weight(1f),
                    )
                    DiffStatCell(
                        label = stringResource(R.string.dialog_restore_diff_updated),
                        value = "~${diff.updated}",
                        accentColor = semantic.warning,
                        modifier = Modifier.weight(1f),
                    )
                    DiffStatCell(
                        label = stringResource(R.string.dialog_restore_diff_unchanged),
                        value = "=${diff.unchanged}",
                        accentColor = colors.contentSecondary,
                        modifier = Modifier.weight(1f),
                    )
                }
                IrisText(
                    text = stringResource(
                        R.string.dialog_restore_diff_detail,
                        diff.presetsAdded,
                        diff.presetsUpdated,
                        diff.presetsUnchanged,
                        diff.stepsAdded,
                        diff.stepsUpdated,
                        diff.runsAdded,
                    ),
                    style = IrisDesign.type.numericCaption,
                    color = colors.contentSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(spacing.xxs))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    IrisSecondaryButton(
                        text = stringResource(R.string.dialog_restore_overwrite),
                        onClick = {
                            showDiffRestoreDialog = false
                            scope.launch {
                                onRestoreBackupJson(raw, RestoreMode.OVERWRITE)
                                    .onSuccess { onFeedback(context.getString(R.string.toast_backup_overwritten)) }
                                    .onFailure { err ->
                                        onFeedback(context.getString(R.string.toast_import_failed, err.message ?: ""))
                                    }
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                    IrisPrimaryButton(
                        text = stringResource(R.string.dialog_restore_merge),
                        onClick = {
                            showDiffRestoreDialog = false
                            scope.launch {
                                onRestoreBackupJson(raw, RestoreMode.MERGE)
                                    .onSuccess { onFeedback(context.getString(R.string.toast_backup_merged)) }
                                    .onFailure { err ->
                                        onFeedback(context.getString(R.string.toast_import_failed, err.message ?: ""))
                                    }
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                IrisTextButton(
                    text = stringResource(R.string.action_cancel),
                    onClick = { showDiffRestoreDialog = false },
                    color = colors.contentSecondary,
                )
            }
        }
    }

    IrisDialog(
        visible = showResetConfirm,
        onDismissRequest = { showResetConfirm = false },
        title = stringResource(R.string.dialog_reset_title),
        message = stringResource(R.string.dialog_reset_message),
        confirmText = stringResource(R.string.action_reset),
        dismissText = stringResource(R.string.action_cancel),
        destructive = true,
        onConfirm = {
            showResetConfirm = false
            onResetAllData()
        },
    )
}

@Composable
private fun DiffStatCell(
    label: String,
    value: String,
    accentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    val colors = IrisTheme.colors
    val spacing = IrisDesign.spacing
    Column(
        modifier = modifier
            .clip(IrisDesign.shapes.sm)
            .background(colors.surfaceVariant)
            .padding(horizontal = spacing.sm, vertical = spacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        IrisText(text = label, style = IrisDesign.type.caption, color = colors.contentSecondary, maxLines = 1)
        IrisText(text = value, style = IrisDesign.type.numericHeadline, color = accentColor, maxLines = 1)
    }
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
