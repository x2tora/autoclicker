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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.xitora.autoclicker.model.ClickPreset
import com.xitora.autoclicker.ui.components.tora.ToraButton
import com.xitora.autoclicker.ui.components.tora.ToraButtonStyle
import com.xitora.autoclicker.ui.components.tora.ToraDialog
import com.xitora.autoclicker.ui.icons.ToraIcons
import com.xitora.autoclicker.ui.theme.ToraTheme
import com.xitora.autoclicker.util.ShareCardGenerator

@Composable
fun QrShareDialog(
    preset: ClickPreset,
    fullJson: String,
    compactJson: String,
    onDismiss: () -> Unit,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val colors = ToraTheme.colors

    // QR code reliably holds ~2000 bytes in UTF-8; use compact preset JSON without embedded images when larger
    val isTruncatedToCompact = fullJson.toByteArray(Charsets.UTF_8).size > 1900
    val qrPayload = if (isTruncatedToCompact) compactJson else fullJson
    val qrBitmap: Bitmap? = remember(qrPayload) {
        ShareCardGenerator.generateQrBitmap(qrPayload, 720)
    }

    DisposableEffect(qrBitmap) {
        onDispose {
            // Leave GC safe or recycle if needed
        }
    }

    ToraDialog(
        onDismissRequest = onDismiss,
        title = "QR 코드 공유",
        subtitle = "${preset.name} (${preset.shortCode})",
        content = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(220.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White)
                        .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (qrBitmap != null) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "QR 코드",
                            modifier = Modifier.size(196.dp)
                        )
                    } else {
                        BasicText(
                            text = "데이터가 너무 커서 QR을 생성할 수 없습니다.\nJSON 복사를 이용해 주세요.",
                            style = ToraTheme.typography.bodySmall.copy(color = colors.textSecondary)
                        )
                    }
                }
                if (isTruncatedToCompact) {
                    BasicText(
                        text = "이미지 데이터가 포함되어 설정 메타데이터만 QR에 담았습니다. 이미지 포함 공유는 JSON 복사를 사용하세요.",
                        style = ToraTheme.typography.bodySmall.copy(color = colors.warning)
                    )
                }
            }
        },
        footer = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ToraButton(
                        text = "JSON 복사",
                        icon = ToraIcons.Copy,
                        style = ToraButtonStyle.SECONDARY,
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("preset_json", fullJson))
                            onFeedback("프리셋 JSON을 복사했습니다.")
                        },
                        modifier = Modifier.weight(1f)
                    )
                    ToraButton(
                        text = "QR 이미지 공유",
                        icon = ToraIcons.Share,
                        style = ToraButtonStyle.PRIMARY,
                        enabled = qrBitmap != null,
                        onClick = {
                            if (qrBitmap != null) {
                                val file = ShareCardGenerator.saveBitmapPng(
                                    context,
                                    qrBitmap,
                                    "qr_${preset.shortCode.ifBlank { preset.id.take(8) }}.png"
                                )
                                ShareCardGenerator.shareFile(context, file, "image/png", "QR 코드 공유")
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(2.dp))
                ToraButton(
                    text = "닫기",
                    style = ToraButtonStyle.GHOST,
                    height = 40.dp,
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    )
}
