package com.inputa.next.feature.explore

import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.runtime.derivedStateOf
import com.inputa.next.core.design.LqLoading
import com.inputa.next.core.design.localized
import com.inputa.next.core.design.SearchPageScaffold
import com.inputa.next.core.design.headerOffset
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.inputa.next.core.design.PageHeader
import com.inputa.next.core.design.PageScaffold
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inputa.next.core.data.ExploreProvider
import com.inputa.next.core.data.LessonSummary
import com.inputa.next.core.data.lessonLevelLabel
import com.inputa.next.core.design.AppLanguage
import com.inputa.next.core.design.DurationLabel
import com.inputa.next.core.design.LocalAppLanguage
import com.inputa.next.core.design.LqColors
import com.inputa.next.core.design.LqEmptyState
import com.inputa.next.core.design.LqErrorState
import com.inputa.next.core.design.LqIcons
import com.inputa.next.core.design.LessonKind
import com.inputa.next.core.design.LessonCounts
import com.inputa.next.core.design.LqLevelBadge
import com.inputa.next.core.design.LqShimmerBox
import com.inputa.next.core.design.LqRadius
import com.inputa.next.core.design.LqSectionHeader
import com.inputa.next.core.design.LqSpace
import com.inputa.next.core.design.LqType
import com.inputa.next.core.design.RawText
import com.inputa.next.core.design.RemoteImage
import com.inputa.next.core.design.Text
import com.inputa.next.core.design.translate
import kotlinx.coroutines.flow.first
import top.yukonga.miuix.kmp.basic.PullToRefresh

/** 资料库：搜索 + 等级/来源筛选 + 分组课程网格；有关键词或来源筛选时切换成结果网格。 */
@Composable
fun ExploreScreen(
    onOpenShelf: () -> Unit,
    onOpenLesson: (LessonSummary) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ExploreViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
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

    LaunchedEffect(Unit) { viewModel.onEnterExplore() }

    val shelvesMode = state.showingShelves
    val hasContent = state.lessons.isNotEmpty() || (shelvesMode && state.shelves.isNotEmpty())

    val shelfState = rememberLazyGridState()
    val resultState = rememberLazyGridState()
    val activeGrid = if (shelvesMode) shelfState else resultState
    LaunchedEffect(filter) {
        if (swappingFilter) activeGrid.requestScrollToItem(0)
    }
    SearchPageScaffold(
        modifier = modifier,
        scrollOffset = activeGrid.headerOffset(),
        query = state.query,
        placeholder = "What interests you?",
        onQuery = viewModel::setQuery,
        onSubmit = viewModel::refresh,
        topBar = { PageHeader(title = uiLanguage.translate("Explore")) },
        filters = {
            LevelRail(level = state.level, onLevel = viewModel::setLevel, uiLanguage = uiLanguage)
            SourceRail(providers = state.providers, providerId = state.providerId, onProvider = viewModel::setProvider)
        },
    ) { top ->
        PullToRefresh(
            isRefreshing = state.loading && !swappingFilter && hasContent,
            onRefresh = viewModel::refresh,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = top),
            color = LqColors.blue,
            refreshTexts = remember(uiLanguage) {
                listOf(
                    "Pull to refresh",
                    "Release to refresh",
                    "Refreshing…",
                    "Done",
                ).map(uiLanguage::translate)
            },
            refreshTextStyle = TextStyle(
                fontSize = LqType.caption,
                fontWeight = FontWeight.Medium,
                color = LqColors.muted,
            ),
        ) {
            val showingCourses = hasContent && !swappingFilter
            Box(
                modifier = Modifier.fillMaxSize().padding(top = if (showingCourses) 0.dp else top),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    // 筛选刚改过：旧结果一律不显示，等新结果回来。
                    swappingFilter || (state.loading && !hasContent) -> ExploreSkeleton(shelvesMode)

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

                    else -> LessonGrid(activeGrid, top) {
                        if (shelvesMode) {
                            if (state.lessons.isNotEmpty()) {
                                shelfHeader("all", "All courses") {
                                    viewModel.openShelf(null)
                                    onOpenShelf()
                                }
                                lessonCards("all", state.lessons, onOpenLesson)
                            }
                            state.shelves.forEach { shelf ->
                                val key = "topic:" + shelf.title
                                shelfHeader(key, shelf.title) {
                                    viewModel.openShelf(shelf)
                                    onOpenShelf()
                                }
                                lessonCards(key, shelf.lessons.take(SECTION_PREVIEW), onOpenLesson)
                            }
                        } else {
                            item(key = "count", span = { GridItemSpan(maxLineSpan) }) {
                                Text(
                                    text = "${state.lessons.size} lessons",
                                    color = LqColors.faint,
                                    fontSize = LqType.caption,
                                    modifier = Modifier.padding(vertical = LqSpace.xs),
                                )
                            }
                            lessonCards("results", state.lessons, onOpenLesson)
                        }
                    }
                }
            }
        }
    }
}

