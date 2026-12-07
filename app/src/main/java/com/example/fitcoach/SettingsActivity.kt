package com.example.fitcoach

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class SettingsActivity : Activity() {

    private lateinit var store: Store

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)
    }

    override fun onResume() { super.onResume(); build() }

    private fun build() {
        val scroll = ScrollView(this).apply { setBackgroundColor(C.BG); isFillViewport = true }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(26), dp(20), dp(28))
        }
        scroll.addView(root)
        root.addView(title("Cài đặt"))

        // Hồ sơ
        val pc = card()
        pc.addView(label("HỒ SƠ"))
        pc.addView(body("${store.name.ifBlank { "Chưa đặt tên" }} · ${if (store.isMale) "Nam" else "Nữ"} · ${store.age} tuổi\n" +
                "${trim(store.heightCm)}cm · hiện ${trim(store.latestWeight())}kg · mục tiêu ${trim(store.targetWeight)}kg", C.MUTED).apply {
            setPadding(0, dp(8), 0, dp(12))
        })
        pc.addView(primaryBtn("Chỉnh sửa thông tin") {
            startActivity(Intent(this, OnboardingActivity::class.java).putExtra("edit", true))
        })
        root.addView(pc, cardLP())

        // Nhắc giờ tập
        val rc = card()
        rc.addView(label("NHẮC GIỜ TẬP"))
        val timeStr = "%02d:%02d".format(store.reminderHour, store.reminderMin)
        rc.addView(TextView(this).apply {
            text = if (store.reminderOn) "Đang bật · hằng ngày lúc $timeStr" else "Đang tắt"
            textSize = 15f; setTextColor(if (store.reminderOn) C.ACCENT else C.MUTED)
            setPadding(0, dp(8), 0, dp(12))
        })
        rc.addView(primaryBtn(if (store.reminderOn) "Đổi giờ nhắc" else "Bật nhắc tập") {
            ensureNotifPermission()
            pickTime()
        })
        if (store.reminderOn) rc.addView(ghostBtn("Tắt nhắc") {
            store.reminderOn = false; Reminder.cancel(this); build()
        })
        root.addView(rc, cardLP())

        // Kiểu bài tập
        val mc = card()
        mc.addView(label("KIỂU BÀI TẬP"))
        mc.addView(TextView(this).apply {
            text = if (store.isoMode)
                "Đang dùng: Bài TĨNH (isometric) — giữ tư thế lâu, ít nhảy, thiên về cơ bụng/lõi. Hợp mục tiêu giảm mỡ bụng và êm khớp."
            else
                "Đang dùng: Năng động (mặc định) — nhiều động tác nhịp nhanh, đốt năng lượng cao."
            textSize = 13.5f; setTextColor(C.MUTED); setPadding(0, dp(8), 0, dp(12)); setLineSpacing(dp(3).toFloat(), 1f)
        })
        mc.addView(primaryBtn(if (store.isoMode) "Chuyển về Năng động" else "Chuyển sang Bài tĩnh (isometric)") {
            store.isoMode = !store.isoMode; build()
        })
        root.addView(mc, cardLP())

        // Mục tiêu nước
        val wc = card()
        wc.addView(label("MỤC TIÊU NƯỚC MỖI NGÀY"))
        val wrow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(10), 0, 0) }
        val wt = TextView(this).apply {
            text = "${store.waterGoal} ly"; textSize = 18f; setTextColor(C.TEXT); typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        wrow.addView(wt)
        wrow.addView(round("−") { store.waterGoal = (store.waterGoal - 1).coerceAtLeast(4); wt.text = "${store.waterGoal} ly" })
        wrow.addView(round("+") { store.waterGoal = (store.waterGoal + 1).coerceAtMost(16); wt.text = "${store.waterGoal} ly" })
        wc.addView(wrow)
        root.addView(wc, cardLP())

        // Đặt lại
        val dc = card()
        dc.addView(label("KHÁC"))
        dc.addView(ghostBtn("Đặt lại toàn bộ dữ liệu") { confirmReset() })
        root.addView(dc, cardLP())

        root.addView(TextView(this).apply {
            text = "Dữ liệu chỉ lưu trên máy bạn. Các con số là tham khảo, không thay thế tư vấn bác sĩ/chuyên gia."
            textSize = 11.5f; setTextColor(C.FAINT); setPadding(dp(2), dp(16), dp(2), 0); setLineSpacing(dp(2).toFloat(), 1f)
        })
        setContentView(scroll)
    }

    private fun pickTime() {
        TimePickerDialog(this, { _, h, m ->
            store.reminderHour = h; store.reminderMin = m; store.reminderOn = true
            Reminder.schedule(this, h, m)
            Toast.makeText(this, "Sẽ nhắc tập hằng ngày lúc %02d:%02d".format(h, m), Toast.LENGTH_LONG).show()
            build()
        }, store.reminderHour, store.reminderMin, true).show()
    }

    private fun ensureNotifPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    private fun confirmReset() {
        AlertDialog.Builder(this)
            .setTitle("Đặt lại toàn bộ?")
            .setMessage("Xoá hết hồ sơ, cân nặng, lịch sử tập và cài đặt. Không thể hoàn tác.")
            .setPositiveButton("Đặt lại") { _, _ ->
                Reminder.cancel(this); store.resetAll()
                startActivity(Intent(this, OnboardingActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
                finish()
            }
            .setNegativeButton("Huỷ", null)
            .show()
    }

    private fun trim(f: Float) = if (f == f.toLong().toFloat()) f.toLong().toString() else "%.1f".format(f)

    private fun round(s: String, onClick: () -> Unit) = TextView(this).apply {
        text = s; textSize = 22f; setTextColor(C.TEXT); gravity = Gravity.CENTER
        width = dp(44); height = dp(44)
        background = android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.OVAL; setColor(C.CARD2)
        }
        isClickable = true; setOnClickListener { onClick() }
        (ViewGroup.MarginLayoutParams(dp(44), dp(44))).also { it.marginStart = dp(8); layoutParams = it }
    }
}
