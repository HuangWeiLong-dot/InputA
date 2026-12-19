package com.inputa.next.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inputa.next.core.data.LearningLanguage
import com.inputa.next.core.data.LessonSort
import com.inputa.next.core.data.nativeNameForLanguage
import com.inputa.next.core.data.scriptForLanguage
import com.inputa.next.core.design.LqFlagBadge
import com.inputa.next.core.data.LessonSummary
import com.inputa.next.core.data.flagForLanguage
import com.inputa.next.core.design.AvatarImage
import com.inputa.next.core.design.DurationLabel
import com.inputa.next.core.design.LocalAppLanguage
import com.inputa.next.core.design.LqAnimatedCount
import com.inputa.next.core.design.LqColors
import com.inputa.next.core.design.LqDot
import com.inputa.next.core.design.LqEmptyState
import com.inputa.next.core.design.LqErrorState
import com.inputa.next.core.design.LqIconButton
import com.inputa.next.core.design.LqIcons
import com.inputa.next.core.design.LqLevelBadge
import com.inputa.next.core.design.LqLoading
import com.inputa.next.core.design.LqRadius
import com.inputa.next.core.design.LqSectionHeader
import com.inputa.next.core.design.LqShimmerBox
import com.inputa.next.core.design.LqSourceTag
import com.inputa.next.core.design.LqSpace
import com.inputa.next.core.design.LqType
import com.inputa.next.core.design.RawText
import com.inputa.next.core.design.RemoteImage
import com.inputa.next.core.design.Text
import com.inputa.next.core.design.formatCompactNumber
import com.inputa.next.core.design.translate
import com.inputa.next.feature.common.ProfileSheet
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.VerticalDivider
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.utils.PressFeedbackType

/**
 * LingQ 7 首页：头像/语言 → Known Words 毛玻璃卡 → Continue Studying → Picked For You。
 * 所有数字来自真实接口；拿不到就显示「—」，不写假数据。
 *
 * #58：层级按「统计 → 继续学习 → 推荐」重排，区块标题用 LqSectionHeader / SmallTitle，
 * 列表行改用 Miuix Card / BasicComponent 提供按下反馈，加载/空/错误状态统一走共享占位组件。
 */
