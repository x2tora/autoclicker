package com.xitora.autoclicker.data

import android.content.Context
import android.provider.Settings
import android.text.TextUtils
import com.xitora.autoclicker.domain.ClickEngineCalculator
import com.xitora.autoclicker.domain.ReportCalculator
import com.xitora.autoclicker.model.*
import com.xitora.autoclicker.service.AutoClickAccessibilityService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Process-wide singleton holder shared cleanly between UI ViewModel and [AutoClickAccessibilityService].
 * Backed by ACID SQLite DB with rolling 7-slot automatic local snapshots.
 */
class AutoClickerStateHolder private constructor(context: Context) {
    private val appContext = context.applicationContext
    private val repository = AutoClickerRepository(appContext)
    private val stateCommitLock = Any()
    private val loadLock = Any()
    @Volatile
    private var mutatedBeforeLoad = false
    private val dbWriteQueue = Channel<() -> Unit>(Channel.UNLIMITED)
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _isLoaded = MutableStateFlow(false)
    val isLoaded: StateFlow<Boolean> = _isLoaded.asStateFlow()

    private val _state = MutableStateFlow(AutoClickerDataState())
    val state: StateFlow<AutoClickerDataState> = _state.asStateFlow()

    private val _executionRuns = MutableStateFlow<List<ExecutionRunRecord>>(emptyList())
    val executionRuns: StateFlow<List<ExecutionRunRecord>> = _executionRuns.asStateFlow()

    private val _snapshots = MutableStateFlow<List<BackupSnapshotMeta>>(emptyList())
    val snapshots: StateFlow<List<BackupSnapshotMeta>> = _snapshots.asStateFlow()

    private val _existingTemplatePaths = MutableStateFlow<Set<String>>(emptySet())
    val existingTemplatePaths: StateFlow<Set<String>> = _existingTemplatePaths.asStateFlow()

    private val _runtime = MutableStateFlow(
        OverlayRuntimeState(isAccessibilityEnabled = checkAccessibilityServiceEnabled())
    )
    val runtime: StateFlow<OverlayRuntimeState> = _runtime.asStateFlow()

    init {
        ioScope.launch {
            for (task in dbWriteQueue) {
                runCatching(task)
            }
        }
        ioScope.launch {
            loadFromDbInternal(force = false)
        }
    }

    private fun enqueueDbWrite(task: () -> Unit) {
        dbWriteQueue.trySend(task)
    }

    /**
     * Synchronous cold-start loader for standalone AccessibilityService initialization.
     * Safe and idempotent when called after or alongside the background initial load.
     */
    fun loadSync() {
        if (_isLoaded.value) return
        loadFromDbInternal(force = false)
    }

    private fun loadFromDbInternal(force: Boolean) {
        synchronized(loadLock) {
            if (!force && _isLoaded.value) return
            val loadedState = repository.loadState()
            val loadedRuns = repository.loadExecutionRuns()
            val loadedSnapshots = repository.listSnapshots()
            val loadedTemplates = repository.findExistingTemplatePaths(loadedState)
            synchronized(stateCommitLock) {
                if (force || !mutatedBeforeLoad) {
                    _state.value = loadedState
                    _existingTemplatePaths.value = loadedTemplates
                }
                _executionRuns.value = loadedRuns
                _snapshots.value = loadedSnapshots
                _isLoaded.value = true
            }
        }
    }

    fun refreshAllFromDb() {
        refreshAccessibilityStatus()
        ioScope.launch {
            loadFromDbInternal(force = true)
        }
    }

    fun refreshAccessibilityStatus(): Boolean {
        val enabled = AutoClickAccessibilityService.instance != null || checkAccessibilityServiceEnabled()
        _runtime.update { it.copy(isAccessibilityEnabled = enabled) }
        return enabled
    }

    fun checkAccessibilityServiceEnabled(): Boolean {
        if (AutoClickAccessibilityService.instance != null) return true
        val expectedComponent = "${appContext.packageName}/${AutoClickAccessibilityService::class.java.name}"
        val enabledFlag = runCatching {
            Settings.Secure.getInt(appContext.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 0)
        }.getOrDefault(0)
        if (enabledFlag != 1) return false

        val settingValue = runCatching {
            Settings.Secure.getString(
                appContext.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            )
        }.getOrNull() ?: return false

        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(settingValue)
        while (splitter.hasNext()) {
            val serviceStr = splitter.next()
            if (serviceStr.equals(expectedComponent, ignoreCase = true) ||
                serviceStr.equals("${appContext.packageName}/.service.AutoClickAccessibilityService", ignoreCase = true)
            ) {
                return true
            }
        }
        return false
    }

