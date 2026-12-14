package com.inputa.next.feature.vocabulary

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inputa.next.core.data.Meaning
import com.inputa.next.core.data.VocabCard
import com.inputa.next.core.design.LocalAppLanguage
import com.inputa.next.core.design.LqChip
import com.inputa.next.core.design.LqColors
import com.inputa.next.core.design.LqEmptyState
import com.inputa.next.core.design.LqErrorState
import com.inputa.next.core.design.LqIconButton
import com.inputa.next.core.design.LqIcons
import com.inputa.next.core.design.LqLoading
import com.inputa.next.core.design.LqRadius
import com.inputa.next.core.design.LqSearchField
import com.inputa.next.core.design.LqSpace
import com.inputa.next.core.design.RawText
import com.inputa.next.core.design.Text
import com.inputa.next.core.design.translate
import com.inputa.next.core.util.rememberSpeaker
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.utils.PressFeedbackType

/** 词库列表行高：紧凑且统一，避免释义长短把行撑开。 */
private val VocabRowHeight = 58.dp

/** LingQ 7 词库：搜索、状态筛选、词详情、写回状态、进入复习。 */
@Composable
fun VocabularyScreen(
    onOpenReview: () -> Unit,
    modifier: Modifier = Modifier,
    /** 统计页下钻时带来的筛选条件；null 表示沿用当前筛选。 */
    initialFilter: VocabFilter? = null,
    viewModel: VocabularyViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val cards = viewModel.filtered()
    val speaker = rememberSpeaker(viewModel.language)
    val context = LocalContext.current
    val appLanguage = LocalAppLanguage.current

    LaunchedEffect(Unit) { viewModel.load() }

    LaunchedEffect(initialFilter) {
        if (initialFilter != null) viewModel.setFilter(initialFilter)
    }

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
        topBar = {
            SmallTopAppBar(
                title = appLanguage.translate("Vocabulary"),
                subtitle = appLanguage.translate(
                    state.total?.let { "All $it terms" } ?: "All ${state.cards.size} terms",
                ),
                color = LqColors.bg,
                titleColor = LqColors.textStrong,
                subtitleColor = LqColors.muted,
                actions = {
                    if (state.cards.isNotEmpty()) {
                        ReviewButton(onClick = onOpenReview)
                    }
                },
            )
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                LqSearchField(
                    value = state.query,
                    onValueChange = viewModel::setQuery,
                    placeholder = "Search your vocabulary",
                    onSubmit = {},
                    modifier = Modifier.padding(horizontal = LqSpace.xl, vertical = LqSpace.md),
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(LqSpace.sm),
                    contentPadding = PaddingValues(horizontal = LqSpace.xl),
                ) {
                    items(VocabFilter.entries) { filter ->
                        LqChip(
                            label = filter.label,
                            selected = state.filter == filter,
                            onClick = { viewModel.setFilter(filter) },
                        )
                    }
                }
                Spacer(Modifier.height(LqSpace.md))
                HorizontalDivider(color = LqColors.border, thickness = 0.75.dp)

                Box(modifier = Modifier.weight(1f)) {
                    when {
                        state.loading -> LqLoading(
                            modifier = Modifier.align(Alignment.TopCenter),
                            label = "Loading vocabulary…",
                        )

                        state.error != null && state.cards.isEmpty() -> LqErrorState(
                            message = state.error.orEmpty(),
                            onRetry = viewModel::load,
                            modifier = Modifier.align(Alignment.TopCenter),
                        )

                        cards.isEmpty() -> LqEmptyState(
                            title = if (state.cards.isEmpty()) "No Inputa words yet" else "No matching terms",
                            message = if (state.cards.isEmpty()) {
                                "Tap a blue word in the Reader to save it here."
                            } else {
                                "Try a different filter or search term."
                            },
                            icon = LqIcons.Bookmarked,
                            modifier = Modifier.align(Alignment.TopCenter),
                        )

                        else -> LazyColumn(
                            contentPadding = PaddingValues(
                                start = LqSpace.xl,
                                end = LqSpace.xl,
                                top = LqSpace.sm,
                                bottom = 110.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(LqSpace.xs),
                        ) {
                            items(cards, key = { it.id }) { card ->
                                VocabRow(
                                    card = card,
                                    onSpeak = { speaker.speak(card.term) },
                                    onClick = { viewModel.select(card) },
                                )
                            }
                        }
                    }
                }
            }

            state.selected?.let { card ->
                VocabDetailSheet(
                    card = card,
                    meanings = state.meanings,
                    meaningsLoading = state.meaningsLoading,
                    translationLoading = state.translationLoading,
                    translation = state.translation,
                    onDismiss = viewModel::dismissSelection,
                    onSpeak = { speaker.speak(card.term) },
                    onStatus = viewModel::updateStatus,
                    onDelete = viewModel::deleteSelected,
                )
            }
        }
    }
}