@Composable
fun HomeScreen(
    onOpenLesson: (LessonSummary) -> Unit,
    onOpenStats: () -> Unit,
    onOpenSettings: () -> Unit,
    onExplore: () -> Unit,
    onOpenVocabulary: () -> Unit,
    onOpenLanguages: () -> Unit,
    onOpenSaved: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val lessonSort by viewModel.lessonSort.collectAsStateWithLifecycle()
    var showProfile by rememberSaveable { mutableStateOf(false) }
    val uiLanguage = LocalAppLanguage.current

    // 从阅读器返回时重新取一次，Known Words/LingQs 会立即反映刚做的词状态变更。
    LaunchedEffect(Unit) {
        val hasData = state.continueLessons.isNotEmpty() || state.picked.isNotEmpty()
        viewModel.load(refresh = hasData)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(LqColors.bg),
    ) {
        PullToRefresh(
            isRefreshing = state.refreshing,
            onRefresh = { viewModel.load(refresh = true) },
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(top = LqSpace.md),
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
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = LqSpace.xl,
                    end = LqSpace.xl,
                    top = LqSpace.md,
                    bottom = 120.dp,
                ),
            ) {
                item(key = "header") {
                    HomeHeader(
                        username = state.username,
                        avatarPath = state.avatarPath,
                        languageName = state.languageName,
                        languageCode = state.languageCode,
                        languageLevel = state.languageLevel,
                        onOpenProfile = { showProfile = true },
                        onOpenSettings = onOpenSettings,
                        onOpenLanguages = onOpenLanguages,
                    )
                    Spacer(Modifier.height(LqSpace.xl))
                    KnownWordsCard(
                        knownCount = state.knownCount,
                        inputaCount = state.inputaCount,
                        ignoredCount = state.ignoredCount,
                        loading = state.loading,
                        onOpenStats = onOpenStats,
                    )
                }

                state.lastLesson?.let { lesson ->
                    item(key = "last-lesson-${lesson.id}") {
                        Spacer(Modifier.height(LqSpace.md))
                        LastLessonCard(lesson = lesson, onClick = { onOpenLesson(lesson) })
                    }
                }

                if (state.loading && state.continueLessons.isEmpty() && state.picked.isEmpty()) {
                    item(key = "loading") {
                        HomeSkeleton()
                    }
                }

                if (state.error != null && state.continueLessons.isEmpty() && state.picked.isEmpty()) {
                    item(key = "error") {
                        LqErrorState(message = state.error.orEmpty(), onRetry = { viewModel.load() })
                    }
                }

                if (state.continueLessons.isNotEmpty()) {
                    item(key = "continue-header") {
                        Spacer(Modifier.height(LqSpace.xxl))
                        LqSectionHeader(
                            title = "Continue Studying",
                            action = "View All",
                            onAction = onExplore,
                        )
                        Spacer(Modifier.height(LqSpace.md))
                    }
                    item(key = "continue-row") {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(LqSpace.md),
                            contentPadding = PaddingValues(end = LqSpace.xl),
                        ) {
                            items(state.continueLessons, key = { it.id }) { lesson ->
                                ContinueCard(lesson = lesson, onClick = { onOpenLesson(lesson) })
                            }
                        }
                    }
                }

                if (state.savedLessons.isNotEmpty()) {
                    item(key = "saved-header") {
                        Spacer(Modifier.height(LqSpace.xxl))
                        LqSectionHeader(
                            title = "Saved Lessons",
                            action = "View All",
                            onAction = onOpenSaved,
                        )
                        Spacer(Modifier.height(LqSpace.md))
                    }
                    item(key = "saved-row") {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(LqSpace.md),
                            contentPadding = PaddingValues(end = LqSpace.xl),
                        ) {
                            items(state.savedLessons, key = { "saved-${it.id}" }) { lesson ->
                                SavedCard(lesson = lesson, onClick = { onOpenLesson(lesson) })
                            }
                        }
                    }
                }

                if (state.pickedSections.isNotEmpty()) {
                    item(key = "picked-header") {
                        Spacer(Modifier.height(LqSpace.xxl))
                        PickedHeader(
                            lessonSort = lessonSort,
                            onToggleSort = viewModel::toggleLessonSort,
                            onSearch = onExplore,
                        )
                    }
                    state.pickedSections.forEach { section ->
                        item(key = "picked-${section.title}-title") {
                            LevelSubheader(section)
                        }
                        item(key = "picked-${section.title}-list") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = LqRadius.card,
                                insideMargin = PaddingValues(0.dp),
                                colors = CardDefaults.defaultColors(
                                    color = LqColors.surface,
                                    contentColor = LqColors.text,
                                ),
                            ) {
                                section.lessons.forEachIndexed { index, lesson ->
                                    if (index > 0) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(
                                                start = LqSpace.md + 74.dp + 8.dp,
                                                end = LqSpace.md,
                                            ),
                                            color = LqColors.border,
                                        )
                                    }
                                    PickedRow(lesson = lesson, onClick = { onOpenLesson(lesson) })
                                }
                            }
                            Spacer(Modifier.height(LqSpace.xl))
                        }
                    }
                }

                if (!state.loading && state.continueLessons.isEmpty() && state.picked.isEmpty() && state.error == null) {
                    item(key = "empty") {
                        Spacer(Modifier.height(LqSpace.xxl))
                        LqSectionHeader(title = "Picked For You")
                        LqEmptyState(
                            title = "No lessons yet",
                            message = "Find something you want to read or listen to in Explore.",
                            icon = LqIcons.BookOpen,
                            actionLabel = "Explore lessons",
                            onAction = onExplore,
                        )
                    }
                }

                item(key = "bottom-space") {
                    Spacer(Modifier.height(LqSpace.xl))
                }
            }
        }

        if (showProfile) {
            ProfileSheet(
                username = state.username,
                avatarPath = state.avatarPath,
                onPickAvatar = viewModel::saveAvatar,
                onSave = { name ->
                    viewModel.saveDisplayName(name)
                    showProfile = false
                },
                onDismiss = { showProfile = false },
            )
        }
    }
}

