package com.inputa.next.feature.reader

import com.inputa.next.core.data.ReaderSentence

/** 一律从原文截取，保留原有空格，不把显示用的词距带进翻译请求。 */
internal fun ReaderSentence.phraseText(range: IntRange): String? {
    val start = tokens.getOrNull(range.first)?.start ?: return null
    val end = tokens.getOrNull(range.last)?.end ?: return null
    if (range.isEmpty() || start < 0 || end <= start || end > text.length) return null
    return text.substring(start, end)
}

internal data class ContextualPhrase(val tokens: IntRange, val highlights: List<IntRange>, val display: String, val dictionaryForm: String)

private data class PhrasePattern(val expression: Regex, val dictionaryForm: String? = null)

private fun pattern(expression: String, form: String? = null) =
    PhrasePattern(Regex(expression.replace(" ", """[\s\p{Zs}]+"""), RegexOption.IGNORE_CASE), form)

// 只列出明确支持的结构。命名捕获组标记可分动词的两部分。
private val phrasePatterns = mapOf(
    "en" to listOf(
        pattern("""\b(?:in front of|as well as|according to|because of|in spite of|take care of|give up|find out|get up)\b"""),
        pattern("""\b(?<head>turn(?:s|ed|ing)?) (?:down|(?:(?:the|an?|this|that) [\p{L}]+|it|them) (?<tail>down))\b""", "turn down"),
        pattern("""\b(?<head>look(?:s|ed|ing)?) (?:up|(?:(?:the|an?|this|that) [\p{L}]+|it|them) (?<tail>up))\b""", "look up"),
        pattern("""\b(?:look|looks|looked|looking) (?:after|forward to)\b"""),
    ),
    "de" to listOf(
        pattern("""\b(?<head>steh(?:e|st|t|en)|stand(?:est|et|en)?) (?:\p{L}+ ){0,4}(?<tail>auf)(?=\s*(?:[,.;!?]|$))""", "aufstehen"),
    ),
    "fr" to listOf(
        pattern("""\b(?:s['’]en est rendu compte|me suis rendu compte|se rend compte|se rendre compte)\b""", "se rendre compte"),
    ),
    "es" to listOf(
        pattern("""\bse (?:lo|la|los|las) (?:dije|dijo|dijeron|digo|dice|dicen)\b""", "decir"),
    ),
    "ja" to listOf(
        pattern("""[\p{IsHan}]+[ぁ-ゖ]{1,4}[てで](?:しまった|しまう|いません|います|いた|いる)"""),
        pattern("""わけではない|わけじゃない|ことができる|なければならない"""),
    ),
    "ko" to listOf(
        pattern("""[가-힣]+고 있(?:어요|습니다|다|었다)(?![가-힣])"""),
    ),
    "zh" to listOf(
        pattern("""关上|關上|打开|打開|写完|寫完|看懂|听懂|聽懂|走进|走進|拿出来|拿出來"""),
    ),
)

internal fun ReaderSentence.phraseAt(language: String, index: Int): ContextualPhrase? {
    val clicked = tokens[index]
    require(clicked.start >= 0 && clicked.end in (clicked.start + 1)..text.length)
    val rules = phrasePatterns[language.lowercase().substringBefore('-').substringBefore('_')] ?: return null
    fun overlaps(range: IntRange) = clicked.start <= range.last && clicked.end > range.first

    var misaligned = false
    for (rule in rules) {
        for (match in rule.expression.findAll(text)) {
            val separable = "(?<tail>" in rule.expression.pattern
            val tail = if (separable) match.groups["tail"] else null
            val head = if (tail != null) match.groups["head"] else null
            if (head != null && tail != null) {
                if (!overlaps(head.range) && !overlaps(tail.range)) continue
            } else if (!overlaps(match.range)) continue

            val first = tokens.indexOfFirst { it.end > match.range.first && it.start <= match.range.last }
            val last = tokens.indexOfLast { it.end > match.range.first && it.start <= match.range.last }
            if (first < 0 || last < first) continue
            // 保证高亮与原文边界一致，避免把服务端粗粒度 token 一起带入翻译。
            if (tokens[first].start != match.range.first || tokens[last].end != match.range.last + 1) {
                misaligned = true
                continue
            }
            val display = if (head != null && tail != null) "${head.value} … ${tail.value}" else match.value
            val parts = if (head != null && tail != null) listOf(head.range, tail.range) else listOf(match.range)
            val highlights = parts.mapNotNull { part ->
                val start = tokens.indexOfFirst { it.start == part.first }
                val end = tokens.indexOfLast { it.end == part.last + 1 }
                if (start < 0 || end < start) null else start..end
            }
            if (highlights.size != parts.size) {
                misaligned = true
                continue
            }
            return ContextualPhrase(first..last, highlights, display, rule.dictionaryForm ?: match.value)
        }
    }
    check(!misaligned)
    return null
}
