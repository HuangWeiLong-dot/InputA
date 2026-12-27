package com.inputa.next.feature.playlist

import com.inputa.next.core.data.LessonTextCache
import com.inputa.next.core.data.LessonWordStats
import com.inputa.next.core.data.LingqApi
import com.inputa.next.core.data.computeLessonWordStats
import com.inputa.next.core.data.local.LocalWordStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
    private val textCache: LessonTextCache,
    private val localWords: LocalWordStore,
    private val api: LingqApi,
    private val store: PlaylistStore,
    private val localLessons: LocalLessonStore,
    private val importHistory: ImportHistoryStore,
    private val bookmarks: BookmarkStore,
    private val session: SessionStore,
    private val player: LessonPlayer,
) : ViewModel() {

    private val language: String get() = session.language()
    val isGuest get() = session.isGuest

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
        session.guestChanges,
    ) { lang, all, guest ->
        val code = normalizeLanguage(lang)
        all.filter { it.guest == guest && normalizeLanguage(it.language) == code }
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

    private val _counts = MutableStateFlow<Map<Int, LessonWordStats>>(emptyMap())
    val counts = _counts.asStateFlow()

    suspend fun refreshCounts(
        saved: List<LessonSummary>,
        queue: List<PlaylistEntry>,
        custom: List<LocalLesson>,
        imported: List<ImportedLesson>,
    ) {
        val lang = language
        _counts.value = emptyMap()
        val calculated = withContext(Dispatchers.Default) {
            val records = localWords.load(lang)
            val ids = saved.filterNot { it.isCourse }.map { it.id } +
                queue.map { it.lessonId } + imported.map { it.lessonId }
            val texts = ids.distinct().mapNotNull { id -> textCache.get(lang, id)?.let { id to it } }.toMap()
            val local = custom.filter { normalizeLanguage(it.language) == lang }.associate { it.id to it.text }
            (texts + local).filterValues { it.isNotBlank() }.mapValues { computeLessonWordStats(api, it.value, lang, records) }
        }
        if (lang == language) _counts.value = calculated
    }

    fun refreshBookmarks() {
        _bookmarks.value = bookmarks.list(session.language())
    }

    fun removeBookmark(lesson: LessonSummary) {
        bookmarks.remove(session.language(), lesson)
        refreshBookmarks()
    }

    /** 移除导入记录（不动 LingQ 服务端课程）。 */
    fun deleteCustom(lessonId: Int) = localLessons.remove(lessonId)

    fun removeImported(lessonId: Int) = importHistory.remove(language, lessonId)
    val playerState = player.state

    init {
        viewModelScope.launch { bookmarks.revision.collect { refreshBookmarks() } }
    }

    fun play(entry: PlaylistEntry) = player.playFromPlaylist(entry)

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

    fun playNext() = player.skip(1)

    fun playPrevious() = player.skip(-1)

    fun clearError() = player.clearError()
}
