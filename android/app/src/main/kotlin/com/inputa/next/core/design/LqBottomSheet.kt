package com.inputa.next.core.design

import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet

@Composable
internal fun LqBottomSheet(
    title: String,
    onDismiss: () -> Unit,
    bottomSpace: Dp = LqSpace.xxxl,
    content: @Composable ColumnScope.() -> Unit,
) {
    OverlayBottomSheet(
        show = true,
        title = title,
        backgroundColor = LqColors.surface,
        onDismissRequest = onDismiss,
        endAction = {
            LqIconButton(
                icon = LqIcons.X,
                contentDescription = localized("Close"),
                onClick = onDismiss,
                size = 48.dp,
                background = Color.Transparent,
            )
        },
    ) {
        // 键盘和导航栏取剩余边距，手势条不上报时也保留固定留白。滚动只发生在安全区域内。
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = bottomSpace),
            content = content,
        )
    }
}
