package com.inputa.next.feature.playlist

import com.inputa.next.core.design.headerOffset
import androidx.compose.foundation.lazy.rememberLazyListState
import com.inputa.next.core.design.PageHeader
import com.inputa.next.core.design.PageScaffold
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.runtime.setValue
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
import com.inputa.next.core.data.local.toLessonSummary
import com.inputa.next.core.design.DurationLabel
import com.inputa.next.core.design.LqColors
import com.inputa.next.core.design.LqEmptyState
import com.inputa.next.core.design.LqIconButton
import com.inputa.next.core.design.LqIcons
import com.inputa.next.core.design.LessonCounts
import com.inputa.next.core.design.LessonKind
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

/** 课程页按书签、播放队列、本机课程、导入历史分组。 */
@Composable
fun PlaylistScreen(
    onExplore: () -> Unit,
    onOpenLesson: (LessonSummary) -> Unit,
    onOpenCustom: (LessonSummary) -> Unit,
    onEditCustom: (Int) -> Unit,
    onCreateCustom: () -> Unit,
    searchLocal: Boolean = false,
    modifier: Modifier = Modifier,
    viewModel: PlaylistViewModel = hiltViewModel(),
) {
    val items by viewModel.items.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarkedLessons.collectAsStateWithLifecycle()
    val custom by viewModel.customLessons.collectAsStateWithLifecycle()
    var pendingDelete by androidx.compose.runtime.saveable.rememberSaveable {
        androidx.compose.runtime.mutableStateOf<Int?>(null)
    }
    val imported by viewModel.importedLessons.collectAsStateWithLifecycle()
    val player by viewModel.playerState.collectAsStateWithLifecycle()
    val counts by viewModel.counts.collectAsStateWithLifecycle()
    var query by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
    val customSorted = remember(custom, query) {
        custom.filter { it.title.contains(query.trim(), ignoreCase = true) }.sortedByDescending { it.updatedAt }
    }
    val importedSorted = remember(imported) { imported.sortedByDescending { it.importedAt } }
    val nowPlaying = player.entry
    val clearQueue: (() -> Unit)? = if (items.isNotEmpty()) viewModel::clear else null

    // 切回 Lessons 或从课程预览返回时重拉书签（BookmarkStore 无 Flow）。
    LaunchedEffect(Unit) { viewModel.refreshBookmarks() }
    LaunchedEffect(bookmarks, items, custom, imported) {
        viewModel.refreshCounts(bookmarks, items, custom, imported)
    }

    val listState = rememberLazyListState()
    PageScaffold(
        scrollOffset = listState.headerOffset(),
        modifier = modifier.fillMaxSize(),
        containerColor = LqColors.bg,
        topBar = {
            PageHeader(
                title = localized(if (searchLocal) "Explore" else "Lessons"),
                subtitle = if (viewModel.isGuest) null else localized(lessonsSummary(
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
            if (searchLocal) {
                item(key = "search-local") {
                    com.inputa.next.core.design.LqSearchField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = localized("Search local lessons"),
                        onSubmit = {},
                    )
                    Spacer(Modifier.height(LqSpace.md))
                }
            }
            if (!viewModel.isGuest) {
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
                    LessonRowCard(
                        lesson = lesson,
                        stats = counts[lesson.id].takeUnless { lesson.isCourse },
                        onClick = { onOpenLesson(lesson) },
                    ) {
                        RowAction(LqIcons.Bookmarked, "Remove bookmark", LqColors.blue) {
                            viewModel.removeBookmark(lesson)
                        }
                    }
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
                            stats = counts[nowPlaying.lessonId],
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
                        onPlay = {
                            if (player.preparing && nowPlaying?.lessonId == entry.lessonId) return@PlaylistRow
                            if (nowPlaying?.lessonId == entry.lessonId && player.error == null && player.durationMs > 0) {
                                viewModel.toggle()
                            } else {
                                viewModel.play(entry)
                            }
                        },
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
                        title = if (query.isBlank()) "No custom lessons yet" else "No matching lessons",
                        message = if (query.isBlank()) "Create a lesson from your own text and it will show up here." else "",
                        icon = LqIcons.BookOpen,
                    )
                }
            }
            items(customSorted, key = { "custom-${it.id}" }) { lesson ->
                val summary = lesson.toLessonSummary()
                LessonRowCard(
                    lesson = summary,
                    stats = counts[lesson.id],
                    date = formatDay(lesson.updatedAt),
                    onClick = { onOpenCustom(summary) },
                    onRemove = { pendingDelete = lesson.id },
                ) {
                    RowAction(LqIcons.Edit, "Edit lesson", LqColors.muted) { onEditCustom(lesson.id) }

                }
                Spacer(Modifier.height(LqSpace.xs))
            }

            if (viewModel.isGuest) return@LazyColumn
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
                val summary = entry.toLessonSummary()
                LessonRowCard(
                    lesson = summary,
                    stats = counts[entry.lessonId],
                    date = formatDay(entry.importedAt),
                    fallbackIcon = LqIcons.Globe,
                    onClick = { onOpenLesson(summary) },
                ) {
                    RowAction(LqIcons.X, "Remove from device", LqColors.faint) {
                        viewModel.removeImported(entry.lessonId)
                    }
                }
                Spacer(Modifier.height(LqSpace.xs))
            }
        }
        custom.firstOrNull { it.id == pendingDelete }?.let { lesson ->
            com.inputa.next.feature.lessons.DeleteLessonDialog(
                title = lesson.title,
                onDismiss = { pendingDelete = null },
                onDelete = {
                    viewModel.deleteCustom(lesson.id)
                    pendingDelete = null
                },
            )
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
    stats: LessonWordStats?,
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
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = LqRadius.card,
        colors = CardDefaults.defaultColors(color = LqColors.surface, contentColor = LqColors.text),
        insideMargin = PaddingValues(LqSpace.md),
    ) {
        LessonRowContent(
            lesson = entry.asLesson(),
            stats = stats,
            status = when {
                loading -> "Loading audio…"
                playing -> "Playing"
                else -> "Paused"
            },
        ) {
            RowAction(LqIcons.X, "Stop", LqColors.muted, onStop)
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
                cornerRadius = LqRadius.control,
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
            PlaybackButton(playing, loading, onToggle)
            Spacer(Modifier.width(LqSpace.lg))
            IconButton(
                onClick = onNext,
                enabled = canSkip,
                backgroundColor = LqColors.surfaceHigh,
                cornerRadius = LqRadius.control,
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

/** 收藏、队列、本机课程和导入历史共用首页的横向卡片布局。 */
@Composable
private fun LessonRowCard(
    lesson: LessonSummary,
    stats: LessonWordStats?,
    onClick: () -> Unit,
    date: String? = null,
    fallbackIcon: ImageVector? = null,
    current: Boolean = false,
    onRemove: (() -> Unit)? = null,
    action: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = LqRadius.card,
        colors = CardDefaults.defaultColors(
            color = if (current) LqColors.blueSoft else LqColors.bgSoft,
            contentColor = LqColors.text,
        ),
        pressFeedbackType = PressFeedbackType.Sink,
        onClick = onClick,
        insideMargin = PaddingValues(LqSpace.md),
    ) {
        LessonRowContent(
            lesson = lesson,
            stats = stats,
            date = date,
            fallbackIcon = fallbackIcon,
            onRemove = onRemove,
            action = action,
        )
    }
}

@Composable
private fun LessonRowContent(
    lesson: LessonSummary,
    stats: LessonWordStats?,
    date: String? = null,
    fallbackIcon: ImageVector? = null,
    status: String? = null,
    onRemove: (() -> Unit)? = null,
    action: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LqSpace.md),
    ) {
        val cover = Modifier.size(84.dp).clip(RoundedCornerShape(LqRadius.cover)).background(LqColors.surface)
        if (fallbackIcon != null) {
            Box(cover, contentAlignment = Alignment.Center) {
                Icon(fallbackIcon, contentDescription = null, tint = LqColors.muted, modifier = Modifier.size(28.dp))
            }
        } else {
            RemoteImage(lesson.imageUrl, lesson.title, lesson.level, cover)
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
            if (status != null) {
                Text(status, color = LqColors.blue, fontSize = LqType.label, fontWeight = FontWeight.SemiBold)
            }
            if (onRemove != null) {
                LqIconButton(
                    icon = if (lesson.id < 0) LqIcons.Trash else LqIcons.X,
                    contentDescription = localized(if (lesson.id < 0) "Delete" else "Remove from playlist"),
                    onClick = onRemove,
                    size = 48.dp,
                    iconSize = 18.dp,
                    tint = if (lesson.id < 0) LqColors.red else LqColors.muted,
                    background = Color.Transparent,
                )
            }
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
                action()
            }
            Spacer(Modifier.height(LqSpace.sm))
            Row(verticalAlignment = Alignment.Bottom) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(LqSpace.sm),
                ) {
                    if (stats?.linked != null && stats.known != null) {
                        LessonCounts(stats)
                    } else {
                        lesson.newWordsCount?.takeUnless { lesson.isCourse }?.let {
                            Text("$it new", color = LqColors.muted, fontSize = LqType.label)
                        }
                        DurationLabel(lesson.durationSec)
                    }
                    if (date != null) Text(date, color = LqColors.muted, fontSize = LqType.label)
                    if (lesson.isCourse && (lesson.lessonCount ?: 0) > 0) {
                        Text("${lesson.lessonCount} lessons", color = LqColors.muted, fontSize = LqType.label)
                    }
                }
                Spacer(Modifier.width(LqSpace.xs))
                LessonKind(lesson, showCount = false)
            }
        }
    }
}

