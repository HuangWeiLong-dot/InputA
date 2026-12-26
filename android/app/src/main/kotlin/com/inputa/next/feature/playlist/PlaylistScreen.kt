package com.inputa.next.feature.playlist

import com.inputa.next.core.design.headerOffset
import androidx.compose.foundation.lazy.rememberLazyListState
import com.inputa.next.core.design.PageHeader
import com.inputa.next.core.design.PageScaffold
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inputa.next.core.data.LessonSummary
import com.inputa.next.core.data.LessonWordStats
import com.inputa.next.core.data.PlaylistEntry
import com.inputa.next.core.data.local.ImportedLesson
import com.inputa.next.core.data.local.LocalLesson
import com.inputa.next.core.data.local.toLessonSummary
import com.inputa.next.core.design.DurationLabel
import com.inputa.next.core.design.LqColors
import com.inputa.next.core.design.LqEmptyState
import com.inputa.next.core.design.LqIconButton
import com.inputa.next.core.design.LqIcons
import com.inputa.next.core.design.LessonCounts
import com.inputa.next.core.design.LessonKind
import com.inputa.next.core.design.LqLevelBadge
import com.inputa.next.core.design.LqProgressBar
import com.inputa.next.core.design.LqQuietSectionHeader
import com.inputa.next.core.design.LqRadius
import com.inputa.next.core.design.LqSpace
import com.inputa.next.core.design.LqType
import com.inputa.next.core.design.RawText
import com.inputa.next.core.design.RemoteImage
import com.inputa.next.core.design.Text
import com.inputa.next.core.design.localized
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults
import top.yukonga.miuix.kmp.utils.PressFeedbackType

/**
 * 课程页（底栏 Lessons）：书签 + 播放队列 + 本机自定义 + 导入历史。
 *
 * #75：独立 Saved 页并入此处；分组顺序为 Bookmarks → Playlist → Custom → Imported。
 * 视觉对齐 Explore 0.6.1 Quiet Library：Miuix Scaffold、左对齐大标题、20dp bgSoft 卡片与 48dp 触控。
 */
