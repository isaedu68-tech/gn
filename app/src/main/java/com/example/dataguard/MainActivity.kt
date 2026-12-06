package com.example.dataguard

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.concurrent.Executors

class MainActivity : Activity() {

    private val io = Executors.newSingleThreadExecutor()
    private lateinit var prefs: Prefs
    private var pendingKill = false

    private lateinit var summaryBox: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
    }

    override fun onResume() { super.onResume(); build() }

    private fun build() {
        val scroll = ScrollView(this).apply { setBackgroundColor(C.BG); isFillViewport = true }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(26), dp(20), dp(28))
        }
        scroll.addView(root)

        root.addView(title("DataGuard"))
        root.addView(TextView(this).apply {
            text = "Kiểm soát quyền riêng tư và kết nối dữ liệu"
            textSize = 13f; setTextColor(C.MUTED); setPadding(0, dp(3), 0, dp(18))
        })

        // Kill switch
        val fw = card()
        fw.addView(label("TƯỜNG LỬA DỮ LIỆU"))
        val state = when {
            prefs.killAll -> "Đang NGẮT TOÀN BỘ dữ liệu"
            BlockerVpnService.active -> "Đang chặn ${prefs.blockedCount()} app"
            prefs.blockedCount() > 0 -> "Đã chọn chặn ${prefs.blockedCount()} app (chưa bật)"
            else -> "Chưa chặn app nào"
        }
        fw.addView(TextView(this).apply {
            text = state; textSize = 16f
            setTextColor(if (prefs.killAll) C.DANGER else if (BlockerVpnService.active) C.ACCENT else C.MUTED)
            typeface = Typeface.DEFAULT_BOLD; setPadding(0, dp(8), 0, dp(12))
        })
        if (prefs.killAll) {
            fw.addView(primaryBtn("Mở lại dữ liệu") { prefs.killAll = false; Vpn.stop(this); build() })
        } else {
            fw.addView(primaryBtn("⛔ Ngắt toàn bộ dữ liệu") {
                pendingKill = true
                if (Vpn.applyOrPrepare(this)) { prefs.killAll = true; Vpn.start(this); build() }
            })
        }
        fw.addView(ghostBtn("Chặn mạng theo từng app") { startActivity(Intent(this, FirewallActivity::class.java)) })
        root.addView(fw, cardLP())

        // Quét quyền
        val sc = card()
        sc.addView(label("QUÉT QUYỀN RIÊNG TƯ"))
        summaryBox = TextView(this).apply {
            text = "Đang quét ứng dụng…"; textSize = 14f; setTextColor(C.MUTED)
            setPadding(0, dp(8), 0, dp(12)); setLineSpacing(dp(3).toFloat(), 1f)
        }
        sc.addView(summaryBox)
        sc.addView(primaryBtn("Xem chi tiết") { startActivity(Intent(this, PrivacyScanActivity::class.java)) })
        root.addView(sc, cardLP())

        // Chặn nhanh (khẩn cấp)
        val quick = card()
        quick.addView(label("CHẶN NHANH"))
        quick.addView(TextView(this).apply {
            text = "Camera và micro chỉ tắt được bằng nút của hệ thống (Android 12+). Bấm để mở nhanh tới đó."
            textSize = 12.5f; setTextColor(C.MUTED); setPadding(0, dp(8), 0, dp(10)); setLineSpacing(dp(2).toFloat(), 1f)
        })
        quick.addView(ghostBtn("📷 Tắt Camera toàn máy") { openPrivacy() }.apply {
            (layoutParams as LinearLayout.LayoutParams).topMargin = 0
        })
        quick.addView(ghostBtn("🎙 Tắt Micro toàn máy") { openPrivacy() })
        quick.addView(TextView(this).apply {
            text = "Mẹo “một chạm như phim”: kéo thanh trên xuống → sửa ô Cài đặt nhanh → thêm ô “Ngắt dữ liệu” (của DataGuard) và ô “Camera access”, “Microphone access” của Android."
            textSize = 12f; setTextColor(C.FAINT); setPadding(0, dp(12), 0, 0); setLineSpacing(dp(2).toFloat(), 1f)
        })
        root.addView(quick, cardLP())

        root.addView(ghostBtn("Lưu lượng dữ liệu theo app") { startActivity(Intent(this, DataUsageActivity::class.java)) })

        root.addView(TextView(this).apply {
            text = "Lưu ý: không ứng dụng nào (không root) khẳng định chắc chắn app khác đang đánh cắp dữ liệu. " +
                "DataGuard giúp bạn thấy app nào có thể truy cập dữ liệu nhạy cảm và ra mạng, rồi cắt kết nối của chúng. " +
                "Với mã độc thật sự, hãy dùng thêm Play Protect hoặc phần mềm bảo mật uy tín."
            textSize = 11.5f; setTextColor(C.FAINT); setPadding(dp(2), dp(18), dp(2), 0); setLineSpacing(dp(3).toFloat(), 1f)
        })

        setContentView(scroll)

        // quét nền để hiện số liệu
        io.execute {
            val apps = AppScan.scan(this, includeSystem = false)
            val high = apps.count { it.risk >= 6 }
            val med = apps.count { it.risk in 3..5 }
            val net = apps.count { it.hasInternet }
            runOnUiThread {
                summaryBox.text = "Tìm thấy ${apps.size} ứng dụng.\n" +
                    "• Rủi ro cao: $high\n• Rủi ro trung bình: $med\n• Có quyền ra Internet: $net"
            }
        }
    }

    private fun openPrivacy() {
        val tries = listOf(
            "android.settings.PRIVACY_SETTINGS",
            "android.settings.SECURITY_SETTINGS",
            "android.settings.SETTINGS"
        )
        for (a in tries) {
            try { startActivity(Intent(a)); return } catch (_: Exception) {}
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == Vpn.REQ_PREPARE && resultCode == RESULT_OK) {
            if (pendingKill) prefs.killAll = true
            Vpn.start(this); build()
        }
        pendingKill = false
    }
}
