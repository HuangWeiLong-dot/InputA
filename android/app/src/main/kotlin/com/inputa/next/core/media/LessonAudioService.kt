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
import androidx.core.app.NotificationCompat
import androidx.media.app.NotificationCompat.MediaStyle
import com.inputa.next.MainActivity
import com.inputa.next.R
import com.inputa.next.core.design.AppLanguage
import com.inputa.next.core.design.translate
import com.inputa.next.core.data.local.SettingsStore
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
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

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observeJob: Job? = null
    private lateinit var mediaSession: LessonMediaSession

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
        mediaSession = LessonMediaSession(this, player).apply {
            setSessionActivity(openAppIntent())
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE -> player.toggle()
            ACTION_REPEAT -> player.cycleRepeatMode()
            ACTION_STOP -> player.stop()
        }
        // 无论状态如何都先 startForeground：本服务只能经 startForegroundService 启动，
        // 不进前台就 stopSelf 也会触发 5s 超时异常。
        val state = player.state.value
        mediaSession.update(state)
        startAsForeground(buildNotification(state))
        if (state.entry == null) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        if (observeJob == null) {
            observeJob = scope.launch {
                player.state
                    .map { snapshot ->
                        // 进度按秒进入 key：通知进度条每秒刷新一次，不跟 500ms ticker 抖。
                        listOf(
                            snapshot.entry?.lessonId,
                            snapshot.playing,
                            snapshot.preparing,
                            snapshot.error != null,
                            snapshot.repeatMode,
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
                            mediaSession.update(current)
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
        val repeat = PendingIntent.getService(
            this,
            REQUEST_REPEAT,
            Intent(this, LessonAudioService::class.java).setAction(ACTION_REPEAT),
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
            .addAction(
                if (playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                language.translate(if (playing) "Pause" else "Play"),
                toggle,
            )
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                language.translate("Stop"),
                stop,
            )
            .addAction(
                when (state.repeatMode) {
                    RepeatMode.Off -> R.drawable.ic_repeat_off
                    RepeatMode.One -> R.drawable.ic_repeat_one
                    RepeatMode.All -> R.drawable.ic_repeat
                },
                language.translate(
                    when (state.repeatMode) {
                        RepeatMode.Off -> "Loop off"
                        RepeatMode.One -> "Repeat one"
                        RepeatMode.All -> "Repeat all"
                    },
                ),
                repeat,
            )
            // MediaStyle：进入系统媒体播放器卡片，锁屏与快速设置直接展示前两个动作。
            .setStyle(
                MediaStyle()
                    .setShowActionsInCompactView(0, 1)
                    .setMediaSession(mediaSession.token),
            )
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        if (state.durationMs > 0) {
            builder.setProgress(state.durationMs, state.positionMs, false)
        }
        return builder.build()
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
        const val ACTION_STOP = "com.inputa.next.action.STOP_PLAYBACK"
        const val ACTION_REPEAT = "com.inputa.next.action.CYCLE_REPEAT"
        private const val CHANNEL_ID = "lesson_audio_playback"
        private const val NOTIFICATION_ID = 2001
        private const val REQUEST_OPEN = 3001
        private const val REQUEST_TOGGLE = 3002
        private const val REQUEST_STOP = 3003
        private const val REQUEST_REPEAT = 3004
    }
}
