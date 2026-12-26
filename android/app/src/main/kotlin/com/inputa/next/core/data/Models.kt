package com.inputa.next.core.data

import android.icu.text.Collator
import android.icu.text.RuleBasedCollator
import java.util.Locale
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** 账号资料。字段按 LingQ 实际返回做了多别名兜底，缺失就保持 null，不编造。 */
data class Profile(
    val username: String,
    val displayName: String,
    val avatarUrl: String?,
    val knownWords: Int?,
    val lingqCount: Int?,
    val wordsRead: Int?,
    val hoursListened: Double?,
    val streak: Int?,
    val coins: Int?,
    val languageCode: String?,
    val languageName: String?,
    val flag: String?,
)

data class LessonSummary(
    val id: Int,
    val title: String,
    val imageUrl: String?,
    val audioUrl: String?,
    val durationSec: Int?,
    val level: Int?,
    val newWordsCount: Int?,
    val collectionTitle: String?,
    val collectionId: Int?,
    val isCompleted: Boolean,
    val isTaken: Boolean,
    val isCourse: Boolean = false,
    val lessonCount: Int? = null,
    val libraryId: Int? = null,
    val localStats: LessonWordStats? = null,
) {
    // 合集与其预览课可共用课时 ID，但它们是不同的列表和导航目标。
    val displayKey: String
        get() = if (isCourse) "course:${libraryId ?: id}" else "lesson:$id"

    fun levelLabel(): String = levelLabel(level)

    companion object {
        fun levelLabel(level: Int?): String = when {
            level == null -> "—"
            level <= 2 -> "Beg."
            level <= 4 -> "Int."
            else -> "Adv."
        }
    }
}

data class LessonDetail(
    val lesson: LessonSummary,
    val description: String?,
    val text: String?,
    val totalWords: Int?,
    val uniqueWords: Int?,
    val newWords: Int?,
    /** 词数来自 LingQ 接口还是本机分词；接口直出的数据默认算服务端值。 */
    val wordCountSource: WordCountSource = WordCountSource.Server,
    val tags: List<String> = emptyList(),
)

/**
 * 阅读器里的一个可点词。只描述“词”本身，标点和空格属于句子文本，
 * 由 UI 原样渲染；start/end 是它在 sentence.text 里的字符范围。
 */
data class ReaderToken(
    val text: String,
    val start: Int,
    val end: Int,
    val isKnown: Boolean,
    val isUnknown: Boolean,
    val isIgnored: Boolean,
    val wordId: Int?,
    val translation: String?,
    val transliteration: String?,
    /** LingQ 熟练度 1–4；null 表示不是 LingQ 词或服务端没给。 */
    val level: Int? = null,
)

data class ReaderSentence(
    val index: Int,
    val text: String,
    val tokens: List<ReaderToken>,
    val paragraphStart: Boolean = false,
    val readings: List<JapaneseReading> = emptyList(),
    val audioUrl: String? = null,
)

data class VocabCard(
    val id: Int,
    val term: String,
    val translation: String?,
    val level: Int?,
    val status: Int?,
    val tags: List<String>,
)

data class StatsSnapshot(
    val knownWords: Int?,
    val wordsRead: Int?,
    val lingqs: Int?,
    val hoursListened: Double?,
    val streak: Int?,
    val coins: Int?,
    val chart: List<ChartPoint>,
)

data class ChartPoint(val label: String, val value: Float)

data class CardPage(val items: List<VocabCard>, val total: Int?)

/** 资料库书架：一个标题 + 一组课程。 */
data class ShelfSection(val title: String, val lessons: List<LessonSummary>)

/** Explore 顶部的来源筛选（LingQ / Netflix / TED 等）。 */
data class ExploreProvider(
    val id: String,
    val title: String,
    val imageUrl: String?,
    val imageDarkUrl: String?,
)