/** 继续上一课程：封面 + 标题 + 圆形播放键，整卡可点。 */
@Composable
private fun LastLessonCard(lesson: LessonSummary, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = LqRadius.card,
        insideMargin = PaddingValues(LqSpace.md),
        colors = CardDefaults.defaultColors(
            color = LqColors.surface,
            contentColor = LqColors.text,
        ),
        pressFeedbackType = PressFeedbackType.Sink,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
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
            Spacer(Modifier.width(LqSpace.md))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LqDot(LqColors.blue, 5.dp)
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "CONTINUE WHERE YOU LEFT OFF",
                        color = LqColors.blue,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                    )
                }
                Spacer(Modifier.height(3.dp))
                RawText(
                    text = lesson.title,
                    color = LqColors.textStrong,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!lesson.collectionTitle.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    RawText(
                        text = lesson.collectionTitle,
                        color = LqColors.muted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(LqSpace.sm))
            IconButton(
                onClick = onClick,
                modifier = Modifier.padding(LqSpace.xs),
                backgroundColor = LqColors.blueStrong,
                cornerRadius = 20.dp,
                minWidth = 40.dp,
                minHeight = 40.dp,
            ) {
                Icon(
                    LqIcons.Play,
                    contentDescription = "Continue lesson",
                    tint = Color.White,
                    modifier = Modifier.padding(start = 2.dp).size(16.dp),
                )
            }
        }
    }
}

/** 本机收藏的课程卡，横向滚动。 */
@Composable
private fun SavedCard(lesson: LessonSummary, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.width(190.dp),
        cornerRadius = LqRadius.card,
        insideMargin = PaddingValues(0.dp),
        colors = CardDefaults.defaultColors(
            color = LqColors.surface,
            contentColor = LqColors.text,
        ),
        pressFeedbackType = PressFeedbackType.Sink,
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(104.dp)) {
            RemoteImage(
                url = lesson.imageUrl,
                title = lesson.title,
                level = lesson.level,
                modifier = Modifier.fillMaxSize(),
            )
            LqLevelBadge(
                level = lesson.level,
                modifier = Modifier.align(Alignment.TopStart).padding(LqSpace.sm),
            )
        }
        Column(modifier = Modifier.padding(LqSpace.md)) {
            RawText(
                text = lesson.title,
                color = LqColors.text,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = lesson.newWordsCount?.let { "$it new words" }
                    ?: lesson.collectionTitle
                    ?: "Saved lesson",
                color = LqColors.muted,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun HomeHeader(
    username: String,
    avatarPath: String?,
    languageName: String,
    languageCode: String,
    languageLevel: Int?,
    onOpenProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLanguages: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clickable(onClick = onOpenProfile),
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(LqColors.surfaceHigh),
                    contentAlignment = Alignment.Center,
                ) {
                    AvatarImage(
                        path = avatarPath,
                        fallback = username,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                    LqFlagBadge(
                        code = languageCode,
                        size = 20.dp,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .border(1.dp, LqColors.surfaceHigh, RoundedCornerShape(7.dp)),
                    )
            }
            Spacer(Modifier.width(LqSpace.md))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(LqRadius.control))
                    .clickable(onClick = onOpenLanguages)
                    .padding(vertical = 4.dp),
            ) {
                RawText(
                    text = username.takeIf { it.isNotBlank() } ?: "Inputa",
                    color = LqColors.textStrong,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(languageName, color = LqColors.muted, fontSize = 12.sp)
                    Spacer(Modifier.width(LqSpace.xs))
                    LqDot(LqColors.faint, 3.dp)
                    Spacer(Modifier.width(LqSpace.xs))
                    Text(languageCode.uppercase(), color = LqColors.faint, fontSize = 11.sp)
                    languageLevel?.let { level ->
                        Spacer(Modifier.width(LqSpace.xs))
                        LqDot(LqColors.faint, 3.dp)
                        Spacer(Modifier.width(LqSpace.xs))
                        Text("Lv.$level", color = LqColors.muted, fontSize = 11.sp)
                    }
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        LqIcons.ChevronDown,
                        contentDescription = "Switch language",
                        tint = LqColors.faint,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
        }
        LqIconButton(
            icon = LqIcons.Settings,
            contentDescription = "Settings",
            onClick = onOpenSettings,
            size = 40.dp,
            iconSize = 20.dp,
            background = LqColors.surface,
        )
    }
}

