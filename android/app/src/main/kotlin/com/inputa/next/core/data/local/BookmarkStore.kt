package com.inputa.next.core.data.local

import android.content.Context
import com.inputa.next.core.data.LessonSummary
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton
import org.json.JSONArray
import org.json.JSONObject

/** 本机书签；按学习语言分开保存，最近添加的排在最前。 */
@Singleton
class BookmarkStore @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val prefs = context.getSharedPreferences("inputa_next_bookmarks", Context.MODE_PRIVATE)

    private val changes = MutableStateFlow(0)
    val revision = changes.asStateFlow()

    fun list(language: String): List<LessonSummary> {
        val raw = prefs.getString(language, null) ?: return emptyList()
        return runCatching { JSONArray(raw).toLessons() }.getOrDefault(emptyList())
    }

    /** 单课书签：按 lesson id 匹配，忽略课程（合集）条目。 */
    fun isBookmarked(language: String, lessonId: Int): Boolean =
        list(language).any { !it.isCourse && it.id == lessonId }

    /** 单课或课程书签；课程按 libraryId（合集 id）匹配，避免与首课 id 冲突。 */
    fun isBookmarked(language: String, lesson: LessonSummary): Boolean =
        list(language).any { it.sameBookmarkAs(lesson) }

    /** 返回操作后的书签状态。 */
    fun set(language: String, lesson: LessonSummary, bookmarked: Boolean): Boolean {
        val current = list(language).filterNot { it.sameBookmarkAs(lesson) }
        val next = if (bookmarked) listOf(lesson) + current else current
        write(language, next)
        return bookmarked
    }

    /** 按单课 id 移除；不会误删 isCourse 合集书签。 */
    fun remove(language: String, lessonId: Int) {
        write(language, list(language).filterNot { !it.isCourse && it.id == lessonId })
    }

    fun remove(language: String, lesson: LessonSummary) {
        write(language, list(language).filterNot { it.sameBookmarkAs(lesson) })
    }

    private fun write(language: String, lessons: List<LessonSummary>) {
        val array = JSONArray()
        lessons.forEach { lesson ->
            runCatching { JSONObject(lesson.toJsonString()) }.getOrNull()?.let { json -> array.put(json) }
        }
        prefs.edit().putString(language, array.toString()).apply()
        changes.update { it + 1 }
    }
}

/**
 * 课程书签用 libraryId（合集）对齐；单课只用 id，且互不吞掉对方。
 * 这样合集首课 id 与合集书签可以并存。
 */
private fun LessonSummary.sameBookmarkAs(other: LessonSummary): Boolean =
    if (isCourse || other.isCourse) {
        isCourse && other.isCourse && (libraryId ?: id) == (other.libraryId ?: other.id)
    } else {
        id == other.id
    }
