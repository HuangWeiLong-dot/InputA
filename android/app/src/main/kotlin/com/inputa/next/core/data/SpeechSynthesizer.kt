package com.inputa.next.core.data

import com.inputa.next.core.data.local.SettingsStore
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 通用语音合成入口：按 [SettingsStore.speechEngine] 分发到系统 TTS 或 MiMo。
 * 导入页只依赖这一层，不再硬绑定 MiMo。
 */
@Singleton
class SpeechSynthesizer @Inject constructor(
    private val settings: SettingsStore,
    private val session: SessionStore,
    private val mimo: MimoTtsClient,
    private val system: SystemTtsClient,
) {
    fun engine(): SpeechEngine = settings.speechEngine.value

    /** 当前引擎是否已具备生成条件（系统 TTS 始终可用；MiMo 需要 Key）。 */
    fun isConfigured(): Boolean = when (engine()) {
        SpeechEngine.System -> true
        SpeechEngine.MiMo -> session.hasMimoKey()
    }

    fun missingConfigMessage(): String = when (engine()) {
        SpeechEngine.System -> "System TTS is not available on this device"
        SpeechEngine.MiMo -> "MiMo API Key is not configured"
    }

    suspend fun synthesize(text: String, language: String): File = when (engine()) {
        SpeechEngine.System -> system.synthesize(text, language)
        SpeechEngine.MiMo -> mimo.synthesize(text)
    }

    fun cancel() {
        system.cancel()
    }
}
