package com.inputa.next.feature.vocabulary

import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inputa.next.core.data.Meaning
import com.inputa.next.core.data.VocabCard
import com.inputa.next.core.design.LocalAppLanguage
import com.inputa.next.core.design.LqColors
import com.inputa.next.core.design.LqEmptyState
import com.inputa.next.core.design.LqErrorState
import com.inputa.next.core.design.LqIconButton
import com.inputa.next.core.design.LqIcons
import com.inputa.next.core.design.LqLoading
import com.inputa.next.core.design.LqQuietRailItem
import com.inputa.next.core.design.LqQuietSearchField
import com.inputa.next.core.design.LqQuietTopBar
import com.inputa.next.core.design.LqRadius
import com.inputa.next.core.design.LqSpace
import com.inputa.next.core.design.LqType
import com.inputa.next.core.design.RawText
import com.inputa.next.core.design.Text
import com.inputa.next.core.design.localized
import com.inputa.next.core.design.translate
import com.inputa.next.core.util.rememberSpeaker
import kotlinx.coroutines.flow.first
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.utils.PressFeedbackType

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
            LqQuietTopBar(
                title = "Vocabulary",
                subtitle = state.total?.let { "All $it terms" } ?: "All ${state.cards.size} terms",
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
                // Quiet Library 搜索框：全宽 14dp 圆角柔和面，整块可点聚焦，聚焦才有蓝边与返回拦截。
                LqQuietSearchField(
                    value = state.query,
                    onValueChange = viewModel::setQuery,
                    placeholder = "Search your vocabulary",
                    onSubmit = {},
                    modifier = Modifier.padding(horizontal = LqSpace.xl),
                )
                Spacer(Modifier.height(LqSpace.md))

                // 裸文字刻度轨：All / Inputa / Known / Ignored，选中 = 蓝字 + 短蓝线。
                VocabFilterRail(
                    selected = state.filter,
                    onFilter = viewModel::setFilter,
                )

                Spacer(Modifier.height(LqSpace.md))

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        state.loading -> LqLoading(label = "Loading vocabulary…")

                        state.error != null && state.cards.isEmpty() -> LqErrorState(
                            message = state.error.orEmpty(),
                            onRetry = viewModel::load,
                        )

                        cards.isEmpty() -> LqEmptyState(
                            title = if (state.cards.isEmpty()) "No Inputa words yet" else "No matching terms",
                            message = if (state.cards.isEmpty()) {
                                "Tap a blue word in the Reader to save it here."
                            } else {
                                "Try a different filter or search term."
                            },
                            icon = LqIcons.Bookmarked,
                            actionHeight = 48.dp,
                        )

                        else -> LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = LqSpace.xl,
                                end = LqSpace.xl,
                                top = LqSpace.xs,
                                bottom = 120.dp,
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

/**
 * 复习入口：与 Explore 顶栏工具同一套透明 48dp 触感，但保留可见的 Cards 图标 + Review 文字，
 * 不改成纯图标按钮；按下才有 surfaceHigh 圆底与 0.94 缩放。
 */
@Composable
private fun ReviewButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val haptics = LocalHapticFeedback.current
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = tween(100),
        label = "reviewScale",
    )
    val background by animateColorAsState(
        targetValue = if (pressed) LqColors.surfaceHigh else Color.Transparent,
        animationSpec = tween(100),
        label = "reviewBackground",
    )
    Row(
        modifier = modifier
            .widthIn(min = 48.dp)
            .heightIn(min = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(LqRadius.pill))
            .background(background)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onClick()
                },
            )
            .padding(horizontal = LqSpace.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(LqIcons.Cards, contentDescription = null, tint = LqColors.blue, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(LqSpace.sm))
        Text("Review", color = LqColors.blue, fontSize = LqType.body, fontWeight = FontWeight.SemiBold)
    }
}

/**
 * 状态筛选轨：VocabFilter.entries 原顺序渲染成裸文字刻度。
 *
 * 选中项被外部改变（例如统计页下钻的 initialFilter）、视口宽度或字体缩放变化时，
 * 若选中项没有完整可见就滚动到它；用户普通横滑不改变这些 key，不会被拽回。
 */
@Composable
private fun VocabFilterRail(
    selected: VocabFilter,
    onFilter: (VocabFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    val options = remember { VocabFilter.entries }
    val listState = rememberLazyListState()
    val selectedIndex = options.indexOf(selected)
    val fontScale = LocalDensity.current.fontScale

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val viewportWidth = maxWidth
        LaunchedEffect(selected, viewportWidth, fontScale) {
            if (selectedIndex < 0) return@LaunchedEffect
            if (listState.layoutInfo.visibleItemsInfo.isEmpty()) {
                snapshotFlow { listState.layoutInfo.visibleItemsInfo.isNotEmpty() }.first { it }
            }
            val info = listState.layoutInfo
            val item = info.visibleItemsInfo.firstOrNull { it.index == selectedIndex }
            val fullyVisible = item != null &&
                item.offset >= 0 &&
                item.offset + item.size <= info.viewportSize.width
            if (!fullyVisible) listState.animateScrollToItem(selectedIndex)
        }
        Box(modifier = Modifier.fillMaxWidth()) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup(),
                state = listState,
                horizontalArrangement = Arrangement.spacedBy(LqSpace.xs),
                contentPadding = PaddingValues(horizontal = LqSpace.xl),
            ) {
                items(options, key = { it.name }) { filter ->
                    LqQuietRailItem(
                        label = filter.label,
                        selected = filter == selected,
                        onClick = { onFilter(filter) },
                        modifier = Modifier.widthIn(min = 56.dp),
                    )
                }
            }
            ScrollEdgeFade(listState)
        }
    }
}

