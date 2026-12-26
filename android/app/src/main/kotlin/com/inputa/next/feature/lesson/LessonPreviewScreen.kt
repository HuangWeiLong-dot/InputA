package com.inputa.next.feature.lesson

import androidx.compose.runtime.remember
import com.inputa.next.core.design.PageHeader
import com.inputa.next.core.design.PageScaffold
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import com.inputa.next.core.design.Text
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inputa.next.core.data.LessonSummary
import com.inputa.next.core.data.WordCountSource
import com.inputa.next.core.design.LqAnimatedCount
import com.inputa.next.core.design.LqColors
import com.inputa.next.core.design.LqDot
import com.inputa.next.core.design.LqErrorState
import com.inputa.next.core.design.LqIcons
import com.inputa.next.core.design.LqLevelBadge
import com.inputa.next.core.design.LqRadius
import com.inputa.next.core.design.LqShimmerBox
import com.inputa.next.core.design.LqSpace
import com.inputa.next.core.design.PrimaryButton
import com.inputa.next.core.design.RawText
import com.inputa.next.core.design.RemoteImage
import com.inputa.next.core.design.localized
import com.inputa.next.core.design.translate
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.basic.ArrowRight

/** 课程预览：封面、标题、词数统计、Start Lesson。 */
@Composable
fun LessonPreviewScreen(
    onBack: () -> Unit,
    onStart: () -> Unit,
    onOpenReview: () -> Unit,
    onOpenChat: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LessonViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val revision by viewModel.completionRevision.collectAsStateWithLifecycle()
    val lesson = remember(state.detail, state.selected, revision) {
        (state.detail?.lesson ?: state.selected)?.let { it.copy(isCompleted = viewModel.completed(it)) }
    }
    val detail = state.detail
    // 词数来源：本机分词（绿点）还是 LingQ 服务端（黄点）。
    // 服务端数字只在本机还读不到正文时出现，必须标注出来，不能装作是算出来的。
    val countsFromServer = detail?.wordCountSource == WordCountSource.Server
    val showsCounts = detail?.let {
        it.totalWords != null || it.uniqueWords != null || it.newWords != null
    } == true
    val context = LocalContext.current
    val appLanguage = com.inputa.next.core.design.LocalAppLanguage.current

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
        topBar = { PageHeader(title = localized("Lesson preview"), onBack = onBack) },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().background(LqColors.bg)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(top = padding.calculateTopPadding(), bottom = 120.dp),
            ) {
                Box(modifier = Modifier.fillMaxWidth().height(300.dp)) {
                    RemoteImage(
                        url = lesson?.imageUrl,
                        title = lesson?.title.orEmpty(),
                        level = lesson?.level,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = 0.45f),
                                        Color.Transparent,
                                        Color.Transparent,
                                        LqColors.bg,
                                    ),
                                ),
                            ),
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(horizontal = LqSpace.xl)
                            .padding(bottom = LqSpace.md),
                    ) {
                        // 课程还没到时给角标一个同尺寸的占位，避免先出现问号再跳成等级。
                        if (lesson == null) {
                            LqShimmerBox(modifier = Modifier.width(38.dp).height(18.dp), cornerRadius = LqRadius.pill)
                        } else {
                            LqLevelBadge(level = lesson.level)
                        }
                        Spacer(Modifier.height(LqSpace.sm))
                        RawText(
                            text = lesson?.title.orEmpty(),
                            color = LqColors.textStrong,
                            fontSize = 26.sp,
                            lineHeight = 31.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!lesson?.collectionTitle.isNullOrBlank()) {
                            Spacer(Modifier.height(LqSpace.xs))
                            RawText(
                                text = lesson?.collectionTitle.orEmpty(),
                                color = LqColors.muted,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Column(modifier = Modifier.padding(horizontal = LqSpace.xl)) {
                    Spacer(Modifier.height(LqSpace.md))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (lesson?.durationSec != null) {
                            MetaItem(LqIcons.Clock, "${(lesson.durationSec / 60).coerceAtLeast(1)} min")
                        }
                        if (lesson?.newWordsCount != null) {
                            if (lesson.durationSec != null) MetaSeparator()
                            MetaItem(LqIcons.Sparkles, "${lesson.newWordsCount} new words", LqColors.blue)
                        } else if (state.loading) {
                            // 生词数还在算：图标先出现，数字位置放 shimmer，和角标保持同一套节奏。
                            if (lesson?.durationSec != null) MetaSeparator()
                            Icon(
                                LqIcons.Sparkles,
                                contentDescription = null,
                                tint = LqColors.blue,
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(Modifier.width(LqSpace.xs))
                            LqShimmerBox(
                                modifier = Modifier.width(72.dp).height(12.dp),
                                cornerRadius = LqRadius.pill,
                            )
                        }
                        if (lesson?.isCompleted == true) {
                            MetaSeparator()
                            MetaItem(LqIcons.Check, "Completed", LqColors.green)
                        }
                    }

                    Spacer(Modifier.height(LqSpace.lg))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(LqRadius.card))
                            .background(LqColors.surface)
                            .border(1.dp, LqColors.border, RoundedCornerShape(LqRadius.card))
                            .padding(vertical = LqSpace.lg),
                    ) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            WordStat(
                                label = "Total Words",
                                value = detail?.totalWords,
                                dot = LqColors.textStrong,
                                loading = state.loading,
                                modifier = Modifier.weight(1f),
                            )
                            StatDivider()
                            WordStat(
                                label = "Unique Words",
                                value = detail?.uniqueWords,
                                dot = LqColors.yellow,
                                loading = state.loading,
                                modifier = Modifier.weight(1f),
                            )
                            StatDivider()
                            WordStat(
                                label = "New Words",
                                value = detail?.newWords ?: lesson?.newWordsCount,
                                dot = LqColors.blue,
                                loading = state.loading,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (showsCounts) {
                            Spacer(Modifier.height(LqSpace.md))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                LqDot(if (countsFromServer) LqColors.yellow else LqColors.green, 5.dp)
                                Spacer(Modifier.width(LqSpace.sm))
                                Text(
                                    text = if (countsFromServer) {
                                        "LingQ server numbers; this lesson's text is not on this device yet"
                                    } else {
                                        "Counted on this device from the lesson text"
                                    },
                                    color = LqColors.faint,
                                    fontSize = 10.sp,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(LqSpace.lg))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(LqSpace.sm),
                    ) {
                        LessonAction(
                            icon = LqIcons.Bookmark,
                            label = if (state.bookmarked) "Saved" else "Bookmark",
                            active = state.bookmarked,
                            modifier = Modifier.weight(1f),
                            onClick = viewModel::toggleBookmark,
                        )
                        LessonAction(
                            icon = LqIcons.Plus,
                            label = if (state.inPlaylist) "In Playlist" else "Playlist",
                            active = state.inPlaylist,
                            modifier = Modifier.weight(1f),
                            onClick = viewModel::addToPlaylist,
                        )
                        LessonAction(
                            icon = LqIcons.Check,
                            label = if (lesson?.isCompleted == true) "Mark incomplete" else "Complete",
                            active = lesson?.isCompleted == true,
                            modifier = Modifier.weight(1f),
                            onClick = viewModel::markComplete,
                        )
                        LessonAction(
                            icon = LqIcons.Cards,
                            label = "Review",
                            active = false,
                            modifier = Modifier.weight(1f),
                            onClick = onOpenReview,
                        )
                    }

                    detail?.description?.takeIf { it.isNotBlank() }?.let { description ->
                        Spacer(Modifier.height(LqSpace.xl))
                        Text(
                            text = "Lesson Description",
                            color = LqColors.textStrong,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(LqSpace.xs))
                        RawText(
                            text = description,
                            color = LqColors.muted,
                            fontSize = 14.sp,
                            lineHeight = 21.sp,
                        )
                    }

                    Spacer(Modifier.height(LqSpace.xl))
                    Text(
                        text = "Study Tools",
                        color = LqColors.textStrong,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(LqSpace.sm))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = LqRadius.card,
                        insideMargin = PaddingValues(0.dp),
                    ) {
                        StudyToolRow(
                            icon = LqIcons.Cards,
                            title = "Review Inputas",
                            subtitle = "Flip through the words you are learning",
                            onClick = onOpenReview,
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = LqSpace.lg),
                            color = LqColors.border,
                        )
                        StudyToolRow(
                            icon = LqIcons.Bot,
                            title = "AI Tutor",
                            subtitle = "Ask about this lesson or its words",
                            onClick = onOpenChat,
                        )
                    }

                    Spacer(Modifier.height(LqSpace.xl))
                    Text(
                        text = "Lesson Info",
                        color = LqColors.textStrong,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(LqSpace.sm))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = LqRadius.card,
                        insideMargin = PaddingValues(0.dp),
                    ) {
                        InfoRow("Level", LessonSummary.levelLabel(lesson?.level))
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = LqSpace.lg),
                            color = LqColors.border,
                        )
                        InfoRow(
                            "Duration",
                            lesson?.durationSec?.let { "${(it / 60).coerceAtLeast(1)} min" } ?: "—",
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = LqSpace.lg),
                            color = LqColors.border,
                        )
                        InfoRow("Collection", lesson?.collectionTitle?.takeIf { it.isNotBlank() } ?: "—", rawValue = true)
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = LqSpace.lg),
                            color = LqColors.border,
                        )
                        InfoRow(
                            "Status",
                            when {
                                lesson?.isCompleted == true -> "Completed"
                                state.bookmarked -> "Saved for later"
                                else -> "Not started"
                            },
                        )
                    }

                    if (state.error != null) {
                        Spacer(Modifier.height(LqSpace.lg))
                        LqErrorState(message = state.error.orEmpty(), onRetry = viewModel::load)
                    }
                    Spacer(Modifier.height(LqSpace.xl))
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, LqColors.bg.copy(alpha = 0.92f), LqColors.bg),
                        ),
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = LqSpace.xl, vertical = LqSpace.lg),
            ) {
                PrimaryButton(
                    label = if (lesson?.isCompleted == true) "Read Again" else "Start Lesson",
                    onClick = onStart,
                )
            }
        }
    }
}

