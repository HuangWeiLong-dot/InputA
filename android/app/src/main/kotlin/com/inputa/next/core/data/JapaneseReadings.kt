package com.inputa.next.core.data

import com.atilika.kuromoji.ipadic.Tokenizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class JapaneseReading(val start: Int, val end: Int, val kana: String)

private val tokenizer by lazy { Tokenizer() }
private val kanji = Regex("[\\p{IsHan}々]+")
private val katakana = Regex("[ァ-ヶ]")

private fun hiragana(text: String) = katakana.replace(text) { (it.value.first() - 0x60).toString() }

// 词典读音包含送假名。按原文中的假名切开，只把读音放在对应的汉字上方。
private fun readingsFor(text: String, reading: String, offset: Int): List<JapaneseReading> {
    val runs = kanji.findAll(text).toList()
    if (runs.isEmpty() || reading.isBlank() || reading == "*") return emptyList()
    val kana = hiragana(reading)
    var cursor = 0
    val result = mutableListOf<JapaneseReading>()
    for ((index, run) in runs.withIndex()) {
        val prefix = hiragana(text.substring(runs.getOrNull(index - 1)?.range?.last?.plus(1) ?: 0, run.range.first))
        if (!kana.startsWith(prefix, cursor)) return emptyList()
        cursor += prefix.length
        val next = runs.getOrNull(index + 1)
        val suffix = hiragana(text.substring(run.range.last + 1, next?.range?.first ?: text.length))
        val end = when {
            next == null && kana.endsWith(suffix) -> kana.length - suffix.length
            next != null -> kana.indexOf(suffix, cursor + 1)
            else -> -1
        }
        if (end <= cursor) return emptyList()
        result += JapaneseReading(offset + run.range.first, offset + run.range.last + 1, kana.substring(cursor, end))
        cursor = end
    }
    return result
}

suspend fun List<ReaderSentence>.withJapaneseReadings(language: String): List<ReaderSentence> {
    if (normalizeLanguage(language) != "ja") return this
    return withContext(Dispatchers.Default) {
        map { sentence ->
            val readings = tokenizer.tokenize(sentence.text).flatMap { token ->
                readingsFor(token.surface, token.reading, token.position)
            }
            sentence.copy(readings = readings)
        }
    }
}