/** 右缘 24dp 功能淡出：只在还能继续右滑时出现，不作为触摸/语义节点。 */
@Composable
private fun BoxScope.ScrollEdgeFade(listState: LazyListState) {
    if (!listState.canScrollForward) return
    Box(
        modifier = Modifier.matchParentSize(),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Box(
            modifier = Modifier
                .width(24.dp)
                .fillMaxHeight()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, LqColors.bg),
                    ),
                ),
        )
    }
}

/**
 * 词条行：Miuix Card 承载的 Quiet Library 静面，20dp 圆角 bgSoft，最小 52dp 内容高。
 * 行点击打开详情；右侧发音按钮透明底、48dp 命中，不触发行的点击。
 */
@Composable
private fun VocabRow(card: VocabCard, onSpeak: () -> Unit, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = LqRadius.card,
        colors = CardDefaults.defaultColors(color = LqColors.bgSoft, contentColor = LqColors.text),
        pressFeedbackType = PressFeedbackType.Sink,
        insideMargin = PaddingValues(horizontal = LqSpace.md, vertical = LqSpace.sm),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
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
                    fontSize = LqType.bodyLarge,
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
                    fontSize = LqType.caption,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(LqSpace.sm))
            LqIconButton(
                icon = LqIcons.Volume,
                contentDescription = localized("Pronounce"),
                onClick = onSpeak,
                size = 48.dp,
                iconSize = 18.dp,
                tint = LqColors.muted,
                background = Color.Transparent,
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
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(LqSpace.md))
                LqIconButton(
                    icon = LqIcons.Volume,
                    contentDescription = localized("Pronounce"),
                    onClick = onSpeak,
                    size = 48.dp,
                    iconSize = 20.dp,
                    tint = LqColors.blue,
                    background = LqColors.blueSoft,
                )
                Spacer(Modifier.width(LqSpace.sm))
                LqIconButton(
                    icon = LqIcons.X,
                    contentDescription = localized("Close"),
                    onClick = onDismiss,
                    size = 48.dp,
                    iconSize = 18.dp,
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
                StatusPillButton(
                    label = "Known",
                    icon = LqIcons.Check,
                    selected = card.status == 0,
                    tint = LqColors.green,
                    onClick = { onStatus(5) },
                )
                StatusPillButton(
                    label = "Ignore",
                    icon = LqIcons.EyeOff,
                    selected = card.status == -1,
                    tint = LqColors.muted,
                    onClick = { onStatus(-1) },
                )
            }
            Spacer(Modifier.height(LqSpace.lg))
            Button(
                onClick = onDelete,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                cornerRadius = LqRadius.control,
                minWidth = 0.dp,
                minHeight = 48.dp,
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

/** Known / Ignore：Miuix Button 承载的 48dp 药丸，选中 = blueSoft 软底 + 蓝字。 */
@Composable
private fun StatusPillButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    tint: Color,
    onClick: () -> Unit,
) {
    val background = if (selected) LqColors.blueSoft else LqColors.surfaceHigh
    Button(
        onClick = onClick,
        modifier = Modifier.height(48.dp),
        cornerRadius = LqRadius.pill,
        minWidth = 48.dp,
        minHeight = 48.dp,
        colors = ButtonDefaults.buttonColors(
            color = background,
            disabledColor = background,
            contentColor = if (selected) LqColors.blue else LqColors.text,
            disabledContentColor = LqColors.faint,
        ),
        insideMargin = PaddingValues(horizontal = LqSpace.lg, vertical = 0.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(LqSpace.xs))
        Text(label, color = if (selected) LqColors.blue else LqColors.text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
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

/** 1–4 级熟练度按钮：Miuix 圆形 IconButton，48dp 命中，选中时底色更实。 */
@Composable
private fun LevelButton(level: Int, selected: Boolean, onClick: () -> Unit) {
    val tint = statusColor(level)
    val uiLanguage = LocalAppLanguage.current
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(48.dp)
            .semantics {
                contentDescription = uiLanguage.translate("Level $level")
                this.selected = selected
            },
        backgroundColor = tint.copy(alpha = if (selected) 0.28f else 0.14f),
        cornerRadius = 24.dp,
        minWidth = 48.dp,
        minHeight = 48.dp,
    ) {
        Text(
            level.toString(),
            color = tint,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.clearAndSetSemantics {},
        )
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
