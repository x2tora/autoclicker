package com.xitora.autoclicker.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.util.LruCache
import android.view.Display
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.xitora.autoclicker.domain.ClickEngineCalculator
import com.xitora.autoclicker.model.MultiImageLogic
import com.xitora.autoclicker.model.NormalizedRect
import com.xitora.autoclicker.model.ScenarioStep
import com.xitora.autoclicker.model.ScenarioStepType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Provides Accessibility UI text detection and Android 11+ screenshot template matching
 * for conditional Scenario steps.
 */
object ScreenDetector {
    private const val MAX_TRAVERSED_NODES = 1500
    private const val MAX_SAVED_IMAGE_DIM = 1080
    private const val MATCH_SCALE = 0.35f
    private const val MAX_TEMPLATE_CACHE_ENTRIES = 12
    const val MIN_API30_SCREENSHOT_COOLDOWN_MS = 1050L
    private const val MAX_COOLDOWN_BACKOFF_MS = 2500L
    private const val PRIMARY_SCALE = 1.0f
    private val FALLBACK_SCALES = floatArrayOf(0.85f, 1.15f, 0.72f, 1.32f)

    data class TemplatePatch(
        val width: Int,
        val height: Int,
        val pixels: IntArray
    )

    private class CachedTemplateEntry(
        val primary: TemplatePatch?,
        @Volatile var fallbacks: List<TemplatePatch>? = null
    )

    private val templateCache: LruCache<String, CachedTemplateEntry> by lazy {
        LruCache(MAX_TEMPLATE_CACHE_ENTRIES)
    }
    private val lastScreenshotAttemptMs = AtomicLong(0L)
    private val consecutiveCooldownErrors = AtomicInteger(0)

    fun computeScreenshotCooldownMs(
        sdkInt: Int,
        requestedIntervalMs: Long,
        consecutiveMissesOrErrors: Int = 0
    ): Long {
        val safeRequested = requestedIntervalMs.coerceAtLeast(250L)
        val base = if (sdkInt in Build.VERSION_CODES.R..Build.VERSION_CODES.TIRAMISU) {
            max(MIN_API30_SCREENSHOT_COOLDOWN_MS, safeRequested)
        } else {
            safeRequested
        }
        val extra = consecutiveMissesOrErrors.coerceIn(0, 4) * 250L
        return min(MAX_COOLDOWN_BACKOFF_MS, base + extra)
    }

    fun hasValidDetectionTarget(step: ScenarioStep): Boolean {
        return when (step.type) {
            ScenarioStepType.COLOR_MATCH -> step.targetColorHex != null
            else -> !step.targetImagePath.isNullOrBlank() || step.extraImagePaths.any { it.isNotBlank() }
        }
    }

