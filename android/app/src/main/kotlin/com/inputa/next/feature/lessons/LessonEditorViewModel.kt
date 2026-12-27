package com.inputa.next.feature.lessons

import androidx.lifecycle.ViewModel
import com.inputa.next.core.data.SessionStore
import com.inputa.next.core.data.local.LocalLessonStore
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** 自定义课程编辑器：新建 / 改标题正文 / 删除，全部落在 [LocalLessonStore]（纯本机）。 */
@HiltViewModel
class LessonEditorViewModel @Inject constructor(
    private val store: LocalLessonStore,
    private val session: SessionStore,
) : ViewModel() {

    data class State(
        val lessonId: Int? = null,
        val title: String = "",
        val text: String = "",
        val saving: Boolean = false,
        val deleting: Boolean = false,
        val confirmDelete: Boolean = false,
        val error: String? = null,
        /** 保存或删除成功，界面据此返回课程页。 */
        val done: Boolean = false,
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    /** 每次进入页面按 lessonId 重建状态（null = 新建），避免 activity 级 VM 残留上次内容。 */
    fun open(lessonId: Int?) {
        val existing = lessonId?.let { store.get(it) }
        _state.value = State(
            lessonId = lessonId,
            title = existing?.title ?: "",
            text = existing?.text ?: "",
        )
    }

    fun setTitle(value: String) = _state.update { it.copy(title = value, error = null) }

    fun setText(value: String) = _state.update { it.copy(text = value, error = null) }

    fun askDelete() = _state.update { it.copy(confirmDelete = true) }

    fun cancelDelete() = _state.update { it.copy(confirmDelete = false) }

    fun save() {
        val current = _state.value
        if (current.saving || current.done) return
        if (current.title.isBlank()) {
            _state.update { it.copy(error = "Give the lesson a title.") }
            return
        }
        if (current.text.isBlank()) {
            _state.update { it.copy(error = "Lesson text cannot be empty.") }
            return
        }
        _state.update { it.copy(saving = true, error = null) }
        val title = current.title.trim()
        if (current.lessonId == null) {
            store.create(title = title, language = session.language(), text = current.text)
        } else {
            store.get(current.lessonId)?.let {
                store.update(it.copy(title = title, text = current.text))
            }
        }
        _state.update { it.copy(saving = false, done = true) }
    }

    fun delete() {
        val state = _state.value
        if (state.done || state.deleting || !state.confirmDelete) return
        val id = state.lessonId ?: return
        _state.update { it.copy(deleting = true, confirmDelete = false, error = null) }
        store.remove(id)
        _state.update {
            if (store.get(id) == null) State(done = true)
            else it.copy(deleting = false, error = "Could not delete this lesson.")
        }
    }
}