/**
 * 等级刻度轨：All + 1–6 裸文字，无边框、无托盘、无白底。
 *
 * 常规宽度 7 格均分（每格 ≥48dp，不滚动）；窄屏每格固定 48dp 横向滚动；大字体（≥1.25×）
 * 每格随文字变宽再横向滚动。选中项 = 蓝字 + 2×16dp 短蓝线。等级来自外部变化且当前
 * 选中项不可见时才滚动到它，用户自己横滑不会被拉回。
 */
@Composable
private fun LevelRail(
    level: Int?,
    onLevel: (Int?) -> Unit,
    uiLanguage: AppLanguage,
    modifier: Modifier = Modifier,
) {
    val options = remember { listOf<Int?>(null, 1, 2, 3, 4, 5, 6) }
    val selectedLevel = level?.coerceIn(1, 6)
    val fontScale = LocalDensity.current.fontScale
    val listState = rememberLazyListState()

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val cellWidth = (maxWidth - LqSpace.sm * 2) / 7
        val largeText = fontScale >= 1.25f
        val fitted = !largeText && cellWidth >= 48.dp

        LaunchedEffect(selectedLevel, fitted) {
            if (fitted) return@LaunchedEffect
            val index = options.indexOf(selectedLevel)
            if (index < 0) return@LaunchedEffect
            // 首次组合时布局信息可能还没就绪：等一帧拿到真实可见范围，避免把本已可见的选中项误判成屏外。
            if (listState.layoutInfo.visibleItemsInfo.isEmpty()) {
                snapshotFlow { listState.layoutInfo.visibleItemsInfo.isNotEmpty() }.first { it }
            }
            val info = listState.layoutInfo
            val item = info.visibleItemsInfo.firstOrNull { it.index == index }
            // 用列表自身视口（0..viewportSize.width）判断：viewportStart/EndOffset 含 contentPadding，
            // 会把屏外但落在 padding 里的项误判成「完全可见」，窄屏/大字体下漏掉自动定位。
            val fullyVisible = item != null &&
                item.offset >= 0 &&
                item.offset + item.size <= info.viewportSize.width
            if (!fullyVisible) listState.animateScrollToItem(index)
        }

        if (fitted) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = LqSpace.sm)
                    .selectableGroup(),
            ) {
                options.forEach { option ->
                    LevelCell(
                        option = option,
                        selected = option == selectedLevel,
                        onClick = { onLevel(option) },
                        uiLanguage = uiLanguage,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxWidth()) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectableGroup(),
                    state = listState,
                    contentPadding = PaddingValues(horizontal = LqSpace.sm),
                ) {
                    items(options, key = { it ?: -1 }) { option ->
                        LevelCell(
                            option = option,
                            selected = option == selectedLevel,
                            onClick = { onLevel(option) },
                            uiLanguage = uiLanguage,
                            modifier = if (largeText) {
                                Modifier.widthIn(min = 48.dp)
                            } else {
                                Modifier.width(48.dp)
                            },
                            labelPadding = if (largeText) 12.dp else 0.dp,
                        )
                    }
                }
                ScrollEdgeFade(listState = listState)
            }
        }
    }
}