/** LingQ 1–6 级的展示文案。 */
fun lessonLevelLabel(level: Int?): String = when (level) {
    null -> "All levels"
    1 -> "Beginner 1"
    2 -> "Beginner 2"
    3 -> "Intermediate 1"
    4 -> "Intermediate 2"
    5 -> "Advanced 1"
    6 -> "Advanced 2"
    else -> "Level $level"
}

/** 按完整标题自然排序，同名时用 ID 保证刷新后顺序一致。 */
private val lessonTitleOrder by lazy {
    (Collator.getInstance(Locale.ROOT) as RuleBasedCollator).apply {
        numericCollation = true
        strength = Collator.SECONDARY
        freeze()
    }
}

fun List<LessonSummary>.sortedForDisplay(): List<LessonSummary> {
    val order = compareBy<LessonSummary, String>(lessonTitleOrder) { it.title.trim() }
        .thenBy { it.id }
        .thenBy { it.displayKey }
    return sortedWith(order)
}

/** 课程/合集详情：标题、封面、简介和全部单集。 */
data class CourseDetail(
    val id: Int,
    val title: String,
    val description: String?,
    val imageUrl: String?,
    val level: Int?,
    val lessons: List<LessonSummary>,
    val totalWords: Int? = null,
    val uniqueWords: Int? = null,
    val newWords: Int? = null,
    val localStats: LessonWordStats? = null,
    val tags: List<String> = emptyList(),
)

data class StreakInfo(val current: Int?, val best: Int?)

/** 用户在学的语言（用于左上角头像的语言切换）。 */
data class LearningLanguage(
    val code: String,
    val name: String,
    val knownWords: Int?,
    val lingqCount: Int?,
    val wordsRead: Int?,
    val level: Int?,
    val isActive: Boolean,
)

/** 本地播放队列的一项。课程音频直连 LingQ，不需要自建缓存服务。 */
data class PlaylistEntry(
    val lessonId: Int,
    val title: String,
    val imageUrl: String?,
    val audioUrl: String?,
    val collectionTitle: String?,
    val durationSec: Int?,
    val level: Int?,
)

fun LessonSummary.toPlaylistEntry(): PlaylistEntry = PlaylistEntry(
    lessonId = id,
    title = title,
    imageUrl = imageUrl,
    audioUrl = audioUrl,
    collectionTitle = collectionTitle,
    durationSec = durationSec,
    level = level,
)

/** 词典释义（hints/search）：`text` 是释义，`locale` 是词典语言。 */
data class Meaning(val text: String, val locale: String?)

class ApiException(val code: Int, message: String) : Exception(message)

/** LingQ 路径只接受 `en` / `pt` 这类短代码，把 `en-US`、`zh_Hans` 归一。 */
fun normalizeLanguage(code: String?): String {
    val base = code?.trim()?.lowercase().orEmpty()
        .substringBefore('-')
        .substringBefore('_')
    return base.ifBlank { "en" }
}

fun flagForLanguage(code: String): String = when (normalizeLanguage(code)) {    "en" -> "🇺🇸"
    "es" -> "🇪🇸"
    "fr" -> "🇫🇷"
    "de" -> "🇩🇪"
    "it" -> "🇮🇹"
    "pt" -> "🇵🇹"
    "ru" -> "🇷🇺"
    "ja" -> "🇯🇵"
    "ko" -> "🇰🇷"
    "zh" -> "🇨🇳"
    "ar" -> "🇸🇦"
    "nl" -> "🇳🇱"
    "sv" -> "🇸🇪"
    "pl" -> "🇵🇱"
    "tr" -> "🇹🇷"
    "he" -> "🇮🇱"
    "fi" -> "🇫🇮"
    "no" -> "🇳🇴"
    "da" -> "🇩🇰"
    "cs" -> "🇨🇿"
    "el" -> "🇬🇷"
    "uk" -> "🇺🇦"
    "vi" -> "🇻🇳"
    "th" -> "🇹🇭"
    "id" -> "🇮🇩"
    "ro" -> "🇷🇴"
    "hu" -> "🇭🇺"
    "ca" -> "🇪🇸"
    else -> "🌐"
}

