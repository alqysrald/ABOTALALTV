package com.example.server

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.app.Activity
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.example.AbotalalApplication
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collectLatest

class StreamingForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var statusCollectorJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as AbotalalApplication
        when (intent?.action) {
            ACTION_STOP -> {
                serviceScope.launch {
                    app.screenBroadcastManager.stopCapture()
                    app.streamingServer.stop()
                    releaseLocks()
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
                return START_NOT_STICKY
            }
            ACTION_START_PROJECTION -> {
                promoteForeground("جاري بث شاشة الاستوديو المباشر...", includeMediaProjection = true)
                val resultCode = intent.getIntExtra(EXTRA_PROJECTION_RESULT_CODE, Activity.RESULT_CANCELED)
                val data = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_PROJECTION_DATA, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(EXTRA_PROJECTION_DATA)
                }
                val fps = intent.getIntExtra(EXTRA_PROJECTION_FPS, 10)
                val quality = intent.getIntExtra(EXTRA_PROJECTION_QUALITY, 72)
                val maxWidth = intent.getIntExtra(EXTRA_PROJECTION_MAX_WIDTH, 960)
                if (data != null) {
                    serviceScope.launch {
                        acquireLocksIfEnabled(app)
                        if (!app.streamingServer.status.value.isRunning) {
                            app.streamingServer.start()
                        }
                        app.screenBroadcastManager.startCapture(
                            resultCode = resultCode,
                            resultData = data,
                            fps = fps,
                            quality = quality,
                            maxWidth = maxWidth
                        )
                    }
                }
            }
            ACTION_STOP_PROJECTION -> {
                app.screenBroadcastManager.stopCapture()
                promoteForeground(
                    if (app.streamingServer.status.value.isRunning) "الخادم نشط: ${app.streamingServer.status.value.loungeUrl}"
                    else "تم إيقاف بث الشاشة",
                    includeMediaProjection = false
                )
            }
            ACTION_RESTART -> {
                promoteForeground("جاري إعادة تشغيل خادم البث...")
                serviceScope.launch {
                    acquireLocksIfEnabled(app)
                    app.streamingServer.restart()
                }
            }
            else -> {
                promoteForeground("جاري تشغيل خادم استراحة ABOTALAL TV...")
                serviceScope.launch {
                    acquireLocksIfEnabled(app)
                    val port = intent?.getIntExtra(EXTRA_PORT, -1)?.takeIf { it > 0 }
                    app.streamingServer.start(port)
                }
            }
        }

        if (statusCollectorJob == null) {
            statusCollectorJob = serviceScope.launch {
                app.streamingServer.status.collectLatest { st ->
                    val summary = if (st.isRunning) {
                        "الخادم نشط: ${st.loungeUrl}"
                    } else if (st.lastError != null) {
                        "تعذر التشغيل: ${st.lastError}"
                    } else {
                        "خادم الاستراحة متوقف"
                    }
                    val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    nm.notify(NOTIFICATION_ID, buildNotification(summary, st.isRunning))
                }
            }
        }

        return START_STICKY
    }

    private fun promoteForeground(initialText: String, includeMediaProjection: Boolean = false) {
        val notif = buildNotification(initialText, true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val type = if (includeMediaProjection) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC or ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            }
            startForeground(NOTIFICATION_ID, notif, type)
        } else {
            startForeground(NOTIFICATION_ID, notif)
        }
    }

    private fun buildNotification(contentText: String, isRunning: Boolean): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, StreamingForegroundService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val restartIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, StreamingForegroundService::class.java).apply { action = ACTION_RESTART },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(if (isRunning) "ABOTALAL TV — البث المحلي نشط" else "ABOTALAL TV — خادم الاستراحة")
            .setContentText(contentText)
            .setOngoing(isRunning)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent)
            .addAction(0, "إعادة تشغيل", restartIntent)
            .addAction(0, "إيقاف", stopIntent)

        return builder.build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.server_notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "إشعار دائم لمتابعة حالة خادم البث المحلي"
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private suspend fun acquireLocksIfEnabled(app: AbotalalApplication) {
        val settings = app.repository.getServerSettingsSnapshot()
        if (!settings.wakeLockEnabled) return
        if (wakeLock?.isHeld != true) {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "AbotalalTV::StreamingWakeLock").apply {
                setReferenceCounted(false)
                acquire(12 * 60 * 60 * 1000L)
            }
        }
        if (wifiLock?.isHeld != true) {
            val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            @Suppress("DEPRECATION")
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                WifiManager.WIFI_MODE_FULL_LOW_LATENCY
            } else {
                WifiManager.WIFI_MODE_FULL_HIGH_PERF
            }
            wifiLock = wm.createWifiLock(mode, "AbotalalTV::StreamingWifiLock").apply {
                setReferenceCounted(false)
                acquire()
            }
        }
    }

    private fun releaseLocks() {
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }
        runCatching { if (wifiLock?.isHeld == true) wifiLock?.release() }
        wakeLock = null
        wifiLock = null
    }

    override fun onDestroy() {
        statusCollectorJob?.cancel()
        releaseLocks()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "abotalal_streaming_server_channel"
        const val NOTIFICATION_ID = 7001
        const val ACTION_START = "com.abotalaltv.ACTION_START_SERVER"
        const val ACTION_STOP = "com.abotalaltv.ACTION_STOP_SERVER"
        const val ACTION_RESTART = "com.abotalaltv.ACTION_RESTART_SERVER"
        const val ACTION_START_PROJECTION = "com.abotalaltv.ACTION_START_PROJECTION"
        const val ACTION_STOP_PROJECTION = "com.abotalaltv.ACTION_STOP_PROJECTION"
        const val EXTRA_PORT = "extra_port"
        const val EXTRA_PROJECTION_RESULT_CODE = "extra_projection_result_code"
        const val EXTRA_PROJECTION_DATA = "extra_projection_data"
        const val EXTRA_PROJECTION_FPS = "extra_projection_fps"
        const val EXTRA_PROJECTION_QUALITY = "extra_projection_quality"
        const val EXTRA_PROJECTION_MAX_WIDTH = "extra_projection_max_width"

        fun startServer(context: Context, port: Int? = null) {
            val intent = Intent(context, StreamingForegroundService::class.java).apply {
                action = ACTION_START
                if (port != null) putExtra(EXTRA_PORT, port)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun startScreenProjection(
            context: Context,
            resultCode: Int,
            data: Intent,
            fps: Int = 10,
            quality: Int = 72,
            maxWidth: Int = 960
        ) {
            val intent = Intent(context, StreamingForegroundService::class.java).apply {
                action = ACTION_START_PROJECTION
                putExtra(EXTRA_PROJECTION_RESULT_CODE, resultCode)
                putExtra(EXTRA_PROJECTION_DATA, data)
                putExtra(EXTRA_PROJECTION_FPS, fps)
                putExtra(EXTRA_PROJECTION_QUALITY, quality)
                putExtra(EXTRA_PROJECTION_MAX_WIDTH, maxWidth)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stopScreenProjection(context: Context) {
            val intent = Intent(context, StreamingForegroundService::class.java).apply {
                action = ACTION_STOP_PROJECTION
            }
            context.startService(intent)
        }

        fun stopServer(context: Context) {
            val intent = Intent(context, StreamingForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }

        fun restartServer(context: Context) {
            val intent = Intent(context, StreamingForegroundService::class.java).apply {
                action = ACTION_RESTART
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }
}