    /**
     * Captures the current screen and crops [cropRect] into a saved template image file (Android 11+).
     */
    suspend fun captureAndCropTemplateImage(
        service: AccessibilityService,
        cropRect: Rect
    ): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val screenBmp = captureSoftwareScreenBitmap(service) ?: return null
        return withContext(Dispatchers.IO) {
            try {
                val left = cropRect.left.coerceIn(0, (screenBmp.width - 16).coerceAtLeast(0))
                val top = cropRect.top.coerceIn(0, (screenBmp.height - 16).coerceAtLeast(0))
                val right = cropRect.right.coerceIn(left + 16, screenBmp.width)
                val bottom = cropRect.bottom.coerceIn(top + 16, screenBmp.height)
                val w = (right - left).coerceAtLeast(16)
                val h = (bottom - top).coerceAtLeast(16)
                if (left + w > screenBmp.width || top + h > screenBmp.height) return@withContext null

                val cropped = Bitmap.createBitmap(screenBmp, left, top, w, h)
                val dir = File(service.filesDir, "scenario_templates").apply { mkdirs() }
                val outFile = File(dir, "tpl_${System.currentTimeMillis()}.png")
                FileOutputStream(outFile).use { fos ->
                    cropped.compress(Bitmap.CompressFormat.PNG, 92, fos)
                }
                if (cropped !== screenBmp) cropped.recycle()
                outFile.absolutePath
            } catch (_: Throwable) {
                null
            } finally {
                screenBmp.recycle()
            }
        }
    }

    fun saveTemplateImageFromUri(context: Context, uri: Uri): String? {
        return runCatching {
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: return null

            val maxDim = max(decoded.width, decoded.height)
            val toSave = if (maxDim > MAX_SAVED_IMAGE_DIM && maxDim > 0) {
                val ratio = MAX_SAVED_IMAGE_DIM.toFloat() / maxDim.toFloat()
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * ratio).roundToInt().coerceAtLeast(1),
                    (decoded.height * ratio).roundToInt().coerceAtLeast(1),
                    true
                )
            } else {
                decoded
            }

            val dir = File(context.filesDir, "scenario_templates").apply { mkdirs() }
            val outFile = File(dir, "tpl_${System.currentTimeMillis()}.png")
            FileOutputStream(outFile).use { fos ->
                toSave.compress(Bitmap.CompressFormat.PNG, 92, fos)
            }
            if (toSave !== decoded) decoded.recycle()
            toSave.recycle()
            outFile.absolutePath
        }.getOrNull()
    }

    data class ImageMatchResult(
        val matched: Boolean,
        val bestScore: Int,
        val matchedRect: Rect? = null
    )

    private data class MatchPlacement(
        val score: Int,
        val x: Int,
        val y: Int
    )

    /**
     * Returns [ImageMatchResult] when a screenshot was captured and compared, or null if screenshot capture failed.
     * When [roiNorm] is provided, crops the screenshot to that normalized region (+12% margin) before matching.
     */
    suspend fun detectImageWithScoreInService(
        service: AccessibilityService,
        imagePath: String?,
        similarityPercent: Int,
        roiNorm: NormalizedRect? = null,
        requestedIntervalMs: Long = 0L
    ): ImageMatchResult? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || imagePath.isNullOrBlank()) {
            return ImageMatchResult(matched = false, bestScore = 0)
        }
        val file = File(imagePath)
        if (!file.exists()) return ImageMatchResult(matched = false, bestScore = 0)

        val threshold = similarityPercent.coerceIn(50, 99)
        val screenBmp = captureSoftwareScreenBitmap(service, requestedIntervalMs) ?: return null
        return withContext(Dispatchers.Default) {
            var searchBmp: Bitmap = screenBmp
            try {
                var originX = 0
                var originY = 0
                if (roiNorm != null) {
                    val roiPx = ClickEngineCalculator.computeRoiPixelRect(roiNorm, screenBmp.width, screenBmp.height)
                    val roiW = (roiPx[2] - roiPx[0]).coerceAtLeast(16)
                    val roiH = (roiPx[3] - roiPx[1]).coerceAtLeast(16)
                    if (roiW < screenBmp.width || roiH < screenBmp.height) {
                        originX = roiPx[0]
                        originY = roiPx[1]
                        searchBmp = Bitmap.createBitmap(screenBmp, roiPx[0], roiPx[1], roiW, roiH)
                    }
                }

                val sw = (searchBmp.width * MATCH_SCALE).roundToInt().coerceAtLeast(16)
                val sh = (searchBmp.height * MATCH_SCALE).roundToInt().coerceAtLeast(16)
                val scaledScreen = Bitmap.createScaledBitmap(searchBmp, sw, sh, true)
                val screenPixels = IntArray(sw * sh)
                scaledScreen.getPixels(screenPixels, 0, sw, 0, 0, sw, sh)
                if (scaledScreen !== searchBmp) scaledScreen.recycle()

                val match = matchTemplatePrimaryThenFallback(
                    file = file,
                    screenPixels = screenPixels,
                    screenW = sw,
                    screenH = sh,
                    threshold = threshold
                ) ?: return@withContext ImageMatchResult(matched = false, bestScore = 0)

                val matchedRect = if (match.placement != null && match.tpl != null && match.bestScore > 0) {
                    val invScale = 1f / MATCH_SCALE
                    val left = originX + (match.placement.x * invScale).roundToInt()
                    val top = originY + (match.placement.y * invScale).roundToInt()
                    val right = left + (match.tpl.width * invScale).roundToInt()
                    val bottom = top + (match.tpl.height * invScale).roundToInt()
                    Rect(left, top, right, bottom)
                } else {
                    null
                }
                ImageMatchResult(
                    matched = match.bestScore >= threshold,
                    bestScore = match.bestScore,
                    matchedRect = matchedRect
                )
            } finally {
                if (searchBmp !== screenBmp) searchBmp.recycle()
                screenBmp.recycle()
            }
        }
    }

    /**
     * Evaluates one or more template images on a single screenshot using [matchLogic] (ANY or ALL).
     */
    suspend fun detectMultiImageInService(
        service: AccessibilityService,
        primaryPath: String?,
        extraPaths: List<String>,
        matchLogic: MultiImageLogic,
        similarityPercent: Int,
        roiNorm: NormalizedRect? = null,
        requestedIntervalMs: Long = 0L
    ): ImageMatchResult? {
        val paths = (listOfNotNull(primaryPath?.takeIf { it.isNotBlank() }) + extraPaths.filter { it.isNotBlank() }).distinct()
        if (paths.isEmpty()) return ImageMatchResult(matched = false, bestScore = 0)
        if (paths.size == 1) {
            return detectImageWithScoreInService(service, paths.first(), similarityPercent, roiNorm, requestedIntervalMs)
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return ImageMatchResult(matched = false, bestScore = 0)
        }
        val threshold = similarityPercent.coerceIn(50, 99)
        val screenBmp = captureSoftwareScreenBitmap(service, requestedIntervalMs) ?: return null
        return withContext(Dispatchers.Default) {
            var searchBmp: Bitmap = screenBmp
            try {
                var originX = 0
                var originY = 0
                if (roiNorm != null) {
                    val roiPx = ClickEngineCalculator.computeRoiPixelRect(roiNorm, screenBmp.width, screenBmp.height)
                    val roiW = (roiPx[2] - roiPx[0]).coerceAtLeast(16)
                    val roiH = (roiPx[3] - roiPx[1]).coerceAtLeast(16)
                    if (roiW < screenBmp.width || roiH < screenBmp.height) {
                        originX = roiPx[0]
                        originY = roiPx[1]
                        searchBmp = Bitmap.createBitmap(screenBmp, roiPx[0], roiPx[1], roiW, roiH)
                    }
                }
                val sw = (searchBmp.width * MATCH_SCALE).roundToInt().coerceAtLeast(16)
                val sh = (searchBmp.height * MATCH_SCALE).roundToInt().coerceAtLeast(16)
                val scaledScreen = Bitmap.createScaledBitmap(searchBmp, sw, sh, true)
                val screenPixels = IntArray(sw * sh)
                scaledScreen.getPixels(screenPixels, 0, sw, 0, 0, sw, sh)
                if (scaledScreen !== searchBmp) scaledScreen.recycle()

                var bestScoreOverall = 0
                var minScoreOverall = 100
                var matchedCount = 0
                var firstMatchedRect: Rect? = null

                for (path in paths) {
                    val file = File(path)
                    if (!file.exists()) {
                        minScoreOverall = 0
                        continue
                    }
                    val match = matchTemplatePrimaryThenFallback(
                        file = file,
                        screenPixels = screenPixels,
                        screenW = sw,
                        screenH = sh,
                        threshold = threshold
                    )
                    val bestForPath = match?.bestScore ?: 0
                    if (bestForPath > bestScoreOverall) bestScoreOverall = bestForPath
                    if (bestForPath < minScoreOverall) minScoreOverall = bestForPath
                    if (bestForPath >= threshold) {
                        matchedCount++
                        if (firstMatchedRect == null && match?.placement != null && match.tpl != null) {
                            val inv = 1f / MATCH_SCALE
                            val left = originX + (match.placement.x * inv).roundToInt()
                            val top = originY + (match.placement.y * inv).roundToInt()
                            firstMatchedRect = Rect(
                                left,
                                top,
                                left + (match.tpl.width * inv).roundToInt(),
                                top + (match.tpl.height * inv).roundToInt()
                            )
                        }
                        if (matchLogic == MultiImageLogic.ANY) break
                    } else if (matchLogic == MultiImageLogic.ALL) {
                        break
                    }
                }

                val isMatched = when (matchLogic) {
                    MultiImageLogic.ANY -> matchedCount >= 1
                    MultiImageLogic.ALL -> matchedCount == paths.size
                }
                ImageMatchResult(
                    matched = isMatched,
                    bestScore = if (matchLogic == MultiImageLogic.ANY) bestScoreOverall else minScoreOverall,
                    matchedRect = firstMatchedRect
                )
            } finally {
                if (searchBmp !== screenBmp) searchBmp.recycle()
                screenBmp.recycle()
            }
        }
    }

    /**
     * Lightweight single-pixel color probe at ([xPx], [yPx]) against [targetColorHex] within [tolerance] (0..100).
     */
    suspend fun detectPixelColorInService(
        service: AccessibilityService,
        xPx: Float,
        yPx: Float,
        targetColorHex: Long?,
        tolerance: Int,
        requestedIntervalMs: Long = 0L
    ): ImageMatchResult? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || targetColorHex == null) {
            return ImageMatchResult(matched = false, bestScore = 0)
        }
        val screenBmp = captureSoftwareScreenBitmap(service, requestedIntervalMs) ?: return null
        return try {
            val sx = xPx.roundToInt().coerceIn(0, screenBmp.width - 1)
            val sy = yPx.roundToInt().coerceIn(0, screenBmp.height - 1)
            val pixel = screenBmp.getPixel(sx, sy)
            val maxDiff = ClickEngineCalculator.colorChannelMaxDiff(pixel, targetColorHex.toInt())
            val score = (100 - (maxDiff * 100) / 255).coerceIn(0, 100)
            val tol = tolerance.coerceIn(2, 100)
            ImageMatchResult(
                matched = maxDiff <= tol,
                bestScore = score,
                matchedRect = Rect(sx - 18, sy - 18, sx + 18, sy + 18)
            )
        } finally {
            screenBmp.recycle()
        }
    }

    suspend fun samplePixelColorInService(
        service: AccessibilityService,
        xPx: Float,
        yPx: Float,
        requestedIntervalMs: Long = 0L,
        enforceCooldown: Boolean = false
    ): Long? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val screenBmp = captureSoftwareScreenBitmap(
            service,
            requestedIntervalMs = requestedIntervalMs,
            enforceCooldown = enforceCooldown
        ) ?: return null
        return try {
            val sx = xPx.roundToInt().coerceIn(0, screenBmp.width - 1)
            val sy = yPx.roundToInt().coerceIn(0, screenBmp.height - 1)
            screenBmp.getPixel(sx, sy).toLong() and 0xFFFFFFFFL
        } finally {
            screenBmp.recycle()
        }
    }

    /**
     * Crops out the outer margin of a rectangular user screenshot (where animated backgrounds
     * around circular buttons or pill banners live) so matching focuses on the invariant inner icon/text core.
     * Conservative on small/thin templates: skips <24px and trims at most 30% per axis (15% each side).
     */
    fun extractInnerCorePatch(pixels: IntArray, width: Int, height: Int): TemplatePatch {
        if (width < 24 || height < 24) {
            return TemplatePatch(width, height, pixels)
        }
        val trimX = (width * 0.15f).toInt().coerceAtLeast(2)
        val trimY = (height * 0.15f).toInt().coerceAtLeast(2)
        val newW = width - trimX * 2
        val newH = height - trimY * 2
        if (newW < 10 || newH < 10) {
            return TemplatePatch(width, height, pixels)
        }
        val out = IntArray(newW * newH)
        for (y in 0 until newH) {
            System.arraycopy(pixels, (y + trimY) * width + trimX, out, y * newW, newW)
        }
        return TemplatePatch(newW, newH, out)
    }

    private data class BestTemplateMatch(
        val bestScore: Int,
        val placement: MatchPlacement?,
        val tpl: TemplatePatch?
    )

    private fun buildScaledTemplatePatch(raw: Bitmap, scaleFactor: Float, maxW: Int, maxH: Int): TemplatePatch? {
        val desiredW = (raw.width * MATCH_SCALE * scaleFactor).roundToInt().coerceAtLeast(8)
        val desiredH = (raw.height * MATCH_SCALE * scaleFactor).roundToInt().coerceAtLeast(8)
        if (desiredW > maxW || desiredH > maxH) return null

        val scaled = Bitmap.createScaledBitmap(raw, desiredW, desiredH, true)
        val pixels = IntArray(desiredW * desiredH)
        scaled.getPixels(pixels, 0, desiredW, 0, 0, desiredW, desiredH)
        if (scaled !== raw) scaled.recycle()
        return extractInnerCorePatch(pixels, desiredW, desiredH)
    }

    private fun getOrLoadTemplateEntry(file: File, maxW: Int, maxH: Int): CachedTemplateEntry? {
        val key = "${file.absolutePath}:${file.lastModified()}:${maxW}x$maxH"
        templateCache.get(key)?.let { return it }

        val raw = BitmapFactory.decodeFile(file.absolutePath) ?: return null
        val primary = try {
            buildScaledTemplatePatch(raw, PRIMARY_SCALE, maxW, maxH)
        } finally {
            raw.recycle()
        }
        val entry = CachedTemplateEntry(primary = primary)
        templateCache.put(key, entry)
        return entry
    }

    private fun getOrLoadFallbackVariants(file: File, maxW: Int, maxH: Int, entry: CachedTemplateEntry): List<TemplatePatch> {
        entry.fallbacks?.let { return it }
        val raw = BitmapFactory.decodeFile(file.absolutePath) ?: return emptyList()
        val list = mutableListOf<TemplatePatch>()
        try {
            for (scaleFactor in FALLBACK_SCALES) {
                buildScaledTemplatePatch(raw, scaleFactor, maxW, maxH)?.let { list.add(it) }
            }
        } finally {
            raw.recycle()
        }
        entry.fallbacks = list
        return list
    }

    private fun matchTemplatePrimaryThenFallback(
        file: File,
        screenPixels: IntArray,
        screenW: Int,
        screenH: Int,
        threshold: Int
    ): BestTemplateMatch? {
        val entry = getOrLoadTemplateEntry(file, screenW, screenH) ?: return null
        var bestScore = 0
        var bestPlacement: MatchPlacement? = null
        var bestTpl: TemplatePatch? = null

        // Try 1.0f same-device template scale first before decoding multi-scale fallbacks
        entry.primary?.let { primary ->
            val stride = if (min(primary.width, primary.height) >= 28) 2 else 1
            val placement = computeTemplateMatchWithLocation(
                screenPixels, screenW, screenH, primary.pixels, primary.width, primary.height, stride
            )
            bestScore = placement.score
            bestPlacement = placement
            bestTpl = primary
            if (bestScore >= threshold) {
                return BestTemplateMatch(bestScore, bestPlacement, bestTpl)
            }
        }

        val fallbacks = getOrLoadFallbackVariants(file, screenW, screenH, entry)
        for (tpl in fallbacks) {
            val adaptiveStride = if (min(tpl.width, tpl.height) >= 28) 2 else 1
            val placement = computeTemplateMatchWithLocation(
                screenPixels, screenW, screenH, tpl.pixels, tpl.width, tpl.height, adaptiveStride
            )
            if (placement.score > bestScore) {
                bestScore = placement.score
                bestPlacement = placement
                bestTpl = tpl
            }
            if (bestScore >= threshold) break
        }
        return if (bestTpl == null) null else BestTemplateMatch(bestScore, bestPlacement, bestTpl)
    }

    private suspend fun captureSoftwareScreenBitmap(
        service: AccessibilityService,
        requestedIntervalMs: Long = 0L,
        enforceCooldown: Boolean = true
    ): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null

        val now = SystemClock.elapsedRealtime()
        if (enforceCooldown) {
            val minCooldownMs = computeScreenshotCooldownMs(
                sdkInt = Build.VERSION.SDK_INT,
                requestedIntervalMs = requestedIntervalMs,
                consecutiveMissesOrErrors = consecutiveCooldownErrors.get()
            )
            val lastAttempt = lastScreenshotAttemptMs.get()
            if (lastAttempt > 0L && now - lastAttempt < minCooldownMs) {
                return null
            }
        }
        lastScreenshotAttemptMs.set(now)

        val returned = AtomicBoolean(false)
        val cancelled = AtomicBoolean(false)
        val delivered = AtomicReference<Bitmap?>(null)

        val bmp = withTimeoutOrNull(1500L) {
            suspendCancellableCoroutine<Bitmap?> { cont ->
                cont.invokeOnCancellation {
                    cancelled.set(true)
                    val orphan = delivered.getAndSet(null)
                    if (orphan != null && !returned.get() && !orphan.isRecycled) {
                        orphan.recycle()
                    }
                }
                runCatching {
                    service.takeScreenshot(
                        Display.DEFAULT_DISPLAY,
                        Dispatchers.Default.asExecutor(),
                        object : AccessibilityService.TakeScreenshotCallback {
                            override fun onSuccess(screenshot: AccessibilityService.ScreenshotResult) {
                                consecutiveCooldownErrors.set(0)
                                val copy = try {
                                    val buffer = screenshot.hardwareBuffer
                                    val wrapped = Bitmap.wrapHardwareBuffer(buffer, screenshot.colorSpace)
                                    try {
                                        wrapped?.copy(Bitmap.Config.ARGB_8888, false)
                                    } finally {
                                        wrapped?.recycle()
                                    }
                                } catch (_: Throwable) {
                                    null
                                } finally {
                                    runCatching { screenshot.hardwareBuffer.close() }
                                }

                                if (copy != null) {
                                    if (cancelled.get() || !cont.isActive) {
                                        if (!copy.isRecycled) copy.recycle()
                                        return
                                    }
                                    delivered.set(copy)
                                    cont.resume(copy)
                                    if (cancelled.get() && !returned.get() && delivered.compareAndSet(copy, null)) {
                                        if (!copy.isRecycled) copy.recycle()
                                    }
                                } else if (cont.isActive) {
                                    cont.resume(null)
                                }
                            }

                            override fun onFailure(errorCode: Int) {
                                if (errorCode == AccessibilityService.ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT) {
                                    consecutiveCooldownErrors.updateAndGet { (it + 1).coerceAtMost(4) }
                                }
                                if (cont.isActive) cont.resume(null)
                            }
                        }
                    )
                }.onFailure {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
        return if (bmp != null) {
            returned.set(true)
            delivered.compareAndSet(bmp, null)
            if (bmp.isRecycled) null else bmp
        } else {
            cancelled.set(true)
            delivered.getAndSet(null)?.let { orphan ->
                if (!orphan.isRecycled) orphan.recycle()
            }
            null
        }
    }

    /**
     * Pure CPU two-stage template matcher returning best similarity percentage in [0..100].
     */
    fun computeTemplateMatchScore(
        screenPixels: IntArray,
        screenW: Int,
        screenH: Int,
        tplPixels: IntArray,
        tplW: Int,
        tplH: Int,
        stride: Int = 1
    ): Int = computeTemplateMatchWithLocation(
        screenPixels = screenPixels,
        screenW = screenW,
        screenH = screenH,
        tplPixels = tplPixels,
        tplW = tplW,
        tplH = tplH,
        stride = stride
    ).score

    private fun computeTemplateMatchWithLocation(
        screenPixels: IntArray,
        screenW: Int,
        screenH: Int,
        tplPixels: IntArray,
        tplW: Int,
        tplH: Int,
        stride: Int = 1
    ): MatchPlacement {
        if (screenW <= 0 || screenH <= 0 || tplW <= 0 || tplH <= 0) return MatchPlacement(0, 0, 0)
        if (tplW > screenW || tplH > screenH) return MatchPlacement(0, 0, 0)
        if (screenPixels.size < screenW * screenH || tplPixels.size < tplW * tplH) return MatchPlacement(0, 0, 0)

        val sampleStep = max(1, min(tplW, tplH) / 14)
        val coarseXList = mutableListOf<Int>()
        val coarseYList = mutableListOf<Int>()
        val coarseColors = mutableListOf<Int>()
        var ty = 0
        while (ty < tplH) {
            var tx = 0
            while (tx < tplW) {
                val px = tplPixels[ty * tplW + tx]
                if ((px ushr 24) >= 32) {
                    coarseXList.add(tx)
                    coarseYList.add(ty)
                    coarseColors.add(px)
                }
                tx += sampleStep
            }
            ty += sampleStep
        }
        if (coarseColors.isEmpty()) return MatchPlacement(0, 0, 0)

        val sampleCount = coarseColors.size
        val sampleX = coarseXList.toIntArray()
        val sampleY = coarseYList.toIntArray()
        val sampleRgb = coarseColors.toIntArray()
        val maxX = screenW - tplW
        val maxY = screenH - tplH
        val coarseStep = stride.coerceAtLeast(1)

        // Precompute template luminance mean & variance to reject flat screen patches early
        var tplSum = 0.0
        val tplLums = DoubleArray(sampleCount)
        for (i in 0 until sampleCount) {
            val t = sampleRgb[i]
            val lum = ((t shr 16) and 0xFF) * 0.299 + ((t shr 8) and 0xFF) * 0.587 + (t and 0xFF) * 0.114
            tplLums[i] = lum
            tplSum += lum
        }
        val tplMean = tplSum / sampleCount
        var tplVar = 0.0
        for (i in 0 until sampleCount) {
            val d = tplLums[i] - tplMean
            tplVar += d * d
        }
        val tplHasStructure = (tplVar / sampleCount) >= 12.0

        // Keep top 4 spatially distinct coarse candidates so a single flat patch never hides the real match
        val topK = 4
        val topX = IntArray(topK)
        val topY = IntArray(topK)
        val topDiff = LongArray(topK) { Long.MAX_VALUE }
        val minSep = max(coarseStep * 2, min(tplW, tplH) / 2)

        var y = 0
        while (y <= maxY) {
            var x = 0
            while (x <= maxX) {
                var diff = 0L
                var minLum = 255.0
                var maxLum = 0.0
                val worstTopDiff = topDiff[topK - 1]
                for (i in 0 until sampleCount) {
                    val s = screenPixels[(y + sampleY[i]) * screenW + (x + sampleX[i])]
                    val sr = (s shr 16) and 0xFF
                    val sg = (s shr 8) and 0xFF
                    val sb = s and 0xFF
                    if (tplHasStructure) {
                        val sLum = sr * 0.299 + sg * 0.587 + sb * 0.114
                        if (sLum < minLum) minLum = sLum
                        if (sLum > maxLum) maxLum = sLum
                    }
                    val t = sampleRgb[i]
                    diff += abs(sr - ((t shr 16) and 0xFF)) +
                        abs(sg - ((t shr 8) and 0xFF)) +
                        abs(sb - (t and 0xFF))
                    if (diff >= worstTopDiff) break
                }

                // Skip completely flat screen regions when the template contains text/icon contrast
                if (tplHasStructure && (maxLum - minLum) < 10.0) {
                    x += coarseStep
                    continue
                }

                if (diff < topDiff[topK - 1]) {
                    var replaced = false
                    for (k in 0 until topK) {
                        if (topDiff[k] < Long.MAX_VALUE &&
                            abs(topX[k] - x) < minSep &&
                            abs(topY[k] - y) < minSep
                        ) {
                            if (diff < topDiff[k]) {
                                topDiff[k] = diff
                                topX[k] = x
                                topY[k] = y
                            }
                            replaced = true
                            break
                        }
                    }
                    if (!replaced) {
                        topDiff[topK - 1] = diff
                        topX[topK - 1] = x
                        topY[topK - 1] = y
                    }
                    // Keep topDiff sorted ascending
                    for (i in 0 until topK - 1) {
                        for (j in i + 1 until topK) {
                            if (topDiff[j] < topDiff[i]) {
                                val td = topDiff[i]; topDiff[i] = topDiff[j]; topDiff[j] = td
                                val tx = topX[i]; topX[i] = topX[j]; topX[j] = tx
                                val ty2 = topY[i]; topY[i] = topY[j]; topY[j] = ty2
                            }
                        }
                    }
                }
                x += coarseStep
            }
            y += coarseStep
        }

        // Local 1px refinement across all top coarse candidates using denser sampling
        val fineStep = if (tplW * tplH <= 2400) 1 else 2
        val fineXList = mutableListOf<Int>()
        val fineYList = mutableListOf<Int>()
        val fineColors = mutableListOf<Int>()
        var fty = 0
        while (fty < tplH) {
            var ftx = 0
            while (ftx < tplW) {
                val px = tplPixels[fty * tplW + ftx]
                if ((px ushr 24) >= 32) {
                    fineXList.add(ftx)
                    fineYList.add(fty)
                    fineColors.add(px)
                }
                ftx += fineStep
            }
            fty += fineStep
        }
        val fineCount = fineColors.size
        val fineX = fineXList.toIntArray()
        val fineY = fineYList.toIntArray()
        val fineRgb = fineColors.toIntArray()
        val maxPossibleDiff = fineCount.toLong() * 3L * 255L
        if (maxPossibleDiff <= 0L) return MatchPlacement(0, 0, 0)

        var bestOverallScore = 0
        var bestOverallX = 0
        var bestOverallY = 0
        for (k in 0 until topK) {
            if (topDiff[k] == Long.MAX_VALUE) continue
            var bestFineX = topX[k]
            var bestFineY = topY[k]
            var bestFineDiff = Long.MAX_VALUE
            val minRefineX = (topX[k] - coarseStep).coerceAtLeast(0)
            val maxRefineX = (topX[k] + coarseStep).coerceAtMost(maxX)
            val minRefineY = (topY[k] - coarseStep).coerceAtLeast(0)
            val maxRefineY = (topY[k] + coarseStep).coerceAtMost(maxY)

            for (ry in minRefineY..maxRefineY) {
                for (rx in minRefineX..maxRefineX) {
                    var diff = 0L
                    for (i in 0 until fineCount) {
                        val s = screenPixels[(ry + fineY[i]) * screenW + (rx + fineX[i])]
                        val t = fineRgb[i]
                        diff += abs(((s shr 16) and 0xFF) - ((t shr 16) and 0xFF)) +
                            abs(((s shr 8) and 0xFF) - ((t shr 8) and 0xFF)) +
                            abs((s and 0xFF) - (t and 0xFF))
                        if (diff >= bestFineDiff) break
                    }
                    if (diff < bestFineDiff) {
                        bestFineDiff = diff
                        bestFineX = rx
                        bestFineY = ry
                    }
                }
            }

            if (bestFineDiff == Long.MAX_VALUE) continue
            val errorPct = (bestFineDiff * 100L) / maxPossibleDiff
            val l1Score = (100L - errorPct).toInt().coerceIn(0, 100)

            var sumT = 0.0
            var sumS = 0.0
            for (i in 0 until fineCount) {
                val t = fineRgb[i]
                val s = screenPixels[(bestFineY + fineY[i]) * screenW + (bestFineX + fineX[i])]
                sumT += ((t shr 16) and 0xFF) * 0.299 + ((t shr 8) and 0xFF) * 0.587 + (t and 0xFF) * 0.114
                sumS += ((s shr 16) and 0xFF) * 0.299 + ((s shr 8) and 0xFF) * 0.587 + (s and 0xFF) * 0.114
            }
            val meanT = sumT / fineCount
            val meanS = sumS / fineCount
            var num = 0.0
            var varT = 0.0
            var varS = 0.0
            for (i in 0 until fineCount) {
                val t = fineRgb[i]
                val s = screenPixels[(bestFineY + fineY[i]) * screenW + (bestFineX + fineX[i])]
                val lumT = ((t shr 16) and 0xFF) * 0.299 + ((t shr 8) and 0xFF) * 0.587 + (t and 0xFF) * 0.114 - meanT
                val lumS = ((s shr 16) and 0xFF) * 0.299 + ((s shr 8) and 0xFF) * 0.587 + (s and 0xFF) * 0.114 - meanS
                num += lumT * lumS
                varT += lumT * lumT
                varS += lumS * lumS
            }
            val candidateScore = if (varT < 1.0) {
                l1Score
            } else if (varS < 1.0) {
                0
            } else {
                val zncc = (num / kotlin.math.sqrt(varT * varS)).coerceIn(0.0, 1.0)
                val znccPct = (zncc * 100.0).roundToInt().coerceIn(0, 100)
                if (znccPct < 52) 0 else ((l1Score * 0.35) + (znccPct * 0.65)).roundToInt().coerceIn(0, 100)
            }
            if (candidateScore > bestOverallScore) {
                bestOverallScore = candidateScore
                bestOverallX = bestFineX
                bestOverallY = bestFineY
            }
        }
        return MatchPlacement(bestOverallScore, bestOverallX, bestOverallY)
    }
}
