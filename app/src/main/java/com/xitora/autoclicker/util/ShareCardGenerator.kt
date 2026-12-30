package com.xitora.autoclicker.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.xitora.autoclicker.BuildConfig
import com.xitora.autoclicker.domain.ClickEngineCalculator
import com.xitora.autoclicker.domain.ReportCalculator
import com.xitora.autoclicker.model.ClickMode
import com.xitora.autoclicker.model.ClickPreset
import java.io.File
import java.io.FileOutputStream

object ShareCardGenerator {

    private fun sharesDir(context: Context): File {
        return File(context.cacheDir, "shares").apply { mkdirs() }
    }

    /**
     * Removes stale temporary PNG/CSV files from cacheDir/shares/.
     */
    fun cleanupShareCache(context: Context, prefix: String? = null, maxAgeMs: Long = 3_600_000L) {
        runCatching {
            val dir = File(context.cacheDir, "shares")
            if (!dir.exists() || !dir.isDirectory) return
            val cutoff = System.currentTimeMillis() - maxAgeMs.coerceAtLeast(0L)
            dir.listFiles()?.forEach { file ->
                if (!file.isFile) return@forEach
                val matchesPrefix = prefix == null || file.name.startsWith(prefix)
                if (matchesPrefix && (maxAgeMs == 0L || file.lastModified() < cutoff)) {
                    runCatching { file.delete() }
                }
            }
        }
    }

