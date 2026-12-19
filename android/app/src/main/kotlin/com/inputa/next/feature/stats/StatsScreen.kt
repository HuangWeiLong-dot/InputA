package com.inputa.next.feature.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inputa.next.core.design.LqAnimatedCount
import com.inputa.next.core.design.LqColors
import com.inputa.next.core.design.LqDot
import com.inputa.next.core.design.LqEmptyState
import com.inputa.next.core.design.LqErrorState
import com.inputa.next.core.design.LqIcons
import com.inputa.next.core.design.LqLoading
import com.inputa.next.core.design.LqRadius
import com.inputa.next.core.design.LqSectionHeader
import com.inputa.next.core.design.LqSourceTag
import com.inputa.next.core.design.LqSpace
import com.inputa.next.core.design.LqType
import com.inputa.next.core.design.Text
import com.inputa.next.core.design.formatCompactNumber
import com.inputa.next.core.design.localized
import com.inputa.next.feature.vocabulary.VocabFilter
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.basic.ArrowRight
import top.yukonga.miuix.kmp.utils.PressFeedbackType

private val KnownHeroGlassColor = Color(0xFF101014).copy(alpha = 0.52f)
private val KnownHeroGlassBorder = Color.White.copy(alpha = 0.10f)

/**
 * 统计详情：概览（已知词 / 每日目标）→ 词库按状态拆解。
 * 数字全部来自本机词状态（与阅读器同色规则），点行可下钻到词库筛选。
 */
