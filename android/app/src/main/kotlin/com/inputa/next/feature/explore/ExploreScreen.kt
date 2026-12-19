package com.inputa.next.feature.explore

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inputa.next.core.data.ExploreProvider
import com.inputa.next.core.data.LessonSort
import com.inputa.next.core.data.sortWouldChange
import com.inputa.next.core.data.LessonSummary
import com.inputa.next.core.data.ShelfSection
import com.inputa.next.core.design.DurationLabel
import com.inputa.next.core.design.LocalAppLanguage
import com.inputa.next.core.design.LqChip
import com.inputa.next.core.design.LqColors
import com.inputa.next.core.design.LqDot
import com.inputa.next.core.design.LqEmptyState
import com.inputa.next.core.design.LqErrorState
import com.inputa.next.core.design.LqIcons
import com.inputa.next.core.design.LqLevelBadge
import com.inputa.next.core.design.LqLoading
import com.inputa.next.core.design.LqRadius
import com.inputa.next.core.design.LqSearchField
import com.inputa.next.core.design.LqSectionHeader
import com.inputa.next.core.design.LqSpace
import com.inputa.next.core.design.LqType
import com.inputa.next.core.design.RawText
import com.inputa.next.core.design.RemoteImage
import com.inputa.next.core.design.Text
import com.inputa.next.core.design.translate
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.basic.ArrowUpDown

