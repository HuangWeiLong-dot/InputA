package com.inputa.next.feature.lesson

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.inputa.next.core.data.CurrentLesson
import com.inputa.next.core.data.LessonDetail
import com.inputa.next.core.data.LessonSummary
import com.inputa.next.core.data.LessonTextCache
import com.inputa.next.core.data.LessonWordStats
import com.inputa.next.core.data.LingqApi
import com.inputa.next.core.data.MIN_PLAUSIBLE_LESSON_TOKENS
import com.inputa.next.core.data.SessionStore
import com.inputa.next.core.data.WordCountSource
import com.inputa.next.core.data.computeLessonWordStats
import com.inputa.next.core.data.local.BookmarkStore
import com.inputa.next.core.data.local.LessonStatsCache
import com.inputa.next.core.data.local.LocalWordStore
import com.inputa.next.core.data.local.PlaylistStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LessonViewModel @Inject constructor(
    private val api: LingqApi,
    private val session: SessionStore,
    private val current: CurrentLesson,
    private val playlist: PlaylistStore,
    private val localWords: LocalWordStore,
    private val textCache: LessonTextCache,
    private val bookmarks: BookmarkStore,
    private val statsCache: LessonStatsCache,
) : ViewModel() {

    data class State(
        val loading: Boolean = true,
        val error: String? = null,
        val selected: LessonSummary? = null,
        val detail: LessonDetail? = null,
        val bookmarked: Boolean = false,
        val inPlaylist: Boolean = false,
        val notice: String? = null,
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val language: String get() = session.language()

    init {
        viewModelScope.launch {
            combine(bookmarks.revision, playlist.revision) { _, _ -> Unit }.collect {
                _state.update { state ->
                    val lesson = state.selected ?: return@update state
                    state.copy(bookmarked = bookmarks.isBookmarked(language, lesson.id),
                        inPlaylist = playlist.contains(language, lesson.id))
                }
            }
        }
        viewModelScope.launch {
            // collectLatest：用户连续点不同课程时，取消上一门课的加载，避免旧结果覆盖新课程。
            current.changes.collectLatest { lesson ->
                if (lesson == null) {
                    _state.update {
                        it.copy(
                            selected = null,
                            detail = null,
                            loading = false,
                            error = "No lesson selected",
                        )
                    }
                } else {
                    _state.update {
                        it.copy(
                            selected = lesson,
                            detail = null,
                            loading = true,
                            error = null,
                            bookmarked = bookmarks.isBookmarked(language, lesson.id),
                            inPlaylist = playlist.contains(language, lesson.id),
                            notice = null,
                        )
                    }
                    loadFor(lesson)
                }
            }
        }
    }

    fun load() {
        val lesson = _state.value.selected ?: current.lesson ?: return
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            loadFor(lesson)
        }
    }

    private suspend fun loadFor(lesson: LessonSummary) {
        val language = session.language()
        val result = runCatching { api.lessonDetail(language, lesson.id, lesson) }
        kotlinx.coroutines.currentCoroutineContext().ensureActive()
        if (language != session.language() || current.lesson != lesson) return
        var detail = result.getOrNull()
        // 只跟随课时详情中的明确内容 ID，避免失败后跳到无关合集的第一课。
        if (detail != null && detail.lesson.id != lesson.id && !detail.lesson.isCourse) {
            current.select(detail.lesson)
            return
        }
        // 详情页有正文：Total / Unique / New 一律按本机词库算，服务端数字只作缺省。
        // 词状态只写本地、不回写 LingQ，服务端统计必然与阅读器里的颜色对不上。
        val records = localWords.load(language)
        detail?.let { loaded ->
            val resolved = resolveStats(loaded.lesson.id, loaded.text, records)
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            if (language != session.language() || current.lesson != lesson) return
            if (resolved != null) {
                textCache.put(language, loaded.lesson.id, resolved.text)
                Log.d(
                    TAG,
                    "lesson=${loaded.lesson.id} source=${resolved.source} tokens=${resolved.stats.total} " +
                        "unique=${resolved.stats.unique} new=${resolved.stats.newWords} " +
                        "server=${loaded.totalWords}/${loaded.uniqueWords}/${loaded.newWords}",
                )
                detail = loaded.copy(
                    text = resolved.text,
                    totalWords = resolved.stats.total,
                    uniqueWords = resolved.stats.unique,
                    newWords = resolved.stats.newWords,
                    lesson = loaded.lesson.copy(newWordsCount = resolved.stats.newWords, localStats = resolved.stats),
                    wordCountSource = WordCountSource.Local,
                )
            } else {
                // 正文没拿到（刚导入的课常常只有 `processing` 之类的占位串）：保留服务端数字，
                // 并在详情页标注“服务端值”。绝不把 0/1 个 token 当成算出来的结果。
                Log.d(
                    TAG,
                    "lesson=${loaded.lesson.id} no plausible text; server numbers " +
                        "${loaded.totalWords}/${loaded.uniqueWords}/${loaded.newWords}",
                )
                detail = loaded.copy(
                    wordCountSource = WordCountSource.Server,
                    lesson = loaded.lesson.copy(
                        newWordsCount = loaded.newWords ?: loaded.lesson.newWordsCount,
                    ),
                )
            }
        }
        // 详情接口失败但本机有缓存正文时，仍然用本地词库把详情页填起来。
        if (detail == null) {
            val cachedText = textCache.get(language, lesson.id)
            val stats = cachedText?.let { statsFor("text-cache", lesson.id, it, records) }
            if (cachedText != null && stats != null) {
                detail = LessonDetail(
                    lesson = lesson.copy(newWordsCount = stats.newWords, localStats = stats),
                    description = null,
                    text = cachedText,
                    totalWords = stats.total,
                    uniqueWords = stats.unique,
                    newWords = stats.newWords,
                    wordCountSource = WordCountSource.Local,
                )
            }
        }
        // 打开/收藏/完成都属于本地记录，不再读写 LingQ。
        _state.update { state ->
            if (state.selected?.id != lesson.id) {
                state
            } else {
                state.copy(
                    loading = false,
                    detail = detail,
                    bookmarked = bookmarks.isBookmarked(language, lesson.id),
                    inPlaylist = playlist.contains(language, lesson.id),
                    error = result.exceptionOrNull()?.message,
                )
            }
        }
    }

    /** 已经确认可信的正文 + 它的来源，用于日志定位 1/1/1 这类异常。 */
    private data class ResolvedLessonText(
        val source: String,
        val text: String,
        val stats: LessonWordStats,
    )

    /**
     * 详情接口的 /text/ 有时返回空或统计字段；依次回落到本机缓存和阅读器同款 sentences 接口。
     * 每个来源都要过 [statsFor] 的可信度检查：只有 token 数达到下限的正文才算数，
     * 否则继续回落到下一个来源；全部失败就返回 null，让调用方保留服务端数字。
     */
    private suspend fun resolveStats(
        lessonId: Int,
        detailText: String?,
        records: Map<String, Int>,
    ): ResolvedLessonText? {
        if (!detailText.isNullOrBlank()) {
            statsFor("lesson-detail", lessonId, detailText, records)?.let { stats ->
                return ResolvedLessonText("lesson-detail", detailText, stats)
            }
        }
        val cached = textCache.get(language, lessonId)
        if (!cached.isNullOrBlank()) {
            statsFor("text-cache", lessonId, cached, records)?.let { stats ->
                return ResolvedLessonText("text-cache", cached, stats)
            }
        }
        val sentencesText = runCatching {
            api.sentences(language, lessonId).joinToString("\n") { it.text }
        }.getOrNull()
        if (!sentencesText.isNullOrBlank()) {
            statsFor("sentences-api", lessonId, sentencesText, records)?.let { stats ->
                return ResolvedLessonText("sentences-api", sentencesText, stats)
            }
        }
        Log.d(TAG, "lesson=$lessonId no source returned plausible text")
        return null
    }

    /**
     * 按本机词库算词数，同时校验正文可信度：少于 [MIN_PLAUSIBLE_LESSON_TOKENS] 个 token
     * 说明拿到的不是正文（占位串 / 被折成单词的残片），返回 null 并记日志，由调用方回落到服务端数字。
     *
     * 结果会写进 [LessonStatsCache]：签名同时覆盖正文（长度 + 哈希）和本机词库（规模 + 状态总和），
     * 任何一方变了签名就不再匹配，下次进入课程会重新计算。
     */
    private fun statsFor(
        source: String,
        lessonId: Int,
        text: String,
        records: Map<String, Int>,
    ): LessonWordStats? {
        val signature = statsSignature(text, records)
        statsCache.get(language, lessonId, signature)?.let { cached ->
            Log.d(TAG, "lesson=$lessonId source=$source cache-hit totals=${cached.total}")
            return cached.toStats()
        }
        val stats = computeLessonWordStats(api, text, language, records)
        if (stats.total < MIN_PLAUSIBLE_LESSON_TOKENS) {
            Log.d(
                TAG,
                "lesson=$lessonId source=$source rejected: tokens=${stats.total} chars=${text.length}",
            )
            return null
        }
        statsCache.put(language, lessonId, signature, stats)
        return stats
    }

    /** 正文和本机词库的指纹；词状态是 map，用规模 + 总和近似即可覆盖日常改动。 */
    private fun statsSignature(text: String, records: Map<String, Int>): String {
        val statusSum = records.values.sumOf { it.toLong() }
        return "${text.length}:${text.hashCode()}:${records.size}:$statusSum"
    }

    fun addToPlaylist() {
        val lesson = currentLessonSummary() ?: return
        val added = playlist.add(language, lesson)
        _state.update {
            it.copy(
                inPlaylist = true,
                notice = if (added) "Added to playlist" else "Already in playlist",
            )
        }
    }

    fun toggleBookmark() {
        val lesson = currentLessonSummary() ?: return
        val target = bookmarks.set(language, lesson, !bookmarks.isBookmarked(language, lesson))
        _state.update {
            it.copy(bookmarked = target, notice = if (target) "Saved to bookmarks" else "Bookmark removed")
        }
    }

    fun markComplete() {
        _state.update { state ->
            val detail = state.detail
            state.copy(
                notice = "Lesson marked complete",
                detail = if (detail != null) {
                    detail.copy(lesson = detail.lesson.copy(isCompleted = true))
                } else {
                    detail
                },
            )
        }
    }

    fun consumeNotice() = _state.update { it.copy(notice = null) }

    private fun currentLessonSummary(): LessonSummary? =
        _state.value.detail?.lesson ?: _state.value.selected ?: current.lesson

    private companion object {
        /** logcat 过滤用：`adb logcat -s LessonStats` 可以直接看到正文来源和词数。 */
        const val TAG = "LessonStats"
    }
}
