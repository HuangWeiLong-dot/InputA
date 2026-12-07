package com.inputa.next.core.data.local

import android.content.Context
import com.inputa.next.core.data.LessonSummary
import com.inputa.next.core.data.int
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

/** 一条导入历史：只存列表回显需要的最小字段，详情仍由 LingQ 接口按 id 提供。 */
data class ImportedLesson(
    val lessonId: Int,
    val title: String,
    val level: Int?,
    val collectionTitle: String?,
    val importedAt: Long,
)

/** 导入的是服务端课程：还原成 [LessonSummary] 后走既有的课程预览/阅读路径。 */
fun ImportedLesson.toLessonSummary() = LessonSummary(
    id = lessonId,
    title = title,
    imageUrl = null,
    audioUrl = null,
    durationSec = null,
    level = level,
    newWordsCount = null,
    collectionTitle = collectionTitle,
    collectionId = null,
    isCompleted = false,
    isTaken = false,
    libraryId = lessonId,
)

/**
 * 导入历史（正向记录）：让导入过的课程在课程页有入口。
 * 只记录本功能上线后的导入；服务端资料库才是课程本身的权威存储。
 */
@Singleton
class ImportHistoryStore @Inject constructor(
    @ApplicationContext context: Context,
    private val json: Json,
) {
    private val prefs = context.getSharedPreferences("inputa_next_import_history", Context.MODE_PRIVATE)

    private val _items = MutableStateFlow(load())
    val items = _items.asStateFlow()

    fun add(lesson: LessonSummary) {
        val entry = ImportedLesson(
            lessonId = lesson.id,
            title = lesson.title,
            level = lesson.level,
            collectionTitle = lesson.collectionTitle,
            importedAt = System.currentTimeMillis(),
        )
        // 同一 lessonId 重复导入时顶替旧记录，列表按 id 唯一。
        _items.value = _items.value.filterNot { it.lessonId == entry.lessonId } + entry
        persist()
    }

    /** 只移除列表记录；LingQ 服务端的课程本体不动，资料库里仍在。 */
    fun remove(lessonId: Int) {
        _items.value = _items.value.filterNot { it.lessonId == lessonId }
        persist()
    }

    private fun persist() {
        val array = JsonArray(
            _items.value.map { entry ->
                buildJsonObject {
                    put("lessonId", entry.lessonId)
                    put("title", entry.title)
                    entry.level?.let { put("level", it) }
                    entry.collectionTitle?.let { put("collectionTitle", it) }
                    put("importedAt", entry.importedAt)
                }
            },
        )
        prefs.edit().putString(KEY_ITEMS, array.toString()).apply()
    }

    private fun load(): List<ImportedLesson> {
        val raw = prefs.getString(KEY_ITEMS, null) ?: return emptyList()
        return runCatching {
            json.parseToJsonElement(raw).jsonArray.mapNotNull { element ->
                val obj = element as? JsonObject ?: return@mapNotNull null
                val id = obj.int("lessonId") ?: return@mapNotNull null
                ImportedLesson(
                    lessonId = id,
                    title = obj.string("title") ?: "Lesson",
                    level = obj.int("level"),
                    collectionTitle = obj.string("collectionTitle"),
                    importedAt = obj.longValue("importedAt"),
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun JsonObject.longValue(key: String): Long =
        (this[key] as? JsonPrimitive)?.content?.toLongOrNull() ?: 0L

    private companion object {
        const val KEY_ITEMS = "items"
    }
}