@Composable
private fun RowAction(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        backgroundColor = LqColors.surfaceHigh,
        cornerRadius = LqRadius.control,
        minWidth = 48.dp,
        minHeight = 48.dp,
    ) {
        Icon(icon, contentDescription = localized(label), tint = tint, modifier = Modifier.size(20.dp))
    }
}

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
    LessonRowCard(
        lesson = entry.asLesson(),
        stats = stats,
        onClick = onPlay,
        current = current,
        onRemove = onRemove,
    ) {
        PlaybackButton(playing, loading, onPlay)
    }
}

@Composable
private fun PlaybackButton(playing: Boolean, loading: Boolean, onClick: () -> Unit) {
    val label = localized(
        when {
            loading -> "Loading audio…"
            playing -> "Pause"
            else -> "Play"
        },
    )
    IconButton(
        onClick = onClick,
        enabled = !loading,
        modifier = Modifier.semantics { contentDescription = label },
        backgroundColor = LqColors.blueStrong,
        cornerRadius = LqRadius.control,
        minWidth = 48.dp,
        minHeight = 48.dp,
    ) {
        if (loading) {
            CircularProgressIndicator(
                progress = null,
                size = 20.dp,
                strokeWidth = 2.dp,
                colors = ProgressIndicatorDefaults.progressIndicatorColors(
                    foregroundColor = Color.White,
                    disabledForegroundColor = Color.White,
                    backgroundColor = Color.Transparent,
                ),
            )
        } else {
            Icon(
                imageVector = if (playing) LqIcons.Pause else LqIcons.Play,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

private fun PlaylistEntry.asLesson() = LessonSummary(
    id = lessonId,
    title = title,
    imageUrl = imageUrl,
    audioUrl = audioUrl,
    durationSec = durationSec,
    level = level,
    newWordsCount = null,
    collectionTitle = collectionTitle,
    collectionId = null,
    isCompleted = false,
    isTaken = false,
)

private fun formatDay(millis: Long): String =
    java.time.Instant.ofEpochMilli(millis)
        .atZone(java.time.ZoneId.systemDefault())
        .toLocalDate()
        .toString()

private fun formatMs(milliseconds: Int): String {
    val totalSeconds = (milliseconds / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}
