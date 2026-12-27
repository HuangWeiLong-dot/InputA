package com.inputa.next.core.data.local

import android.content.Context
import com.inputa.next.core.data.Meaning
import com.inputa.next.core.data.WordTranslation
import com.inputa.next.core.data.string
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.put

/**
 * 点词弹窗释义的持久缓存（词典 + 机器译文）。
 *
 * 键规则：
 *  - 词典：`d|learningLanguage|term`（小写 term）
 *  - 译文：`t|learningLanguage|targetLanguage|term`
 *
 * 淘汰：各自维护 access-order LRU，词典 / 译文均最多 [MAX_ENTRIES] 条；
 * 超出时丢掉最久未访问的条目。条目带 `fetchedAt`，供 UI 显示缓存年龄，
 * 也供调用方做 stale-while-revalidate（超过 [STALE_AFTER_MS] 仍立刻回填，
 * 再在后台刷新）。
 *
 * 与 [LocalWordStore] 完全隔离：这里不读写词状态。
 */
@Singleton
class WordMeaningCacheStore @Inject constructor(
    @ApplicationContext context: Context,
    private val json: Json,
) {
    data class DictionaryHit(
        val meanings: List<Meaning>,
        val fetchedAt: Long,
    )

    data class TranslationHit(
        val translation: WordTranslation,
        val fetchedAt: Long,
    ) {
        val text: String get() = translation.text
    }

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val lock = Any()

    /** access-order LRU；put/get 都算一次访问。 */
    private val dictionary = object : LinkedHashMap<String, DictionaryHit>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, DictionaryHit>?): Boolean =
            size > MAX_ENTRIES
    }

    private val translations = object : LinkedHashMap<String, TranslationHit>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, TranslationHit>?): Boolean =
            size > MAX_ENTRIES
    }

    init {
        synchronized(lock) {
            loadDictionaryLocked()
            loadTranslationsLocked()
        }
    }

    fun getDictionary(learningLanguage: String, term: String): DictionaryHit? {
        val key = dictionaryKey(learningLanguage, term) ?: return null
        return synchronized(lock) { dictionary[key] }
    }

    fun putDictionary(learningLanguage: String, term: String, meanings: List<Meaning>) {
        if (meanings.isEmpty()) return
        val key = dictionaryKey(learningLanguage, term) ?: return
        val hit = DictionaryHit(meanings = meanings, fetchedAt = System.currentTimeMillis())
        synchronized(lock) {
            dictionary[key] = hit
            persistDictionaryLocked()
        }
    }

    fun getTranslation(
        learningLanguage: String,
        targetLanguage: String,
        term: String,
    ): TranslationHit? {
        val key = translationKey(learningLanguage, targetLanguage, term) ?: return null
        return synchronized(lock) { translations[key] }
    }

    fun putTranslation(
        learningLanguage: String,
        targetLanguage: String,
        term: String,
        value: WordTranslation,
    ) {
        if (value.text.isBlank()) return
        val key = translationKey(learningLanguage, targetLanguage, term) ?: return
        val hit = TranslationHit(translation = value, fetchedAt = System.currentTimeMillis())
        synchronized(lock) {
            translations[key] = hit
            persistTranslationsLocked()
        }
    }

    /** WordTranslator 内存 LRU 的持久层：直接用其 `kind|source|target|input` 键。 */
    fun getRawTranslation(cacheKey: String): TranslationHit? {
        if (cacheKey.isBlank()) return null
        return synchronized(lock) { translations[cacheKey] }
    }

    fun putRawTranslation(cacheKey: String, text: String) {
        val value = text.trim()
        if (cacheKey.isBlank() || value.isEmpty()) return
        val hit = TranslationHit(translation = WordTranslation(value), fetchedAt = System.currentTimeMillis())
        synchronized(lock) {
            translations[cacheKey] = hit
            persistTranslationsLocked()
        }
    }

    fun clear() {
        synchronized(lock) {
            dictionary.clear()
            translations.clear()
            prefs.edit().clear().apply()
        }
    }

    fun isStale(fetchedAt: Long, now: Long = System.currentTimeMillis()): Boolean =
        now - fetchedAt >= STALE_AFTER_MS

    private fun dictionaryKey(learningLanguage: String, term: String): String? {
        val lang = normalizeLanguageKey(learningLanguage) ?: return null
        val word = normalizeTerm(term) ?: return null
        return "d|$lang|$word"
    }

    private fun translationKey(
        learningLanguage: String,
        targetLanguage: String,
        term: String,
    ): String? {
        val source = normalizeLanguageKey(learningLanguage) ?: return null
        val target = normalizeLanguageKey(targetLanguage) ?: return null
        val word = normalizeTerm(term) ?: return null
        return "t|$source|$target|$word"
    }

    private fun normalizeLanguageKey(code: String): String? =
        code.trim().lowercase()
            .substringBefore('-')
            .substringBefore('_')
            .takeIf { it.isNotBlank() }

    private fun normalizeTerm(term: String): String? =
        term.trim().replace(WHITESPACE, " ").lowercase().takeIf { it.isNotEmpty() }

    private fun persistDictionaryLocked() {
        val array = buildJsonArray {
            for ((key, hit) in dictionary) {
                add(
                    buildJsonObject {
                        put("key", key)
                        put("fetchedAt", hit.fetchedAt)
                        put(
                            "meanings",
                            buildJsonArray {
                                hit.meanings.forEach { meaning ->
                                    add(
                                        buildJsonObject {
                                            put("text", meaning.text)
                                            meaning.locale?.let { put("locale", it) }
                                        },
                                    )
                                }
                            },
                        )
                    },
                )
            }
        }
        prefs.edit().putString(KEY_DICTIONARY, array.toString()).apply()
    }

    private fun persistTranslationsLocked() {
        val array = buildJsonArray {
            for ((key, hit) in translations) {
                add(
                    buildJsonObject {
                        put("key", key)
                        put("text", hit.text)
                        hit.translation.youdao?.let { put("youdao", it) }
                        hit.translation.bing?.let { put("bing", it) }
                        put("fetchedAt", hit.fetchedAt)
                    },
                )
            }
        }
        prefs.edit().putString(KEY_TRANSLATIONS, array.toString()).apply()
    }

    private fun loadDictionaryLocked() {
        dictionary.clear()
        val raw = prefs.getString(KEY_DICTIONARY, null) ?: return
        runCatching {
            json.parseToJsonElement(raw).jsonArray.forEach { element ->
                val obj = element as? JsonObject ?: return@forEach
                val key = obj.string("key") ?: return@forEach
                val fetchedAt = obj.longValue("fetchedAt")
                val meanings = (obj["meanings"] as? JsonArray)?.mapNotNull { item ->
                    val meaning = item as? JsonObject ?: return@mapNotNull null
                    val text = meaning.string("text")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    Meaning(text = text, locale = meaning.string("locale"))
                }.orEmpty()
                if (meanings.isNotEmpty()) {
                    dictionary[key] = DictionaryHit(meanings = meanings, fetchedAt = fetchedAt)
                }
            }
        }
        while (dictionary.size > MAX_ENTRIES) {
            val eldest = dictionary.keys.firstOrNull() ?: break
            dictionary.remove(eldest)
        }
    }

    private fun loadTranslationsLocked() {
        translations.clear()
        val raw = prefs.getString(KEY_TRANSLATIONS, null) ?: return
        runCatching {
            json.parseToJsonElement(raw).jsonArray.forEach { element ->
                val obj = element as? JsonObject ?: return@forEach
                val key = obj.string("key") ?: return@forEach
                val text = obj.string("text")?.takeIf { it.isNotBlank() } ?: return@forEach
                val fetchedAt = obj.longValue("fetchedAt")
                val translation = WordTranslation(text, obj.string("youdao"), obj.string("bing"))
                translations[key] = TranslationHit(translation, fetchedAt)
            }
        }
        while (translations.size > MAX_ENTRIES) {
            val eldest = translations.keys.firstOrNull() ?: break
            translations.remove(eldest)
        }
    }

    private fun JsonObject.longValue(key: String): Long =
        (this[key] as? JsonPrimitive)?.content?.toLongOrNull() ?: 0L

    companion object {
        private const val PREFS_NAME = "inputa_next_word_meanings"
        private const val KEY_DICTIONARY = "dictionary"
        private const val KEY_TRANSLATIONS = "translations"

        /** 词典 / 译文各自的 LRU 上限，防止 SharedPreferences JSON 无限膨胀。 */
        const val MAX_ENTRIES = 400

        /** 超过此时长仍立刻展示缓存，但会在后台重新拉取。 */
        const val STALE_AFTER_MS = 7L * 24 * 60 * 60 * 1000

        private val WHITESPACE = Regex("\\s+")

        /** 英文 key；中文模式经 Localization 词典 / ZH_PATTERNS 本地化。 */
        fun ageLabel(fetchedAt: Long, now: Long = System.currentTimeMillis()): String {
            val ageMs = (now - fetchedAt).coerceAtLeast(0L)
            val minutes = ageMs / 60_000L
            val hours = ageMs / 3_600_000L
            val days = ageMs / 86_400_000L
            return when {
                minutes < 1L -> "Cached just now"
                minutes < 60L -> "Cached ${minutes}m ago"
                hours < 24L -> "Cached ${hours}h ago"
                else -> "Cached ${days}d ago"
            }
        }
    }
}
