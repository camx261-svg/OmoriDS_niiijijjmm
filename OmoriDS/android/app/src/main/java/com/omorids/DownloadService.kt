package com.omorids

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.IBinder
import android.os.PowerManager
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/**
 * Keeps the app alive (and the CPU/Wi-Fi awake) while OMORI downloads from Steam, with a
 * notification showing progress. The work itself runs in [Steam].
 */
class DownloadService : Service() {
    private var wake: PowerManager.WakeLock? = null
    private var wifi: WifiManager.WifiLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, build(this, -1), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        if (wake == null) {
            wake = getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "OmoriDS:download")
                .apply { setReferenceCounted(false); acquire(6 * 60 * 60 * 1000L) }
        }
        if (wifi == null) {
            @Suppress("DEPRECATION")
            wifi = (applicationContext.getSystemService(WifiManager::class.java))
                ?.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "OmoriDS:download")
                ?.apply { setReferenceCounted(false); acquire() }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        runCatching { wake?.release() }
        runCatching { wifi?.release() }
        wake = null
        wifi = null
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "download"
        private const val NOTIFICATION_ID = 7
        @Volatile private var lastPct = -2

        fun start(ctx: Context) {
            lastPct = -2
            runCatching { ctx.startForegroundService(Intent(ctx, DownloadService::class.java)) }
        }

        fun stop(ctx: Context) {
            runCatching { ctx.stopService(Intent(ctx, DownloadService::class.java)) }
        }

        fun progress(ctx: Context, pct: Int) {
            if (pct == lastPct) return
            lastPct = pct
            runCatching { ctx.getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, build(ctx, pct)) }
        }

        private fun build(ctx: Context, pct: Int): Notification {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL) == null) {
                nm.createNotificationChannel(NotificationChannel(CHANNEL, "Game download", NotificationManager.IMPORTANCE_LOW))
            }
            val open = PendingIntent.getActivity(ctx, 0,
                Intent(ctx, LauncherActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            return Notification.Builder(ctx, CHANNEL)
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle("Downloading OMORI")
                .setContentText(if (pct >= 0) "$pct%" else "Starting...")
                .setProgress(100, pct.coerceAtLeast(0), pct < 0)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(open)
                .build()
        }
    }
}

/** QR code for "sign in with the Steam app": (size, "0101..." row-major). */
object Qr {
    fun encode(text: String): Pair<Int, String> {
        val m = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, mapOf(
            EncodeHintType.MARGIN to 2,
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
        ))
        val sb = StringBuilder(m.width * m.height)
        for (y in 0 until m.height) for (x in 0 until m.width) sb.append(if (m.get(x, y)) '1' else '0')
        return m.width to sb.toString()
    }
}
