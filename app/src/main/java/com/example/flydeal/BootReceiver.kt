package com.example.flydeal

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Khởi động lại dịch vụ canh giá sau khi máy bật nguồn. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            PriceMonitorService.ensureRunning(context)
        }
    }
}
