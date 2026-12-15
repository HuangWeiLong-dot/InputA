package com.inputa.next.core.data

import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

class SystemTtsException(message: String) : Exception(message)

/**
 * 系统 [TextToSpeech]：把文章合成到本地 WAV，供导入页试听播放。
 * 文本不离开设备；不发任何网络请求。
 */
@Singleton
class SystemTtsClient @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val pending = ConcurrentHashMap<String, Pending>()
    private val ready = AtomicBoolean(false)
    private var engine: TextToSpeech? = null
    private var initFailed = false

    suspend fun synthesize(text: String, language: String): File {
        val article = text.trim()
        if (article.isBlank()) throw SystemTtsException("Paste some text first to generate audio.")

        val tts = ensureEngine()
        val maxChars = TextToSpeech.getMaxSpeechInputLength().coerceAtMost(MAX_CHARS)
        if (article.length > maxChars) {
            throw SystemTtsException("Text is too long for one audio request")
        }

        val directory = File(context.cacheDir, "system_tts").apply { mkdirs() }
        val target = File(directory, "${cacheKey(article, language)}.wav")
        if (target.isFile && target.length() > 0L) return target
        cleanupOldCache(directory)

        val temporary = File(directory, "${target.name}.part")
        temporary.delete()
        applyLanguage(tts, language)

        return try {
            awaitSynthesis(tts, article, temporary)
            if (!temporary.isFile || temporary.length() == 0L) {
                temporary.delete()
                throw SystemTtsException("System TTS returned no audio data")
            }
            if (!temporary.renameTo(target)) {
                target.delete()
                if (!temporary.renameTo(target)) {
                    temporary.copyTo(target, overwrite = true)
                    temporary.delete()
                }
            }
            target
        } catch (error: Exception) {
            temporary.delete()
            throw error
        }
    }

    /** 打断当前合成；挂起中的协程靠自身的 cancellation handler 收尾。 */
    fun cancel() {
        runCatching { engine?.stop() }
    }

    private suspend fun ensureEngine(): TextToSpeech = withContext(Dispatchers.Main) {
        if (initFailed) throw SystemTtsException("System TTS is not available on this device")
        engine?.let { existing ->
            if (ready.get()) return@withContext existing
        }
        suspendCancellableCoroutine { continuation ->
            val created = TextToSpeech(context.applicationContext) { status ->
                mainHandler.post {
                    if (status != TextToSpeech.SUCCESS) {
                        initFailed = true
                        runCatching { engine?.shutdown() }
                        engine = null
                        ready.set(false)
                        if (continuation.isActive) {
                            continuation.resumeWithException(
                                SystemTtsException("System TTS is not available on this device"),
                            )
                        }
                        return@post
                    }
                    ready.set(true)
                    engine?.setOnUtteranceProgressListener(progressListener)
                    if (continuation.isActive) {
                        continuation.resume(engine!!)
                    }
                }
            }
            engine = created
            continuation.invokeOnCancellation {
                // 初始化中被取消：保留引擎供后续请求，不在半初始化时 shutdown。
            }
        }
    }

    private val progressListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) = Unit

        override fun onDone(utteranceId: String?) {
            val request = pending.remove(utteranceId ?: return) ?: return
            if (request.continuation.isActive) {
                request.continuation.resume(request.file)
            }
        }

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) {
            fail(utteranceId, "System TTS failed to generate audio")
        }

        override fun onError(utteranceId: String?, errorCode: Int) {
            fail(utteranceId, "System TTS failed to generate audio")
        }

        private fun fail(utteranceId: String?, message: String) {
            val request = pending.remove(utteranceId ?: return) ?: return
            if (request.continuation.isActive) {
                request.continuation.resumeWithException(SystemTtsException(message))
            }
        }
    }

    private suspend fun awaitSynthesis(
        tts: TextToSpeech,
        text: String,
        file: File,
    ): File = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { continuation ->
            val utteranceId = UUID.randomUUID().toString()
            pending[utteranceId] = Pending(file, continuation)
            val queued = tts.synthesizeToFile(text, Bundle(), file, utteranceId)
            if (queued != TextToSpeech.SUCCESS) {
                pending.remove(utteranceId)
                continuation.resumeWithException(
                    SystemTtsException("System TTS failed to queue audio generation"),
                )
                return@suspendCancellableCoroutine
            }
            continuation.invokeOnCancellation {
                pending.remove(utteranceId)
                runCatching { tts.stop() }
            }
        }
    }

    private fun applyLanguage(engine: TextToSpeech, language: String) {
        val locale = Locale.forLanguageTag(language.replace('_', '-'))
        val result = runCatching { engine.setLanguage(locale) }.getOrNull()
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.language = Locale.getDefault()
        }
    }

    private fun cacheKey(article: String, language: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest((article + "|" + language + "|system").toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun cleanupOldCache(directory: File) {
        val cutoff = System.currentTimeMillis() - CACHE_TTL_MS
        directory.listFiles()?.forEach { file ->
            if (file.isFile && file.name.endsWith(".wav") && file.lastModified() < cutoff) {
                file.delete()
            }
        }
    }

    private data class Pending(
        val file: File,
        val continuation: kotlinx.coroutines.CancellableContinuation<File>,
    )

    private companion object {
        const val MAX_CHARS = 4000
        const val CACHE_TTL_MS = 7L * 24 * 60 * 60 * 1000
    }
}
