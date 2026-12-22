package com.xitora.autoclicker.ui.components.tora

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.xitora.autoclicker.ui.theme.ToraTheme

/**
 * Internal wrapper strictly limiting material3 usage to ModalBottomSheet gesture/physics primitives.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToraBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    skipPartiallyExpanded: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = ToraTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = skipPartiallyExpanded)

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = colors.surfaceElevated,
        scrimColor = colors.scrimModal,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(colors.border.copy(alpha = if (colors.isDark) 0.35f else 0.25f))
            )
        },
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
        ) {
            if (!title.isNullOrBlank()) {
                BasicText(
                    text = title,
                    style = ToraTheme.typography.titleLarge.copy(color = colors.textPrimary),
                    modifier = Modifier.padding(bottom = 14.dp)
                )
            }
            content()
        }
    }
}

/**
 * Internal wrapper strictly limiting material3 usage to SnackbarHost queue/swipe-dismiss primitives.
 */
@Composable
fun ToraSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    val colors = ToraTheme.colors
    SnackbarHost(
        hostState = hostState,
        modifier = modifier
    ) { data ->
        val shape = RoundedCornerShape(12.dp)
        Box(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .fillMaxWidth()
                .clip(shape)
                .background(if (colors.isDark) colors.surfaceElevated else colors.textPrimary, shape)
                .border(1.dp, colors.border, shape)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            BasicText(
                text = data.visuals.message,
                style = ToraTheme.typography.bodyMedium.copy(
                    color = if (colors.isDark) colors.textPrimary else colors.surface
                )
            )
        }
    }
}
