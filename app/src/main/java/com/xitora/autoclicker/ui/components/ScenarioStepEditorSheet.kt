package com.xitora.autoclicker.ui.components

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xitora.autoclicker.R
import com.xitora.autoclicker.domain.ClickEngineCalculator
import com.xitora.autoclicker.model.MultiImageLogic
import com.xitora.autoclicker.model.ScenarioStep
import com.xitora.autoclicker.model.ScenarioStepType
import com.xitora.autoclicker.model.ScrollDirection
import com.xitora.autoclicker.model.TimeUnitOption
import com.xitora.autoclicker.service.AutoClickAccessibilityService
import com.xitora.autoclicker.service.ScreenDetector
import com.xitora.autoclicker.ui.icons.SolarIcons
import com.xitora.autoclicker.ui.theme.iris.IrisContainerCard
import com.xitora.autoclicker.ui.theme.iris.IrisDesign
import com.xitora.autoclicker.ui.theme.iris.IrisHairlineGroup
import com.xitora.autoclicker.ui.theme.iris.localizedLabel
import dev.irisui.buttons.IconButtonStyle
import dev.irisui.buttons.IrisIconButton
import dev.irisui.buttons.IrisPrimaryButton
import dev.irisui.buttons.IrisSecondaryButton
import dev.irisui.content.IrisListItem
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.inputs.IrisSlider
import dev.irisui.inputs.IrisSwitch
import dev.irisui.inputs.IrisTextField
import dev.irisui.navigation.IrisChip
import dev.irisui.navigation.IrisChipRow
import dev.irisui.navigation.IrisSegmentedTabs
import dev.irisui.popups.IrisBottomSheet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

private fun decomposeMsToUnit(ms: Long): Pair<Long, TimeUnitOption> {
    val safe = ms.coerceAtLeast(0L)
    return when {
        safe == 0L -> 0L to TimeUnitOption.MS
        safe % 3_600_000L == 0L -> (safe / 3_600_000L) to TimeUnitOption.HOUR
        safe % 60_000L == 0L -> (safe / 60_000L) to TimeUnitOption.MIN
        safe % 1_000L == 0L -> (safe / 1_000L) to TimeUnitOption.SEC
        else -> safe to TimeUnitOption.MS
    }
}

/**
 * Full-featured Iris bottom sheet for editing every field of a [ScenarioStep] in-app:
 * title, COLOR_MATCH eyedropper + tolerance slider, DELAY_RANDOM min/max with unit selector,
 * multi-image templates + OR/AND logic + safe gallery import (orphan-cleaned on cancel),
 * invert condition, similarity slider, detect timeout, and branch jump targets.
 */
@Composable
fun ScenarioStepEditorSheet(
    visible: Boolean,
    step: ScenarioStep?,
    allSteps: List<ScenarioStep>,
    onDismiss: () -> Unit,
    onSave: (ScenarioStep) -> Unit,
    onFeedback: (String) -> Unit,
) {
    IrisBottomSheet(
        visible = visible && step != null,
        onDismissRequest = onDismiss,
        showHandle = true,
    ) {
        if (step != null) {
            ScenarioStepEditorSheetBody(
                step = step,
                allSteps = allSteps,
                onDismiss = onDismiss,
                onSave = onSave,
                onFeedback = onFeedback,
            )
        }
    }
}

