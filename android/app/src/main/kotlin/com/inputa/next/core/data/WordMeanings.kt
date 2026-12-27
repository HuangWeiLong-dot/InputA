package com.inputa.next.core.data

import com.inputa.next.core.data.local.SettingsStore
import com.inputa.next.core.data.local.WordMeaningCacheStore
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException

/**
 * 点词弹窗的两块内容：
 *
 *  - [dictionary]：LingQ 词典释义，和以前完全一样（不替换、不删减）；
 *  - [translation]：弹窗最后一行那句译文。
 *
 * 译文只用词典和翻译服务，**不碰 App 里的 AI 配置**：
 *  1. 有道词典（英/日/韩都有中文词条）；
 *  2. Bing 网页翻译兜底。
 *
 * 所有译文入口（点词弹窗、词库卡片、复习卡、长按句子）都走这里，并且都通过
 * [SettingsStore.effectiveTranslationLanguage] 取目标语言 —— 用户在 Settings 里选了
 * 什么语言，就按什么语言请求，不在这里另设默认值。目标语言不是 `zh` 时
 * [WordTranslator] 会跳过有道词库只走 Bing，因为词库只返回中文释义。
 *
 * 词典结果经 [WordMeaningCacheStore] 持久化；重复点词可同步 [peekDictionary] 立刻回填，
 * 网络失败时回退到缓存而不是空列表。
 *
 * 全部失败返回 null，UI 那边就不显示最后一行。
 */
@Singleton
class WordMeanings @Inject constructor(
    private val api: LingqApi,
    private val session: SessionStore,
    private val translator: WordTranslator,
    private val settings: SettingsStore,
    private val meaningCache: WordMeaningCacheStore,
) {

    /** 同步读本地词典缓存；无命中返回 null。不触发网络。 */
    fun peekDictionary(language: String, term: String): WordMeaningCacheStore.DictionaryHit? =
        if (session.isGuest) null else meaningCache.getDictionary(language, term)

    /** 同步读本地译文缓存；无命中或关掉翻译开关时返回 null。 */
    fun peekTranslation(language: String, term: String): WordMeaningCacheStore.TranslationHit? {
        if (!settings.autoTranslate.value) return null
        return peekTranslation(language, term, settings.effectiveTranslationLanguage())
    }

    fun peekTranslation(language: String, term: String, target: String): WordMeaningCacheStore.TranslationHit? {
        meaningCache.getTranslation(language, target, term)?.let { return it }
        // WordTranslator 持久层用 `w|source|target|input`；两边都能命中。
        val text = translator.peekCached(term, target, language) ?: return null
        return WordMeaningCacheStore.TranslationHit(WordTranslation(text), fetchedAt = 0L)
    }

    fun isDictionaryStale(hit: WordMeaningCacheStore.DictionaryHit): Boolean =
        meaningCache.isStale(hit.fetchedAt)

    fun isTranslationStale(hit: WordMeaningCacheStore.TranslationHit): Boolean =
        !hit.translation.hasSource || meaningCache.isStale(hit.fetchedAt)

    suspend fun dictionary(language: String, term: String): List<Meaning> {
        if (session.isGuest) return emptyList()
        val cached = meaningCache.getDictionary(language, term)
        return try {
            val result = api.meanings(language, term)
            if (result.isNotEmpty()) {
                meaningCache.putDictionary(language, term, result)
                result
            } else {
                cached?.meanings.orEmpty()
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            cached?.meanings.orEmpty()
        }
    }

    /** 关掉「翻译单词」或翻译失败时返回 null。 */
    suspend fun translation(language: String, term: String): String? {
        if (!settings.autoTranslate.value) return null
        return translation(language, term, settings.effectiveTranslationLanguage())?.text
    }

    // 弹窗显式选择的语言只影响本次查询，保留全局自动翻译设置。
    suspend fun translation(language: String, term: String, target: String): WordTranslation? {
        val cached = peekTranslation(language, term, target)
        if (cached != null && !isTranslationStale(cached)) return cached.translation
        return try {
            val result = translator.translateWord(term, target, language)
            if (result != null) {
                meaningCache.putTranslation(language, target, term, result)
                result
            } else {
                cached?.translation
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            cached?.translation
        }
    }

    /** 整句翻译。和单词共用同一个开关与目标语言；返回结果区分「太长」和「失败」。 */
    suspend fun sentenceResult(language: String, text: String): WordTranslator.SentenceResult {
        if (!settings.autoTranslate.value) return WordTranslator.SentenceResult.Failed
        val target = settings.effectiveTranslationLanguage()
        return try {
            translator.translateSentenceResult(text, target, language)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            WordTranslator.SentenceResult.Failed
        }
    }
}
