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
 * Path definition for Solar Icons vectors shared by Iris UI modules and the host app.
 * Source: 480-Design/Solar-Icon-Set (via Iconify solar:*) · CC BY 4.0.
 */
data class SolarPathSpec(
    val pathData: String,
    val fill: Boolean = true,
    val stroke: Boolean = false,
    val fillAlpha: Float = 1f,
    val strokeAlpha: Float = 1f,
    val strokeWidth: Float = 1.65f,
    val evenOdd: Boolean = false,
)

fun buildSolarVector(name: String, paths: List<SolarPathSpec>): ImageVector {
    val builder = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    )
    for (p in paths) {
        val nodes = PathParser().parsePathString(p.pathData).toNodes()
        builder.addPath(
            pathData = nodes,
            pathFillType = if (p.evenOdd) PathFillType.EvenOdd else PathFillType.NonZero,
            fill = if (p.fill) SolidColor(Color.Black) else null,
            fillAlpha = p.fillAlpha,
            stroke = if (p.stroke) SolidColor(Color.Black) else null,
            strokeAlpha = p.strokeAlpha,
            strokeLineWidth = p.strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }
    return builder.build()
}

/**
 * Official Solar Icons (Linear / Bold / Bold Duotone).
 * Source: https://github.com/480-Design/Solar-Icon-Set (CC BY 4.0).
 */