@Composable
fun PlaylistScreen(
    onExplore: () -> Unit,
    onOpenLesson: (LessonSummary) -> Unit,
    onOpenCustom: (LessonSummary) -> Unit,
    onEditCustom: (Int) -> Unit,
    onCreateCustom: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PlaylistViewModel = hiltViewModel(),
) {
    val items by viewModel.items.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarkedLessons.collectAsStateWithLifecycle()
    val custom by viewModel.customLessons.collectAsStateWithLifecycle()
    val imported by viewModel.importedLessons.collectAsStateWithLifecycle()
    val player by viewModel.playerState.collectAsStateWithLifecycle()
    val counts by viewModel.counts.collectAsStateWithLifecycle()
    val customSorted = remember(custom) { custom.sortedByDescending { it.updatedAt } }
    val importedSorted = remember(imported) { imported.sortedByDescending { it.importedAt } }
    val nowPlaying = player.entry
    val clearQueue: (() -> Unit)? = if (items.isNotEmpty()) viewModel::clear else null

    // 切回 Lessons 或从课程预览返回时重拉书签（BookmarkStore 无 Flow）。
    LaunchedEffect(Unit) { viewModel.refreshBookmarks() }
    LaunchedEffect(bookmarks, items, custom) {
        viewModel.refreshCounts(bookmarks, items, custom)
    }

    val listState = rememberLazyListState()
    PageScaffold(
        scrollOffset = listState.headerOffset(),
        modifier = modifier.fillMaxSize(),
        containerColor = LqColors.bg,
        topBar = {
            PageHeader(
                title = localized("Lessons"),
                subtitle = localized(lessonsSummary(
                    saved = bookmarks.size,
                    queued = items.size,
                    custom = customSorted.size,
                    imported = importedSorted.size,
                )),
            )
        },
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize(),
            contentPadding = PaddingValues(
                top = padding.calculateTopPadding(),
                start = LqSpace.xl,
                end = LqSpace.xl,
                bottom = 120.dp,
            ),
        ) {
            // 1. 书签（原 Saved 页）
            item(key = "bookmarks-header") {
                LqQuietSectionHeader(title = "Bookmarks", count = bookmarks.size)
            }
            if (bookmarks.isEmpty()) {
                item(key = "bookmarks-empty") {
                    LqEmptyState(
                        title = "No saved lessons",
                        message = "Open a lesson and tap Bookmark to keep it here.",
                        icon = LqIcons.Bookmark,
                    )
                }
            }
            items(bookmarks, key = { "bookmark-${it.displayKey}" }) { lesson ->
                BookmarkLessonRow(
                    stats = counts[lesson.id].takeUnless { lesson.isCourse },
                    lesson = lesson,
                    onOpen = { onOpenLesson(lesson) },
                    onRemove = { viewModel.removeBookmark(lesson) },
                )
                Spacer(Modifier.height(LqSpace.xs))
            }

            // 2. 播放队列
            item(key = "queue-header") {
                LqQuietSectionHeader(
                    title = "Playlist",
                    count = items.size,
                    actionLabel = if (clearQueue != null) "Clear" else null,
                    onAction = clearQueue,
                )
            }
            if (nowPlaying != null) {
                item(key = "now-playing") {
                    NowPlayingCard(
                        entry = nowPlaying,
                        playing = player.playing,
                        loading = player.preparing,
                        positionMs = player.positionMs,
                        durationMs = player.durationMs,
                        error = player.error,
                        onToggle = viewModel::toggle,
                        canSkip = player.playlistLanguage != null &&
                            items.count { !it.audioUrl.isNullOrBlank() } > 1 &&
                            items.any { it.lessonId == nowPlaying.lessonId },
                        onPrevious = viewModel::playPrevious,
                        onNext = { viewModel.playNext() },
                        onStop = viewModel::stop,
                        onDismissError = viewModel::clearError,
                    )
                    Spacer(Modifier.height(LqSpace.sm))
                }
            }
            items(items, key = { it.lessonId }) { entry ->
                PlaylistRow(
                    stats = counts[entry.lessonId],
                    entry = entry,
                    current = nowPlaying?.lessonId == entry.lessonId,
                    playing = player.playing && nowPlaying?.lessonId == entry.lessonId,
                    loading = player.preparing && nowPlaying?.lessonId == entry.lessonId,
                    onPlay = { viewModel.play(entry) },
                    onRemove = { viewModel.remove(entry.lessonId) },
                )
                Spacer(Modifier.height(LqSpace.xs))
            }
            if (items.isEmpty()) {
                item(key = "queue-empty") {
                    LqEmptyState(
                        title = "Your playlist is empty",
                        message = "Add lessons from a lesson preview. They stay on this device and play from LingQ's audio.",
                        icon = LqIcons.Headphones,
                        actionLabel = "Browse lessons",
                        onAction = onExplore,
                        actionHeight = 48.dp,
                    )
                }
            }

            // 3. 本机自定义课程
            item(key = "custom-header") {
                LqQuietSectionHeader(
                    title = "Custom lessons",
                    count = customSorted.size,
                    actionLabel = "New lesson",
                    onAction = onCreateCustom,
                )
            }
            if (customSorted.isEmpty()) {
                item(key = "custom-empty") {
                    LqEmptyState(
                        title = "No custom lessons yet",
                        message = "Create a lesson from your own text and it will show up here.",
                        icon = LqIcons.BookOpen,
                    )
                }
            }
            items(customSorted, key = { "custom-${it.id}" }) { lesson ->
                CustomLessonRow(
                    stats = counts[lesson.id],
                    lesson = lesson,
                    onOpen = { onOpenCustom(lesson.toLessonSummary()) },
                    onEdit = { onEditCustom(lesson.id) },
                )
                Spacer(Modifier.height(LqSpace.xs))
            }

            // 4. 导入历史（服务端课程，点行走课程预览）
            item(key = "imported-header") {
                LqQuietSectionHeader(title = "Imported", count = importedSorted.size)
            }
            if (importedSorted.isEmpty()) {
                item(key = "imported-empty") {
                    InlineHint(
                        icon = LqIcons.Globe,
                        text = "Lessons you import from a link or a file show up here.",
                    )
                    Spacer(Modifier.height(LqSpace.sm))
                }
            }
            items(importedSorted, key = { "imported-${it.lessonId}" }) { entry ->
                ImportedLessonRow(
                    entry = entry,
                    onOpen = { onOpenLesson(entry.toLessonSummary()) },
                    onRemove = { viewModel.removeImported(entry.lessonId) },
                )
                Spacer(Modifier.height(LqSpace.xs))
            }
        }
    }
}