/**
 * 没有对应国旗时返回 null。列表用它决定是画国旗还是退回语言代码徽章，
 * 避免出现一个看不出是哪门语言的地球图标。
 */
fun flagForLanguageOrNull(code: String): String? =
    flagForLanguage(code).takeIf { it != "🌐" }

/** 语言的自称写法，放在英文名下面，选语言时更容易对上号。 */
fun nativeNameForLanguage(code: String): String? = when (normalizeLanguage(code)) {
    "en" -> "English"
    "es" -> "Español"
    "fr" -> "Français"
    "de" -> "Deutsch"
    "it" -> "Italiano"
    "pt" -> "Português"
    "ru" -> "Русский"
    "ja" -> "日本語"
    "ko" -> "한국어"
    "zh" -> "中文"
    "ar" -> "العربية"
    "nl" -> "Nederlands"
    "sv" -> "Svenska"
    "pl" -> "Polski"
    "tr" -> "Türkçe"
    "he" -> "עברית"
    "fi" -> "Suomi"
    "no" -> "Norsk"
    "da" -> "Dansk"
    "cs" -> "Čeština"
    "el" -> "Ελληνικά"
    "uk" -> "Українська"
    "vi" -> "Tiếng Việt"
    "th" -> "ไทย"
    "id" -> "Bahasa Indonesia"
    "ro" -> "Română"
    "hu" -> "Magyar"
    "ca" -> "Català"
    else -> null
}

/**
 * 书写系统：告诉用户这门语言「长什么样」，比一句空泛的介绍更有用，
 * 也解释了为什么阅读器的分词规则按语种区分。
 */
fun scriptForLanguage(code: String): String? = when (normalizeLanguage(code)) {
    "zh" -> "Han characters"
    "ja" -> "Kana and kanji"
    "ko" -> "Hangul"
    "ru", "uk", "bg", "sr" -> "Cyrillic script"
    "ar", "fa", "ur" -> "Arabic script"
    "he" -> "Hebrew script"
    "el" -> "Greek script"
    "hi", "mr", "ne" -> "Devanagari"
    "th" -> "Thai script"
    "en", "es", "fr", "de", "it", "pt", "nl", "sv", "pl", "tr", "fi", "no",
    "da", "cs", "ro", "hu", "ca", "vi", "id", "ms", "tl", "lt", "lv", "et",
    -> "Latin script"
    else -> null
}

// ---------------------------------------------------------------------------
// 宽松 JSON 读取：LingQ 的响应模型没有公开 schema，字段名在不同版本里
// 有 camelCase / snake_case 两种写法，这里统一兜底，缺失返回 null。
// ---------------------------------------------------------------------------

internal fun JsonObject.string(vararg keys: String): String? {
    for (key in keys) {
        val value = this[key] ?: continue
        if (value is JsonNull) continue
        if (value is JsonPrimitive) return value.content
    }
    return null
}

internal fun JsonObject.int(vararg keys: String): Int? {
    for (key in keys) {
        val value = this[key] ?: continue
        if (value !is JsonPrimitive || value is JsonNull) continue
        value.content.toIntOrNull()?.let { return it }
        value.content.toDoubleOrNull()?.let { return it.toInt() }
    }
    return null
}

internal fun JsonObject.double(vararg keys: String): Double? {
    for (key in keys) {
        val value = this[key] ?: continue
        if (value !is JsonPrimitive || value is JsonNull) continue
        value.content.toDoubleOrNull()?.let { return it }
    }
    return null
}

internal fun JsonObject.bool(vararg keys: String): Boolean? {
    for (key in keys) {
        val value = this[key] ?: continue
        if (value !is JsonPrimitive || value is JsonNull) continue
        when (value.content.lowercase()) {
            "true", "1" -> return true
            "false", "0" -> return false
        }
    }
    return null
}