/**
 * Known Words 毛玻璃卡：半透明深底 + 白色描边，与底栏同一材质。
 * 卡背没有可透出的滚动内容，所以复刻材质而不是采样模糊。
 */
@Composable
private fun KnownWordsCard(
    knownCount: Int,
    inputaCount: Int,
    ignoredCount: Int,
    loading: Boolean,
    onOpenStats: () -> Unit,
) {
    val totalCount = knownCount + inputaCount + ignoredCount
    val knownProgress = if (totalCount <= 0) 0f else knownCount.toFloat() / totalCount
    val statsLabel = LocalAppLanguage.current.translate("All Stats")
    Card(
        onClick = onOpenStats,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(LqRadius.card)),
        cornerRadius = LqRadius.card,
        insideMargin = PaddingValues(LqSpace.xl),
        colors = CardDefaults.defaultColors(
            color = Color(0xFF101014).copy(alpha = 0.40f),
            contentColor = Color.White,
        ),
        pressFeedbackType = PressFeedbackType.Sink,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Known Words",
                        color = Color.White.copy(alpha = 0.82f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.4.sp,
                    )
                    Spacer(Modifier.width(LqSpace.sm))
                    // 这里的数字是本机词状态算的，和服务端 profile 无关。
                    LqSourceTag(
                        label = "Local",
                        tint = Color.White,
                        background = Color.White.copy(alpha = 0.16f),
                    )
                }
                LqAnimatedCount(
                    value = knownCount,
                    loading = loading,
                    color = Color.White,
                    fontSize = LqType.hero,
                    letterSpacing = (-0.6).sp,
                    pulseSize = DpSize(96.dp, 28.dp),
                )
            }
            Button(
                onClick = onOpenStats,
                cornerRadius = LqRadius.pill,
                minWidth = 0.dp,
                minHeight = 34.dp,
                insideMargin = PaddingValues(horizontal = LqSpace.md, vertical = LqSpace.sm),
                colors = ButtonDefaults.buttonColors(
                    color = Color.White.copy(alpha = 0.18f),
                    disabledColor = Color.White.copy(alpha = 0.18f),
                    contentColor = Color.White,
                    disabledContentColor = Color.White,
                ),
            ) {
                Text(
                    text = statsLabel,
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Icon(
                    LqIcons.ChevronRight,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
        Spacer(Modifier.height(LqSpace.lg))
        LinearProgressIndicator(
            progress = knownProgress.coerceIn(0f, 1f),
            height = 7.dp,
            colors = ProgressIndicatorDefaults.progressIndicatorColors(
                foregroundColor = Color.White,
                disabledForegroundColor = Color.White,
                backgroundColor = Color.White.copy(alpha = 0.20f),
            ),
        )
        Spacer(Modifier.height(LqSpace.sm))
        Text(
            text = "${formatCompactNumber(totalCount)} words tracked",
            color = Color.White.copy(alpha = 0.82f),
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
            color = Color.White,
            fontSize = 16.sp,
            pulseSize = DpSize(44.dp, 14.dp),
        )
        Spacer(Modifier.height(1.dp))
        Text(label, color = Color.White.copy(alpha = 0.72f), fontSize = 10.sp, maxLines = 1)
    }
}

@Composable
private fun BandDivider() {
    Box(
        modifier = Modifier
            .padding(horizontal = LqSpace.md)
            .height(24.dp),
    ) {
        VerticalDivider(color = Color.White.copy(alpha = 0.16f))
    }
}

/**
 * 首页首次加载时的骨架：区块标题、横向课程卡、列表行都用同一套占位块，
 * 数据到达后原地替换，不会出现空白或高度跳动。
 */
@Composable
private fun HomeSkeleton() {
    Column {
        Spacer(Modifier.height(LqSpace.xxl))
        LqShimmerBox(modifier = Modifier.width(150.dp).height(18.dp), cornerRadius = 6.dp)
        Spacer(Modifier.height(LqSpace.md))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(LqSpace.md)) {
            items(2) {
                Column {
                    LqShimmerBox(
                        modifier = Modifier.width(272.dp).height(150.dp),
                        cornerRadius = LqRadius.card,
                    )
                    Spacer(Modifier.height(LqSpace.sm))
                    LqShimmerBox(modifier = Modifier.width(180.dp).height(14.dp), cornerRadius = 4.dp)
                }
            }
        }
        Spacer(Modifier.height(LqSpace.xxl))
        LqShimmerBox(modifier = Modifier.width(120.dp).height(18.dp), cornerRadius = 6.dp)
        Spacer(Modifier.height(LqSpace.md))
        repeat(3) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = LqSpace.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LqShimmerBox(modifier = Modifier.size(56.dp), cornerRadius = LqRadius.control)
                Spacer(Modifier.width(LqSpace.md))
                Column(modifier = Modifier.weight(1f)) {
                    LqShimmerBox(
                        modifier = Modifier.fillMaxWidth(0.75f).height(14.dp),
                        cornerRadius = 4.dp,
                    )
                    Spacer(Modifier.height(LqSpace.xs))
                    LqShimmerBox(
                        modifier = Modifier.fillMaxWidth(0.45f).height(12.dp),
                        cornerRadius = 4.dp,
                    )
                }
            }
        }
    }
}

