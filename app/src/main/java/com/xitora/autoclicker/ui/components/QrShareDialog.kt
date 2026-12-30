package com.xitora.autoclicker.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.xitora.autoclicker.model.ClickPreset
import com.xitora.autoclicker.ui.icons.SolarIcons
import com.xitora.autoclicker.ui.theme.iris.IrisDesign
import com.xitora.autoclicker.ui.theme.rememberAppSemanticColors
import com.xitora.autoclicker.util.ShareCardGenerator
import dev.irisui.buttons.IrisPrimaryButton
import dev.irisui.buttons.IrisSecondaryButton
import dev.irisui.buttons.IrisTextButton
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.popups.IrisDialogContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun QrShareDialog(
    visible: Boolean,
    preset: ClickPreset?,
    fullJson: String,
    compactJson: String,
    onDismiss: () -> Unit,
    onFeedback: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = IrisTheme.colors
    val surfaces = IrisDesign.surfaces
    val spacing = IrisDesign.spacing
    val semantic = rememberAppSemanticColors()

    // Keep the last non-null preset and payloads cached while the dialog exit animation runs.
    var lastPreset by remember { mutableStateOf(preset) }
    var lastFullJson by remember { mutableStateOf(fullJson) }
    var lastCompactJson by remember { mutableStateOf(compactJson) }
    if (preset != null) {
        lastPreset = preset
        lastFullJson = fullJson
        lastCompactJson = compactJson
    }

    val activePreset = lastPreset
    val activeFullJson = lastFullJson
    val activeCompactJson = lastCompactJson

    val isTruncatedToCompact = activeFullJson.toByteArray(Charsets.UTF_8).size > 1900
    val qrPayload = if (isTruncatedToCompact) activeCompactJson else activeFullJson

    val qrState by produceState<Pair<String, Bitmap?>?>(initialValue = null, key1 = qrPayload, key2 = visible) {
        if (!visible || qrPayload.isBlank()) {
            return@produceState
        }
        val generated = withContext(Dispatchers.Default) {
            ShareCardGenerator.generateQrBitmap(qrPayload, 720)
        }
        value = qrPayload to generated
    }
    val qrResolved = qrState?.first == qrPayload
    val qrBitmap: Bitmap? = if (qrResolved) qrState?.second else null

    DisposableEffect(qrBitmap) {
        onDispose {
            if (qrBitmap != null && !qrBitmap.isRecycled) {
                qrBitmap.recycle()
            }
        }
    }

    LaunchedEffect(visible) {
        if (!visible) {
            withContext(Dispatchers.IO) {
                ShareCardGenerator.cleanupShareCache(context, prefix = "qr_")
            }
        }
    }

    IrisDialogContainer(
        visible = visible && activePreset != null,
        onDismissRequest = onDismiss,
    ) {
        if (activePreset != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(spacing.lg),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                IrisText(
                    text = "QR 코드 공유",
                    style = IrisDesign.type.titleMedium,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(spacing.xxs))
                IrisText(
                    text = "${activePreset.name} (${activePreset.shortCode})",
                    style = IrisDesign.type.numericBodySmall,
                    color = colors.contentSecondary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(spacing.md))

                val qrShape = IrisDesign.shapes.sm
                Box(
                    modifier = Modifier
                        .size(220.dp)
                        .clip(qrShape)
                        .background(surfaces.qrPaper)
                        .border(0.5.dp, surfaces.hairline, qrShape)
                        .padding(spacing.sm),
                    contentAlignment = Alignment.Center,
                ) {
                    if (qrBitmap != null && !qrBitmap.isRecycled) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "QR 코드",
                            modifier = Modifier.size(196.dp),
                        )
                    } else if (qrResolved && qrPayload.isNotBlank()) {
                        IrisText(
                            text = "데이터가 너무 커서 QR을 생성할 수 없습니다.\nJSON 복사를 이용해 주세요.",
                            style = IrisDesign.type.bodySmall,
                            color = surfaces.qrInk.copy(alpha = 0.72f),
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                if (isTruncatedToCompact) {
                    Spacer(Modifier.height(spacing.sm))
                    IrisText(
                        text = "이미지 데이터가 포함되어 설정 메타데이터만 QR에 담았습니다. 이미지 포함 공유는 JSON 복사를 사용하세요.",
                        style = IrisDesign.type.caption,
                        color = semantic.warning,
                        textAlign = TextAlign.Center,
                    )
                }

                Spacer(Modifier.height(spacing.lg))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    IrisSecondaryButton(
                        text = "JSON 복사",
                        leadingIcon = SolarIcons.Copy,
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("preset_json", activeFullJson))
                            onFeedback("프리셋 JSON을 복사했습니다.")
                        },
                        modifier = Modifier.weight(1f),
                    )
                    IrisPrimaryButton(
                        text = "QR 공유",
                        leadingIcon = SolarIcons.Share,
                        enabled = qrBitmap != null && !qrBitmap.isRecycled,
                        onClick = {
                            val code = activePreset.shortCode.ifBlank { activePreset.id.take(8) }
                            val payloadSnapshot = qrPayload
                            scope.launch {
                                val file = withContext(Dispatchers.IO) {
                                    val bmp = ShareCardGenerator.generateQrBitmap(payloadSnapshot, 720)
                                        ?: return@withContext null
                                    try {
                                        ShareCardGenerator.saveBitmapPng(context, bmp, "qr_$code.png")
                                    } finally {
                                        bmp.recycle()
                                    }
                                }
                                if (file != null) {
                                    ShareCardGenerator.shareFile(context, file, "image/png", "QR 코드 공유")
                                } else {
                                    onFeedback("QR 이미지를 생성할 수 없습니다.")
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(spacing.xs))
                IrisTextButton(
                    text = "닫기",
                    onClick = onDismiss,
                    color = colors.contentSecondary,
                )
            }
        }
    }
}