    private fun commit(
        snapshotReason: String? = null,
        persist: (AutoClickerDataState) -> Unit = { repository.saveState(it) },
        cleanupTemplates: Boolean = false,
        refreshTemplatePaths: Boolean = cleanupTemplates,
        transform: (AutoClickerDataState) -> AutoClickerDataState
    ) {
        synchronized(stateCommitLock) {
            if (!_isLoaded.value) mutatedBeforeLoad = true
            val next = transform(_state.value)
            _state.value = next
            enqueueDbWrite {
                persist(next)
                if (snapshotReason != null) {
                    repository.createSnapshot(next, snapshotReason)
                    _snapshots.value = repository.listSnapshots()
                }
                if (cleanupTemplates) {
                    repository.cleanupOrphanedTemplateFiles(next)
                }
                if (refreshTemplatePaths) {
                    _existingTemplatePaths.value = repository.findExistingTemplatePaths(next)
                }
            }
        }
    }

    fun updateSingleConfig(config: ClickTimingConfig) {
        commit(persist = { repository.saveSingleConfigAndTarget(it.singleConfig, it.singleTarget) }) { s ->
            s.copy(
                singleConfig = config,
                singleTarget = s.singleTarget.copy(
                    intervalValue = config.intervalValue,
                    intervalUnit = config.intervalUnit,
                    durationValue = config.durationValue,
                    durationUnit = config.durationUnit,
                    antiBotRandomEnabled = config.antiBotRandomEnabled,
                    randomRadiusDp = config.randomRadiusDp
                )
            )
        }
        AutoClickAccessibilityService.instance?.syncFromState()
    }

    fun updateSingleTargetPosition(xPx: Float, yPx: Float) {
        commit(persist = { repository.saveSingleTarget(it.singleTarget) }) { s ->
            s.copy(singleTarget = s.singleTarget.copy(xPx = xPx, yPx = yPx))
        }
    }

    fun updateMultiConfig(config: ClickTimingConfig, syncToTargets: Boolean = true) {
        commit(persist = { repository.saveMultiConfigAndTargets(it.multiConfig, it.multiTargets) }) { s ->
            val updatedTargets = if (syncToTargets) {
                s.multiTargets.map { pt ->
                    pt.copy(
                        intervalValue = config.intervalValue,
                        intervalUnit = config.intervalUnit,
                        durationValue = config.durationValue,
                        durationUnit = config.durationUnit,
                        antiBotRandomEnabled = config.antiBotRandomEnabled,
                        randomRadiusDp = config.randomRadiusDp
                    )
                }
            } else {
                s.multiTargets
            }
            s.copy(multiConfig = config, multiTargets = updatedTargets)
        }
        AutoClickAccessibilityService.instance?.syncFromState()
    }

    fun addMultiTarget(xPx: Float? = null, yPx: Float? = null): TargetPoint {
        var added: TargetPoint? = null
        commit(persist = { repository.saveMultiTargets(it.multiTargets) }) { s ->
            val cfg = s.multiConfig
            val prev = s.multiTargets.lastOrNull()
            val defaultX = xPx ?: ((prev?.xPx ?: 420f) + 90f).coerceAtMost(960f)
            val defaultY = yPx ?: ((prev?.yPx ?: 980f) + 110f).coerceAtMost(1850f)
            val newPt = TargetPoint(
                id = UUID.randomUUID().toString(),
                order = s.multiTargets.size + 1,
                xPx = defaultX,
                yPx = defaultY,
                intervalValue = cfg.intervalValue,
                intervalUnit = cfg.intervalUnit,
                durationValue = cfg.durationValue,
                durationUnit = cfg.durationUnit,
                antiBotRandomEnabled = cfg.antiBotRandomEnabled,
                randomRadiusDp = cfg.randomRadiusDp
            )
            added = newPt
            s.copy(multiTargets = ClickEngineCalculator.reindexTargets(s.multiTargets + newPt))
        }
        AutoClickAccessibilityService.instance?.syncFromState()
        return added!!
    }