internal fun JsonObject.obj(vararg keys: String): JsonObject? {
    for (key in keys) {
        val value = this[key]
        if (value is JsonObject) return value
    }
    return null
}

internal fun JsonObject.array(vararg keys: String): JsonArray? {
    for (key in keys) {
        val value = this[key]
        if (value is JsonArray) return value
    }
    return null
}

/**
 * 解析课程等级。LingQ 的 `level` 有三种形态，必须都能读出来，供筛选和预览使用：
 * 数字、数字字符串，或 `{id, value, label}` 对象；少数接口只给 "Beginner 1" 这样的标签。
 */
internal fun JsonObject.levelValue(): Int? =
    int("level", "levelId", "level_id")
        ?: obj("level")?.let { nested ->
            nested.int("id", "value", "level")
                ?: levelFromLabel(nested.string("label", "name", "title"))
        }
        ?: levelFromLabel(string("level"))
        ?: levelFromLabel(string("levelLabel", "level_label", "levelName", "level_name"))

/** "Beginner 1" / "intermediate" / "2" 之类的标签转成 1–6。 */
internal fun levelFromLabel(label: String?): Int? {
    val text = label?.trim()?.lowercase() ?: return null
    if (text.isEmpty()) return null
    val number = Regex("(\\d)").find(text)?.groupValues?.get(1)?.toIntOrNull()
    val base = when {
        "begin" in text -> 0
        "intermed" in text -> 2
        "advanc" in text -> 4
        else -> return number?.coerceIn(1, 6)
    }
    return (base + (number ?: 1)).coerceIn(1, 6)
}

/** 展开 DRF 的 `{results:[...]}` / `{data:{...}}` / 单对象包装。 */
internal fun unwrapSingle(root: JsonElement): JsonObject? {
    if (root is JsonObject) {
        root.array("results")?.firstOrNull()?.let { if (it is JsonObject) return it }
        root.obj("data", "profile", "result")?.let { return it }
        return root
    }
    if (root is JsonArray) return root.firstOrNull() as? JsonObject
    return null
}

internal fun JsonElement.collectObjects(
    limit: Int = 400,
    predicate: (JsonObject) -> Boolean,
): List<JsonObject> {
    val out = ArrayList<JsonObject>()
    fun walk(element: JsonElement) {
        if (out.size >= limit) return
        when (element) {
            is JsonObject -> {
                if (predicate(element)) {
                    out += element
                    return
                }
                element.values.forEach(::walk)
            }

            is JsonArray -> element.forEach(::walk)
            else -> Unit
        }
    }
    walk(this)
    return out
}

/** 视频条目外层 id 可能只标识资料库记录。 */
internal fun JsonObject.contentId(): Int? =
    int("contentId", "content_id", "lessonId", "lesson_id")
        ?: obj("lesson", "content")?.int("contentId", "content_id", "lessonId", "lesson_id", "id", "pk")
        ?: int("lesson")

internal fun JsonObject.looksLikeLesson(): Boolean {
    val hasId = contentId() != null || int("id", "pk") != null
    val hasTitle = string("title", "name") != null ||
        obj("lessonPreview", "lesson_preview")?.string("title", "name") != null
    val hasMarker = keys.any {
        it in setOf(
            "audioUrl", "audio_url", "imageUrl", "image_url", "newWordsCount", "new_words_count",
            "duration", "collectionTitle", "collection_title", "isCompleted", "is_completed",
            "isTaken", "is_taken", "originalImageUrl", "lessonPreview", "lesson_preview",
            "lessonsCount", "lessons_count", "lessonCount", "lesson_count", "num_lessons", "child_count", "lessons", "type",
        )
    }
    return hasId && hasTitle && hasMarker
}

