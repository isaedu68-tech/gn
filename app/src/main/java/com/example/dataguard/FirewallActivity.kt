package com.example.dataguard

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.concurrent.Executors

class FirewallActivity : Activity() {

    companion object { var includeSystem = false }
    private val io = Executors.newSingleThreadExecutor()
    private lateinit var prefs: Prefs
    private lateinit var listBox: LinearLayout
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)

        val scroll = ScrollView(this).apply { setBackgroundColor(C.BG); isFillViewport = true }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(26), dp(20), dp(28))
        }
        scroll.addView(root)
        root.addView(title("Tường lửa"))
        root.addView(TextView(this).apply {
            text = "Bật công tắc ở app nào để cắt Internet của app đó (không cần root). Các app khác không bị ảnh hưởng."
            textSize = 13f; setTextColor(C.MUTED); setPadding(0, dp(4), 0, dp(12)); setLineSpacing(dp(2).toFloat(), 1f)
        })
        root.addView(ghostBtn("Hiện cả app hệ thống: " + if (includeSystem) "Bật" else "Tắt") {
            includeSystem = !includeSystem; recreate()
        })
        status = TextView(this).apply { text = "Đang tải…"; textSize = 14f; setTextColor(C.MUTED); setPadding(0, dp(14), 0, 0) }
        root.addView(status)
        listBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(listBox)
        setContentView(scroll)

        io.execute {
            val apps = AppScan.scan(this, includeSystem).filter { it.hasInternet }
            runOnUiThread {
                status.text = "${apps.size} app có thể ra mạng"
                apps.forEach { listBox.addView(row(it)) }
            }
        }
    }

    private fun row(a: AppItem): LinearLayout {
        val c = card().apply { layoutParams = cardLP() }
        val head = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        head.addView(ImageView(this).apply {
            if (a.icon != null) setImageDrawable(a.icon)
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(42))
        })
        head.addView(TextView(this).apply {
            text = a.label; textSize = 15f; setTextColor(C.TEXT); typeface = Typeface.DEFAULT_BOLD; maxLines = 1
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setPadding(dp(12), 0, dp(8), 0)
        })
        val toggle = TextView(this)
        fun render() {
            val blocked = prefs.isBlocked(a.pkg)
            toggle.text = if (blocked) "Đã chặn" else "Cho phép"
            toggle.setTextColor(if (blocked) C.DANGER else C.ACCENT)
            toggle.typeface = Typeface.DEFAULT_BOLD; toggle.textSize = 13.5f
            toggle.setPadding(dp(14), dp(8), dp(14), dp(8))
            toggle.background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dp(10).toFloat(); setColor(C.CARD2)
                setStroke(dp(1), if (blocked) 0x55FF453A else 0x5534C759)
            }
        }
        render()
        toggle.isClickable = true
        toggle.setOnClickListener {
            val nowBlock = !prefs.isBlocked(a.pkg)
            prefs.setBlocked(a.pkg, nowBlock)
            render()
            applyChange()
        }
        head.addView(toggle)
        c.addView(head)
        return c
    }

    private fun applyChange() {
        if (prefs.killAll) return // đang ngắt toàn bộ, không cần
        if (prefs.blockedCount() == 0) { Vpn.stop(this); return }
        // cần quyền VPN lần đầu; nếu đã có thì áp dụng ngay
        if (!Vpn.applyOrPrepare(this)) {
            Toast.makeText(this, "Cho phép kết nối VPN để bật tường lửa", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == Vpn.REQ_PREPARE && resultCode == RESULT_OK) Vpn.start(this)
    }
}
