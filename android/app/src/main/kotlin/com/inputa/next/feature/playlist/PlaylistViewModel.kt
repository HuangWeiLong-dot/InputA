package com.inputa.next.feature.playlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.inputa.next.core.data.LessonSummary
import com.inputa.next.core.data.PlaylistEntry
import com.inputa.next.core.data.SessionStore
import com.inputa.next.core.data.local.BookmarkStore
import com.inputa.next.core.data.local.ImportHistoryStore
import com.inputa.next.core.data.local.ImportedLesson
import com.inputa.next.core.data.local.LocalLesson
import com.inputa.next.core.data.local.LocalLessonStore
import com.inputa.next.core.data.local.PlaylistStore
import com.inputa.next.core.data.normalizeLanguage
import com.inputa.next.core.media.LessonPlayer
import com.inputa.next.core.media.RepeatMode
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class PlaylistViewModel @Inject constructor(
    private val store: PlaylistStore,
    private val localLessons: LocalLessonStore,
    private val importHistory: ImportHistoryStore,
    private val bookmarks: BookmarkStore,
    private val session: SessionStore,
    private val player: LessonPlayer,
) : ViewModel() {

    private val language: String get() = session.language()

    /** 当前学习语言下的播放列表。 */
    val items: StateFlow<List<PlaylistEntry>> = combine(
        session.languageChanges,
        store.revision,
    ) { lang, _ -> store.list(lang) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), store.list(session.language()))

    /** 本机自定义课程（Lessons 页 Custom 分组）；只显示活动语言。 */
    val customLessons: StateFlow<List<LocalLesson>> = combine(
        session.languageChanges,
        localLessons.items,
    ) { lang, all ->
        val code = normalizeLanguage(lang)
        all.filter { normalizeLanguage(it.language) == code }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        localLessons.forLanguage(session.language()),
    )

    /** 导入历史（Lessons 页 Imported 分组），点行走 LingQ 课程预览；按活动语言分桶。 */
    val importedLessons: StateFlow<List<ImportedLesson>> = combine(
        session.languageChanges,
        importHistory.revision,
    ) { lang, _ -> importHistory.list(lang) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            importHistory.list(session.language()),
        )

    /**
     * 本机书签（原独立 Saved 页，现并入 Lessons）。
     * BookmarkStore 无 Flow；进页 / 返回时由 [refreshBookmarks] 拉取。
     */
    private val _bookmarks = MutableStateFlow<List<LessonSummary>>(emptyList())
    val bookmarkedLessons: StateFlow<List<LessonSummary>> = _bookmarks.asStateFlow()

    fun refreshBookmarks() {
        _bookmarks.value = bookmarks.list(session.language())
    }

    fun removeBookmark(lesson: LessonSummary) {
        bookmarks.remove(session.language(), lesson)
        refreshBookmarks()
    }

    /** 移除导入记录（不动 LingQ 服务端课程）。 */
    fun removeImported(lessonId: Int) = importHistory.remove(language, lessonId)
    val playerState = player.state

    private var advancedFor: Int? = null

    init {
        viewModelScope.launch { bookmarks.revision.collect { refreshBookmarks() } }
        viewModelScope.launch {
            player.state.collect { state ->
                val entry = state.entry ?: return@collect
                val ended = !state.playing &&
                    state.durationMs > 0 &&
                    state.positionMs >= state.durationMs - 800
                if (ended && advancedFor != entry.lessonId) {
                    advancedFor = entry.lessonId
                    when (state.repeatMode) {
                        // 单曲循环由 LessonPlayer 在 completion 里自行重播。
                        RepeatMode.One -> Unit
                        RepeatMode.All -> playNext(entry)
                        // 关闭循环：顺序播下一首，列表播完就停。
                        RepeatMode.Off -> playNextLinear(entry)
                    }
                }
            }
        }
    }

    fun play(entry: PlaylistEntry) {
        advancedFor = null
        player.play(entry)
    }

    fun toggle() = player.toggle()

    fun stop() = player.stop()

    fun remove(lessonId: Int) {
        if (player.state.value.entry?.lessonId == lessonId) player.stop()
        store.remove(language, lessonId)
    }

    fun clear() {
        player.stop()
        store.clear(language)
    }

    fun playNext(current: PlaylistEntry? = player.state.value.entry) {
        val list = items.value
        if (list.isEmpty()) return
        val index = list.indexOfFirst { it.lessonId == current?.lessonId }
        val next = list.getOrNull(index + 1) ?: list.first()
        if (next.lessonId != current?.lessonId) {
            advancedFor = null
            player.play(next)
        }
    }

    /** 循环关闭时的自动推进：不回绕，当前课不在列表或已到末尾就停。 */
    private fun playNextLinear(current: PlaylistEntry) {
        val list = items.value
        val index = list.indexOfFirst { it.lessonId == current.lessonId }
        if (index < 0) return
        val next = list.getOrNull(index + 1) ?: return
        if (next.lessonId != current.lessonId) {
            advancedFor = null
            player.play(next)
        }
    }

    fun playPrevious() {
        val list = items.value
        val current = player.state.value.entry ?: return
        val index = list.indexOfFirst { it.lessonId == current.lessonId }
        val previous = list.getOrNull(index - 1) ?: list.last()
        if (previous.lessonId != current.lessonId) {
            advancedFor = null
            player.play(previous)
        }
    }

    fun clearError() = player.clearError()
}
