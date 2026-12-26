package com.inputa.next.feature.review

import com.inputa.next.core.data.local.WordNotes
import com.inputa.next.core.data.local.LinkedWord
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.inputa.next.core.data.Meaning
import com.inputa.next.core.data.SessionStore
import com.inputa.next.core.data.VocabCard
import com.inputa.next.core.data.WordMeanings
import com.inputa.next.core.data.local.LocalWordStore
import com.inputa.next.core.data.local.SettingsStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 复习池完全来自本机词库；LingQ 只用于查释义。 */
@HiltViewModel
class ReviewViewModel @Inject constructor(
    private val wordMeanings: WordMeanings,
    private val wordNotes: WordNotes,
    private val session: SessionStore,
    private val localWords: LocalWordStore,
    private val settings: SettingsStore,
) : ViewModel() {

    data class State(
        val loading: Boolean = true,
        val error: String? = null,
        val cards: List<VocabCard> = emptyList(),
        val index: Int = 0,
        val revealed: Boolean = false,
        val meanings: List<Meaning> = emptyList(),
        val note: String = "",
        val links: List<LinkedWord> = emptyList(),
        val meaningsLoading: Boolean = false,
        /** 词卡最后一行的机器译文，单独渲染，不受 meanings 的条数上限影响。 */
        val translation: String? = null,
        /** 译文单独加载：和词典并行，先到先显示。 */
        val translationLoading: Boolean = false,
        val done: Boolean = false,
        val notice: String? = null,
    ) {
        val current: VocabCard? get() = cards.getOrNull(index)
    }

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val language: String get() = session.language()

    private var generation = 0L

    fun load(lessonTerms: Set<String>? = null) {
        generation++
        val base = localWords.load(language)
            .filter { (term, status) -> status in 1..4 && (lessonTerms == null || term in lessonTerms) }
            .map { (term, status) ->
                VocabCard(
                    id = term.hashCode(),
                    term = term,
                    translation = null,
                    level = status,
                    status = status,
                    tags = emptyList(),
                )
            }
        val ordered = if (settings.reviewRandom.value) base.shuffled() else base.sortedBy { it.level }
        val limit = settings.reviewSessionSize.value
        val pool = if (lessonTerms == null && limit > 0) ordered.take(limit) else ordered
        _state.update {
            State(
                loading = false,
                cards = pool,
                done = pool.isEmpty(),
                index = 0,
                revealed = false,
                error = if (pool.isEmpty()) "No Inputa words available to review." else null,
            )
        }
    }

    fun reveal() {
        if (_state.value.revealed || _state.value.done) return
        val request = ++generation
        val card = _state.value.current ?: return
        val cachedDictionary = wordMeanings.peekDictionary(language, card.term)
        val cachedTranslation = wordMeanings.peekTranslation(language, card.term)
        _state.update {
            it.copy(
                revealed = true,
                note = wordNotes.note(LinkedWord(language, card.term)),
                links = wordNotes.links(LinkedWord(language, card.term)),
                meanings = cachedDictionary?.meanings.orEmpty(),
                meaningsLoading = cachedDictionary == null,
                translation = cachedTranslation?.text,
                translationLoading = cachedTranslation == null,
            )
        }
        viewModelScope.launch {
            // 词典和译文并行；谁先回来就先显示，互不等待。
            // 有本地缓存时仍后台刷新，保证 stale-while-revalidate。
            val dictionary = async { wordMeanings.dictionary(language, card.term) }
            val translation = async { wordMeanings.translation(language, card.term) }

            val translated = translation.await()
            _state.update {
                if (generation == request && it.current === card) {
                    it.copy(translation = translated, translationLoading = false)
                } else {
                    it
                }
            }
            val entries = dictionary.await()
            _state.update {
                if (generation == request && it.current === card) {
                    it.copy(meanings = entries, meaningsLoading = false)
                } else {
                    it
                }
            }
        }
    }

    /** 复习结果只改本机熟练度，不写回 LingQ。 */
    fun grade(card: VocabCard, status: Int) {
        val current = _state.value
        if (current.done || !current.revealed || current.current !== card || status !in 0..4) return
        localWords.put(language, card.term, status)
        advance()
    }

    fun skip() {
        if (!_state.value.done) advance()
    }

    private fun advance() {
        generation++
        _state.update { state ->
            val next = state.index + 1
            state.copy(
                index = next,
                done = next >= state.cards.size,
                revealed = false,
                meanings = emptyList(),
                meaningsLoading = false,
                translation = null,
                translationLoading = false,
            )
        }
    }

    fun consumeNotice() = _state.update { it.copy(notice = null) }
}
