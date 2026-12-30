package dev.irisui.core

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Rounded rectangle with "continuous" (squircle) corners, the corner style ColorOS and iOS use.
 * [smoothing] 0 gives plain circular corners, ~0.5 gives the soft ColorOS look.
 * The curve construction follows the well known corner-smoothing algorithm used by design tools.
 */
@Immutable
class SmoothRoundedCornerShape(
    private val topStart: Dp,
    private val topEnd: Dp,
    private val bottomEnd: Dp,
    private val bottomStart: Dp,
    private val smoothing: Float = 0.55f,
) : Shape {
    constructor(radius: Dp, smoothing: Float = 0.55f) : this(radius, radius, radius, radius, smoothing)

    private val cacheLock = Any()
    private val cacheKeys = LongArray(8)
    private val cacheDensities = IntArray(8)
    private val cacheOutlines = arrayOfNulls<Outline>(8)
    private var cacheWriteIdx = 0

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = size.width
        val h = size.height
        val sizeKey = (w.toRawBits().toLong() shl 32) or (h.toRawBits().toLong() and 0xFFFFFFFFL)
        val densKey = density.density.toRawBits()
        synchronized(cacheLock) {
            for (i in 0 until 8) {
                val cached = cacheOutlines[i]
                if (cached != null && cacheKeys[i] == sizeKey && cacheDensities[i] == densKey) {
                    return cached
                }
            }
        }
        val budget = min(w, h) / 2f
        val tl = with(density) { topStart.toPx() }.coerceIn(0f, budget)
        val tr = with(density) { topEnd.toPx() }.coerceIn(0f, budget)
        val br = with(density) { bottomEnd.toPx() }.coerceIn(0f, budget)
        val bl = with(density) { bottomStart.toPx() }.coerceIn(0f, budget)

        val path = Path()
        var first = true
        fun corner(r: Float, cx: Float, cy: Float, ux: Float, uy: Float, vx: Float, vy: Float) {
            if (r < 0.5f) {
                if (first) path.moveTo(cx, cy) else path.lineTo(cx, cy)
                first = false
                return
            }
            var s = smoothing
            var p = (1f + s) * r
            if (p > budget) {
                s = max(0f, budget / r - 1f)
                p = min(p, budget)
            }
            val arcMeasure = 90f * (1f - s)
            val arcLen = sin(Math.toRadians((arcMeasure / 2f).toDouble())).toFloat() * r * sqrt(2f)
            val angleAlpha = (90f - arcMeasure) / 2f
            val p3p4 = r * tan(Math.toRadians((angleAlpha / 2f).toDouble())).toFloat()
            val beta = Math.toRadians((45f * s).toDouble())
            val c = p3p4 * cos(beta).toFloat()
            val d = c * tan(beta).toFloat()
            val b = (p - arcLen - c - d) / 3f
            val a = 2f * b

            // local (x along incoming edge, y along outgoing edge) -> screen
            fun lx(x: Float, y: Float) = x * ux + y * vx
            fun ly(x: Float, y: Float) = x * uy + y * vy

            val startX = cx - ux * p
            val startY = cy - uy * p
            if (first) path.moveTo(startX, startY) else path.lineTo(startX, startY)
            first = false

            path.relativeCubicTo(lx(a, 0f), ly(a, 0f), lx(a + b, 0f), ly(a + b, 0f), lx(a + b + c, d), ly(a + b + c, d))

            val theta = Math.toRadians(arcMeasure.toDouble())
            val k = (4.0 / 3.0 * tan(theta / 4.0)).toFloat() * r
            val t0x = cos(beta).toFloat()
            val t0y = sin(beta).toFloat()
            val t3x = sin(beta).toFloat()
            val t3y = cos(beta).toFloat()
            val p3x = arcLen
            val p3y = arcLen
            path.relativeCubicTo(
                lx(k * t0x, k * t0y), ly(k * t0x, k * t0y),
                lx(p3x - k * t3x, p3y - k * t3y), ly(p3x - k * t3x, p3y - k * t3y),
                lx(p3x, p3y), ly(p3x, p3y),
            )

            path.relativeCubicTo(lx(d, c), ly(d, c), lx(d, b + c), ly(d, b + c), lx(d, a + b + c), ly(d, a + b + c))
        }

        corner(tl, 0f, 0f, 0f, -1f, 1f, 0f)
        corner(tr, w, 0f, 1f, 0f, 0f, 1f)
        corner(br, w, h, 0f, 1f, -1f, 0f)
        corner(bl, 0f, h, -1f, 0f, 0f, -1f)
        path.close()
        val built = Outline.Generic(path)
        synchronized(cacheLock) {
            val idx = cacheWriteIdx
            cacheKeys[idx] = sizeKey
            cacheDensities[idx] = densKey
            cacheOutlines[idx] = built
            cacheWriteIdx = (idx + 1) and 7
        }
        return built
    }

    override fun equals(other: Any?): Boolean =
        other is SmoothRoundedCornerShape && topStart == other.topStart && topEnd == other.topEnd &&
            bottomEnd == other.bottomEnd && bottomStart == other.bottomStart && smoothing == other.smoothing

    override fun hashCode(): Int {
        var result = topStart.hashCode()
        result = 31 * result + topEnd.hashCode()
        result = 31 * result + bottomEnd.hashCode()
        result = 31 * result + bottomStart.hashCode()
        result = 31 * result + smoothing.hashCode()
        return result
    }
}

