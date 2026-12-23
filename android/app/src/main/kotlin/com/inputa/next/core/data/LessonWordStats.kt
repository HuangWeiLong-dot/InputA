package com.inputa.next.core.data

/**
 * 一课词数的来源。词状态只写本地、不回写 LingQ，服务端数字必然与阅读器里的颜色对不上，
 * 所以只有拿不到可信正文时才回退到服务端，并在 UI 上明确标注是服务端值。
 */
enum class WordCountSource {
    /** 按本机词库 + 课程正文分词算出来的。 */
    Local,

    /** LingQ 接口直接给的数字，没有参与本地分词。 */
    Server,
}

/**
 * 真课程正文至少有两个词。
 *
 * 1/1/1 的成因：`computeLessonWordStats` 的 Total 就是 token 数，只有**一个** token 的“正文”
 * 才会算出 Total = Unique = New = 1。原来 `resolveText` 只校验“串里有没有字母”，于是刚导入的
 * 课程在 /text/ 或 /sentences/ 上返回的 `processing` 之类占位串能通过校验，被当整课正文
 * 缓存进 [LessonTextCache]，再覆盖掉服务端真实的词数 —— 首页/列表上的生词数也跟着变成 1。
 * 因此这里改用 token 数下限来判定正文是否可信。
 */
const val MIN_PLAUSIBLE_LESSON_TOKENS = 2

/**
 * 一课的词量统计。**全部由本机词库算出来**，服务端返回的 new words 只作缺省值 ——
 * 本应用的词状态只写本地、不回写 LingQ，服务端数字必然与阅读器里看到的颜色不一致。
 */
data class LessonWordStats(
    val total: Int,
    val unique: Int,
    val newWords: Int,
    val linked: Int? = null,
    val known: Int? = null,
)

/**
 * 按本机词库算一课的 Total / Unique / New。
 *
 * 词切分与阅读器同一套规则（[LingqApi.tokenizeWords]），「New」= 本机**没有任何记录**
 * 的词，也就是阅读器里显示为蓝块的那些词；已掌握、已忽略、LingQ 1-4 都不算新词。
 */
fun computeLessonWordStats(
    api: LingqApi,
    text: String,
    language: String,
    records: Map<String, Int>,
): LessonWordStats {
    val tokens = api.tokenizeWords(text, language)
    return countLessonTerms(tokens.map { it.text }, records)
}

internal fun countLessonTerms(terms: List<String>, records: Map<String, Int>): LessonWordStats {
    val keys = terms.map { it.trim().lowercase() }
    val uniqueKeys = keys.toHashSet()
    return LessonWordStats(
        total = keys.size,
        unique = uniqueKeys.size,
        newWords = uniqueKeys.count { records[it] == null },
        linked = uniqueKeys.count { records[it] in 1..4 },
        known = uniqueKeys.count { records[it] == 0 },
    )
}
