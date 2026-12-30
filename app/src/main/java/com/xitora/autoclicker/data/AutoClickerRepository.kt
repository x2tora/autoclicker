package com.xitora.autoclicker.data

import android.content.Context
import android.util.Base64
import com.xitora.autoclicker.domain.ClickEngineCalculator
import com.xitora.autoclicker.domain.ReportCalculator
import com.xitora.autoclicker.model.AppSettings
import com.xitora.autoclicker.model.AutoClickerDataState
import com.xitora.autoclicker.model.BackupSnapshotMeta
import com.xitora.autoclicker.model.ClickPreset
import com.xitora.autoclicker.model.ClickTimingConfig
import com.xitora.autoclicker.model.ExecutionRunRecord
import com.xitora.autoclicker.model.PresetShareBundle
import com.xitora.autoclicker.model.ScenarioStep
import com.xitora.autoclicker.model.TargetPoint
import com.xitora.autoclicker.model.defaultMultiTargets
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import java.io.File
import java.util.UUID

data class ParsedBackupPayload(
    val state: AutoClickerDataState,
    val executionRuns: List<ExecutionRunRecord>,
    val hasExecutionRunsField: Boolean,
)

class AutoClickerRepository(context: Context) {
    private val appContext = context.applicationContext
    private val legacyStateFile = File(appContext.filesDir, "autoclicker_state.json")
    private val migratedBackupFile = File(appContext.filesDir, "autoclicker_state.json.migrated.bak")
    private val db = AutoClickerDatabase.getInstance(appContext)

    private val json = Json {
        prettyPrint = false
        ignoreUnknownKeys = true
        encodeDefaults = true
        coerceInputValues = true
    }