/**
 * 资料库里的 item 既可能是单课，也可能是课程/合集（带 lessonPreview / lessonsCount）。
 * 课程用 lessonPreview 的真实 lesson id 打开，避免拿课程 id 去请求 /lessons/ 导致 404。
 */
internal fun JsonObject.toLessonSummary(): LessonSummary? {
    val previewElement = this["lessonPreview"] ?: this["lesson_preview"]
    val previewObject = previewElement as? JsonObject
    val directId = contentId() ?: int("id", "pk")
        ?: return null
    val title = string("title", "name")?.trim().orEmpty()
        .ifBlank { previewObject?.string("title", "name")?.trim().orEmpty() }
        .ifBlank { return null }

    // lessonPreview 既可能是嵌套对象，也可能只是一个 lesson id。
    val previewId = when (previewElement) {
        is JsonObject -> previewElement.int(
            "contentId", "content_id", "lessonId", "lesson_id", "id", "pk",
        )

        is JsonPrimitive -> previewElement.content.toIntOrNull()
        else -> null
    }
    val lessonsArray = array("lessons")
    val firstLessonElement = lessonsArray?.firstOrNull()
        ?: (this["lessons"] as? JsonObject)?.values?.firstOrNull()
    val firstLessonId = when (firstLessonElement) {
        is JsonObject -> firstLessonElement.int(
            "contentId", "content_id", "lessonId", "lesson_id", "id", "pk",
        )

        is JsonPrimitive -> firstLessonElement.content.toIntOrNull()
        else -> null
    }
    val lessonCount = int("lessonsCount", "lessons_count", "lessonCount", "lesson_count", "num_lessons", "child_count")
        ?.takeIf { it >= 0 }
        ?: obj("lessons")?.int("count")
        ?: lessonsArray?.size?.takeIf { it > 0 }
        ?: (this["lessons"] as? JsonObject)?.size?.takeIf { it > 0 }
    val hasPreview = previewElement != null && previewElement !is JsonNull
    // LibraryItemType 的取值来自 APK：content / collection / folder。
    val type = string("type")?.lowercase()
    val isCourse = when (type) {
        "collection", "course", "folder" -> true
        "content", "lesson", "video" -> false
        else -> bool("isCourse", "is_course") ?: (hasPreview || (lessonCount ?: 0) > 0 ||
            lessonsArray != null || obj("lessons") != null)
    }
    val lessonId = if (isCourse) {
        previewId ?: firstLessonId ?: directId
    } else {
        directId
    }
    val stats = previewObject ?: this

    val collection = obj("collection")
    val durationRaw = stats.double("duration", "durationSec", "duration_sec", "audioDuration")
        ?: double("duration")
    // LingQ 大部分接口给秒；极少数字段给毫秒，超过 6 小时就按毫秒处理。
    val duration = durationRaw?.let { if (it > 21_600) (it / 1000.0).toInt() else it.toInt() }
    return LessonSummary(
        id = lessonId,
        title = title,
        imageUrl = string(
            "imageUrl", "image_url", "originalImageUrl", "original_image_url",
            "mediaImageUrl", "media_image_url",
        ) ?: stats.string("imageUrl", "image_url")
            ?: collection?.string("imageUrl", "image_url"),
        audioUrl = stats.string("audioUrl", "audio_url")
            ?: stats.obj("audio")?.string("url", "audioUrl", "audio_url")
            ?: string("audioUrl", "audio_url")
            ?: obj("audio")?.string("url", "audioUrl", "audio_url"),
        durationSec = duration,
        level = levelValue() ?: stats.levelValue() ?: collection?.levelValue(),
        newWordsCount = stats.int("newWordsCount", "new_words_count", "newWords", "new_words"),
        collectionTitle = if (isCourse) {
            null
        } else {
            string("collectionTitle", "collection_title")
                ?: collection?.string("title", "name")
        },
        collectionId = if (isCourse) {
            null
        } else {
            int("collectionId", "collection_id")
                ?: collection?.int("id", "collectionId", "collection_id")
        },
        isCompleted = stats.bool("isCompleted", "is_completed") ?: false,
        isTaken = bool("isTaken", "is_taken") ?: stats.bool("isTaken", "is_taken") ?: false,
        isCourse = isCourse,
        lessonCount = lessonCount,
        libraryId = if (isCourse) int("collectionId", "collection_id", "id", "pk") else int("id", "pk"),
    )
}

