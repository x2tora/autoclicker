package com.xitora.autoclicker.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.xitora.autoclicker.update.RemoteReleaseInfo
import dev.irisui.buttons.IrisPrimaryButton
import dev.irisui.buttons.IrisSecondaryButton
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.inputs.IrisProgressBar
import dev.irisui.popups.IrisDialogContainer
import java.util.Locale

sealed interface AppUpdatePhase {
    data object Idle : AppUpdatePhase
    data class Available(val release: RemoteReleaseInfo) : AppUpdatePhase
    data class Downloading(
        val release: RemoteReleaseInfo,
        val progress: Float,
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : AppUpdatePhase
    data class ReadyToInstall(
        val release: RemoteReleaseInfo,
        val needsPermission: Boolean,
    ) : AppUpdatePhase
    data class Error(
        val release: RemoteReleaseInfo,
        val message: String,
    ) : AppUpdatePhase
}

data class AppUpdateUiState(
    val currentVersionName: String,
    val isChecking: Boolean = false,
    val showDialog: Boolean = false,
    val phase: AppUpdatePhase = AppUpdatePhase.Idle,
    val lastStatusNote: String? = null,
)

private fun formatMb(bytes: Long): String {
    if (bytes <= 0L) return "0.0 MB"
    return String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
}

@Composable
fun AppUpdateDialog(
    uiState: AppUpdateUiState,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
    onRetryInstall: () -> Unit,
    onOpenInstallPermission: () -> Unit,
) {
    val colors = IrisTheme.colors
    val title = when (val phase = uiState.phase) {
        is AppUpdatePhase.Available -> "새 버전 v${phase.release.versionName}"
        is AppUpdatePhase.Downloading -> "업데이트 다운로드 중"
        is AppUpdatePhase.ReadyToInstall -> "설치 준비 완료"
        is AppUpdatePhase.Error -> "업데이트 오류"
        AppUpdatePhase.Idle -> "앱 업데이트"
    }

    IrisDialogContainer(
        visible = uiState.showDialog,
        onDismissRequest = {
            if (uiState.phase !is AppUpdatePhase.Downloading) onDismiss()
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            IrisText(
                text = title,
                style = IrisTheme.typography.dialogTitle,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            IrisText(
                text = "현재 버전 v${uiState.currentVersionName}",
                style = IrisTheme.typography.bodySmall,
                color = colors.contentSecondary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))

            when (val phase = uiState.phase) {
                is AppUpdatePhase.Available -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                            .clip(IrisTheme.shapes.field)
                            .background(colors.surfaceElevated)
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val notes = phase.release.releaseNotes.ifBlank { "릴리즈 노트가 없습니다." }
                        IrisText(
                            text = notes,
                            style = IrisTheme.typography.bodySmall,
                            color = colors.content,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    IrisText(
                        text = "APK 크기 ${formatMb(phase.release.selectedAsset.sizeBytes)}",
                        style = IrisTheme.typography.caption.copy(fontFeatureSettings = "tnum"),
                        color = colors.contentSecondary,
                    )
                }
                is AppUpdatePhase.Downloading -> {
                    val pct = (phase.progress * 100f).toInt().coerceIn(0, 100)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        IrisProgressBar(
                            progress = phase.progress.coerceIn(0f, 1f),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        IrisText(
                            text = "$pct%  ·  ${formatMb(phase.downloadedBytes)} / ${formatMb(phase.totalBytes)}",
                            style = IrisTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = colors.contentSecondary,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                is AppUpdatePhase.ReadyToInstall -> {
                    IrisText(
                        text = if (phase.needsPermission) {
                            "출처를 알 수 없는 앱 설치 권한을 허용한 뒤 다시 설치를 눌러주세요."
                        } else {
                            "다운로드가 완료되었습니다. 설치를 계속 진행하세요."
                        },
                        style = IrisTheme.typography.bodySmall,
                        color = colors.contentSecondary,
                        textAlign = TextAlign.Center,
                    )
                }
                is AppUpdatePhase.Error -> {
                    IrisText(
                        text = phase.message,
                        style = IrisTheme.typography.bodySmall,
                        color = colors.destructive,
                        textAlign = TextAlign.Center,
                    )
                }
                AppUpdatePhase.Idle -> Unit
            }

            Spacer(Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (val phase = uiState.phase) {
                    is AppUpdatePhase.Available -> {
                        IrisSecondaryButton(
                            text = "나중에",
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                        )
                        IrisPrimaryButton(
                            text = "다운로드",
                            onClick = onDownload,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    is AppUpdatePhase.Downloading -> {
                        IrisSecondaryButton(
                            text = "다운로드 중...",
                            onClick = {},
                            enabled = false,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    is AppUpdatePhase.ReadyToInstall -> {
                        IrisSecondaryButton(
                            text = "닫기",
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                        )
                        if (phase.needsPermission) {
                            IrisPrimaryButton(
                                text = "권한 설정",
                                onClick = onOpenInstallPermission,
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            IrisPrimaryButton(
                                text = "설치",
                                onClick = onRetryInstall,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    is AppUpdatePhase.Error -> {
                        IrisSecondaryButton(
                            text = "닫기",
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                        )
                        IrisPrimaryButton(
                            text = "재시도",
                            onClick = onDownload,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    AppUpdatePhase.Idle -> {
                        IrisSecondaryButton(
                            text = "닫기",
                            onClick = onDismiss,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}