    fun removeLastMultiTarget(): Boolean {
        var removed = false
        commit(persist = { repository.saveMultiTargets(it.multiTargets) }) { s ->
            if (s.multiTargets.size <= 1) return@commit s
            removed = true
            s.copy(multiTargets = ClickEngineCalculator.reindexTargets(s.multiTargets.dropLast(1)))
        }
        if (removed) AutoClickAccessibilityService.instance?.syncFromState()
        return removed
    }

    fun removeMultiTargetById(targetId: String): Boolean {
        var removed = false
        commit(persist = { repository.saveMultiTargets(it.multiTargets) }) { s ->
            if (s.multiTargets.size <= 1) return@commit s
            val filtered = s.multiTargets.filterNot { it.id == targetId }
            if (filtered.size == s.multiTargets.size) return@commit s
            removed = true
            s.copy(multiTargets = ClickEngineCalculator.reindexTargets(filtered))
        }
        if (removed) AutoClickAccessibilityService.instance?.syncFromState()
        return removed
    }

    fun updateMultiTarget(target: TargetPoint) {
        commit(persist = { repository.saveMultiTargets(it.multiTargets) }) { s ->
            val updated = s.multiTargets.map { if (it.id == target.id) target else it }
            s.copy(multiTargets = ClickEngineCalculator.reindexTargets(updated))
        }
        AutoClickAccessibilityService.instance?.syncFromState()
    }

    fun updateMultiTargetPosition(targetId: String, xPx: Float, yPx: Float) {
        commit(persist = { repository.saveMultiTargets(it.multiTargets) }) { s ->
            val updated = s.multiTargets.map {
                if (it.id == targetId) it.copy(xPx = xPx, yPx = yPx) else it
            }
            s.copy(multiTargets = updated)
        }
    }

    fun savePreset(
        name: String,
        mode: ClickMode,
        customTiming: ClickTimingConfig? = null,
        tags: List<String> = emptyList()
    ): ClickPreset {
        val current = _state.value
        val newId = UUID.randomUUID().toString()
        val cleanedTags = tags.map { it.trim().removePrefix("#") }.filter { it.isNotEmpty() }.distinct()
        val preset = when (mode) {
            ClickMode.SINGLE -> ClickPreset(
                id = newId,
                name = name.trim().ifBlank { "단일 타겟 프리셋" },
                mode = ClickMode.SINGLE,
                timing = customTiming ?: current.singleConfig,
                targets = listOf(current.singleTarget),
                shortCode = ReportCalculator.generateShortCode(newId, ClickMode.SINGLE),
                tags = cleanedTags
            )
            ClickMode.MULTI -> ClickPreset(
                id = newId,
                name = name.trim().ifBlank { "다중 타겟 프리셋 (${current.multiTargets.size}개)" },
                mode = ClickMode.MULTI,
                timing = customTiming ?: current.multiConfig,
                targets = current.multiTargets,
                shortCode = ReportCalculator.generateShortCode(newId, ClickMode.MULTI),
                tags = cleanedTags
            )
            ClickMode.SCENARIO -> ClickPreset(
                id = newId,
                name = name.trim().ifBlank { "시나리오 프리셋 (${current.scenarioSteps.size}단계)" },
                mode = ClickMode.SCENARIO,
                timing = customTiming ?: current.scenarioConfig,
                targets = emptyList(),
                scenarioSteps = current.scenarioSteps,
                shortCode = ReportCalculator.generateShortCode(newId, ClickMode.SCENARIO),
                tags = cleanedTags
            )
        }
        commit(snapshotReason = "프리셋 추가: ${preset.name}", refreshTemplatePaths = true) { s ->
            s.copy(presets = listOf(preset) + s.presets)
        }
        return preset
    }

    fun updatePreset(preset: ClickPreset) {
        val normalized = AutoClickerRepository.ensureShortCode(preset)
        val prev = _state.value.presets.firstOrNull { it.id == normalized.id }
        val imagesChanged = prev != null && prev.scenarioSteps.map { it.targetImagePath to it.extraImagePaths } !=
            normalized.scenarioSteps.map { it.targetImagePath to it.extraImagePaths }
        commit(
            persist = { repository.savePresetUpdate(normalized) },
            cleanupTemplates = imagesChanged
        ) { s ->
            s.copy(presets = s.presets.map { if (it.id == normalized.id) normalized else it })
        }
    }

