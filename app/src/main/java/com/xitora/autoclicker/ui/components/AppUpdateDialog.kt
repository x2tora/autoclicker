package com.xitora.autoclicker.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.xitora.autoclicker.ui.components.tora.ToraButton
import com.xitora.autoclicker.ui.components.tora.ToraButtonStyle
import com.xitora.autoclicker.ui.components.tora.ToraDialog
import com.xitora.autoclicker.ui.theme.ToraTheme
import com.xitora.autoclicker.update.RemoteReleaseInfo
import java.util.Locale

sealed interface AppUpdatePhase {
    data object Idle : AppUpdatePhase
    data class Available(val release: RemoteReleaseInfo) : AppUpdatePhase
    data class Downloading(
        val release: RemoteReleaseInfo,
        val progress: Float,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : AppUpdatePhase
    data class ReadyToInstall(
        val release: RemoteReleaseInfo,
        val needsPermission: Boolean
    ) : AppUpdatePhase
    data class Error(
        val release: RemoteReleaseInfo,
        val message: String
    ) : AppUpdatePhase
}

data class AppUpdateUiState(
    val currentVersionName: String,
    val isChecking: Boolean = false,
    val showDialog: Boolean = false,
    val phase: AppUpdatePhase = AppUpdatePhase.Idle,
    val lastStatusNote: String? = null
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
    onOpenInstallPermission: () -> Unit
) {
    if (!uiState.showDialog) return
    val colors = ToraTheme.colors

    val title = when (val phase = uiState.phase) {
        is AppUpdatePhase.Available -> "새 버전 v${phase.release.versionName}"
        is AppUpdatePhase.Downloading -> "업데이트 다운로드 중"
        is AppUpdatePhase.ReadyToInstall -> "설치 준비 완료"
        is AppUpdatePhase.Error -> "업데이트 오류"
        AppUpdatePhase.Idle -> "앱 업데이트"
    }

    ToraDialog(
        onDismissRequest = {
            if (uiState.phase !is AppUpdatePhase.Downloading) onDismiss()
        },
        title = title,
        subtitle = "현재 버전 v${uiState.currentVersionName}",
        content = {
            when (val phase = uiState.phase) {
                is AppUpdatePhase.Available -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surfaceSecondary)
                            .padding(12.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val notes = phase.release.releaseNotes.ifBlank { "릴리즈 노트가 없습니다." }
                        BasicText(
                            text = notes,
                            style = ToraTheme.typography.bodyMedium.copy(color = colors.textSecondary)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    BasicText(
                        text = "APK 크기 ${formatMb(phase.release.selectedAsset.sizeBytes)}",
                        style = ToraTheme.typography.bodySmall.copy(
                            color = colors.textTertiary,
                            fontFeatureSettings = "tnum"
                        )
                    )
                }
                is AppUpdatePhase.Downloading -> {
                    val pct = (phase.progress * 100f).toInt().coerceIn(0, 100)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(colors.surfaceSecondary)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(phase.progress.coerceIn(0.02f, 1f))
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(colors.brand)
                            )
                        }
                        BasicText(
                            text = "$pct%  ·  ${formatMb(phase.downloadedBytes)} / ${formatMb(phase.totalBytes)}",
                            style = ToraTheme.typography.bodySmall.copy(
                                color = colors.textSecondary,
                                fontFeatureSettings = "tnum"
                            )
                        )
                    }
                }
                is AppUpdatePhase.ReadyToInstall -> {
                    BasicText(
                        text = if (phase.needsPermission) {
                            "출처를 알 수 없는 앱 설치 권한을 허용한 뒤 다시 설치를 눌러주세요."
                        } else {
                            "다운로드가 완료되었습니다. 설치를 계속 진행하세요."
                        },
                        style = ToraTheme.typography.bodyLarge.copy(color = colors.textSecondary)
                    )
                }
                is AppUpdatePhase.Error -> {
                    BasicText(
                        text = phase.message,
                        style = ToraTheme.typography.bodyLarge.copy(color = colors.error)
                    )
                }
                AppUpdatePhase.Idle -> Unit
            }
        },
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (val phase = uiState.phase) {
                    is AppUpdatePhase.Available -> {
                        ToraButton(
                            text = "나중에",
                            onClick = onDismiss,
                            style = ToraButtonStyle.SECONDARY,
                            modifier = Modifier.weight(1f)
                        )
                        ToraButton(
                            text = "다운로드",
                            onClick = onDownload,
                            style = ToraButtonStyle.PRIMARY,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    is AppUpdatePhase.Downloading -> {
                        ToraButton(
                            text = "다운로드 중...",
                            onClick = {},
                            enabled = false,
                            style = ToraButtonStyle.SECONDARY,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    is AppUpdatePhase.ReadyToInstall -> {
                        ToraButton(
                            text = "닫기",
                            onClick = onDismiss,
                            style = ToraButtonStyle.SECONDARY,
                            modifier = Modifier.weight(1f)
                        )
                        if (phase.needsPermission) {
                            ToraButton(
                                text = "권한 설정",
                                onClick = onOpenInstallPermission,
                                style = ToraButtonStyle.PRIMARY,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            ToraButton(
                                text = "설치",
                                onClick = onRetryInstall,
                                style = ToraButtonStyle.PRIMARY,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    is AppUpdatePhase.Error -> {
                        ToraButton(
                            text = "닫기",
                            onClick = onDismiss,
                            style = ToraButtonStyle.SECONDARY,
                            modifier = Modifier.weight(1f)
                        )
                        ToraButton(
                            text = "재시도",
                            onClick = onDownload,
                            style = ToraButtonStyle.PRIMARY,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    AppUpdatePhase.Idle -> {
                        ToraButton(
                            text = "닫기",
                            onClick = onDismiss,
                            style = ToraButtonStyle.SECONDARY,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    )
}
