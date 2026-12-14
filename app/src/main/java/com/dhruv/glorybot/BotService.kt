package com.dhruv.glorybot

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import java.io.File

/** Foreground service that hosts the Python bot so it keeps running with the screen off. */
class BotService : Service() {
    private var wake: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startAsForeground()
        if (ConsoleBus.running) return START_NOT_STICKY

        val autoload = intent?.getBooleanExtra("autoload", false) ?: false
        val answers = intent?.getStringExtra("answers") ?: ""
        ConsoleBus.setRunning(true)

        val pm = getSystemService(POWER_SERVICE) as PowerManager
        wake = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "dhruv:bot").also { it.acquire() }

        Thread({
            try {
                if (!Python.isStarted()) Python.start(AndroidPlatform(applicationContext))
                val home = homeDir(this)
                Python.getInstance().getModule("android_entry")
                    .callAttr("run", ConsoleBus, home.absolutePath, autoload, answers)
            } catch (t: Throwable) {
                ConsoleBus.write("\n[ERROR] $t\n")
            }
            ConsoleBus.write("\n[process finished]\n")
            ConsoleBus.setRunning(false)
            stopForeground(true)
            stopSelf()
        }, "dhruv-python").start()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        wake?.let { if (it.isHeld) it.release() }
        super.onDestroy()
    }

    private fun startAsForeground() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "DHRUV running", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val pi = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL)
        else Notification.Builder(this)
        val n = builder
            .setContentTitle("DHRUV GLORY BOT")
            .setContentText("Bot is running")
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentIntent(pi)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(1, n)
        }
    }

    companion object {
        private const val CHANNEL = "dhruv_bot"

        fun homeDir(ctx: android.content.Context): File =
            File(ctx.filesDir, "dhruv").also { it.mkdirs() }

        fun sendInput(line: String) {
            if (!Python.isStarted()) return
            Thread {
                try {
                    Python.getInstance().getModule("android_entry").callAttr("feed_input", line)
                } catch (_: Throwable) {
                }
            }.start()
        }
    }
}