@Composable
private fun ScenarioStepEditorSheetBody(
    step: ScenarioStep,
    allSteps: List<ScenarioStep>,
    onDismiss: () -> Unit,
    onSave: (ScenarioStep) -> Unit,
    onFeedback: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = IrisTheme.colors
    val surfaces = IrisDesign.surfaces
    val spacing = IrisDesign.spacing

    var title by remember(step.id) { mutableStateOf(step.title) }
    var enabled by remember(step.id) { mutableStateOf(step.enabled) }
    var targetImagePath by remember(step.id) { mutableStateOf(step.targetImagePath) }
    val extraImagePaths = remember(step.id) { mutableStateListOf<String>().apply { addAll(step.extraImagePaths) } }
    val importedInSession = remember(step.id) { mutableListOf<String>() }
    var savedInSession by remember(step.id) { mutableStateOf(false) }
    var matchLogic by remember(step.id) { mutableStateOf(step.matchLogic) }
    var invertCondition by remember(step.id) { mutableStateOf(step.invertCondition) }
    var similarity by remember(step.id) { mutableIntStateOf(step.imageSimilarityPercent.coerceIn(50, 99)) }
    var targetColorHex by remember(step.id) { mutableStateOf(step.targetColorHex) }
    var colorTolerance by remember(step.id) { mutableIntStateOf(step.colorTolerance.coerceIn(2, 100)) }
    var onMatchJumpOrder by remember(step.id) { mutableStateOf(step.onMatchJumpOrder) }
    var onTimeoutJumpOrder by remember(step.id) { mutableStateOf(step.onTimeoutJumpOrder) }

    val (initMinVal, initMinUnit) = remember(step.id) { decomposeMsToUnit(step.delayMinMs) }
    var delayMinStr by remember(step.id) { mutableStateOf(initMinVal.coerceAtLeast(1L).toString()) }
    var delayMinUnit by remember(step.id) { mutableStateOf(initMinUnit) }

    val (initMaxVal, initMaxUnit) = remember(step.id) { decomposeMsToUnit(step.delayMaxMs) }
    var delayMaxStr by remember(step.id) { mutableStateOf(initMaxVal.coerceAtLeast(1L).toString()) }
    var delayMaxUnit by remember(step.id) { mutableStateOf(initMaxUnit) }

    val (initTimeoutVal, initTimeoutUnit) = remember(step.id) { decomposeMsToUnit(step.detectTimeoutMs) }
    var timeoutStr by remember(step.id) { mutableStateOf(initTimeoutVal.toString()) }
    var timeoutUnit by remember(step.id) { mutableStateOf(initTimeoutUnit) }

    var repeatIntervalStr by remember(step.id) { mutableStateOf(step.repeatIntervalMs.toString()) }
    var tapDurationStr by remember(step.id) { mutableStateOf(step.tapDurationMs.toString()) }
    var postDelayStr by remember(step.id) { mutableStateOf(step.postDelayMs.toString()) }
    var scrollDirection by remember(step.id) { mutableStateOf(step.scrollDirection) }
    var scrollDistanceStr by remember(step.id) { mutableStateOf(step.scrollDistanceDp.toString()) }
    var scrollDurationStr by remember(step.id) { mutableStateOf(step.scrollDurationMs.toString()) }

    var importTargetIsPrimary by remember { mutableStateOf(true) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val savedPath = withContext(Dispatchers.IO) {
                ScreenDetector.saveTemplateImageFromUri(context, uri)
            }
            if (savedPath == null) {
                onFeedback(context.getString(R.string.scenario_images_import_failed))
                return@launch
            }
            importedInSession.add(savedPath)
            if (importTargetIsPrimary || targetImagePath.isNullOrBlank()) {
                targetImagePath = savedPath
            } else {
                extraImagePaths.add(savedPath)
            }
        }
    }

    fun cleanupUnsavedImports(keptPaths: Set<String>) {
        val orphans = importedInSession.filterNot { it in keptPaths }
        if (orphans.isEmpty()) return
        importedInSession.clear()
        kotlin.concurrent.thread(isDaemon = true, name = "tpl-orphan-cleanup") {
            orphans.forEach { path -> runCatching { File(path).delete() } }
        }
    }

    DisposableEffect(step.id) {
        onDispose {
            if (!savedInSession) {
                cleanupUnsavedImports(emptySet())
            }
        }
    }

    val isImageStep = step.type == ScenarioStepType.REPEAT_UNTIL_DETECT ||
        step.type == ScenarioStepType.WAIT_FOR_IMAGE ||
        step.type == ScenarioStepType.TAP_DETECTED_IMAGE
    val isDetectStep = isImageStep || step.type == ScenarioStepType.COLOR_MATCH

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.lg, vertical = spacing.sm),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            IrisText(
                text = "#${step.order} ${step.type.localizedLabel()}",
                style = IrisDesign.type.titleLarge,
            )
            IrisText(
                text = "(${step.xPx.toInt()}, ${step.yPx.toInt()})",
                style = IrisDesign.type.numericCaption,
                color = colors.contentTertiary,
            )
        }

        IrisTextField(
            value = title,
            onValueChange = { title = it },
            label = stringResource(R.string.scenario_step_title_label),
            placeholder = stringResource(R.string.scenario_step_title_placeholder),
        )

        IrisHairlineGroup(containerColor = surfaces.surfaceElevated, showShadow = false) {
            item {
                IrisListItem(
                    headline = stringResource(R.string.scenario_step_enabled),
                    trailing = {
                        IrisSwitch(checked = enabled, onCheckedChange = { enabled = it })
                    },
                )
            }
        }

        // Image template section
        if (isImageStep) {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                IrisText(
                    text = stringResource(R.string.scenario_images_section),
                    style = IrisDesign.type.sectionHeader,
                    color = colors.contentSecondary,
                )

                val allImages = buildList {
                    targetImagePath?.takeIf { it.isNotBlank() }?.let { add(true to it) }
                    extraImagePaths.forEach { add(false to it) }
                }

                if (allImages.isEmpty()) {
                    IrisContainerCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = surfaces.surfaceElevated,
                        showShadow = false,
                        contentPadding = PaddingValues(spacing.md),
                    ) {
                        IrisText(
                            text = stringResource(R.string.scenario_images_empty),
                            style = IrisDesign.type.bodySmall,
                            color = colors.contentSecondary,
                        )
                    }
                } else {
                    val extraIndexOffset = if (targetImagePath.isNullOrBlank()) 1 else 0
                    allImages.forEachIndexed { idx, (isPrimary, path) ->
                        TemplateImageRow(
                            badge = if (isPrimary) {
                                stringResource(R.string.scenario_images_primary)
                            } else {
                                stringResource(R.string.scenario_images_extra, idx + extraIndexOffset)
                            },
                            path = path,
                            onRemove = {
                                if (isPrimary) {
                                    targetImagePath = extraImagePaths.removeFirstOrNull()
                                } else {
                                    extraImagePaths.remove(path)
                                }
                            },
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    IrisCompactButton(
                        text = stringResource(R.string.scenario_images_pick_gallery),
                        leadingIcon = SolarIcons.ImageCard,
                        isPrimary = targetImagePath.isNullOrBlank(),
                        onClick = {
                            importTargetIsPrimary = true
                            imagePickerLauncher.launch("image/*")
                        },
                        modifier = Modifier.weight(1f).height(42.dp),
                    )
                    if (!targetImagePath.isNullOrBlank()) {
                        IrisCompactButton(
                            text = stringResource(R.string.scenario_images_add_extra),
                            leadingIcon = SolarIcons.Plus,
                            onClick = {
                                importTargetIsPrimary = false
                                imagePickerLauncher.launch("image/*")
                            },
                            modifier = Modifier.weight(1f).height(42.dp),
                        )
                    }
                }

                Spacer(Modifier.height(spacing.xxs))
                IrisText(
                    text = stringResource(R.string.scenario_images_match_logic),
                    style = IrisDesign.type.sectionHeader,
                    color = colors.contentSecondary,
                )
                IrisSegmentedTabs(
                    options = listOf(
                        stringResource(R.string.scenario_images_logic_or),
                        stringResource(R.string.scenario_images_logic_and),
                    ),
                    selectedIndex = if (matchLogic == MultiImageLogic.ANY) 0 else 1,
                    onSelectedChange = { idx ->
                        matchLogic = if (idx == 0) MultiImageLogic.ANY else MultiImageLogic.ALL
                    },
                )

                Spacer(Modifier.height(spacing.xxs))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IrisText(
                        text = stringResource(R.string.scenario_similarity_label, similarity),
                        style = IrisDesign.type.body,
                    )
                    IrisText(
                        text = "${similarity}%",
                        style = IrisDesign.type.numericBodySmall,
                        color = colors.accentText,
                    )
                }
                IrisSlider(
                    value = similarity.toFloat(),
                    onValueChange = { similarity = it.roundToInt().coerceIn(50, 99) },
                    valueRange = 50f..99f,
                )
            }
        }

        // COLOR_MATCH section
        if (step.type == ScenarioStepType.COLOR_MATCH) {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                IrisText(
                    text = stringResource(R.string.scenario_color_section),
                    style = IrisDesign.type.sectionHeader,
                    color = colors.contentSecondary,
                )
                IrisContainerCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = surfaces.surfaceElevated,
                    showShadow = false,
                    contentPadding = PaddingValues(spacing.sm),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        val swatchColor = targetColorHex?.let { Color((it and 0xFFFFFFFFL).toInt()) }
                            ?: colors.surfaceVariant
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(IrisDesign.shapes.xs)
                                .background(swatchColor)
                                .border(1.dp, surfaces.hairlineStrong, IrisDesign.shapes.xs),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            IrisText(
                                text = targetColorHex?.let { hex ->
                                    String.format(Locale.US, "#%06X", (hex and 0xFFFFFFL).toInt())
                                } ?: stringResource(R.string.scenario_color_unset),
                                style = IrisDesign.type.numericHeadline,
                            )
                            IrisText(
                                text = stringResource(R.string.scenario_color_tolerance, colorTolerance),
                                style = IrisDesign.type.caption,
                                color = colors.contentSecondary,
                            )
                        }
                    }
                }
                IrisSecondaryButton(
                    text = stringResource(R.string.scenario_color_eyedropper),
                    onClick = {
                        val service = AutoClickAccessibilityService.instance
                        if (service == null) {
                            onFeedback(context.getString(R.string.scenario_color_service_required))
                            return@IrisSecondaryButton
                        }
                        scope.launch {
                            val sampled = service.sampleLiveColorAt(step.xPx, step.yPx)
                            if (sampled != null) {
                                targetColorHex = sampled
                                val rgb = String.format(Locale.US, "#%06X", (sampled and 0xFFFFFFL).toInt())
                                onFeedback(rgb)
                            } else {
                                onFeedback(context.getString(R.string.scenario_color_service_required))
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IrisText(
                        text = stringResource(R.string.scenario_color_tolerance, colorTolerance),
                        style = IrisDesign.type.body,
                    )
                    IrisText(
                        text = "±$colorTolerance",
                        style = IrisDesign.type.numericBodySmall,
                        color = colors.accentText,
                    )
                }
                IrisSlider(
                    value = colorTolerance.toFloat(),
                    onValueChange = { colorTolerance = it.roundToInt().coerceIn(2, 100) },
                    valueRange = 2f..100f,
                )
            }
        }

        // DELAY_RANDOM section
        if (step.type == ScenarioStepType.DELAY_RANDOM) {
            TimingValueWithUnitRow(
                label = stringResource(R.string.scenario_delay_min),
                value = delayMinStr,
                onValueChange = { delayMinStr = it.filter(Char::isDigit) },
                selectedUnit = delayMinUnit,
                onUnitSelected = { delayMinUnit = it },
            )
            TimingValueWithUnitRow(
                label = stringResource(R.string.scenario_delay_max),
                value = delayMaxStr,
                onValueChange = { delayMaxStr = it.filter(Char::isDigit) },
                selectedUnit = delayMaxUnit,
                onUnitSelected = { delayMaxUnit = it },
            )
        }

        // REPEAT_UNTIL_DETECT interval
        if (isImageStep) {
            IrisTextField(
                value = repeatIntervalStr,
                onValueChange = { repeatIntervalStr = it.filter(Char::isDigit) },
                label = "${stringResource(R.string.scenario_repeat_interval)} (ms)",
                placeholder = "120",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        }

        // Tap / long press duration
        if (step.type == ScenarioStepType.SINGLE_TAP || step.type == ScenarioStepType.LONG_PRESS) {
            IrisTextField(
                value = tapDurationStr,
                onValueChange = { tapDurationStr = it.filter(Char::isDigit) },
                label = "${stringResource(R.string.scenario_tap_duration)} (ms)",
                placeholder = "40",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        }

        // Scroll settings
        if (step.type == ScenarioStepType.SCROLL) {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                IrisText(
                    text = stringResource(R.string.scenario_scroll_section),
                    style = IrisDesign.type.sectionHeader,
                    color = colors.contentSecondary,
                )
                IrisChipRow(contentPadding = PaddingValues(0.dp)) {
                    ScrollDirection.entries.forEach { dir ->
                        item {
                            IrisChip(
                                text = "${dir.arrowSymbol} ${dir.localizedLabel()}",
                                selected = scrollDirection == dir,
                                onClick = { scrollDirection = dir },
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    IrisTextField(
                        value = scrollDistanceStr,
                        onValueChange = { scrollDistanceStr = it.filter(Char::isDigit) },
                        label = stringResource(R.string.scenario_scroll_distance),
                        placeholder = "340",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    IrisTextField(
                        value = scrollDurationStr,
                        onValueChange = { scrollDurationStr = it.filter(Char::isDigit) },
                        label = stringResource(R.string.scenario_scroll_duration),
                        placeholder = "360",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Common detect options: invert, timeout, branch jump
        if (isDetectStep) {
            IrisHairlineGroup(containerColor = surfaces.surfaceElevated, showShadow = false) {
                item {
                    IrisListItem(
                        headline = stringResource(R.string.scenario_invert_condition),
                        supporting = stringResource(R.string.scenario_invert_condition_desc),
                        trailing = {
                            IrisSwitch(checked = invertCondition, onCheckedChange = { invertCondition = it })
                        },
                    )
                }
            }

            TimingValueWithUnitRow(
                label = stringResource(R.string.scenario_timeout_label),
                value = timeoutStr,
                onValueChange = { timeoutStr = it.filter(Char::isDigit) },
                selectedUnit = timeoutUnit,
                onUnitSelected = { timeoutUnit = it },
                allowZero = true,
            )

            Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                IrisText(
                    text = stringResource(R.string.scenario_branch_section),
                    style = IrisDesign.type.sectionHeader,
                    color = colors.contentSecondary,
                )
                IrisText(
                    text = stringResource(R.string.scenario_branch_match),
                    style = IrisDesign.type.caption,
                    color = colors.contentTertiary,
                )
                JumpTargetChipRow(
                    selectedOrder = onMatchJumpOrder,
                    allSteps = allSteps,
                    onSelect = { onMatchJumpOrder = it },
                )
                Spacer(Modifier.height(spacing.xxs))
                IrisText(
                    text = stringResource(R.string.scenario_branch_timeout),
                    style = IrisDesign.type.caption,
                    color = colors.contentTertiary,
                )
                JumpTargetChipRow(
                    selectedOrder = onTimeoutJumpOrder,
                    allSteps = allSteps,
                    onSelect = { onTimeoutJumpOrder = it },
                )
            }
        }

        if (step.type != ScenarioStepType.DELAY_RANDOM) {
            IrisTextField(
                value = postDelayStr,
                onValueChange = { postDelayStr = it.filter(Char::isDigit) },
                label = "${stringResource(R.string.scenario_post_delay)} (ms)",
                placeholder = "450",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            IrisSecondaryButton(
                text = stringResource(R.string.action_cancel),
                onClick = {
                    cleanupUnsavedImports(emptySet())
                    onDismiss()
                },
                modifier = Modifier.weight(1f),
            )
            IrisPrimaryButton(
                text = stringResource(R.string.action_save),
                onClick = {
                    val (parsedMinVal, parsedMinUnit) = ClickEngineCalculator.parseTimingValuePreservingUnit(
                        rawText = delayMinStr,
                        selectedUnit = delayMinUnit,
                        originalValue = initMinVal.coerceAtLeast(1L),
                        originalUnit = initMinUnit,
                    )
                    val (parsedMaxVal, parsedMaxUnit) = ClickEngineCalculator.parseTimingValuePreservingUnit(
                        rawText = delayMaxStr,
                        selectedUnit = delayMaxUnit,
                        originalValue = initMaxVal.coerceAtLeast(1L),
                        originalUnit = initMaxUnit,
                    )
                    val resolvedMinMs = ClickEngineCalculator.toMillis(parsedMinVal, parsedMinUnit).coerceAtLeast(50L)
                    val resolvedMaxMs = ClickEngineCalculator.toMillis(parsedMaxVal, parsedMaxUnit).coerceAtLeast(resolvedMinMs)

                    val rawTimeout = timeoutStr.trim().toLongOrNull()
                    val resolvedTimeoutMs = when {
                        rawTimeout == null -> step.detectTimeoutMs
                        rawTimeout <= 0L -> 0L
                        else -> ClickEngineCalculator.toMillis(rawTimeout, timeoutUnit)
                    }

                    val keptPaths = buildSet {
                        targetImagePath?.let(::add)
                        addAll(extraImagePaths)
                    }
                    savedInSession = true
                    cleanupUnsavedImports(keptPaths)

                    val updated = step.copy(
                        title = title.trim().ifBlank { step.title },
                        enabled = enabled,
                        targetImagePath = targetImagePath,
                        extraImagePaths = extraImagePaths.toList(),
                        matchLogic = matchLogic,
                        invertCondition = invertCondition,
                        imageSimilarityPercent = similarity.coerceIn(50, 99),
                        targetColorHex = targetColorHex,
                        colorTolerance = colorTolerance.coerceIn(2, 100),
                        delayMinMs = resolvedMinMs,
                        delayMaxMs = resolvedMaxMs,
                        detectTimeoutMs = resolvedTimeoutMs,
                        onMatchJumpOrder = onMatchJumpOrder,
                        onTimeoutJumpOrder = onTimeoutJumpOrder,
                        repeatIntervalMs = (repeatIntervalStr.trim().toLongOrNull() ?: step.repeatIntervalMs).coerceAtLeast(20L),
                        tapDurationMs = (tapDurationStr.trim().toLongOrNull() ?: step.tapDurationMs).coerceIn(10L, 60_000L),
                        scrollDirection = scrollDirection,
                        scrollDistanceDp = (scrollDistanceStr.trim().toIntOrNull() ?: step.scrollDistanceDp).coerceIn(80, 1200),
                        scrollDurationMs = (scrollDurationStr.trim().toLongOrNull() ?: step.scrollDurationMs).coerceIn(80L, 5_000L),
                        postDelayMs = (postDelayStr.trim().toLongOrNull() ?: step.postDelayMs).coerceAtLeast(20L),
                    )
                    onSave(updated)
                },
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(spacing.xs))
    }
}

@Composable
private fun TimingValueWithUnitRow(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    selectedUnit: TimeUnitOption,
    onUnitSelected: (TimeUnitOption) -> Unit,
    allowZero: Boolean = false,
) {
    val spacing = IrisDesign.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        IrisTextField(
            value = value,
            onValueChange = onValueChange,
            label = label,
            placeholder = if (allowZero) "0" else "300",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        IrisChipRow(contentPadding = PaddingValues(0.dp)) {
            TimeUnitOption.entries.forEach { unit ->
                item {
                    val unitLabel = when (unit) {
                        TimeUnitOption.MS -> stringResource(R.string.overlay_unit_ms)
                        TimeUnitOption.SEC -> stringResource(R.string.overlay_unit_sec)
                        TimeUnitOption.MIN -> stringResource(R.string.overlay_unit_min)
                        TimeUnitOption.HOUR -> stringResource(R.string.overlay_unit_hour)
                    }
                    IrisChip(
                        text = unitLabel,
                        selected = unit == selectedUnit,
                        onClick = { onUnitSelected(unit) },
                    )
                }
            }
        }
    }
}

@Composable
private fun JumpTargetChipRow(
    selectedOrder: Int?,
    allSteps: List<ScenarioStep>,
    onSelect: (Int?) -> Unit,
) {
    IrisChipRow(contentPadding = PaddingValues(0.dp)) {
        item {
            IrisChip(
                text = stringResource(R.string.scenario_branch_next),
                selected = selectedOrder == null,
                onClick = { onSelect(null) },
            )
        }
        allSteps.forEach { targetStep ->
            item {
                IrisChip(
                    text = stringResource(R.string.scenario_branch_step, targetStep.order),
                    selected = selectedOrder == targetStep.order,
                    onClick = { onSelect(targetStep.order) },
                )
            }
        }
    }
}

@Composable
private fun TemplateImageRow(
    badge: String,
    path: String,
    onRemove: () -> Unit,
) {
    val colors = IrisTheme.colors
    val surfaces = IrisDesign.surfaces
    val spacing = IrisDesign.spacing
    var thumb by remember(path) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(path) {
        thumb = withContext(Dispatchers.IO) {
            runCatching {
                val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                BitmapFactory.decodeFile(path, opts)?.asImageBitmap()
            }.getOrNull()
        }
    }

    IrisContainerCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = surfaces.surfaceElevated,
        showShadow = false,
        contentPadding = PaddingValues(horizontal = spacing.sm, vertical = spacing.xs),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(IrisDesign.shapes.xs)
                    .background(colors.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                if (thumb != null) {
                    Image(
                        bitmap = thumb!!,
                        contentDescription = badge,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(44.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                IrisText(
                    text = badge,
                    style = IrisDesign.type.caption,
                    color = colors.accentText,
                )
                IrisText(
                    text = File(path).name,
                    style = IrisDesign.type.bodySmall,
                    color = colors.contentSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IrisIconButton(
                icon = SolarIcons.Trash,
                onClick = onRemove,
                contentDescription = stringResource(R.string.action_delete),
                style = IconButtonStyle.Plain,
                size = 44.dp,
                tint = colors.contentTertiary,
            )
        }
    }
}
