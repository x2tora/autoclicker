package com.xitora.autoclicker.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

private fun strokeIcon(
    name: String,
    strokeWidth: Float = 2f,
    block: PathBuilder.() -> Unit,
): ImageVector = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).path(
    fill = null,
    stroke = SolidColor(Color.Black),
    strokeLineWidth = strokeWidth,
    strokeLineCap = StrokeCap.Round,
    strokeLineJoin = StrokeJoin.Round,
    pathBuilder = block,
).build()

private fun filledIcon(
    name: String,
    strokeWidth: Float = 0f,
    block: PathBuilder.() -> Unit,
): ImageVector = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).path(
    fill = SolidColor(Color.Black),
    stroke = if (strokeWidth > 0f) SolidColor(Color.Black) else null,
    strokeLineWidth = strokeWidth,
    strokeLineCap = StrokeCap.Round,
    strokeLineJoin = StrokeJoin.Round,
    pathBuilder = block,
).build()

private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
    moveTo(cx + r, cy)
    arcTo(r, r, 0f, true, true, cx - r, cy)
    arcTo(r, r, 0f, true, true, cx + r, cy)
    close()
}

private fun PathBuilder.roundRect(l: Float, t: Float, r: Float, b: Float, cr: Float) {
    moveTo(l + cr, t)
    lineTo(r - cr, t)
    arcTo(cr, cr, 0f, false, true, r, t + cr)
    lineTo(r, b - cr)
    arcTo(cr, cr, 0f, false, true, r - cr, b)
    lineTo(l + cr, b)
    arcTo(cr, cr, 0f, false, true, l, b - cr)
    lineTo(l, t + cr)
    arcTo(cr, cr, 0f, false, true, l + cr, t)
    close()
}

/**
 * AutoClicker vector icons authored in the exact stroke weight, viewport (24 dp),
 * and rounded cap/join grammar of `dev.irisui.core.IrisIcons`.
 */
object AppIcons {
    // Bottom navigation tab pairs (outline + filled)
    val Presets: ImageVector by lazy {
        strokeIcon("Presets", strokeWidth = 1.9f) {
            moveTo(3.5f, 7f)
            arcTo(2f, 2f, 0f, false, true, 5.5f, 5f)
            lineTo(9.2f, 5f)
            lineTo(11.3f, 7.5f)
            lineTo(18.5f, 7.5f)
            arcTo(2f, 2f, 0f, false, true, 20.5f, 9.5f)
            lineTo(20.5f, 17f)
            arcTo(2f, 2f, 0f, false, true, 18.5f, 19f)
            lineTo(5.5f, 19f)
            arcTo(2f, 2f, 0f, false, true, 3.5f, 17f)
            close()
        }
    }

    val PresetsFilled: ImageVector by lazy {
        filledIcon("PresetsFilled", strokeWidth = 1.2f) {
            moveTo(3.5f, 7f)
            arcTo(2f, 2f, 0f, false, true, 5.5f, 5f)
            lineTo(9.2f, 5f)
            lineTo(11.3f, 7.5f)
            lineTo(18.5f, 7.5f)
            arcTo(2f, 2f, 0f, false, true, 20.5f, 9.5f)
            lineTo(20.5f, 17f)
            arcTo(2f, 2f, 0f, false, true, 18.5f, 19f)
            lineTo(5.5f, 19f)
            arcTo(2f, 2f, 0f, false, true, 3.5f, 17f)
            close()
        }
    }

    val Touch: ImageVector by lazy {
        strokeIcon("Touch", strokeWidth = 1.9f) {
            circle(12f, 12f, 3.2f)
            circle(12f, 12f, 7.2f)
            moveTo(12f, 2.5f); lineTo(12f, 4.5f)
            moveTo(12f, 19.5f); lineTo(12f, 21.5f)
            moveTo(2.5f, 12f); lineTo(4.5f, 12f)
            moveTo(19.5f, 12f); lineTo(21.5f, 12f)
        }
    }