    /**
     * Renders a crisp ColorOS 17 Iris summary PNG card (1080 x 680) for sharing.
     */
    fun renderPresetSummaryPng(
        context: Context,
        preset: ClickPreset,
        isDark: Boolean = false
    ): File {
        val w = 1080
        val h = 680
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgCanvas = if (isDark) Color.parseColor("#0B0A14") else Color.parseColor("#F4F3FA")
        val bgCard = if (isDark) Color.parseColor("#141222") else Color.parseColor("#FFFFFF")
        val bgSub = if (isDark) Color.parseColor("#25213B") else Color.parseColor("#EAE7F5")
        val borderCol = if (isDark) Color.parseColor("#24FFFFFF") else Color.parseColor("#0F000000")
        val textPrimary = if (isDark) Color.parseColor("#E6FFFFFF") else Color.parseColor("#E6000000")
        val textSecondary = if (isDark) Color.parseColor("#8AFFFFFF") else Color.parseColor("#8A000000")
        val textTertiary = if (isDark) Color.parseColor("#4DFFFFFF") else Color.parseColor("#42000000")
        val brand = if (isDark) Color.parseColor("#7A5AF8") else Color.parseColor("#6038FF")
        val brandSoft = if (isDark) Color.parseColor("#2E7A5AF8") else Color.parseColor("#1A6038FF")
        val onBrandSoft = if (isDark) Color.parseColor("#A892FF") else Color.parseColor("#522CE8")

        val modeColor = when (preset.mode) {
            ClickMode.SINGLE -> brand
            ClickMode.MULTI -> if (isDark) Color.parseColor("#FF9F0A") else Color.parseColor("#E07C00")
            ClickMode.SCENARIO -> if (isDark) Color.parseColor("#22D3EE") else Color.parseColor("#0891B2")
        }

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(bgCanvas)

        // Card container
        val cardRect = RectF(48f, 48f, (w - 48).toFloat(), (h - 48).toFloat())
        paint.color = bgCard
        paint.style = Paint.Style.FILL
        canvas.drawRoundRect(cardRect, 40f, 40f, paint)
        paint.color = borderCol
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        canvas.drawRoundRect(cardRect, 40f, 40f, paint)

        // Top mode accent pill
        val pillRect = RectF(96f, 96f, 340f, 152f)
        paint.style = Paint.Style.FILL
        paint.color = brandSoft
        canvas.drawRoundRect(pillRect, 14f, 14f, paint)
        paint.color = onBrandSoft
        paint.textSize = 26f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText(preset.mode.label, 120f, 133f, paint)

        // Short code
        val codeText = preset.shortCode.ifBlank { ReportCalculator.generateShortCode(preset.id, preset.mode) }
        paint.color = textTertiary
        paint.textSize = 26f
        paint.textAlign = Paint.Align.RIGHT
        paint.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        canvas.drawText(codeText, (w - 96).toFloat(), 133f, paint)
        paint.textAlign = Paint.Align.LEFT

        // Title
        paint.color = textPrimary
        paint.textSize = 54f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        val displayName = if (preset.name.length > 18) preset.name.take(18) + "…" else preset.name
        canvas.drawText(displayName, 96f, 240f, paint)

        // Tags line
        if (preset.tags.isNotEmpty()) {
            paint.color = textSecondary
            paint.textSize = 28f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            val tagsStr = preset.tags.take(4).joinToString("  ") { "#$it" }
            canvas.drawText(tagsStr, 96f, 294f, paint)
        }

        // Perforated boarding-pass divider
        val divY = 344f
        paint.color = borderCol
        paint.strokeWidth = 3f
        var dx = 96f
        while (dx < w - 96f) {
            canvas.drawLine(dx, divY, (dx + 16f).coerceAtMost(w - 96f), divY, paint)
            dx += 28f
        }
        // Side notches
        paint.color = bgCanvas
        paint.style = Paint.Style.FILL
        canvas.drawCircle(48f, divY, 22f, paint)
        canvas.drawCircle((w - 48).toFloat(), divY, 22f, paint)

        // 3-column metrics
        val intervalMs = ClickEngineCalculator.resolveIntervalMs(preset.timing.intervalValue, preset.timing.intervalUnit)
        val durationMs = ClickEngineCalculator.resolveDurationMs(preset.timing.durationValue, preset.timing.durationUnit)
        val spec3Label = when (preset.mode) {
            ClickMode.SINGLE -> "반복 규칙"
            ClickMode.MULTI -> "타겟 수"
            ClickMode.SCENARIO -> "시나리오 단계"
        }
        val spec3Value = when (preset.mode) {
            ClickMode.SINGLE -> preset.timing.repeatMode.shortLabel
            ClickMode.MULTI -> "${preset.targets.size}개"
            ClickMode.SCENARIO -> "${preset.scenarioSteps.size}단계"
        }

        val cols = listOf(
            "클릭 간격" to "${intervalMs}ms",
            "누름 시간" to "${durationMs}ms",
            spec3Label to spec3Value
        )
        val colW = (w - 192f - 40f) / 3f
        cols.forEachIndexed { idx, (label, value) ->
            val left = 96f + idx * (colW + 20f)
            val box = RectF(left, 392f, left + colW, 532f)
            paint.color = bgSub
            paint.style = Paint.Style.FILL
            canvas.drawRoundRect(box, 20f, 20f, paint)

            paint.color = textTertiary
            paint.textSize = 24f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            canvas.drawText(label, left + 26f, 440f, paint)

            paint.color = if (idx == 0) modeColor else textPrimary
            paint.textSize = 40f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText(value, left + 26f, 498f, paint)
        }

        // Footer
        paint.color = textTertiary
        paint.textSize = 24f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        val stats = "실행 ${preset.runCount}회  ·  누적 클릭 ${ReportCalculator.formatCompactNumber(preset.totalClicks)}"
        canvas.drawText(stats, 96f, 594f, paint)

        paint.color = brand
        paint.textAlign = Paint.Align.RIGHT
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("AutoClicker v${BuildConfig.VERSION_NAME}", (w - 96).toFloat(), 594f, paint)

        val outFile = File(sharesDir(context), "macro_card_${preset.shortCode.ifBlank { preset.id.take(8) }}.png")
        FileOutputStream(outFile).use { fos ->
            bmp.compress(Bitmap.CompressFormat.PNG, 96, fos)
        }
        bmp.recycle()
        return outFile
    }

    /**
     * Generates a crisp QR bitmap using ZXing Core (pure matrix encoder).
     */
    fun generateQrBitmap(payload: String, sizePx: Int = 720): Bitmap? {
        return runCatching {
            val hints = mapOf(
                EncodeHintType.CHARACTER_SET to "UTF-8",
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                EncodeHintType.MARGIN to 2
            )
            val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val pixels = IntArray(sizePx * sizePx)
            for (y in 0 until sizePx) {
                val offset = y * sizePx
                for (x in 0 until sizePx) {
                    pixels[offset + x] = if (matrix.get(x, y)) Color.parseColor("#111827") else Color.WHITE
                }
            }
            bmp.setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
            bmp
        }.getOrNull()
    }

    fun saveBitmapPng(context: Context, bitmap: Bitmap, filename: String): File {
        val outFile = File(sharesDir(context), filename)
        FileOutputStream(outFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
        }
        return outFile
    }

    fun writeCsvFile(context: Context, csvContent: String, filename: String): File {
        val outFile = File(sharesDir(context), filename)
        outFile.writeText(csvContent, Charsets.UTF_8)
        return outFile
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            val chooser = Intent.createChooser(intent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }
}
