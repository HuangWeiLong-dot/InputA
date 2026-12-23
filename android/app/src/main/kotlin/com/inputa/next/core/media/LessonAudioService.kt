package com.inputa.next.core.media

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.support.v4.media.session.PlaybackStateCompat
import com.inputa.next.core.data.LessonSummary
import com.inputa.next.core.data.local.BookmarkStore
import androidx.core.app.NotificationCompat
import androidx.media.app.NotificationCompat.MediaStyle
import com.inputa.next.MainActivity
import com.inputa.next.R
import com.inputa.next.core.design.AppLanguage
import com.inputa.next.core.design.translate
import com.inputa.next.core.data.SessionStore
import com.inputa.next.core.data.local.PlaylistStore
import com.inputa.next.core.data.local.SettingsStore
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * 课程音频前台服务：播放期间常驻，保证应用切后台后进程不被回收，
 * 并经 MediaStyle 通知 + [LessonMediaSession] 在通知栏、锁屏、快速设置与
 * 蓝牙媒体控件上展示标题/状态，提供播放-暂停、停止与循环控制。
 *
 * 服务本身不持有 MediaPlayer，只观察 [LessonPlayer] 的状态流；
 * 播放、循环与音量逻辑仍在 LessonPlayer 内，通知按钮直接回调它。
 */
@AndroidEntryPoint
class LessonAudioService : Service() {

    @Inject
    lateinit var player: LessonPlayer

    @Inject
    lateinit var settings: SettingsStore

    @Inject
    lateinit var playlistStore: PlaylistStore

    @Inject
    lateinit var bookmarks: BookmarkStore

