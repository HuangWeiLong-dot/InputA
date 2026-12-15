package com.inputa.next.feature.stats

import androidx.lifecycle.ViewModel
import com.inputa.next.core.data.SessionStore
import com.inputa.next.core.data.local.LocalWordStore
import com.inputa.next.core.data.local.SettingsStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

/**
 * 统计页只读本机词库，不再请求 LingQ 的 profile / stats。
 * 状态编码与阅读器一致：-1 忽略、0 已知、1–4 Inputa 熟练度。
 */
@HiltViewModel
class StatsViewModel @Inject constructor(
    private val session: SessionStore,
    private val localWords: LocalWordStore,
    private val settings: SettingsStore,
) : ViewModel() {

    data class State(
        val loading: Boolean = true,
        val error: String? = null,
        val knownWords: Int = 0,
        val inputaWords: Int = 0,
        val ignoredWords: Int = 0,
        val totalWords: Int = 0,
        /** Inputa 1–4 档各自的词数，下标 0 = 等级 1。 */
        val levelCounts: List<Int> = listOf(0, 0, 0, 0),
        val dailyGoal: Int = 1000,
        val learnedToday: Int = 0,
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val language: String get() = session.language()

    fun load() {
        _state.update { it.copy(loading = true, error = null) }
        runCatching {
            val entries = localWords.load(language).values
            val levels = IntArray(4)
            var known = 0
            var inputa = 0
            var ignored = 0
            entries.forEach { status ->
                when (status) {
                    0 -> known++
                    -1 -> ignored++
                    in 1..4 -> {
                        inputa++
                        levels[status - 1]++
                    }
                }
            }
            State(
                loading = false,
                error = null,
                knownWords = known,
                inputaWords = inputa,
                ignoredWords = ignored,
                totalWords = known + inputa + ignored,
                levelCounts = levels.toList(),
                dailyGoal = settings.dailyGoal.value,
                learnedToday = localWords.todayLearned(language),
            )
        }.onSuccess { next ->
            _state.value = next
        }.onFailure { error ->
            _state.update {
                it.copy(
                    loading = false,
                    error = error.message?.takeIf { message -> message.isNotBlank() }
                        ?: "Could not load stats.",
                )
            }
        }
    }
}
