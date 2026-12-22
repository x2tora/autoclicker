package com.xitora.autoclicker.ui.icons

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Solar Icons (Bold Duotone) + AutoClicker domain duotone icon engine.
 * License: Solar Icons — CC BY 4.0 (https://www.figma.com/community/file/1166831539721848736)
 * 2-layer rendering: Primary (alpha = 1.0f) + Secondary (alpha = 0.43f).
 */
@Immutable
data class DuotoneIconSpec(
    val primaryPaths: List<String>,
    val secondaryPaths: List<String>,
    val viewportSize: Float = 24f
)

@Composable
fun ToraDuotoneIcon(
    icon: DuotoneIconSpec,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    secondaryAlpha: Float = 0.43f,
    contentDescription: String? = null
) {
    val primaryParsed = remember(icon) {
        icon.primaryPaths.map { d -> PathParser().parsePathString(d).toPath() }
    }
    val secondaryParsed = remember(icon) {
        icon.secondaryPaths.map { d -> PathParser().parsePathString(d).toPath() }
    }
    val semMod = if (contentDescription != null) {
        Modifier.semantics {
            this.contentDescription = contentDescription
            this.role = Role.Image
        }
    } else {
        Modifier
    }

    Canvas(
        modifier = modifier
            .size(size)
            .then(semMod)
    ) {
        val sx = this.size.width / icon.viewportSize
        val sy = this.size.height / icon.viewportSize
        scale(scaleX = sx, scaleY = sy, pivot = androidx.compose.ui.geometry.Offset.Zero) {
            val secColor = tint.copy(alpha = (tint.alpha * secondaryAlpha).coerceIn(0f, 1f))
            secondaryParsed.forEach { path: Path ->
                drawPath(path = path, color = secColor)
            }
            primaryParsed.forEach { path: Path ->
                drawPath(path = path, color = tint)
            }
        }
    }
}

object ToraIcons {
    // Navigation & Core
    val Home = DuotoneIconSpec(
        secondaryPaths = listOf(
            "M12 2.5L3 9.75V19.5C3 20.88 4.12 22 5.5 22H18.5C19.88 22 21 20.88 21 19.5V9.75L12 2.5Z"
        ),
        primaryPaths = listOf(
            "M12 1.8C12.42 1.8 12.83 1.95 13.15 2.22L21.6 9.12C22.02 9.46 22.08 10.08 21.74 10.5C21.4 10.92 20.78 10.98 20.36 10.64L12 3.82L3.64 10.64C3.22 10.98 2.6 10.92 2.26 10.5C1.92 10.08 1.98 9.46 2.4 9.12L10.85 2.22C11.17 1.95 11.58 1.8 12 1.8Z",
            "M9 22V16C9 14.9 9.9 14 11 14H13C14.1 14 15 14.9 15 16V22H9Z"
        )
    )

    val History = DuotoneIconSpec(
        secondaryPaths = listOf(
            "M12 2C6.48 2 2 6.48 2 12C2 17.52 6.48 22 12 22C17.52 22 22 17.52 22 12C22 6.48 17.52 2 12 2Z"
        ),
        primaryPaths = listOf(
            "M12 7C12.55 7 13 7.45 13 8V11.59L15.71 14.29C16.1 14.68 16.1 15.32 15.71 15.71C15.32 16.1 14.68 16.1 14.29 15.71L11.29 12.71C11.11 12.52 11 12.27 11 12V8C11 7.45 11.45 7 12 7Z"
        )
    )

    val Plus = DuotoneIconSpec(
        secondaryPaths = listOf(
            "M12 2C6.48 2 2 6.48 2 12C2 17.52 6.48 22 12 22C17.52 22 22 17.52 22 12C22 6.48 17.52 2 12 2Z"
        ),
        primaryPaths = listOf(
            "M12 7.25C12.55 7.25 13 7.7 13 8.25V11H15.75C16.3 11 16.75 11.45 16.75 12C16.75 12.55 16.3 13 15.75 13H13V15.75C13 16.3 12.55 16.75 12 16.75C11.45 16.75 11 16.3 11 15.75V13H8.25C7.7 13 7.25 12.55 7.25 12C7.25 11.45 7.7 11 8.25 11H11V8.25C11 7.7 11.45 7.25 12 7.25Z"
        )
    )

    val PlusBare = DuotoneIconSpec(
        secondaryPaths = emptyList(),
        primaryPaths = listOf(
            "M12 5C12.69 5 13.25 5.56 13.25 6.25V10.75H17.75C18.44 10.75 19 11.31 19 12C19 12.69 18.44 13.25 17.75 13.25H13.25V17.75C13.25 18.44 12.69 19 12 19C11.31 19 10.75 18.44 10.75 17.75V13.25H6.25C5.56 13.25 5 12.69 5 12C5 11.31 5.56 10.75 6.25 10.75H10.75V6.25C10.75 5.56 11.31 5 12 5Z"
        )
    )

    val Search = DuotoneIconSpec(
        secondaryPaths = listOf(
            "M11 3C6.58 3 3 6.58 3 11C3 15.42 6.58 19 11 19C15.42 19 19 15.42 19 11C19 6.58 15.42 3 11 3Z"
        ),
        primaryPaths = listOf(
            "M17.3 15.88L21.2 19.79C21.59 20.18 21.59 20.81 21.2 21.2C20.81 21.59 20.18 21.59 19.79 21.2L15.88 17.3C16.42 16.88 16.88 16.42 17.3 15.88Z"
        )
    )

    val Settings = DuotoneIconSpec(
        secondaryPaths = listOf(
            "M12 2.2C12.8 2.2 13.5 2.75 13.7 3.52L14.08 4.98C14.72 5.21 15.32 5.55 15.85 5.99L17.28 5.52C18.04 5.27 18.88 5.57 19.29 6.26L20.54 8.42C20.94 9.11 20.8 10 20.19 10.52L19.04 11.49C19.08 11.83 19.1 12.17 19.04 12.51L20.19 13.48C20.8 14 20.94 14.89 20.54 15.58L19.29 17.74C18.88 18.43 18.04 18.73 17.28 18.48L15.85 18.01C15.32 18.45 14.72 18.79 14.08 19.02L13.7 20.48C13.5 21.25 12.8 21.8 12 21.8C11.2 21.8 10.5 21.25 10.3 20.48L9.92 19.02C9.28 18.79 8.68 18.45 8.15 18.01L6.72 18.48C5.96 18.73 5.12 18.43 4.71 17.74L3.46 15.58C3.06 14.89 3.2 14 3.81 13.48L4.96 12.51C4.92 12.17 4.92 11.83 4.96 11.49L3.81 10.52C3.2 10 3.06 9.11 3.46 8.42L4.71 6.26C5.12 5.57 5.96 5.27 6.72 5.52L8.15 5.99C8.68 5.55 9.28 5.21 9.92 4.98L10.3 3.52C10.5 2.75 11.2 2.2 12 2.2Z"
        ),
        primaryPaths = listOf(
            "M12 8.75C10.2 8.75 8.75 10.2 8.75 12C8.75 13.8 10.2 15.25 12 15.25C13.8 15.25 15.25 13.8 15.25 12C15.25 10.2 13.8 8.75 12 8.75Z"
        )
    )

    val Tools = DuotoneIconSpec(
        secondaryPaths = listOf(
            "M14.7 6.3A1 1 0 0 0 14.7 7.7L16.3 9.3A1 1 0 0 0 17.7 9.3L21.47 5.53A6 6 0 0 1 13.53 13.47L6.62 20.38A2.12 2.12 0 0 1 3.62 17.38L10.53 10.47A6 6 0 0 1 18.47 2.53L14.7 6.3Z"
        ),
        primaryPaths = listOf(
            "M4.5 18.5A1.2 1.2 0 1 0 6.9 18.5A1.2 1.2 0 1 0 4.5 18.5Z"
        )
    )

    // Domain Mode Icons
    val SingleTarget = DuotoneIconSpec(
        secondaryPaths = listOf(
            "M12 3C7.03 3 3 7.03 3 12C3 16.97 7.03 21 12 21C16.97 21 21 16.97 21 12C21 7.03 16.97 3 12 3ZM12 18.5C8.41 18.5 5.5 15.59 5.5 12C5.5 8.41 8.41 5.5 12 5.5C15.59 5.5 18.5 8.41 18.5 12C18.5 15.59 15.59 18.5 12 18.5Z"
        ),
        primaryPaths = listOf(
            "M12 8.5C10.07 8.5 8.5 10.07 8.5 12C8.5 13.93 10.07 15.5 12 15.5C13.93 15.5 15.5 13.93 15.5 12C15.5 10.07 13.93 8.5 12 8.5Z",
            "M12 1.5C12.55 1.5 13 1.95 13 2.5V5C13 5.55 12.55 6 12 6C11.45 6 11 5.55 11 5V2.5C11 1.95 11.45 1.5 12 1.5Z",
            "M12 18C12.55 18 13 18.45 13 19V21.5C13 22.05 12.55 22.5 12 22.5C11.45 22.5 11 22.05 11 21.5V19C11 18.45 11.45 18 12 18Z",
            "M1.5 12C1.5 11.45 1.95 11 2.5 11H5C5.55 11 6 11.45 6 12C6 12.55 5.55 13 5 13H2.5C1.95 13 1.5 12.55 1.5 12Z",
            "M18 12C18 11.45 18.45 11 19 11H21.5C22.05 11 22.5 11.45 22.5 12C22.5 12.55 22.05 13 21.5 13H19C18.45 13 18 12.55 18 12Z"
        )
    )

    val MultiTarget = DuotoneIconSpec(
        secondaryPaths = listOf(
            "M7 4C4.24 4 2 6.24 2 9C2 11.76 4.24 14 7 14C9.76 14 12 11.76 12 9C12 6.24 9.76 4 7 4Z",
            "M17 10C14.24 10 12 12.24 12 15C12 17.76 14.24 20 17 20C19.76 20 22 17.76 22 15C22 12.24 19.76 10 17 10Z"
        ),
        primaryPaths = listOf(
            "M7 6.8C5.78 6.8 4.8 7.78 4.8 9C4.8 10.22 5.78 11.2 7 11.2C8.22 11.2 9.2 10.22 9.2 9C9.2 7.78 8.22 6.8 7 6.8Z",
            "M17 12.8C15.78 12.8 14.8 13.78 14.8 15C14.8 16.22 15.78 17.2 17 17.2C18.22 17.2 19.2 16.22 19.2 15C19.2 13.78 18.22 12.8 17 12.8Z"
        )
    )

    val Scenario = DuotoneIconSpec(
        secondaryPaths = listOf(
            "M6 4C4.34 4 3 5.34 3 7C3 8.66 4.34 10 6 10C7.66 10 9 8.66 9 7C9 5.34 7.66 4 6 4Z",
            "M18 14C16.34 14 15 15.34 15 17C15 18.66 16.34 20 18 20C19.66 20 21 18.66 21 17C21 15.34 19.66 14 18 14Z"
        ),
        primaryPaths = listOf(
            "M9 6H14C16.76 6 19 8.24 19 11V14H17V11C17 9.34 15.66 8 14 8H9V6Z",
            "M6 10V14C6 16.21 7.79 18 10 18H15V16H10C8.9 16 8 15.1 8 14V10H6Z",
            "M6 5.5C5.17 5.5 4.5 6.17 4.5 7C4.5 7.83 5.17 8.5 6 8.5C6.83 8.5 7.5 7.83 7.5 7C7.5 6.17 6.83 5.5 6 5.5Z",
            "M18 15.5C17.17 15.5 16.5 16.17 16.5 17C16.5 17.83 17.17 18.5 18 18.5C18.83 18.5 19.5 17.83 19.5 17C19.5 16.17 18.83 15.5 18 15.5Z"
        )
    )

    // Actions
    val Play = DuotoneIconSpec(
        secondaryPaths = listOf(
            "M12 2C6.48 2 2 6.48 2 12C2 17.52 6.48 22 12 22C17.52 22 22 17.52 22 12C22 6.48 17.52 2 12 2Z"
        ),
        primaryPaths = listOf(
            "M9.75 8.55C9.75 7.76 10.62 7.28 11.29 7.69L16.82 11.14C17.46 11.54 17.46 12.46 16.82 12.86L11.29 16.31C10.62 16.72 9.75 16.24 9.75 15.45V8.55Z"
        )
    )

    val Stop = DuotoneIconSpec(
        secondaryPaths = listOf(
            "M12 2C6.48 2 2 6.48 2 12C2 17.52 6.48 22 12 22C17.52 22 22 17.52 22 12C22 6.48 17.52 2 12 2Z"
        ),
        primaryPaths = listOf(
            "M8.5 9.5C8.5 8.95 8.95 8.5 9.5 8.5H14.5C15.05 8.5 15.5 8.95 15.5 9.5V14.5C15.5 15.05 15.05 15.5 14.5 15.5H9.5C8.95 15.5 8.5 15.05 8.5 14.5V9.5Z"
        )
    )

    val Copy = DuotoneIconSpec(
        secondaryPaths = listOf(
            "M6 11C6 8.17 6 6.76 6.88 5.88C7.76 5 9.17 5 12 5H15C17.83 5 19.24 5 20.12 5.88C21 6.76 21 8.17 21 11V16C21 18.83 21 20.24 20.12 21.12C19.24 22 17.83 22 15 22H12C9.17 22 7.76 22 6.88 21.12C6 20.24 6 18.83 6 16V11Z"
        ),
        primaryPaths = listOf(
            "M6 18C4.34 18 3 16.66 3 15V8C3 5.17 3 3.76 3.88 2.88C4.76 2 6.17 2 9 2H14C15.66 2 17 3.34 17 5H12C9.17 5 7.76 5 6.88 5.88C6 6.76 6 8.17 6 11V18Z"
        )
    )

    val Pin = DuotoneIconSpec(
        secondaryPaths = listOf(
            "M14.5 3.5L20.5 9.5L18.5 11.5L14.5 13.5L10.5 9.5L12.5 5.5L14.5 3.5Z"
        ),
        primaryPaths = listOf(
            "M10.5 9.5L14.5 13.5L12.5 15.5L8.5 11.5L10.5 9.5Z",
            "M9.79 14.21L4.2 19.8C3.81 20.19 3.81 20.82 4.2 21.21C4.59 21.6 5.22 21.6 5.61 21.21L11.2 15.62L9.79 14.21Z"
        )
    )

    val Archive = DuotoneIconSpec(
        secondaryPaths = listOf(
            "M3 9H21V17C21 19.21 19.21 21 17 21H7C4.79 21 3 19.21 3 17V9Z"
        ),
        primaryPaths = listOf(
            "M2 5C2 3.9 2.9 3 4 3H20C21.1 3 22 3.9 22 5V7C22 8.1 21.1 9 20 9H4C2.9 9 2 8.1 2 7V5Z",
            "M9 13.25C9 12.7 9.45 12.25 10 12.25H14C14.55 12.25 15 12.7 15 13.25C15 13.8 14.55 14.25 14 14.25H10C9.45 14.25 9 13.8 9 13.25Z"
        )
    )

    val Share = DuotoneIconSpec(
        secondaryPaths = listOf(
            "M8.5 11.5L15.5 7.5M8.5 12.5L15.5 16.5",
            "M15 7L8 11L9 13L16 9L15 7Z",
            "M8 13L15 17L16 15L9 11L8 13Z"
        ),
        primaryPaths = listOf(
            "M18 3C16.34 3 15 4.34 15 6C15 7.66 16.34 9 18 9C19.66 9 21 7.66 21 6C21 4.34 19.66 3 18 3Z",
            "M6 9C4.34 9 3 10.34 3 12C3 13.66 4.34 15 6 15C7.66 15 9 13.66 9 12C9 10.34 7.66 9 6 9Z",
            "M18 15C16.34 15 15 16.34 15 18C15 19.66 16.34 21 18 21C19.66 21 21 19.66 21 18C21 16.34 19.66 15 18 15Z"
        )
    )

    val QrCode = DuotoneIconSpec(
        secondaryPaths = listOf(
            "M3 3H10V10H3V3Z",
            "M14 3H21V10H14V3Z",
            "M3 14H10V21H3V14Z"
        ),
        primaryPaths = listOf(
            "M5 5V8H8V5H5ZM16 5V8H19V5H16ZM5 16V19H8V16H5Z",
            "M14 14H17V17H14V14ZM18 18H21V21H18V18ZM18 14H21V16H18V14ZM14 18H16V21H14V18Z"
        )
    )

    val ImageCard = DuotoneIconSpec(
        secondaryPaths = listOf(
            "M2 6C2 3.79 3.79 2 6 2H18C20.21 2 22 3.79 22 6V18C22 20.21 20.21 22 18 22H6C3.79 22 2 20.21 2 18V6Z"
        ),
        primaryPaths = listOf(
            "M8.5 7C7.12 7 6 8.12 6 9.5C6 10.88 7.12 12 8.5 12C9.88 12 11 10.88 11 9.5C11 8.12 9.88 7 8.5 7Z",
            "M4.5 18.5L9.5 13.5L12.5 16.5L16.5 12L20 18.5H4.5Z"
        )
    )

    val Trash = DuotoneIconSpec(
        secondaryPaths = listOf(
            "M5 7H19L18.1 19.3C17.99 20.82 16.72 22 15.2 22H8.8C7.28 22 6.01 20.82 5.9 19.3L5 7Z"
        ),
        primaryPaths = listOf(
            "M9 3C9 2.45 9.45 2 10 2H14C14.55 2 15 2.45 15 3V4H20C20.55 4 21 4.45 21 5C21 5.55 20.55 6 20 6H4C3.45 6 3 5.55 3 5C3 4.45 3.45 4 4 4H9V3Z",
            "M10 11C10.55 11 11 11.45 11 12V17C11 17.55 10.55 18 10 18C9.45 18 9 17.55 9 17V12C9 11.45 9.45 11 10 11Z",
            "M14 11C14.55 11 15 11.45 15 12V17C15 17.55 14.55 18 14 18C13.45 18 13 17.55 13 17V12C13 11.45 13.45 11 14 11Z"
        )
    )

    val More = DuotoneIconSpec(
        secondaryPaths = emptyList(),
        primaryPaths = listOf(
            "M6 10.2C5 10.2 4.2 11 4.2 12C4.2 13 5 13.8 6 13.8C7 13.8 7.8 13 7.8 12C7.8 11 7 10.2 6 10.2Z",
            "M12 10.2C11 10.2 10.2 11 10.2 12C10.2 13 11 13.8 12 13.8C13 13.8 13.8 13 13.8 12C13.8 11 13 10.2 12 10.2Z",
            "M18 10.2C17 10.2 16.2 11 16.2 12C16.2 13 17 13.8 18 13.8C19 13.8 19.8 13 19.8 12C19.8 11 19 10.2 18 10.2Z"
        )
    )

    val ArrowBack = DuotoneIconSpec(
        secondaryPaths = emptyList(),
        primaryPaths = listOf(
            "M14.71 5.29C15.1 5.68 15.1 6.32 14.71 6.71L9.41 12L14.71 17.29C15.1 17.68 15.1 18.32 14.71 18.71C14.32 19.1 13.68 19.1 13.29 18.71L7.29 12.71C6.9 12.32 6.9 11.68 7.29 11.29L13.29 5.29C13.68 4.9 14.32 4.9 14.71 5.29Z"
        )
    )

    val ChevronLeft = ArrowBack

    val ChevronRight = DuotoneIconSpec(
        secondaryPaths = emptyList(),
        primaryPaths = listOf(
            "M9.29 5.29C8.9 5.68 8.9 6.32 9.29 6.71L14.59 12L9.29 17.29C8.9 17.68 8.9 18.32 9.29 18.71C9.68 19.1 10.32 19.1 10.71 18.71L16.71 12.71C17.1 12.32 17.1 11.68 16.71 11.29L10.71 5.29C10.32 4.9 9.68 4.9 9.29 5.29Z"
        )
    )

    val Check = DuotoneIconSpec(
        secondaryPaths = emptyList(),
        primaryPaths = listOf(
            "M20.21 6.29C20.6 6.68 20.6 7.32 20.21 7.71L10.21 17.71C9.82 18.1 9.18 18.1 8.79 17.71L3.79 12.71C3.4 12.32 3.4 11.68 3.79 11.29C4.18 10.9 4.82 10.9 5.21 11.29L9.5 15.59L18.79 6.29C19.18 5.9 19.82 5.9 20.21 6.29Z"
        )
    )

    val CheckCircle = DuotoneIconSpec(
        secondaryPaths = listOf(
            "M12 2C6.48 2 2 6.48 2 12C2 17.52 6.48 22 12 22C17.52 22 22 17.52 22 12C22 6.48 17.52 2 12 2Z"
        ),
        primaryPaths = listOf(
            "M16.71 9.29C17.1 9.68 17.1 10.32 16.71 10.71L11.71 15.71C11.32 16.1 10.68 16.1 10.29 15.71L7.79 13.21C7.4 12.82 7.4 12.18 7.79 11.79C8.18 11.4 8.82 11.4 9.21 11.79L11 13.59L15.29 9.29C15.68 8.9 16.32 8.9 16.71 9.29Z"
        )
    )

    val Warning = DuotoneIconSpec(
        secondaryPaths = listOf(
            "M10.27 3.86C11.04 2.52 12.96 2.52 13.73 3.86L21.48 17.3C22.25 18.63 21.29 20.3 19.75 20.3H4.25C2.71 20.3 1.75 18.63 2.52 17.3L10.27 3.86Z"
        ),
        primaryPaths = listOf(
            "M12 8.5C12.55 8.5 13 8.95 13 9.5V13.5C13 14.05 12.55 14.5 12 14.5C11.45 14.5 11 14.05 11 13.5V9.5C11 8.95 11.45 8.5 12 8.5Z",
            "M12 16C11.31 16 10.75 16.56 10.75 17.25C10.75 17.94 11.31 18.5 12 18.5C12.69 18.5 13.25 17.94 13.25 17.25C13.25 16.56 12.69 16 12 16Z"
        )
    )

    val Close = DuotoneIconSpec(
        secondaryPaths = emptyList(),
        primaryPaths = listOf(
            "M6.29 6.29C6.68 5.9 7.32 5.9 7.71 6.29L12 10.59L16.29 6.29C16.68 5.9 17.32 5.9 17.71 6.29C18.1 6.68 18.1 7.32 17.71 7.71L13.41 12L17.71 16.29C18.1 16.68 18.1 17.32 17.71 17.71C17.32 18.1 16.68 18.1 16.29 17.71L12 13.41L7.71 17.71C7.32 18.1 6.68 18.1 6.29 17.71C5.9 17.32 5.9 16.68 6.29 16.29L10.59 12L6.29 7.71C5.9 7.32 5.9 6.68 6.29 6.29Z"
        )
    )

    val Shield = DuotoneIconSpec(
        secondaryPaths = listOf(
            "M12 2L4 5.5V11.1C4 16.14 7.41 20.85 12 22C16.59 20.85 20 16.14 20 11.1V5.5L12 2Z"
        ),
        primaryPaths = listOf(
            "M15.71 9.29C16.1 9.68 16.1 10.32 15.71 10.71L11.71 14.71C11.32 15.1 10.68 15.1 10.29 14.71L8.29 12.71C7.9 12.32 7.9 11.68 8.29 11.29C8.68 10.9 9.32 10.9 9.71 11.29L11 12.59L14.29 9.29C14.68 8.9 15.32 8.9 15.71 9.29Z"
        )
    )

    val Lock = DuotoneIconSpec(
        secondaryPaths = listOf(
            "M4 13C4 10.79 5.79 9 8 9H16C18.21 9 20 10.79 20 13V17C20 19.21 18.21 21 16 21H8C5.79 21 4 19.21 4 17V13Z"
        ),
        primaryPaths = listOf(
            "M8 9V7C8 4.79 9.79 3 12 3C14.21 3 16 4.79 16 7V9H14V7C14 5.9 13.1 5 12 5C10.9 5 10 5.9 10 7V9H8Z",
            "M12 13.5C11.17 13.5 10.5 14.17 10.5 15C10.5 15.83 11.17 16.5 12 16.5C12.83 16.5 13.5 15.83 13.5 15C13.5 14.17 12.83 13.5 12 13.5Z"
        )
    )

    val Calendar = DuotoneIconSpec(
        secondaryPaths = listOf(
            "M3 8.5C3 6.29 4.79 4.5 7 4.5H17C19.21 4.5 21 6.29 21 8.5V17.5C21 19.71 19.21 21.5 17 21.5H7C4.79 21.5 3 19.71 3 17.5V8.5Z"
        ),
        primaryPaths = listOf(
            "M8 2.5C8.55 2.5 9 2.95 9 3.5V5.5H7V3.5C7 2.95 7.45 2.5 8 2.5Z",
            "M16 2.5C16.55 2.5 17 2.95 17 3.5V5.5H15V3.5C15 2.95 15.45 2.5 16 2.5Z",
            "M3 8.5H21V10.5H3V8.5Z",
            "M7 13.5C7 12.95 7.45 12.5 8 12.5H10C10.55 12.5 11 12.95 11 13.5V15.5C11 16.05 10.55 16.5 10 16.5H8C7.45 16.5 7 16.05 7 15.5V13.5Z"
        )
    )

    val Chart = DuotoneIconSpec(
        secondaryPaths = listOf(
            "M2 5C2 3.9 2.9 3 4 3H20C21.1 3 22 3.9 22 5V19C22 20.1 21.1 21 20 21H4C2.9 21 2 20.1 2 19V5Z"
        ),
        primaryPaths = listOf(
            "M7 12C7.55 12 8 12.45 8 13V17C8 17.55 7.55 18 7 18C6.45 18 6 17.55 6 17V13C6 12.45 6.45 12 7 12Z",
            "M12 8C12.55 8 13 8.45 13 9V17C13 17.55 12.55 18 12 18C11.45 18 11 17.55 11 17V9C11 8.45 11.45 8 12 8Z",
            "M17 10.5C17.55 10.5 18 10.95 18 11.5V17C18 17.55 17.55 18 17 18C16.45 18 16 17.55 16 17V11.5C16 10.95 16.45 10.5 17 10.5Z"
        )
    )

    val Export = DuotoneIconSpec(
        secondaryPaths = listOf(
            "M3 15C3 17.83 3 19.24 3.88 20.12C4.76 21 6.17 21 9 21H15C17.83 21 19.24 21 20.12 20.12C21 19.24 21 17.83 21 15V13H3V15Z"
        ),
        primaryPaths = listOf(
            "M12 3C12.55 3 13 3.45 13 4V11.59L15.29 9.29C15.68 8.9 16.32 8.9 16.71 9.29C17.1 9.68 17.1 10.32 16.71 10.71L12.71 14.71C12.32 15.1 11.68 15.1 11.29 14.71L7.29 10.71C6.9 10.32 6.9 9.68 7.29 9.29C7.68 8.9 8.32 8.9 8.71 9.29L11 11.59V4C11 3.45 11.45 3 12 3Z"
        )
    )

    val Database = DuotoneIconSpec(
        secondaryPaths = listOf(
            "M4 7C4 9.21 7.58 11 12 11C16.42 11 20 9.21 20 7V17C20 19.21 16.42 21 12 21C7.58 21 4 19.21 4 17V7Z"
        ),
        primaryPaths = listOf(
            "M12 3C7.58 3 4 4.79 4 7C4 9.21 7.58 11 12 11C16.42 11 20 9.21 20 7C20 4.79 16.42 3 12 3Z",
            "M4 12C4 14.21 7.58 16 12 16C16.42 16 20 14.21 20 12V13.8C20 16.01 16.42 17.8 12 17.8C7.58 17.8 4 16.01 4 13.8V12Z"
        )
    )

    val Sort = DuotoneIconSpec(
        secondaryPaths = listOf(
            "M4 6C4 5.45 4.45 5 5 5H19C19.55 5 20 5.45 20 6C20 6.55 19.55 7 19 7H5C4.45 7 4 6.55 4 6Z"
        ),
        primaryPaths = listOf(
            "M6 12C6 11.45 6.45 11 7 11H17C17.55 11 18 11.45 18 12C18 12.55 17.55 13 17 13H7C6.45 13 6 12.55 6 12Z",
            "M9 18C9 17.45 9.45 17 10 17H14C14.55 17 15 17.45 15 18C15 18.55 14.55 19 14 19H10C9.45 19 9 18.55 9 18Z"
        )
    )

    val Info = DuotoneIconSpec(
        secondaryPaths = listOf(
            "M12 2C6.48 2 2 6.48 2 12C2 17.52 6.48 22 12 22C17.52 22 22 17.52 22 12C22 6.48 17.52 2 12 2Z"
        ),
        primaryPaths = listOf(
            "M12 10.5C12.55 10.5 13 10.95 13 11.5V16.5C13 17.05 12.55 17.5 12 17.5C11.45 17.5 11 17.05 11 16.5V11.5C11 10.95 11.45 10.5 12 10.5Z",
            "M12 6.75C11.31 6.75 10.75 7.31 10.75 8C10.75 8.69 11.31 9.25 12 9.25C12.69 9.25 13.25 8.69 13.25 8C13.25 7.31 12.69 6.75 12 6.75Z"
        )
    )

    val Refresh = DuotoneIconSpec(
        secondaryPaths = listOf(
            "M12 3C7.03 3 3 7.03 3 12C3 16.97 7.03 21 12 21C16.97 21 21 16.97 21 12H18.5C18.5 15.59 15.59 18.5 12 18.5C8.41 18.5 5.5 15.59 5.5 12C5.5 8.41 8.41 5.5 12 5.5V3Z"
        ),
        primaryPaths = listOf(
            "M12 1.5L17.5 5.5L12 9.5V1.5Z"
        )
    )

    val Touch = DuotoneIconSpec(
        secondaryPaths = listOf(
            "M12 2C7.86 2 4.5 5.36 4.5 9.5C4.5 11.58 5.35 13.46 6.72 14.82L8.14 13.4C7.13 12.4 6.5 11.02 6.5 9.5C6.5 6.46 8.96 4 12 4C15.04 4 17.5 6.46 17.5 9.5C17.5 11.02 16.87 12.4 15.86 13.4L17.28 14.82C18.65 13.46 19.5 11.58 19.5 9.5C19.5 5.36 16.14 2 12 2Z"
        ),
        primaryPaths = listOf(
            "M12 7.5C10.9 7.5 10 8.4 10 9.5V19C10 20.66 11.34 22 13 22C14.66 22 16 20.66 16 19V13.5C16 12.67 15.33 12 14.5 12C14.32 12 14.15 12.03 14 12.09V9.5C14 8.4 13.1 7.5 12 7.5Z"
        )
    )

    val Edit = DuotoneIconSpec(
        secondaryPaths = listOf(
            "M4 17.25V21H7.75L17.81 10.94L14.06 7.19L4 17.25Z"
        ),
        primaryPaths = listOf(
            "M20.71 7.04C21.1 6.65 21.1 6.02 20.71 5.63L18.37 3.29C17.98 2.9 17.35 2.9 16.96 3.29L15.13 5.12L18.88 8.87L20.71 7.04Z"
        )
    )

    val Moon = DuotoneIconSpec(
        secondaryPaths = listOf(
            "M12.5 2C7.25 2 3 6.25 3 11.5C3 16.75 7.25 21 12.5 21C16.92 21 20.63 17.99 21.7 13.9C20.9 14.28 20.02 14.5 19.08 14.5C15.45 14.5 12.5 11.55 12.5 7.92C12.5 5.67 13.63 3.69 15.35 2.5C14.44 2.18 13.49 2 12.5 2Z"
        ),
        primaryPaths = listOf(
            "M19 3L19.6 4.9L21.5 5.5L19.6 6.1L19 8L18.4 6.1L16.5 5.5L18.4 4.9L19 3Z"
        )
    )

    val Document = DuotoneIconSpec(
        secondaryPaths = listOf(
            "M5 4C5 2.9 5.9 2 7 2H14L19 7V20C19 21.1 18.1 22 17 22H7C5.9 22 5 21.1 5 20V4Z"
        ),
        primaryPaths = listOf(
            "M14 2V6C14 6.55 14.45 7 15 7H19L14 2Z",
            "M8 11.5C8 10.95 8.45 10.5 9 10.5H15C15.55 10.5 16 10.95 16 11.5C16 12.05 15.55 12.5 15 12.5H9C8.45 12.5 8 12.05 8 11.5Z",
            "M8 15.5C8 14.95 8.45 14.5 9 14.5H13C13.55 14.5 14 14.95 14 15.5C14 16.05 13.55 16.5 13 16.5H9C8.45 16.5 8 16.05 8 15.5Z"
        )
    )

    val Tag = DuotoneIconSpec(
        secondaryPaths = listOf(
            "M3 7.5C3 5.01 5.01 3 7.5 3H12.17C12.97 3 13.73 3.32 14.29 3.88L20.12 9.71C21.29 10.88 21.29 12.78 20.12 13.95L13.95 20.12C12.78 21.29 10.88 21.29 9.71 20.12L3.88 14.29C3.32 13.73 3 12.97 3 12.17V7.5Z"
        ),
        primaryPaths = listOf(
            "M8.5 7C7.67 7 7 7.67 7 8.5C7 9.33 7.67 10 8.5 10C9.33 10 10 9.33 10 8.5C10 7.67 9.33 7 8.5 7Z"
        )
    )

    val Layers = DuotoneIconSpec(
        secondaryPaths = listOf(
            "M12 14.5L3.5 9.8L12 5L20.5 9.8L12 14.5Z"
        ),
        primaryPaths = listOf(
            "M12 18.8L3.5 14.1L5.1 13.2L12 17L18.9 13.2L20.5 14.1L12 18.8Z",
            "M12 11.4L6.2 8.2L12 5L17.8 8.2L12 11.4Z"
        )
    )

    val FolderOpen = DuotoneIconSpec(
        secondaryPaths = listOf(
            "M2 7C2 5.34 3.34 4 5 4H9.17C9.7 4 10.21 4.21 10.59 4.59L12 6H19C20.66 6 22 7.34 22 9V17C22 18.66 20.66 20 19 20H5C3.34 20 2 18.66 2 17V7Z"
        ),
        primaryPaths = listOf(
            "M2.6 10.8C2.85 10.31 3.35 10 3.9 10H20.1C20.99 10 21.65 10.84 21.43 11.7L19.83 18.08C19.52 19.21 18.49 20 17.32 20H5.1C3.61 20 2.4 18.79 2.4 17.3V11.5C2.4 11.26 2.47 11.02 2.6 10.8Z"
        )
    )

    val Paste = DuotoneIconSpec(
        secondaryPaths = listOf(
            "M4 7C4 5.34 5.34 4 7 4H17C18.66 4 20 5.34 20 7V19C20 20.66 18.66 22 17 22H7C5.34 22 4 20.66 4 19V7Z"
        ),
        primaryPaths = listOf(
            "M9 2.5C9 2.22 9.22 2 9.5 2H14.5C14.78 2 15 2.22 15 2.5V5.5C15 5.78 14.78 6 14.5 6H9.5C9.22 6 9 5.78 9 5.5V2.5Z",
            "M8 12C8 11.45 8.45 11 9 11H15C15.55 11 16 11.45 16 12C16 12.55 15.55 13 15 13H9C8.45 13 8 12.55 8 12Z",
            "M8 16C8 15.45 8.45 15 9 15H13C13.55 15 14 15.45 14 16C14 16.55 13.55 17 13 17H9C8.45 17 8 16.55 8 16Z"
        )
    )
}