    val TouchFilled: ImageVector by lazy {
        ImageVector.Builder("TouchFilled", 24.dp, 24.dp, 24f, 24f).path(
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            circle(12f, 12f, 4.2f)
        }.path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            circle(12f, 12f, 8.2f)
            moveTo(12f, 2.2f); lineTo(12f, 4.2f)
            moveTo(12f, 19.8f); lineTo(12f, 21.8f)
            moveTo(2.2f, 12f); lineTo(4.2f, 12f)
            moveTo(19.8f, 12f); lineTo(21.8f, 12f)
        }.build()
    }

    val Guide: ImageVector by lazy {
        strokeIcon("Guide", strokeWidth = 1.9f) {
            moveTo(12f, 3f)
            lineTo(19.2f, 5.8f)
            lineTo(19.2f, 11.4f)
            curveTo(19.2f, 16.0f, 16.0f, 19.4f, 12f, 21f)
            curveTo(8.0f, 19.4f, 4.8f, 16.0f, 4.8f, 11.4f)
            lineTo(4.8f, 5.8f)
            close()
            moveTo(9f, 12f); lineTo(11.1f, 14.1f); lineTo(15.2f, 9.8f)
        }
    }

    val GuideFilled: ImageVector by lazy {
        ImageVector.Builder("GuideFilled", 24.dp, 24.dp, 24f, 24f).path(
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(12f, 3f)
            lineTo(19.2f, 5.8f)
            lineTo(19.2f, 11.4f)
            curveTo(19.2f, 16.0f, 16.0f, 19.4f, 12f, 21f)
            curveTo(8.0f, 19.4f, 4.8f, 16.0f, 4.8f, 11.4f)
            lineTo(4.8f, 5.8f)
            close()
        }.build()
    }

    // Settings gear
    val Settings: ImageVector by lazy {
        strokeIcon("Settings", strokeWidth = 1.85f) {
            circle(12f, 12f, 3.2f)
            circle(12f, 12f, 6.4f)
            for (i in 0 until 8) {
                val a = Math.toRadians(i * 45.0)
                val c = cos(a).toFloat()
                val s = sin(a).toFloat()
                moveTo(12f + 6.4f * c, 12f + 6.4f * s)
                lineTo(12f + 9.1f * c, 12f + 9.1f * s)
            }
        }
    }

    // Domain mode icons
    val SingleTarget: ImageVector by lazy {
        strokeIcon("SingleTarget", strokeWidth = 1.9f) {
            circle(12f, 12f, 6.8f)
            circle(12f, 12f, 2.2f)
            moveTo(12f, 2.5f); lineTo(12f, 5.8f)
            moveTo(12f, 18.2f); lineTo(12f, 21.5f)
            moveTo(2.5f, 12f); lineTo(5.8f, 12f)
            moveTo(18.2f, 12f); lineTo(21.5f, 12f)
        }
    }

    val MultiTarget: ImageVector by lazy {
        strokeIcon("MultiTarget", strokeWidth = 1.9f) {
            circle(8.2f, 8.2f, 4.4f)
            circle(15.8f, 15.8f, 4.4f)
            circle(8.2f, 8.2f, 1.2f)
            circle(15.8f, 15.8f, 1.2f)
        }
    }

    val Scenario: ImageVector by lazy {
        strokeIcon("Scenario", strokeWidth = 1.9f) {
            circle(6.5f, 6.5f, 2.8f)
            circle(17.5f, 17.5f, 2.8f)
            moveTo(9.3f, 6.5f); lineTo(14.5f, 6.5f)
            arcTo(3f, 3f, 0f, false, true, 17.5f, 9.5f)
            lineTo(17.5f, 14.7f)
            moveTo(6.5f, 9.3f); lineTo(6.5f, 14.5f)
            arcTo(3f, 3f, 0f, false, false, 9.5f, 17.5f)
            lineTo(14.7f, 17.5f)
        }
    }

    // Playback & actions
    val Play: ImageVector by lazy {
        filledIcon("Play", strokeWidth = 1.6f) {
            moveTo(8f, 5.5f)
            lineTo(18.5f, 12f)
            lineTo(8f, 18.5f)
            close()
        }
    }

    val Pause: ImageVector by lazy {
        filledIcon("Pause", strokeWidth = 0f) {
            roundRect(6.5f, 5f, 10.2f, 19f, 1.2f)
            roundRect(13.8f, 5f, 17.5f, 19f, 1.2f)
        }
    }

    val Stop: ImageVector by lazy {
        filledIcon("Stop", strokeWidth = 0f) {
            roundRect(6f, 6f, 18f, 18f, 2.4f)
        }
    }

    val Copy: ImageVector by lazy {
        strokeIcon("Copy", strokeWidth = 1.85f) {
            roundRect(9f, 9f, 20f, 20f, 2.2f)
            moveTo(5.5f, 15f)
            lineTo(5f, 15f)
            arcTo(2f, 2f, 0f, false, true, 3.5f, 13f)
            lineTo(3.5f, 5.5f)
            arcTo(2f, 2f, 0f, false, true, 5.5f, 3.5f)
            lineTo(13f, 3.5f)
            arcTo(2f, 2f, 0f, false, true, 15f, 5.5f)
            lineTo(15f, 6f)
        }
    }

    val Edit: ImageVector by lazy {
        strokeIcon("Edit", strokeWidth = 1.85f) {
            moveTo(16.8f, 3.8f)
            lineTo(20.2f, 7.2f)
            lineTo(8.2f, 19.2f)
            lineTo(4f, 20f)
            lineTo(4.8f, 15.8f)
            close()
            moveTo(14.3f, 6.3f); lineTo(17.7f, 9.7f)
        }
    }

    val Share: ImageVector by lazy {
        strokeIcon("Share", strokeWidth = 1.85f) {
            circle(18f, 5.5f, 2.5f)
            circle(6f, 12f, 2.5f)
            circle(18f, 18.5f, 2.5f)
            moveTo(8.2f, 10.7f); lineTo(15.8f, 6.8f)
            moveTo(8.2f, 13.3f); lineTo(15.8f, 17.2f)
        }
    }

    val QrCode: ImageVector by lazy {
        strokeIcon("QrCode", strokeWidth = 1.8f) {
            roundRect(3.5f, 3.5f, 9.5f, 9.5f, 1.2f)
            roundRect(14.5f, 3.5f, 20.5f, 9.5f, 1.2f)
            roundRect(3.5f, 14.5f, 9.5f, 20.5f, 1.2f)
            moveTo(14.5f, 14.5f); lineTo(17f, 14.5f)
            moveTo(20.5f, 14.5f); lineTo(20.5f, 17f)
            moveTo(14.5f, 18f); lineTo(14.5f, 20.5f); lineTo(17.5f, 20.5f)
            moveTo(20.5f, 20.5f); lineTo(20.5f, 20.5f)
        }
    }

    val Export: ImageVector by lazy {
        strokeIcon("Export", strokeWidth = 1.9f) {
            moveTo(12f, 15f); lineTo(12f, 4f)
            moveTo(7.5f, 8.5f); lineTo(12f, 4f); lineTo(16.5f, 8.5f)
            moveTo(4f, 14.5f); lineTo(4f, 18.2f)
            arcTo(2f, 2f, 0f, false, false, 6f, 20.2f)
            lineTo(18f, 20.2f)
            arcTo(2f, 2f, 0f, false, false, 20f, 18.2f)
            lineTo(20f, 14.5f)
        }
    }

    val Import: ImageVector by lazy {
        strokeIcon("Import", strokeWidth = 1.9f) {
            moveTo(12f, 4f); lineTo(12f, 15f)
            moveTo(7.5f, 10.5f); lineTo(12f, 15f); lineTo(16.5f, 10.5f)
            moveTo(4f, 14.5f); lineTo(4f, 18.2f)
            arcTo(2f, 2f, 0f, false, false, 6f, 20.2f)
            lineTo(18f, 20.2f)
            arcTo(2f, 2f, 0f, false, false, 20f, 18.2f)
            lineTo(20f, 14.5f)
        }
    }

    val Database: ImageVector by lazy {
        strokeIcon("Database", strokeWidth = 1.85f) {
            moveTo(4.5f, 6.5f)
            arcTo(7.5f, 2.8f, 0f, true, true, 19.5f, 6.5f)
            arcTo(7.5f, 2.8f, 0f, true, true, 4.5f, 6.5f)
            moveTo(4.5f, 6.5f); lineTo(4.5f, 17.5f)
            arcTo(7.5f, 2.8f, 0f, false, false, 19.5f, 17.5f)
            lineTo(19.5f, 6.5f)
            moveTo(4.5f, 12f)
            arcTo(7.5f, 2.8f, 0f, false, false, 19.5f, 12f)
        }
    }

    val Refresh: ImageVector by lazy {
        strokeIcon("Refresh", strokeWidth = 1.9f) {
            moveTo(19.5f, 12f)
            arcTo(7.5f, 7.5f, 0f, true, true, 17.3f, 6.7f)
            moveTo(19.8f, 4.5f); lineTo(17.3f, 7.2f); lineTo(14.5f, 7.2f)
        }
    }

    val Warning: ImageVector by lazy {
        strokeIcon("Warning", strokeWidth = 1.9f) {
            moveTo(12f, 3.8f)
            lineTo(20.6f, 19f)
            lineTo(3.4f, 19f)
            close()
            moveTo(12f, 9.5f); lineTo(12f, 13.5f)
            moveTo(12f, 16.3f); lineTo(12f, 16.4f)
        }
    }

    val CheckCircle: ImageVector by lazy {
        strokeIcon("CheckCircle", strokeWidth = 1.9f) {
            circle(12f, 12f, 8.8f)
            moveTo(8.3f, 12.2f); lineTo(10.8f, 14.7f); lineTo(15.8f, 9.5f)
        }
    }

    val Lock: ImageVector by lazy {
        strokeIcon("Lock", strokeWidth = 1.9f) {
            roundRect(5f, 10.5f, 19f, 20f, 2.2f)
            moveTo(8.2f, 10.5f); lineTo(8.2f, 7.6f)
            arcTo(3.8f, 3.8f, 0f, false, true, 15.8f, 7.6f)
            lineTo(15.8f, 10.5f)
        }
    }

    val Paste: ImageVector by lazy {
        strokeIcon("Paste", strokeWidth = 1.85f) {
            roundRect(8.5f, 3f, 15.5f, 6f, 1f)
            moveTo(8.5f, 4.5f); lineTo(6.5f, 4.5f)
            arcTo(1.8f, 1.8f, 0f, false, false, 4.7f, 6.3f)
            lineTo(4.7f, 18.8f)
            arcTo(1.8f, 1.8f, 0f, false, false, 6.5f, 20.6f)
            lineTo(17.5f, 20.6f)
            arcTo(1.8f, 1.8f, 0f, false, false, 19.3f, 18.8f)
            lineTo(19.3f, 6.3f)
            arcTo(1.8f, 1.8f, 0f, false, false, 17.5f, 4.5f)
            lineTo(15.5f, 4.5f)
            moveTo(8.5f, 11.5f); lineTo(15.5f, 11.5f)
            moveTo(8.5f, 15.5f); lineTo(13.5f, 15.5f)
        }
    }

    val ImageCard: ImageVector by lazy {
        strokeIcon("ImageCard", strokeWidth = 1.85f) {
            roundRect(3.5f, 4.5f, 20.5f, 19.5f, 2.5f)
            circle(8.8f, 9.6f, 1.6f)
            moveTo(4f, 17.8f); lineTo(9.2f, 12.8f); lineTo(13.2f, 16.4f); lineTo(16.2f, 13.8f); lineTo(20f, 17.8f)
        }
    }

    val Info: ImageVector by lazy {
        strokeIcon("Info", strokeWidth = 1.9f) {
            circle(12f, 12f, 8.8f)
            moveTo(12f, 11f); lineTo(12f, 16.2f)
            moveTo(12f, 7.8f); lineTo(12f, 7.9f)
        }
    }

    val ArrowUp: ImageVector by lazy {
        strokeIcon("ArrowUp", strokeWidth = 1.9f) {
            moveTo(12f, 18.5f); lineTo(12f, 5.5f)
            moveTo(6.5f, 11f); lineTo(12f, 5.5f); lineTo(17.5f, 11f)
        }
    }

    val ArrowDown: ImageVector by lazy {
        strokeIcon("ArrowDown", strokeWidth = 1.9f) {
            moveTo(12f, 5.5f); lineTo(12f, 18.5f)
            moveTo(6.5f, 13f); lineTo(12f, 18.5f); lineTo(17.5f, 13f)
        }
    }

    val History: ImageVector by lazy {
        strokeIcon("History", strokeWidth = 1.9f) {
            circle(12f, 12f, 8.6f)
            moveTo(12f, 7.2f); lineTo(12f, 12.2f); lineTo(15.6f, 14.4f)
        }
    }

    val HistoryFilled: ImageVector by lazy {
        ImageVector.Builder("HistoryFilled", 24.dp, 24.dp, 24f, 24f).path(
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            circle(12f, 12f, 9f)
        }.path(
            fill = null,
            stroke = SolidColor(Color.White),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(12f, 7.2f); lineTo(12f, 12.2f); lineTo(15.6f, 14.4f)
        }.build()
    }

    val Pin: ImageVector by lazy {
        strokeIcon("Pin", strokeWidth = 1.85f) {
            moveTo(14.5f, 4f); lineTo(20f, 9.5f)
            lineTo(16.8f, 12.7f); lineTo(15.5f, 16f); lineTo(8f, 8.5f); lineTo(11.3f, 7.2f); close()
            moveTo(11.6f, 12.4f); lineTo(4.5f, 19.5f)
        }
    }

    val Archive: ImageVector by lazy {
        strokeIcon("Archive", strokeWidth = 1.85f) {
            roundRect(3f, 4f, 21f, 8f, 1.4f)
            moveTo(4.8f, 8f); lineTo(4.8f, 18.2f)
            arcTo(1.8f, 1.8f, 0f, false, false, 6.6f, 20f)
            lineTo(17.4f, 20f)
            arcTo(1.8f, 1.8f, 0f, false, false, 19.2f, 18.2f)
            lineTo(19.2f, 8f)
            moveTo(9.5f, 13f); lineTo(14.5f, 13f)
        }
    }

    val Tools: ImageVector by lazy {
        strokeIcon("Tools", strokeWidth = 1.85f) {
            moveTo(14.7f, 6.3f)
            arcTo(1f, 1f, 0f, false, false, 14.7f, 7.7f)
            lineTo(16.3f, 9.3f)
            arcTo(1f, 1f, 0f, false, false, 17.7f, 9.3f)
            lineTo(20.6f, 6.4f)
            arcTo(5.5f, 5.5f, 0f, false, true, 13.5f, 13.5f)
            lineTo(6.8f, 20.2f)
            arcTo(2f, 2f, 0f, false, true, 3.8f, 17.2f)
            lineTo(10.5f, 10.5f)
            arcTo(5.5f, 5.5f, 0f, false, true, 17.6f, 3.4f)
            close()
        }
    }

    val Sort: ImageVector by lazy {
        strokeIcon("Sort", strokeWidth = 1.9f) {
            moveTo(4f, 6.5f); lineTo(20f, 6.5f)
            moveTo(6.5f, 12f); lineTo(17.5f, 12f)
            moveTo(9.5f, 17.5f); lineTo(14.5f, 17.5f)
        }
    }

    val Layers: ImageVector by lazy {
        strokeIcon("Layers", strokeWidth = 1.85f) {
            moveTo(12f, 4.5f); lineTo(20f, 9f); lineTo(12f, 13.5f); lineTo(4f, 9f); close()
            moveTo(4f, 13.2f); lineTo(12f, 17.7f); lineTo(20f, 13.2f)
            moveTo(4f, 16.8f); lineTo(12f, 21.3f); lineTo(20f, 16.8f)
        }
    }

    val Tag: ImageVector by lazy {
        strokeIcon("Tag", strokeWidth = 1.85f) {
            moveTo(4f, 5.5f)
            arcTo(1.5f, 1.5f, 0f, false, true, 5.5f, 4f)
            lineTo(11.6f, 4f)
            lineTo(20f, 12.4f)
            arcTo(1.6f, 1.6f, 0f, false, true, 20f, 14.7f)
            lineTo(14.7f, 20f)
            arcTo(1.6f, 1.6f, 0f, false, true, 12.4f, 20f)
            lineTo(4f, 11.6f)
            close()
            circle(8.2f, 8.2f, 1.2f)
        }
    }

    val ChevronLeft: ImageVector by lazy {
        strokeIcon("ChevronLeft", strokeWidth = 1.8f) {
            moveTo(15f, 5f); lineTo(8f, 12f); lineTo(15f, 19f)
        }
    }
}
