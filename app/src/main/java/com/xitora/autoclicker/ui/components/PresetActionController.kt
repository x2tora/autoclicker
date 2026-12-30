package com.xitora.autoclicker.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.xitora.autoclicker.domain.ReportCalculator
import com.xitora.autoclicker.model.ClickPreset
import com.xitora.autoclicker.util.ShareCardGenerator
import dev.irisui.popups.IrisDialog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Shared controller consolidating preset clipboard copy, off-main PNG share card rendering,
 * QR share dialog state (with cache cleanup), and delete confirmation across screens.
 */
@Stable
class PresetActionController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onExportPresetJson: (String, Boolean) -> String?,
    private val onDeletePreset: (String) -> Unit,
    private val onFeedback: (String) -> Unit,
    private val deleteDialogMessage: (ClickPreset) -> String,
    private val deleteFeedbackMessage: String = "프리셋을 삭제했습니다.",
) {
    var showDeleteDialog by mutableStateOf(false)
        private set
    var deleteTarget by mutableStateOf<ClickPreset?>(null)
        private set

    var showQrDialog by mutableStateOf(false)
        private set
    var qrTarget by mutableStateOf<ClickPreset?>(null)
        private set
    private var qrPayloadLoader by mutableStateOf<(suspend () -> Pair<String, String>)?>(null)

    fun copyCode(preset: ClickPreset) {
        val code = preset.shortCode.ifBlank { ReportCalculator.generateShortCode(preset.id, preset.mode) }
        copyCodeText(code)
    }

    fun copyCodeText(code: String) {
        copyText("macro_code", code, "코드 $code 복사됨")
    }

    fun copyPresetJson(presetId: String, includeImages: Boolean = true) {
        scope.launch {
            val exported = withContext(Dispatchers.IO) { onExportPresetJson(presetId, includeImages) }
            if (exported != null) {
                copyText("preset_json", exported, "프리셋 JSON을 복사했습니다.")
            }
        }
    }

    fun copyJsonText(rawJson: String, feedbackMessage: String = "JSON을 클립보드에 복사했습니다.") {
        copyText("preset_json", rawJson, feedbackMessage)
    }

    private fun copyText(label: String, text: String, feedbackMessage: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        onFeedback(feedbackMessage)
    }

    fun sharePngCard(preset: ClickPreset, isDark: Boolean) {
        scope.launch {
            val file = withContext(Dispatchers.IO) {
                runCatching {
                    ShareCardGenerator.renderPresetSummaryPng(context, preset, isDark)
                }.getOrNull()
            }
            if (file != null) {
                ShareCardGenerator.shareFile(context, file, "image/png", "요약 카드 공유")
            } else {
                onFeedback("요약 카드를 생성할 수 없습니다.")
            }
        }
    }

    fun requestQrShare(
        preset: ClickPreset,
        payloadLoader: (suspend () -> Pair<String, String>)? = null,
    ) {
        qrTarget = preset
        qrPayloadLoader = payloadLoader
        showQrDialog = true
    }

    fun dismissQrDialog() {
        showQrDialog = false
        scope.launch(Dispatchers.IO) {
            ShareCardGenerator.cleanupShareCache(context, prefix = "qr_")
        }
    }

    fun requestDelete(preset: ClickPreset) {
        deleteTarget = preset
        showDeleteDialog = true
    }

    fun dismissDeleteDialog() {
        showDeleteDialog = false
    }

    fun confirmDelete() {
        val target = deleteTarget
        showDeleteDialog = false
        if (target != null) {
            onDeletePreset(target.id)
            if (deleteFeedbackMessage.isNotEmpty()) {
                onFeedback(deleteFeedbackMessage)
            }
        }
    }

    @Composable
    fun Dialogs() {
        IrisDialog(
            visible = showDeleteDialog && deleteTarget != null,
            onDismissRequest = { dismissDeleteDialog() },
            title = "프리셋 삭제",
            message = deleteTarget?.let(deleteDialogMessage),
            confirmText = "삭제",
            dismissText = "취소",
            destructive = true,
            onConfirm = { confirmDelete() },
        )

        val currentQr = qrTarget
        val customLoader = qrPayloadLoader
        val payloads by produceState(
            initialValue = "" to "",
            key1 = currentQr,
            key2 = customLoader,
            key3 = showQrDialog,
        ) {
            if (!showQrDialog || currentQr == null) {
                value = "" to ""
                return@produceState
            }
            value = withContext(Dispatchers.IO) {
                if (customLoader != null) {
                    customLoader()
                } else {
                    val full = onExportPresetJson(currentQr.id, true).orEmpty()
                    val compact = onExportPresetJson(currentQr.id, false).orEmpty()
                    full to compact
                }
            }
        }
        QrShareDialog(
            visible = showQrDialog,
            preset = currentQr,
            fullJson = payloads.first,
            compactJson = payloads.second,
            onDismiss = { dismissQrDialog() },
            onFeedback = onFeedback,
        )
    }

    fun cleanupCache() {
        scope.launch(Dispatchers.IO) {
            ShareCardGenerator.cleanupShareCache(context)
        }
    }
}

@Composable
fun rememberPresetActionController(
    onExportPresetJson: (String, Boolean) -> String?,
    onDeletePreset: (String) -> Unit,
    onFeedback: (String) -> Unit,
    deleteDialogMessage: (ClickPreset) -> String = { "'${it.name}'을(를) 삭제합니다. 삭제 전 자동 백업이 저장됩니다." },
    deleteFeedbackMessage: String = "프리셋을 삭제했습니다.",
): PresetActionController {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val controller = remember(context, scope, onExportPresetJson, onDeletePreset, onFeedback, deleteDialogMessage, deleteFeedbackMessage) {
        PresetActionController(
            context = context,
            scope = scope,
            onExportPresetJson = onExportPresetJson,
            onDeletePreset = onDeletePreset,
            onFeedback = onFeedback,
            deleteDialogMessage = deleteDialogMessage,
            deleteFeedbackMessage = deleteFeedbackMessage,
        )
    }
    DisposableEffect(controller) {
        onDispose {
            controller.cleanupCache()
        }
    }
    return controller
}
