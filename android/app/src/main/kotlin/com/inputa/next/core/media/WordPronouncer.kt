package com.inputa.next.core.media

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import com.inputa.next.core.data.LingqApi
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * 单词发音：优先播 LingQ 官方 TTS 音频，接口没有返回音频或播放失败时
 * 回退系统 TTS，保证点词总有声音。
 *
 * TTS 返回的音频同样经 [AudioDownloader] 落到本地缓存再播放，避免 MediaPlayer
 * 直接拉远端音频时的 `error -38`；音频 URL 按 `语言|小写单词` 缓存。
 */
@Singleton
class WordPronouncer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val api: LingqApi,
    private val downloader: AudioDownloader,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val urlCache = HashMap<String, String>()

    private var player: MediaPlayer? = null
    private var playGeneration = 0

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pendingTts: (() -> Unit)? = null

    fun speak(
        language: String,
        text: String,
        sentence: Boolean = false,
        audioUrl: String? = null,
        onResult: (Boolean) -> Unit = {},
    ) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val cacheKey = (if (sentence) "sentence|" else "word|") + language + "|" + trimmed.lowercase()
        stop()
        val requestGeneration = playGeneration
        val fallback = { speakWithSystem(language, trimmed, onResult) }
        scope.launch {
            val url = audioUrl ?: urlCache[cacheKey] ?: runCatching {
                api.ttsAudioUrl(language, trimmed, sentence)
            }.getOrNull()?.also { urlCache[cacheKey] = it }
            if (requestGeneration != playGeneration) return@launch
            if (url.isNullOrBlank()) {
                fallback()
                return@launch
            }
            val file = downloader.download(url, "word-$cacheKey")
            if (requestGeneration != playGeneration) return@launch
            if (file != null) {
                playFile(file, requestGeneration, onResult, fallback)
            } else {
                fallback()
            }
        }
    }

    fun stop() {
        playGeneration++
        pendingTts = null
        releasePlayer()
        runCatching { tts?.stop() }
    }

    private fun playFile(
        file: File,
        requestGeneration: Int,
        onResult: (Boolean) -> Unit,
        fallback: () -> Unit,
    ) {
        releasePlayer()
        val mediaPlayer = MediaPlayer()
        player = mediaPlayer
        runCatching {
            mediaPlayer.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build(),
            )
            mediaPlayer.setDataSource(file.absolutePath)
            mediaPlayer.setOnPreparedListener { prepared ->
                if (requestGeneration == playGeneration) {
                    if (runCatching { prepared.start() }.isSuccess) onResult(true)
                    else {
                        releasePlayer()
                        fallback()
                    }
                }
            }
            mediaPlayer.setOnCompletionListener {
                if (requestGeneration == playGeneration) releasePlayer()
            }
            mediaPlayer.setOnErrorListener { _, _, _ ->
                if (requestGeneration == playGeneration) {
                    releasePlayer()
                    fallback()
                }
                true
            }
            mediaPlayer.prepareAsync()
        }.onFailure {
            if (requestGeneration == playGeneration) {
                releasePlayer()
                fallback()
            }
        }
    }

    private fun speakWithSystem(language: String, text: String, onResult: (Boolean) -> Unit) {
        val speak = {
            val engine = tts
            val success = engine != null && ttsReady && runCatching {
                val locale = Locale.forLanguageTag(language.replace('_', '-'))
                engine.setLanguage(locale) >= TextToSpeech.LANG_AVAILABLE &&
                    engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, UTTERANCE_ID) == TextToSpeech.SUCCESS
            }.getOrDefault(false)
            onResult(success)
        }
        if (ttsReady) {
            speak()
            return
        }
        pendingTts = speak
        if (tts == null) {
            tts = TextToSpeech(context.applicationContext) { status ->
                mainHandler.post {
                    ttsReady = status == TextToSpeech.SUCCESS
                    if (!ttsReady) {
                        tts?.shutdown()
                        tts = null
                    }
                    val pending = pendingTts
                    pendingTts = null
                    pending?.invoke()
                }
            }
        }
    }

    private fun releasePlayer() {
        player?.let { mediaPlayer ->
            runCatching {
                mediaPlayer.setOnPreparedListener(null)
                mediaPlayer.setOnCompletionListener(null)
                mediaPlayer.setOnErrorListener(null)
                mediaPlayer.stop()
            }
            runCatching { mediaPlayer.release() }
        }
        player = null
    }

    private companion object {
        const val UTTERANCE_ID = "inputa-word"
    }
}