@Composable
fun StatsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenWordLibrary: (VocabFilter) -> Unit = {},
    viewModel: StatsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { viewModel.load() }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = LqColors.bg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            SmallTopAppBar(
                title = localized("Stats"),
                subtitle = localized("Your local learning progress"),
                color = LqColors.bg,
                titleColor = LqColors.textStrong,
                subtitleColor = LqColors.muted,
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
        },
    ) { padding ->
        when {
            state.loading -> LqLoading(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                label = "Loading your stats…",
            )

            state.error != null -> LqErrorState(
                message = state.error ?: "Could not load stats.",
                onRetry = viewModel::load,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            )

            state.totalWords <= 0 -> LqEmptyState(
                title = "No words tracked yet",
                message = "Mark words while reading and their statuses will show up here.",
                icon = LqIcons.BookOpen,
                actionLabel = "Open Vocabulary",
                onAction = { onOpenWordLibrary(VocabFilter.All) },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            )

            else -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(
                    start = LqSpace.xl,
                    end = LqSpace.xl,
                    top = LqSpace.md,
                    bottom = LqSpace.xxxl,
                ),
                verticalArrangement = Arrangement.spacedBy(LqSpace.md),
            ) {
                item(key = "overview-header") {
                    LqSectionHeader(title = "Overview")
                }
                item(key = "known-hero") {
                    KnownWordsHero(
                        knownWords = state.knownWords,
                        totalWords = state.totalWords,
                        inputaWords = state.inputaWords,
                        ignoredWords = state.ignoredWords,
                        onOpenWordLibrary = onOpenWordLibrary,
                    )
                }
                item(key = "daily-goal") {
                    DailyGoalCard(
                        goal = state.dailyGoal,
                        learnedToday = state.learnedToday,
                    )
                }
                item(key = "library-header") {
                    Spacer(Modifier.height(LqSpace.sm))
                    LqSectionHeader(title = "Word Library")
                }
                item(key = "library-card") {
                    WordLibraryCard(
                        knownWords = state.knownWords,
                        inputaWords = state.inputaWords,
                        ignoredWords = state.ignoredWords,
                        totalWords = state.totalWords,
                        levelCounts = state.levelCounts,
                        onOpenWordLibrary = onOpenWordLibrary,
                    )
                }
                item(key = "footnote") {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = LqIcons.Info,
                            contentDescription = null,
                            tint = LqColors.faint,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(LqSpace.sm))
                        Column {
                            Text(
                                text = "Stats are calculated from word statuses saved on this device.",
                                color = LqColors.faint,
                                fontSize = LqType.label,
                            )
                            Text(
                                text = "Colours match the reader. Tap a row to open those words.",
                                color = LqColors.faint,
                                fontSize = LqType.label,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 概览主卡：已知词进度 + 本机来源标签，点卡进 Known / 分段进对应筛选。 */
@Composable
private fun KnownWordsHero(
    knownWords: Int,
    totalWords: Int,
    inputaWords: Int,
    ignoredWords: Int,
    onOpenWordLibrary: (VocabFilter) -> Unit,
) {
    val progress = if (totalWords <= 0) 0f else knownWords.toFloat() / totalWords
    val shape = RoundedCornerShape(LqRadius.card)
    Card(
        onClick = { onOpenWordLibrary(VocabFilter.Known) },
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = LqRadius.card,
        insideMargin = PaddingValues(0.dp),
        colors = CardDefaults.defaultColors(
            color = Color.Transparent,
            contentColor = Color.White,
        ),
        pressFeedbackType = PressFeedbackType.Sink,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(KnownHeroGlassColor)
                .border(1.dp, KnownHeroGlassBorder, shape)
                .padding(LqSpace.xl),
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Known Words",
                                color = Color.White.copy(alpha = 0.82f),
                                fontSize = LqType.caption,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 0.4.sp,
                            )
                            Spacer(Modifier.width(LqSpace.sm))
                            LqSourceTag(
                                label = "Local",
                                tint = Color.White,
                                background = Color.White.copy(alpha = 0.18f),
                            )
                        }
                        LqAnimatedCount(
                            value = knownWords,
                            color = Color.White,
                            fontSize = 34.sp,
                            letterSpacing = (-0.6).sp,
                            pulseSize = DpSize(96.dp, 30.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = LqIcons.BookOpen,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }
                Spacer(Modifier.height(LqSpace.lg))
                LinearProgressIndicator(
                    progress = progress.coerceIn(0f, 1f),
                    height = 7.dp,
                    colors = ProgressIndicatorDefaults.progressIndicatorColors(
                        foregroundColor = Color.White,
                        disabledForegroundColor = Color.White,
                        backgroundColor = Color.White.copy(alpha = 0.20f),
                    ),
                )
                Spacer(Modifier.height(LqSpace.sm))
                Text(
                    text = "${formatCompactNumber(totalWords)} words tracked",
                    color = Color.White.copy(alpha = 0.82f),
                    fontSize = LqType.label,
                )
                Spacer(Modifier.height(LqSpace.md))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OverviewMetric(
                        label = "Inputa",
                        count = inputaWords,
                        onClick = { onOpenWordLibrary(VocabFilter.Inputa) },
                        modifier = Modifier.weight(1f),
                    )
                    OverviewDivider()
                    OverviewMetric(
                        label = "Ignored",
                        count = ignoredWords,
                        onClick = { onOpenWordLibrary(VocabFilter.Ignored) },
                        modifier = Modifier.weight(1f),
                    )
                    OverviewDivider()
                    OverviewMetric(
                        label = "Total",
                        count = totalWords,
                        onClick = { onOpenWordLibrary(VocabFilter.All) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun OverviewMetric(
    label: String,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(LqRadius.control))
            .clickable(onClick = onClick)
            .padding(vertical = LqSpace.xxs),
    ) {
        LqAnimatedCount(
            value = count,
            color = Color.White,
            fontSize = 16.sp,
            pulseSize = DpSize(44.dp, 14.dp),
        )
        Spacer(Modifier.height(1.dp))
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.72f),
            fontSize = 10.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun OverviewDivider() {
    Box(
        modifier = Modifier
            .padding(horizontal = LqSpace.sm)
            .width(1.dp)
            .height(28.dp)
            .background(Color.White.copy(alpha = 0.16f)),
    )
}

@Composable
private fun DailyGoalCard(goal: Int, learnedToday: Int) {
    val progress = if (goal <= 0) 0f else learnedToday.toFloat() / goal
    val remaining = (goal - learnedToday).coerceAtLeast(0)
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = LqRadius.card,
        insideMargin = PaddingValues(LqSpace.xl),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Daily Goal",
                        color = LqColors.textStrong,
                        fontSize = LqType.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.width(LqSpace.sm))
                    LqSourceTag(label = "Local")
                }
                Text(
                    text = if (progress >= 1f) {
                        "Goal reached today."
                    } else {
                        "${formatCompactNumber(remaining)} words remaining"
                    },
                    color = LqColors.muted,
                    fontSize = LqType.label,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                LqAnimatedCount(
                    value = learnedToday,
                    color = LqColors.text,
                    fontSize = LqType.caption,
                    fontWeight = FontWeight.SemiBold,
                    pulseSize = DpSize(28.dp, 14.dp),
                )
                Text(
                    text = " / ",
                    color = LqColors.muted,
                    fontSize = LqType.caption,
                    fontWeight = FontWeight.SemiBold,
                )
                LqAnimatedCount(
                    value = goal,
                    color = LqColors.text,
                    fontSize = LqType.caption,
                    fontWeight = FontWeight.SemiBold,
                    pulseSize = DpSize(28.dp, 14.dp),
                )
            }
        }
        Spacer(Modifier.height(LqSpace.md))
        LinearProgressIndicator(
            progress = progress.coerceIn(0f, 1f),
            height = 7.dp,
            colors = ProgressIndicatorDefaults.progressIndicatorColors(
                foregroundColor = LqColors.greenStrong,
                disabledForegroundColor = LqColors.greenStrong,
                backgroundColor = LqColors.surfaceHigh,
            ),
        )
    }
}

@Composable
private fun WordLibraryCard(
    knownWords: Int,
    inputaWords: Int,
    ignoredWords: Int,
    totalWords: Int,
    levelCounts: List<Int>,
    onOpenWordLibrary: (VocabFilter) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = LqRadius.card,
        insideMargin = PaddingValues(0.dp),
    ) {
        BasicComponent(
            title = localized("Total tracked"),
            titleColor = BasicComponentDefaults.titleColor(color = LqColors.text),
            summary = localized("All statuses on this device"),
            summaryColor = BasicComponentDefaults.summaryColor(color = LqColors.muted),
            startAction = {
                LqSourceTag(
                    label = "Local",
                    modifier = Modifier.padding(end = LqSpace.sm),
                )
            },
            endActions = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LqAnimatedCount(
                        value = totalWords,
                        color = LqColors.textStrong,
                        fontSize = LqType.title,
                        pulseSize = DpSize(48.dp, 20.dp),
                    )
                    Spacer(Modifier.width(LqSpace.xs))
                    Icon(
                        MiuixIcons.Basic.ArrowRight,
                        contentDescription = null,
                        tint = LqColors.faint,
                        modifier = Modifier.size(10.dp, 16.dp),
                    )
                }
            },
            onClick = { onOpenWordLibrary(VocabFilter.All) },
        )
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = LqSpace.lg),
            color = LqColors.border,
        )
        Column(modifier = Modifier.padding(LqSpace.xl)) {
            WordDistributionBar(
                knownWords = knownWords,
                inputaWords = inputaWords,
                ignoredWords = ignoredWords,
                totalWords = totalWords,
            )
            Spacer(Modifier.height(LqSpace.md))
            StatusLegendRow()
        }
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = LqSpace.lg),
            color = LqColors.border,
        )
        StatusRow(
            label = localized("Known Words"),
            count = knownWords,
            totalWords = totalWords,
            color = LqColors.green,
            onClick = { onOpenWordLibrary(VocabFilter.Known) },
        )
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = LqSpace.lg),
            color = LqColors.border,
        )
        StatusRow(
            label = localized("Inputa"),
            count = inputaWords,
            totalWords = totalWords,
            color = LqColors.yellow,
            onClick = { onOpenWordLibrary(VocabFilter.Inputa) },
        )
        InputaLevelBreakdown(levelCounts = levelCounts)
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = LqSpace.lg),
            color = LqColors.border,
        )
        StatusRow(
            label = localized("Ignored"),
            count = ignoredWords,
            totalWords = totalWords,
            color = LqColors.faint,
            onClick = { onOpenWordLibrary(VocabFilter.Ignored) },
        )
    }
}

