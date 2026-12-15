package com.inputa.next.core.data

/**
 * 通用语音合成引擎。导入页试听与设置入口共用这一选择。
 * System 全程留在本机；MiMo 仍走固定主机，不读 LingQ Authorization。
 */
enum class SpeechEngine(val storageKey: String) {
    System("system"),
    MiMo("mimo"),
    ;

    /** 设置行与导入页展示用的英文键，走 Localization 词典。 */
    fun label(): String = when (this) {
        System -> "System TTS"
        MiMo -> "MiMo"
    }

    companion object {
        fun fromStorage(value: String?): SpeechEngine =
            entries.firstOrNull { it.storageKey == value } ?: System
    }
}
