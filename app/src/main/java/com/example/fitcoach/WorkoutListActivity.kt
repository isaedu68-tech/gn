package com.example.fitcoach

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

class WorkoutListActivity : Activity() {

    private lateinit var store: Store

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)
        build()
    }

    private fun build() {
        val scroll = ScrollView(this).apply { setBackgroundColor(C.BG); isFillViewport = true }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(26), dp(20), dp(28))
        }
        scroll.addView(root)

        root.addView(title("Bài tập & cấp độ"))
        root.addView(TextView(this).apply {
            text = "Chọn cấp độ phù hợp. Khi quen, nâng lên cấp cao hơn để tăng tốc giảm mỡ."
            textSize = 13f; setTextColor(C.MUTED); setPadding(0, dp(4), 0, dp(14))
        })

        if (store.isoMode) root.addView(TextView(this).apply {
            text = "Đang ở chế độ BÀI TĨNH (isometric). Đổi trong Cài đặt."
            textSize = 12.5f; setTextColor(C.ACCENT); setPadding(0, 0, 0, dp(4))
        })
        for (lv in 0..2) {
            val wk = if (store.isoMode) ExerciseData.isoWorkoutFor(lv) else ExerciseData.workoutFor(lv)
            val c = card()
            val head = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            head.addView(TextView(this).apply {
                text = ExerciseData.levelNames[lv]
                textSize = 18f; setTextColor(C.TEXT); typeface = Typeface.DEFAULT_BOLD
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            if (store.level == lv) head.addView(TextView(this).apply {
                text = "Đang chọn"; textSize = 12f; setTextColor(C.ACCENT)
            })
            c.addView(head)
            c.addView(TextView(this).apply {
                text = "${wk.title} · ${wk.items.size} động tác · ${wk.rounds} vòng · ${wk.workSec}s tập / ${wk.restSec}s nghỉ · ~${wk.minutes()} phút"
                textSize = 13f; setTextColor(C.MUTED); setPadding(0, dp(6), 0, dp(12))
                setLineSpacing(dp(2).toFloat(), 1f)
            })
            c.addView(primaryBtn("Tập cấp độ này") {
                store.level = lv
                startActivity(Intent(this, WorkoutPlayerActivity::class.java)
                    .putExtra("level", lv).putExtra("iso", store.isoMode))
            })
            c.addView(ghostBtn(if (store.level == lv) "Đang là mặc định" else "Đặt làm mặc định") {
                store.level = lv; Toast.makeText(this, "Đã đặt ${ExerciseData.levelNames[lv]} làm mặc định", Toast.LENGTH_SHORT).show(); build()
            })
            root.addView(c, cardLP())
        }

        root.addView(TextView(this).apply {
            text = "Thư viện động tác"
            textSize = 20f; setTextColor(C.TEXT); typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(22), 0, dp(4))
        })
        for (ex in ExerciseData.library) root.addView(libraryCard(ex), cardLP())

        setContentView(scroll)
    }

    private fun libraryCard(ex: Exercise): LinearLayout {
        val c = card()
        c.addView(ImageView(this).apply {
            val bmp = Images.bitmap(this@WorkoutListActivity, ex.asset, 0)
            if (bmp != null) setImageBitmap(bmp) else setImageResource(ex.icon)
            scaleType = ImageView.ScaleType.FIT_CENTER
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dp(12).toFloat(); setColor(0xFFFFFFFF.toInt())
            }
            setPadding(dp(4), dp(4), dp(4), dp(4))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(170))
        })
        c.addView(TextView(this).apply {
            text = ex.name; textSize = 16f; setTextColor(C.TEXT); typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(12), 0, 0)
        })
        ex.steps.forEachIndexed { i, s ->
            c.addView(TextView(this).apply {
                text = "${i + 1}. $s"; textSize = 13.5f; setTextColor(0xFFD7D7DD.toInt())
                setPadding(0, dp(if (i == 0) 10 else 4), 0, 0); setLineSpacing(dp(2).toFloat(), 1f)
            })
        }
        c.addView(TextView(this).apply {
            text = "💡 ${ex.tip}"; textSize = 12.5f; setTextColor(C.ACCENT)
            setPadding(0, dp(10), 0, 0); setLineSpacing(dp(2).toFloat(), 1f)
        })
        c.addView(ghostBtn("▶  Xem video hướng dẫn") { VideoLink.open(this, ex) })
        return c
    }
}