/** 只保留 LingQ 标识的首页书架。分级以书架为准，预览课的等级可能不同。 */
data class HomeShelves(
    val stories: List<LessonSummary> = emptyList(),
    val guided: List<LessonSummary> = emptyList(),
    val storyUrl: String? = null,
    val guidedUrls: Map<Int, String> = emptyMap(),
)

private fun String.shelfKey(): String = lowercase().filter { it.isLetterOrDigit() }

private val guidedLevelNames = (1..6).associateBy { lessonLevelLabel(it).shelfKey() }
private val guidedKeys = setOf("guidedcourses", "guidedcourse", "guided", "引导课程", "指导课程")
private val storyKeys = setOf("ministories", "lingqministories", "迷你故事", "微型故事")

internal fun JsonObject.lessonPosition(): Int? =
    int("position", "order", "sortOrder", "sort_order", "lessonOrder", "lesson_order",
        "courseOrder", "course_order", "collectionOrder", "collection_order", "rank")

internal fun JsonElement.homeShelves(): HomeShelves {
    val stories = mutableListOf<Pair<LessonSummary, Int?>>()
    val guided = mutableListOf<Pair<LessonSummary, Int?>>()
    val guidedUrls = mutableMapOf<Int, String>()
    var storyUrl: String? = null

    fun visit(node: JsonElement, section: String? = null, level: Int? = null) {
        when (node) {
            is JsonArray -> node.forEach { visit(it, section, level) }
            is JsonObject -> {
                val labels = listOfNotNull(
                    node.string("slug", "code", "key", "shelf", "shelfName", "shelf_name", "shelfType", "shelf_type"),
                    node.string("title", "name"),
                    node.string("type"),
                ).map { it.shelfKey() }
                val guidedLabel = labels.firstOrNull { label ->
                    guidedKeys.any { key -> label == key || label.removePrefix(key) in guidedLevelNames }
                }
                val current = when {
                    guidedLabel != null -> "guided"
                    labels.any { it in storyKeys } -> "stories"
                    else -> section
                }
                // /shelves/ 返回书架目录，真正的课时和合集在 tabs[].apiUrl。
                val tabs = node.array("tabs")?.filterIsInstance<JsonObject>().orEmpty()
                if (current != null && tabs.isNotEmpty()) {
                    tabs.forEachIndexed { index, tab ->
                        val url = tab.string("apiUrl", "api_url")?.takeIf { it.isNotBlank() } ?: return@forEachIndexed
                        if (current == "stories" && storyUrl == null) storyUrl = url
                        if (current == "guided") {
                            val title = tab.string("title", "name")?.shelfKey()
                            val tabLevel = guidedLevelNames[title] ?: tab.levelValue()
                                ?: if (tabs.size == 1) node.levelValue() ?: index + 1 else index + 1
                            if (tabLevel in 1..6) guidedUrls.putIfAbsent(tabLevel, url)
                        }
                    }
                    return
                }
                val hasChildren = node.array("items", "contents", "collections", "courses", "shelves", "levels") != null
                val groupLevel = labels.firstNotNullOfOrNull { guidedLevelNames[it] }
                    ?: guidedLabel?.let { label -> guidedKeys.firstNotNullOfOrNull { guidedLevelNames[label.removePrefix(it)] } }
                    ?: level
                if (current != null && !hasChildren && node.looksLikeLesson() &&
                    !(guidedLabel != null && node.array("lessons") != null)
                ) {
                    val lesson = node.toLessonSummary() ?: return
                    if (current == "guided" && lesson.isCourse) {
                        guided += lesson.copy(level = groupLevel ?: lesson.level) to node.lessonPosition()
                    }
                    if (current == "stories") stories += lesson to node.lessonPosition()
                    return
                }
                node.forEach { (key, value) ->
                    val childSection = when (key.shelfKey()) {
                        in storyKeys -> "stories"
                        in guidedKeys -> "guided"
                        else -> current
                    }
                    val childLevel = if (childSection == "guided") {
                        guidedLevelNames[key.shelfKey()] ?: key.toIntOrNull()?.takeIf { it in 1..6 }
                            ?: groupLevel ?: node.levelValue()
                    } else null
                    visit(value, childSection, childLevel)
                }
            }
            else -> Unit
        }
    }
    visit(this)
    val ordered = guided.groupBy { it.first.level }.entries.sortedBy { it.key ?: Int.MAX_VALUE }
        .flatMap { (_, group) ->
            group.inShelfOrder()
        }
    return HomeShelves(stories.inShelfOrder(), ordered, storyUrl, guidedUrls)
}

