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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inputa.next.core.design.LqAnimatedCount
import com.inputa.next.core.design.LocalAppLanguage
import com.inputa.next.core.design.LqColors
import com.inputa.next.core.design.LqDot
import com.inputa.next.core.design.LqIcons
import com.inputa.next.core.design.LqLoading
import com.inputa.next.core.design.LqProgressBar
import com.inputa.next.core.design.LqRadius
import com.inputa.next.core.design.LqSectionHeader
import com.inputa.next.core.design.LqSourceTag
import com.inputa.next.core.design.LqSpace
import com.inputa.next.core.design.LqType
import com.inputa.next.core.design.Text
import com.inputa.next.core.design.formatCompactNumber
import com.inputa.next.core.design.translate
import com.inputa.next.feature.vocabulary.VocabFilter

/**
 * 统计页：Known Words、每日目标、本机词库分布。
 * 所有数字都来自本机词状态（不读 LingQ），点任意概览数字会下钻到词库里的对应单词。
 */
@Composable
fun StatsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenWordLibrary: (VocabFilter) -> Unit = {},
    viewModel: StatsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val stats = state.stats
    val loading = state.loading || stats == null
    val drillDownLabel = LocalAppLanguage.current.translate("Open in Vocabulary")

    LaunchedEffect(Unit) { viewModel.load() }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(LqColors.bg)
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = LqSpace.xl,
            end = LqSpace.xl,
            top = LqSpace.sm,
            bottom = LqSpace.xxxl,
        ),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(LqColors.surface)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = LqIcons.ArrowLeft,
                        contentDescription = LocalAppLanguage.current.translate("Back"),
                        tint = LqColors.text,
                        modifier = Modifier.size(19.dp),
                    )
                }
                Spacer(Modifier.width(LqSpace.md))
                Column {
                    Text(
                        text = "Stats",
                        color = LqColors.textStrong,
                        fontSize = LqType.headline,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Your local learning progress",
                        color = LqColors.muted,
                        fontSize = LqType.label,
                    )
                }
            }
            Spacer(Modifier.height(LqSpace.xl))
        }

        if (loading) {
            item { LqLoading(label = "Loading your stats…") }
        } else {
            item {
                KnownWordsHero(
                    knownWords = stats.knownWords ?: 0,
                    totalWords = state.totalWords,
                    onClick = { onOpenWordLibrary(VocabFilter.Known) },
                    onClickLabel = drillDownLabel,
                )
                Spacer(Modifier.height(LqSpace.lg))
                DailyGoalCard(goal = state.dailyGoal, learnedToday = state.learnedToday)
                Spacer(Modifier.height(LqSpace.xxl))
            }

            item {
                LqSectionHeader(title = "Word Library")
                Spacer(Modifier.height(LqSpace.md))
                WordLibraryCard(
                    knownWords = stats.knownWords ?: 0,
                    inputaWords = stats.lingqs ?: 0,
                    ignoredWords = state.ignoredWords,
                    totalWords = state.totalWords,
                    onOpenWordLibrary = onOpenWordLibrary,
                    onClickLabel = drillDownLabel,
                )
                Spacer(Modifier.height(LqSpace.md))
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
                            text = "Tap a number to see those words.",
                            color = LqColors.faint,
                            fontSize = LqType.label,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KnownWordsHero(
    knownWords: Int,
    totalWords: Int,
    onClick: () -> Unit,
    onClickLabel: String,
) {
    val progress = if (totalWords <= 0) 0f else knownWords.toFloat() / totalWords
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LqRadius.card))
            .background(
                Brush.horizontalGradient(listOf(LqColors.knownStart, LqColors.knownEnd)),
            )
            .clickable(onClickLabel = onClickLabel, onClick = onClick)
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
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(LqRadius.pill))
                    .background(Color.White.copy(alpha = 0.2f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .height(7.dp)
                        .clip(RoundedCornerShape(LqRadius.pill))
                        .background(Color.White),
                )
            }
            Spacer(Modifier.height(LqSpace.sm))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${formatCompactNumber(totalWords)} words tracked",
                    color = Color.White.copy(alpha = 0.82f),
                    fontSize = LqType.label,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = LqIcons.ChevronRight,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.7f),
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun DailyGoalCard(goal: Int, learnedToday: Int) {
    val progress = if (goal <= 0) 0f else learnedToday.toFloat() / goal
    val remaining = (goal - learnedToday).coerceAtLeast(0)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LqRadius.card))
            .background(LqColors.surface)
            .border(1.dp, LqColors.border, RoundedCornerShape(LqRadius.card))
            .padding(LqSpace.xl),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Daily Goal",
                    color = LqColors.textStrong,
                    fontSize = LqType.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = if (progress >= 1f) "Goal reached today." else "${formatCompactNumber(remaining)} words remaining",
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
        LqProgressBar(progress = progress, height = 7.dp)
    }
}

