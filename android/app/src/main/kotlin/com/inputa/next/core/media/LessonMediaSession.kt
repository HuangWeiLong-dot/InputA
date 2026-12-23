package com.inputa.next.core.media

import android.app.PendingIntent
import android.content.Context
import android.os.Bundle
// androidx.media 的兼容类沿用 support 包名，没有迁到 androidx.*（该库的已知例外）。
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat

/**
 * 把 [LessonPlayer] 接到系统 MediaSession：通知栏（MediaStyle）、锁屏、
 * 快速设置与蓝牙耳机的媒体控件统一回调到播放器；系统进度条依赖这里
 * 上报的播放状态（位置/速度）与元数据（标题/时长）。
 *
 * 生命周期由 [LessonAudioService] 托管：随服务创建，随服务销毁释放。
 * 服务本身不持有播放器，循环模式仍经通知的自定义动作直接回调 [LessonPlayer]。
 */
class LessonMediaSession(
    context: Context,
    private val player: LessonPlayer,
    onAction: (String) -> Unit,
) {
    private val session = MediaSessionCompat(context, "lesson_audio").apply {
        setCallback(object : MediaSessionCompat.Callback() {
            override fun onPlay() {
                val state = player.state.value
                if (state.entry != null && !state.playing && !state.preparing) player.toggle()
            }

            override fun onPause() {
                if (player.state.value.playing) player.toggle()
            }

            override fun onCustomAction(action: String, extras: Bundle?) = onAction(action)

            override fun onSkipToPrevious() = player.skip(-1)

            override fun onSkipToNext() = player.skip(1)

            override fun onStop() = player.stop()

            override fun onSeekTo(positionMs: Long) = player.seekTo(positionMs.toInt())
        })
        setExtras(Bundle().apply {
            putBoolean("android.media.playback.ALWAYS_RESERVE_SPACE_FOR.ACTION_SKIP_TO_PREVIOUS", true)
            putBoolean("android.media.playback.ALWAYS_RESERVE_SPACE_FOR.ACTION_SKIP_TO_NEXT", true)
        })
        isActive = true
    }

    val token: MediaSessionCompat.Token
        get() = session.sessionToken

    /** 通知点击与锁屏点击的目标：回到应用。 */
    fun setSessionActivity(pendingIntent: PendingIntent) {
        session.setSessionActivity(pendingIntent)
    }

    /** 服务观察到播放器状态变化时同步给系统媒体控件。 */
    fun update(state: LessonPlayer.State, actions: List<PlaybackStateCompat.CustomAction>, canSkip: Boolean) {
        if (state.entry == null) return
        session.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(
                    PlaybackStateCompat.ACTION_PLAY or
                        PlaybackStateCompat.ACTION_PAUSE or
                        PlaybackStateCompat.ACTION_PLAY_PAUSE or
                        PlaybackStateCompat.ACTION_STOP or
                        PlaybackStateCompat.ACTION_SEEK_TO or
                        (if (canSkip) {
                            PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or PlaybackStateCompat.ACTION_SKIP_TO_NEXT
                        } else 0L),
                )
                .setState(
                    when {
                        state.preparing -> PlaybackStateCompat.STATE_BUFFERING
                        state.playing -> PlaybackStateCompat.STATE_PLAYING
                        else -> PlaybackStateCompat.STATE_PAUSED
                    },
                    state.positionMs.toLong(),
                    if (state.playing) 1f else 0f,
                )
                .apply { actions.forEach { addCustomAction(it) } }
                .build(),
        )
        session.setMetadata(
            MediaMetadataCompat.Builder()
                .putString(MediaMetadataCompat.METADATA_KEY_TITLE, state.entry.title)
                .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, state.durationMs.toLong())
                .build(),
        )
    }

    fun release() {
        session.isActive = false
        session.release()
    }
}