/** 继续学习卡片：封面 + 标题 + 完成状态，整卡可点。 */
@Composable
private fun ContinueCard(lesson: LessonSummary, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.width(272.dp),
        cornerRadius = LqRadius.card,
        insideMargin = PaddingValues(0.dp),
        colors = CardDefaults.defaultColors(
            color = LqColors.surface,
            contentColor = LqColors.text,
        ),
        pressFeedbackType = PressFeedbackType.Sink,
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(150.dp)) {
            RemoteImage(
                url = lesson.imageUrl,
                title = lesson.title,
                level = lesson.level,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)),
                            startY = 120f,
                        ),
                    ),
            )
            LqLevelBadge(
                level = lesson.level,
                modifier = Modifier.align(Alignment.TopStart).padding(LqSpace.md),
            )
            if (lesson.durationSec != null) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(LqSpace.md)
                        .clip(RoundedCornerShape(LqRadius.pill))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = LqSpace.sm, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(LqIcons.Clock, contentDescription = null, tint = Color.White, modifier = Modifier.size(11.dp))
                    Spacer(Modifier.width(3.dp))
                    DurationLabel(lesson.durationSec, color = Color.White)
                }
            }
            IconButton(
                onClick = onClick,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(LqSpace.md),
                backgroundColor = Color.White,
                cornerRadius = 18.dp,
                minWidth = 36.dp,
                minHeight = 36.dp,
            ) {
                Icon(
                    LqIcons.Play,
                    contentDescription = "Open lesson",
                    tint = Color(0xFF111113),
                    modifier = Modifier.padding(start = 2.dp).size(16.dp),
                )
            }
        }
        Column(modifier = Modifier.padding(LqSpace.md)) {
            RawText(
                text = lesson.title,
                color = LqColors.textStrong,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!lesson.collectionTitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                RawText(
                    text = lesson.collectionTitle,
                    color = LqColors.muted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(LqSpace.md))
            LinearProgressIndicator(
                progress = if (lesson.isCompleted) 1f else 0f,
                height = 4.dp,
                colors = ProgressIndicatorDefaults.progressIndicatorColors(
                    foregroundColor = if (lesson.isCompleted) LqColors.green else LqColors.blue,
                    disabledForegroundColor = LqColors.blue,
                    backgroundColor = LqColors.surfaceHigh,
                ),
            )
            Spacer(Modifier.height(LqSpace.sm))
            Row(verticalAlignment = Alignment.CenterVertically) {
                LqDot(LqColors.blue)
                Spacer(Modifier.width(LqSpace.xs))
                Text(
                    text = lesson.newWordsCount?.let { "$it new words" } ?: "Lesson",
                    color = LqColors.muted,
                    fontSize = 11.sp,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (lesson.isCompleted) {
                    Icon(LqIcons.Check, contentDescription = null, tint = LqColors.green, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("Completed", color = LqColors.green, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                } else {
                    Text("Continue", color = LqColors.blue, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

/** Picked For You 的区块标题 + 排序/搜索入口。 */
@Composable
private fun PickedHeader(
    lessonSort: LessonSort,
    onToggleSort: () -> Unit,
    onSearch: () -> Unit,
) {
    val uiLanguage = LocalAppLanguage.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Picked For You",
            color = LqColors.textStrong,
            fontSize = LqType.section,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        TextButton(
            text = if (lessonSort == LessonSort.Ascending) "1→9" else "9→1",
            onClick = onToggleSort,
            cornerRadius = LqRadius.pill,
            minWidth = 0.dp,
            minHeight = 32.dp,
            insideMargin = PaddingValues(horizontal = LqSpace.sm, vertical = 0.dp),
            textStyle = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
            colors = ButtonDefaults.textButtonColors(
                color = Color.Transparent,
                disabledColor = Color.Transparent,
                textColor = LqColors.blue,
                disabledTextColor = LqColors.blue,
            ),
        )
        TextButton(
            text = uiLanguage.translate("Search"),
            onClick = onSearch,
            cornerRadius = LqRadius.pill,
            minWidth = 0.dp,
            minHeight = 32.dp,
            insideMargin = PaddingValues(horizontal = LqSpace.md, vertical = 0.dp),
            textStyle = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
            colors = ButtonDefaults.textButtonColors(
                color = Color.Transparent,
                disabledColor = Color.Transparent,
                textColor = LqColors.blue,
                disabledTextColor = LqColors.blue,
            ),
        )
    }
}

/** Picked For You 里的等级小标题：Beginner / Intermediate / Advanced。 */
@Composable
private fun LevelSubheader(section: HomeViewModel.LevelSection) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = LqSpace.lg, bottom = LqSpace.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (section.level != null) {
            LqLevelBadge(level = section.level, compact = true)
            Spacer(Modifier.width(LqSpace.sm))
        }
        SmallTitle(
            text = LocalAppLanguage.current.translate(section.title),
            modifier = Modifier.weight(1f),
            textColor = LqColors.textStrong,
            insideMargin = PaddingValues(0.dp),
        )
        Text(
            text = "${section.lessons.size} lessons",
            color = LqColors.faint,
            fontSize = 11.sp,
        )
    }
}

@Composable
private fun PickedRow(lesson: LessonSummary, onClick: () -> Unit) {
    BasicComponent(
        modifier = Modifier.fillMaxWidth(),
        startAction = {
            Box(
                modifier = Modifier
                    .size(74.dp)
                    .clip(RoundedCornerShape(LqRadius.cover)),
            ) {
                RemoteImage(
                    url = lesson.imageUrl,
                    title = lesson.title,
                    level = lesson.level,
                    modifier = Modifier.fillMaxSize(),
                )
                if (lesson.durationSec != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(3.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.Black.copy(alpha = 0.6f))
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = "${(lesson.durationSec / 60).coerceAtLeast(1)}m",
                            color = Color.White,
                            fontSize = 9.sp,
                        )
                    }
                }
            }
        },
        endActions = {
            Icon(
                LqIcons.ChevronRight,
                contentDescription = null,
                tint = LqColors.faint,
                modifier = Modifier.size(18.dp),
            )
        },
        insideMargin = PaddingValues(horizontal = LqSpace.md, vertical = LqSpace.md),
        onClick = onClick,
    ) {
        RawText(
            text = lesson.title,
            color = LqColors.text,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (!lesson.collectionTitle.isNullOrBlank()) {
            Spacer(Modifier.height(2.dp))
            RawText(
                text = lesson.collectionTitle,
                color = LqColors.muted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        val newWordsCount = lesson.newWordsCount
        val durationSec = lesson.durationSec
        if (lesson.level != null || newWordsCount != null || durationSec != null) {
            Spacer(Modifier.height(LqSpace.sm))
            Row(verticalAlignment = Alignment.CenterVertically) {
                LqLevelBadge(level = lesson.level, compact = true)
                if (newWordsCount != null) {
                    if (lesson.level != null) Spacer(Modifier.width(LqSpace.sm))
                    LqDot(LqColors.blue, 5.dp)
                    Spacer(Modifier.width(3.dp))
                    Text("$newWordsCount new", color = LqColors.muted, fontSize = 11.sp)
                }
                if (durationSec != null) {
                    if (lesson.level != null || newWordsCount != null) {
                        Spacer(Modifier.width(LqSpace.sm))
                    }
                    Icon(LqIcons.Clock, contentDescription = null, tint = LqColors.faint, modifier = Modifier.size(11.dp))
                    Spacer(Modifier.width(3.dp))
                    DurationLabel(durationSec, Modifier)
                }
            }
        }
    }
}

/** 语言切换面板：Miuix OverlayBottomSheet，不再手写遮罩和圆角外壳。 */
@Composable
private fun LanguageSheet(
    languages: List<LearningLanguage>,
    currentCode: String,
    loading: Boolean,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    OverlayBottomSheet(
        show = true,
        title = LocalAppLanguage.current.translate("Learning Languages"),
        backgroundColor = LqColors.surface,
        onDismissRequest = onDismiss,
        endAction = {
            IconButton(
                onClick = onDismiss,
                backgroundColor = Color.Transparent,
                cornerRadius = 16.dp,
                minWidth = 32.dp,
                minHeight = 32.dp,
            ) {
                Icon(
                    LqIcons.X,
                    contentDescription = "Close",
                    tint = LqColors.muted,
                    modifier = Modifier.size(15.dp),
                )
            }
        },
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Switch what you're studying",
                color = LqColors.muted,
                fontSize = 12.sp,
            )
            Spacer(Modifier.height(LqSpace.md))
            when {
                loading && languages.isEmpty() -> LqLoading(label = "Loading languages…")
                languages.isEmpty() -> Text(
                    text = "No languages were returned for this account.",
                    color = LqColors.muted,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = LqSpace.xl),
                )

                else -> LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                    items(languages, key = { it.code }) { language ->
                        LanguageRow(
                            language = language,
                            selected = language.code == currentCode,
                            onClick = { onSelect(language.code) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(LqSpace.sm))
        }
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
