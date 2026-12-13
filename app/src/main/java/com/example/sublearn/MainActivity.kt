package com.example.sublearn

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    companion object {
        private const val REQ_PERMS = 1
        private const val REQ_CAPTURE = 2
    }

    private lateinit var store: Store
    private lateinit var tts: Tts
    private lateinit var listBox: LinearLayout
    private lateinit var status: TextView
    private lateinit var startBtn: android.widget.Button
    private var askedOverlay = false
    private val main = Handler(Looper.getMainLooper())
    private var lastRebuild = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)
        tts = Tts(this)
        tts.onMissing = { lang -> runOnUiThread {
            Toast.makeText(this, "Máy chưa có giọng đọc cho “$lang”. Vào Cài đặt → Ngôn ngữ & nhập liệu → Chuyển văn bản thành giọng nói để tải.", Toast.LENGTH_LONG).show()
        } }
        CaptureService.onChanged = {
            val now = System.currentTimeMillis()
            if (now - lastRebuild > 1500) { lastRebuild = now; runOnUiThread { build() } }
        }
    }

    override fun onResume() { super.onResume(); build() }
    override fun onDestroy() { CaptureService.onChanged = null; tts.shutdown(); super.onDestroy() }

    private fun build() {
        val scroll = ScrollView(this).apply { setBackgroundColor(C.BG); isFillViewport = true }
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(24), dp(18), dp(24)) }
        scroll.addView(root)

        root.addView(title("Học Qua Phim"))
        root.addView(TextView(this).apply {
            text = "Bắt phụ đề trên màn hình → lưu câu, dịch, nghe đọc lại"
            textSize = 13f; setTextColor(C.MUTED); setPadding(0, dp(3), 0, dp(16))
        })

        val active = CaptureService.active
        startBtn = if (active) primaryBtn("■  Dừng bắt phụ đề") { stopCapture() }
                   else primaryBtn("●  Bắt đầu bắt phụ đề") { startCapture() }
        root.addView(startBtn)
        status = TextView(this).apply {
            text = if (active) "Đang bắt phụ đề… mở app phim lên, phụ đề dưới màn hình sẽ được lưu lại."
                   else "Mẹo: bật phụ đề (hardsub) khi xem để app đọc được."
            textSize = 12.5f; setTextColor(C.FAINT); gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, dp(10), 0, dp(4)); setLineSpacing(dp(2).toFloat(), 1f)
        }
        root.addView(status)

        root.addView(ghostBtn("Từ vựng đã lưu (${store.vocab().size})") { startActivity(Intent(this, VocabActivity::class.java)) })
        root.addView(ghostBtn("Ngôn ngữ: ${store.srcLang.uppercase()} → ${store.tgtLang.uppercase()}") { startActivity(Intent(this, SettingsActivity::class.java)) })

        val lines = store.lines().asReversed()
        root.addView(TextView(this).apply {
            text = "CÂU ĐÃ BẮT (${lines.size})"
            textSize = 12f; setTextColor(C.MUTED); letterSpacing = 0.1f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL); setPadding(dp(2), dp(20), 0, dp(2))
        })
        if (lines.isEmpty()) root.addView(TextView(this).apply {
            text = "Chưa có câu nào. Bật bắt phụ đề rồi xem phim nhé."
            textSize = 14f; setTextColor(C.MUTED); setPadding(dp(2), dp(10), 0, 0)
        })
        listBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(listBox)
        lines.forEach { listBox.addView(lineCard(it.first, it.second)) }

        setContentView(scroll)
    }

    private fun lineCard(text: String, trans: String): LinearLayout {
        val c = card().apply { layoutParams = cardLP() }
        c.addView(TextView(this).apply {
            this.text = text; textSize = store.textSize.toFloat(); setTextColor(store.textColor)
            typeface = typefaceOf(store.fontKind); setLineSpacing(dp(2).toFloat(), 1f)
        })
        val failed = trans.startsWith("[")
        c.addView(TextView(this).apply {
            this.text = if (trans.isBlank()) "(đang dịch…)" else trans
            textSize = (store.textSize - 2).toFloat(); setTextColor(if (failed) 0xFFFF9F0A.toInt() else C.ACCENT)
            typeface = typefaceOf(store.fontKind); setPadding(0, dp(6), 0, 0); setLineSpacing(dp(2).toFloat(), 1f)
            if (failed || trans.isBlank()) {
                isClickable = true
                setOnClickListener {
                    this.text = "(đang dịch lại…)"
                    Translator.translate(text, store.srcLang, store.tgtLang) { tr ->
                        store.updateTransWhere(text, tr ?: "[chưa dịch được – chạm để thử lại]")
                        runOnUiThread { build() }
                    }
                }
            }
        })
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(10), 0, 0) }
        row.addView(chip("▶ Nghe") { tts.speak(text, store.srcLang) })
        row.addView(chip("＋ Lưu từ") { addWords(text) })
        c.addView(row)
        return c
    }

    private fun addWords(text: String) {
        val words = text.split(Regex("[^\\p{L}]+")).map { it.trim() }.filter { it.length >= 2 }.distinct().take(12)
        if (words.isEmpty()) return
        words.forEach { wd ->
            Translator.translate(wd, store.srcLang, store.tgtLang) { tr -> store.addVocab(wd, tr ?: "") }
        }
        Toast.makeText(this, "Đã thêm ${words.size} từ vào từ vựng", Toast.LENGTH_SHORT).show()
    }

    private fun chip(text: String, onClick: () -> Unit) = TextView(this).apply {
        this.text = text; textSize = 13.5f; setTextColor(C.TEXT); gravity = Gravity.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setPadding(dp(14), dp(8), dp(14), dp(8))
        background = android.graphics.drawable.GradientDrawable().apply {
            cornerRadius = dp(10).toFloat(); setColor(C.CARD2); setStroke(dp(1), 0x33FFFFFF)
        }
        isClickable = true; setOnClickListener { onClick() }
        (ViewGroup.MarginLayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            .also { it.marginEnd = dp(8); layoutParams = it }
    }

    // ---- capture control ----
    private fun stopCapture() {
        startService(Intent(this, CaptureService::class.java).setAction(CaptureService.ACTION_STOP))
        main.postDelayed({ build() }, 300)
    }

    private fun startCapture() {
        val needNotif = Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needNotif) { requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQ_PERMS); return }
        if (!canOverlay()) {
            if (!askedOverlay) {
                askedOverlay = true
                Toast.makeText(this, "Bật quyền “Hiển thị trên ứng dụng khác” để có nút nổi, rồi bấm lại", Toast.LENGTH_LONG).show()
                runCatching { startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))) }
                return
            }
        }
        val mpm = getSystemService(MediaProjectionManager::class.java)
        @Suppress("DEPRECATION")
        startActivityForResult(mpm.createScreenCaptureIntent(), REQ_CAPTURE)
    }

    private fun canOverlay() = Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this)

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_PERMS) startCapture()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_CAPTURE || resultCode != RESULT_OK || data == null) return
        val (w, h, d) = screenSize()
        startForegroundService(Intent(this, CaptureService::class.java)
            .setAction(CaptureService.ACTION_START)
            .putExtra(CaptureService.EXTRA_CODE, resultCode)
            .putExtra(CaptureService.EXTRA_DATA, data)
            .putExtra(CaptureService.EXTRA_W, w).putExtra(CaptureService.EXTRA_H, h).putExtra(CaptureService.EXTRA_DPI, d))
        Toast.makeText(this, "Đã bật. Mở app phim lên nhé.", Toast.LENGTH_LONG).show()
        moveTaskToBack(true)
    }

    private fun screenSize(): Triple<Int, Int, Int> {
        val dpi = resources.displayMetrics.densityDpi
        return if (Build.VERSION.SDK_INT >= 30) {
            val b = windowManager.maximumWindowMetrics.bounds
            Triple(b.width(), b.height(), dpi)
        } else {
            val m = DisplayMetrics(); @Suppress("DEPRECATION") windowManager.defaultDisplay.getRealMetrics(m)
            Triple(m.widthPixels, m.heightPixels, dpi)
        }
    }
}
