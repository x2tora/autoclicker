package com.xitora.autoclicker.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.xitora.autoclicker.model.BackupSnapshotMeta
import com.xitora.autoclicker.model.ClickMode
import com.xitora.autoclicker.model.ExecutionRunRecord

/**
 * ACID SQLite local database (WAL mode) backing AutoClicker v4.0.0:
 * - app_kv: active workspace configs & app settings
 * - presets: ordered/pinned/archived presets
 * - execution_runs: session history powering Archive & Monthly Reports
 * - snapshots: rolling 7-slot automatic local backup snapshots
 */
class AutoClickerDatabase private constructor(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DB_NAME,
    null,
    DB_VERSION
) {
    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.enableWriteAheadLogging()
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS app_kv (
                key TEXT PRIMARY KEY,
                value_json TEXT NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS presets (
                id TEXT PRIMARY KEY,
                sort_order INTEGER NOT NULL,
                is_pinned INTEGER NOT NULL DEFAULT 0,
                is_archived INTEGER NOT NULL DEFAULT 0,
                mode TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                last_run_at INTEGER,
                payload_json TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS execution_runs (
                id TEXT PRIMARY KEY,
                preset_id TEXT,
                preset_name TEXT NOT NULL,
                mode TEXT NOT NULL,
                started_at INTEGER NOT NULL,
                ended_at INTEGER NOT NULL,
                duration_ms INTEGER NOT NULL,
                total_clicks INTEGER NOT NULL,
                completed_cycles INTEGER NOT NULL,
                stop_reason TEXT NOT NULL,
                date_key TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_runs_date_key ON execution_runs(date_key)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_runs_started_at ON execution_runs(started_at DESC)")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS snapshots (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                created_at INTEGER NOT NULL,
                reason TEXT NOT NULL,
                preset_count INTEGER NOT NULL,
                run_count INTEGER NOT NULL,
                payload_json TEXT NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        onCreate(db)
    }

    inline fun <T> inTransaction(block: (SQLiteDatabase) -> T): T {
        val db = writableDatabase
        db.beginTransactionNonExclusive()
        return try {
            val result = block(db)
            db.setTransactionSuccessful()
            result
        } finally {
            db.endTransaction()
        }
    }

    fun hasAnyKvData(): Boolean {
        return readableDatabase.rawQuery("SELECT COUNT(*) FROM app_kv", null).use { c ->
            if (c.moveToFirst()) c.getInt(0) > 0 else false
        }
    }

    fun putKv(db: SQLiteDatabase, key: String, valueJson: String, nowMs: Long = System.currentTimeMillis()) {
        val cv = ContentValues().apply {
            put("key", key)
            put("value_json", valueJson)
            put("updated_at", nowMs)
        }
        db.insertWithOnConflict("app_kv", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun upsertKv(key: String, valueJson: String, nowMs: Long = System.currentTimeMillis()) {
        val cv = ContentValues().apply {
            put("key", key)
            put("value_json", valueJson)
            put("updated_at", nowMs)
        }
        writableDatabase.insertWithOnConflict("app_kv", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun readAllKv(): Map<String, String> {
        val map = mutableMapOf<String, String>()
        readableDatabase.rawQuery("SELECT key, value_json FROM app_kv", null).use { c ->
            while (c.moveToNext()) {
                map[c.getString(0)] = c.getString(1)
            }
        }
        return map
    }

    fun replacePresets(
        db: SQLiteDatabase,
        rows: List<PresetRow>
    ) {
        db.delete("presets", null, null)
        rows.forEachIndexed { idx, row ->
            val cv = ContentValues().apply {
                put("id", row.id)
                put("sort_order", idx)
                put("is_pinned", if (row.isPinned) 1 else 0)
                put("is_archived", if (row.isArchived) 1 else 0)
                put("mode", row.mode.name)
                put("created_at", row.createdAtMs)
                if (row.lastRunAtMs != null) put("last_run_at", row.lastRunAtMs) else putNull("last_run_at")
                put("payload_json", row.payloadJson)
            }
            db.insert("presets", null, cv)
        }
    }

    fun updatePresetRow(row: PresetRow): Int {
        val cv = ContentValues().apply {
            put("is_pinned", if (row.isPinned) 1 else 0)
            put("is_archived", if (row.isArchived) 1 else 0)
            put("mode", row.mode.name)
            put("created_at", row.createdAtMs)
            if (row.lastRunAtMs != null) put("last_run_at", row.lastRunAtMs) else putNull("last_run_at")
            put("payload_json", row.payloadJson)
        }
        return writableDatabase.update("presets", cv, "id = ?", arrayOf(row.id))
    }

    fun readAllPresetPayloads(): List<String> {
        val list = mutableListOf<String>()
        readableDatabase.rawQuery(
            "SELECT payload_json FROM presets ORDER BY sort_order ASC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                list.add(c.getString(0))
            }
        }
        return list
    }

    fun insertExecutionRun(record: ExecutionRunRecord) {
        inTransaction { db ->
            val cv = ContentValues().apply {
                put("id", record.id)
                if (record.presetId != null) put("preset_id", record.presetId) else putNull("preset_id")
                put("preset_name", record.presetName)
                put("mode", record.mode.name)
                put("started_at", record.startedAtMs)
                put("ended_at", record.endedAtMs)
                put("duration_ms", record.durationMs)
                put("total_clicks", record.totalClicks)
                put("completed_cycles", record.completedCycles)
                put("stop_reason", record.stopReason)
                put("date_key", record.dateKey)
            }
            db.insertWithOnConflict("execution_runs", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        }
    }

    fun readExecutionRuns(limit: Int = 500): List<ExecutionRunRecord> {
        val result = mutableListOf<ExecutionRunRecord>()
        readableDatabase.rawQuery(
            """
            SELECT id, preset_id, preset_name, mode, started_at, ended_at, duration_ms,
                   total_clicks, completed_cycles, stop_reason, date_key
            FROM execution_runs
            ORDER BY started_at DESC
            LIMIT ?
            """.trimIndent(),
            arrayOf(limit.toString())
        ).use { c ->
            while (c.moveToNext()) {
                val mode = runCatching { ClickMode.valueOf(c.getString(3)) }.getOrDefault(ClickMode.SINGLE)
                result.add(
                    ExecutionRunRecord(
                        id = c.getString(0),
                        presetId = if (c.isNull(1)) null else c.getString(1),
                        presetName = c.getString(2),
                        mode = mode,
                        startedAtMs = c.getLong(4),
                        endedAtMs = c.getLong(5),
                        durationMs = c.getLong(6),
                        totalClicks = c.getLong(7),
                        completedCycles = c.getLong(8),
                        stopReason = c.getString(9),
                        dateKey = c.getString(10)
                    )
                )
            }
        }
        return result
    }

    fun deleteExecutionRun(runId: String) {
        writableDatabase.delete("execution_runs", "id = ?", arrayOf(runId))
    }

    fun replaceExecutionRuns(runs: List<ExecutionRunRecord>) {
        inTransaction { db ->
            db.delete("execution_runs", null, null)
            runs.forEach { record ->
                val cv = ContentValues().apply {
                    put("id", record.id)
                    if (record.presetId != null) put("preset_id", record.presetId) else putNull("preset_id")
                    put("preset_name", record.presetName)
                    put("mode", record.mode.name)
                    put("started_at", record.startedAtMs)
                    put("ended_at", record.endedAtMs)
                    put("duration_ms", record.durationMs)
                    put("total_clicks", record.totalClicks)
                    put("completed_cycles", record.completedCycles)
                    put("stop_reason", record.stopReason)
                    put("date_key", record.dateKey)
                }
                db.insertWithOnConflict("execution_runs", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
        }
    }

    fun upsertExecutionRuns(runs: List<ExecutionRunRecord>) {
        if (runs.isEmpty()) return
        inTransaction { db ->
            runs.forEach { record ->
                val cv = ContentValues().apply {
                    put("id", record.id)
                    if (record.presetId != null) put("preset_id", record.presetId) else putNull("preset_id")
                    put("preset_name", record.presetName)
                    put("mode", record.mode.name)
                    put("started_at", record.startedAtMs)
                    put("ended_at", record.endedAtMs)
                    put("duration_ms", record.durationMs)
                    put("total_clicks", record.totalClicks)
                    put("completed_cycles", record.completedCycles)
                    put("stop_reason", record.stopReason)
                    put("date_key", record.dateKey)
                }
                db.insertWithOnConflict("execution_runs", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
        }
    }

    fun clearExecutionRuns() {
        writableDatabase.delete("execution_runs", null, null)
    }

    fun countExecutionRuns(): Int {
        return readableDatabase.rawQuery("SELECT COUNT(*) FROM execution_runs", null).use { c ->
            if (c.moveToFirst()) c.getInt(0) else 0
        }
    }

    fun insertSnapshot(reason: String, presetCount: Int, runCount: Int, payloadJson: String): Long {
        return inTransaction { db ->
            val cv = ContentValues().apply {
                put("created_at", System.currentTimeMillis())
                put("reason", reason)
                put("preset_count", presetCount)
                put("run_count", runCount)
                put("payload_json", payloadJson)
            }
            val id = db.insert("snapshots", null, cv)
            db.execSQL(
                """
                DELETE FROM snapshots
                WHERE id NOT IN (
                    SELECT id FROM snapshots ORDER BY id DESC LIMIT $MAX_SNAPSHOTS
                )
                """.trimIndent()
            )
            id
        }
    }

    fun listSnapshots(): List<BackupSnapshotMeta> {
        val list = mutableListOf<BackupSnapshotMeta>()
        readableDatabase.rawQuery(
            "SELECT id, created_at, reason, preset_count, run_count FROM snapshots ORDER BY id DESC LIMIT $MAX_SNAPSHOTS",
            null
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    BackupSnapshotMeta(
                        id = c.getLong(0),
                        createdAtMs = c.getLong(1),
                        reason = c.getString(2),
                        presetCount = c.getInt(3),
                        runCount = c.getInt(4)
                    )
                )
            }
        }
        return list
    }

    fun readSnapshotPayload(snapshotId: Long): String? {
        readableDatabase.rawQuery(
            "SELECT payload_json FROM snapshots WHERE id = ?",
            arrayOf(snapshotId.toString())
        ).use { c ->
            return if (c.moveToFirst()) c.getString(0) else null
        }
    }

    data class PresetRow(
        val id: String,
        val isPinned: Boolean,
        val isArchived: Boolean,
        val mode: ClickMode,
        val createdAtMs: Long,
        val lastRunAtMs: Long?,
        val payloadJson: String
    )

    companion object {
        const val DB_NAME = "autoclicker.db"
        const val DB_VERSION = 1
        const val MAX_SNAPSHOTS = 7

        @Volatile
        private var INSTANCE: AutoClickerDatabase? = null

        fun getInstance(context: Context): AutoClickerDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: AutoClickerDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