/** 资料库：搜索 + 等级/来源筛选 + 书架卡片；有关键词或来源筛选时切换成结果网格。 */
@Composable
fun ExploreScreen(
    onOpenLesson: (LessonSummary) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ExploreViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val lessonSort by viewModel.lessonSort.collectAsStateWithLifecycle()
    var expandedSections by remember(state.shelves) { mutableStateOf(emptySet<String>()) }
    val uiLanguage = LocalAppLanguage.current

    // ViewModel 只在筛选条件仍然匹配时才把结果写回状态，所以换筛选后必须自己清掉旧结果：
    // loadedFilter 记住「当前展示的数据属于哪组筛选」，和现在的筛选不一致时只显示加载占位，
    // 否则用户会先看到上一个等级/来源的课程。
    val filter = ExploreFilter(state.query, state.level, state.providerId)
    var loadedFilter by remember { mutableStateOf(filter) }
    LaunchedEffect(state.loading) {
        if (!state.loading) loadedFilter = filter
    }
    val swappingFilter = loadedFilter != filter

    LaunchedEffect(Unit) { viewModel.refresh() }

    val shelvesMode = state.showingShelves
    val hasContent = if (shelvesMode) state.shelves.isNotEmpty() else state.lessons.isNotEmpty()
    val loadingLabel = if (shelvesMode) "Loading library…" else "Searching…"

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = LqColors.bg,
        topBar = {
            SmallTopAppBar(
                title = uiLanguage.translate("Explore"),
                color = LqColors.bg,
                titleColor = LqColors.textStrong,
                actions = {
                    IconButton(
                        onClick = viewModel::refresh,
                        backgroundColor = Color.Transparent,
                        cornerRadius = 20.dp,
                        minWidth = 40.dp,
                        minHeight = 40.dp,
                    ) {
                        Icon(
                            LqIcons.Refresh,
                            contentDescription = "Refresh",
                            tint = LqColors.text,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            LqSearchField(
                value = state.query,
                onValueChange = viewModel::setQuery,
                placeholder = "What interests you?",
                onSubmit = viewModel::refresh,
                modifier = Modifier.padding(horizontal = LqSpace.xl),
            )
            Spacer(Modifier.height(LqSpace.md))

            // 等级筛选：自定义轻量分段控件把 All + 1–6 一次摊开，深色底上不铺整排灰色托盘。
            LevelFilterRow(level = state.level, onLevel = viewModel::setLevel)

            Spacer(Modifier.height(LqSpace.md))

            // 来源筛选独占一整行：横向滚动只在自身区域内进行，不再被右侧排序控件挤压或遮挡。
            SourceFilterRow(
                providers = state.providers,
                providerId = state.providerId,
                onProvider = viewModel::setProvider,
            )

            Spacer(Modifier.height(LqSpace.xxs))

            // 排序移到来源行下方的独立一行并靠右：布局上与滚动胶囊隔离，方向与禁用态都清楚。
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = LqSpace.xl),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SortToggle(
                    ascending = lessonSort == LessonSort.Ascending,
                    sortable = state.lessons.sortWouldChange() ||
                        state.shelves.any { it.lessons.sortWouldChange() },
                    onClick = viewModel::toggleLessonSort,
                )
            }

            Spacer(Modifier.height(LqSpace.xs))
            HorizontalDivider(color = LqColors.border, thickness = 0.75.dp)

            PullToRefresh(
                isRefreshing = state.loading && !swappingFilter && hasContent,
                onRefresh = viewModel::refresh,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                color = LqColors.muted,
                refreshTexts = listOf(
                    "Pull to refresh",
                    "Release to refresh",
                    "Refreshing…",
                    "Done",
                ).map(uiLanguage::translate),
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    when {
                        // 筛选刚改过：旧结果一律不显示，等新结果回来。
                        swappingFilter -> LqLoading(label = loadingLabel)

                        state.loading && !hasContent -> LqLoading(label = loadingLabel)

                        state.error != null && !hasContent -> LqErrorState(
                            message = state.error.orEmpty(),
                            onRetry = viewModel::refresh,
                        )

                        shelvesMode && !hasContent -> LqEmptyState(
                            title = "We could not find any lessons!",
                            message = "Try another level or keyword.",
                            icon = LqIcons.BookOpen,
                            actionLabel = "Retry",
                            onAction = viewModel::refresh,
                        )

                        !shelvesMode && !hasContent -> LqEmptyState(
                            title = "No results",
                            message = if (state.providerId != null) {
                                "No lessons from this source yet. Try another source or level."
                            } else {
                                "Try another keyword or choose a different level."
                            },
                            icon = LqIcons.Search,
                        )

                        shelvesMode -> ShelvesContent(
                            shelves = state.shelves,
                            expanded = expandedSections,
                            onToggleSection = { title ->
                                expandedSections = if (title in expandedSections) {
                                    expandedSections - title
                                } else {
                                    expandedSections + title
                                }
                            },
                            onOpenLesson = onOpenLesson,
                        )

                        else -> ResultsContent(lessons = state.lessons, onOpenLesson = onOpenLesson)
                    }
                }
            }
        }
    }
}

/**
 * 等级分段控件：All + 1–6 一次摊开。
 *
 * 不用整块托盘底色，每一项都是等宽、36dp 高的独立药丸：选中项用高对比浅色实心，
 * 与来源胶囊的选中语言一致；未选中项只留细描边和低调文字。等宽 + weight 让窄屏
 * （约 320dp）下 7 项也能一行排开，不换行、不挤压文字。
 */