/**
 * Pill with exactly round ends and no visible join. A plain `RoundedCornerShape(percent = 50)` is a circle that meets the
 * straight edge with a jump in curvature (0 to 1 / radius), and the eye sees a faint corner there. Here the curvature
 * grows smoothly over the first [smoothing] radii of the end cap (smoothstep ramp) and then stays constant, so the cap
 * is a true circular arc over most of its length and the join is invisible. 0 gives plain circular ends. The default
 * was fitted to the outline of a ColorOS pill measured pixel by pixel (within 0.01 radius).
 * A square box gives a perfect circle, a box between square and pill gets a shorter ramp so the cap always fits.
 */
@Immutable
class SmoothPillShape(private val smoothing: Float = 1.0f) : Shape {
    private val cacheLock = Any()
    private val cacheKeys = LongArray(8)
    private val cacheOutlines = arrayOfNulls<Outline>(8)
    private var cacheWriteIdx = 0

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val sizeKey = (size.width.toRawBits().toLong() shl 32) or (size.height.toRawBits().toLong() and 0xFFFFFFFFL)
        synchronized(cacheLock) {
            for (i in 0 until 8) {
                val cached = cacheOutlines[i]
                if (cached != null && cacheKeys[i] == sizeKey) {
                    return cached
                }
            }
        }
        val vertical = size.height > size.width
        val a = if (vertical) size.height else size.width
        val b = if (vertical) size.width else size.height
        val r = b / 2f
        if (r < 0.5f || smoothing <= 0f || a <= b * 1.001f) {
            val rounded = Outline.Rounded(RoundRect(0f, 0f, size.width, size.height, CornerRadius(r)))
            synchronized(cacheLock) {
                val idx = cacheWriteIdx
                cacheKeys[idx] = sizeKey
                cacheOutlines[idx] = rounded
                cacheWriteIdx = (idx + 1) and 7
            }
            return rounded
        }
        val cap = PillCap.forFit(smoothing.toDouble(), a / (2.0 * r))
        val n = PillCap.STEPS
        val capW = (cap.width * r).toFloat()
        fun pt(x: Float, y: Float) = if (vertical) Offset(y, x) else Offset(x, y)
        val path = Path()
        val start = pt(capW, 0f)
        path.moveTo(start.x, start.y)
        for (i in 0..n) {
            val q = pt(a - capW + (cap.xs[i] * r).toFloat(), (cap.ys[i] * r).toFloat())
            path.lineTo(q.x, q.y)
        }
        for (i in n - 1 downTo 0) {
            val q = pt(a - capW + (cap.xs[i] * r).toFloat(), 2f * r - (cap.ys[i] * r).toFloat())
            path.lineTo(q.x, q.y)
        }
        for (i in 0..n) {
            val q = pt(capW - (cap.xs[i] * r).toFloat(), 2f * r - (cap.ys[i] * r).toFloat())
            path.lineTo(q.x, q.y)
        }
        for (i in n - 1 downTo 0) {
            val q = pt(capW - (cap.xs[i] * r).toFloat(), (cap.ys[i] * r).toFloat())
            path.lineTo(q.x, q.y)
        }
        path.close()
        val built = Outline.Generic(path)
        synchronized(cacheLock) {
            val idx = cacheWriteIdx
            cacheKeys[idx] = sizeKey
            cacheOutlines[idx] = built
            cacheWriteIdx = (idx + 1) and 7
        }
        return built
    }

    override fun equals(other: Any?): Boolean = other is SmoothPillShape && smoothing == other.smoothing

    override fun hashCode(): Int = smoothing.hashCode()
}