    fun renamePreset(presetId: String, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        commit(
            persist = { s -> s.presets.firstOrNull { it.id == presetId }?.let(repository::savePresetUpdate) }
        ) { s ->
            s.copy(presets = s.presets.map { if (it.id == presetId) it.copy(name = clean) else it })
        }
    }

    fun togglePresetPinned(presetId: String) {
        commit(
            persist = { s -> s.presets.firstOrNull { it.id == presetId }?.let(repository::savePresetUpdate) }
        ) { s ->
            s.copy(presets = s.presets.map { if (it.id == presetId) it.copy(isPinned = !it.isPinned) else it })
        }
    }

    fun togglePresetArchived(presetId: String) {
        commit(snapshotReason = "프리셋 보관 상태 변경") { s ->
            s.copy(
                presets = s.presets.map {
                    if (it.id == presetId) it.copy(isArchived = !it.isArchived, isPinned = if (!it.isArchived) false else it.isPinned) else it
                }
            )
        }
    }

    fun updatePresetTags(presetId: String, tags: List<String>) {
        val cleaned = tags.map { it.trim().removePrefix("#") }.filter { it.isNotEmpty() }.distinct()
        commit(
            persist = { s -> s.presets.firstOrNull { it.id == presetId }?.let(repository::savePresetUpdate) }
        ) { s ->
            s.copy(presets = s.presets.map { if (it.id == presetId) it.copy(tags = cleaned) else it })
        }
    }

    fun batchPinPresets(ids: Set<String>, pinned: Boolean) {
        if (ids.isEmpty()) return
        commit { s ->
            s.copy(presets = s.presets.map { if (it.id in ids) it.copy(isPinned = pinned) else it })
        }
    }

    fun batchArchivePresets(ids: Set<String>, archived: Boolean) {
        if (ids.isEmpty()) return
        commit(snapshotReason = "프리셋 ${ids.size}개 일괄 보관") { s ->
            s.copy(
                presets = s.presets.map {
                    if (it.id in ids) it.copy(isArchived = archived, isPinned = if (archived) false else it.isPinned) else it
                }
            )
        }
    }

    fun batchDeletePresets(ids: Set<String>) {
        if (ids.isEmpty()) return
        commit(snapshotReason = "프리셋 ${ids.size}개 일괄 삭제", cleanupTemplates = true) { s ->
            s.copy(presets = s.presets.filterNot { it.id in ids })
        }
    }

    fun deletePreset(presetId: String) {
        commit(snapshotReason = "프리셋 삭제", cleanupTemplates = true) { s ->
            s.copy(presets = s.presets.filterNot { it.id == presetId })
        }
    }

    fun exportSinglePresetJson(presetId: String, includeImages: Boolean = true): String? {
        val target = _state.value.presets.firstOrNull { it.id == presetId } ?: return null
        return repository.exportSinglePresetJson(target, includeImages = includeImages)
    }

    fun importSinglePresetJson(rawJson: String): Result<ClickPreset> {
        return repository.importSinglePresetJson(rawJson).map { imported ->
            commit(snapshotReason = "프리셋 가져오기: ${imported.name}", refreshTemplatePaths = true) { s ->
                s.copy(presets = listOf(imported) + s.presets)
            }
            imported
        }
    }

    fun applyPreset(preset: ClickPreset) {
        commit(
            persist = { s ->
                when (preset.mode) {
                    ClickMode.SINGLE -> repository.saveSingleConfigAndTarget(s.singleConfig, s.singleTarget)
                    ClickMode.MULTI -> repository.saveMultiConfigAndTargets(s.multiConfig, s.multiTargets)
                    ClickMode.SCENARIO -> {
                        repository.saveScenarioConfig(s.scenarioConfig)
                        repository.saveScenarioSteps(s.scenarioSteps)
                    }
                }
            }
        ) { s ->
            when (preset.mode) {
                ClickMode.SINGLE -> {
                    val target = preset.targets.firstOrNull() ?: s.singleTarget
                    s.copy(singleConfig = preset.timing, singleTarget = target)
                }
                ClickMode.MULTI -> {
                    val targets = preset.targets.ifEmpty { defaultMultiTargets() }
                    s.copy(
                        multiConfig = preset.timing,
                        multiTargets = ClickEngineCalculator.reindexTargets(targets)
                    )
                }
                ClickMode.SCENARIO -> {
                    s.copy(
                        scenarioConfig = preset.timing,
                        scenarioSteps = ClickEngineCalculator.reindexScenarioSteps(preset.scenarioSteps)
                    )
                }
            }
        }
        _runtime.update { it.copy(activePresetId = preset.id, activeMode = preset.mode) }
        AutoClickAccessibilityService.instance?.syncFromState()
    }

