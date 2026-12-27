package com.inputa.next.feature.home

import com.inputa.next.core.design.headerOffset
import com.inputa.next.core.design.PageHeader
import com.inputa.next.core.design.PageScaffold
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.BoxWithConstraints
import com.inputa.next.core.data.lessonLevelLabel
import com.inputa.next.core.design.LqBottomSheet
import com.inputa.next.feature.common.LessonListRow
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inputa.next.core.data.LearningLanguage
import com.inputa.next.feature.common.LessonCard
import com.inputa.next.feature.common.LessonCardData
import com.inputa.next.core.design.LqLoading
import com.inputa.next.core.data.nativeNameForLanguage
import com.inputa.next.core.data.scriptForLanguage
import com.inputa.next.core.design.LqFlagBadge
import com.inputa.next.core.data.LessonSummary
import com.inputa.next.core.design.LocalAppLanguage
import com.inputa.next.core.design.LqAnimatedCount
import com.inputa.next.core.design.LqColors
import com.inputa.next.core.design.LqErrorState
import com.inputa.next.core.design.LqIcons
import com.inputa.next.core.design.LessonKind
import com.inputa.next.core.design.LqRadius
import com.inputa.next.core.design.LqQuietSectionHeader
import com.inputa.next.core.design.LqSourceTag
import com.inputa.next.core.design.LqSpace
import com.inputa.next.core.design.LqType
import com.inputa.next.core.design.RawText
import com.inputa.next.core.design.RemoteImage
import com.inputa.next.core.design.Text
import com.inputa.next.core.design.formatCompactNumber
import com.inputa.next.core.design.LqProgressBar
import com.inputa.next.core.design.localized
import com.inputa.next.core.design.translate
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.VerticalDivider
import top.yukonga.miuix.kmp.utils.PressFeedbackType

