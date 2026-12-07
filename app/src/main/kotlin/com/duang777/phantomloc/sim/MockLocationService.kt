package com.duang777.phantomloc.sim

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.duang777.phantomloc.MainActivity
import com.duang777.phantomloc.PhantomApp
import com.duang777.phantomloc.R
import com.duang777.phantomloc.overlay.JoystickOverlay
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * 前台服务：持有 tick 循环，把 [SimController] 的状态按设定间隔推给系统测试定位源。
 * 状态回到 Idle 时自己收尾。
 */
class MockLocationService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var loop: Job? = null
    private var foregrounded = false
    private lateinit var providers: MockProviders

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        providers = MockProviders(this)
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!ensureForeground()) return START_NOT_STICKY
        when (intent?.action) {
            ACTION_STOP -> SimController.stop()
            ACTION_TOGGLE_PAUSE -> SimController.toggleRoutePause()
        }
        if (SimController.state.value is SimState.Idle) {
            shutdown()
        } else if (loop?.isActive != true) {
            beginLoop()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        providers.stop()
        JoystickOverlay.hide()
        scope.cancel()
        super.onDestroy()
    }

    private fun beginLoop() {
        when (val started = providers.start()) {
            is ProviderStart.Failed -> {
                SimController.reportFailure(started.reason)
                shutdown()
                return
            }
            is ProviderStart.Ok -> Unit
        }
        if (PhantomApp.graph.settings.value.autoStartJoystick) JoystickOverlay.show(applicationContext)
        loop = scope.launch {
            var last = SystemClock.elapsedRealtimeNanos()
            var lastNotice = 0L
            while (isActive) {
                val now = SystemClock.elapsedRealtimeNanos()
                val dt = ((now - last) / 1e9).coerceIn(0.0, MAX_DT_SEC)
                last = now
                SimController.tick(dt)
                val state = SimController.state.value as? SimState.Running ?: break
                val settings = PhantomApp.graph.settings.value
                providers.push(
                    MockFrame(
                        position = state.position,
                        bearing = state.bearing,
                        speedMps = state.speedMps,
                        accuracyMeters = settings.accuracyMeters,
                        altitudeMeters = settings.altitudeMeters,
                        jitter = state.mode is SimMode.Hold,
                    ),
                )
                if (now - lastNotice >= NOTICE_EVERY_NANOS) {
                    lastNotice = now
                    notify(state)
                }
                delay(settings.updateIntervalMs.toLong().coerceIn(MIN_INTERVAL_MS, MAX_INTERVAL_MS))
            }
            shutdown()
        }
    }

    private fun shutdown() {
        providers.stop()
        JoystickOverlay.hide()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        foregrounded = false
        stopSelf()
    }

    /** 失败（例如缺定位权限）时返回 false，已经通知 [SimController] 并结束服务。 */
    private fun ensureForeground(): Boolean {
        if (foregrounded) return true
        return try {
            val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
            ServiceCompat.startForeground(this, NOTICE_ID, buildNotification(SimController.state.value), type)
            foregrounded = true
            true
        } catch (_: SecurityException) {
            SimController.reportFailure(SimFailure.NO_LOCATION_PERMISSION)
            stopSelf()
            false
        } catch (_: RuntimeException) {
            SimController.reportFailure(SimFailure.CANNOT_START_SERVICE)
            stopSelf()
            false
        }
    }

    private fun notify(state: SimState) {
        getSystemService(NotificationManager::class.java).notify(NOTICE_ID, buildNotification(state))
    }

    private fun buildNotification(state: SimState): Notification {
        val running = state as? SimState.Running
        val route = running?.mode as? SimMode.Route
        val title = when {
            route == null -> "正在模拟定位"
            route.finished -> "路线模拟已到达终点"
            route.paused -> "路线模拟已暂停 ${percent(route)}%"
            else -> "路线模拟中 ${percent(route)}%"
        }
        val text = running?.let { String.format(Locale.US, "%.6f, %.6f (WGS-84)", it.position.lat, it.position.lng) } ?: "正在启动"
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_pin)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setColor(BRAND_COLOR)
            .setColorized(false)
        if (route != null && !route.finished) {
            builder.addAction(0, if (route.paused) "继续" else "暂停", actionIntent(ACTION_TOGGLE_PAUSE, 1))
        }
        builder.addAction(0, "停止", actionIntent(ACTION_STOP, 2))
        return builder.build()
    }

    private fun percent(route: SimMode.Route): Int = (route.progress * 100).toInt()

    private fun actionIntent(action: String, code: Int): PendingIntent = PendingIntent.getService(
        this, code, Intent(this, MockLocationService::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun createChannel() {
        val channel = NotificationChannel(CHANNEL_ID, "模拟定位", NotificationManager.IMPORTANCE_LOW).apply {
            description = "显示正在模拟的坐标，并提供停止 / 暂停操作"
            setShowBadge(false)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    companion object {
        const val ACTION_STOP = "com.duang777.phantomloc.STOP"
        const val ACTION_TOGGLE_PAUSE = "com.duang777.phantomloc.TOGGLE_PAUSE"
        private const val CHANNEL_ID = "sim_running"
        private const val NOTICE_ID = 7001
        private const val NOTICE_EVERY_NANOS = 1_000_000_000L
        private const val MAX_DT_SEC = 1.0
        private const val MIN_INTERVAL_MS = 50L
        private const val MAX_INTERVAL_MS = 2_000L
        private const val BRAND_COLOR = 0xFF5B5BF7.toInt()

        fun start(context: Context) {
            androidx.core.content.ContextCompat.startForegroundService(context, Intent(context, MockLocationService::class.java))
        }
    }
}