@Composable
private fun LevelFilterRow(level: Int?, onLevel: (Int?) -> Unit) {
    val options = remember { listOf<Int?>(null, 1, 2, 3, 4, 5, 6) }
    val selectedLevel = level?.coerceIn(1, 6)
    val shape = RoundedCornerShape(LqRadius.pill)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = LqSpace.xl),
        horizontalArrangement = Arrangement.spacedBy(LqSpace.xs),
    ) {
        options.forEach { option ->
            val selected = option == selectedLevel
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp)
                    .clip(shape)
                    .background(if (selected) LqColors.textStrong else Color.Transparent)
                    .border(
                        width = 1.dp,
                        color = if (selected) Color.Transparent else LqColors.border,
                        shape = shape,
                    )
                    .selectable(
                        selected = selected,
                        role = Role.Tab,
                        onClick = { onLevel(option) },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = option?.toString() ?: "All",
                    color = if (selected) LqColors.bg else LqColors.muted,
                    fontSize = LqType.caption,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

/** 来源胶囊横向列表：独占一整行，可以滚到末尾，不再给右侧排序控件让位。 */
@Composable
private fun SourceFilterRow(
    providers: List<ExploreProvider>,
    providerId: String?,
    onProvider: (String?) -> Unit,
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(LqSpace.sm),
        contentPadding = PaddingValues(horizontal = LqSpace.xl),
    ) {
        item(key = "all") {
            LqChip(
                label = "All resources",
                selected = providerId == null,
                onClick = { onProvider(null) },
            )
        }
        items(providers, key = { it.id }) { provider ->
            LqChip(
                label = provider.title,
                selected = providerId == provider.id,
                onClick = { onProvider(provider.id) },
            )
        }
    }
}

/**
 * 排序开关：显示「课程编号：1→9 / 9→1」。
 *
 * 排序只对带编号的课程生效，所以当前结果里没有两门以上带序号的课程时置灰，
 * 让「按了没反应」变成「这里本来就没有可排序的内容」。
 *
 * 外观是低存在感的幽灵按钮：可用时是细描边药丸 + 品牌蓝箭头，禁用时去掉描边并整体降到 faint。
 */
@Composable
private fun SortToggle(
    ascending: Boolean,
    sortable: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = if (ascending) "1→9" else "9→1"
    val shape = RoundedCornerShape(LqRadius.pill)
    Row(
        modifier = modifier
            .height(34.dp)
            .clip(shape)
            .border(
                width = 1.dp,
                color = if (sortable) LqColors.border else Color.Transparent,
                shape = shape,
            )
            .clickable(
                enabled = sortable,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = LqSpace.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            MiuixIcons.Basic.ArrowUpDown,
            contentDescription = null,
            tint = if (sortable) LqColors.blue else LqColors.faint,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(LqSpace.xs))
        Text(
            text = label,
            color = if (sortable) LqColors.text else LqColors.faint,
            fontSize = LqType.caption,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun ShelvesContent(
    shelves: List<ShelfSection>,
    expanded: Set<String>,
    onToggleSection: (String) -> Unit,
    onOpenLesson: (LessonSummary) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = LqSpace.xl,
            end = LqSpace.xl,
            top = LqSpace.md,
            bottom = 120.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(LqSpace.md),
    ) {
        items(shelves, key = { it.title }) { shelf ->
            ShelfCard(
                shelf = shelf,
                expanded = shelf.title in expanded,
                onToggle = { onToggleSection(shelf.title) },
                onOpenLesson = onOpenLesson,
            )
        }
    }
}

/** 一个书架＝一张卡片，标题和课程网格待在同一块底色里，便于整组扫读。 */
@Composable
private fun ShelfCard(
    shelf: ShelfSection,
    expanded: Boolean,
    onToggle: () -> Unit,
    onOpenLesson: (LessonSummary) -> Unit,
) {
    val visible = if (expanded) shelf.lessons else shelf.lessons.take(SECTION_PREVIEW)
    val collapsible = shelf.lessons.size > SECTION_PREVIEW
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = LqRadius.card,
        colors = CardDefaults.defaultColors(
            color = LqColors.bgSoft,
            contentColor = LqColors.text,
        ),
        insideMargin = PaddingValues(LqSpace.md),
    ) {
        LqSectionHeader(
            title = shelf.title,
            action = when {
                !collapsible -> null
                expanded -> "Show less"
                else -> "See all"
            },
            onAction = if (collapsible) onToggle else null,
        )
        Spacer(Modifier.height(LqSpace.md))
        LessonCardGrid(lessons = visible, onOpenLesson = onOpenLesson)
    }
}

@Composable
private fun ResultsContent(
    lessons: List<LessonSummary>,
    onOpenLesson: (LessonSummary) -> Unit,
) {
    // 网格按课程 id 做 key：切换排序后同一门课只是换位置，卡片不会被销毁重建，
    // 封面也就不会因为 item 重建而闪回占位色（之前手动 chunked 成行时行 key 会变）。
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = LqSpace.xl,
            end = LqSpace.xl,
            top = LqSpace.xs,
            bottom = 120.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(LqSpace.md),
        horizontalArrangement = Arrangement.spacedBy(LqSpace.sm),
    ) {
        item(key = "count", span = { GridItemSpan(maxLineSpan) }) {
            Text(
                text = "${lessons.size} lessons",
                color = LqColors.faint,
                fontSize = LqType.caption,
                modifier = Modifier.padding(vertical = LqSpace.xs),
            )
        }
        gridItems(lessons, key = { it.id }) { lesson ->
            ExploreLessonCard(
                lesson = lesson,
                onClick = { onOpenLesson(lesson) },
            )
        }
    }
}

@Composable
private fun LessonCardGrid(
    lessons: List<LessonSummary>,
    onOpenLesson: (LessonSummary) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(LqSpace.md)) {
        lessons.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(LqSpace.sm)) {
                row.forEach { lesson ->
                    ExploreLessonCard(
                        lesson = lesson,
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenLesson(lesson) },
                    )
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ExploreLessonCard(
    lesson: LessonSummary,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Column(
        modifier = modifier
            .graphicsLayer { alpha = if (pressed) 0.86f else 1f }
            .clip(RoundedCornerShape(LqRadius.card))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .clip(RoundedCornerShape(LqRadius.card)),
        ) {
            RemoteImage(
                url = lesson.imageUrl,
                title = lesson.title,
                level = lesson.level,
                modifier = Modifier.fillMaxSize(),
            )
            LqLevelBadge(
                level = lesson.level,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
                compact = true,
            )
            if (lesson.durationSec != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(alpha = 0.62f))
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = "${(lesson.durationSec / 60).coerceAtLeast(1)}m",
                        color = Color.White,
                        fontSize = 9.sp,
                    )
                }
            }
        }
        Spacer(Modifier.height(LqSpace.sm))
        RawText(
            text = lesson.title,
            color = LqColors.text,
            fontSize = LqType.body,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.heightIn(min = 36.dp),
        )
        if (!lesson.collectionTitle.isNullOrBlank()) {
            Spacer(Modifier.height(2.dp))
            RawText(
                text = lesson.collectionTitle.orEmpty(),
                color = LqColors.muted,
                fontSize = LqType.label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // 等级只在封面右上角保留唯一一枚徽章，底部元信息只展示 new 数量与时长；
        // 两者都缺失时整行（连同上方间距）不渲染，避免留下空行或多余间距。
        val newWordsCount = lesson.newWordsCount
        val durationSec = lesson.durationSec
        if (newWordsCount != null || durationSec != null) {
            Spacer(Modifier.height(LqSpace.xs))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (newWordsCount != null) {
                    LqDot(LqColors.blue, 5.dp)
                    Spacer(Modifier.width(3.dp))
                    Text("$newWordsCount new", color = LqColors.muted, fontSize = LqType.micro, maxLines = 1)
                }
                if (durationSec != null) {
                    if (newWordsCount != null) Spacer(Modifier.width(LqSpace.xs))
                    Icon(
                        LqIcons.Clock,
                        contentDescription = null,
                        tint = LqColors.faint,
                        modifier = Modifier.size(10.dp),
                    )
                    Spacer(Modifier.width(2.dp))
                    DurationLabel(durationSec, Modifier)
                }
            }
        }
    }
}

/** 当前展示的数据属于哪一组筛选条件。 */
private data class ExploreFilter(
    val query: String,
    val level: Int?,
    val providerId: String?,
)

private const val SECTION_PREVIEW = 4
