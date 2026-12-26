package com.inputa.next.feature.course

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inputa.next.core.data.LessonSummary
import com.inputa.next.core.design.LessonCounts
import com.inputa.next.core.design.LocalAppLanguage
import com.inputa.next.core.design.LqColors
import com.inputa.next.core.design.LqEmptyState
import com.inputa.next.core.design.LqErrorState
import com.inputa.next.core.design.LqIcons
import com.inputa.next.core.design.LqLoading
import com.inputa.next.core.design.LqProgressBar
import com.inputa.next.core.design.LqRadius
import com.inputa.next.core.design.LqSpace
import com.inputa.next.core.design.LqType
import com.inputa.next.core.design.OverviewAction
import com.inputa.next.core.design.OverviewCover
import com.inputa.next.core.design.OverviewDescription
import com.inputa.next.core.design.OverviewWords
import com.inputa.next.core.design.PageHeader
import com.inputa.next.core.design.PageScaffold
import com.inputa.next.core.design.PrimaryButton
import com.inputa.next.core.design.RawText
import com.inputa.next.core.design.RemoteImage
import com.inputa.next.core.design.Text
import com.inputa.next.core.design.localized
import com.inputa.next.core.design.overviewDuration
import com.inputa.next.core.design.translate
import top.yukonga.miuix.kmp.basic.BasicComponent

/** 课程/合集详情：封面 + 简介 + 每集列表。 */
@Composable
fun CourseScreen(
    onBack: () -> Unit,
    onOpenLesson: (LessonSummary) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CourseViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val detail = state.detail
    val course = state.course
    val lessons = detail?.lessons.orEmpty()
    val startLesson = lessons.firstOrNull { !it.isCompleted } ?: lessons.firstOrNull()
    val completed = lessons.count { it.isCompleted }
    val totalSeconds = lessons.sumOf { it.durationSec ?: 0 }.takeIf { it > 0 }
    val context = LocalContext.current
    val appLanguage = LocalAppLanguage.current

    LaunchedEffect(state.notice) {
        val message = state.notice
        if (message != null) {
            Toast.makeText(context, appLanguage.translate(message), Toast.LENGTH_SHORT).show()
            viewModel.consumeNotice()
        }
    }

    PageScaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = LqColors.bg,
        // 封面要顶到状态栏，所以内容不额外吃 inset。
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            PageHeader(title = localized("Course"), onBack = onBack)
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 40.dp),
        ) {
            item(key = "cover") {
                OverviewCover(
                    title = detail?.title ?: course?.title ?: localized("Course"),
                    imageUrl = detail?.imageUrl ?: course?.imageUrl,
                    level = detail?.level ?: course?.level,
                    durationSec = totalSeconds,
                    headerHeight = padding.calculateTopPadding(),
                    lessonCount = detail?.lessons?.size ?: course?.lessonCount,
                )
            }
            if (state.loading) {
                item { LqLoading(label = "Loading course…") }
            } else if (state.error != null && detail == null) {
                item { LqErrorState(message = state.error.orEmpty(), onRetry = viewModel::load) }
            } else {
                item(key = "overview") {
                    Column(Modifier.padding(horizontal = LqSpace.xl)) {
                        OverviewWords(
                            local = detail?.localStats,
                            total = detail?.totalWords,
                            unique = detail?.uniqueWords,
                            newWords = detail?.newWords,
                        )
                        OverviewDescription(detail?.description, detail?.tags.orEmpty())
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = LqSpace.xl),
                            horizontalArrangement = Arrangement.spacedBy(LqSpace.sm),
                        ) {
                            OverviewAction(
                                icon = if (state.bookmarked) LqIcons.Bookmarked else LqIcons.Bookmark,
                                label = if (state.bookmarked) "Saved" else "Bookmark",
                                active = state.bookmarked,
                                modifier = Modifier.weight(1f),
                                onClick = viewModel::toggleBookmark,
                            )
                            OverviewAction(
                                icon = LqIcons.Headphones,
                                label = if (state.inPlaylist) "In Playlist" else "Playlist",
                                active = state.inPlaylist,
                                modifier = Modifier.weight(1f),
                                onClick = viewModel::addToPlaylist,
                            )
                        }
                    }
                    if (startLesson != null) {
                        PrimaryButton(
                            label = if (completed > 0) "Continue Course" else "Start Course",
                            onClick = { onOpenLesson(startLesson) },
                            modifier = Modifier.padding(horizontal = LqSpace.xl, vertical = LqSpace.md),
                        )
                    }
                }
                item(key = "lesson-header") {
                    Column(
                        Modifier.fillMaxWidth().background(LqColors.bgSoft)
                            .padding(horizontal = LqSpace.xl, vertical = LqSpace.lg),
                        verticalArrangement = Arrangement.spacedBy(LqSpace.sm),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Lessons", fontSize = LqType.section, color = LqColors.textStrong,
                                fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f),
                            )
                            if (lessons.isNotEmpty()) {
                                RawText(
                                    "${localized("Completed")}  $completed / ${lessons.size}",
                                    fontSize = LqType.body, color = LqColors.muted,
                                )
                            }
                        }
                        if (lessons.isNotEmpty()) {
                            LqProgressBar(completed.toFloat() / lessons.size)
                        }
                    }
                }
                if (lessons.isEmpty()) {
                    item {
                        LqEmptyState(
                            title = "No lessons returned",
                            message = "LingQ didn't return the lessons for this course yet.",
                            icon = LqIcons.BookOpen,
                            actionLabel = "Retry",
                            onAction = viewModel::load,
                        )
                    }
                } else {
                    itemsIndexed(lessons, key = { _, lesson -> lesson.id }) { index, lesson ->
                        CourseLessonRow(index, lesson, onClick = { onOpenLesson(lesson) })
                    }
                }
            }
        }
    }
}

@Composable
private fun CourseLessonRow(
    index: Int,
    lesson: LessonSummary,
    onClick: () -> Unit,
) {
    BasicComponent(
        onClick = onClick,
        insideMargin = PaddingValues(horizontal = LqSpace.md, vertical = LqSpace.sm),
        modifier = Modifier.background(LqColors.bgSoft),
        startAction = {
            Box(Modifier.size(68.dp).clip(RoundedCornerShape(LqRadius.cover))) {
                RemoteImage(
                    url = lesson.imageUrl,
                    title = lesson.title,
                    level = lesson.level,
                    modifier = Modifier.fillMaxSize(),
                )
                RawText(
                    (index + 1).toString(), color = Color.White, fontSize = LqType.caption,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.BottomStart)
                        .background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(topEnd = LqRadius.cover))
                        .padding(horizontal = LqSpace.sm, vertical = LqSpace.xs),
                )
            }
        },
        endActions = {
            if (lesson.isCompleted) {
                Icon(
                    LqIcons.Check,
                    contentDescription = localized("Completed"),
                    tint = LqColors.green,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(LqSpace.xs))
            }
            Icon(
                LqIcons.ChevronRight,
                contentDescription = null,
                tint = LqColors.faint,
                modifier = Modifier.size(18.dp),
            )
        },
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            RawText(
                text = lesson.title,
                color = LqColors.text,
                fontSize = LqType.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            lesson.durationSec?.takeIf { it > 0 }?.let {
                RawText(overviewDuration(it), color = LqColors.muted, fontSize = LqType.caption)
            }
            LessonCounts(lesson.localStats)
        }
    }
}
