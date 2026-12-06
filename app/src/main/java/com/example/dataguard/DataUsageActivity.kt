package com.example.dataguard

import android.app.Activity
import android.app.AppOpsManager
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.net.ConnectivityManager
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.concurrent.Executors

class DataUsageActivity : Activity() {

    private val io = Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        build()
    }

    override fun onResume() { super.onResume(); build() }

    private fun build() {
        val scroll = ScrollView(this).apply { setBackgroundColor(C.BG); isFillViewport = true }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(26), dp(20), dp(28))
        }
        scroll.addView(root)
        root.addView(title("Lưu lượng dữ liệu"))
        root.addView(TextView(this).apply {
            text = "Tổng dữ liệu gửi + nhận trong ~30 ngày qua, theo app. App gửi nhiều bất thường đáng để xem lại."
            textSize = 13f; setTextColor(C.MUTED); setPadding(0, dp(4), 0, dp(12)); setLineSpacing(dp(2).toFloat(), 1f)
        })

        if (!hasUsageAccess()) {
            val c = card()
            c.addView(body("Cần quyền “Truy cập mức sử dụng” để đọc lưu lượng. Bật cho DataGuard trong trang kế tiếp rồi quay lại.", C.MUTED))
            c.addView(primaryBtn("Mở cài đặt quyền") {
                try { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) } catch (_: Exception) {}
            })
            root.addView(c, cardLP())
            setContentView(scroll)
            return
        }

        val status = TextView(this).apply { text = "Đang tính…"; textSize = 14f; setTextColor(C.MUTED); setPadding(0, dp(8), 0, 0) }
        root.addView(status)
        val listBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(listBox)
        setContentView(scroll)

        io.execute {
            val usage = computeUsage()
            val pm = packageManager
            val uidName = HashMap<Int, String>()
            val uidIcon = HashMap<Int, android.graphics.drawable.Drawable?>()
            try {
                for (ai in pm.getInstalledApplications(0)) {
                    if (!uidName.containsKey(ai.uid)) {
                        uidName[ai.uid] = runCatching { pm.getApplicationLabel(ai).toString() }.getOrDefault(ai.packageName)
                        uidIcon[ai.uid] = runCatching { pm.getApplicationIcon(ai) }.getOrNull()
                    }
                }
            } catch (_: Exception) {}
            val rows = usage.entries.filter { it.value > 0 }.sortedByDescending { it.value }.take(40)
            runOnUiThread {
                status.text = if (rows.isEmpty()) "Chưa có dữ liệu." else "${rows.size} app dùng dữ liệu"
                for ((uid, bytes) in rows) {
                    listBox.addView(row(uidName[uid] ?: "UID $uid", uidIcon[uid], bytes))
                }
            }
        }
    }

    private fun row(name: String, icon: android.graphics.drawable.Drawable?, bytes: Long): LinearLayout {
        val c = card().apply { layoutParams = cardLP() }
        val h = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        h.addView(ImageView(this).apply {
            if (icon != null) setImageDrawable(icon)
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
        })
        h.addView(TextView(this).apply {
            text = name; textSize = 15f; setTextColor(C.TEXT); maxLines = 1
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setPadding(dp(12), 0, dp(8), 0)
        })
        h.addView(TextView(this).apply {
            text = fmt(bytes); textSize = 14f; setTextColor(C.ACCENT); typeface = Typeface.DEFAULT_BOLD
        })
        c.addView(h)
        return c
    }

    private fun computeUsage(): Map<Int, Long> {
        val nsm = getSystemService(Context.NETWORK_STATS_SERVICE) as NetworkStatsManager
        val end = System.currentTimeMillis()
        val start = end - 30L * 24 * 60 * 60 * 1000
        val total = HashMap<Int, Long>()
        @Suppress("DEPRECATION")
        for (type in intArrayOf(ConnectivityManager.TYPE_WIFI, ConnectivityManager.TYPE_MOBILE)) {
            try {
                val stats: NetworkStats = nsm.querySummary(type, "", start, end) ?: continue
                val b = NetworkStats.Bucket()
                while (stats.hasNextBucket()) {
                    stats.getNextBucket(b)
                    total[b.uid] = (total[b.uid] ?: 0L) + b.rxBytes + b.txBytes
                }
                stats.close()
            } catch (_: Exception) {}
        }
        return total
    }

    private fun hasUsageAccess(): Boolean {
        return try {
            val ops = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            val mode = if (android.os.Build.VERSION.SDK_INT >= 29)
                ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), packageName)
            else @Suppress("DEPRECATION")
                ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), packageName)
            mode == AppOpsManager.MODE_ALLOWED
        } catch (_: Exception) { false }
    }

    private fun fmt(bytes: Long): String {
        val kb = bytes / 1024.0
        if (kb < 1024) return "%.0f KB".format(kb)
        val mb = kb / 1024.0
        if (mb < 1024) return "%.1f MB".format(mb)
        return "%.2f GB".format(mb / 1024.0)
    }
}
