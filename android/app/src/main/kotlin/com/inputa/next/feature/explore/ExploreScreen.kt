package com.inputa.next.feature.explore

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inputa.next.core.data.ExploreProvider
import com.inputa.next.core.data.LessonSort
import com.inputa.next.core.data.LessonSummary
import com.inputa.next.core.data.ShelfSection
import com.inputa.next.core.data.lessonLevelLabel
import com.inputa.next.core.data.sortWouldChange
import com.inputa.next.core.design.AppLanguage
import com.inputa.next.core.design.DurationLabel
import com.inputa.next.core.design.LocalAppLanguage
import com.inputa.next.core.design.LqColors
import com.inputa.next.core.design.LqDot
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
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.Scaffold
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

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = LqColors.bg,
        topBar = {
            ExploreTopBar(
                uiLanguage = uiLanguage,
                ascending = lessonSort == LessonSort.Ascending,
                sortable = !swappingFilter && (
                    state.lessons.sortWouldChange() ||
                        state.shelves.any { it.lessons.sortWouldChange() }
                ),
                onRefresh = viewModel::refresh,
                onToggleSort = viewModel::toggleLessonSort,
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            // 搜索：全宽 14dp 圆角柔和面，默认无描边，聚焦才出现 1dp 半透明蓝边（Explore 私有实现）。
            ExploreSearchField(
                value = state.query,
                onValueChange = viewModel::setQuery,
                placeholder = "What interests you?",
                onSubmit = viewModel::refresh,
                modifier = Modifier.padding(horizontal = LqSpace.xl),
            )
            Spacer(Modifier.height(LqSpace.md))

            // 等级刻度轨：All + 1–6 裸文字 + 选中短蓝线，≥48dp 命中，窄屏/大字体横向滚动。
            LevelRail(
                level = state.level,
                onLevel = viewModel::setLevel,
                uiLanguage = uiLanguage,
            )

            Spacer(Modifier.height(LqSpace.xxs))

            // 来源横滑独占整行，且不再与排序共享一行；排序已归入标题栏右上角。
            SourceRail(
                providers = state.providers,
                providerId = state.providerId,
                onProvider = viewModel::setProvider,
            )

            // 静止时的呼吸留白；与 PullToRefresh 的 contentPadding.top 相加 = 下拉时 28dp 的指示器空气。
            Spacer(Modifier.height(LqSpace.lg))

            PullToRefresh(
                isRefreshing = state.loading && !swappingFilter && hasContent,
                onRefresh = viewModel::refresh,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(top = LqSpace.lg),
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
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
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
 * Quiet Library 标题栏：左对齐大标题 + 右上角排序、刷新两个透明 48dp 工具。
 *
 * 根节点自己吃一次状态栏 inset（Miuix Scaffold 会把 topBar 的实测高度计入内容 padding）；
 * 大字体或窄屏时标题从 hero 30sp 降到 headline 24sp，行高随内容增长而不裁字。
 */
@Composable
private fun ExploreTopBar(
    uiLanguage: AppLanguage,
    ascending: Boolean,
    sortable: Boolean,
    onRefresh: () -> Unit,
    onToggleSort: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding(),
    ) {
        val fontScale = LocalDensity.current.fontScale
        val compactTitle = maxWidth < 340.dp || fontScale >= 1.4f
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = LqSpace.xl,
                    end = LqSpace.sm,
                    top = LqSpace.xs,
                    bottom = LqSpace.sm,
                )
                .heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Explore",
                color = LqColors.textStrong,
                fontSize = if (compactTitle) LqType.headline else LqType.hero,
                lineHeight = if (compactTitle) 30.sp else 36.sp,
                letterSpacing = if (compactTitle) (-0.4).sp else (-0.6).sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = LqSpace.sm)
                    .semantics { heading() },
            )
            SortAction(
                ascending = ascending,
                sortable = sortable,
                onClick = onToggleSort,
                uiLanguage = uiLanguage,
            )
            RefreshAction(
                uiLanguage = uiLanguage,
                onClick = onRefresh,
            )
        }
    }
}