/** 单个等级刻度格：外层 ≥48dp 命中，内层 32dp 临时按压底，底部居中 2×16dp 选中线。 */
@Composable
private fun LevelCell(
    option: Int?,
    selected: Boolean,
    onClick: () -> Unit,
    uiLanguage: AppLanguage,
    modifier: Modifier = Modifier,
    labelPadding: Dp = 0.dp,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val haptics = LocalHapticFeedback.current
    val textColor by animateColorAsState(
        targetValue = if (selected) LqColors.blue else LqColors.muted,
        animationSpec = tween(170),
        label = "levelText",
    )
    val indicatorColor by animateColorAsState(
        targetValue = if (selected) LqColors.blue else Color.Transparent,
        animationSpec = tween(170),
        label = "levelIndicator",
    )
    val pressBackground by animateColorAsState(
        targetValue = if (pressed) LqColors.surfaceHigh.copy(alpha = 0.7f) else Color.Transparent,
        animationSpec = tween(100),
        label = "levelPress",
    )

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .selectable(
                selected = selected,
                interactionSource = interaction,
                indication = null,
                role = Role.RadioButton,
                onClick = {
                    if (!selected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onClick()
                },
            )
            .semantics { contentDescription = uiLanguage.translate(lessonLevelLabel(option)) },
        contentAlignment = Alignment.Center,
    ) {
        // 可见文字（All / 1…6）不参与语义，由外层的完整等级名替代，避免 "1, Beginner 1" 重复朗读。
        Column(
            modifier = Modifier
                .padding(horizontal = labelPadding)
                .padding(top = 2.dp, bottom = 6.dp)
                .clearAndSetSemantics {},
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .widthIn(min = 40.dp)
                    .heightIn(min = 32.dp)
                    .clip(RoundedCornerShape(LqRadius.chip))
                    .background(pressBackground)
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = option?.toString() ?: "All",
                    color = textColor,
                    fontSize = LqType.body,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            Spacer(Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .width(16.dp)
                    .height(2.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(indicatorColor),
            )
        }
    }
}

/** 来源横滑：独占整行、无轨道底；未选是裸文字，只有选中项有 blueSoft r10 软底 + 蓝字。 */
@Composable
private fun SourceRail(
    providers: List<ExploreProvider>,
    providerId: String?,
    onProvider: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    // 列表项：0 是 All resources，providers 从 1 开始；providerId 还不在列表里时为 -1（不定位）。
    val selectedIndex = if (providerId == null) {
        0
    } else {
        providers.indexOfFirst { it.id == providerId }.let { if (it >= 0) it + 1 else -1 }
    }
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val viewportWidth = maxWidth
        // 只在选中来源变化、providers 更新或视口宽度变化（旋转/字体缩放）时检查一次：
        // 若选中项已完全滚出屏外就 animateScrollToItem 拉回；用户普通手滑不改这些 key，不会被拽回。
        LaunchedEffect(providerId, providers, viewportWidth) {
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
                contentPadding = PaddingValues(horizontal = LqSpace.sm),
            ) {
                item(key = "all") {
                    SourceTab(
                        label = "All resources",
                        selected = providerId == null,
                        onClick = { onProvider(null) },
                    )
                }
                items(providers, key = { it.id }) { provider ->
                    SourceTab(
                        label = provider.title,
                        selected = providerId == provider.id,
                        onClick = { onProvider(provider.id) },
                        rawLabel = true,
                    )
                }
            }
            // 仅当右侧还有内容可滚时，在右缘叠一条 24dp 的透明→面板底色淡出，不作为触摸/语义节点。
            ScrollEdgeFade(listState = listState)
        }
    }
}