    fun recordExecutionRun(
        mode: ClickMode,
        presetId: String?,
        startedAtMs: Long,
        endedAtMs: Long,
        durationMs: Long,
        totalClicks: Long,
        completedCycles: Long,
        stopReason: String
    ) {
        val matchedPreset = presetId?.let { id -> _state.value.presets.firstOrNull { it.id == id } }
        val presetName = matchedPreset?.name ?: when (mode) {
            ClickMode.SINGLE -> "단일 타겟 워크스페이스"
            ClickMode.MULTI -> "다중 타겟 워크스페이스"
            ClickMode.SCENARIO -> "시나리오 워크스페이스"
        }
        val record = ExecutionRunRecord(
            presetId = matchedPreset?.id,
            presetName = presetName,
            mode = mode,
            startedAtMs = startedAtMs,
            endedAtMs = endedAtMs,
            durationMs = durationMs.coerceAtLeast(0L),
            totalClicks = totalClicks.coerceAtLeast(0L),
            completedCycles = completedCycles.coerceAtLeast(0L),
            stopReason = stopReason,
            dateKey = ReportCalculator.formatDateKey(startedAtMs)
        )
        enqueueDbWrite {
            repository.recordExecutionRun(record)
            _executionRuns.value = repository.loadExecutionRuns()
        }

        if (matchedPreset != null) {
            commit(
                persist = { s -> s.presets.firstOrNull { it.id == matchedPreset.id }?.let(repository::savePresetUpdate) }
            ) { s ->
                s.copy(
                    presets = s.presets.map {
                        if (it.id == matchedPreset.id) {
                            it.copy(
                                lastRunAtMs = endedAtMs,
                                runCount = it.runCount + 1,
                                totalClicks = it.totalClicks + totalClicks.coerceAtLeast(0L)
                            )
                        } else it
                    }
                )
            }
        }
    }

    fun deleteExecutionRun(runId: String) {
        enqueueDbWrite {
            repository.deleteExecutionRun(runId)
            _executionRuns.value = repository.loadExecutionRuns()
        }
    }

    fun clearExecutionRuns() {
        enqueueDbWrite {
            repository.clearExecutionRuns()
            _executionRuns.value = emptyList()
        }
    }

    fun createManualSnapshot(reason: String = "수동 스냅샷 백업") {
        val current = _state.value
        enqueueDbWrite {
            repository.createSnapshot(current, reason)
            _snapshots.value = repository.listSnapshots()
        }
    }

    fun restoreSnapshot(snapshotId: Long): Result<Unit> {
        return repository.restoreSnapshot(snapshotId).map { restored ->
            val templates = repository.findExistingTemplatePaths(restored)
            synchronized(stateCommitLock) {
                _state.value = restored
                _existingTemplatePaths.value = templates
                _snapshots.value = repository.listSnapshots()
            }
            AutoClickAccessibilityService.instance?.syncFromState()
        }
    }

    fun buildExecutionHistoryCsv(): String = repository.buildExecutionHistoryCsv(_executionRuns.value)

    fun updateScenarioConfig(config: ClickTimingConfig) {
        commit(persist = { repository.saveScenarioConfig(it.scenarioConfig) }) { s ->
            s.copy(scenarioConfig = config)
        }
        AutoClickAccessibilityService.instance?.syncFromState()
    }