/** 阅读器同色图例：绿 = 已知、黄 = Inputa、灰 = 忽略。 */
@Composable
private fun StatusLegendRow() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(LqSpace.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LegendSwatch(color = LqColors.green, label = "Known")
        LegendSwatch(color = LqColors.yellow, label = "Inputa")
        LegendSwatch(color = LqColors.faint, label = "Ignored")
    }
}

@Composable
private fun LegendSwatch(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        LqDot(color = color, size = 8.dp)
        Spacer(Modifier.width(LqSpace.xs))
        Text(text = label, color = LqColors.muted, fontSize = LqType.label)
    }
}

@Composable
private fun WordDistributionBar(
    knownWords: Int,
    inputaWords: Int,
    ignoredWords: Int,
    totalWords: Int,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(RoundedCornerShape(LqRadius.pill))
            .background(LqColors.surfaceHigh),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (totalWords <= 0) return@Row
        listOf(
            knownWords to LqColors.green,
            inputaWords to LqColors.yellow,
            ignoredWords to LqColors.faint,
        ).forEach { (count, color) ->
            if (count > 0) {
                Box(
                    modifier = Modifier
                        .weight(count.toFloat())
                        .height(10.dp)
                        .background(color),
                )
            }
        }
    }
}

@Composable
private fun StatusRow(
    label: String,
    count: Int,
    totalWords: Int,
    color: Color,
    onClick: () -> Unit,
) {
    val percent = if (totalWords <= 0) 0 else count * 100 / totalWords
    BasicComponent(
        title = label,
        titleColor = BasicComponentDefaults.titleColor(color = LqColors.text),
        summary = "$percent%",
        summaryColor = BasicComponentDefaults.summaryColor(color = LqColors.muted),
        startAction = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(end = LqSpace.sm),
            ) {
                LqDot(color = color, size = 8.dp)
            }
        },
        endActions = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LqAnimatedCount(
                    value = count,
                    color = LqColors.textStrong,
                    fontSize = LqType.body,
                    fontWeight = FontWeight.SemiBold,
                    pulseSize = DpSize(34.dp, 14.dp),
                )
                Spacer(Modifier.width(LqSpace.sm))
                Icon(
                    MiuixIcons.Basic.ArrowRight,
                    contentDescription = null,
                    tint = LqColors.faint,
                    modifier = Modifier.size(10.dp, 16.dp),
                )
            }
        },
        onClick = onClick,
    )
}

