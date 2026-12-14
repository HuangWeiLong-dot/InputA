package com.inputa.next.core.data.local

import android.content.Context
import com.inputa.next.core.data.LessonWordStats
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 课程词量统计的本地缓存。
 *
 * 计算一课 Total / Unique / New 要对整篇正文分词，每次进入课程详情都重算没有必要。
 * 缓存键是「语言 + 课程 id」，值里带上 [signature]：正文长度与哈希、本机词库的规模与
 * 状态总和。只要正文或词状态变了，签名就对不上，缓存自动失效并重新计算。
 */
@Singleton
class LessonStatsCache @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val prefs = context.getSharedPreferences("inputa_next_lesson_stats", Context.MODE_PRIVATE)

    data class Entry(
        val total: Int,
        val unique: Int,
        val newWords: Int,
    ) {
        fun toStats(): LessonWordStats = LessonWordStats(total = total, unique = unique, newWords = newWords)
    }

    fun get(language: String, lessonId: Int, signature: String): Entry? {
        val stored = prefs.getString(key(language, lessonId), null) ?: return null
        val parts = stored.split('|')
        if (parts.size != 4 || parts[0] != signature) return null
        val total = parts[1].toIntOrNull() ?: return null
        val unique = parts[2].toIntOrNull() ?: return null
        val newWords = parts[3].toIntOrNull() ?: return null
        return Entry(total = total, unique = unique, newWords = newWords)
    }

    fun put(language: String, lessonId: Int, signature: String, stats: LessonWordStats) {
        prefs.edit()
            .putString(
                key(language, lessonId),
                "$signature|${stats.total}|${stats.unique}|${stats.newWords}",
            )
            .apply()
    }

    private fun key(language: String, lessonId: Int): String =
        "${language.trim().lowercase().substringBefore('-')}|$lessonId"
}