    fun addScenarioStep(
        type: ScenarioStepType = ScenarioStepType.SINGLE_TAP,
        xPx: Float? = null,
        yPx: Float? = null
    ): ScenarioStep {
        var added: ScenarioStep? = null
        commit(persist = { repository.saveScenarioSteps(it.scenarioSteps) }) { s ->
            val order = s.scenarioSteps.size + 1
            val prev = s.scenarioSteps.lastOrNull()
            val defaultX = xPx ?: ((prev?.xPx ?: 420f) + 60f).coerceAtMost(960f)
            val defaultY = yPx ?: ((prev?.yPx ?: 980f) + 80f).coerceAtMost(1850f)
            val step = ScenarioStep(
                id = UUID.randomUUID().toString(),
                order = order,
                title = when (type) {
                    ScenarioStepType.REPEAT_UNTIL_DETECT -> "반복 터치 · 이미지 감지"
                    ScenarioStepType.SINGLE_TAP -> "${order}번째 위치 클릭"
                    ScenarioStepType.SCROLL -> "정해진 위치 스크롤"
                    ScenarioStepType.WAIT_FOR_IMAGE -> "이미지 대기"
                    ScenarioStepType.TAP_DETECTED_IMAGE -> "감지된 이미지 클릭"
                    ScenarioStepType.LONG_PRESS -> "길게 누르기"
                    ScenarioStepType.DELAY_RANDOM -> "랜덤 시간 대기"
                    ScenarioStepType.COLOR_MATCH -> "픽셀 색상 감지"
                },
                type = type,
                xPx = defaultX,
                yPx = defaultY,
                tapDurationMs = if (type == ScenarioStepType.LONG_PRESS) 650L else 40L,
                postDelayMs = if (type == ScenarioStepType.SCROLL) 600L else 450L
            )
            added = step
            s.copy(scenarioSteps = ClickEngineCalculator.reindexScenarioSteps(s.scenarioSteps + step))
        }
        AutoClickAccessibilityService.instance?.syncFromState()
        return added!!
    }

    fun duplicateScenarioStep(stepId: String) {
        commit(persist = { repository.saveScenarioSteps(it.scenarioSteps) }) { s ->
            val idx = s.scenarioSteps.indexOfFirst { it.id == stepId }
            if (idx < 0) return@commit s
            val orig = s.scenarioSteps[idx]
            val copy = orig.copy(
                id = UUID.randomUUID().toString(),
                title = "${orig.title} (복사)"
            )
            val list = s.scenarioSteps.toMutableList()
            list.add(idx + 1, copy)
            s.copy(scenarioSteps = ClickEngineCalculator.reindexScenarioSteps(list))
        }
        AutoClickAccessibilityService.instance?.syncFromState()
    }

    fun toggleScenarioStepEnabled(stepId: String) {
        commit(persist = { repository.saveScenarioSteps(it.scenarioSteps) }) { s ->
            val updated = s.scenarioSteps.map {
                if (it.id == stepId) it.copy(enabled = !it.enabled) else it
            }
            s.copy(scenarioSteps = updated)
        }
        AutoClickAccessibilityService.instance?.syncFromState()
    }

    fun appendRecordedScenarioSteps(steps: List<ScenarioStep>) {
        if (steps.isEmpty()) return
        commit(persist = { repository.saveScenarioSteps(it.scenarioSteps) }) { s ->
            s.copy(scenarioSteps = ClickEngineCalculator.reindexScenarioSteps(s.scenarioSteps + steps))
        }
        AutoClickAccessibilityService.instance?.syncFromState()
    }

    fun updatePresetBoundPackage(presetId: String, packageName: String?) {
        val cleanPkg = packageName?.trim()?.takeIf { it.isNotEmpty() }
        commit(
            persist = { s -> s.presets.firstOrNull { it.id == presetId }?.let(repository::savePresetUpdate) }
        ) { s ->
            s.copy(
                presets = s.presets.map {
                    if (it.id == presetId) it.copy(boundPackageName = cleanPkg) else it
                }
            )
        }
    }

    fun updateScenarioStep(step: ScenarioStep) {
        val prev = _state.value.scenarioSteps.firstOrNull { it.id == step.id }
        val imagesChanged = prev != null && (
            prev.targetImagePath != step.targetImagePath ||
                prev.extraImagePaths != step.extraImagePaths
            )
        commit(
            persist = { repository.saveScenarioSteps(it.scenarioSteps) },
            cleanupTemplates = imagesChanged
        ) { s ->
            val updated = s.scenarioSteps.map { if (it.id == step.id) step else it }
            s.copy(scenarioSteps = ClickEngineCalculator.reindexScenarioSteps(updated))
        }
        AutoClickAccessibilityService.instance?.syncFromState()
    }