/**
 * 排序工具：叠放的箭头 + 方向字，48dp 透明命中区。
 *
 * 可用 = 蓝箭头 + text 方向字；禁用 = 整体 faint、仍占原位并由 stateDescription 解释原因。
 * 按下有中性圆底与 0.94 缩放；方向切换时方向字横向淡入淡出、箭头旋转 180°。
 */
@Composable
private fun SortAction(
    ascending: Boolean,
    sortable: Boolean,
    onClick: () -> Unit,
    uiLanguage: AppLanguage,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val haptics = LocalHapticFeedback.current
    val shift = with(LocalDensity.current) { 4.dp.roundToPx() }
    val scale by animateFloatAsState(
        targetValue = if (pressed && sortable) 0.94f else 1f,
        animationSpec = tween(100),
        label = "sortScale",
    )
    val background by animateColorAsState(
        targetValue = if (pressed && sortable) LqColors.surfaceHigh else Color.Transparent,
        animationSpec = tween(100),
        label = "sortBackground",
    )
    val iconColor by animateColorAsState(
        targetValue = when {
            !sortable -> LqColors.faint
            pressed -> LqColors.textStrong
            else -> LqColors.blue
        },
        animationSpec = tween(160),
        label = "sortIcon",
    )
    val labelColor by animateColorAsState(
        targetValue = if (sortable) LqColors.text else LqColors.faint,
        animationSpec = tween(160),
        label = "sortLabel",
    )
    val rotation by animateFloatAsState(
        targetValue = if (ascending) 0f else 180f,
        animationSpec = tween(180),
        label = "sortArrow",
    )
    val actionLabel = uiLanguage.translate("Sort by title")
    val stateLabel = uiLanguage.translate(
        when {
            !sortable -> "Unavailable for these lessons"
            ascending -> "Ascending"
            else -> "Descending"
        },
    )

    Box(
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
                enabled = sortable,
                role = Role.Button,
                onClick = {
                    // 只有可用时的成功切换才给一次轻 tick。
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onClick()
                },
            )
            .semantics {
                contentDescription = actionLabel
                stateDescription = stateLabel
            },
        contentAlignment = Alignment.Center,
    ) {
        // 清掉内部可见方向字的语义，避免 TalkBack 把 "Z→A" 再读一遍；点击语义仍留在外层。
        Column(
            modifier = Modifier.clearAndSetSemantics {},
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                MiuixIcons.Basic.ArrowUpDown,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier
                    .size(18.dp)
                    .graphicsLayer { rotationZ = rotation },
            )
            AnimatedContent(
                targetState = ascending,
                transitionSpec = {
                    (slideInHorizontally(tween(180)) { if (targetState) shift else -shift } +
                        fadeIn(tween(180))) togetherWith
                        (slideOutHorizontally(tween(180)) { if (targetState) -shift else shift } +
                            fadeOut(tween(180)))
                },
                label = "sortDirection",
            ) { asc ->
                Text(
                    text = if (asc) "A→Z" else "Z→A",
                    color = labelColor,
                    fontSize = LqType.caption,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.2.sp,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

/** 刷新工具：透明 48dp 圆，20dp 图标，按下才有 surfaceHigh 圆底与 0.94 缩放。 */
@Composable
private fun RefreshAction(
    uiLanguage: AppLanguage,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = tween(100),
        label = "refreshScale",
    )
    val background by animateColorAsState(
        targetValue = if (pressed) LqColors.surfaceHigh else Color.Transparent,
        animationSpec = tween(100),
        label = "refreshBackground",
    )
    val iconColor by animateColorAsState(
        targetValue = if (pressed) LqColors.textStrong else LqColors.text,
        animationSpec = tween(100),
        label = "refreshIcon",
    )

    Box(
        modifier = modifier
            .size(48.dp)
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
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            LqIcons.Refresh,
            contentDescription = uiLanguage.translate("Refresh"),
            tint = iconColor,
            modifier = Modifier.size(20.dp),
        )
    }
}

/**
 * Explore 私有搜索框：50dp 高、14dp 圆角的 surface 面，默认无描边，聚焦才淡入 1dp 半透明蓝边。
 *
 * 整块视觉面（surface / 图标 / 间隔 / 输入区 / 清除）都放在 BasicTextField 的 decorationBox 里，
 * BasicTextField 自身就是 50dp 高的整面焦点目标：点放大镜、四边留白或输入区都能聚焦，
 * 不再只有中间的文本区域可点。清除按钮仍是独立的 48dp 可点区，只在非空时出现。
 */
@Composable
private fun ExploreSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val keyboardController = LocalSoftwareKeyboardController.current
    val shape = RoundedCornerShape(LqRadius.control)
    val borderColor by animateColorAsState(
        targetValue = if (focused) LqColors.blue.copy(alpha = 0.5f) else Color.Transparent,
        animationSpec = tween(150),
        label = "searchFocusBorder",
    )

    // 搜索框聚焦时拦截系统返回：只清焦点/收键盘，不导航、不清查询文本与结果。
    // Android 16/MIUI 上 IME 收起后同一个返回键还可能再落到 Activity，导致整个 app 退到后台；
    // 这里吃掉那次重复返回。非聚焦时 handler 关闭，Explore 其他返回行为不受影响。
    BackHandler(enabled = focused) {
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clip(shape)
            .background(LqColors.surface)
            .border(1.dp, borderColor, shape),
        singleLine = true,
        textStyle = TextStyle(
            color = LqColors.text,
            fontSize = LqType.bodyLarge,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Normal,
        ),
        cursorBrush = SolidColor(LqColors.blue),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(
            onSearch = {
                focusManager.clearFocus()
                onSubmit()
            },
        ),
        interactionSource = interaction,
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .padding(start = 16.dp, end = if (value.isEmpty()) 16.dp else 0.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    LqIcons.Search,
                    contentDescription = null,
                    tint = LqColors.muted,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            color = LqColors.muted,
                            fontSize = LqType.bodyLarge,
                            lineHeight = 20.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    innerTextField()
                }
                if (value.isNotEmpty()) {
                    SearchClearButton(
                        contentDescription = LocalAppLanguage.current.translate("Clear"),
                        onClick = {
                            onValueChange("")
                            onSubmit()
                        },
                    )
                }
            }
        },
    )
}