@Composable
fun HomeScreen(
    onOpenLesson: (LessonSummary) -> Unit,
    onOpenStats: () -> Unit,
    onExplore: () -> Unit,
    onImport: () -> Unit,
    onLibrary: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val playback by viewModel.playerState.collectAsStateWithLifecycle()
    val revision by viewModel.completionRevision.collectAsStateWithLifecycle()
    val continueLessons = remember(state.continueLessons, state.languageCode, revision) {
        state.continueLessons.map { it.copy(isCompleted = viewModel.completed(it)) }
    }
    val uiLanguage = LocalAppLanguage.current
    var openShelf by remember(state.languageCode) { mutableStateOf<String?>(null) }
    val dailyGoal by viewModel.dailyGoal.collectAsStateWithLifecycle()
    val guidedLevel = state.guidedLevel
    val guided = state.guidedCourses.filter { it.level == guidedLevel }

    LaunchedEffect(Unit) { viewModel.onEnterHome() }

    val listState = rememberLazyListState()
    PageScaffold(
        scrollOffset = listState.headerOffset(),
        modifier = modifier.fillMaxSize(),
        containerColor = LqColors.bg,
        topBar = { PageHeader(title = localized("Home"), showLanguage = true) },
    ) { padding ->
        PullToRefresh(
            isRefreshing = state.refreshing,
            onRefresh = { viewModel.load(refresh = true) },
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = padding.calculateTopPadding() + LqSpace.md),
            color = LqColors.blue,
            refreshTexts = remember(uiLanguage) {
                listOf(
                    "Pull down to refresh",
                    "Release to refresh",
                    "Refreshing…",
                    "Refreshed successfully",
                ).map { uiLanguage.translate(it) }
            },
            refreshTextStyle = TextStyle(
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = LqColors.blue,
            ),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = LqSpace.xl,
                    end = LqSpace.xl,
                    top = padding.calculateTopPadding() + LqSpace.md,
                    bottom = 120.dp,
                ),
            ) {
                item(key = "header") {
                    KnownWordsCard(
                        knownCount = state.knownCount,
                        inputaCount = state.inputaCount,
                        ignoredCount = state.ignoredCount,
                        learnedToday = state.learnedToday,
                        dailyGoal = dailyGoal,
                        advancedCount = state.advancedCount,
                        loading = state.loading,
                        onOpenStats = onOpenStats,
                    )
                }

                if (viewModel.isGuest) {
                    item(key = "local-library") {
                        Spacer(Modifier.height(LqSpace.xl))
                        com.inputa.next.core.design.PrimaryButton(label = "Import Lesson", onClick = onImport)
                        Spacer(Modifier.height(LqSpace.md))
                        com.inputa.next.core.design.SecondaryButton(
                            label = "Custom lessons", onClick = onLibrary, modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    return@LazyColumn
                }

                state.lastLesson?.let { lesson ->
                    item(key = "last-lesson-${lesson.id}") {
                        Spacer(Modifier.height(LqSpace.md))
                        val current = playback.entry?.lessonId == lesson.id
                        LastLessonCard(
                            lesson = lesson,
                            playing = current && playback.playing,
                            preparing = current && playback.preparing,
                            onPlay = { viewModel.playPause(lesson) },
                            onClick = { onOpenLesson(lesson) },
                        )
                        val audioError = state.audioError ?: playback.error?.takeIf { current }
                        if (audioError != null) {
                            Text(audioError, color = LqColors.muted, fontSize = LqType.caption)
                        }
                    }
                }

                courseShelf("Continue Studying", continueLessons, onOpenLesson, onExplore)
                if (state.storiesError != null) {
                    item(key = "mini-stories-error") {
                        LqQuietSectionHeader(title = "Mini Stories")
                        LqErrorState(message = state.storiesError.orEmpty(), onRetry = { viewModel.load() })
                    }
                }
                if (state.miniStories.isNotEmpty()) {
                    item(key = "mini-stories") {
                        LqQuietSectionHeader(
                            title = "Mini Stories",
                            actionLabel = "See all",
                            onAction = { openShelf = "Mini Stories" },
                        )
                        FeaturedRow(state.miniStories, onOpenLesson)
                    }
                }
                if (!state.loading && state.error == null) {
                    item(key = "guided-courses") {
                        LqQuietSectionHeader(title = "Guided Courses")
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val rail = rememberLazyListState(
                                initialFirstVisibleItemIndex = guidedLevel - 1,
                            )
                            LazyRow(Modifier.weight(1f), state = rail) {
                                items((1..6).toList(), key = { it }) { level ->
                                    val selected = level == guidedLevel
                                    val tint = if (selected) LqColors.textStrong else LqColors.muted
                                    TextButton(
                                        text = localized(lessonLevelLabel(level)),
                                        onClick = { viewModel.selectGuidedLevel(level) },
                                        insideMargin = PaddingValues(horizontal = LqSpace.sm),
                                        textStyle = TextStyle(
                                            fontSize = LqType.body,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        ),
                                        colors = ButtonDefaults.textButtonColors(
                                            color = Color.Transparent,
                                            textColor = tint,
                                            disabledColor = Color.Transparent,
                                            disabledTextColor = tint,
                                        ),
                                    )
                                }
                            }
                            TextButton(
                                text = localized("See all"),
                                enabled = guided.isNotEmpty(),
                                onClick = { openShelf = "Guided Courses" },
                                colors = ButtonDefaults.textButtonColors(
                                    color = Color.Transparent,
                                    textColor = LqColors.blue,
                                    disabledColor = Color.Transparent,
                                    disabledTextColor = LqColors.blue,
                                ),
                            )
                        }
                        when {
                            state.guidedLoading -> LqLoading()
                            state.guidedError != null -> LqErrorState(
                                message = state.guidedError.orEmpty(),
                                onRetry = { viewModel.selectGuidedLevel(guidedLevel) },
                            )
                            guided.isEmpty() -> Text(
                                text = "No matching courses",
                                color = LqColors.muted,
                                fontSize = LqType.body,
                                modifier = Modifier.padding(vertical = LqSpace.md),
                            )
                            else -> androidx.compose.runtime.key(guidedLevel) { FeaturedRow(guided, onOpenLesson) }
                        }
                    }
                }

                if (state.loading) {
                    item(key = "loading") { LqLoading() }
                } else if (state.error != null) {
                    item(key = "error") {
                        LqErrorState(message = state.error.orEmpty(), onRetry = { viewModel.load() })
                    }
                }

                item(key = "bottom-space") {
                    Spacer(Modifier.height(LqSpace.xl))
                }
            }
        }
        openShelf?.let { title ->
            val lessons = if (title == "Mini Stories") state.miniStories else guided
            LqBottomSheet(title = localized(title), onDismiss = { openShelf = null }) {
                lessons.forEach { lesson ->
                    LessonListRow(lesson, modifier = Modifier.padding(horizontal = LqSpace.xl), onClick = {
                        openShelf = null
                        onOpenLesson(lesson)
                    })
                }
            }
        }
    }
}

