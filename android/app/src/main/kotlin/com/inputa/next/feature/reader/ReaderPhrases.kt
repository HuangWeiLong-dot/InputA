package com.inputa.next.feature.reader

import com.inputa.next.core.data.ReaderSentence

/** 一律从原文截取，保留原有空格，不把显示用的词距带进翻译请求。 */
internal fun ReaderSentence.phraseText(range: IntRange): String? {
    val start = tokens.getOrNull(range.first)?.start ?: return null
    val end = tokens.getOrNull(range.last)?.end ?: return null
    if (range.isEmpty() || start < 0 || end <= start || end > text.length) return null
    return text.substring(start, end)
}

private val connectors = setOf(
    "の", "を", "に", "で", "と", "へ", "が", "から", "まで", "は", "な",
    "of", "to", "in", "on", "at", "for", "with", "up", "out", "off", "the", "a", "的", "地", "得",
)

/** 仅建议包含这次点击位置的连续搭配。优先助词连接结构，再给相邻短语，不跨标点。 */
internal fun ReaderSentence.phrasesAt(index: Int): List<IntRange> {
    if (index !in tokens.indices) return emptyList()
    fun joined(left: Int): Boolean {
        val end = tokens.getOrNull(left)?.end ?: return false
        val start = tokens.getOrNull(left + 1)?.start ?: return false
        return end in 0..start && start <= text.length && text.substring(end, start).isBlank()
    }
    val candidates = buildList {
        for (middle in index - 1..index + 1) {
            if (joined(middle - 1) && joined(middle) && tokens[middle].text.lowercase() in connectors) {
                add(middle - 1..middle + 1)
            }
        }
        if (joined(index)) add(index..index + 1)
        if (joined(index - 1)) add(index - 1..index)
        if (joined(index - 1) && joined(index)) add(index - 1..index + 1)
    }
    return candidates.distinctBy { phraseText(it) }.take(3)
}