internal fun JsonElement.shelfItems(courses: Boolean): List<Pair<LessonSummary, Int?>> {
    val page = (this as? JsonObject)?.array("results", "items", "lessons", "collections") ?: this
    val items = (page as? JsonArray)?.filterIsInstance<JsonObject>()
        ?: page.collectObjects { it.looksLikeLesson() }
    return items.mapNotNull { item ->
        val row = if (courses) item.obj("collection", "course") ?: item else item
        val lesson = row.toLessonSummary() ?: return@mapNotNull null
        val summary = if (courses && row.string("type") == null && !lesson.isCourse) {
            lesson.copy(isCourse = true, libraryId = row.int("collectionId", "collection_id", "id", "pk"))
        } else lesson
        summary to (item.lessonPosition() ?: row.lessonPosition())
    }
}

// 缺少位置时保留书架原始顺序。
internal fun List<Pair<LessonSummary, Int?>>.inShelfOrder(): List<LessonSummary> {
    val rows = if (all { it.second != null }) sortedBy { it.second } else this
    return rows.map { it.first }.distinctBy { it.displayKey }
}

// 有些语言在标题前带 LingQ Mini Stories，首篇还会分成 1a、1b、1c。
private val storyNumber = Regex(
    """^(?:LingQ\s+Mini\s+Stories\D*?)?(\d+)\s*([a-z]?)\b""",
    RegexOption.IGNORE_CASE,
)

internal fun List<LessonSummary>.inStoryOrder(): List<LessonSummary> {
    val numbered = map { story ->
        val match = storyNumber.find(story.title.trim()) ?: return this
        val number = match.groupValues[1].toIntOrNull() ?: return this
        Triple(number, match.groupValues[2].lowercase(), story)
    }
    return numbered.sortedWith(compareBy({ it.first }, { it.second })).map { it.third }
}

internal fun JsonElement.toLessons(level: Int? = null): List<LessonSummary> =
    collectObjects { it.looksLikeLesson() }
        .mapNotNull { it.toLessonSummary() }
        .filter { level == null || it.level == level }
        .distinctBy { it.displayKey }