    fun updateScenarioStepPosition(stepId: String, xPx: Float, yPx: Float) {
        commit(persist = { repository.saveScenarioSteps(it.scenarioSteps) }) { s ->
            val updated = s.scenarioSteps.map {
                if (it.id == stepId) it.copy(xPx = xPx, yPx = yPx) else it
            }
            s.copy(scenarioSteps = updated)
        }
    }

    fun removeScenarioStepById(stepId: String): Boolean {
        var removed = false
        commit(
            persist = { repository.saveScenarioSteps(it.scenarioSteps) },
            cleanupTemplates = true
        ) { s ->
            if (s.scenarioSteps.size <= 1) return@commit s
            val filtered = s.scenarioSteps.filterNot { it.id == stepId }
            if (filtered.size == s.scenarioSteps.size) return@commit s
            removed = true
            s.copy(scenarioSteps = ClickEngineCalculator.reindexScenarioSteps(filtered))
        }
        if (removed) AutoClickAccessibilityService.instance?.syncFromState()
        return removed
    }

    fun removeLastScenarioStep(): Boolean {
        var removed = false
        commit(
            persist = { repository.saveScenarioSteps(it.scenarioSteps) },
            cleanupTemplates = true
        ) { s ->
            if (s.scenarioSteps.size <= 1) return@commit s
            removed = true
            s.copy(scenarioSteps = ClickEngineCalculator.reindexScenarioSteps(s.scenarioSteps.dropLast(1)))
        }
        if (removed) AutoClickAccessibilityService.instance?.syncFromState()
        return removed
    }

    fun moveScenarioStep(stepId: String, moveUp: Boolean) {
        commit(persist = { repository.saveScenarioSteps(it.scenarioSteps) }) { s ->
            val list = s.scenarioSteps.toMutableList()
            val idx = list.indexOfFirst { it.id == stepId }
            if (idx < 0) return@commit s
            val swapIdx = if (moveUp) idx - 1 else idx + 1
            if (swapIdx !in list.indices) return@commit s
            val item = list.removeAt(idx)
            list.add(swapIdx, item)
            s.copy(scenarioSteps = ClickEngineCalculator.reindexScenarioSteps(list))
        }
        AutoClickAccessibilityService.instance?.syncFromState()
    }

    fun clearScenarioSteps() {
        commit(
            persist = { s ->
                repository.saveScenarioConfig(s.scenarioConfig)
                repository.saveScenarioSteps(s.scenarioSteps)
            },
            cleanupTemplates = true
        ) { s ->
            s.copy(
                scenarioConfig = ClickTimingConfig(),
                scenarioSteps = emptyList()
            )
        }
        AutoClickAccessibilityService.instance?.syncFromState()
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        if (transform(_state.value.settings) == _state.value.settings) return
        commit(persist = { repository.saveSettings(it.settings) }) { s ->
            s.copy(settings = transform(s.settings))
        }
        AutoClickAccessibilityService.instance?.syncFromState()
    }

    fun exportBackupJson(): String = repository.exportJson(_state.value)

    fun importBackupJson(rawJson: String): Result<Unit> {
        return repository.importJson(rawJson).map { restored ->
            commit(snapshotReason = "전체 JSON 가져오기 전 자동 백업", refreshTemplatePaths = true) {
                val safeMulti = if (restored.multiTargets.isEmpty()) defaultMultiTargets()
                else ClickEngineCalculator.reindexTargets(restored.multiTargets)
                val safeScenario = ClickEngineCalculator.reindexScenarioSteps(restored.scenarioSteps)
                restored.copy(multiTargets = safeMulti, scenarioSteps = safeScenario)
            }
            AutoClickAccessibilityService.instance?.syncFromState()
        }
    }

    fun resetAllData() {
        val preservedSettings = _state.value.settings
        commit(snapshotReason = "초기화 전 자동 백업", cleanupTemplates = true) {
            AutoClickerDataState(settings = preservedSettings)
        }
        AutoClickAccessibilityService.instance?.syncFromState()
    }

    fun updateRuntime(transform: (OverlayRuntimeState) -> OverlayRuntimeState) {
        _runtime.update(transform)
    }

    companion object {
        @Volatile
        private var INSTANCE: AutoClickerStateHolder? = null

        fun getInstance(context: Context): AutoClickerStateHolder {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: AutoClickerStateHolder(context).also { INSTANCE = it }
            }
        }
    }
}