/**
 * 标题下的概览行：四组都为空时沿用旧文案 "No lessons yet"，否则四组计数全部纳入。
 * 文案由 Localization 的字典 / 正则翻译为中文。
 */
private fun lessonsSummary(saved: Int, queued: Int, custom: Int, imported: Int): String =
    if (saved == 0 && queued == 0 && custom == 0 && imported == 0) {
        "No lessons yet"
    } else {
        "$saved saved · $queued queued · $custom custom · $imported imported"
    }

/** 区块内的轻量空提示：一行图标 + 说明，不抢空状态的视觉重量。 */
@Composable
private fun InlineHint(icon: ImageVector, text: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = LqRadius.control,
        colors = CardDefaults.defaultColors(
            color = LqColors.bgSoft,
            contentColor = LqColors.faint,
        ),
        insideMargin = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = LqColors.faint,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(LqSpace.sm))
            Text(text, color = LqColors.faint, fontSize = LqType.caption)
        }
    }
}

@Composable
private fun NowPlayingCard(
    entry: PlaylistEntry,
    playing: Boolean,
    loading: Boolean,
    positionMs: Int,
    durationMs: Int,
    error: String?,
    onToggle: () -> Unit,
    canSkip: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onStop: () -> Unit,
    onDismissError: () -> Unit,
) {
    val progress = if (durationMs > 0) positionMs.toFloat() / durationMs else 0f
    val toggleLabel = localized(
        when {
            loading -> "Loading audio…"
            playing -> "Pause"
            else -> "Play"
        },
    )
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = LqRadius.card,
        colors = CardDefaults.defaultColors(color = LqColors.surface, contentColor = LqColors.text),
        insideMargin = PaddingValues(LqSpace.lg),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(LqRadius.cover)),
            ) {
                RemoteImage(entry.imageUrl, entry.title, entry.level, Modifier.fillMaxSize())
            }
            Spacer(Modifier.width(LqSpace.md))
            Column(modifier = Modifier.weight(1f)) {
                RawText(
                    text = entry.title,
                    color = LqColors.textStrong,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!entry.collectionTitle.isNullOrBlank()) {
                    RawText(
                        text = entry.collectionTitle,
                        color = LqColors.muted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(LqSpace.xs))
                Text(
                    text = when {
                        loading -> "Loading audio…"
                        playing -> "Playing"
                        else -> "Paused"
                    },
                    color = if (playing) LqColors.green else LqColors.faint,
                    fontSize = 11.sp,
                )
            }
            LqIconButton(
                icon = LqIcons.X,
                contentDescription = localized("Stop"),
                onClick = onStop,
                size = 48.dp,
                iconSize = 18.dp,
                tint = LqColors.muted,
                background = Color.Transparent,
            )
        }
        Spacer(Modifier.height(LqSpace.md))
        LqProgressBar(progress = progress, height = 4.dp)
        Spacer(Modifier.height(LqSpace.xs))
        Row {
            Text(
                text = formatMs(positionMs),
                color = LqColors.faint,
                fontSize = 10.sp,
                modifier = Modifier.weight(1f),
            )
            Text(formatMs(durationMs), color = LqColors.faint, fontSize = 10.sp)
        }
        Spacer(Modifier.height(LqSpace.md))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onPrevious,
                enabled = canSkip,
                backgroundColor = LqColors.surfaceHigh,
                cornerRadius = 24.dp,
                minWidth = 48.dp,
                minHeight = 48.dp,
            ) {
                Icon(
                    LqIcons.SkipBack,
                    contentDescription = localized("Previous"),
                    tint = if (canSkip) LqColors.text else LqColors.faint,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(LqSpace.lg))
            IconButton(
                onClick = onToggle,
                modifier = Modifier
                    .size(52.dp)
                    .semantics { contentDescription = toggleLabel },
                backgroundColor = LqColors.blueStrong,
                cornerRadius = 26.dp,
                minWidth = 52.dp,
                minHeight = 52.dp,
            ) {
                if (loading) {
                    CircularProgressIndicator(
                        progress = null,
                        size = 20.dp,
                        strokeWidth = 2.5.dp,
                        colors = ProgressIndicatorDefaults.progressIndicatorColors(
                            foregroundColor = Color.White,
                            disabledForegroundColor = Color.White,
                            backgroundColor = Color.Transparent,
                        ),
                    )
                } else {
                    Icon(
                        imageVector = if (playing) LqIcons.Pause else LqIcons.Play,
                        contentDescription = localized(if (playing) "Pause" else "Play"),
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(Modifier.width(LqSpace.lg))
            IconButton(
                onClick = onNext,
                enabled = canSkip,
                backgroundColor = LqColors.surfaceHigh,
                cornerRadius = 24.dp,
                minWidth = 48.dp,
                minHeight = 48.dp,
            ) {
                Icon(
                    LqIcons.SkipForward,
                    contentDescription = localized("Next"),
                    tint = if (canSkip) LqColors.text else LqColors.faint,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        if (error != null) {
            Spacer(Modifier.height(LqSpace.sm))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = error,
                    color = LqColors.red,
                    fontSize = 11.sp,
                    modifier = Modifier.weight(1f),
                )
                LqIconButton(
                    icon = LqIcons.X,
                    contentDescription = localized("Close"),
                    onClick = onDismissError,
                    size = 48.dp,
                    iconSize = 16.dp,
                    tint = LqColors.faint,
                    background = Color.Transparent,
                )
            }
        }
    }
}

/**
 * 课程卡片的统一外壳：Miuix Card，20dp 圆角，bgSoft 静面（当前播放项用 blueSoft 强调）。
 * 四个分组共用同一套内边距与命中高度，行内操作是独立的 48dp 触控按钮。
 */
@Composable
private fun QuietLessonCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    current: Boolean = false,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = LqRadius.card,
        colors = CardDefaults.defaultColors(
            color = if (current) LqColors.blueSoft else LqColors.bgSoft,
            contentColor = LqColors.text,
        ),
        pressFeedbackType = PressFeedbackType.Sink,
        onClick = onClick,
        insideMargin = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            content()
        }
    }
}

