package com.inputa.next.core.data.local

import android.content.Context
import com.inputa.next.core.data.LessonSummary
import com.inputa.next.core.data.PlaylistEntry
import com.inputa.next.core.data.int
import com.inputa.next.core.data.normalizeLanguage
import com.inputa.next.core.data.string
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.put

/**
 * 本地播放列表。LingQ 自己的 PlaylistEntity 也是纯本地的，
 * 服务端没有 playlist 接口，所以这里按同样的思路只存本机。
 *
 * **语言作用域**：按学习语言分桶。音频 URL 与 lessonId 都属于该语言命名空间，
 * 切语言后只展示当前语言的队列，避免跨语言误播或误请求。
 */
@Singleton
class PlaylistStore @Inject constructor(
    @ApplicationContext context: Context,
    private val json: Json,
) {
    private val prefs = context.getSharedPreferences("inputa_next_playlist", Context.MODE_PRIVATE)

    /** 任意语言桶变更时递增，供 UI 用 combine 按当前语言重读列表。 */
    private val _revision = MutableStateFlow(0)
    val revision: StateFlow<Int> = _revision.asStateFlow()

    fun list(language: String): List<PlaylistEntry> = load(normalizeLanguage(language))

    fun add(language: String, lesson: LessonSummary): Boolean = add(
        language,
        PlaylistEntry(
            lessonId = lesson.id,
            title = lesson.title,
            imageUrl = lesson.imageUrl,
            audioUrl = lesson.audioUrl,
            collectionTitle = lesson.collectionTitle,
            durationSec = lesson.durationSec,
            level = lesson.level,
        ),
    )

    /** 通知栏“加入播放列表”直接拿当前播放的条目。 */
    fun add(language: String, entry: PlaylistEntry): Boolean {
        val code = normalizeLanguage(language)
        val current = load(code)
        if (current.any { it.lessonId == entry.lessonId }) return false
        persist(code, current + entry)
        bump()
        return true
    }

    fun remove(language: String, lessonId: Int) {
        val code = normalizeLanguage(language)
        persist(code, load(code).filterNot { it.lessonId == lessonId })
        bump()
    }

    fun clear(language: String) {
        val code = normalizeLanguage(language)
        persist(code, emptyList())
        bump()
    }

    fun contains(language: String, lessonId: Int): Boolean =
        load(normalizeLanguage(language)).any { it.lessonId == lessonId }

    /** 按顺序追加多门课；已在队列里的跳过。返回新加入的数量。 */
    fun addAll(language: String, lessons: List<LessonSummary>): Int {
        var added = 0
        lessons.forEach { lesson ->
            if (add(language, lesson)) added++
        }
        return added
    }

    /** 列表非空且每门课都已在当前语言队列中。 */
    fun containsAll(language: String, lessonIds: Collection<Int>): Boolean =
        lessonIds.isNotEmpty() && lessonIds.all { contains(language, it) }

    private fun bump() {
        _revision.value = _revision.value + 1
    }

    private fun persist(language: String, items: List<PlaylistEntry>) {
        val array = JsonArray(
            items.map { entry ->
                buildJsonObject {
                    put("lessonId", entry.lessonId)
                    put("title", entry.title)
                    entry.imageUrl?.let { put("imageUrl", it) }
                    entry.audioUrl?.let { put("audioUrl", it) }
                    entry.collectionTitle?.let { put("collectionTitle", it) }
                    entry.durationSec?.let { put("durationSec", it) }
                    entry.level?.let { put("level", it) }
                }
            },
        )
        prefs.edit().putString(key(language), array.toString()).apply()
    }

    private fun load(language: String): List<PlaylistEntry> {
        migrateLegacyIfNeeded(language)
        val raw = prefs.getString(key(language), null) ?: return emptyList()
        return runCatching {
            json.parseToJsonElement(raw).jsonArray.mapNotNull { element ->
                val obj = element as? JsonObject ?: return@mapNotNull null
                val id = obj.int("lessonId") ?: return@mapNotNull null
                PlaylistEntry(
                    lessonId = id,
                    title = obj.string("title") ?: "Lesson",
                    imageUrl = obj.string("imageUrl"),
                    audioUrl = obj.string("audioUrl"),
                    collectionTitle = obj.string("collectionTitle"),
                    durationSec = obj.int("durationSec"),
                    level = obj.int("level"),
                )
            }
        }.getOrDefault(emptyList())
    }

    /**
     * 旧版全局 `items` 一次性迁入首次读取的语言桶，迁完删旧键，
     * 避免同一份列表再被挂到其它语言。
     */
    private fun migrateLegacyIfNeeded(language: String) {
        val legacy = prefs.getString(KEY_LEGACY, null) ?: return
        if (!prefs.contains(key(language))) {
            prefs.edit().putString(key(language), legacy).remove(KEY_LEGACY).apply()
        } else {
            prefs.edit().remove(KEY_LEGACY).apply()
        }
    }

    private fun key(language: String) = "items_$language"

    private companion object {
        const val KEY_LEGACY = "items"
    }
}
