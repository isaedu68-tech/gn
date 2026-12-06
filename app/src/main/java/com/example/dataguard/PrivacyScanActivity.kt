package com.example.dataguard

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.concurrent.Executors

class PrivacyScanActivity : Activity() {

    companion object { var includeSystem = false }
    private val io = Executors.newSingleThreadExecutor()
    private lateinit var listBox: LinearLayout
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val scroll = ScrollView(this).apply { setBackgroundColor(C.BG); isFillViewport = true }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(26), dp(20), dp(28))
        }
        scroll.addView(root)
        root.addView(title("Quét quyền"))
        root.addView(TextView(this).apply {
            text = "Sắp theo mức rủi ro. Chạm một app để mở cài đặt và thu hồi quyền hoặc gỡ."
            textSize = 13f; setTextColor(C.MUTED); setPadding(0, dp(4), 0, dp(12)); setLineSpacing(dp(2).toFloat(), 1f)
        })
        root.addView(ghostBtn("Hiện cả app hệ thống: " + if (includeSystem) "Bật" else "Tắt") {
            includeSystem = !includeSystem; recreate()
        })
        status = TextView(this).apply { text = "Đang quét…"; textSize = 14f; setTextColor(C.MUTED); setPadding(0, dp(14), 0, 0) }
        root.addView(status)
        listBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(listBox)
        setContentView(scroll)

        io.execute {
            val apps = AppScan.scan(this, includeSystem)
            runOnUiThread {
                status.text = "${apps.size} ứng dụng"
                apps.forEach { listBox.addView(row(it)) }
            }
        }
    }

    private fun row(a: AppItem): LinearLayout {
        val c = card().apply {
            isClickable = true
            setOnClickListener { openAppSettings(a.pkg) }
            layoutParams = cardLP()
        }
        val head = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        head.addView(ImageView(this).apply {
            if (a.icon != null) setImageDrawable(a.icon)
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(42))
        })
        val mid = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setPadding(dp(12), 0, dp(8), 0)
        }
        mid.addView(TextView(this).apply {
            text = a.label; textSize = 15f; setTextColor(C.TEXT); typeface = Typeface.DEFAULT_BOLD
            maxLines = 1
        })
        mid.addView(TextView(this).apply {
            text = (if (a.hasInternet) "🌐 Ra mạng" else "Không ra mạng") +
                if (a.riskPerms.isNotEmpty()) " · " + a.riskPerms.joinToString(", ") else ""
            textSize = 12.5f; setTextColor(C.MUTED); setPadding(0, dp(3), 0, 0); setLineSpacing(dp(2).toFloat(), 1f)
        })
        head.addView(mid)
        head.addView(TextView(this).apply {
            text = AppScan.riskLabel(a.risk); textSize = 12.5f; setTextColor(AppScan.riskColor(a.risk))
            typeface = Typeface.DEFAULT_BOLD
        })
        c.addView(head)
        return c
    }

    private fun openAppSettings(pkg: String) {
        try {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")))
        } catch (_: Exception) {}
    }
}
