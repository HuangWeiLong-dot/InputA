package com.inputa.next.feature.saved

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inputa.next.core.data.LessonSummary
import com.inputa.next.core.design.LqColors
import com.inputa.next.core.design.LqEmptyState
import com.inputa.next.core.design.LqIcons
import com.inputa.next.core.design.LqSpace
import com.inputa.next.core.design.Text
import com.inputa.next.core.design.localized
import com.inputa.next.feature.common.LessonListRow
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar

/** 全部本机书签课程；点右侧书签可直接移除。 */
@Composable
fun SavedScreen(
    onBack: () -> Unit,
    onOpenLesson: (LessonSummary) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SavedViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { viewModel.load() }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = LqColors.bg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            SmallTopAppBar(
                title = localized("Saved Lessons"),
                color = LqColors.bg,
                titleColor = LqColors.textStrong,
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        backgroundColor = Color.Transparent,
                        cornerRadius = 20.dp,
                        minWidth = 40.dp,
                        minHeight = 40.dp,
                    ) {
                        Icon(
                            LqIcons.ArrowLeft,
                            contentDescription = localized("Back"),
                            tint = LqColors.text,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                },
                actions = {
                    Text(
                        text = "${state.lessons.size}",
                        color = LqColors.muted,
                        fontSize = 13.sp,
                    )
                },
            )
        },
    ) { padding ->
        if (state.lessons.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                LqEmptyState(
                    title = "No saved lessons",
                    message = "Open a lesson and tap Bookmark to keep it here.",
                    icon = LqIcons.Bookmark,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(
                    start = LqSpace.lg,
                    end = LqSpace.lg,
                    top = LqSpace.sm,
                    bottom = LqSpace.xxxl,
                ),
            ) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(0.dp),
                    ) {
                        val lessons = state.lessons
                        lessons.forEachIndexed { index, lesson ->
                            if (index > 0) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = LqSpace.md),
                                    color = LqColors.border,
                                )
                            }
                            LessonListRow(
                                lesson = lesson,
                                onClick = { onOpenLesson(lesson) },
                                modifier = Modifier.padding(horizontal = LqSpace.md),
                                trailing = {
                                    IconButton(
                                        onClick = { viewModel.remove(lesson) },
                                        backgroundColor = Color.Transparent,
                                        cornerRadius = 20.dp,
                                        minWidth = 40.dp,
                                        minHeight = 40.dp,
                                    ) {
                                        Icon(
                                            LqIcons.Bookmarked,
                                            contentDescription = localized("Remove bookmark"),
                                            tint = LqColors.blue,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
