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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inputa.next.core.data.LessonSummary
import com.inputa.next.core.design.DurationLabel
import com.inputa.next.core.design.LessonCounts
import com.inputa.next.core.design.LocalAppLanguage
import com.inputa.next.core.design.LqColors
import com.inputa.next.core.design.LqEmptyState
import com.inputa.next.core.design.LqErrorState
import com.inputa.next.core.design.LqIcons
import com.inputa.next.core.design.LqLevelBadge
import com.inputa.next.core.design.LqLoading
import com.inputa.next.core.design.LqRadius
import com.inputa.next.core.design.LqSpace
import com.inputa.next.core.design.PrimaryButton
import com.inputa.next.core.design.RawText
import com.inputa.next.core.design.RemoteImage
import com.inputa.next.core.design.Text
import com.inputa.next.core.design.localized
import com.inputa.next.core.design.translate
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar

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
    val totalSeconds = lessons.sumOf { it.durationSec ?: 0 }
    val loaded = !state.loading && !(state.error != null && detail == null)
    val context = LocalContext.current
    val appLanguage = LocalAppLanguage.current

    LaunchedEffect(state.notice) {
        val message = state.notice
        if (message != null) {
            Toast.makeText(context, appLanguage.translate(message), Toast.LENGTH_SHORT).show()
            viewModel.consumeNotice()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = LqColors.bg,
        // 封面要顶到状态栏，所以内容不额外吃 inset。
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            if (!loaded) {
                SmallTopAppBar(
                    title = localized("Course"),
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
                )
            }
        },
    ) { padding ->
        when {
            state.loading -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                LqLoading(label = "Loading course…")
            }

            state.error != null && detail == null -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                LqErrorState(message = state.error.orEmpty(), onRetry = viewModel::load)
            }

            else -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(bottom = 40.dp),
            ) {
                item {
                    CourseHero(
                        title = detail?.title ?: course?.title ?: "Course",
                        imageUrl = detail?.imageUrl ?: course?.imageUrl,
                        level = detail?.level ?: course?.level,
                            totalSeconds = totalSeconds,
                        onBack = onBack,
                    )
                }
                item {
                    detail?.description?.takeIf { it.isNotBlank() }?.let { description ->
                        RawText(
                            text = description,
                            color = LqColors.muted,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            modifier = Modifier.padding(horizontal = LqSpace.xl, vertical = LqSpace.sm),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = LqSpace.xl)
                            .padding(top = LqSpace.sm),
                        horizontalArrangement = Arrangement.spacedBy(LqSpace.sm),
                    ) {
                        CourseAction(
                            icon = if (state.bookmarked) LqIcons.Bookmarked else LqIcons.Bookmark,
                            label = if (state.bookmarked) "Saved" else "Bookmark",
                            active = state.bookmarked,
                            modifier = Modifier.weight(1f),
                            onClick = viewModel::toggleBookmark,
                        )
                        CourseAction(
                            icon = LqIcons.Headphones,
                            label = if (state.inPlaylist) "In Playlist" else "Playlist",
                            active = state.inPlaylist,
                            modifier = Modifier.weight(1f),
                            onClick = viewModel::addToPlaylist,
                        )
                    }
                    if (startLesson != null) {
                        PrimaryButton(
                            label = if (lessons.any { it.isCompleted }) "Continue Course" else "Start Course",
                            onClick = { onOpenLesson(startLesson) },
                            modifier = Modifier.padding(horizontal = LqSpace.xl, vertical = LqSpace.md),
                        )
                    }
                }
                item(key = "lesson-header") {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = LqSpace.xl, vertical = LqSpace.md),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(LqSpace.sm),
                    ) {
                        Icon(LqIcons.List, contentDescription = null, tint = LqColors.blue, modifier = Modifier.size(20.dp))
                        Text("Lessons", fontSize = 18.sp, color = LqColors.textStrong, fontWeight = FontWeight.SemiBold)
                        Text(lessons.size.toString(), fontSize = 14.sp, color = LqColors.muted)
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
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = LqSpace.lg, vertical = LqSpace.xxs),
                            insideMargin = PaddingValues(0.dp),
                        ) {
                            CourseLessonRow(index, lesson, onClick = { onOpenLesson(lesson) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CourseHero(
    title: String,
    imageUrl: String?,
    level: Int?,
    totalSeconds: Int,
    onBack: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth().height(176.dp)) {
            RemoteImage(
                url = imageUrl,
                title = title,
                level = level,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.35f),
                                Color.Transparent,
                                LqColors.bg.copy(alpha = 0.95f),
                            ),
                        ),
                    ),
            )
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(LqSpace.lg),
                backgroundColor = Color.Black.copy(alpha = 0.4f),
                cornerRadius = 20.dp,
                minWidth = 40.dp,
                minHeight = 40.dp,
            ) {
                Icon(
                    LqIcons.ArrowLeft,
                    contentDescription = localized("Back"),
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Column(
            modifier = Modifier
                .padding(horizontal = LqSpace.xl, vertical = LqSpace.md),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(LqSpace.sm),
            ) {
                Icon(LqIcons.Layers, contentDescription = null, tint = LqColors.blue, modifier = Modifier.size(18.dp))
                Text("Course", color = LqColors.blue, fontSize = 13.sp)
                DurationLabel(totalSeconds)
            }
            LqLevelBadge(level = level)
            Spacer(Modifier.height(LqSpace.sm))
            RawText(
                text = title,
                color = LqColors.textStrong,
                fontSize = 26.sp,
                lineHeight = 31.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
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
        startAction = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .widthIn(min = 26.dp)
                        .padding(3.dp)
                        .clip(RoundedCornerShape(LqRadius.pill))
                        .background(LqColors.surfaceHigh),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = (index + 1).toString(),
                        color = LqColors.muted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Spacer(Modifier.width(LqSpace.sm))
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(LqRadius.cover)),
                ) {
                    RemoteImage(
                        url = lesson.imageUrl,
                        title = lesson.title,
                        level = lesson.level,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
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
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            LqLevelBadge(lesson.level, compact = true)
            DurationLabel(lesson.durationSec)
            LessonCounts(lesson.localStats)
        }
    }
}

@Composable
private fun CourseAction(
    icon: ImageVector,
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconButton(
            onClick = onClick,
            backgroundColor = if (active) LqColors.blueSoft else LqColors.surface,
            cornerRadius = 23.dp,
            minWidth = 46.dp,
            minHeight = 46.dp,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) LqColors.blue else LqColors.text,
                modifier = Modifier.size(19.dp),
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            color = if (active) LqColors.blue else LqColors.muted,
            fontSize = 10.sp,
            maxLines = 1,
        )
    }
}
