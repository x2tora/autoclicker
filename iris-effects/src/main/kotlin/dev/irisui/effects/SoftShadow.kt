package dev.irisui.effects

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dev.irisui.core.IrisTheme
import kotlin.math.ceil

/** Unified shadow elevation tiers for borderless Iris surfaces. */
enum class IrisCardElevation {
    Card,
    Hero,
    Overlay,
}

/**
 * Applies the unified neutral-black Iris drop shadow tuned per theme polarity.
 * Use [enabled] = false on nested cards inside another card, sheet, or dialog to prevent double shadows.
 */
@Composable
fun Modifier.irisCardShadow(
    shape: Shape,
    elevation: IrisCardElevation = IrisCardElevation.Card,
    enabled: Boolean = true,
    cutOut: Boolean = true,
): Modifier {
    if (!enabled) return this
    val isDark = IrisTheme.colors.isDark
    val blur: Dp
    val offsetY: Dp
    val alpha: Float
    when (elevation) {
        IrisCardElevation.Card -> {
            blur = 14.dp
            offsetY = 4.dp
            alpha = if (isDark) 0.26f else 0.075f
        }
        IrisCardElevation.Hero -> {
            blur = 16.dp
            offsetY = 5.dp
            alpha = if (isDark) 0.30f else 0.09f
        }
        IrisCardElevation.Overlay -> {
            blur = 22.dp
            offsetY = 8.dp
            alpha = if (isDark) 0.42f else 0.16f
        }
    }
    return this.softShadow(
        shape = shape,
        blur = blur,
        color = Color.Black.copy(alpha = alpha),
        offsetY = offsetY,
        cutOut = cutOut,
    )
}

/**
 * A soft drop shadow that looks the same on every Android version from 26 on.
 * Recorded ONCE into a cached [GraphicsLayer] so scrolling and redraws blit a single GPU quad
 * with zero per-frame path clips or multi-stroke overdraw.
 */
