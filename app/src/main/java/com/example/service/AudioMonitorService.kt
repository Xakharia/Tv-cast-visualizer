package com.example.service

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.example.AAVisualizerApp
import com.example.MainActivity
import com.example.R
import com.example.model.AudioInputSource

class AudioMonitorService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null
    private var hasProjectionPermission = false
    private var activeCastDisplayName: String? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        activeInstance = this
        ensureChannel()
    }

    override fun onDestroy() {
        if (activeInstance === this) {
            activeInstance = null
        }
        releaseCastWakeLock()
        super.onDestroy()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                val app = applicationContext as? AAVisualizerApp
                app?.container?.tvCastManager?.stopCasting()
                app?.container?.analysisEngine?.stopExternalCapture()
                releaseCastWakeLock()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_STOP_CAST -> {
                val app = applicationContext as? AAVisualizerApp
                app?.container?.tvCastManager?.stopCasting()
                updateCastStatus(isCasting = false, displayName = null)
                return START_STICKY
            }
            ACTION_START_PROJECTION -> {
                hasProjectionPermission = true
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                val data: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_DATA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(EXTRA_DATA_INTENT)
                }
                startForegroundCompat(useProjectionType = true)
                if (resultCode == Activity.RESULT_OK && data != null) {
                    val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                    val projection = mpm.getMediaProjection(resultCode, data)
                    val app = applicationContext as? AAVisualizerApp
                    app?.container?.analysisEngine?.switchSource(
                        AudioInputSource.PLAYBACK_CAPTURE,
                        projection = projection
                    )
                }
                return START_STICKY
            }
            else -> {
                startForegroundCompat(useProjectionType = hasProjectionPermission)
                return START_STICKY
            }
        }
    }

    fun updateCastStatus(isCasting: Boolean, displayName: String?) {
        activeCastDisplayName = if (isCasting) displayName ?: "TV Display" else null
        if (isCasting) {
            acquireCastWakeLock()
        } else {
            releaseCastWakeLock()
        }
        startForegroundCompat(useProjectionType = hasProjectionPermission)
    }

    private fun acquireCastWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        runCatching {
            wakeLock = pm.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "TvVisualizerCaster:BackgroundCastWakeLock"
            ).apply {
                setReferenceCounted(false)
                acquire(4 * 60 * 60 * 1000L)
            }
        }
    }

    private fun releaseCastWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        }
        wakeLock = null
    }

    private fun startForegroundCompat(useProjectionType: Boolean) {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, AudioMonitorService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val castTarget = activeCastDisplayName
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(
                if (castTarget != null) {
                    "Casting to $castTarget • Active in background"
                } else {
                    "Audio analyzer & visualizer engine active"
                }
            )
            .setOngoing(true)
            .setContentIntent(openIntent)

        if (castTarget != null) {
            val stopCastIntent = PendingIntent.getService(
                this,
                2,
                Intent(this, AudioMonitorService::class.java).setAction(ACTION_STOP_CAST),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            builder.addAction(android.R.drawable.ic_media_pause, "Stop Cast", stopCastIntent)
        }
        builder.addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopIntent)

        val notification: Notification = builder.build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val type = if (useProjectionType) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            }
            startForeground(NOTIFICATION_ID, notification, type)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_desc)
            }
            mgr.createNotificationChannel(channel)
        }
    }

    companion object {
        const val CHANNEL_ID = "aa_visualizer_monitor"
        const val NOTIFICATION_ID = 1042
        const val ACTION_START = "com.example.ACTION_START_MONITOR"
        const val ACTION_START_PROJECTION = "com.example.ACTION_START_PROJECTION"
        const val ACTION_STOP_CAST = "com.example.ACTION_STOP_CAST"
        const val ACTION_STOP = "com.example.ACTION_STOP_MONITOR"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_DATA_INTENT = "data_intent"

        @Volatile
        var activeInstance: AudioMonitorService? = null
            private set
    }
}