@Composable
private fun FeaturedRow(lessons: List<LessonSummary>, onOpenLesson: (LessonSummary) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cardWidth = maxWidth * 0.72f
        LazyRow(horizontalArrangement = Arrangement.spacedBy(LqSpace.lg)) {
            items(lessons, key = { it.displayKey }) { lesson ->
                LessonCard(
                    lesson = lesson,
                    modifier = Modifier.width(cardWidth),
                    coverHeight = cardWidth * 0.62f,
                    onClick = { onOpenLesson(lesson) },
                )
            }
        }
    }
}

private fun LazyListScope.courseShelf(
    title: String,
    lessons: List<LessonSummary>,
    onOpenLesson: (LessonSummary) -> Unit,
    onExplore: (() -> Unit)? = null,
) {
    if (lessons.isEmpty()) return
    item(key = title) {
        LqQuietSectionHeader(
            title = title,
            actionLabel = if (onExplore != null) "View All" else null,
            onAction = onExplore,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(LqSpace.md)) {
            items(lessons, key = { it.displayKey }) { lesson ->
                LessonCard(lesson, Modifier.width(180.dp)) { onOpenLesson(lesson) }
            }
        }
    }
}

@Composable
private fun LastLessonCard(
    lesson: LessonSummary,
    playing: Boolean,
    preparing: Boolean,
    onPlay: () -> Unit,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = LqRadius.card,
        insideMargin = PaddingValues(LqSpace.md),
        colors = CardDefaults.defaultColors(color = LqColors.bgSoft, contentColor = LqColors.text),
        pressFeedbackType = PressFeedbackType.Sink,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LqSpace.md),
        ) {
            RemoteImage(
                url = lesson.imageUrl,
                title = lesson.title,
                level = lesson.level,
                modifier = Modifier.size(84.dp).clip(RoundedCornerShape(LqRadius.cover)).background(LqColors.surface),
            )
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                Text(
                    text = "CONTINUE WHERE YOU LEFT OFF",
                    color = LqColors.blue,
                    fontSize = LqType.micro,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.End,
                )
                Spacer(Modifier.height(LqSpace.xs))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        RawText(
                            text = lesson.title,
                            color = LqColors.textStrong,
                            fontSize = LqType.title,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!lesson.collectionTitle.isNullOrBlank()) {
                            Spacer(Modifier.height(LqSpace.xs))
                            RawText(
                                text = lesson.collectionTitle,
                                color = LqColors.muted,
                                fontSize = LqType.caption,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(Modifier.width(LqSpace.sm))
                    IconButton(
                        onClick = onPlay,
                        enabled = !preparing,
                        backgroundColor = LqColors.blueStrong,
                        cornerRadius = LqRadius.control,
                        minWidth = 48.dp,
                        minHeight = 48.dp,
                    ) {
                        Icon(
                            imageVector = if (playing) LqIcons.Pause else LqIcons.Play,
                            contentDescription = localized(if (playing) "Pause" else "Play"),
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Spacer(Modifier.height(LqSpace.sm))
                Row(verticalAlignment = Alignment.Bottom) {
                    Box(Modifier.weight(1f)) { LessonCardData(lesson) }
                    Spacer(Modifier.width(LqSpace.xs))
                    LessonKind(lesson, showCount = false)
                }
            }
        }
    }
}

@Composable
private fun KnownWordsCard(
    knownCount: Int,
    inputaCount: Int,
    ignoredCount: Int,
    learnedToday: Int,
    dailyGoal: Int,
    advancedCount: Int,
    loading: Boolean,
    onOpenStats: () -> Unit,
) {
    val totalCount = knownCount + inputaCount + ignoredCount
    val knownProgress = if (totalCount <= 0) 0f else knownCount.toFloat() / totalCount
    Card(
        onClick = onOpenStats,
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = LqRadius.card,
        insideMargin = PaddingValues(LqSpace.xl),
        colors = CardDefaults.defaultColors(
            color = LqColors.bgSoft,
            contentColor = LqColors.textStrong,
        ),
        pressFeedbackType = PressFeedbackType.Sink,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LqSpace.sm),
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(LqSpace.sm),
            ) {
                Text(
                    text = "Known Words",
                    color = LqColors.textStrong,
                    fontSize = LqType.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f, fill = false),
                )
                LqSourceTag(label = "Local", tint = LqColors.blue, background = LqColors.blueSoft)
            }
            Text("All Stats", color = LqColors.blue, fontSize = LqType.caption)
            Icon(LqIcons.ChevronRight, contentDescription = null, tint = LqColors.blue, modifier = Modifier.size(14.dp))
        }
        Spacer(Modifier.height(LqSpace.md))
        LqAnimatedCount(
            value = knownCount,
            loading = loading,
            color = LqColors.textStrong,
            fontSize = LqType.hero,
            letterSpacing = (-0.6).sp,
            pulseSize = DpSize(96.dp, 28.dp),
        )
        Spacer(Modifier.height(LqSpace.lg))
        LqProgressBar(progress = knownProgress.coerceIn(0f, 1f), height = 4.dp)
        Spacer(Modifier.height(LqSpace.sm))
        Text(
            text = "${formatCompactNumber(totalCount)} words tracked",
            color = LqColors.muted,
            fontSize = 11.sp,
        )
        Spacer(Modifier.height(LqSpace.md))
        Row(verticalAlignment = Alignment.CenterVertically) {
            BandMetric("Inputa", inputaCount, loading, Modifier.weight(1f))
            BandDivider()
            BandMetric("Ignored", ignoredCount, loading, Modifier.weight(1f))
            BandDivider()
            BandMetric("Total", totalCount, loading, Modifier.weight(1f))
        }
        Spacer(Modifier.height(LqSpace.lg))
        Row(verticalAlignment = Alignment.CenterVertically) {
            BandMetric("Inputa 1–2", inputaCount - advancedCount, loading, Modifier.weight(1f))
            BandDivider()
            BandMetric("Inputa 3–4", advancedCount, loading, Modifier.weight(1f))
            BandDivider()
            BandMetric("Learned today", learnedToday, loading, Modifier.weight(1f))
        }
        Spacer(Modifier.height(LqSpace.lg))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Daily Goal", color = LqColors.muted, fontSize = LqType.caption)
            Text(
                text = "${formatCompactNumber(learnedToday)} / ${formatCompactNumber(dailyGoal)}",
                color = LqColors.textStrong, fontSize = LqType.caption, fontWeight = FontWeight.Medium,
            )
        }
        Spacer(Modifier.height(LqSpace.sm))
        LqProgressBar(
            progress = if (dailyGoal > 0) learnedToday.toFloat() / dailyGoal else 0f,
            height = 4.dp,
        )
    }
}

