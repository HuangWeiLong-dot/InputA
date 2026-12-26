package com.inputa.next.feature.course

import com.inputa.next.core.data.local.LessonCompletionStore
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.inputa.next.core.data.CourseDetail
import com.inputa.next.core.data.CurrentCourse
import com.inputa.next.core.data.LessonSummary
import com.inputa.next.core.data.LessonTextCache
import com.inputa.next.core.data.LingqApi
import com.inputa.next.core.data.SessionStore
import com.inputa.next.core.data.countLessonTerms
import com.inputa.next.core.data.local.BookmarkStore
import com.inputa.next.core.data.local.LocalWordStore
import com.inputa.next.core.data.local.PlaylistStore
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class CourseViewModel @Inject constructor(
    private val api: LingqApi,
    private val session: SessionStore,
    private val completion: LessonCompletionStore,
    private val current: CurrentCourse,
    private val localWords: LocalWordStore,
    private val textCache: LessonTextCache,
    private val bookmarks: BookmarkStore,
    private val playlist: PlaylistStore,
) : ViewModel() {

    data class State(
        val loading: Boolean = true,
        val error: String? = null,
        val course: LessonSummary? = null,
        val detail: CourseDetail? = null,
        val bookmarked: Boolean = false,
        val inPlaylist: Boolean = false,
        val notice: String? = null,
    )

    private data class CachedDetail(
        val detail: CourseDetail,
        val loadedAtNanos: Long,
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()
    val completionRevision = completion.revision
    fun completed(lesson: LessonSummary): Boolean = completion.completed(session.language(), lesson)
    private var loadJob: Job? = null
    private var generation = 0L
    private val detailCache = object : LinkedHashMap<String, CachedDetail>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CachedDetail>?): Boolean =
            size > MAX_CACHED_COURSES
    }

    init {
        viewModelScope.launch {
            current.changes.collect { course ->
                if (course == null) {
                    loadJob?.cancel()
                    generation++
                    detailCache.clear()
                    _state.update { State(loading = false) }
                } else {
                    startLoad(course, forceNetwork = false)
                }
            }
        }
        viewModelScope.launch {
            playlist.revision.collect {
                val lessons = _state.value.detail?.lessons.orEmpty()
                if (lessons.isEmpty()) return@collect
                val language = session.language()
                val ids = lessons.map { it.id }
                _state.update { state ->
                    state.copy(inPlaylist = playlist.containsAll(language, ids))
                }
            }
        }
    }

    fun load() {
        val course = _state.value.course ?: current.course ?: return
        startLoad(course, forceNetwork = true)
    }

    fun toggleBookmark() {
        val summary = courseBookmarkSummary() ?: return
        val language = session.language()
        val target = bookmarks.set(language, summary, !_state.value.bookmarked)
        _state.update {
            it.copy(
                bookmarked = target,
                notice = if (target) "Saved to bookmarks" else "Bookmark removed",
            )
        }
    }

    fun addToPlaylist() {
        val detail = _state.value.detail ?: return
        val courseTitle = detail.title
        val lessons = detail.lessons.map { lesson ->
            lesson.copy(
                isCourse = false,
                collectionTitle = lesson.collectionTitle?.takeIf { it.isNotBlank() } ?: courseTitle,
                collectionId = lesson.collectionId ?: detail.id,
            )
        }
        if (lessons.isEmpty()) {
            _state.update { it.copy(notice = "No lessons to add") }
            return
        }
        val language = session.language()
        val added = playlist.addAll(language, lessons)
        _state.update {
            it.copy(
                inPlaylist = playlist.containsAll(language, lessons.map { lesson -> lesson.id }),
                notice = if (added > 0) "Added to playlist" else "Already in playlist",
            )
        }
    }

    fun consumeNotice() = _state.update { it.copy(notice = null) }

    private fun startLoad(course: LessonSummary, forceNetwork: Boolean) {
        loadJob?.cancel()
        val requestId = ++generation
        val language = session.language()
        val cached = detailCache[cacheKey(language, course)]
        val sameCourse = _state.value.course.let { selected ->
            selected?.id == course.id && selected.libraryId == course.libraryId
        }
        val visibleDetail = cached?.detail ?: _state.value.detail.takeIf { sameCourse }
        val bookmarkSummary = courseBookmarkSummary(course, visibleDetail)
        _state.update {
            it.copy(
                loading = visibleDetail == null,
                error = null,
                course = course,
                detail = visibleDetail,
                bookmarked = bookmarks.isBookmarked(language, bookmarkSummary),
                inPlaylist = visibleDetail?.lessons
                    ?.map { lesson -> lesson.id }
                    ?.let { ids -> playlist.containsAll(language, ids) }
                    ?: false,
                notice = null,
            )
        }
        loadJob = viewModelScope.launch {
            loadFor(course, language, requestId, forceNetwork, cached)
        }
    }

    private suspend fun loadFor(
        course: LessonSummary,
        language: String,
        requestId: Long,
        forceNetwork: Boolean,
        cached: CachedDetail?,
    ) {
        if (cached != null) {
            val decorated = withLocalCounts(cached.detail, language)
            _state.update { state ->
                if (isCurrent(state, course, language, requestId)) {
                    state.copy(
                        detail = decorated,
                        loading = false,
                        bookmarked = bookmarks.isBookmarked(language, courseBookmarkSummary(course, decorated)),
                        inPlaylist = playlist.containsAll(language, decorated.lessons.map { it.id }),
                    )
                } else {
                    state
                }
            }
            val ageNanos = System.nanoTime() - cached.loadedAtNanos
            if (!forceNetwork && ageNanos < CACHE_TTL_NANOS) return
        }

        val result = request { api.courseDetail(language, course) }
        val loaded = result.getOrNull()
        if (loaded != null && loaded.lessons.isNotEmpty()) {
            detailCache[cacheKey(language, course)] = CachedDetail(loaded, System.nanoTime())
        }
        val usableLoaded = loaded?.let {
            if (cached != null && it.lessons.isEmpty() && cached.detail.lessons.isNotEmpty()) {
                cached.detail
            } else {
                it
            }
        }
        val detail = usableLoaded?.let { withLocalCounts(it, language) }
        _state.update { state ->
            if (isCurrent(state, course, language, requestId)) {
                val resolved = detail ?: state.detail
                state.copy(
                    loading = false,
                    detail = resolved,
                    error = result.exceptionOrNull()?.message?.takeIf { detail == null },
                    bookmarked = bookmarks.isBookmarked(
                        language,
                        courseBookmarkSummary(course, resolved),
                    ),
                    inPlaylist = resolved?.lessons
                        ?.map { it.id }
                        ?.let { ids -> playlist.containsAll(language, ids) }
                        ?: false,
                )
            } else {
                state
            }
        }
    }

    private fun courseBookmarkSummary(): LessonSummary? {
        val selected = _state.value.course ?: return null
        return courseBookmarkSummary(selected, _state.value.detail)
    }

    private fun courseBookmarkSummary(
        course: LessonSummary,
        detail: CourseDetail?,
    ): LessonSummary {
        val collectionId = detail?.id ?: course.libraryId ?: course.id
        return course.copy(
            title = detail?.title ?: course.title,
            imageUrl = detail?.imageUrl ?: course.imageUrl,
            level = detail?.level ?: course.level,
            isCourse = true,
            lessonCount = detail?.lessons?.size?.takeIf { it > 0 } ?: course.lessonCount,
            libraryId = collectionId,
            collectionTitle = null,
            collectionId = null,
        )
    }

    private suspend fun withLocalCounts(detail: CourseDetail, language: String): CourseDetail {
        val records = withContext(Dispatchers.IO) { localWords.load(language) }
        return withContext(Dispatchers.Default) {
            val allTerms = mutableListOf<String>()
            var complete = detail.lessons.isNotEmpty()
            val lessons = detail.lessons.map { item ->
                val lesson = item.copy(
                    collectionId = item.collectionId ?: detail.id,
                    collectionTitle = item.collectionTitle ?: detail.title,
                )
                val text = textCache.get(language, lesson.id)
                if (text == null) {
                    complete = false
                    return@map lesson
                }
                val terms = api.tokenizeWords(text, language).map { it.text }
                if (terms.isEmpty()) {
                    complete = false
                    return@map lesson
                }
                allTerms.addAll(terms)
                val stats = countLessonTerms(terms, records)
                lesson.copy(newWordsCount = stats.newWords, localStats = stats)
            }
            // 跨课时去重，只有每一课都有正文才展示整门课程的本机统计。
            val aggregate = if (complete) {
                countLessonTerms(allTerms, records)
            } else null
            detail.copy(lessons = lessons, localStats = aggregate)
        }
    }

    private fun isCurrent(
        state: State,
        course: LessonSummary,
        language: String,
        requestId: Long,
    ): Boolean = requestId == generation &&
        session.language() == language &&
        state.course?.id == course.id &&
        state.course?.libraryId == course.libraryId

    private fun cacheKey(language: String, course: LessonSummary): String =
        "$language:${course.libraryId ?: course.id}"

    private suspend fun <T> request(block: suspend () -> T): Result<T> =
        try {
            Result.success(block())
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Result.failure(error)
        }

    private companion object {
        const val MAX_CACHED_COURSES = 8
        val CACHE_TTL_NANOS = TimeUnit.MINUTES.toNanos(5)
    }
}