/**
 * One quarter of a pill end for radius 1: starts on the straight edge heading along it, ends vertical at the tip.
 * Curvature ramps from 0 to k0 over the ramp length and then stays at k0; k0 is solved so the quarter rises exactly 1.
 */
private class PillCap(val xs: DoubleArray, val ys: DoubleArray, val width: Double) {
    companion object {
        const val STEPS = 24
        private const val TABLE = 33
        private const val MAX_RAMP = 1.6
        private val capCache = java.util.concurrent.ConcurrentHashMap<Long, PillCap>()

        private class Solved(val k0: Double, val width: Double)

        private fun heading(s: Double, k0: Double, ramp: Double): Double =
            if (ramp <= 0.0) k0 * s
            else if (s < ramp) {
                val u = s / ramp
                k0 * ramp * (u * u * u - u * u * u * u / 2.0)
            } else k0 * ramp / 2.0 + k0 * (s - ramp)

        private fun total(k0: Double, ramp: Double) = ramp + (Math.PI / 2.0 - k0 * ramp / 2.0) / k0

        /** Integrates the cap in [n] samples; returns the end x, y and optionally fills the sample arrays. */
        private fun integrate(k0: Double, ramp: Double, n: Int, xs: DoubleArray?, ys: DoubleArray?): DoubleArray {
            val len = total(k0, ramp)
            var x = 0.0
            var y = 0.0
            xs?.set(0, 0.0)
            ys?.set(0, 0.0)
            val sub = 6
            val h = len / (n * sub)
            var s = 0.0
            for (i in 1..n) {
                for (j in 0 until sub) {
                    val th = heading(s + h / 2.0, k0, ramp)
                    x += cos(th) * h
                    y += sin(th) * h
                    s += h
                }
                xs?.set(i, x)
                ys?.set(i, y)
            }
            return doubleArrayOf(x, y)
        }

        private fun solve(ramp: Double): Solved {
            var lo = 0.5
            var hi = 3.0
            repeat(40) {
                val mid = (lo + hi) / 2.0
                if (integrate(mid, ramp, 60, null, null)[1] > 1.0) lo = mid else hi = mid
            }
            val k0 = (lo + hi) / 2.0
            return Solved(k0, integrate(k0, ramp, 60, null, null)[0])
        }

        private val table: Array<Solved> by lazy { Array(TABLE) { solve(MAX_RAMP * it / (TABLE - 1)) } }

        private fun interp(t: Array<Solved>, pos: Double): Pair<Double, Double> {
            val i = pos.toInt().coerceIn(0, TABLE - 2)
            val f = pos - i
            return Pair(t[i].k0 + (t[i + 1].k0 - t[i].k0) * f, t[i].width + (t[i + 1].width - t[i].width) * f)
        }

        private val defaultCap: PillCap by lazy { computeCap(1.0) }

        private fun computeCap(wanted: Double): PillCap {
            val t = table
            val pos = (wanted / MAX_RAMP * (TABLE - 1)).coerceIn(0.0, (TABLE - 1).toDouble())
            val cacheKey = (pos * 1000.0).toLong()
            capCache[cacheKey]?.let { return it }
            val k0 = interp(t, pos).first
            val ramp = pos / (TABLE - 1) * MAX_RAMP
            val xs = DoubleArray(STEPS + 1)
            val ys = DoubleArray(STEPS + 1)
            val end = integrate(k0, ramp, STEPS, xs, ys)
            val fy = 1.0 / end[1]
            for (i in ys.indices) ys[i] = ys[i] * fy
            val built = PillCap(xs, ys, end[0])
            if (capCache.size < 64) {
                capCache.putIfAbsent(cacheKey, built)
            }
            return built
        }

        /** Builds the cap for [wanted] ramp radii, shortened so the cap width does not exceed [halfLength] radii. */
        fun forFit(wanted: Double, halfLength: Double): PillCap {
            if (wanted == 1.0 && halfLength >= defaultCap.width) return defaultCap
            val t = table
            var pos = (wanted / MAX_RAMP * (TABLE - 1)).coerceIn(0.0, (TABLE - 1).toDouble())
            if (interp(t, pos).second > halfLength) {
                var i = 0
                while (i < TABLE - 2 && t[i + 1].width <= halfLength) i++
                val w0 = t[i].width
                val w1 = t[i + 1].width
                val f = if (w1 > w0) ((halfLength - w0) / (w1 - w0)).coerceIn(0.0, 1.0) else 0.0
                pos = minOf(pos, i + f)
            }
            val cacheKey = (pos * 1000.0).toLong()
            capCache[cacheKey]?.let { return it }
            val k0 = interp(t, pos).first
            val ramp = pos / (TABLE - 1) * MAX_RAMP
            val xs = DoubleArray(STEPS + 1)
            val ys = DoubleArray(STEPS + 1)
            val end = integrate(k0, ramp, STEPS, xs, ys)
            val fy = 1.0 / end[1]
            for (i in ys.indices) ys[i] = ys[i] * fy
            val built = PillCap(xs, ys, end[0])
            if (capCache.size < 64) {
                capCache.putIfAbsent(cacheKey, built)
            }
            return built
        }
    }
}

