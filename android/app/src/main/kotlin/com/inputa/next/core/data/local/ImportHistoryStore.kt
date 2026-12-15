package com.inputa.next.core.data.local

import android.content.Context
import com.inputa.next.core.data.LessonSummary
import com.inputa.next.core.data.int
import com.inputa.next.core.data.normalizeLanguage
import com.inputa.next.core.data.string
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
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
 *
 * **语言作用域**：按学习语言分桶。LingQ lessonId 属于 `/api/v3/{lang}/…` 命名空间，
 * 切语言后只展示/请求当前语言桶，绝不用另一门语言的 id 去打当前语言接口。
 */
@Singleton
class ImportHistoryStore @Inject constructor(
    @ApplicationContext context: Context,
    private val json: Json,
) {
    private data class ContentEntry(val fingerprint: String, val title: String, val importedAt: Long)

    private val prefs = context.getSharedPreferences("inputa_next_import_history", Context.MODE_PRIVATE)

    /** 任意语言桶变更时递增，供 UI 用 combine 按当前语言重读列表。 */
    private val _revision = MutableStateFlow(0)
    val revision: StateFlow<Int> = _revision.asStateFlow()

    fun list(language: String): List<ImportedLesson> = loadItems(normalizeLanguage(language))

    fun add(language: String, lesson: LessonSummary) {
        val code = normalizeLanguage(language)
        val entry = ImportedLesson(
            lessonId = lesson.id,
            title = lesson.title,
            level = lesson.level,
            collectionTitle = lesson.collectionTitle,
            importedAt = System.currentTimeMillis(),
        )
        // 同一 lessonId 重复导入时顶替旧记录，列表按 id 唯一。
        val next = loadItems(code).filterNot { it.lessonId == entry.lessonId } + entry
        persistItems(code, next)
        bump()
    }

    /** 只移除列表记录；LingQ 服务端的课程本体不动，资料库里仍在。 */
    fun remove(language: String, lessonId: Int) {
        val code = normalizeLanguage(language)
        persistItems(code, loadItems(code).filterNot { it.lessonId == lessonId })
        bump()
    }

    /** 同一个内容指纹命中过的上一次导入；没有命中返回 null。 */
    fun findDuplicate(language: String, fingerprint: String): DuplicateImport? =
        loadContent(normalizeLanguage(language))
            .firstOrNull { it.fingerprint == fingerprint }
            ?.let { DuplicateImport(title = it.title, importedAt = it.importedAt) }

    /** 记下这次导入的内容指纹，供下次重复导入时提示。 */
    fun recordContent(language: String, fingerprint: String, title: String) {
        val code = normalizeLanguage(language)
        val entry = ContentEntry(
            fingerprint = fingerprint,
            title = title.trim().ifBlank { "Lesson" },
            importedAt = System.currentTimeMillis(),
        )
        val next = (loadContent(code).filterNot { it.fingerprint == fingerprint } + entry)
            .takeLast(MAX_CONTENT_ENTRIES)
        persistContent(code, next)
        bump()
    }

    private fun bump() {
        _revision.value = _revision.value + 1
    }

    private fun persistItems(language: String, items: List<ImportedLesson>) {
        val array = JsonArray(
            items.map { entry ->
                buildJsonObject {
                    put("lessonId", entry.lessonId)
                    put("title", entry.title)
                    entry.level?.let { put("level", it) }
                    entry.collectionTitle?.let { put("collectionTitle", it) }
                    put("importedAt", entry.importedAt)
                }
            },
        )
        prefs.edit().putString(itemsKey(language), array.toString()).apply()
    }

    private fun loadItems(language: String): List<ImportedLesson> {
        migrateLegacyIfNeeded(language)
        val raw = prefs.getString(itemsKey(language), null) ?: return emptyList()
        return parseItems(raw)
    }

    private fun persistContent(language: String, entries: List<ContentEntry>) {
        val array = JsonArray(
            entries.map { entry ->
                buildJsonObject {
                    put("fingerprint", entry.fingerprint)
                    put("title", entry.title)
                    put("importedAt", entry.importedAt)
                }
            },
        )
        prefs.edit().putString(contentKey(language), array.toString()).apply()
    }

    private fun loadContent(language: String): List<ContentEntry> {
        migrateLegacyIfNeeded(language)
        val raw = prefs.getString(contentKey(language), null) ?: return emptyList()
        return parseContent(raw)
    }

    /**
     * 旧版全局 `items` / `content_fingerprints` 一次性迁入首次读取的语言桶，
     * 避免升级后导入历史消失；迁完即删旧键，防止再被挂到别的语言。
     */
    private fun migrateLegacyIfNeeded(language: String) {
        val legacyItems = prefs.getString(KEY_ITEMS_LEGACY, null)
        val legacyContent = prefs.getString(KEY_CONTENT_LEGACY, null)
        if (legacyItems == null && legacyContent == null) return
        val editor = prefs.edit()
        if (legacyItems != null && !prefs.contains(itemsKey(language))) {
            editor.putString(itemsKey(language), legacyItems)
        }
        if (legacyContent != null && !prefs.contains(contentKey(language))) {
            editor.putString(contentKey(language), legacyContent)
        }
        editor.remove(KEY_ITEMS_LEGACY).remove(KEY_CONTENT_LEGACY).apply()
    }

    private fun parseItems(raw: String): List<ImportedLesson> =
        runCatching {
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

    private fun parseContent(raw: String): List<ContentEntry> =
        runCatching {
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

    private fun JsonObject.longValue(key: String): Long =
        (this[key] as? JsonPrimitive)?.content?.toLongOrNull() ?: 0L

    private fun itemsKey(language: String) = "items_$language"

    private fun contentKey(language: String) = "content_fingerprints_$language"

    companion object {
        private const val KEY_ITEMS_LEGACY = "items"
        private const val KEY_CONTENT_LEGACY = "content_fingerprints"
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
