package com.example.fitcoach

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var store: Store

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)
        if (!store.hasProfile) {
            startActivity(Intent(this, OnboardingActivity::class.java)); finish(); return
        }
    }

    override fun onResume() {
        super.onResume()
        if (store.hasProfile) build()
    }

    private fun build() {
        val scroll = ScrollView(this).apply { setBackgroundColor(C.BG); isFillViewport = true }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(28), dp(20), dp(28))
        }
        scroll.addView(root)

        val hi = if (store.name.isBlank()) "Hôm nay" else "Chào ${store.name}"
        root.addView(title(hi))
        root.addView(TextView(this).apply {
            text = "Cùng tiến thêm một bước hôm nay 💪"
            textSize = 13f; setTextColor(C.MUTED); setPadding(0, dp(3), 0, dp(18))
        })

        // --- Tổng quan ---
        val w = store.latestWeight()
        val bmi = Health.bmi(w, store.heightCm)
        val toGo = (w - store.targetWeight).coerceAtLeast(0f)
        val overview = card()
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(stat("${trim(w)}kg", "Hiện tại"))
        row.addView(stat("%.1f".format(bmi), "BMI · ${Health.bmiLabel(bmi)}"))
        row.addView(stat("${trim(toGo)}kg", "Còn lại"))
        overview.addView(row)
        val (lo, hiR) = Health.healthyRange(store.heightCm)
        overview.addView(TextView(this).apply {
            text = "Vùng cân nặng khỏe mạnh của bạn: $lo–$hiR kg · tốc độ an toàn ~0.5–0.75 kg/tuần"
            textSize = 12f; setTextColor(C.FAINT); setPadding(0, dp(12), 0, 0)
            setLineSpacing(dp(2).toFloat(), 1f)
        })
        root.addView(overview, cardLP())

        // --- Buổi tập hôm nay ---
        val wk = ExerciseData.workoutFor(store.level)
        val wc = card()
        wc.addView(label("TẬP HÔM NAY · ${ExerciseData.levelNames[store.level].uppercase()}"))
        wc.addView(TextView(this).apply {
            text = wk.title; textSize = 20f; setTextColor(C.TEXT)
            typeface = Typeface.DEFAULT_BOLD; setPadding(0, dp(6), 0, 0)
        })
        wc.addView(TextView(this).apply {
            text = "${wk.items.size} động tác · ${wk.rounds} vòng · ~${wk.minutes()} phút"
            textSize = 13f; setTextColor(C.MUTED); setPadding(0, dp(4), 0, dp(14))
        })
        if (store.workoutDoneToday()) {
            wc.addView(TextView(this).apply {
                text = "✓ Đã hoàn thành hôm nay — tuyệt vời!"
                textSize = 15f; setTextColor(C.ACCENT); gravity = Gravity.CENTER
                setPadding(0, dp(6), 0, dp(6))
            })
            wc.addView(ghostBtn("Tập lại") { startWorkout() })
        } else {
            wc.addView(primaryBtn("Bắt đầu buổi tập") { startWorkout() })
        }
        root.addView(wc, cardLP())

        // --- Nước ---
        val waterC = card()
        waterC.addView(label("UỐNG NƯỚC"))
        val wrow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, 0)
        }
        val waterText = TextView(this).apply {
            text = "${store.water()} / ${store.waterGoal} ly"
            textSize = 18f; setTextColor(C.TEXT); typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        wrow.addView(waterText)
        wrow.addView(circleBtn("−") { store.addWater(-1); waterText.text = "${store.water()} / ${store.waterGoal} ly" })
        wrow.addView(circleBtn("+") { store.addWater(1); waterText.text = "${store.water()} / ${store.waterGoal} ly" })
        waterC.addView(wrow)
        root.addView(waterC, cardLP())

        // --- Ghi cân nặng nhanh ---
        val weightC = card()
        weightC.addView(label("GHI CÂN NẶNG HÔM NAY"))
        val brow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, 0)
        }
        val wInput = EditText(this).apply {
            hint = "kg"; setText(trim(w))
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setTextColor(C.TEXT); setHintTextColor(C.MUTED); textSize = 16f
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dp(12).toFloat(); setColor(0xFF121216.toInt()); setStroke(dp(1), 0x33FFFFFF)
            }
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        brow.addView(wInput)
        brow.addView(Space(dp(10)))
        brow.addView(smallBtn("Lưu") {
            wInput.text.toString().toFloatOrNull()?.let {
                store.addWeight(it); build()
            }
        })
        weightC.addView(brow)
        root.addView(weightC, cardLP())

        // --- Điều hướng ---
        root.addView(ghostBtn("Bài tập & cấp độ") { startActivity(Intent(this, WorkoutListActivity::class.java)) })
        root.addView(ghostBtn("Tiến trình & biểu đồ") { startActivity(Intent(this, ProgressActivity::class.java)) })
        root.addView(ghostBtn("Ăn uống lành mạnh") { startActivity(Intent(this, NutritionActivity::class.java)) })

        setContentView(scroll)
    }

    private fun startWorkout() {
        startActivity(Intent(this, WorkoutPlayerActivity::class.java).putExtra("level", store.level))
    }

    // helpers
    private fun trim(f: Float): String =
        if (f == f.toLong().toFloat()) f.toLong().toString() else "%.1f".format(f)

    private fun stat(value: String, cap: String): TextView = TextView(this).apply {
        text = "$value\n$cap"
        textSize = 18f; setTextColor(C.TEXT); gravity = Gravity.CENTER
        typeface = Typeface.DEFAULT_BOLD
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        setLineSpacing(dp(4).toFloat(), 1f)
    }.also { tv ->
        // caption nhỏ hơn: dùng spannable đơn giản bằng cách tách dòng — giữ gọn, cỡ chung
        tv.textSize = 15f
    }

    private fun circleBtn(s: String, onClick: () -> Unit) = TextView(this).apply {
        text = s; textSize = 22f; setTextColor(C.TEXT); gravity = Gravity.CENTER
        width = dp(44); height = dp(44)
        background = android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.OVAL; setColor(C.CARD2)
        }
        isClickable = true; setOnClickListener { onClick() }
        (ViewGroup.MarginLayoutParams(dp(44), dp(44))).also { it.marginStart = dp(8); layoutParams = it }
    }

    private fun smallBtn(s: String, onClick: () -> Unit) = TextView(this).apply {
        text = s; textSize = 15f; setTextColor(C.DARKTEXT); gravity = Gravity.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setPadding(dp(20), dp(12), dp(20), dp(12))
        background = android.graphics.drawable.GradientDrawable().apply {
            cornerRadius = dp(12).toFloat(); setColor(C.ACCENT)
        }
        isClickable = true; setOnClickListener { onClick() }
    }

    private fun Space(w: Int) = android.view.View(this).apply {
        layoutParams = LinearLayout.LayoutParams(w, 1)
    }
}
