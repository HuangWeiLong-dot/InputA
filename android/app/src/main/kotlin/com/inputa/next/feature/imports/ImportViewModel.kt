package com.inputa.next.feature.imports

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.inputa.next.core.data.AiClient
import com.inputa.next.core.data.ApiException
import com.inputa.next.core.data.LessonSummary
import com.inputa.next.core.data.LingqApi
import com.inputa.next.core.data.SessionStore
import com.inputa.next.core.data.SpeechEngine
import com.inputa.next.core.data.SpeechSynthesizer
import com.inputa.next.core.data.local.ImportHistoryStore
import com.inputa.next.core.data.local.LocalLessonStore
import com.inputa.next.core.data.local.toLessonSummary
import com.inputa.next.core.data.local.SettingsStore
import com.inputa.next.core.media.PreviewAudioPlayer
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.net.URI
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val URL_INVALID = "Enter a full http:// or https:// URL."

/** 空串不报错；填了链接就要求 http/https 且能解析出主机名，明显无效的串不必发给服务端。 */
private fun urlValidationError(url: String): String? {
    val trimmed = url.trim()
    if (trimmed.isEmpty()) return null
    val parsed = runCatching { URI(trimmed) }.getOrElse { return URL_INVALID }
    val scheme = parsed.scheme?.lowercase()
    if (scheme != "http" && scheme != "https") return URL_INVALID
    if (parsed.host.isNullOrBlank()) return URL_INVALID
    return null
}