    @Inject
    lateinit var session: SessionStore

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observeJob: Job? = null
    private lateinit var mediaSession: LessonMediaSession

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
        mediaSession = LessonMediaSession(this, player, ::handleAction).apply {
            setSessionActivity(openAppIntent())
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        intent?.action?.let(::handleAction)
        // 无论状态如何都先 startForeground：本服务只能经 startForegroundService 启动，
        // 不进前台就 stopSelf 也会触发 5s 超时异常。
        val state = player.state.value
        updateSession(state)
        startAsForeground(buildNotification(state))
        if (state.entry == null) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        if (observeJob == null) {
            observeJob = scope.launch {
                player.state
                    .combine(bookmarks.revision) { snapshot, revision -> snapshot to revision }
                    .combine(playlistStore.revision) { (snapshot, bookmarkRevision), playlistRevision ->
                        // 进度按秒进入 key：通知进度条每秒刷新一次，不跟 500ms ticker 抖。
                        listOf(
                            snapshot.entry?.lessonId,
                            snapshot.playing,
                            snapshot.preparing,
                            snapshot.error != null,
                            snapshot.repeatMode,
                            bookmarkRevision,
                            playlistRevision,
                            snapshot.durationMs,
                            snapshot.positionMs / 1000,
                        )
                    }
                    .distinctUntilChanged()
                    .collect {
                        val current = player.state.value
                        if (current.entry == null ||
                            (current.error != null && !current.playing && !current.preparing)
                        ) {
                            stopForeground(STOP_FOREGROUND_REMOVE)
                            stopSelf()
                        } else {
                            updateSession(current)
                            notifyManager().notify(NOTIFICATION_ID, buildNotification(current))
                        }
                    }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        observeJob?.cancel()
        // 服务在播放器之外结束（系统回收、外部 stopService）时收敛播放器状态，
        // 避免回到应用后 UI 残留“播放中”。正常停止路径下播放器已 stop，此处幂等跳过。
        if (player.state.value.entry != null) player.stop()
        mediaSession.release()
        super.onDestroy()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // 划掉任务卡片不中断播放：后台连续收听正是本前台服务的用途，
        // 通知继续承载播放控制；停止仍走通知 Stop、滑除通知或 onDestroy 兜底。
        super.onTaskRemoved(rootIntent)
    }

    private fun startAsForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun openAppIntent(): PendingIntent =
        PendingIntent.getActivity(
            this,
            REQUEST_OPEN,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun buildNotification(state: LessonPlayer.State): Notification {
        val language = AppLanguage.fromCode(settings.appLanguage.value)
        val openApp = openAppIntent()
        val toggle = PendingIntent.getService(
            this,
            REQUEST_TOGGLE,
            Intent(this, LessonAudioService::class.java).setAction(ACTION_TOGGLE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = PendingIntent.getService(
            this,
            REQUEST_STOP,
            Intent(this, LessonAudioService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val playing = state.playing || state.preparing
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(state.entry?.title ?: language.translate("Lesson audio"))
            .setContentText(language.translate(if (state.preparing) "Loading audio…" else if (playing) "Playing" else "Paused"))
            .setOngoing(playing)
            .setOnlyAlertOnce(true)
            .setContentIntent(openApp)
            // 暂停态通知可被滑除：经 ACTION_STOP 收敛播放器与服务，不留假状态。
            .setDeleteIntent(stop)
            .apply {
                val actions = customActions(state)
                if (actions.isNotEmpty()) addAction(actions.first().icon, actions.first().name, actionIntent(ACTION_BOOKMARK))
                val canSkip = player.adjacent(state, 1) != null
                if (actions.isNotEmpty()) {
                    addAction(
                        if (canSkip) android.R.drawable.ic_media_previous else R.drawable.ic_previous_disabled,
                        language.translate("Previous"),
                        if (canSkip) actionIntent(ACTION_PREVIOUS) else null,
                    )
                }
                addAction(
                    if (playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                    language.translate(if (playing) "Pause" else "Play"),
                    toggle,
                )
                if (actions.isNotEmpty()) {
                    addAction(
                        if (canSkip) android.R.drawable.ic_media_next else R.drawable.ic_next_disabled,
                        language.translate("Next"),
                        if (canSkip) actionIntent(ACTION_NEXT) else null,
                    )
                    addAction(actions.last().icon, actions.last().name, actionIntent(ACTION_REPEAT))
                }
            }
            .setStyle(
                MediaStyle()
                    .setShowActionsInCompactView(*if (state.entry == null) intArrayOf(0) else intArrayOf(1, 2, 3))
                    .setMediaSession(mediaSession.token),
            )
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        if (state.durationMs > 0) {
            builder.setProgress(state.durationMs, state.positionMs, false)
        }
        return builder.build()
    }

    private fun actionIntent(action: String): PendingIntent =
        PendingIntent.getService(
            this, 0, Intent(this, LessonAudioService::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun updateSession(state: LessonPlayer.State) {
        val canSkip = player.adjacent(state, 1) != null
        val actions = customActions(state).toMutableList()
        if (state.entry != null && !canSkip) {
            val locale = AppLanguage.fromCode(settings.appLanguage.value)
            // 系统会用自定义动作填充不可用的上一首、下一首位置。
            actions.addAll(0, listOf(
                PlaybackStateCompat.CustomAction.Builder(
                    ACTION_PREVIOUS_UNAVAILABLE, locale.translate("Previous unavailable"), R.drawable.ic_previous_disabled,
                ).build(),
                PlaybackStateCompat.CustomAction.Builder(
                    ACTION_NEXT_UNAVAILABLE, locale.translate("Next unavailable"), R.drawable.ic_next_disabled,
                ).build(),
            ))
        }
        mediaSession.update(state, actions, canSkip)
    }

    private fun handleAction(action: String) {
        val entry = player.state.value.entry ?: return
        val language = session.language()
        when (action) {
            ACTION_TOGGLE -> player.toggle()
            ACTION_PREVIOUS -> player.skip(-1)
            ACTION_NEXT -> player.skip(1)
            ACTION_STOP -> player.stop()
            ACTION_REPEAT -> player.setRepeatMode(when (player.state.value.repeatMode) {
                RepeatMode.Off -> RepeatMode.One
                RepeatMode.One -> RepeatMode.All
                RepeatMode.All -> RepeatMode.Off
            })
            ACTION_BOOKMARK -> {
                if (bookmarks.isBookmarked(language, entry.lessonId)) bookmarks.remove(language, entry.lessonId)
                else bookmarks.set(language, LessonSummary(
                    id = entry.lessonId, title = entry.title, imageUrl = entry.imageUrl,
                    audioUrl = entry.audioUrl, durationSec = entry.durationSec, level = entry.level,
                    newWordsCount = null, collectionTitle = entry.collectionTitle, collectionId = null,
                    isCompleted = false, isTaken = true,
                ), true)
            }
            else -> return
        }
        val state = player.state.value
        if (state.entry != null) {
            updateSession(state)
            notifyManager().notify(NOTIFICATION_ID, buildNotification(state))
        }
    }

    private fun customActions(state: LessonPlayer.State): List<PlaybackStateCompat.CustomAction> {
        val entry = state.entry ?: return emptyList()
        val language = session.language()
        val locale = AppLanguage.fromCode(settings.appLanguage.value)
        val saved = bookmarks.isBookmarked(language, entry.lessonId)
        fun action(id: String, label: String, icon: Int) =
            PlaybackStateCompat.CustomAction.Builder(id, locale.translate(label), icon).build()
        return listOf(
            action(ACTION_BOOKMARK, if (saved) "Remove bookmark" else "Bookmark",
                if (saved) R.drawable.ic_bookmarked else R.drawable.ic_bookmark),
            action(ACTION_REPEAT, when (state.repeatMode) {
                RepeatMode.Off -> "Loop off"
                RepeatMode.One -> "Repeat one"
                RepeatMode.All -> "Repeat all"
            }, when (state.repeatMode) {
                RepeatMode.Off -> R.drawable.ic_repeat_off
                RepeatMode.One -> R.drawable.ic_repeat_one
                RepeatMode.All -> R.drawable.ic_repeat
            }),
        )
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val language = AppLanguage.fromCode(settings.appLanguage.value)
        // 对已存在的渠道重复调用只会更新 name/description（importance 等用户设置不变），
        // 因此不提前返回：语言切换后设置页文案随下次服务启动刷新。
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                language.translate("Lesson audio"),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = language.translate("Playback controls for the lesson audio.")
            },
        )
    }

    private fun notifyManager(): NotificationManager =
        getSystemService(NotificationManager::class.java)

    companion object {
        const val ACTION_TOGGLE = "com.inputa.next.action.TOGGLE_PLAYBACK"
        private const val ACTION_REPEAT = "com.inputa.next.action.CYCLE_REPEAT"
        private const val ACTION_BOOKMARK = "com.inputa.next.action.TOGGLE_BOOKMARK"
        private const val ACTION_PREVIOUS_UNAVAILABLE = "com.inputa.next.action.PREVIOUS_UNAVAILABLE"
        private const val ACTION_NEXT_UNAVAILABLE = "com.inputa.next.action.NEXT_UNAVAILABLE"
        private const val ACTION_PREVIOUS = "com.inputa.next.action.PREVIOUS_AUDIO"
        private const val ACTION_NEXT = "com.inputa.next.action.NEXT_AUDIO"
        const val ACTION_STOP = "com.inputa.next.action.STOP_PLAYBACK"
        private const val CHANNEL_ID = "lesson_audio_playback"
        private const val NOTIFICATION_ID = 2001
        private const val REQUEST_OPEN = 3001
        private const val REQUEST_TOGGLE = 3002
        private const val REQUEST_STOP = 3003
    }
}