/**
 * Inputa 1–4 档拆解，色阶贴近阅读器黄块（1 最亮 → 4 虚线/近已知）。
 * 词库没有按等级筛选，点任一行仍打开 Inputa 筛选。
 */
@Composable
private fun InputaLevelBreakdown(levelCounts: List<Int>) {
    if (levelCounts.all { it <= 0 }) return
    val colors = listOf(
        Color(0xFFF5C451), // 1 — 阅读器最亮黄
        Color(0xFFD4A53A), // 2
        Color(0xFFB0892E), // 3
        Color(0xFF8A6F28), // 4 — 近已知
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = LqSpace.xl, end = LqSpace.xl, bottom = LqSpace.md),
    ) {
        Text(
            text = "Inputa levels",
            color = LqColors.faint,
            fontSize = LqType.label,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.height(LqSpace.sm))
        levelCounts.forEachIndexed { index, count ->
            if (count <= 0) return@forEachIndexed
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = LqSpace.xxs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LqDot(color = colors.getOrElse(index) { LqColors.yellow }, size = 6.dp)
                Spacer(Modifier.width(LqSpace.sm))
                Text(
                    text = "Level ${index + 1}",
                    color = LqColors.muted,
                    fontSize = LqType.caption,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = formatCompactNumber(count),
                    color = LqColors.text,
                    fontSize = LqType.caption,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}
