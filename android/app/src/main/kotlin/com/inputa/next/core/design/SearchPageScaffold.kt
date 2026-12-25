package com.inputa.next.core.design

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
internal fun SearchPageScaffold(
    modifier: Modifier,
    scrollOffset: Dp,
    query: String,
    placeholder: String,
    onQuery: (String) -> Unit,
    onSubmit: () -> Unit,
    topBar: @Composable () -> Unit,
    filters: @Composable ColumnScope.() -> Unit,
    content: @Composable (Dp) -> Unit,
) {
    var hidden by rememberSaveable { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val searching by rememberUpdatedState(focused || imeVisible)
    val focusManager = LocalFocusManager.current
    val connection = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                // 只响应正文的纵向手势，键盘期间保留原来的面板状态。
                if (source == NestedScrollSource.UserInput && !searching) {
                    when {
                        consumed.y < 0f -> hidden = true
                        consumed.y > 0f || available.y > 0f -> hidden = false
                    }
                }
                return Offset.Zero
            }
        }
    }
    val atTop = scrollOffset == 0.dp
    LaunchedEffect(atTop, searching) {
        if (atTop && !searching) hidden = false
    }
    LaunchedEffect(imeVisible) {
        if (!imeVisible && focused) focusManager.clearFocus()
    }

    PageScaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = LqColors.bg,
        scrollOffset = scrollOffset,
        topBar = topBar,
        controls = {
            val expanded = !hidden || atTop
            AnimatedVisibility(
                visible = expanded || searching,
                enter = expandVertically(expandFrom = Alignment.Top),
                exit = shrinkVertically(shrinkTowards = Alignment.Top),
            ) {
                LqQuietSearchField(
                    value = query,
                    onValueChange = onQuery,
                    placeholder = placeholder,
                    onSubmit = onSubmit,
                    modifier = Modifier.padding(horizontal = LqSpace.xl)
                        .onFocusChanged { focused = it.isFocused },
                )
            }
            AnimatedVisibility(
                visible = expanded && !searching,
                enter = expandVertically(expandFrom = Alignment.Top),
                exit = shrinkVertically(shrinkTowards = Alignment.Top),
            ) {
                Column(
                    Modifier.padding(horizontal = LqSpace.xl)
                        .padding(top = LqSpace.sm)
                        .pageGlass(RoundedCornerShape(LqRadius.control))
                        .padding(vertical = LqSpace.xs),
                    content = filters,
                )
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().imePadding().nestedScroll(connection)) {
            content(padding.calculateTopPadding() + LqSpace.md)
        }
    }
}
