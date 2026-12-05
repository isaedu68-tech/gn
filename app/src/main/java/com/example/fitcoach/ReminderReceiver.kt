package com.example.fitcoach

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            Reminder.rescheduleFromStore(ctx)
            return
        }
        val store = Store(ctx)
        if (store.workoutDoneToday()) return  // đã tập rồi thì khỏi nhắc
        if (Plan.isRest(store.planDay())) return // hôm nay nghỉ

        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel("reminder", "Nhắc tập", NotificationManager.IMPORTANCE_HIGH)
        )
        val open = PendingIntent.getActivity(ctx, 0,
            Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = Notification.Builder(ctx, "reminder")
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("Đến giờ tập rồi 💪")
            .setContentText("Mở FitCoach để bắt đầu buổi tập hôm nay.")
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        nm.notify(101, n)
    }
}
