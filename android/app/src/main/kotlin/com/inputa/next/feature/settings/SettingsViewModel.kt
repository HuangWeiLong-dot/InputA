package com.inputa.next.feature.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.inputa.next.core.data.SessionStore
import com.inputa.next.core.data.SpeechEngine
import com.inputa.next.core.data.local.LocalWordStore
import com.inputa.next.core.data.local.SettingsStore
import com.inputa.next.core.notify.ReadingReminder
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val session: SessionStore,
    private val settings: SettingsStore,
    private val localWords: LocalWordStore,
    private val reminder: ReadingReminder,
) : ViewModel() {

    private val _displayName = MutableStateFlow(session.displayUsername() ?: "Inputa")
    val displayName: StateFlow<String> = _displayName.asStateFlow()

    private val _avatarPath = MutableStateFlow(session.avatarPath())
    val avatarPath: StateFlow<String?> = _avatarPath.asStateFlow()

    val isGuest get() = session.isGuest
    val language: String get() = session.language()
    val learnedToday: Int get() = localWords.todayLearned(session.language())

    val aiConfigured: Boolean get() = session.hasAiConfig()
    val aiBaseUrl: String get() = session.aiBaseUrl()
    val aiModel: String get() = session.aiModel()
    val mimoKeyConfigured: Boolean get() = session.hasMimoKey()

    /** AI 入口行的一句话摘要：没配置就提示去配置，配置了就显示模型和端点。 */
    fun aiSummary(): String {
        if (!aiConfigured) return "Not configured"
        val model = aiModel.takeIf { it.isNotBlank() } ?: "—"
        val host = aiBaseUrl.substringAfter("://").substringBefore("/").takeIf { it.isNotBlank() }
        return if (host == null) model else "$model · $host"
    }

    /** 语音合成入口行摘要：引擎名；选 MiMo 时附带 Key 是否已配。 */
    fun speechSummary(): String {
        val engine = speechEngine.value
        return when (engine) {
            SpeechEngine.System -> engine.label()
            SpeechEngine.MiMo -> {
                val status = if (mimoKeyConfigured) "Configured" else "Not configured"
                "${engine.label()} · $status"
            }
        }
    }

    val fontSize = settings.fontSize
    val lineHeight = settings.lineHeight
    val autoTts = settings.autoTts
    val speechEngine = settings.speechEngine
    val appLanguage = settings.appLanguage
    val dailyGoal = settings.dailyGoal
    val reviewSessionSize = settings.reviewSessionSize
    val reviewRandom = settings.reviewRandom
    val pronounceOnTap = settings.pronounceOnTap
    val autoCreateLingq = settings.autoCreateLingq
    val autoTranslate = settings.autoTranslate
    val translationLanguage = settings.translationLanguage
    val readerMode = settings.readerMode
    val reminderEnabled = settings.reminderEnabled
    val reminderHour = settings.reminderHour
    val reminderMinute = settings.reminderMinute

    fun increaseFont() = settings.setFontSize(settings.fontSize.value + 1f)
    fun decreaseFont() = settings.setFontSize(settings.fontSize.value - 1f)
    fun increaseLineHeight() = settings.setLineHeight(settings.lineHeight.value + 0.1f)
    fun decreaseLineHeight() = settings.setLineHeight(settings.lineHeight.value - 0.1f)
    fun toggleAutoTts() = settings.setAutoTts(!settings.autoTts.value)
    fun setSpeechEngine(engine: SpeechEngine) = settings.setSpeechEngine(engine)
    fun setAppLanguage(code: String) = settings.setAppLanguage(code)

    fun increaseDailyGoal() = settings.setDailyGoal(settings.dailyGoal.value + 100)
    fun decreaseDailyGoal() = settings.setDailyGoal(settings.dailyGoal.value - 100)

    fun setReviewSessionSize(size: Int) = settings.setReviewSessionSize(size)
    fun setReviewRandom(enabled: Boolean) = settings.setReviewRandom(enabled)
    fun setPronounceOnTap(enabled: Boolean) = settings.setPronounceOnTap(enabled)
    fun setAutoCreateLingq(enabled: Boolean) = settings.setAutoCreateLingq(enabled)
    fun setAutoTranslate(enabled: Boolean) = settings.setAutoTranslate(enabled)
    fun setTranslationLanguage(code: String) = settings.setTranslationLanguage(code)
    fun setReaderMode(mode: String) = settings.setReaderMode(mode)

    fun mimoKey(): String = session.mimoApiKey()

    fun saveMimoKey(key: String) = session.saveMimoApiKey(key)

    fun setReminderEnabled(enabled: Boolean) {
        // 先落盘再排期：只调 AlarmManager 不写设置的话，开关不会亮、
        // 重进设置页又变回 Off，看起来就是点了没反应。
        settings.setReminderEnabled(enabled)
        if (enabled) {
            reminder.schedule(settings.reminderHour.value, settings.reminderMinute.value)
        } else {
            reminder.cancel()
        }
    }

    fun setReminderTime(hour: Int, minute: Int) {
        settings.setReminderTime(hour, minute)
        reminder.reschedule(hour, minute)
    }

    fun saveDisplayName(name: String) {
        session.saveDisplayUsername(name)
        _displayName.value = session.displayUsername() ?: "Inputa"
    }

    fun saveAvatar(uri: Uri) {
        viewModelScope.launch {
            val path = withContext(Dispatchers.IO) { session.saveAvatar(uri) } ?: return@launch
            _avatarPath.value = path
        }
    }

    /** 从首页编辑过资料后，再进设置页时同步一次。 */
    fun refreshProfile() {
        _displayName.value = session.displayUsername() ?: "Inputa"
        _avatarPath.value = session.avatarPath()
    }

    fun signOut() {
        reminder.cancel()
        session.clear()
    }
}
