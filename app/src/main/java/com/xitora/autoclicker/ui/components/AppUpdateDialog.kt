package com.xitora.autoclicker.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.xitora.autoclicker.R
import com.xitora.autoclicker.ui.theme.iris.IrisDesign
import com.xitora.autoclicker.ui.theme.iris.IrisShimmerSkeleton
import com.xitora.autoclicker.update.RemoteReleaseInfo
import dev.irisui.buttons.IrisPrimaryButton
import dev.irisui.buttons.IrisSecondaryButton
import dev.irisui.content.IrisMarkdownText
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

private enum class UpdatePhaseKey {
    IDLE,
    AVAILABLE,
    DOWNLOADING,
    READY,
    ERROR,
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
    val surfaces = IrisDesign.surfaces
    val spacing = IrisDesign.spacing
    val motion = IrisDesign.motion
    val phaseKey = when (uiState.phase) {
        AppUpdatePhase.Idle -> UpdatePhaseKey.IDLE
        is AppUpdatePhase.Available -> UpdatePhaseKey.AVAILABLE
        is AppUpdatePhase.Downloading -> UpdatePhaseKey.DOWNLOADING
        is AppUpdatePhase.ReadyToInstall -> UpdatePhaseKey.READY
        is AppUpdatePhase.Error -> UpdatePhaseKey.ERROR
    }
    val title = when (val phase = uiState.phase) {
        is AppUpdatePhase.Available -> stringResource(R.string.update_title_available)
        is AppUpdatePhase.Downloading -> stringResource(R.string.update_title_downloading)
        is AppUpdatePhase.ReadyToInstall -> if (phase.needsPermission) {
            stringResource(R.string.update_title_ready_permission)
        } else {
            stringResource(R.string.update_title_ready)
        }
        is AppUpdatePhase.Error -> stringResource(R.string.update_title_error)
        AppUpdatePhase.Idle -> stringResource(R.string.update_title_idle)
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
                .padding(spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            IrisText(
                text = title,
                style = IrisDesign.type.titleMedium,
                textAlign = TextAlign.Center,
            )
            if (uiState.phase !is AppUpdatePhase.Available) {
                Spacer(Modifier.height(spacing.xxs))
                IrisText(
                    text = stringResource(R.string.update_current_version, uiState.currentVersionName),
                    style = IrisDesign.type.numericBodySmall,
                    color = colors.contentSecondary,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(spacing.md))

            AnimatedContent(
                targetState = phaseKey,
                transitionSpec = { motion.stateTransition() },
                label = "updatePhaseBody",
            ) { currentKey ->
                when (currentKey) {
                    UpdatePhaseKey.AVAILABLE -> {
                        val phase = uiState.phase as? AppUpdatePhase.Available ?: return@AnimatedContent
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            IrisText(
                                text = "v${uiState.currentVersionName} → v${phase.release.versionName}",
                                style = IrisDesign.type.numericTitle,
                                color = colors.accentText,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            IrisText(
                                text = stringResource(
                                    R.string.update_abi_label,
                                    phase.release.matchedAbiLabel,
                                    formatMb(phase.release.selectedAsset.sizeBytes),
                                ),
                                style = IrisDesign.type.numericCaption,
                                color = colors.contentSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            val notesShape = IrisDesign.shapes.sm
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 240.dp)
                                    .clip(notesShape)
                                    .background(surfaces.surfaceElevated)
                                    .border(0.5.dp, surfaces.hairline, notesShape)
                                    .verticalScroll(rememberScrollState())
                                    .padding(spacing.sm),
                            ) {
                                val notes = phase.release.releaseNotes.ifBlank {
                                    stringResource(R.string.update_default_notes)
                                }
                                IrisMarkdownText(markdown = notes)
                            }
                        }
                    }
                    UpdatePhaseKey.DOWNLOADING -> {
                        val phase = uiState.phase as? AppUpdatePhase.Downloading ?: return@AnimatedContent
                        val clamped = phase.progress.coerceIn(0f, 1f)
                        val pct = (clamped * 100f).toInt().coerceIn(0, 100)
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            AnimatedContent(
                                targetState = clamped <= 0.01f,
                                transitionSpec = { motion.stateTransition() },
                                label = "downloadBarState",
                            ) { indeterminate ->
                                if (indeterminate) {
                                    IrisShimmerSkeleton(
                                        modifier = Modifier.fillMaxWidth().height(8.dp),
                                        shape = IrisDesign.shapes.pill,
                                    )
                                } else {
                                    IrisProgressBar(
                                        progress = clamped,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                            IrisText(
                                text = if (clamped <= 0.01f) stringResource(R.string.update_preparing_download)
                                else "$pct%  ·  ${formatMb(phase.downloadedBytes)} / ${formatMb(phase.totalBytes)}",
                                style = IrisDesign.type.numericBodySmall,
                                color = colors.contentSecondary,
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    UpdatePhaseKey.READY -> {
                        val phase = uiState.phase as? AppUpdatePhase.ReadyToInstall ?: return@AnimatedContent
                        IrisText(
                            text = if (phase.needsPermission) {
                                stringResource(R.string.update_permission_message)
                            } else {
                                stringResource(R.string.update_ready_message)
                            },
                            style = IrisDesign.type.bodySmall,
                            color = colors.contentSecondary,
                            textAlign = TextAlign.Center,
                        )
                    }
                    UpdatePhaseKey.ERROR -> {
                        val phase = uiState.phase as? AppUpdatePhase.Error ?: return@AnimatedContent
                        IrisText(
                            text = phase.message,
                            style = IrisDesign.type.bodySmall,
                            color = colors.destructive,
                            textAlign = TextAlign.Center,
                        )
                    }
                    UpdatePhaseKey.IDLE -> Unit
                }
            }

            Spacer(Modifier.height(spacing.lg))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                when (val phase = uiState.phase) {
                    is AppUpdatePhase.Available -> {
                        IrisSecondaryButton(
                            text = stringResource(R.string.action_later),
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                        )
                        IrisPrimaryButton(
                            text = stringResource(R.string.action_update),
                            onClick = onDownload,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    is AppUpdatePhase.Downloading -> {
                        IrisSecondaryButton(
                            text = stringResource(R.string.update_downloading_button),
                            onClick = {},
                            enabled = false,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    is AppUpdatePhase.ReadyToInstall -> {
                        IrisSecondaryButton(
                            text = stringResource(R.string.action_close),
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                        )
                        if (phase.needsPermission) {
                            IrisPrimaryButton(
                                text = stringResource(R.string.action_permission_settings),
                                onClick = onOpenInstallPermission,
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            IrisPrimaryButton(
                                text = stringResource(R.string.action_install),
                                onClick = onRetryInstall,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    is AppUpdatePhase.Error -> {
                        IrisSecondaryButton(
                            text = stringResource(R.string.action_close),
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                        )
                        IrisPrimaryButton(
                            text = stringResource(R.string.action_retry),
                            onClick = onDownload,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    AppUpdatePhase.Idle -> {
                        IrisSecondaryButton(
                            text = stringResource(R.string.action_close),
                            onClick = onDismiss,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}
