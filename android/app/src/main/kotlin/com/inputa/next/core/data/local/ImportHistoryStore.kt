package com.inputa.next.core.data.local

import android.content.Context
import com.inputa.next.core.data.LessonSummary
import com.inputa.next.core.data.int
import com.inputa.next.core.data.string
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.MessageDigest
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

/** 内容指纹命中：同一份正文/链接已经导入过，界面据此先提示而不是直接重复提交。 */
data class DuplicateImport(val title: String, val importedAt: Long)

/**
 * 导入历史（正向记录）：让导入过的课程在课程页有入口。
 * 只记录本功能上线后的导入；服务端资料库才是课程本身的权威存储。
 */
@Singleton
class ImportHistoryStore @Inject constructor(
    @ApplicationContext context: Context,
    private val json: Json,
) {
    private data class ContentEntry(val fingerprint: String, val title: String, val importedAt: Long)

    private val prefs = context.getSharedPreferences("inputa_next_import_history", Context.MODE_PRIVATE)

    private val _items = MutableStateFlow(load())
    val items = _items.asStateFlow()

    /** 内容指纹索引：只服务重复导入提示，不出现在任何列表里。 */
    private var contentEntries: List<ContentEntry> = loadContent()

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

    /** 同一个内容指纹命中过的上一次导入；没有命中返回 null。 */
    fun findDuplicate(fingerprint: String): DuplicateImport? =
        contentEntries.firstOrNull { it.fingerprint == fingerprint }
            ?.let { DuplicateImport(title = it.title, importedAt = it.importedAt) }

    /** 记下这次导入的内容指纹，供下次重复导入时提示。 */
    fun recordContent(fingerprint: String, title: String) {
        val entry = ContentEntry(
            fingerprint = fingerprint,
            title = title.trim().ifBlank { "Lesson" },
            importedAt = System.currentTimeMillis(),
        )
        contentEntries = (contentEntries.filterNot { it.fingerprint == fingerprint } + entry)
            .takeLast(MAX_CONTENT_ENTRIES)
        persistContent()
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

    private fun persistContent() {
        val array = JsonArray(
            contentEntries.map { entry ->
                buildJsonObject {
                    put("fingerprint", entry.fingerprint)
                    put("title", entry.title)
                    put("importedAt", entry.importedAt)
                }
            },
        )
        prefs.edit().putString(KEY_CONTENT, array.toString()).apply()
    }

    private fun loadContent(): List<ContentEntry> {
        val raw = prefs.getString(KEY_CONTENT, null) ?: return emptyList()
        return runCatching {
            json.parseToJsonElement(raw).jsonArray.mapNotNull { element ->
                val obj = element as? JsonObject ?: return@mapNotNull null
                val fingerprint = obj.string("fingerprint") ?: return@mapNotNull null
                ContentEntry(
                    fingerprint = fingerprint,
                    title = obj.string("title") ?: "Lesson",
                    importedAt = obj.longValue("importedAt"),
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun JsonObject.longValue(key: String): Long =
        (this[key] as? JsonPrimitive)?.content?.toLongOrNull() ?: 0L

    companion object {
        private const val KEY_ITEMS = "items"
        private const val KEY_CONTENT = "content_fingerprints"
        private const val MAX_CONTENT_ENTRIES = 100

        /**
         * 内容指纹：忽略空白与大小写差异后取 SHA-256，只有同一份正文/链接才会命中，
         * 换个标题重复导入也能认出来。
         */
        fun fingerprintOf(content: String): String {
            val normalized = content.trim().replace(Regex("""\s+"""), " ").lowercase()
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(normalized.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}
