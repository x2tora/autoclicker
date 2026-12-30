package com.xitora.autoclicker.data

import android.content.Context
import android.net.Uri
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

/**
 * Daily safety backup worker writing rolling JSON backups to the user-selected SAF directory.
 */
class AutoBackupWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val stateHolder = AutoClickerStateHolder.getInstance(applicationContext)
        stateHolder.loadSync()
        val treeUriStr = stateHolder.state.value.settings.autoBackupTreeUri
        if (treeUriStr.isNullOrBlank()) {
            return Result.success()
        }

        val now = System.currentTimeMillis()
        val payload = stateHolder.exportBackupJson()
        val outcome = AutoBackupManager.writeSafBackup(
            context = applicationContext,
            treeUri = Uri.parse(treeUriStr),
            payloadJson = payload,
            nowMs = now,
        )

        return outcome.fold(
            onSuccess = {
                stateHolder.updateLastAutoBackupMillisSilently(now)
                Result.success()
            },
            onFailure = { err ->
                if (err is SecurityException) {
                    Result.failure()
                } else if (runAttemptCount < 3) {
                    Result.retry()
                } else {
                    Result.failure()
                }
            },
        )
    }
}