/** 书签行：点行打开课程预览，右侧书签图标取消收藏。 */
@Composable
private fun BookmarkLessonRow(
    stats: LessonWordStats?,
    lesson: LessonSummary,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
) {
    QuietLessonCard(onClick = onOpen) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(LqRadius.chip)),
        ) {
            RemoteImage(lesson.imageUrl, lesson.title, lesson.level, Modifier.fillMaxSize())
        }
        Spacer(Modifier.width(LqSpace.md))
        Column(modifier = Modifier.weight(1f)) {
            LessonKind(lesson)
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
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            LessonMetadata(lesson.level, lesson.durationSec, stats)
        }
        Spacer(Modifier.width(LqSpace.xs))
        LqIconButton(
            icon = LqIcons.Bookmarked,
            contentDescription = localized("Remove bookmark"),
            onClick = onRemove,
            size = 48.dp,
            iconSize = 18.dp,
            tint = LqColors.blue,
            background = Color.Transparent,
        )
    }
}

/** 自定义课程行：点行打开阅读，右侧铅笔进编辑器；删除在编辑器里带确认地做。 */
@Composable
private fun CustomLessonRow(
    stats: LessonWordStats?,
    lesson: LocalLesson,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
) {
    QuietLessonCard(onClick = onOpen) {
        RowThumb(icon = LqIcons.BookOpen, tint = LqColors.blue)
        Spacer(Modifier.width(LqSpace.md))
        Column(modifier = Modifier.weight(1f)) {
            RawText(
                text = lesson.title,
                color = LqColors.text,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(LqSpace.xs))
            Text(formatDay(lesson.updatedAt), color = LqColors.faint, fontSize = 11.sp)
            LessonMetadata(null, null, stats)
        }
        Spacer(Modifier.width(LqSpace.xs))
        LqIconButton(
            icon = LqIcons.Edit,
            contentDescription = localized("Edit lesson"),
            onClick = onEdit,
            size = 48.dp,
            iconSize = 18.dp,
            tint = LqColors.muted,
            background = Color.Transparent,
        )
    }
}