fun Modifier.softShadow(
    shape: Shape,
    blur: Dp = 20.dp,
    color: Color = Color.Black.copy(alpha = 0.22f),
    offsetY: Dp = 6.dp,
    offsetX: Dp = 0.dp,
    spread: Dp = 0.dp,
    cutOut: Boolean = true,
): Modifier = this.drawWithCache {
    if (size.width <= 0f || size.height <= 0f || color.alpha <= 0f) {
        return@drawWithCache onDrawBehind {}
    }
    val outline = shape.createOutline(size, layoutDirection, this)
    val blurPx = blur.toPx().coerceAtLeast(1f)
    val spreadPx = spread.toPx()
    val ox = offsetX.toPx()
    val oy = offsetY.toPx()
    val offset = Offset(ox, oy)
    val margin = ceil(blurPx * 1.75f + spreadPx.coerceAtLeast(0f)).toInt() + 2
    val padLeft = margin + ceil((-ox).coerceAtLeast(0f)).toInt()
    val padTop = margin + ceil((-oy).coerceAtLeast(0f)).toInt()
    val padRight = margin + ceil(ox.coerceAtLeast(0f)).toInt()
    val padBottom = margin + ceil(oy.coerceAtLeast(0f)).toInt()
    val layerW = ceil(size.width).toInt() + padLeft + padRight
    val layerH = ceil(size.height).toInt() + padTop + padBottom

    val basePath = Path().apply { addOutline(outline) }
    val cutPath = if (cutOut) basePath else null
    val cached = obtainGraphicsLayer()

    cached.record(size = IntSize(layerW, layerH)) {
        translate(left = padLeft.toFloat(), top = padTop.toFloat()) {
            fun paintShadow() {
                if (Build.VERSION.SDK_INT >= 28) {
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        this.color = color.toArgb()
                        maskFilter = BlurMaskFilter(
                            (blurPx * 0.52f).coerceAtLeast(1f),
                            BlurMaskFilter.Blur.NORMAL,
                        )
                        if (spreadPx > 0f) {
                            style = Paint.Style.FILL_AND_STROKE
                            strokeWidth = spreadPx * 2f
                            strokeJoin = Paint.Join.ROUND
                        } else {
                            style = Paint.Style.FILL
                        }
                    }
                    val androidPath = basePath.asAndroidPath()
                    drawIntoCanvas { canvas ->
                        val native = canvas.nativeCanvas
                        native.save()
                        native.translate(ox, oy)
                        if (spreadPx < 0f && size.width > 0f && size.height > 0f) {
                            val sx = ((size.width + 2f * spreadPx) / size.width).coerceAtLeast(0f)
                            val sy = ((size.height + 2f * spreadPx) / size.height).coerceAtLeast(0f)
                            native.scale(sx, sy, size.width / 2f, size.height / 2f)
                        }
                        native.drawPath(androidPath, paint)
                        native.restore()
                    }
                } else {
                    val layerPath = Path()
                    val inner = minOf(blurPx / 2f, size.minDimension * 0.4f)
                    val range = inner + blurPx
                    val layers = ceil(range / 1.dp.toPx()).toInt().coerceIn(6, 56)
                    val alphas = layerAlphas(color.alpha, layers)
                    fun drawLayerStep(grow: Float, alpha: Float) {
                        if (alpha <= 0f) return
                        val c = color.copy(alpha = alpha)
                        when (outline) {
                            is Outline.Generic -> {
                                translateAndDraw(outline.path, offset, c, grow, size)
                            }
                            is Outline.Rounded -> {
                                val r = outline.roundRect
                                val g = RoundRect(
                                    r.left - grow + offset.x, r.top - grow + offset.y, r.right + grow + offset.x, r.bottom + grow + offset.y,
                                    CornerRadius((r.topLeftCornerRadius.x + grow).coerceAtLeast(0f), (r.topLeftCornerRadius.y + grow).coerceAtLeast(0f)),
                                    CornerRadius((r.topRightCornerRadius.x + grow).coerceAtLeast(0f), (r.topRightCornerRadius.y + grow).coerceAtLeast(0f)),
                                    CornerRadius((r.bottomRightCornerRadius.x + grow).coerceAtLeast(0f), (r.bottomRightCornerRadius.y + grow).coerceAtLeast(0f)),
                                    CornerRadius((r.bottomLeftCornerRadius.x + grow).coerceAtLeast(0f), (r.bottomLeftCornerRadius.y + grow).coerceAtLeast(0f)),
                                )
                                layerPath.rewind()
                                layerPath.addRoundRect(g)
                                drawPath(layerPath, c)
                            }
                            is Outline.Rectangle -> {
                                val r = outline.rect
                                val g = RoundRect(
                                    r.left - grow + offset.x, r.top - grow + offset.y, r.right + grow + offset.x, r.bottom + grow + offset.y,
                                    CornerRadius(grow.coerceAtLeast(0f)),
                                )
                                layerPath.rewind()
                                layerPath.addRoundRect(g)
                                drawPath(layerPath, c)
                            }
                        }
                    }
                    for (k in layers downTo 0) drawLayerStep(spreadPx - inner + range * k / layers, alphas[k])
                }
            }

            if (cutPath != null) {
                clipPath(cutPath, ClipOp.Difference) { paintShadow() }
            } else {
                paintShadow()
            }
        }
    }

    onDrawBehind {
        translate(left = -padLeft.toFloat(), top = -padTop.toFloat()) {
            drawLayer(cached)
        }
    }
}

/**
 * Opacity of every layer, index 0 being the core (the outline itself) and `layers` the outermost.
 */
internal fun layerAlphas(peak: Float, layers: Int): FloatArray {
    val a = FloatArray(layers + 1)
    fun target(k: Int): Float {
        if (k > layers) return 0f
        if (k == 0) return peak
        val t = (k - 0.5f) / layers
        val s = t * t * (3f - 2f * t)
        return peak * (1f - s)
    }
    for (k in layers downTo 0) {
        val inner = 1f - target(k)
        val outer = 1f - target(k + 1)
        a[k] = if (outer <= 0f) 0f else (1f - inner / outer).coerceIn(0f, 1f)
    }
    return a
}

private fun DrawScope.translateAndDraw(path: Path, offset: Offset, color: Color, grow: Float, size: Size) {
    withTransform({ translate(offset.x, offset.y) }) {
        if (grow < 0f) {
            val sx = ((size.width + 2f * grow) / size.width).coerceAtLeast(0f)
            val sy = ((size.height + 2f * grow) / size.height).coerceAtLeast(0f)
            withTransform({ scale(sx, sy, size.center) }) { drawPath(path, color) }
        } else {
            drawPath(path, color)
            if (grow > 0f) clipPath(path, ClipOp.Difference) {
                drawPath(path, color, style = Stroke(width = grow * 2f, join = StrokeJoin.Round))
            }
        }
    }
}