/** 复习入口：顶栏上的实心蓝色胶囊，比原来标题右侧的小标签更醒目。 */
@Composable
private fun ReviewButton(onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.padding(end = LqSpace.md),
        cornerRadius = LqRadius.pill,
        minWidth = 0.dp,
        minHeight = 32.dp,
        colors = ButtonDefaults.buttonColors(
            color = LqColors.blueStrong,
            disabledColor = LqColors.blueStrong,
            contentColor = Color.White,
            disabledContentColor = Color.White,
        ),
        insideMargin = PaddingValues(horizontal = LqSpace.md, vertical = 0.dp),
    ) {
        Icon(LqIcons.Cards, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(LqSpace.xs))
        Text("Review", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun VocabRow(card: VocabCard, onSpeak: () -> Unit, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(VocabRowHeight),
        cornerRadius = LqRadius.control,
        colors = CardDefaults.defaultColors(color = LqColors.surface, contentColor = LqColors.text),
        pressFeedbackType = PressFeedbackType.Sink,
        insideMargin = PaddingValues(horizontal = LqSpace.md),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val tint = levelColor(card.level)
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(LqRadius.chip))
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = when {
                        card.status == 0 -> "✓"
                        card.status == -1 -> "–"
                        else -> card.level?.toString() ?: "–"
                    },
                    color = tint,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.width(LqSpace.md))
            Column(modifier = Modifier.weight(1f)) {
                RawText(
                    text = card.term,
                    color = LqColors.textStrong,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = card.translation?.takeIf { it.isNotBlank() } ?: when (card.status) {
                        0 -> "Known"
                        -1 -> "Ignored"
                        else -> "Inputa level ${card.level ?: "–"}"
                    },
                    color = LqColors.muted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(LqSpace.sm))
            LqIconButton(
                icon = LqIcons.Volume,
                contentDescription = "Pronounce",
                onClick = onSpeak,
                size = 32.dp,
                iconSize = 15.dp,
                tint = LqColors.muted,
                background = LqColors.surfaceHigh,
            )
        }
    }
}