@Composable
private fun BandMetric(
    label: String,
    value: Int,
    loading: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        LqAnimatedCount(
            value = value,
            loading = loading,
            color = LqColors.textStrong,
            fontSize = 16.sp,
            pulseSize = DpSize(44.dp, 14.dp),
        )
        Spacer(Modifier.height(LqSpace.xs))
        Text(label, color = LqColors.muted, fontSize = 11.sp)
    }
}

@Composable
private fun BandDivider() {
    Box(
        modifier = Modifier
            .padding(horizontal = LqSpace.md)
            .height(24.dp),
    ) {
        VerticalDivider(color = LqColors.border)
    }
}

/**
 * 语言行：旗帜徽章 + 语言名 + 自称与书写系统 + 学习进度，选中态整行高亮。
 *
 * 首页的语言面板和学习语言页共用同一行，两处保持一致的层级。
 */
@Composable
internal fun LanguageRow(
    language: LearningLanguage,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val native = nativeNameForLanguage(language.code)?.takeIf { it != language.name }
    val script = scriptForLanguage(language.code)
    val subtitle = listOfNotNull(native, script).joinToString(" · ")
    val stats = listOfNotNull(
        language.level?.let { "Lv.$it" },
        language.knownWords?.let { "${formatCompactNumber(it)} known" },
        language.lingqCount?.let { "$it LingQs" },
    ).joinToString(" · ")
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = LqRadius.control,
        insideMargin = PaddingValues(horizontal = LqSpace.md, vertical = LqSpace.md),
        colors = CardDefaults.defaultColors(
            color = if (selected) LqColors.blueSoft else LqColors.surface,
            contentColor = LqColors.text,
        ),
        pressFeedbackType = PressFeedbackType.Sink,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LqFlagBadge(code = language.code)
            Spacer(Modifier.width(LqSpace.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = language.name,
                    color = if (selected) LqColors.blue else LqColors.textStrong,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotEmpty()) {
                    Text(
                        text = subtitle,
                        color = LqColors.muted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (stats.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stats,
                        color = if (selected) LqColors.blue else LqColors.faint,
                        fontSize = 11.sp,
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.width(LqSpace.sm))
            if (selected) {
                Icon(
                    LqIcons.Check,
                    contentDescription = null,
                    tint = LqColors.blue,
                    modifier = Modifier.size(18.dp),
                )
            } else {
                Icon(
                    LqIcons.ChevronRight,
                    contentDescription = null,
                    tint = LqColors.faint,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}