@Composable
private fun StudyToolRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    BasicComponent(
        onClick = onClick,
        insideMargin = PaddingValues(horizontal = LqSpace.lg, vertical = LqSpace.md),
        startAction = {
            Box(
                modifier = Modifier
                    .padding(end = LqSpace.md)
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(LqColors.blueSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = LqColors.blue, modifier = Modifier.size(18.dp))
            }
        },
        endActions = {
            Icon(
                MiuixIcons.Basic.ArrowRight,
                contentDescription = null,
                tint = LqColors.faint,
                modifier = Modifier.size(10.dp, 16.dp),
            )
        },
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(title, color = LqColors.text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = LqColors.muted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String, rawValue: Boolean = false) {
    BasicComponent(
        insideMargin = PaddingValues(horizontal = LqSpace.lg, vertical = LqSpace.md),
        endActions = {
            if (rawValue) {
                RawText(
                    text = value,
                    color = LqColors.text,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.End,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Text(
                    text = value,
                    color = LqColors.text,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.End,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
    ) {
        Text(
            text = label,
            color = LqColors.muted,
            fontSize = 13.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun MetaItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = LqColors.muted,
) {
    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
    Spacer(Modifier.width(4.dp))
    Text(label, color = tint, fontSize = 12.sp)
}

@Composable
private fun MetaSeparator() {
    Box(
        modifier = Modifier
            .padding(horizontal = LqSpace.md)
            .size(3.dp)
            .clip(CircleShape)
            .background(LqColors.faint),
    )
}

@Composable
private fun WordStat(
    label: String,
    value: Int?,
    dot: Color,
    loading: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LqDot(dot, 5.dp)
            Spacer(Modifier.width(4.dp))
            LqAnimatedCount(
                value = value,
                loading = loading,
                color = LqColors.textStrong,
                fontSize = 18.sp,
                pulseSize = DpSize(36.dp, 18.dp),
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(label, color = LqColors.muted, fontSize = 11.sp)
    }
}

@Composable
private fun StatDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(30.dp)
            .background(LqColors.border),
    )
}

@Composable
private fun LessonAction(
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
