package com.inputa.next.feature.player

import androidx.lifecycle.ViewModel
import com.inputa.next.core.media.LessonPlayer
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** 悬浮播放条的轻量入口：只包一层 [LessonPlayer]，播放逻辑仍在播放器里。 */
@HiltViewModel
class FloatingPlayerViewModel @Inject constructor(
    private val player: LessonPlayer,
) : ViewModel() {

    val state = player.state

    fun toggle() = player.toggle()

    fun stop() = player.stop()
}
