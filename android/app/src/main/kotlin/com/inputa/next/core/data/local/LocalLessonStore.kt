package com.inputa.next.core.data.local

import android.content.Context
import com.inputa.next.core.data.LessonSummary
import com.inputa.next.core.data.int
import com.inputa.next.core.data.normalizeLanguage
import com.inputa.next.core.data.string
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

/** 本机自定义课程的一条记录。 */
data class LocalLesson(
    val id: Int,
    val title: String,
    val text: String,
    val language: String,
    val createdAt: Long,
    val updatedAt: Long,
    val guest: Boolean = false,
)

/** 阅读器 / CurrentLesson 按 [LessonSummary] 走；负 id 是本机课程的标记。 */
fun LocalLesson.toLessonSummary() = LessonSummary(
    id = id,
    title = title,
    imageUrl = null,
    audioUrl = null,
    durationSec = null,
    level = null,
    newWordsCount = null,
    collectionTitle = null,
    collectionId = null,
    isCompleted = false,
    isTaken = false,
    libraryId = null,
)

/**
 * 本机自定义课程。与词状态同一套 local-first 思路：不经过 LingQ、不回写服务端。
 * id 取负数段（-1 递减）避免与 LingQ 的正数 lessonId 撞车——阅读器、
 * LessonTextCache、统计都按 Int id 索引，负数天然区分来源。
 *
 * **语言作用域**：持久结构保留全量；每条记录带 [LocalLesson.language]。
 * Lessons 页与打开路径只应展示/允许 `language ==` 活动语言的条目，切语言后其它语言的课隐藏而非删除。
 */
@Singleton
class LocalLessonStore @Inject constructor(
    @ApplicationContext context: Context,
    private val json: Json,
    private val session: com.inputa.next.core.data.SessionStore,
    private val current: com.inputa.next.core.data.CurrentLesson,
    private val textCache: com.inputa.next.core.data.LessonTextCache,
    private val completion: LessonCompletionStore,
) {
    private val prefs = context.getSharedPreferences("inputa_next_local_lessons", Context.MODE_PRIVATE)

    private val _items = MutableStateFlow(load())
    val items = _items.asStateFlow()

    fun get(id: Int): LocalLesson? = _items.value.firstOrNull { it.id == id && it.guest == session.isGuest }

    /** Lessons 页等只展示活动语言下的本机课。 */
    fun forLanguage(language: String): List<LocalLesson> {
        val code = normalizeLanguage(language)
        return _items.value.filter { it.guest == session.isGuest && normalizeLanguage(it.language) == code }
    }

    fun create(title: String, language: String, text: String): LocalLesson {
        val now = System.currentTimeMillis()
        val lesson = LocalLesson(
            id = allocateId(),
            title = title,
            text = text,
            language = language,
            createdAt = now,
            updatedAt = now,
            guest = session.isGuest,
        )
        _items.value = _items.value + lesson
        persist()
        return lesson
    }

    fun update(lesson: LocalLesson) {
        _items.value = _items.value.map {
            if (it.id == lesson.id) lesson.copy(updatedAt = System.currentTimeMillis()) else it
        }
        persist()
    }

    fun remove(id: Int) {
        val lesson = get(id) ?: return
        if (normalizeLanguage(lesson.language) != session.language()) return
        _items.value = _items.value.filterNot { it.id == id }
        persist()
        textCache.remove(lesson.language, id)
        completion.remove(lesson.language, id)
        if (current.lesson?.id == id) current.clear()
    }

    /** 负数 id 从 -1 起递减并持久化，删光课程也不会撞号。 */
    private fun allocateId(): Int {
        val id = prefs.getInt(KEY_NEXT_ID, -1)
        prefs.edit().putInt(KEY_NEXT_ID, id - 1).apply()
        return id
    }

    private fun persist() {
        val array = JsonArray(
            _items.value.map { lesson ->
                buildJsonObject {
                    put("id", lesson.id)
                    put("title", lesson.title)
                    put("text", lesson.text)
                    put("language", lesson.language)
                    put("createdAt", lesson.createdAt)
                    put("updatedAt", lesson.updatedAt)
                    put("guest", lesson.guest)
                }
            },
        )
        prefs.edit().putString(KEY_ITEMS, array.toString()).apply()
    }

    private fun load(): List<LocalLesson> {
        val raw = prefs.getString(KEY_ITEMS, null) ?: return emptyList()
        return runCatching {
            json.parseToJsonElement(raw).jsonArray.mapNotNull { element ->
                val obj = element as? JsonObject ?: return@mapNotNull null
                val id = obj.int("id") ?: return@mapNotNull null
                val text = obj.string("text") ?: return@mapNotNull null
                LocalLesson(
                    id = id,
                    title = obj.string("title") ?: "Lesson",
                    text = text,
                    language = obj.string("language") ?: "en",
                    createdAt = obj.longValue("createdAt"),
                    updatedAt = obj.longValue("updatedAt"),
                    guest = obj["guest"]?.toString() == "true",
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun JsonObject.longValue(key: String): Long =
        (this[key] as? JsonPrimitive)?.content?.toLongOrNull() ?: 0L

    private companion object {
        const val KEY_ITEMS = "items"
        const val KEY_NEXT_ID = "nextId"
    }
}
