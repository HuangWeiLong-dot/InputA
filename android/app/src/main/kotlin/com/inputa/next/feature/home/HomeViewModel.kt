package com.inputa.next.feature.home

import com.inputa.next.core.data.local.LessonCompletionStore
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.inputa.next.core.data.CurrentCourse
import com.inputa.next.core.data.CurrentLesson
import com.inputa.next.core.data.HomeShelves
import com.inputa.next.core.data.LearningLanguage
import com.inputa.next.core.data.LessonSummary
import com.inputa.next.core.data.LessonTextCache
import com.inputa.next.core.data.LingqApi
import com.inputa.next.core.data.SessionStore
import com.inputa.next.core.data.computeLessonWordStats
import com.inputa.next.core.data.local.LastLessonStore
import com.inputa.next.core.data.local.LocalWordStore
import com.inputa.next.core.data.local.SettingsStore
import com.inputa.next.core.data.normalizeLanguage
import com.inputa.next.core.data.toPlaylistEntry
import com.inputa.next.core.media.LessonPlayer
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

/**
 * 首页只从 LingQ 取课程内容；词汇/学习记录全部读本地。
 */
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val api: LingqApi,
    private val session: SessionStore,
    private val completion: LessonCompletionStore,
    private val localWords: LocalWordStore,
    settings: SettingsStore,
    private val textCache: LessonTextCache,
    private val lastLessonStore: LastLessonStore,
    private val currentLesson: CurrentLesson,
    private val currentCourse: CurrentCourse,
    private val player: LessonPlayer,
) : ViewModel() {

    data class State(
        val loading: Boolean = true,
        val refreshing: Boolean = false,
        val error: String? = null,
        val languageCode: String = "en",
        val languageName: String = "EN",
        val languageLevel: Int? = null,
        val knownCount: Int = 0,
        val inputaCount: Int = 0,
        val ignoredCount: Int = 0,
        val learnedToday: Int = 0,
        val advancedCount: Int = 0,
        val languages: List<LearningLanguage> = emptyList(),
        val languagesLoading: Boolean = false,
        val continueLessons: List<LessonSummary> = emptyList(),
        val miniStories: List<LessonSummary> = emptyList(),
        val storiesError: String? = null,
        val guidedCourses: List<LessonSummary> = emptyList(),
        val guidedLevel: Int = 1,
        val guidedLoading: Boolean = false,
        val guidedError: String? = null,
        val lastLesson: LessonSummary? = null,
        val audioError: String? = null,
    )

    private val _state = MutableStateFlow(State(languageCode = session.language(), languageLevel = session.courseLevel(session.language())))
    val state: StateFlow<State> = _state.asStateFlow()
    val dailyGoal = settings.dailyGoal
    private var loadJob: Job? = null
    private var loadedUsername: String? = null

    val playerState = player.state
    private var audioJob: Job? = null
    private var guidedJob: Job? = null
    private val loadedLevels = mutableSetOf<Int>()
    private var shelves: HomeShelves? = null
    val completionRevision = completion.revision
    fun completed(lesson: LessonSummary): Boolean = completion.completed(state.value.languageCode, lesson)


    fun selectGuidedLevel(level: Int) {
        val language = session.language()
        val state = _state.value
        val directory = shelves ?: return
        if (state.languageCode != language || level !in 1..6 || state.loading) return
        guidedJob?.cancel()
        val needsLoad = level !in loadedLevels && state.guidedCourses.none { it.level == level }
        _state.update { it.copy(guidedLevel = level, guidedLoading = needsLoad, guidedError = null) }
        if (!needsLoad) return
        guidedJob = viewModelScope.launch {
            val result = request { api.guidedCourses(language, level, directory) }
            if (session.language() != language || _state.value.guidedLevel != level) return@launch
            if (result.isSuccess) loadedLevels += level
            _state.update {
                it.copy(
                    guidedCourses = it.guidedCourses + result.getOrDefault(emptyList()),
                    guidedLoading = false,
                    guidedError = result.exceptionOrNull()?.message,
                )
            }
        }
    }

    fun playPause(lesson: LessonSummary) {
        val language = session.language()
        if (_state.value.languageCode != language || audioJob?.isActive == true) return
        _state.update { it.copy(audioError = null) }
        if (player.state.value.entry?.lessonId == lesson.id) {
            player.toggle()
            return
        }
        audioJob = viewModelScope.launch {
            val url = lesson.audioUrl?.takeIf { it.isNotBlank() }
                ?: request { api.lessonAudioUrl(language, lesson.id) }.getOrNull()
            if (session.language() != language || _state.value.lastLesson?.id != lesson.id) return@launch
            if (url.isNullOrBlank()) {
                _state.update { it.copy(audioError = "This lesson has no audio.") }
            } else {
                player.play(lesson.toPlaylistEntry().copy(audioUrl = url))
            }
        }
    }

    val isGuest get() = session.isGuest

    fun onEnterHome() {
        if (isGuest) {
            load(refresh = true)
            return
        }
        val language = session.language()
        val current = _state.value
        if (loadJob == null || loadedUsername != session.username() ||
            current.languageCode != language || current.languageLevel != session.courseLevel(language)
        ) {
            load()
            return
        }
        // 回到首页只同步本机阅读进度和词数，保留网络列表及其滚动位置。
        if (loadJob?.isActive == true) return
        viewModelScope.launch {
            val local = withContext(Dispatchers.IO) { localState(language, localWords.load(language)) }
            if (language == session.language()) updateLocalState(local)
        }
    }

    private fun localState(language: String, words: Map<String, Int>): State = State(
        languageCode = language,
        languageName = LanguageNames[language] ?: language.uppercase(),
        knownCount = words.values.count { it == 0 },
        inputaCount = words.values.count { it in 1..4 },
        ignoredCount = words.values.count { it == -1 },
        learnedToday = localWords.todayLearned(language),
        advancedCount = words.values.count { it in 3..4 },
        lastLesson = if (isGuest) null else lastLessonStore.load(language)?.withLocalCounts(language, words),
    )

    private fun updateLocalState(local: State) {
        _state.update { state ->
            state.copy(
                languageCode = local.languageCode,
                languageName = local.languageName,
                knownCount = local.knownCount,
                inputaCount = local.inputaCount,
                ignoredCount = local.ignoredCount,
                learnedToday = local.learnedToday,
                advancedCount = local.advancedCount,
                lastLesson = local.lastLesson,
            )
        }
    }

    /** 语言选择页的等级滑块：null = 全部等级。 */
    fun setLanguageLevel(level: Int?) {
        session.saveLanguageLevel(session.language(), level)
        load(refresh = true)
    }

    fun load(refresh: Boolean = false) {
        loadJob?.cancel()
        loadedUsername = session.username()
        guidedJob?.cancel()
        loadedLevels.clear()
        shelves = null
        loadJob = viewModelScope.launch {
            val language = session.language()
            val storedLevel = session.storedLanguageLevel(language)
            val selectedLevel = session.courseLevel(language)
            val previousState = _state.value
            val languageChanged = previousState.languageCode != language
            val levelChanged = selectedLevel != previousState.languageLevel
            _state.update {
                it.copy(
                    loading = languageChanged || levelChanged || !refresh,
                    languageLevel = selectedLevel,
                    refreshing = refresh && !languageChanged,
                    error = null,
                    languagesLoading = it.languages.isEmpty(),
                    continueLessons = if (languageChanged) emptyList() else it.continueLessons,
                    lastLesson = if (languageChanged) null else it.lastLesson,
                    audioError = null,
                    storiesError = null,
                    miniStories = if (languageChanged) emptyList() else it.miniStories,
                    guidedCourses = if (languageChanged) emptyList() else it.guidedCourses,
                    guidedLevel = selectedLevel ?: 1,
                    guidedLoading = false,
                    guidedError = null,
                )
            }

            val (local, records) = withContext(Dispatchers.IO) {
                val words = localWords.load(language)
                localState(language, words) to words
            }
            if (isGuest) {
                val languages = localLanguages(language, records, emptyList())
                if (isGuest && language == session.language()) {
                    _state.value = local.copy(loading = false, languages = languages)
                }
                return@launch
            }
            updateLocalState(local)

            coroutineScope {
                val continueDeferred = async { request { api.continueStudying(language) } }
                val languagesDeferred = async {
                    // 语言等级只用于展示和首次推荐筛选，慢接口不能阻塞继续学习列表。
                    request { withTimeoutOrNull(4_000) { api.learningLanguages() } }
                        .getOrNull()
                        .orEmpty()
                }
                val languageListDeferred = async {
                    val remote = languagesDeferred.await()
                    localLanguages(language, records, remote)
                }
                val shelvesDeferred = async { request { api.homeShelves(language) } }
                val levelDeferred = async {
                    if (storedLevel == null) {
                        val suggested = languagesDeferred.await().firstOrNull { it.code == language }?.level
                        session.rememberSuggestedLevel(language, suggested)
                    }
                    session.courseLevel(language)
                }

                val continueResult = continueDeferred.await()
                val continueLessons = withContext(Dispatchers.Default) {
                    continueResult.getOrDefault(emptyList()).map { it.withLocalCounts(language, records) }
                }
                _state.update { state ->
                    if (state.languageCode != language) {
                        state
                    } else {
                        state.copy(
                            continueLessons = continueLessons,
                        )
                    }
                }

                val activeLevel = levelDeferred.await()
                val shelvesResult = shelvesDeferred.await()
                if (language != session.language() || activeLevel != session.courseLevel(language)) {
                    return@coroutineScope
                }
                val directory = shelvesResult.getOrDefault(HomeShelves())
                shelves = directory
                val initialLevel = activeLevel ?: directory.guidedUrls.keys.minOrNull() ?: 1
                _state.update { state ->
                    state.copy(
                        loading = false,
                        refreshing = false,
                        error = shelvesResult.exceptionOrNull()?.message,
                        languageLevel = activeLevel,
                        guidedCourses = emptyList(),
                        guidedLevel = initialLevel,
                    )
                }

                if (shelvesResult.isSuccess) {
                    selectGuidedLevel(initialLevel)
                    val stories = request {
                        val lessons = api.miniStories(language, directory)
                        withContext(Dispatchers.Default) {
                            lessons.map { it.withLocalCounts(language, records) }
                        }
                    }
                    _state.update {
                        it.copy(
                            miniStories = stories.getOrDefault(emptyList()),
                            storiesError = stories.exceptionOrNull()?.message,
                        )
                    }
                }
                val languages = languageListDeferred.await()
                _state.update { state ->
                    if (state.languageCode != language) {
                        state
                    } else {
                        state.copy(languages = languages, languagesLoading = false)
                    }
                }
            }
        }
    }

    /**
     * 左上角头像菜单里切换语言；本地记住选择，首页和资料库随之刷新。
     * 清空当前课/合集并停播，避免用上一门语言的 lessonId 请求新语言命名空间。
     */
    fun selectLanguage(code: String) {
        val next = normalizeLanguage(code)
        if (next == session.language()) return
        audioJob?.cancel()
        session.saveLanguage(next)
        currentLesson.clear()
        currentCourse.clear()
        player.stop()
        load(refresh = true)
    }

    private suspend fun localLanguages(
        language: String,
        records: Map<String, Int>,
        remote: List<LearningLanguage>,
    ): List<LearningLanguage> = withContext(Dispatchers.IO) {
        LanguageNames.map { (code, name) ->
            val entries = if (code == language) records.values else localWords.load(code).values
            LearningLanguage(
                code = code,
                name = name,
                knownWords = entries.count { it == 0 },
                lingqCount = entries.count { it in 1..4 },
                wordsRead = null,
                level = remote.firstOrNull { it.code == code }?.level,
                isActive = code == language,
            )
        }
    }

    private suspend fun <T> request(block: suspend () -> T): Result<T> =
        try {
            Result.success(block())
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Result.failure(error)
        }

    /**
     * 卡片上的 new words 优先按本机词库算：正文取自已加载过的课程（阅读器/详情页）。
     * 还没拿到正文的课继续用服务端数字 —— 不为列表额外发请求。
     */
    private fun LessonSummary.withLocalCounts(
        language: String,
        records: Map<String, Int>,
    ): LessonSummary {
        if (isCourse) return this
        val text = textCache.get(language, id) ?: return this
        val stats = computeLessonWordStats(api, text, language, records)
        return copy(newWordsCount = stats.newWords, localStats = stats)
    }

    private companion object {
        /** 本地语言选项，不依赖 LingQ 的账号语言列表。 */
        val LanguageNames = linkedMapOf(
            "en" to "English",
            "es" to "Spanish",
            "fr" to "French",
            "de" to "German",
            "it" to "Italian",
            "pt" to "Portuguese",
            "ru" to "Russian",
            "ja" to "Japanese",
            "ko" to "Korean",
            "zh" to "Chinese",
            "ar" to "Arabic",
            "nl" to "Dutch",
            "sv" to "Swedish",
            "pl" to "Polish",
            "tr" to "Turkish",
            "he" to "Hebrew",
            "fi" to "Finnish",
            "no" to "Norwegian",
            "da" to "Danish",
            "cs" to "Czech",
            "el" to "Greek",
            "uk" to "Ukrainian",
            "vi" to "Vietnamese",
            "th" to "Thai",
            "id" to "Indonesian",
            "ro" to "Romanian",
            "hu" to "Hungarian",
            "ca" to "Catalan",
        )
    }
}
