package com.inputa.next.core.data.local

import android.content.Context
import com.inputa.next.core.data.LessonSummary
import com.inputa.next.core.data.normalizeLanguage
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray

@Singleton
class LessonCompletionStore @Inject constructor(@ApplicationContext context: Context) {
    private val prefs = context.getSharedPreferences("inputa_next_completion", Context.MODE_PRIVATE)
    private val changes = MutableStateFlow(0)
    val revision = changes.asStateFlow()

    fun completed(language: String, lesson: LessonSummary): Boolean =
        prefs.getBoolean("$language:${lesson.id}", lesson.isCompleted)

    fun remove(language: String, lessonId: Int) {
        prefs.edit().remove("$language:$lessonId").apply()
        changes.update { it + 1 }
    }

    fun toggle(language: String, lesson: LessonSummary) {
        prefs.edit().putBoolean("$language:${lesson.id}", !completed(language, lesson)).apply()
        changes.update { it + 1 }
    }
}

data class LinkedWord(val language: String, val term: String)

@Singleton
class WordNotes @Inject constructor(
    @ApplicationContext private val context: Context,
    private val session: com.inputa.next.core.data.SessionStore,
) {
    private val prefs get() = context.getSharedPreferences(
        if (session.isGuest) "inputa_next_guest_word_notes" else "inputa_next_word_notes", Context.MODE_PRIVATE,
    )

    private fun key(word: LinkedWord) =
        "${normalizeLanguage(word.language)}:${word.term.trim().lowercase()}"

    fun note(word: LinkedWord): String = prefs.getString("note:${key(word)}", "").orEmpty()

    fun saveNote(word: LinkedWord, text: String) {
        val editor = prefs.edit()
        val name = "note:${key(word)}"
        if (text.isBlank()) editor.remove(name) else editor.putString(name, text.trim())
        editor.apply()
    }

    private fun groupId(word: LinkedWord) = prefs.getString("member:${key(word)}", null)

    private fun group(id: String): List<LinkedWord> {
        val raw = prefs.getString("group:$id", null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            List(array.length()) { index ->
                val pair = array.getJSONArray(index)
                LinkedWord(pair.getString(0), pair.getString(1))
            }
        }.getOrDefault(emptyList())
    }

    fun links(word: LinkedWord): List<LinkedWord> =
        groupId(word)?.let(::group).orEmpty().filterNot { key(it) == key(word) }

    // 两个已有词组相连时合并整组，所有语言都能反向找到同一组词。
    @Synchronized
    fun link(source: LinkedWord, target: LinkedWord) {
        if (source.language == target.language || target.term.isBlank()) return
        val ids = listOfNotNull(groupId(source), groupId(target)).distinct()
        val id = ids.firstOrNull() ?: UUID.randomUUID().toString()
        val members = (ids.flatMap(::group) + source + target).distinctBy(::key)
        val editor = prefs.edit()
        ids.drop(1).forEach { editor.remove("group:$it") }
        val array = JSONArray()
        members.forEach { word ->
            editor.putString("member:${key(word)}", id)
            array.put(JSONArray().put(word.language).put(word.term))
        }
        editor.putString("group:$id", array.toString()).apply()
    }
}