@Composable
private fun VocabDetailSheet(
    card: VocabCard,
    meanings: List<Meaning>,
    meaningsLoading: Boolean,
    translationLoading: Boolean,
    translation: String?,
    onDismiss: () -> Unit,
    onSpeak: () -> Unit,
    onStatus: (Int) -> Unit,
    onDelete: () -> Unit,
) {
    OverlayBottomSheet(
        show = true,
        backgroundColor = LqColors.surface,
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = LqSpace.xl),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RawText(
                    text = card.term,
                    color = LqColors.textStrong,
                    fontSize = 27.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.width(LqSpace.md))
                LqIconButton(
                    icon = LqIcons.Volume,
                    contentDescription = "Pronounce",
                    onClick = onSpeak,
                    size = 34.dp,
                    iconSize = 17.dp,
                    tint = LqColors.blue,
                    background = LqColors.blueSoft,
                )
                Spacer(Modifier.weight(1f))
                LqIconButton(
                    icon = LqIcons.X,
                    contentDescription = "Close",
                    onClick = onDismiss,
                    size = 34.dp,
                    iconSize = 16.dp,
                    tint = LqColors.muted,
                    background = LqColors.surfaceHigh,
                )
            }
            Spacer(Modifier.height(LqSpace.lg))

            val entries = meanings.take(4)
            val machine = translation?.takeIf { it.isNotBlank() }
            when {
                (meaningsLoading || translationLoading) && entries.isEmpty() && machine == null ->
                    SheetNotice(label = "Looking up…", loading = true)

                entries.isEmpty() && machine == null -> SheetNotice(label = "No translation available")

                else -> Column(verticalArrangement = Arrangement.spacedBy(LqSpace.sm)) {
                    entries.forEach { meaning ->
                        MeaningRow(
                            text = meaning.text,
                            locale = meaning.locale?.takeIf { it.isNotBlank() },
                        )
                    }
                    // 译文单独一行，不会被 meanings 的 take(4) 截掉。
                    if (machine != null) {
                        MeaningRow(text = machine, locale = null)
                    }
                }
            }

            Spacer(Modifier.height(LqSpace.lg))
            Text(
                text = "STATUS",
                color = LqColors.faint,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp,
            )
            Spacer(Modifier.height(LqSpace.sm))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(LqSpace.sm),
            ) {
                (1..4).forEach { level ->
                    LevelButton(level, selected = card.status == level) { onStatus(level) }
                }
            }
            Spacer(Modifier.height(LqSpace.sm))
            Row(horizontalArrangement = Arrangement.spacedBy(LqSpace.sm)) {
                LqChip(
                    label = "Known",
                    selected = card.status == 0,
                    onClick = { onStatus(5) },
                    leading = {
                        Icon(
                            LqIcons.Check,
                            contentDescription = null,
                            tint = LqColors.green,
                            modifier = Modifier.size(14.dp),
                        )
                    },
                )
                LqChip(
                    label = "Ignore",
                    selected = card.status == -1,
                    onClick = { onStatus(-1) },
                    leading = {
                        Icon(
                            LqIcons.EyeOff,
                            contentDescription = null,
                            tint = LqColors.muted,
                            modifier = Modifier.size(14.dp),
                        )
                    },
                )
            }
            Spacer(Modifier.height(LqSpace.lg))
            Button(
                onClick = onDelete,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                cornerRadius = LqRadius.control,
                minWidth = 0.dp,
                minHeight = 46.dp,
                colors = ButtonDefaults.buttonColors(
                    color = LqColors.red.copy(alpha = 0.12f),
                    disabledColor = LqColors.red.copy(alpha = 0.12f),
                    contentColor = LqColors.red,
                    disabledContentColor = LqColors.red,
                ),
                insideMargin = PaddingValues(0.dp),
            ) {
                Text("Delete word", color = LqColors.red, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun MeaningRow(text: String, locale: String?) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = LqRadius.control,
        colors = CardDefaults.defaultColors(color = LqColors.bgSoft, contentColor = LqColors.text),
        insideMargin = PaddingValues(horizontal = LqSpace.md, vertical = LqSpace.sm),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (locale != null) {
                Text(
                    text = locale.uppercase(),
                    color = LqColors.faint,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.width(LqSpace.sm))
            }
            RawText(text, color = LqColors.text, fontSize = 14.sp)
        }
    }
}

@Composable
private fun SheetNotice(label: String, loading: Boolean = false) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = LqRadius.control,
        colors = CardDefaults.defaultColors(color = LqColors.bgSoft, contentColor = LqColors.text),
        insideMargin = PaddingValues(horizontal = LqSpace.md, vertical = LqSpace.md),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (loading) {
                CircularProgressIndicator(
                    progress = null,
                    size = 16.dp,
                    strokeWidth = 2.dp,
                    colors = ProgressIndicatorDefaults.progressIndicatorColors(
                        foregroundColor = LqColors.blue,
                        disabledForegroundColor = LqColors.blue,
                        backgroundColor = Color.Transparent,
                    ),
                )
                Spacer(Modifier.width(LqSpace.sm))
            }
            Text(label, color = LqColors.muted, fontSize = 13.sp)
        }
    }
}

/** 1–4 级熟练度按钮：Miuix 圆形 IconButton，选中时底色更实。 */
@Composable
private fun LevelButton(level: Int, selected: Boolean, onClick: () -> Unit) {
    val tint = statusColor(level)
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(40.dp),
        backgroundColor = tint.copy(alpha = if (selected) 0.28f else 0.14f),
        cornerRadius = 20.dp,
        minWidth = 40.dp,
        minHeight = 40.dp,
    ) {
        Text(level.toString(), color = tint, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

private fun statusColor(level: Int): Color = when (level) {
    1, 2 -> LqColors.blue
    3 -> LqColors.yellow
    else -> LqColors.green
}

private fun levelColor(level: Int?): Color = when {
    level == null -> LqColors.faint
    level <= 2 -> LqColors.blue
    level <= 4 -> LqColors.yellow
    else -> LqColors.green
}
