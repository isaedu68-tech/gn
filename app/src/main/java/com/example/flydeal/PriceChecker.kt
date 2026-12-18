package com.example.flydeal

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import java.text.NumberFormat
import java.util.Locale

/** Logic kiểm tra giá dùng chung cho dịch vụ nền. */
object PriceChecker {

    const val ALERT_CHANNEL = "flydeal_price"
    private val money = NumberFormat.getInstance(Locale("vi", "VN"))

    /** Kiểm tra tất cả tuyến đang theo dõi, gửi thông báo khi giá giảm / đạt mục tiêu. */
    fun checkAll(ctx: Context) {
        if (!Store.hasToken(ctx)) return
        val arr = Store.watches(ctx)
        var changed = false
        for (i in 0 until arr.length()) {
            val w = arr.getJSONObject(i)
            val origin = w.optString("origin")
            val dest = w.optString("destination")
            val month = w.optString("month")
            val target = w.optLong("target", 0L)
            val last = w.optLong("last", 0L)
            val price = try { Api.cheapestPrice(ctx, origin, dest, month) } catch (e: Exception) { null } ?: continue

            val dropped = last > 0 && price < last
            val underTarget = target > 0 && price <= target
            if (dropped || (underTarget && last == 0L)) {
                notify(ctx, i, "$origin → $dest", price, if (underTarget) "Đạt mức mục tiêu!" else "Giá vừa giảm")
            }
            if (price != last) { w.put("last", price); changed = true }
        }
        if (changed) Store.saveWatches(ctx, arr)
    }

    private fun notify(ctx: Context, id: Int, route: String, price: Long, reason: String) {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(ALERT_CHANNEL, "Báo giá giảm", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val intent = Intent(ctx, MainActivity::class.java)
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M)
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        else PendingIntent.FLAG_UPDATE_CURRENT
        val pi = PendingIntent.getActivity(ctx, id, intent, flags)
        val n = NotificationCompat.Builder(ctx, ALERT_CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("$route · ${money.format(price)}đ")
            .setContentText(reason)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        nm.notify(1000 + id, n)
    }
}
