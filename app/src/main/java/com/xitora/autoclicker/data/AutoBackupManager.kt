package com.xitora.autoclicker.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.xitora.autoclicker.domain.ClickEngineCalculator
import com.xitora.autoclicker.model.AutoClickerDataState
import com.xitora.autoclicker.model.BackupDiffSummary
import com.xitora.autoclicker.model.ClickPreset
import com.xitora.autoclicker.model.ExecutionRunRecord
import com.xitora.autoclicker.model.ScenarioStep
import com.xitora.autoclicker.model.TargetPoint
import com.xitora.autoclicker.model.defaultMultiTargets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Handles SAF folder rolling auto-backups (up to 5 timestamped JSON files + `latest.json`),
 * daily WorkManager safety scheduling, and pure-Kotlin backup diff/merge logic.
 */
object AutoBackupManager {
    const val BACKUP_PREFIX = "autoclicker_backup_"
    const val BACKUP_EXT = ".json"
    const val LATEST_FILE_NAME = "latest.json"
    const val MAX_ROLLING_BACKUPS = 5
    const val WORK_NAME = "autoclicker_daily_auto_backup"
    const val DEBOUNCE_DELAY_MS = 10_000L

    private const val MIME_JSON = "application/json"

    data class SafBackupFile(
        val documentId: String,
        val uri: Uri,
        val displayName: String,
        val lastModifiedMs: Long,
    )

    fun persistTreePermission(context: Context, treeUri: Uri): Boolean {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        return runCatching {
            context.contentResolver.takePersistableUriPermission(treeUri, flags)
            true
        }.getOrDefault(false)
    }

    fun releaseTreePermission(context: Context, treeUriString: String?) {
        if (treeUriString.isNullOrBlank()) return
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching {
            context.contentResolver.releasePersistableUriPermission(Uri.parse(treeUriString), flags)
        }
    }