object IrisIcons {
    /** solar:arrow-left-linear */
    val Back: ImageVector by lazy {
        buildSolarVector("Solar_Back", listOf(
            SolarPathSpec("M20 12H4M10 18L4 12L10 6", fill = false, stroke = true, strokeWidth = 1.65f),
        ))
    }
    /** solar:alt-arrow-right-linear */
    val ChevronRight: ImageVector by lazy {
        buildSolarVector("Solar_ChevronRight", listOf(
            SolarPathSpec("M9 5L15 12L9 19", fill = false, stroke = true, strokeWidth = 1.65f),
        ))
    }
    /** solar:add-linear */
    val Plus: ImageVector by lazy {
        buildSolarVector("Solar_Plus", listOf(
            SolarPathSpec("M4 12L20 12", fill = false, stroke = true, strokeWidth = 1.65f),
            SolarPathSpec("M12.0204 4L12.0205 20.0003", fill = false, stroke = true, strokeWidth = 1.65f),
        ))
    }
    /** solar:close-linear */
    val Close: ImageVector by lazy {
        buildSolarVector("Solar_Close", listOf(
            SolarPathSpec("M19.0068 5L5.00684 19", fill = false, stroke = true, strokeWidth = 1.65f),
            SolarPathSpec("M19 19L5 5", fill = false, stroke = true, strokeWidth = 1.65f),
        ))
    }
    /** solar:check-linear */
    val Check: ImageVector by lazy {
        buildSolarVector("Solar_Check", listOf(
            SolarPathSpec("M5 13L9 17L19 7", fill = false, stroke = true, strokeWidth = 1.65f),
        ))
    }
    /** solar:magnifer-bold-duotone */
    val Search: ImageVector by lazy {
        buildSolarVector("Solar_Search", listOf(
            SolarPathSpec("M20.313 11.157a9.157 9.157 0 1 1-18.313 0a9.157 9.157 0 0 1 18.313 0", fillAlpha = 0.45f),
            SolarPathSpec("m17.1 18.122l3.666 3.666a.723.723 0 0 0 1.023-1.022L18.122 17.1a9 9 0 0 1-1.022 1.022"),
        ))
    }
    /** solar:menu-dots-bold */
    val More: ImageVector by lazy {
        buildSolarVector("Solar_More", listOf(
            SolarPathSpec("M7 12C7 13.1046 6.10457 14 5 14C3.89543 14 3 13.1046 3 12C3 10.8954 3.89543 10 5 10C6.10457 10 7 10.8954 7 12Z"),
            SolarPathSpec("M14 12C14 13.1046 13.1046 14 12 14C10.8954 14 10 13.1046 10 12C10 10.8954 10.8954 10 12 10C13.1046 10 14 10.8954 14 12Z"),
            SolarPathSpec("M21 12C21 13.1046 20.1046 14 19 14C17.8954 14 17 13.1046 17 12C17 10.8954 17.8954 10 19 10C20.1046 10 21 10.8954 21 12Z"),
        ))
    }
    /** solar:trash-bin-trash-bold-duotone */
    val Trash: ImageVector by lazy {
        buildSolarVector("Solar_Trash", listOf(
            SolarPathSpec("M9.42578 11.4815C9.83777 11.4383 10.2049 11.7548 10.2461 12.1885L10.7461 17.4522C10.7871 17.8858 10.4862 18.2721 10.0742 18.3154C9.66223 18.3586 9.29511 18.0421 9.25391 17.6084L8.75391 12.3457C8.71269 11.9119 9.01362 11.5248 9.42578 11.4815Z"),
            SolarPathSpec("M14.5742 11.4815C14.9864 11.5248 15.2873 11.9119 15.2461 12.3457L14.7461 17.6084C14.7049 18.0422 14.3378 18.3586 13.9258 18.3154C13.5138 18.2721 13.2129 17.8858 13.2539 17.4522L13.7539 12.1885C13.7951 11.7548 14.1623 11.4384 14.5742 11.4815Z"),
            SolarPathSpec("M13.7393 2.00002C13.9618 1.99986 14.1558 1.99998 14.3389 2.03322C15.0621 2.16462 15.688 2.67737 16.0264 3.41603C16.112 3.60305 16.1729 3.8126 16.2432 4.05275L16.3584 4.44435C16.3778 4.51052 16.383 4.52913 16.3877 4.54396C16.5678 5.11018 17.1279 5.49355 17.6572 5.50881H20.2285C20.6545 5.50881 20.9999 5.90141 21 6.38576C21 6.87022 20.6546 7.26271 20.2285 7.26271H3.77148C3.34544 7.26271 3 6.87022 3 6.38576C3.00011 5.90141 3.3455 5.50881 3.77148 5.50881H6.43555C6.9649 5.49355 7.43218 5.11018 7.6123 4.54396C7.61702 4.52913 7.6222 4.51055 7.6416 4.44435L7.75684 4.05275C7.82709 3.8126 7.88799 3.60305 7.97363 3.41603C8.31193 2.67739 8.93792 2.16467 9.66113 2.03322C9.84415 1.99999 10.0383 1.99986 10.2607 2.00002H13.7393Z"),
            SolarPathSpec("M11.5956 22.0001H12.4044C15.1871 22.0001 16.5785 22.0001 17.4831 21.1142C18.3878 20.2283 18.4803 18.7751 18.6654 15.8686L18.9321 11.6807C19.0326 10.1037 19.0828 9.31524 18.6289 8.81558C18.1751 8.31592 17.4087 8.31592 15.876 8.31592H8.12405C6.59127 8.31592 5.82488 8.31592 5.37105 8.81558C4.91722 9.31524 4.96744 10.1037 5.06788 11.6807L5.33459 15.8686C5.5197 18.7751 5.61225 20.2283 6.51689 21.1142C7.42153 22.0001 8.81289 22.0001 11.5956 22.0001Z", fillAlpha = 0.45f),
        ))
    }
    /** solar:home-2-linear */
    val Home: ImageVector by lazy {
        buildSolarVector("Solar_Home", listOf(
            SolarPathSpec("M7.88403 3.86687L5.88403 5.10813C3.98695 6.28551 3.0384 6.87421 2.5192 7.82274C2 8.77128 2 9.91549 2 12.2039V13.725C2 17.6258 2 19.5763 3.17157 20.7881C4.34315 22 6.22876 22 10 22H14C17.7712 22 19.6569 22 20.8284 20.7881C22 19.5763 22 17.6258 22 13.725V12.2039C22 9.91549 22 8.77128 21.4808 7.82274C20.9616 6.87421 20.0131 6.28551 18.116 5.10812L16.116 3.86687C14.1106 2.62229 13.1079 2 12 2C10.8921 2 9.88939 2.62229 7.88403 3.86687Z", fill = false, stroke = true, strokeWidth = 1.65f),
            SolarPathSpec("M12 15L12 18", fill = false, stroke = true, strokeWidth = 1.65f),
        ))
    }
    /** solar:home-2-bold-duotone */
    val HomeFilled: ImageVector by lazy {
        buildSolarVector("Solar_HomeFilled", listOf(
            SolarPathSpec("M2 12.2039C2 9.91549 2 8.77128 2.5192 7.82274C3.0384 6.87421 3.98695 6.28551 5.88403 5.10813L7.88403 3.86687C9.88939 2.62229 10.8921 2 12 2C13.1079 2 14.1106 2.62229 16.116 3.86687L18.116 5.10812C20.0131 6.28551 20.9616 6.87421 21.4808 7.82274C22 8.77128 22 9.91549 22 12.2039V13.725C22 17.6258 22 19.5763 20.8284 20.7881C19.6569 22 17.7712 22 14 22H10C6.22876 22 4.34315 22 3.17157 20.7881C2 19.5763 2 17.6258 2 13.725V12.2039Z", fillAlpha = 0.45f),
            SolarPathSpec("M11.25 18C11.25 18.4142 11.5858 18.75 12 18.75C12.4142 18.75 12.75 18.4142 12.75 18V15C12.75 14.5858 12.4142 14.25 12 14.25C11.5858 14.25 11.25 14.5858 11.25 15V18Z"),
        ))
    }
    /** solar:star-bold-duotone */
    val Star: ImageVector by lazy {
        buildSolarVector("Solar_Star", listOf(
            SolarPathSpec("M18.4834 16.7674C17.8471 16.9195 17.1829 17 16.5 17C11.8056 17 8 13.1944 8 8.50001C8 8.01653 8.04036 7.54249 8.11791 7.08105C8.08172 7.11586 8.04432 7.14792 8.00494 7.17781C7.72433 7.39083 7.37485 7.46991 6.67589 7.62806L6.03954 7.77204C3.57986 8.32856 2.35002 8.60682 2.05742 9.54774C1.76482 10.4887 2.60325 11.4691 4.2801 13.4299L4.71392 13.9372C5.19042 14.4944 5.42868 14.773 5.53586 15.1177C5.64305 15.4624 5.60703 15.8341 5.53498 16.5776L5.4694 17.2544C5.21588 19.8706 5.08912 21.1787 5.85515 21.7602C6.62117 22.3417 7.77267 21.8116 10.0757 20.7512L10.6715 20.4768C11.3259 20.1755 11.6531 20.0249 12 20.0249C12.3469 20.0249 12.6741 20.1755 13.3285 20.4768L13.9243 20.7512C16.2273 21.8116 17.3788 22.3417 18.1449 21.7602C18.9109 21.1787 18.7841 19.8706 18.5306 17.2544L18.4834 16.7674Z"),
            SolarPathSpec("M9.15302 5.40838L8.82532 5.99623C8.46538 6.64194 8.28541 6.96479 8.0048 7.17781C8.04418 7.14791 8.08158 7.11586 8.11777 7.08105C8.04022 7.54249 7.99986 8.01653 7.99986 8.50001C7.99986 13.1944 11.8054 17 16.4999 17C17.1828 17 17.8469 16.9195 18.4833 16.7674L18.4649 16.5776C18.3928 15.8341 18.3568 15.4624 18.464 15.1177C18.5712 14.773 18.8094 14.4944 19.2859 13.9372L19.7198 13.4299C21.3966 11.4691 22.235 10.4886 21.9424 9.54773C21.6498 8.60682 20.42 8.32856 17.9603 7.77203L17.324 7.62805C16.625 7.4699 16.2755 7.39083 15.9949 7.17781C15.7143 6.96479 15.5343 6.64194 15.1744 5.99624L14.8467 5.40837C13.58 3.13612 12.9467 2 11.9999 2C11.053 2 10.4197 3.13613 9.15302 5.40838Z", fillAlpha = 0.45f),
        ))
    }
    /** solar:bell-bold-duotone */
    val Bell: ImageVector by lazy {
        buildSolarVector("Solar_Bell", listOf(
            SolarPathSpec("M18.7491 9V9.7041C18.7491 10.5491 18.9903 11.3752 19.4422 12.0782L20.5496 13.8012C21.5612 15.3749 20.789 17.5139 19.0296 18.0116C14.4273 19.3134 9.57274 19.3134 4.97036 18.0116C3.21105 17.5139 2.43882 15.3749 3.45036 13.8012L4.5578 12.0782C5.00972 11.3752 5.25087 10.5491 5.25087 9.7041V9C5.25087 5.13401 8.27256 2 12 2C15.7274 2 18.7491 5.13401 18.7491 9Z", fillAlpha = 0.45f),
            SolarPathSpec("M7.24316 18.5452C7.8941 20.5504 9.77767 22 11.9998 22C14.222 22 16.1055 20.5504 16.7565 18.5452C13.611 19.1355 10.3886 19.1355 7.24316 18.5452Z"),
        ))
    }
    /** solar:stopwatch-bold-duotone */
    val Stopwatch: ImageVector by lazy {
        buildSolarVector("Solar_Stopwatch", listOf(
            SolarPathSpec("M12 22C16.9706 22 21 17.9706 21 13C21 8.02944 16.9706 4 12 4C7.02944 4 3 8.02944 3 13C3 17.9706 7.02944 22 12 22Z", fillAlpha = 0.45f),
            SolarPathSpec("M12 8.25C12.4142 8.25 12.75 8.58579 12.75 9V13C12.75 13.4142 12.4142 13.75 12 13.75C11.5858 13.75 11.25 13.4142 11.25 13V9C11.25 8.58579 11.5858 8.25 12 8.25Z"),
            SolarPathSpec("M14 1C14.4142 1 14.75 1.33579 14.75 1.75C14.75 2.16421 14.4142 2.5 14 2.5H10C9.58579 2.5 9.25 2.16421 9.25 1.75C9.25 1.33579 9.58579 1 10 1H14Z"),
        ))
    }
    /** solar:widget-4-bold-duotone */
    val Grid: ImageVector by lazy {
        buildSolarVector("Solar_Grid", listOf(
            SolarPathSpec("M2 6.21053C2 4.22567 2 3.23323 2.65901 2.61662C3.31802 2 4.37868 2 6.5 2C8.62132 2 9.68198 2 10.341 2.61662C11 3.23323 11 4.22567 11 6.21053V17.7895C11 19.7743 11 20.7668 10.341 21.3834C9.68198 22 8.62132 22 6.5 22C4.37868 22 3.31802 22 2.65901 21.3834C2 20.7668 2 19.7743 2 17.7895V6.21053Z", fillAlpha = 0.45f),
            SolarPathSpec("M17.5 11C19.6213 11 20.6818 11.0002 21.3408 11.6445C21.9998 12.2889 22 13.3262 22 15.4004V17.5996C22 19.6738 21.9998 20.7111 21.3408 21.3555C20.6818 21.9998 19.6213 22 17.5 22C15.3787 22 14.3182 21.9998 13.6592 21.3555C13.0002 20.7111 13 19.6738 13 17.5996V15.4004C13 13.3262 13.0002 12.2889 13.6592 11.6445C14.3182 11.0002 15.3787 11 17.5 11Z"),
            SolarPathSpec("M18.625 2C19.6734 2 20.1978 2.00012 20.6113 2.17773C21.1625 2.41459 21.6008 2.8688 21.8291 3.44043C22.0003 3.86921 22 4.41293 22 5.5C22 6.58707 22.0003 7.13079 21.8291 7.55957C21.6008 8.1312 21.1625 8.58541 20.6113 8.82227C20.1978 8.99988 19.6734 9 18.625 9H16.375C15.3266 9 14.8022 8.99988 14.3887 8.82227C13.8375 8.58541 13.3992 8.1312 13.1709 7.55957C12.9997 7.13079 13 6.58707 13 5.5C13 4.41293 12.9997 3.86921 13.1709 3.44043C13.3992 2.8688 13.8375 2.41459 14.3887 2.17773C14.8022 2.00012 15.3266 2 16.375 2H18.625Z"),
        ))
    }
}
