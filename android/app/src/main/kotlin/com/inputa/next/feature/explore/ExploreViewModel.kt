package com.inputa.next.feature.explore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.inputa.next.core.data.ExploreProvider
import com.inputa.next.core.data.LessonSummary
import com.inputa.next.core.data.LessonTextCache
import com.inputa.next.core.data.LingqApi
import com.inputa.next.core.data.SessionStore
import com.inputa.next.core.data.ShelfSection
import com.inputa.next.core.data.computeLessonWordStats
import com.inputa.next.core.data.local.LocalWordStore
import com.inputa.next.core.data.local.SettingsStore
import com.inputa.next.core.data.sortedForDisplay
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class ExploreViewModel @Inject constructor(
    private val api: LingqApi,
    private val session: SessionStore,
    private val settings: SettingsStore,
    private val localWords: LocalWordStore,
    private val textCache: LessonTextCache,
) : ViewModel() {

    data class State(
        val query: String = "",
        val level: Int? = null,
        val providers: List<ExploreProvider> = emptyList(),
        val providerId: String? = null,
        val loading: Boolean = true,
        val error: String? = null,
        val shelves: List<ShelfSection> = emptyList(),
        val lessons: List<LessonSummary> = emptyList(),
        val hasLoaded: Boolean = false,
    ) {
        /** 没有关键词、没有来源筛选时才是书架模式。 */
        val showingShelves: Boolean get() = query.isBlank() && providerId == null
    }

    private val _state = MutableStateFlow(
        State(level = session.courseLevel(session.language())),
    )
    val state: StateFlow<State> = _state.asStateFlow()

    val lessonSort = settings.lessonSort

    private var searchJob: Job? = null
    private var providersJob: Job? = null
    /** 当前 providers 对应的学习语言；切语言后必须重新加载。 */
    private var providersLanguage: String? = null
    private var generation = 0

    /** 上一次加载用的学习语言；换语言后旧筛选条件全部作废。 */
    private var loadedLanguage: String? = null

    fun toggleLessonSort() {
        settings.toggleLessonSort()
        val sort = settings.lessonSort.value
        _state.update { state ->
            state.copy(
                shelves = state.shelves.map { shelf ->
                    shelf.copy(lessons = shelf.lessons.sortedForDisplay(sort))
                },
                lessons = state.lessons.sortedForDisplay(sort),
            )
        }
    }

    /** 输入时防抖，避免每敲一个字都打一次搜索接口。 */
    fun setQuery(value: String) {
        if (_state.value.query == value) return
        _state.update { it.copy(query = value) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            if (value.isNotBlank()) delay(350)
            load()
        }
    }

    fun setLevel(level: Int?) {
        if (_state.value.level == level) return
        session.saveLanguageLevel(session.language(), level)
        _state.update { it.copy(level = level) }
        refresh()
    }

    fun setProvider(providerId: String?) {
        if (_state.value.providerId == providerId) return
        _state.update { it.copy(providerId = providerId) }
        refresh()
    }

    fun refresh() {
        searchJob?.cancel()
        searchJob = viewModelScope.launch { load() }
    }

    private suspend fun load() {
        val language = session.language()
        // 换了学习语言：旧的来源筛选 / 搜索词对新语言毫无意义，
        // 不清掉的话会带着上一个语言的 provider 去搜，页面就是空的。
        if (loadedLanguage != null && loadedLanguage != language) {
            providersJob?.cancel()
            providersJob = null
            providersLanguage = null
            _state.update {
                it.copy(
                    query = "",
                    providerId = null,
                    providers = emptyList(),
                    shelves = emptyList(),
                    lessons = emptyList(),
                    level = null,
                )
            }
        }
        loadedLanguage = language
        // 首页滑块改了等级后，回到资料库也要跟着变。
        val storedLevel = session.courseLevel(language)
        if (_state.value.level != storedLevel) {
            _state.update { it.copy(level = storedLevel) }
        }
        val snapshot = _state.value
        val token = ++generation
        _state.update { it.copy(loading = true, error = null) }

        // 来源胶囊单独加载，不阻塞书架/搜索结果。
        loadProviders(language)

        val words = localWords.load(language)
        val shelvesMode = snapshot.showingShelves
        var shelves: List<ShelfSection> = emptyList()
        var lessons: List<LessonSummary> = emptyList()
        var error: String? = null

        if (shelvesMode) {
            val shelvesResult = fetch { api.shelfSections(language, snapshot.level) }
            val sections = shelvesResult.getOrNull().orEmpty()
            if (sections.isNotEmpty()) {
                val mapped = sections.map { shelf ->
                    shelf.copy(lessons = shelf.lessons.map { it.withLocalCounts(language, words) })
                }
                // 书架是 LingQ 按学习历史推的，换语言或长期没用时会很薄。
                // 内容太少就再拉一页全部资源补在后面，避免「全部来源」只有几篇。
                val total = mapped.sumOf { it.lessons.size }
                if (total < MIN_SHELF_LESSONS) {
                    // 补充页也必须遵守当前等级，否则用户以为筛选生效却混进别的等级。
                    val extra = fetch { api.searchLessons(language, level = snapshot.level, pageSize = 40) }
                        .getOrNull()
                        .orEmpty()
                        .map { it.withLocalCounts(language, words) }
                    val seen = mapped.flatMap { it.lessons }.mapTo(HashSet()) { it.displayKey }
                    val add = extra.filter { seen.add(it.displayKey) }
                    shelves = if (add.isEmpty()) mapped else mapped + ShelfSection("All resources", add)
                } else {
                    shelves = mapped
                }
            } else {
                // shelves 为空或失败时，只用「同一个等级」搜一页兜底，不再静默放宽到全部等级：
                // 否则 UI 会显示 All、结果却可能来自旧等级，而且再点 All 还会因 level 已是 null 而早退。
                val fallback = fetch {
                    api.searchLessons(language, level = snapshot.level, pageSize = 40)
                }
                val all = fallback.getOrNull().orEmpty()
                val mapped = all
                    .map { it.withLocalCounts(language, words) }
                shelves = if (mapped.isEmpty()) emptyList() else listOf(ShelfSection("All resources", mapped))
                if (mapped.isEmpty()) {
                    error = shelvesResult.exceptionOrNull()?.message
                        ?: fallback.exceptionOrNull()?.message
                }
            }
        } else {
            val lessonsResult = fetch {
                api.searchLessons(
                    language = language,
                    query = snapshot.query.trim().ifBlank { null },
                    level = snapshot.level,
                    provider = snapshot.providerId,
                    pageSize = 40,
                )
            }
            // 该等级没有结果就保留选中等级，交给现有空态；不再去掉等级偷偷重搜。
            lessons = lessonsResult.getOrNull().orEmpty()
                .map { it.withLocalCounts(language, words) }
            error = lessonsResult.exceptionOrNull()?.message
        }
        if (token != generation || session.language() != language) return
        if (snapshot.level != session.courseLevel(language)) {
            refresh()
            return
        }
        val sort = settings.lessonSort.value

        _state.update { state ->
            // 用户已经改了条件，旧请求的结果直接丢弃。
            if (state.query != snapshot.query ||
                state.level != snapshot.level ||
                state.providerId != snapshot.providerId
            ) {
                state
            } else {
                state.copy(
                    loading = false,
                    hasLoaded = true,
                    level = snapshot.level,
                    shelves = shelves.map { it.copy(lessons = it.lessons.sortedForDisplay(sort)) },
                    lessons = lessons.sortedForDisplay(sort),
                    error = error,
                )
            }
        }
    }

    /** 来源胶囊单独加载；失败就只保留 All resources，不影响课程。 */
    private fun loadProviders(language: String) {
        // 同一个语言已经有结果或正在加载才跳过：否则切语言后旧的 job 还 active，
        // 新语言的 provider 就永远不加载。
        if (providersLanguage == language &&
            (_state.value.providers.isNotEmpty() || providersJob?.isActive == true)
        ) {
            return
        }
        providersJob?.cancel()
        providersLanguage = language
        providersJob = viewModelScope.launch {
            val providers = fetch { api.featuredProviders(language) }.getOrDefault(emptyList())
            if (providers.isNotEmpty() && session.language() == language) {
                _state.update { it.copy(providers = providers) }
            }
        }
    }

    /** 卡片上的 new words 用本机词库算；没有缓存正文的课程保留服务端数字。 */
    private fun LessonSummary.withLocalCounts(
        language: String,
        records: Map<String, Int>,
    ): LessonSummary {
        if (isCourse) return this
        val text = textCache.get(language, id) ?: return this
        val stats = computeLessonWordStats(api, text, language, records)
        return copy(newWordsCount = stats.newWords, localStats = stats)
    }

    /** runCatching 会吞掉协程取消；这里把取消继续抛出去，避免旧请求写回状态。 */
    private suspend fun <T> fetch(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: Exception) {
        Result.failure(error)
    }

    private companion object {
        /** 书架里的课程少于这个数就补一页「全部资源」。 */
        const val MIN_SHELF_LESSONS = 12
    }
}