/** 清除按钮：48×48 命中区、16dp X 图标；按下才出现 surfaceHigh 圆底与 0.94 缩放。 */
@Composable
private fun SearchClearButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = tween(100),
        label = "searchClearScale",
    )
    val background by animateColorAsState(
        targetValue = if (pressed) LqColors.surfaceHigh else Color.Transparent,
        animationSpec = tween(100),
        label = "searchClearBackground",
    )

    Box(
        modifier = modifier
            .size(48.dp)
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
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            LqIcons.X,
            contentDescription = contentDescription,
            tint = LqColors.muted,
            modifier = Modifier.size(16.dp),
        )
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
        val cellWidth = (maxWidth - LqSpace.xl * 2) / 7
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
                    .padding(horizontal = LqSpace.xl)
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
                    contentPadding = PaddingValues(horizontal = LqSpace.xl),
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
                contentPadding = PaddingValues(horizontal = LqSpace.xl),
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
            // 仅当右侧还有内容可滚时，在右缘叠一条 24dp 的透明→bg 淡出，不作为触摸/语义节点。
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
                        colors = listOf(Color.Transparent, LqColors.bg),
                    ),
                ),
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
        gridItems(lessons, key = { it.displayKey }) { lesson ->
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
        LessonKind(lesson)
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
        LessonCounts(lesson.localStats)
        val durationSec = lesson.durationSec
        if (durationSec != null) {
            Spacer(Modifier.height(LqSpace.xs))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (durationSec != null) {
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

@Composable
private fun ExploreSkeleton(shelvesMode: Boolean) {
    Column(Modifier.fillMaxSize().padding(horizontal = LqSpace.lg), verticalArrangement = Arrangement.spacedBy(LqSpace.md)) {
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