@HiltViewModel
class ImportViewModel @Inject constructor(
    private val api: LingqApi,
    private val session: SessionStore,
    private val ai: AiClient,
    private val speech: SpeechSynthesizer,
    private val settings: SettingsStore,
    private val importHistory: ImportHistoryStore,
    private val localLessons: LocalLessonStore,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    val isGuest get() = session.isGuest

    enum class Phase { Idle, ReadingFile, AiRunning, TtsGenerating, Importing }

    data class State(
        val title: String = "",
        val url: String = "",
        val text: String = "",
        /** 文件导入的正文：单独存放，不进粘贴区（大文本渲染会卡死输入框）。 */
        val fileText: String? = null,
        val fileName: String? = null,
        /** ReadingFile 阶段的字节进度；[DocumentTextExtractor.PROGRESS_UNKNOWN] 表示不确定。 */
        val fileProgress: Float = DocumentTextExtractor.PROGRESS_UNKNOWN,
        val collection: String = "",
        val level: Int = 2,
        val phase: Phase = Phase.Idle,
        val aiProcessed: Boolean = false,
        val ttsEnabled: Boolean = false,
        val speechEngine: SpeechEngine = SpeechEngine.System,
        val ttsAudioPath: String? = null,
        val ttsPlaying: Boolean = false,
        val ttsPreparing: Boolean = false,
        val error: String? = null,
        /** 服务端或网络层返回的原始信息，原样展示，不进翻译词典。 */
        val errorDetail: String? = null,
        val imported: LessonSummary? = null,
        /** LingQ 收下了导入但还没返回可用课程：不是失败，页面按「等待索引」展示。 */
        val pendingIndexing: Boolean = false,
        /** 命中的重复导入标题；非空时先提示，不直接提交。 */
        val duplicateTitle: String? = null,
    ) {
        val loading: Boolean get() = phase == Phase.Importing
        val idle: Boolean get() = phase == Phase.Idle
        val fileReading: Boolean get() = phase == Phase.ReadingFile
        val fileLoaded: Boolean get() = fileText != null
        val aiLoading: Boolean get() = phase == Phase.AiRunning
        val ttsLoading: Boolean get() = phase == Phase.TtsGenerating
        val ttsReady: Boolean get() = ttsAudioPath != null

        /** 提交、AI 清洗与试听统一取这份正文：文件优先，否则用粘贴区。 */
        val effectiveText: String get() = fileText ?: text

        /** 会提交的字符数，摘要里展示。 */
        val characters: Int get() = effectiveText.length

        /** URL 本地校验结果；null 表示没填或合法。 */
        val urlError: String? get() = urlValidationError(url)
    }

    private val _state = MutableStateFlow(
        State(
            level = settings.importLevel.value,
            collection = settings.importCollection.value,
            speechEngine = settings.speechEngine.value,
        ),
    )
    val state: StateFlow<State> = _state.asStateFlow()

    private val previewPlayer = PreviewAudioPlayer()
    private var operationId = 0
    private var activeJob: Job? = null

    init {
        viewModelScope.launch {
            settings.speechEngine.collect { engine ->
                _state.update { it.copy(speechEngine = engine, ttsAudioPath = null) }
                stopTtsPlayback()
            }
        }
        viewModelScope.launch {
            previewPlayer.state.collect { player ->
                _state.update {
                    it.copy(
                        ttsPlaying = player.playing,
                        ttsPreparing = player.preparing,
                        error = player.error ?: it.error,
                    )
                }
            }
        }
    }

    fun setTitle(value: String) = _state.update {
        it.copy(title = value, error = null, errorDetail = null, duplicateTitle = null)
    }

    fun setUrl(value: String) = _state.update {
        it.copy(url = value, error = null, errorDetail = null, duplicateTitle = null)
    }

    fun setText(value: String) {
        when (_state.value.phase) {
            Phase.AiRunning -> cancelAi()
            Phase.TtsGenerating -> cancelTts()
            Phase.ReadingFile -> cancelFileRead()
            else -> Unit
        }
        // 手动输入即回到粘贴模式：文件正文让位，之前粘贴的草稿随之恢复可见。
        _state.update {
            it.copy(
                text = value,
                fileText = null,
                fileName = null,
                aiProcessed = false,
                ttsAudioPath = null,
                error = null,
                errorDetail = null,
                duplicateTitle = null,
            )
        }
        stopTtsPlayback()
    }

    /** 清掉已导入的文件，回到纯粘贴模式；粘贴区原有内容不受影响。 */
    fun clearFile() {
        when (_state.value.phase) {
            Phase.AiRunning -> cancelAi()
            Phase.TtsGenerating -> cancelTts()
            Phase.ReadingFile -> cancelFileRead()
            else -> Unit
        }
        _state.update {
            it.copy(
                fileText = null,
                fileName = null,
                fileProgress = DocumentTextExtractor.PROGRESS_UNKNOWN,
                aiProcessed = false,
                ttsAudioPath = null,
                error = null,
                errorDetail = null,
                duplicateTitle = null,
            )
        }
        stopTtsPlayback()
    }

    fun setCollection(value: String) = _state.update { it.copy(collection = value) }

    /** 等级是跨次沿用的小偏好，直接落到 [SettingsStore]，下次打开导入页就是上次的选择。 */
    fun setLevel(value: Int) {
        settings.setImportLevel(value)
        _state.update { it.copy(level = value, error = null) }
    }

    fun consumeImported() = _state.update { it.copy(imported = null) }

    fun deleteLocalImport() {
        val lesson = _state.value.imported ?: return
        if (lesson.id >= 0) return
        localLessons.remove(lesson.id)
        if (localLessons.get(lesson.id) == null) importAnother()
    }

    /** 结果态里的「再导入一节」：清空正文与结果，保留等级/合集默认值。 */
    fun importAnother() {
        operationId++
        activeJob?.cancel()
        previewPlayer.stop()
        _state.update {
            State(
                level = it.level,
                collection = settings.importCollection.value,
                speechEngine = settings.speechEngine.value,
            )
        }
    }

    fun toggleAi() {
        val current = _state.value
        if (current.phase != Phase.Idle) return
        if (current.effectiveText.isBlank()) {
            _state.update { it.copy(error = "Paste some text first for AI to clean.") }
            return
        }
        if (!session.hasAiConfig()) {
            _state.update { it.copy(error = "AI is not configured") }
            return
        }

        val opId = ++operationId
        _state.update { it.copy(phase = Phase.AiRunning, error = null) }
        activeJob = viewModelScope.launch {
            try {
                val cleaned = ai.cleanArticleForImport(
                    text = current.effectiveText,
                    title = current.title.trim().takeIf { it.isNotBlank() },
                    learningLanguage = session.language(),
                )
                if (opId != operationId) return@launch
                previewPlayer.stop()
                _state.update {
                    if (opId == operationId) {
                        // 文件是正文来源时清洗结果写回 fileText，粘贴区保持原样。
                        it.copy(
                            phase = Phase.Idle,
                            text = if (current.fileText != null) it.text else cleaned,
                            fileText = if (current.fileText != null) cleaned else it.fileText,
                            aiProcessed = true,
                            ttsAudioPath = null,
                            error = null,
                        )
                    } else {
                        it
                    }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                if (opId == operationId) {
                    _state.update {
                        it.copy(
                            phase = Phase.Idle,
                            error = error.message ?: "AI processing failed.",
                        )
                    }
                }
            }
        }
    }

    private fun cancelAi() {
        operationId++
        activeJob?.cancel()
        activeJob = null
        _state.update { it.copy(phase = Phase.Idle, error = null) }
    }

    fun setTtsEnabled(enabled: Boolean) {
        if (_state.value.phase != Phase.Idle) return
        if (enabled) {
            _state.update { it.copy(ttsEnabled = true, error = null) }
        } else {
            previewPlayer.stop()
            _state.update {
                it.copy(ttsEnabled = false, ttsAudioPath = null, error = null)
            }
        }
    }

    fun toggleTts() {
        val current = _state.value
        if (current.phase == Phase.TtsGenerating) {
            cancelTts()
            return
        }
        if (current.phase != Phase.Idle || !current.ttsEnabled) return
        if (current.effectiveText.isBlank()) {
            _state.update { it.copy(error = "Paste some text first to generate audio.") }
            return
        }
        if (!speech.isConfigured()) {
            _state.update { it.copy(error = speech.missingConfigMessage()) }
            return
        }

        previewPlayer.stop()
        val opId = ++operationId
        _state.update { it.copy(phase = Phase.TtsGenerating, error = null) }
        activeJob = viewModelScope.launch {
            try {
                val audio = speech.synthesize(
                    text = current.effectiveText,
                    language = session.language(),
                )
                if (opId != operationId) return@launch
                _state.update {
                    if (opId == operationId) {
                        it.copy(
                            phase = Phase.Idle,
                            ttsAudioPath = audio.absolutePath,
                            ttsPlaying = false,
                            ttsPreparing = false,
                            error = null,
                        )
                    } else {
                        it
                    }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                if (opId == operationId) {
                    _state.update {
                        it.copy(
                            phase = Phase.Idle,
                            error = error.message ?: "Speech generation failed.",
                        )
                    }
                }
            }
        }
    }

    private fun cancelTts() {
        operationId++
        activeJob?.cancel()
        activeJob = null
        speech.cancel()
        previewPlayer.stop()
        _state.update {
            it.copy(phase = Phase.Idle, ttsPlaying = false, ttsPreparing = false, error = null)
        }
    }

    fun toggleTtsPlayback() {
        val path = _state.value.ttsAudioPath ?: return
        previewPlayer.toggle(File(path))
    }

    fun stopTtsPlayback() {
        previewPlayer.stop()
    }

    /** 读取用户选的文件：正文进 fileText（不进粘贴区），标题留空时用文件名补上。 */
    fun importFromFile(uri: Uri) {
        when (_state.value.phase) {
            Phase.AiRunning -> cancelAi()
            Phase.TtsGenerating -> cancelTts()
            Phase.ReadingFile -> cancelFileRead()
            else -> Unit
        }
        stopTtsPlayback()
        val opId = ++operationId
        _state.update {
            it.copy(
                phase = Phase.ReadingFile,
                ttsAudioPath = null,
                fileProgress = DocumentTextExtractor.PROGRESS_UNKNOWN,
                error = null,
                errorDetail = null,
                duplicateTitle = null,
            )
        }
        activeJob = viewModelScope.launch {
            try {
                val extracted = withContext(Dispatchers.IO) {
                    // 取消检查直接落到读取循环里，大文件不必等读完才生效。
                    DocumentTextExtractor.extract(
                        context = context,
                        uri = uri,
                        isCancelled = { opId != operationId },
                    ) { progress ->
                        if (opId == operationId) {
                            _state.update { it.copy(fileProgress = progress) }
                        }
                    }
                }
                if (opId != operationId) return@launch
                _state.update {
                    if (opId == operationId) {
                        it.copy(
                            phase = Phase.Idle,
                            fileText = extracted.text,
                            fileName = extracted.name,
                            title = it.title.ifBlank { extracted.title },
                            aiProcessed = false,
                            fileProgress = DocumentTextExtractor.PROGRESS_UNKNOWN,
                            error = null,
                            errorDetail = null,
                        )
                    } else {
                        it
                    }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                if (opId == operationId) {
                    _state.update {
                        it.copy(
                            phase = Phase.Idle,
                            fileProgress = DocumentTextExtractor.PROGRESS_UNKNOWN,
                            error = (error as? ImportFileException)?.message ?: "Could not read the file.",
                            errorDetail = null,
                        )
                    }
                }
            }
        }
    }

    /** 放弃正在读取的文件：读取循环下一次检查就到 Idle，进度条随之消失。 */
    fun cancelFileRead() {
        if (_state.value.phase != Phase.ReadingFile) return
        operationId++
        activeJob?.cancel()
        activeJob = null
        _state.update {
            it.copy(phase = Phase.Idle, fileProgress = DocumentTextExtractor.PROGRESS_UNKNOWN, error = null)
        }
    }

    /** 放弃等待中的导入请求；服务端可能已经收到，所以不写导入历史。 */
    fun cancelImport() {
        if (_state.value.phase != Phase.Importing) return
        operationId++
        activeJob?.cancel()
        activeJob = null
        _state.update { it.copy(phase = Phase.Idle, error = null, errorDetail = null) }
    }

    /**
     * 提交导入。[force] 为 true 时跳过重复内容提示（用户在提示里选了「仍然导入」）。
     */
    fun submit(force: Boolean = false) {
        val current = _state.value
        if (current.phase != Phase.Idle) return
        if (current.title.isBlank()) {
            _state.update { it.copy(error = "Give the lesson a title.", errorDetail = null) }
            return
        }
        if (isGuest) {
            val text = current.effectiveText
            if (text.isBlank()) {
                _state.update { it.copy(error = "Paste text or choose a file.", errorDetail = null) }
                return
            }
            val existing = localLessons.forLanguage(session.language()).firstOrNull { it.text == text }
            if (!force && existing != null) {
                _state.update { it.copy(duplicateTitle = existing.title, error = null, errorDetail = null) }
                return
            }
            previewPlayer.stop()
            val lesson = localLessons.create(current.title.trim(), session.language(), text)
            _state.update {
                it.copy(imported = lesson.toLessonSummary(), error = null, errorDetail = null, duplicateTitle = null)
            }
            return
        }
        current.urlError?.let { message ->
            _state.update { it.copy(error = message, errorDetail = null) }
            return
        }
        if (current.effectiveText.isBlank() && current.url.isBlank()) {
            _state.update { it.copy(error = "Paste an article URL or some text.", errorDetail = null) }
            return
        }
        val fingerprint = ImportHistoryStore.fingerprintOf(
            if (current.effectiveText.isNotBlank()) current.effectiveText else current.url,
        )
        if (!force) {
            val duplicate = importHistory.findDuplicate(session.language(), fingerprint)
            if (duplicate != null) {
                // 先提示再让用户决定，不静默产生第二份副本。
                _state.update {
                    it.copy(duplicateTitle = duplicate.title, error = null, errorDetail = null)
                }
                return
            }
        }

        // 合集名跨次记住：等级在 setLevel 时已经写过。
        settings.setImportCollection(current.collection)
        previewPlayer.stop()
        val opId = ++operationId
        _state.update {
            it.copy(
                phase = Phase.Importing,
                error = null,
                errorDetail = null,
                duplicateTitle = null,
                pendingIndexing = false,
            )
        }
        activeJob = viewModelScope.launch {
            val result = runCatching {
                api.importLesson(
                    language = session.language(),
                    title = current.title.trim(),
                    text = current.effectiveText.takeIf { it.isNotBlank() },
                    url = current.url.takeIf { it.isNotBlank() },
                    level = current.level,
                    collectionTitle = current.collection.takeIf { it.isNotBlank() },
                )
            }.onFailure { cancellation ->
                if (cancellation is CancellationException) throw cancellation
            }
            if (opId != operationId) return@launch

            val lesson = result.getOrNull()
            val failure = result.exceptionOrNull()
            // 请求被服务端接受（含只返回空体的「已收下，稍后索引」）才记内容指纹。
            if (failure == null) {
                importHistory.recordContent(session.language(), fingerprint, current.title.trim())
            }

            val detail = failure?.message?.takeIf { it.isNotBlank() }
            val code = (failure as? ApiException)?.code
            val authFailure = code == 401 || code == 403
            val usedUrl = current.effectiveText.isBlank() && current.url.isNotBlank()
            val urlFailure = usedUrl && failure != null && !authFailure

            _state.update {
                when {
                    opId != operationId -> it
                    lesson != null && lesson.id > 0 -> it.copy(
                        phase = Phase.Idle,
                        imported = lesson,
                        pendingIndexing = false,
                        error = null,
                        errorDetail = null,
                    )
                    // 没抛错但也没给出可用 id：LingQ 收下了，只是还没索引完，不算失败。
                    failure == null -> it.copy(
                        phase = Phase.Idle,
                        imported = null,
                        pendingIndexing = true,
                        error = null,
                        errorDetail = null,
                    )
                    else -> it.copy(
                        phase = Phase.Idle,
                        pendingIndexing = false,
                        error = when {
                            urlFailure ->
                                "LingQ could not fetch that URL. Check that it opens in a browser, or paste the article text instead."
                            detail != null -> detail
                            else -> "Import failed. Try again."
                        },
                        errorDetail = if (urlFailure) detail else null,
                    )
                }
            }
        }
    }

    override fun onCleared() {
        previewPlayer.release()
    }
}