internal fun JsonObject.toProfile(): Profile {
    val languageObject = obj("learnLanguage", "learningLanguage", "activeLanguage", "language")
    val languageArray = array("languages")?.mapNotNull { it as? JsonObject }
    val activeLanguage = languageArray?.firstOrNull { it.bool("isActive", "is_active") == true }
        ?: languageArray?.firstOrNull()
    val source = activeLanguage ?: this
    val first = string("first_name", "firstName").orEmpty()
    val last = string("last_name", "lastName").orEmpty()
    val display = string("displayName", "display_name", "fullName", "full_name", "name")
        ?: listOf(first, last).filter { it.isNotBlank() }.joinToString(" ").ifBlank { null }
        ?: string("username")
        ?: "LingQ"
    return Profile(
        username = string("username", "email") ?: "LingQ",
        displayName = display,
        avatarUrl = string("avatarUrl", "avatar_url", "avatar", "image", "imageUrl", "image_url"),
        knownWords = source.int("knownWords", "known_words", "knownWordsCount", "known_words_count")
            ?: int("knownWords", "known_words", "knownWordsCount"),
        lingqCount = source.int("lingqsCount", "lingqs_count", "lingqCount", "lingq_count")
            ?: int("lingqsCount", "lingqs_count"),
        wordsRead = source.int("wordsRead", "words_read") ?: int("wordsRead", "words_read"),
        hoursListened = source.double("hoursListened", "hours_listened", "hours")
            ?: double("hoursListened", "hours_listened"),
        streak = int("streak", "dayStreak", "day_streak", "dailyStreak")
            ?: source.int("streak", "dayStreak", "day_streak"),
        coins = int("coins", "coinBalance", "coin_balance"),
        languageCode = languageObject?.string("code", "languageCode", "language_code", "isoCode")
            ?: source.string("languageCode", "language_code", "code")
            ?: string("learnLanguageCode", "learn_language_code"),
        languageName = languageObject?.string("name", "title", "languageName")
            ?: source.string("languageName", "language_name"),
        flag = languageObject?.string("flag", "flagUrl", "flag_url", "country"),
    )
}

internal fun String.absoluteUrl(): String? {
    val value = trim()
    if (value.isBlank()) return null
    return when {
        value.startsWith("http://") || value.startsWith("https://") -> value
        value.startsWith("//") -> "https:$value"
        value.startsWith("/") -> "https://www.lingq.com$value"
        else -> "https://www.lingq.com/$value"
    }
}

private val lessonNumber = Regex(
    """(?i)^(?:(?:lesson|unit|part|chapter|episode)\s*)?(?:第\s*)?(\d+)(?=\D|$)|[-–—:：#]\s*(\d+)\s*$""",
)

internal fun List<JsonObject>.courseLessons(entries: List<JsonElement>): List<LessonSummary> {
    val lessons = linkedMapOf<Int, LessonSummary>()
    val positions = mutableMapOf<Int, Int>()
    for (row in this) {
        val lesson = row.toLessonSummary() ?: continue
        lessons.putIfAbsent(lesson.id, lesson)
        row.lessonPosition()?.let { positions.putIfAbsent(lesson.id, it) }
    }
    // 只接受完整且无重复的课序，避免把空值或通用排名当成第一课。
    if (positions.size == lessons.size && positions.values.toSet().size == lessons.size) {
        return lessons.values.sortedBy { positions.getValue(it.id) }
    }
    val ids = entries.mapNotNull { entry ->
        when (entry) {
            is JsonPrimitive -> entry.content.toIntOrNull()
            is JsonObject -> entry.contentId() ?: entry.int("id", "pk")
            else -> null
        }
    }.distinct()
    val ordered = ids.mapNotNull(lessons::get)
    if (ordered.size == lessons.size && entries.any { it is JsonPrimitive }) return ordered

    // 搜索结果可能按热度返回。只有整组标题都带不同的课号时才按数字排序。
    val numbered = lessons.values.mapNotNull { lesson ->
        val match = lessonNumber.find(lesson.title) ?: return@mapNotNull null
        val number = match.groupValues[1].ifEmpty { match.groupValues[2] }.toIntOrNull()
        number?.let { it to lesson }
    }
    if (numbered.size == lessons.size && numbered.map { it.first }.toSet().size == lessons.size) {
        return numbered.sortedBy { it.first }.map { it.second }
    }
    val listed = ids.toSet()
    return ordered + lessons.values.filterNot { it.id in listed }
}