/** 单个来源项：外层 ≥48dp 命中，内部 36dp 高的圆角软底；未选透明无描边。 */
@Composable
private fun SourceTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    rawLabel: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val haptics = LocalHapticFeedback.current
    val shape = RoundedCornerShape(LqRadius.chip)
    val background by animateColorAsState(
        targetValue = when {
            selected -> LqColors.blueSoft
            pressed -> LqColors.surfaceHigh.copy(alpha = 0.7f)
            else -> Color.Transparent
        },
        animationSpec = tween(160),
        label = "sourceTabBackground",
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) LqColors.blue else LqColors.muted,
        animationSpec = tween(160),
        label = "sourceTabText",
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed && selected) 0.98f else 1f,
        animationSpec = tween(100),
        label = "sourceTabScale",
    )

    Box(
        modifier = modifier
            .widthIn(min = 48.dp)
            .heightIn(min = 48.dp)
            .selectable(
                selected = selected,
                interactionSource = interaction,
                indication = null,
                role = Role.RadioButton,
                onClick = {
                    if (!selected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onClick()
                },
            )
            .padding(vertical = LqSpace.sm),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .widthIn(min = 48.dp)
                .heightIn(min = 36.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(shape)
                .background(background)
                .padding(horizontal = LqSpace.lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // "All resources" 走本地化 Text；provider 专名走 RawText，保持原名不被翻译。
            if (rawLabel) {
                RawText(
                    text = label,
                    color = textColor,
                    fontSize = LqType.body,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                )
            } else {
                Text(
                    text = label,
                    color = textColor,
                    fontSize = LqType.body,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

/**
 * 右缘 24dp 功能淡出：只在还能继续右滑时出现，滚到末尾立即消失。
 *
 * 只是普通 Box 叠加层：没有 pointerInput、没有 clickable，也不添加语义，所以不会挡住
 * 半露来源项的点击或 TalkBack 焦点。matchParentSize 让它与来源/等级轨的命中区等高。
 */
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
                        colors = listOf(Color.Transparent, LqColors.surface),
                    ),
                ),
        )
    }
}

@Composable
internal fun ShelfScreen(
    viewModel: ExploreViewModel,
    onOpenLesson: (LessonSummary) -> Unit,
) {
    val selected by viewModel.detail.collectAsStateWithLifecycle()
    val detail = selected ?: return
    val grid = rememberLazyGridState()
    val nearEnd by remember {
        derivedStateOf {
            val info = grid.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            last >= 0 && last >= info.totalItemsCount - 4
        }
    }
    LaunchedEffect(nearEnd, detail.nextPage) {
        if (nearEnd && detail.nextPage != null && detail.error == null) viewModel.loadNextPage()
    }
    PageScaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = LqColors.bg,
        scrollOffset = grid.headerOffset(),
        topBar = { PageHeader(title = localized(detail.title)) },
    ) { padding ->
        LessonGrid(grid, padding.calculateTopPadding() + LqSpace.md) {
            lessonCards("shelf", detail.lessons, onOpenLesson)
            if (detail.loading || detail.error != null) {
                item(key = "pagination", span = { GridItemSpan(maxLineSpan) }) {
                    if (detail.error != null) {
                        LqErrorState(message = detail.error, onRetry = viewModel::loadNextPage)
                    } else {
                        LqLoading(label = "Loading library…")
                    }
                }
            }
        }
    }
}

@Composable
private fun LessonGrid(
    gridState: LazyGridState,
    top: Dp,
    content: LazyGridScope.() -> Unit,
) {
    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = LqSpace.xl,
            end = LqSpace.xl,
            top = top,
            bottom = 120.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(LqSpace.md),
        horizontalArrangement = Arrangement.spacedBy(LqSpace.sm),
        content = content,
    )
}

private fun LazyGridScope.shelfHeader(key: String, title: String, onClick: () -> Unit) {
    item(key = "header:$key", span = { GridItemSpan(maxLineSpan) }) {
        LqSectionHeader(title = title, action = "See all", onAction = onClick)
    }
}

private fun LazyGridScope.lessonCards(
    group: String,
    lessons: List<LessonSummary>,
    onOpenLesson: (LessonSummary) -> Unit,
) {
    // 同一门课可以同时出现在全部课程和专题里，按分组区分网格键。
    gridItems(lessons, key = { "$group:${it.displayKey}" }) { lesson ->
        ExploreLessonCard(lesson = lesson, onClick = { onOpenLesson(lesson) })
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
        LessonKind(lesson)
        RawText(
            text = lesson.title,
            color = LqColors.text,
            fontSize = LqType.body,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            minLines = 2,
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
        Spacer(Modifier.height(LqSpace.xs))
        LessonCounts(lesson.localStats)
        lesson.durationSec?.takeIf { it > 0 }?.let { duration ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(LqIcons.Clock, contentDescription = null, tint = LqColors.faint, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                DurationLabel(duration, Modifier)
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

private const val SECTION_PREVIEW = 8

@Composable
private fun ExploreSkeleton(shelvesMode: Boolean) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = LqSpace.xl),
        verticalArrangement = Arrangement.spacedBy(LqSpace.md),
    ) {
        if (shelvesMode) LqShimmerBox(Modifier.width(132.dp).height(20.dp))
        repeat(2) {
            Row(horizontalArrangement = Arrangement.spacedBy(LqSpace.sm)) {
                repeat(2) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LqSpace.sm)) {
                        LqShimmerBox(Modifier.fillMaxWidth().height(148.dp), cornerRadius = LqRadius.card)
                        LqShimmerBox(Modifier.fillMaxWidth().height(16.dp))
                        LqShimmerBox(Modifier.fillMaxWidth(0.75f).height(16.dp))
                        LqShimmerBox(Modifier.fillMaxWidth(0.55f).height(12.dp))
                    }
                }
            }
        }
    }
}