/** 已导入课程行：数据在 LingQ，点击走课程预览（与资料库同一路径）；X 只移除本机记录。 */
@Composable
private fun ImportedLessonRow(
    entry: ImportedLesson,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
) {
    QuietLessonCard(onClick = onOpen) {
        RowThumb(icon = LqIcons.Globe, tint = LqColors.green)
        Spacer(Modifier.width(LqSpace.md))
        Column(modifier = Modifier.weight(1f)) {
            RawText(
                text = entry.title,
                color = LqColors.text,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!entry.collectionTitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                RawText(
                    text = entry.collectionTitle,
                    color = LqColors.muted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(LqSpace.xs))
            Text(formatDay(entry.importedAt), color = LqColors.faint, fontSize = 11.sp)
        }
        Spacer(Modifier.width(LqSpace.xs))
        LqIconButton(
            icon = LqIcons.X,
            contentDescription = localized("Remove from device"),
            onClick = onRemove,
            size = 48.dp,
            iconSize = 18.dp,
            tint = LqColors.faint,
            background = Color.Transparent,
        )
    }
}

@Composable
private fun RowThumb(icon: ImageVector, tint: Color) {
    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(RoundedCornerShape(LqRadius.chip))
            .background(LqColors.surfaceHigh),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
    }
}

private fun formatDay(millis: Long): String =
    java.time.Instant.ofEpochMilli(millis)
        .atZone(java.time.ZoneId.systemDefault())
        .toLocalDate()
        .toString()

@Composable
private fun PlaylistRow(
    stats: LessonWordStats?,
    entry: PlaylistEntry,
    current: Boolean,
    playing: Boolean,
    loading: Boolean,
    onPlay: () -> Unit,
    onRemove: () -> Unit,
) {
    val rowPlayLabel = localized(
        when {
            loading -> "Loading audio…"
            playing -> "Pause"
            else -> "Play"
        },
    )
    QuietLessonCard(onClick = onPlay, current = current) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(LqRadius.chip)),
        ) {
            RemoteImage(entry.imageUrl, entry.title, entry.level, Modifier.fillMaxSize())
        }
        Spacer(Modifier.width(LqSpace.md))
        Column(modifier = Modifier.weight(1f)) {
            RawText(
                text = entry.title,
                color = if (current) LqColors.blue else LqColors.text,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            LessonMetadata(entry.level, entry.durationSec, stats)
        }
        Spacer(Modifier.width(LqSpace.xs))
        // 行内操作：播放/暂停 + 从队列移除，两个 48dp 按钮相邻便于识别。
        IconButton(
            onClick = onPlay,
            modifier = Modifier
                .size(48.dp)
                .semantics { contentDescription = rowPlayLabel },
            backgroundColor = if (current) LqColors.blueDeep else LqColors.surfaceHigh,
            cornerRadius = 24.dp,
            minWidth = 48.dp,
            minHeight = 48.dp,
        ) {
            if (loading) {
                CircularProgressIndicator(
                    progress = null,
                    size = 16.dp,
                    strokeWidth = 2.dp,
                    colors = ProgressIndicatorDefaults.progressIndicatorColors(
                        foregroundColor = if (current) LqColors.blue else LqColors.text,
                        disabledForegroundColor = if (current) LqColors.blue else LqColors.text,
                        backgroundColor = Color.Transparent,
                    ),
                )
            } else {
                Icon(
                    imageVector = if (playing) LqIcons.Pause else LqIcons.Play,
                    contentDescription = localized(if (playing) "Pause" else "Play"),
                    tint = if (current) LqColors.blue else LqColors.text,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Spacer(Modifier.width(LqSpace.xxs))
        LqIconButton(
            icon = LqIcons.X,
            contentDescription = localized("Remove from playlist"),
            onClick = onRemove,
            size = 48.dp,
            iconSize = 16.dp,
            tint = LqColors.faint,
            background = Color.Transparent,
        )
    }
}

private fun formatMs(milliseconds: Int): String {
    val totalSeconds = (milliseconds / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}

@Composable
private fun LessonMetadata(level: Int?, duration: Int?, stats: LessonWordStats?) {
    val hasLevel = level != null && level in 1..6
    val hasDuration = duration != null && duration > 0
    if (hasLevel || hasDuration || stats != null) {
        Spacer(Modifier.height(LqSpace.xs))
        if (hasLevel) LqLevelBadge(level, compact = true)
        if (hasDuration) DurationLabel(duration)
        if (stats != null) {
            RawText(
                text = "${localized("Total Words")} ${stats.total} · ${localized("Unique Words")} ${stats.unique}",
                color = LqColors.muted,
                fontSize = 11.sp,
                lineHeight = 16.sp,
            )
            LessonCounts(stats)
        }
    }
}