/** Shape tokens. Radii were measured on a OnePlus 15 running ColorOS 17. */
@Immutable
class IrisShapes(
    val small: Shape = SmoothRoundedCornerShape(10.dp),
    val field: Shape = SmoothRoundedCornerShape(16.dp),
    val card: Shape = SmoothRoundedCornerShape(20.dp, smoothing = 0.55f),
    val popup: Shape = SmoothRoundedCornerShape(28.dp),
    val dialog: Shape = SmoothRoundedCornerShape(30.dp),
    val sheet: Shape = SmoothRoundedCornerShape(32.dp, 32.dp, 0.dp, 0.dp),
    /** Fully rounded with smooth ends (bottom nav pill, buttons, tabs, search bar); round buttons are circles. */
    val pill: Shape = SmoothPillShape(),
)

private class CachedTicketOutline(
    val width: Float,
    val height: Float,
    val density: Float,
    val outline: Outline,
)

/**
 * Boarding-pass ticket shape with semicircular edge cutouts aligned at [notchCenterYPx].
 * Caches the most recent [Outline] per (width, height, density) so repeated draw/layout
 * passes allocate zero Path objects.
 */
@Immutable
class IrisTicketShape(
    val cornerRadius: Dp = 24.dp,
    val notchRadius: Dp = 10.dp,
    val notchCenterYPx: Float = -1f,
) : Shape {
    @Volatile
    private var cachedOutline: CachedTicketOutline? = null

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = size.width
        val h = size.height
        val d = density.density
        val cached = cachedOutline
        if (cached != null && cached.width == w && cached.height == h && cached.density == d) {
            return cached.outline
        }

        val r = with(density) { cornerRadius.toPx() }.coerceAtMost(min(w, h) / 2f)
        val nr = with(density) { notchRadius.toPx() }.coerceAtMost(min(w, h) / 4f)
        val ny = notchCenterYPx
        val outline = if (ny <= r + nr || ny >= h - r - nr) {
            Outline.Rounded(RoundRect(0f, 0f, w, h, CornerRadius(r, r)))
        } else {
            val path = Path().apply {
                moveTo(r, 0f)
                lineTo(w - r, 0f)
                arcTo(Rect(w - 2f * r, 0f, w, 2f * r), -90f, 90f, false)
                lineTo(w, ny - nr)
                arcTo(Rect(w - nr, ny - nr, w + nr, ny + nr), -90f, -180f, false)
                lineTo(w, h - r)
                arcTo(Rect(w - 2f * r, h - 2f * r, w, h), 0f, 90f, false)
                lineTo(r, h)
                arcTo(Rect(0f, h - 2f * r, 2f * r, h), 90f, 90f, false)
                lineTo(0f, ny + nr)
                arcTo(Rect(-nr, ny - nr, nr, ny + nr), 90f, -180f, false)
                lineTo(0f, r)
                arcTo(Rect(0f, 0f, 2f * r, 2f * r), 180f, 90f, false)
                close()
            }
            Outline.Generic(path)
        }
        cachedOutline = CachedTicketOutline(w, h, d, outline)
        return outline
    }

    override fun equals(other: Any?): Boolean =
        other is IrisTicketShape &&
            cornerRadius == other.cornerRadius &&
            notchRadius == other.notchRadius &&
            notchCenterYPx == other.notchCenterYPx

    override fun hashCode(): Int {
        var result = cornerRadius.hashCode()
        result = 31 * result + notchRadius.hashCode()
        result = 31 * result + notchCenterYPx.hashCode()
        return result
    }
}