    private val exportJsonCodec = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
        coerceInputValues = true
    }

    fun loadState(): AutoClickerDataState {
        return runCatching {
            migrateLegacyJsonIfNeeded()
            if (!db.hasAnyKvData()) {
                val fresh = AutoClickerDataState()
                saveState(fresh)
                fresh
            } else {
                readStateFromDb()
            }
        }.getOrDefault(AutoClickerDataState())
    }

    private fun migrateLegacyJsonIfNeeded() {
        if (db.hasAnyKvData() || !legacyStateFile.exists()) return
        val raw = runCatching { legacyStateFile.readText(Charsets.UTF_8) }.getOrNull().orEmpty()
        if (raw.isBlank()) return

        val decoded = runCatching {
            json.decodeFromString(AutoClickerDataState.serializer(), raw)
        }.getOrNull() ?: return

        val normalizedPresets = decoded.presets.map { ensureShortCode(it) }
        val normalized = decoded.copy(
            multiTargets = decoded.multiTargets.ifEmpty { defaultMultiTargets() },
            presets = normalizedPresets
        )
        saveState(normalized)
        createSnapshot(normalized, "v3 JSON 자동 마이그레이션")

        // Keep legacy JSON safely renamed as backup instead of deleting
        runCatching {
            if (migratedBackupFile.exists()) migratedBackupFile.delete()
            legacyStateFile.renameTo(migratedBackupFile)
        }
    }

    private fun readStateFromDb(): AutoClickerDataState {
        val kv = db.readAllKv()
        val singleConfig = kv[KEY_SINGLE_CONFIG]?.let {
            runCatching { json.decodeFromString(ClickTimingConfig.serializer(), it) }.getOrNull()
        } ?: ClickTimingConfig()
        val singleTarget = kv[KEY_SINGLE_TARGET]?.let {
            runCatching { json.decodeFromString(TargetPoint.serializer(), it) }.getOrNull()
        } ?: AutoClickerDataState().singleTarget
        val multiConfig = kv[KEY_MULTI_CONFIG]?.let {
            runCatching { json.decodeFromString(ClickTimingConfig.serializer(), it) }.getOrNull()
        } ?: ClickTimingConfig()
        val multiTargets = kv[KEY_MULTI_TARGETS]?.let {
            runCatching { json.decodeFromString(ListSerializer(TargetPoint.serializer()), it) }.getOrNull()
        }?.ifEmpty { defaultMultiTargets() } ?: defaultMultiTargets()
        val scenarioConfig = kv[KEY_SCENARIO_CONFIG]?.let {
            runCatching { json.decodeFromString(ClickTimingConfig.serializer(), it) }.getOrNull()
        } ?: ClickTimingConfig()
        val scenarioSteps = kv[KEY_SCENARIO_STEPS]?.let {
            runCatching { json.decodeFromString(ListSerializer(ScenarioStep.serializer()), it) }.getOrNull()
        } ?: emptyList()
        val settings = kv[KEY_SETTINGS]?.let {
            runCatching { json.decodeFromString(AppSettings.serializer(), it) }.getOrNull()
        } ?: AppSettings()

        val presets = db.readAllPresetPayloads().mapNotNull { payload ->
            runCatching {
                ensureShortCode(json.decodeFromString(ClickPreset.serializer(), payload))
            }.getOrNull()
        }

        return AutoClickerDataState(
            singleConfig = singleConfig,
            singleTarget = singleTarget,
            multiConfig = multiConfig,
            multiTargets = multiTargets,
            scenarioConfig = scenarioConfig,
            scenarioSteps = scenarioSteps,
            presets = presets,
            settings = settings
        )
    }

    fun saveState(state: AutoClickerDataState) {
        runCatching {
            val now = System.currentTimeMillis()
            val normalizedPresets = state.presets.map { ensureShortCode(it) }
            db.inTransaction { sqlite ->
                db.putKv(sqlite, KEY_SINGLE_CONFIG, json.encodeToString(ClickTimingConfig.serializer(), state.singleConfig), now)
                db.putKv(sqlite, KEY_SINGLE_TARGET, json.encodeToString(TargetPoint.serializer(), state.singleTarget), now)
                db.putKv(sqlite, KEY_MULTI_CONFIG, json.encodeToString(ClickTimingConfig.serializer(), state.multiConfig), now)
                db.putKv(sqlite, KEY_MULTI_TARGETS, json.encodeToString(ListSerializer(TargetPoint.serializer()), state.multiTargets), now)
                db.putKv(sqlite, KEY_SCENARIO_CONFIG, json.encodeToString(ClickTimingConfig.serializer(), state.scenarioConfig), now)
                db.putKv(sqlite, KEY_SCENARIO_STEPS, json.encodeToString(ListSerializer(ScenarioStep.serializer()), state.scenarioSteps), now)
                db.putKv(sqlite, KEY_SETTINGS, json.encodeToString(AppSettings.serializer(), state.settings), now)

                db.replacePresets(
                    sqlite,
                    normalizedPresets.map { preset ->
                        AutoClickerDatabase.PresetRow(
                            id = preset.id,
                            isPinned = preset.isPinned,
                            isArchived = preset.isArchived,
                            mode = preset.mode,
                            createdAtMs = preset.createdAtMs,
                            lastRunAtMs = preset.lastRunAtMs,
                            payloadJson = json.encodeToString(ClickPreset.serializer(), preset)
                        )
                    }
                )
            }
        }
    }

    fun saveSingleConfigAndTarget(config: ClickTimingConfig, target: TargetPoint) {
        runCatching {
            val now = System.currentTimeMillis()
            db.inTransaction { sqlite ->
                db.putKv(sqlite, KEY_SINGLE_CONFIG, json.encodeToString(ClickTimingConfig.serializer(), config), now)
                db.putKv(sqlite, KEY_SINGLE_TARGET, json.encodeToString(TargetPoint.serializer(), target), now)
            }
        }
    }

    fun saveSingleTarget(target: TargetPoint) {
        runCatching {
            db.upsertKv(KEY_SINGLE_TARGET, json.encodeToString(TargetPoint.serializer(), target))
        }
    }

    fun saveMultiConfigAndTargets(config: ClickTimingConfig, targets: List<TargetPoint>) {
        runCatching {
            val now = System.currentTimeMillis()
            db.inTransaction { sqlite ->
                db.putKv(sqlite, KEY_MULTI_CONFIG, json.encodeToString(ClickTimingConfig.serializer(), config), now)
                db.putKv(sqlite, KEY_MULTI_TARGETS, json.encodeToString(ListSerializer(TargetPoint.serializer()), targets), now)
            }
        }
    }

    fun saveMultiTargets(targets: List<TargetPoint>) {
        runCatching {
            db.upsertKv(KEY_MULTI_TARGETS, json.encodeToString(ListSerializer(TargetPoint.serializer()), targets))
        }
    }

    fun saveScenarioConfig(config: ClickTimingConfig) {
        runCatching {
            db.upsertKv(KEY_SCENARIO_CONFIG, json.encodeToString(ClickTimingConfig.serializer(), config))
        }
    }

    fun saveScenarioSteps(steps: List<ScenarioStep>) {
        runCatching {
            db.upsertKv(KEY_SCENARIO_STEPS, json.encodeToString(ListSerializer(ScenarioStep.serializer()), steps))
        }
    }

    fun saveSettings(settings: AppSettings) {
        runCatching {
            db.upsertKv(KEY_SETTINGS, json.encodeToString(AppSettings.serializer(), settings))
        }
    }

    fun savePresetUpdate(preset: ClickPreset) {
        runCatching {
            val normalized = ensureShortCode(preset)
            db.updatePresetRow(
                AutoClickerDatabase.PresetRow(
                    id = normalized.id,
                    isPinned = normalized.isPinned,
                    isArchived = normalized.isArchived,
                    mode = normalized.mode,
                    createdAtMs = normalized.createdAtMs,
                    lastRunAtMs = normalized.lastRunAtMs,
                    payloadJson = json.encodeToString(ClickPreset.serializer(), normalized)
                )
            )
        }
    }

    fun cleanupOrphanedTemplateFiles(state: AutoClickerDataState) {
        runCatching {
            val dir = File(appContext.filesDir, "scenario_templates")
            if (!dir.exists() || !dir.isDirectory) return
            val referenced = HashSet<String>()
            fun collectStep(step: ScenarioStep) {
                step.targetImagePath?.takeIf { it.isNotBlank() }?.let { path ->
                    referenced.add(path)
                    runCatching { File(path).canonicalPath }.getOrNull()?.let { referenced.add(it) }
                }
                step.extraImagePaths.forEach { path ->
                    if (path.isNotBlank()) {
                        referenced.add(path)
                        runCatching { File(path).canonicalPath }.getOrNull()?.let { referenced.add(it) }
                    }
                }
            }
            state.scenarioSteps.forEach(::collectStep)
            state.presets.forEach { preset -> preset.scenarioSteps.forEach(::collectStep) }

            dir.listFiles()?.forEach { file ->
                if (file.isFile && file.name.startsWith("tpl_") && file.name.endsWith(".png")) {
                    val abs = file.absolutePath
                    val canon = runCatching { file.canonicalPath }.getOrNull()
                    if (abs !in referenced && (canon == null || canon !in referenced)) {
                        runCatching { file.delete() }
                    }
                }
            }
        }
    }

    fun recordExecutionRun(record: ExecutionRunRecord) {
        runCatching { db.insertExecutionRun(record) }
    }

    fun loadExecutionRuns(limit: Int = 500): List<ExecutionRunRecord> {
        return runCatching { db.readExecutionRuns(limit) }.getOrDefault(emptyList())
    }

    fun deleteExecutionRun(runId: String) {
        runCatching { db.deleteExecutionRun(runId) }
    }

    fun clearExecutionRuns() {
        runCatching { db.clearExecutionRuns() }
    }

    fun createSnapshot(state: AutoClickerDataState, reason: String): Long? {
        return runCatching {
            val encoded = json.encodeToString(AutoClickerDataState.serializer(), state)
            db.insertSnapshot(
                reason = reason,
                presetCount = state.presets.size,
                runCount = db.countExecutionRuns(),
                payloadJson = encoded
            )
        }.getOrNull()
    }

    fun listSnapshots(): List<BackupSnapshotMeta> {
        return runCatching { db.listSnapshots() }.getOrDefault(emptyList())
    }

    fun restoreSnapshot(snapshotId: Long): Result<AutoClickerDataState> {
        return runCatching {
            val raw = db.readSnapshotPayload(snapshotId)
                ?: throw IllegalArgumentException("선택한 스냅샷을 찾을 수 없습니다.")
            val decoded = json.decodeFromString(AutoClickerDataState.serializer(), raw)
            val normalized = decoded.copy(
                multiTargets = decoded.multiTargets.ifEmpty { defaultMultiTargets() },
                presets = decoded.presets.map { ensureShortCode(it) }
            )
            saveState(normalized)
            normalized
        }
    }

    fun buildExecutionHistoryCsv(runs: List<ExecutionRunRecord>): String {
        return ReportCalculator.buildExecutionHistoryCsv(runs)
    }

    fun findExistingTemplatePaths(state: AutoClickerDataState): Set<String> {
        val paths = HashSet<String>()
        fun checkStep(step: ScenarioStep) {
            step.targetImagePath?.takeIf { it.isNotBlank() }?.let { p ->
                if (runCatching { File(p).exists() }.getOrDefault(false)) paths.add(p)
            }
            step.extraImagePaths.forEach { p ->
                if (p.isNotBlank() && runCatching { File(p).exists() }.getOrDefault(false)) paths.add(p)
            }
        }
        state.scenarioSteps.forEach(::checkStep)
        state.presets.forEach { preset -> preset.scenarioSteps.forEach(::checkStep) }
        return paths
    }

    fun replaceExecutionRuns(runs: List<ExecutionRunRecord>) {
        runCatching { db.replaceExecutionRuns(runs) }
    }

    fun upsertExecutionRuns(runs: List<ExecutionRunRecord>) {
        runCatching { db.upsertExecutionRuns(runs) }
    }

    fun loadAllExecutionRuns(): List<ExecutionRunRecord> {
        return runCatching { db.readExecutionRuns(limit = Int.MAX_VALUE) }.getOrDefault(emptyList())
    }

    fun exportJson(state: AutoClickerDataState): String {
        return exportJsonCodec.encodeToString(AutoClickerDataState.serializer(), state)
    }

    fun exportBackupJsonWithRuns(state: AutoClickerDataState, runs: List<ExecutionRunRecord> = loadAllExecutionRuns()): String {
        val stateObj = exportJsonCodec.encodeToJsonElement(AutoClickerDataState.serializer(), state).jsonObject
        val runsElem = exportJsonCodec.encodeToJsonElement(ListSerializer(ExecutionRunRecord.serializer()), runs)
        val combined = buildJsonObject {
            stateObj.forEach { (k, v) -> put(k, v) }
            put(KEY_BACKUP_EXECUTION_RUNS, runsElem)
        }
        return exportJsonCodec.encodeToString(JsonObject.serializer(), combined)
    }

    fun parseBackupPayload(rawJson: String): Result<ParsedBackupPayload> {
        return runCatching {
            val trimmed = rawJson.trim()
            require(trimmed.startsWith("{")) { "올바른 JSON 객체가 아닙니다." }
            val rootObj = json.parseToJsonElement(trimmed).jsonObject
            val decodedState = json.decodeFromJsonElement(AutoClickerDataState.serializer(), rootObj)
            val normalizedState = decodedState.copy(
                multiTargets = decodedState.multiTargets.ifEmpty { defaultMultiTargets() },
                presets = decodedState.presets.map { ensureShortCode(it) },
            )
            val hasRuns = rootObj.containsKey(KEY_BACKUP_EXECUTION_RUNS)
            val decodedRuns = if (hasRuns) {
                runCatching {
                    json.decodeFromJsonElement(
                        ListSerializer(ExecutionRunRecord.serializer()),
                        rootObj[KEY_BACKUP_EXECUTION_RUNS]!!,
                    )
                }.getOrDefault(emptyList())
            } else {
                emptyList()
            }
            ParsedBackupPayload(
                state = normalizedState,
                executionRuns = decodedRuns,
                hasExecutionRunsField = hasRuns,
            )
        }
    }

    fun importJson(rawJson: String): Result<AutoClickerDataState> {
        return parseBackupPayload(rawJson).map { it.state }
    }

    fun exportSinglePresetJson(preset: ClickPreset, includeImages: Boolean = true): String {
        val normalized = ensureShortCode(preset)
        if (!includeImages) return encodeSinglePresetJson(normalized)

        val imagesMap = linkedMapOf<String, String>()
        normalized.scenarioSteps.forEach { step ->
            val paths = listOfNotNull(step.targetImagePath) + step.extraImagePaths
            paths.forEach { path ->
                if (!imagesMap.containsKey(path)) {
                    val file = File(path)
                    if (file.exists() && file.length() in 1L..2_000_000L) {
                        runCatching {
                            imagesMap[path] = Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
                        }
                    }
                }
            }
        }
        return if (imagesMap.isEmpty()) {
            encodeSinglePresetJson(normalized)
        } else {
            presetJsonCodec.encodeToString(
                PresetShareBundle.serializer(),
                PresetShareBundle(preset = normalized, imagesBase64 = imagesMap)
            )
        }
    }

    fun importSinglePresetJson(rawJson: String): Result<ClickPreset> {
        return runCatching {
            val trimmed = rawJson.trim()
            val rootObj = presetJsonCodec.parseToJsonElement(trimmed).jsonObject
            if (rootObj.containsKey("preset") && rootObj.containsKey("imagesBase64")) {
                val bundle = presetJsonCodec.decodeFromJsonElement(PresetShareBundle.serializer(), rootObj)
                val dir = File(appContext.filesDir, "scenario_templates").apply { mkdirs() }
                val pathRemap = mutableMapOf<String, String>()
                bundle.imagesBase64.forEach { (origPath, b64) ->
                    runCatching {
                        val bytes = Base64.decode(b64, Base64.DEFAULT)
                        val outFile = File(dir, "tpl_imp_${UUID.randomUUID()}.png")
                        outFile.writeBytes(bytes)
                        pathRemap[origPath] = outFile.absolutePath
                    }
                }
                val remappedSteps = bundle.preset.scenarioSteps.map { step ->
                    step.copy(
                        targetImagePath = step.targetImagePath?.let { pathRemap[it] ?: it },
                        extraImagePaths = step.extraImagePaths.map { pathRemap[it] ?: it }
                    )
                }
                val newId = UUID.randomUUID().toString()
                bundle.preset.copy(
                    id = newId,
                    name = bundle.preset.name.trim().ifBlank { "가져온 프리셋" },
                    shortCode = ReportCalculator.generateShortCode(newId, bundle.preset.mode),
                    targets = ClickEngineCalculator.reindexTargets(bundle.preset.targets),
                    scenarioSteps = ClickEngineCalculator.reindexScenarioSteps(remappedSteps),
                    createdAtMs = System.currentTimeMillis()
                )
            } else {
                ensureShortCode(parseSinglePresetJson(trimmed).getOrThrow())
            }
        }
    }

    companion object {
        private const val KEY_SINGLE_CONFIG = "single_config"
        private const val KEY_SINGLE_TARGET = "single_target"
        private const val KEY_MULTI_CONFIG = "multi_config"
        private const val KEY_MULTI_TARGETS = "multi_targets"
        private const val KEY_SCENARIO_CONFIG = "scenario_config"
        private const val KEY_SCENARIO_STEPS = "scenario_steps"
        private const val KEY_SETTINGS = "settings"
        private const val KEY_BACKUP_EXECUTION_RUNS = "executionRuns"

        private val presetJsonCodec = Json {
            prettyPrint = true
            ignoreUnknownKeys = true
            encodeDefaults = true
            coerceInputValues = true
        }

        fun ensureShortCode(preset: ClickPreset): ClickPreset {
            return if (preset.shortCode.isBlank()) {
                preset.copy(shortCode = ReportCalculator.generateShortCode(preset.id, preset.mode))
            } else {
                preset
            }
        }

        fun encodeSinglePresetJson(preset: ClickPreset): String {
            return presetJsonCodec.encodeToString(ClickPreset.serializer(), ensureShortCode(preset))
        }

        fun parseSinglePresetJson(rawJson: String): Result<ClickPreset> {
            return runCatching {
                val trimmed = rawJson.trim()
                require(trimmed.startsWith("{")) { "올바른 프리셋 JSON 형식이 아닙니다." }
                val decoded = presetJsonCodec.decodeFromString(ClickPreset.serializer(), trimmed)
                require(decoded.name.isNotBlank()) { "프리셋 이름이 비어 있습니다." }
                val newId = UUID.randomUUID().toString()
                decoded.copy(
                    id = newId,
                    name = decoded.name.trim(),
                    shortCode = ReportCalculator.generateShortCode(newId, decoded.mode),
                    targets = ClickEngineCalculator.reindexTargets(decoded.targets),
                    scenarioSteps = ClickEngineCalculator.reindexScenarioSteps(decoded.scenarioSteps),
                    createdAtMs = System.currentTimeMillis()
                )
            }
        }
    }
}