    fun scheduleDailyBackup(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiresStorageNotLow(true)
            .build()
        val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(24L, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    fun cancelDailyBackup(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_NAME)
    }

    fun listSafChildren(context: Context, treeUri: Uri): List<SafBackupFile> {
        val resolver = context.contentResolver
        val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )
        val results = mutableListOf<SafBackupFile>()
        resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
            val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
            while (cursor.moveToNext()) {
                if (idIdx < 0 || nameIdx < 0) continue
                val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) else null
                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) continue
                val docId = cursor.getString(idIdx) ?: continue
                val name = cursor.getString(nameIdx) ?: continue
                val lastMod = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx) else 0L
                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                results.add(SafBackupFile(docId, docUri, name, lastMod))
            }
        }
        return results
    }

    fun writeSafBackup(
        context: Context,
        treeUri: Uri,
        payloadJson: String,
        nowMs: Long = System.currentTimeMillis(),
    ): Result<String> {
        return runCatching {
            val resolver = context.contentResolver
            val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
            val payloadBytes = payloadJson.toByteArray(Charsets.UTF_8)

            val existing = listSafChildren(context, treeUri)

            // 1) Update or create latest.json
            val existingLatest = existing.firstOrNull { it.displayName == LATEST_FILE_NAME }
            if (existingLatest != null) {
                val overwrote = runCatching {
                    writeBytesToUri(resolver, existingLatest.uri, payloadBytes)
                }.isSuccess
                if (!overwrote) {
                    runCatching { DocumentsContract.deleteDocument(resolver, existingLatest.uri) }
                    val created = DocumentsContract.createDocument(resolver, parentDocUri, MIME_JSON, LATEST_FILE_NAME)
                        ?: error("latest.json 파일을 생성할 수 없습니다.")
                    writeBytesToUri(resolver, created, payloadBytes)
                }
            } else {
                val created = DocumentsContract.createDocument(resolver, parentDocUri, MIME_JSON, LATEST_FILE_NAME)
                    ?: error("latest.json 파일을 생성할 수 없습니다.")
                writeBytesToUri(resolver, created, payloadBytes)
            }

            // 2) Create timestamped rolling snapshot
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date(nowMs))
            val fileName = "$BACKUP_PREFIX$stamp$BACKUP_EXT"
            val createdSnapshot = DocumentsContract.createDocument(resolver, parentDocUri, MIME_JSON, fileName)
                ?: error("백업 파일($fileName)을 생성할 수 없습니다.")
            writeBytesToUri(resolver, createdSnapshot, payloadBytes)

            // 3) Prune older rolling backups to keep at most MAX_ROLLING_BACKUPS
            val rolling = listSafChildren(context, treeUri)
                .filter { it.displayName.startsWith(BACKUP_PREFIX) && it.displayName.endsWith(BACKUP_EXT) }
                .sortedByDescending { it.displayName }
            rolling.drop(MAX_ROLLING_BACKUPS).forEach { stale ->
                runCatching { DocumentsContract.deleteDocument(resolver, stale.uri) }
            }

            fileName
        }
    }

    fun readLatestSafBackup(context: Context, treeUri: Uri): Result<String> {
        return runCatching {
            val files = listSafChildren(context, treeUri)
            val target = files.firstOrNull { it.displayName == LATEST_FILE_NAME }
                ?: files
                    .filter { it.displayName.startsWith(BACKUP_PREFIX) && it.displayName.endsWith(BACKUP_EXT) }
                    .maxByOrNull { it.displayName }
                ?: error("백업 폴더에 저장된 JSON 백업이 없습니다.")

            context.contentResolver.openInputStream(target.uri)
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                ?: error("백업 파일을 열 수 없습니다.")
        }
    }

    private fun writeBytesToUri(
        resolver: android.content.ContentResolver,
        uri: Uri,
        bytes: ByteArray,
    ) {
        val stream = runCatching { resolver.openOutputStream(uri, "wt") }.getOrNull()
            ?: resolver.openOutputStream(uri, "w")
            ?: resolver.openOutputStream(uri)
            ?: error("출력 스트림을 열 수 없습니다.")
        stream.use { out ->
            out.write(bytes)
            out.flush()
        }
    }

    /**
     * Pure-Kotlin diff comparing current vs incoming presets, workspace scenario steps, and run history.
     */
    fun computeDiff(
        currentState: AutoClickerDataState,
        currentRuns: List<ExecutionRunRecord>,
        incomingState: AutoClickerDataState,
        incomingRuns: List<ExecutionRunRecord>,
    ): BackupDiffSummary {
        val currentPresetMap = currentState.presets.associateBy { it.id }
        var presetsAdded = 0
        var presetsUpdated = 0
        var presetsUnchanged = 0
        incomingState.presets.forEach { incoming ->
            val existing = currentPresetMap[incoming.id]
            when {
                existing == null -> presetsAdded++
                existing != incoming -> presetsUpdated++
                else -> presetsUnchanged++
            }
        }

        val currentStepMap = currentState.scenarioSteps.associateBy { it.id }
        var stepsAdded = 0
        var stepsUpdated = 0
        var stepsUnchanged = 0
        incomingState.scenarioSteps.forEach { incoming ->
            val existing = currentStepMap[incoming.id]
            when {
                existing == null -> stepsAdded++
                existing != incoming -> stepsUpdated++
                else -> stepsUnchanged++
            }
        }

        val currentRunIds = currentRuns.map { it.id }.toHashSet()
        var runsAdded = 0
        var runsUnchanged = 0
        incomingRuns.forEach { incoming ->
            if (incoming.id in currentRunIds) runsUnchanged++ else runsAdded++
        }

        val added = presetsAdded + stepsAdded + runsAdded
        val updated = presetsUpdated + stepsUpdated
        val unchanged = presetsUnchanged + stepsUnchanged + runsUnchanged
        val detail = "프리셋 +$presetsAdded/~$presetsUpdated/=$presetsUnchanged · " +
            "시나리오 +$stepsAdded/~$stepsUpdated · 기록 +$runsAdded"

        return BackupDiffSummary(
            added = added,
            updated = updated,
            unchanged = unchanged,
            presetsAdded = presetsAdded,
            presetsUpdated = presetsUpdated,
            presetsUnchanged = presetsUnchanged,
            stepsAdded = stepsAdded,
            stepsUpdated = stepsUpdated,
            runsAdded = runsAdded,
            detailLabel = detail,
        )
    }

    /**
     * Merges incoming backup state into current state while preserving local device settings
     * (language, SAF folder URI, backup timestamp, tablet layout toggle) and preventing stats regression.
     */
    fun mergeState(
        currentState: AutoClickerDataState,
        incomingState: AutoClickerDataState,
    ): AutoClickerDataState {
        val currentMap = currentState.presets.associateBy { it.id }
        val mergedPresetsById = linkedMapOf<String, ClickPreset>()

        currentState.presets.forEach { mergedPresetsById[it.id] = it }
        incomingState.presets.forEach { incoming ->
            val existing = currentMap[incoming.id]
            mergedPresetsById[incoming.id] = if (existing == null) {
                incoming
            } else {
                val mergedLastRun = listOfNotNull(existing.lastRunAtMs, incoming.lastRunAtMs).maxOrNull()
                incoming.copy(
                    runCount = maxOf(existing.runCount, incoming.runCount),
                    totalClicks = maxOf(existing.totalClicks, incoming.totalClicks),
                    lastRunAtMs = mergedLastRun,
                )
            }
        }

        val mergedSteps = mergeScenarioSteps(currentState.scenarioSteps, incomingState.scenarioSteps)
        val mergedMulti = mergeTargets(currentState.multiTargets, incomingState.multiTargets)
            .ifEmpty { defaultMultiTargets() }

        return currentState.copy(
            multiTargets = mergedMulti,
            scenarioSteps = mergedSteps,
            presets = mergedPresetsById.values.toList(),
            settings = currentState.settings,
        )
    }

    fun mergeExecutionRuns(
        currentRuns: List<ExecutionRunRecord>,
        incomingRuns: List<ExecutionRunRecord>,
    ): List<ExecutionRunRecord> {
        val byId = linkedMapOf<String, ExecutionRunRecord>()
        currentRuns.forEach { byId[it.id] = it }
        incomingRuns.forEach { byId[it.id] = it }
        return byId.values.sortedByDescending { it.startedAtMs }
    }

    private fun mergeScenarioSteps(
        current: List<ScenarioStep>,
        incoming: List<ScenarioStep>,
    ): List<ScenarioStep> {
        val byId = linkedMapOf<String, ScenarioStep>()
        current.forEach { byId[it.id] = it }
        incoming.forEach { byId[it.id] = it }
        return ClickEngineCalculator.reindexScenarioSteps(byId.values.toList())
    }

    private fun mergeTargets(
        current: List<TargetPoint>,
        incoming: List<TargetPoint>,
    ): List<TargetPoint> {
        val byId = linkedMapOf<String, TargetPoint>()
        current.forEach { byId[it.id] = it }
        incoming.forEach { byId[it.id] = it }
        return ClickEngineCalculator.reindexTargets(byId.values.toList())
    }
}
