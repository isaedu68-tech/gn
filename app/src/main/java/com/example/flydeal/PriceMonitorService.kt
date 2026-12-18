package com.example.flydeal

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

/** Dịch vụ nền: canh giá liên tục cho các tuyến đang theo dõi. */
class PriceMonitorService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var loop: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(FG_ID, buildOngoing())
        if (loop == null || loop?.isActive != true) {
            loop = scope.launch {
                while (isActive) {
                    try { PriceChecker.checkAll(applicationContext) } catch (_: Exception) {}
                    delay(TimeUnit.HOURS.toMillis(INTERVAL_HOURS))
                }
            }
        }
        return START_STICKY
    }

    private fun buildOngoing(): android.app.Notification {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(FG_CHANNEL, "Canh giá nền", NotificationManager.IMPORTANCE_LOW)
            ch.setShowBadge(false)
            nm.createNotificationChannel(ch)
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M)
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        else PendingIntent.FLAG_UPDATE_CURRENT
        val pi = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), flags)
        return NotificationCompat.Builder(this, FG_CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("FlyDeal đang canh giá deal")
            .setContentText("Sẽ báo ngay khi giá vé giảm")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pi)
            .build()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val FG_ID = 42
        private const val FG_CHANNEL = "flydeal_service"
        private const val INTERVAL_HOURS = 3L

        /** Bật dịch vụ nếu có token và ít nhất một tuyến theo dõi. */
        fun ensureRunning(ctx: Context) {
            if (!Store.hasToken(ctx)) return
            if (Store.watches(ctx).length() == 0) return
            val i = Intent(ctx, PriceMonitorService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ctx.startForegroundService(i)
            else ctx.startService(i)
        }

        fun stop(ctx: Context) {
            ctx.stopService(Intent(ctx, PriceMonitorService::class.java))
        }
    }
}