@Composable
private fun WordLibraryCard(
    knownWords: Int,
    inputaWords: Int,
    ignoredWords: Int,
    totalWords: Int,
    onOpenWordLibrary: (VocabFilter) -> Unit,
    onClickLabel: String,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LqRadius.card))
            .background(LqColors.surface)
            .border(1.dp, LqColors.border, RoundedCornerShape(LqRadius.card))
            .padding(LqSpace.xl),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(LqRadius.control))
                .clickable(onClickLabel = onClickLabel) { onOpenWordLibrary(VocabFilter.All) }
                .padding(vertical = LqSpace.xxs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Total tracked",
                color = LqColors.muted,
                fontSize = LqType.caption,
                modifier = Modifier.weight(1f),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                LqAnimatedCount(
                    value = totalWords,
                    color = LqColors.textStrong,
                    fontSize = LqType.title,
                    pulseSize = DpSize(48.dp, 20.dp),
                )
                Icon(
                    imageVector = LqIcons.ChevronRight,
                    contentDescription = null,
                    tint = LqColors.faint,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
        Spacer(Modifier.height(LqSpace.md))
        WordDistributionBar(
            knownWords = knownWords,
            inputaWords = inputaWords,
            ignoredWords = ignoredWords,
            totalWords = totalWords,
        )
        Spacer(Modifier.height(LqSpace.lg))
        WordLibraryLegend(
            label = "Known Words",
            count = knownWords,
            totalWords = totalWords,
            color = LqColors.green,
            onClick = { onOpenWordLibrary(VocabFilter.Known) },
            onClickLabel = onClickLabel,
        )
        Spacer(Modifier.height(LqSpace.md))
        WordLibraryLegend(
            label = "Inputa",
            count = inputaWords,
            totalWords = totalWords,
            color = LqColors.yellow,
            onClick = { onOpenWordLibrary(VocabFilter.Inputa) },
            onClickLabel = onClickLabel,
        )
        Spacer(Modifier.height(LqSpace.md))
        WordLibraryLegend(
            label = "Ignored",
            count = ignoredWords,
            totalWords = totalWords,
            color = LqColors.faint,
            onClick = { onOpenWordLibrary(VocabFilter.Ignored) },
            onClickLabel = onClickLabel,
        )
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
private fun WordLibraryLegend(
    label: String,
    count: Int,
    totalWords: Int,
    color: Color,
    onClick: () -> Unit,
    onClickLabel: String,
) {
    val percent = if (totalWords <= 0) 0 else count * 100 / totalWords
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LqRadius.control))
            .clickable(onClickLabel = onClickLabel, onClick = onClick)
            .padding(vertical = LqSpace.xxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LqDot(color = color, size = 8.dp)
        Spacer(Modifier.width(LqSpace.sm))
        Text(
            text = label,
            color = LqColors.text,
            fontSize = LqType.body,
            modifier = Modifier.weight(1f),
        )
        LqAnimatedCount(
            value = count,
            color = LqColors.textStrong,
            fontSize = LqType.body,
            fontWeight = FontWeight.SemiBold,
            pulseSize = DpSize(34.dp, 14.dp),
        )
        Spacer(Modifier.width(LqSpace.md))
        Text(
            text = "$percent%",
            color = LqColors.muted,
            fontSize = LqType.caption,
        )
        Icon(
            imageVector = LqIcons.ChevronRight,
            contentDescription = null,
            tint = LqColors.faint,
            modifier = Modifier.size(15.dp),
        )
    }
}
