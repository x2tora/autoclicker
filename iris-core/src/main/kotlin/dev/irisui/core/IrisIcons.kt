package dev.irisui.core

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Solar Icons vector definitions (Bold Duotone & Outline).
 * Source: https://github.com/480-Design/Solar-Icon-Set (via Iconify solar:*)
 * License: Creative Commons Attribution 4.0 International (CC BY 4.0)
 * https://creativecommons.org/licenses/by/4.0/
 */
private data class SolarPath(
    val d: String,
    val evenOdd: Boolean = false,
    val alpha: Float = 1f,
    val strokeWidth: Float = 0f,
)

private fun buildSolarVector(name: String, paths: List<SolarPath>): ImageVector {
    val builder = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    )
    paths.forEach { p ->
        val nodes = PathParser().parsePathString(p.d).toNodes()
        if (p.strokeWidth > 0f) {
            builder.addPath(
                pathData = nodes,
                pathFillType = if (p.evenOdd) PathFillType.EvenOdd else PathFillType.NonZero,
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeAlpha = p.alpha,
                strokeLineWidth = p.strokeWidth,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        } else {
            builder.addPath(
                pathData = nodes,
                pathFillType = if (p.evenOdd) PathFillType.EvenOdd else PathFillType.NonZero,
                fill = SolidColor(Color.Black),
                fillAlpha = p.alpha,
            )
        }
    }
    return builder.build()
}

object IrisIcons {
    val Back: ImageVector by lazy {
        buildSolarVector("Back", listOf(
            SolarPath("M10.5303 5.46967C10.8232 5.76256 10.8232 6.23744 10.5303 6.53033L5.81066 11.25H20C20.4142 11.25 20.75 11.5858 20.75 12C20.75 12.4142 20.4142 12.75 20 12.75H5.81066L10.5303 17.4697C10.8232 17.7626 10.8232 18.2374 10.5303 18.5303C10.2374 18.8232 9.76256 18.8232 9.46967 18.5303L3.46967 12.5303C3.17678 12.2374 3.17678 11.7626 3.46967 11.4697L9.46967 5.46967C9.76256 5.17678 10.2374 5.17678 10.5303 5.46967Z", evenOdd = true),
        ))
    }
    val ChevronRight: ImageVector by lazy {
        buildSolarVector("ChevronRight", listOf(
            SolarPath("M8.51192 4.43056C8.82641 4.16099 9.29989 4.19741 9.56946 4.5119L15.5695 11.5119C15.8102 11.7928 15.8102 12.2072 15.5695 12.4881L9.56946 19.4881C9.29989 19.8026 8.82641 19.839 8.51192 19.5694C8.19743 19.2999 8.161 18.8264 8.43057 18.5119L14.0122 12L8.43057 5.48809C8.161 5.1736 8.19743 4.70012 8.51192 4.43056Z", evenOdd = true),
        ))
    }
    /** Solar bare plus matching solar:add-circle-bold-duotone stroke grammar (1.5 px). */
    val Plus: ImageVector by lazy {
        buildSolarVector("Plus", listOf(
            SolarPath("M12 4.25C12.4142 4.25 12.75 4.58579 12.75 5V11.25H19C19.4142 11.25 19.75 11.5858 19.75 12C19.75 12.4142 19.4142 12.75 19 12.75H12.75V19C12.75 19.4142 12.4142 19.75 12 19.75C11.5858 19.75 11.25 19.4142 11.25 19V12.75H5C4.58579 12.75 4.25 12.4142 4.25 12C4.25 11.5858 4.58579 11.25 5 11.25H11.25V5C11.25 4.58579 11.5858 4.25 12 4.25Z"),
        ))
    }
    val Close: ImageVector by lazy {
        buildSolarVector("Close", listOf(
            SolarPath("M18.4765 4.46976C18.7694 4.17693 19.2442 4.17689 19.5371 4.46976C19.8298 4.76265 19.8298 5.23746 19.5371 5.53031L13.0634 12.003L19.5302 18.4698C19.8229 18.7626 19.823 19.2375 19.5302 19.5303C19.2374 19.8232 18.7626 19.8231 18.4697 19.5303L12.0029 13.0635L5.53705 19.5303C5.2442 19.8231 4.76939 19.823 4.47651 19.5303C4.18363 19.2374 4.18367 18.7627 4.47651 18.4698L10.9423 12.003L4.46967 5.53031C4.17678 5.23742 4.17678 4.76266 4.46967 4.46976C4.76257 4.17693 5.23734 4.17689 5.53022 4.46976L12.0029 10.9424L18.4765 4.46976Z"),
        ))
    }
    val Check: ImageVector by lazy {
        buildSolarVector("Check", listOf(
            SolarPath("M18.4697 6.46973C18.7626 6.17684 19.2373 6.17684 19.5302 6.46973C19.8231 6.76262 19.8231 7.23738 19.5302 7.53028L9.53022 17.5303C9.23732 17.8232 8.76256 17.8232 8.46967 17.5303L4.46967 13.5303C4.17678 13.2374 4.17678 12.7626 4.46967 12.4697C4.76256 12.1768 5.23732 12.1768 5.53022 12.4697L8.99994 15.9395L18.4697 6.46973Z"),
        ))
    }
    val Search: ImageVector by lazy {
        buildSolarVector("Search", listOf(
            SolarPath("M20.313 11.157a9.157 9.157 0 1 1-18.313 0a9.157 9.157 0 0 1 18.313 0", alpha = 0.45f),
            SolarPath("m17.1 18.122l3.666 3.666a.723.723 0 0 0 1.023-1.022L18.122 17.1a9 9 0 0 1-1.022 1.022"),
        ))
    }
    val More: ImageVector by lazy {
        buildSolarVector("More", listOf(
            SolarPath("M12 14C10.8954 14 10 13.1046 10 12C10 10.8954 10.8954 10 12 10C13.1046 10 14 10.8954 14 12C14 13.1046 13.1046 14 12 14Z", alpha = 0.45f),
            SolarPath("M12 7C10.8954 7 10 6.10457 10 5C10 3.89543 10.8954 3 12 3C13.1046 3 14 3.89543 14 5C14 6.10457 13.1046 7 12 7Z"),
            SolarPath("M12 21C10.8954 21 10 20.1046 10 19C10 17.8954 10.8954 17 12 17C13.1046 17 14 17.8954 14 19C14 20.1046 13.1046 21 12 21Z"),
        ))
    }
}
