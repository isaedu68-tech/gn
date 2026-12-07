package com.example.fitcoach

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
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
            orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(26), dp(20), dp(28))
        }
        scroll.addView(root)

        // Header
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        header.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            addView(title(if (store.name.isBlank()) "Hôm nay" else "Chào ${store.name}"))
            addView(TextView(this@MainActivity).apply {
                text = "Cùng tiến thêm một bước 💪"; textSize = 13f; setTextColor(C.MUTED); setPadding(0, dp(3), 0, 0)
            })
        })
        header.addView(TextView(this).apply {
            text = "⚙︎"; textSize = 22f; setTextColor(C.MUTED)
            setPadding(dp(10), dp(10), dp(6), dp(10)); isClickable = true
            setOnClickListener { startActivity(Intent(this@MainActivity, SettingsActivity::class.java)) }
        })
        root.addView(header)
        root.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(1, dp(16)) })

        // Tổng quan
        val w = store.latestWeight()
        val bmi = Health.bmi(w, store.heightCm)
        val toGo = (w - store.targetWeight).coerceAtLeast(0f)
        val overview = card()
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(stat("${trim(w)}", "kg hiện tại"))
        row.addView(stat("%.1f".format(bmi), Health.bmiLabel(bmi)))
        row.addView(stat("${trim(toGo)}", "kg còn lại"))
        overview.addView(row)
        root.addView(overview, cardLP())

        // Kế hoạch hôm nay
        val day = store.planDay()
        val rest = Plan.isRest(day)
        val wc = card()
        wc.addView(label((if (day <= Plan.LENGTH) "KẾ HOẠCH · NGÀY $day/${Plan.LENGTH}" else "DUY TRÌ · NGÀY $day") +
            if (store.isoMode) " · TĨNH" else ""))
        wc.addView(progressBar(if (day <= Plan.LENGTH) day.toFloat() / Plan.LENGTH else 1f))
        wc.addView(TextView(this).apply {
            text = Plan.weekLabel(day); textSize = 13f; setTextColor(C.MUTED); setPadding(0, dp(10), 0, 0)
        })

        if (rest) {
            wc.addView(TextView(this).apply {
                text = "Hôm nay nghỉ ngơi 🧘"; textSize = 20f; setTextColor(C.TEXT)
                typeface = Typeface.DEFAULT_BOLD; setPadding(0, dp(8), 0, dp(6))
            })
            wc.addView(body("Cơ bắp hồi phục trong ngày nghỉ. Đi bộ nhẹ, uống đủ nước và ngủ ngon nhé.", C.MUTED))
            wc.addView(ghostBtn("Vẫn muốn tập nhẹ") { startWorkout(Plan.levelFor(day)) })
        } else {
            val wk = Plan.workout(day, store.isoMode)!!
            // ảnh đại diện động tác đầu
            wc.addView(ImageView(this).apply {
                val bmp = Images.bitmap(this@MainActivity, wk.items[0].asset, 0)
                if (bmp != null) setImageBitmap(bmp) else setImageResource(wk.items[0].icon)
                scaleType = ImageView.ScaleType.FIT_CENTER
                background = android.graphics.drawable.GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat(); setColor(0xFFFFFFFF.toInt())
                }
                setPadding(dp(4), dp(4), dp(4), dp(4))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(160))
                    .apply { topMargin = dp(12) }
            })
            wc.addView(TextView(this).apply {
                text = wk.title; textSize = 20f; setTextColor(C.TEXT)
                typeface = Typeface.DEFAULT_BOLD; setPadding(0, dp(10), 0, 0)
            })
            wc.addView(TextView(this).apply {
                text = "${wk.items.size} động tác · ${wk.rounds} set · ${wk.workSec}s/động tác · ~${wk.minutes()} phút"
                textSize = 13f; setTextColor(C.MUTED); setPadding(0, dp(4), 0, dp(14))
            })
            if (store.workoutDoneToday()) {
                wc.addView(TextView(this).apply {
                    text = "✓ Đã hoàn thành hôm nay"; textSize = 15f; setTextColor(C.ACCENT)
                    gravity = Gravity.CENTER; setPadding(0, dp(4), 0, dp(8))
                })
                wc.addView(ghostBtn("Tập lại") { startWorkout(wk.level) })
            } else {
                wc.addView(primaryBtn("Bắt đầu buổi tập") { startWorkout(wk.level) })
            }
        }
        root.addView(wc, cardLP())

        // Nước
        val waterC = card()
        waterC.addView(label("UỐNG NƯỚC"))
        val wrow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(10), 0, 0)
        }
        val waterText = TextView(this).apply {
            text = "${store.water()} / ${store.waterGoal} ly"; textSize = 18f; setTextColor(C.TEXT)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        wrow.addView(waterText)
        wrow.addView(circleBtn("−") { store.addWater(-1); waterText.text = "${store.water()} / ${store.waterGoal} ly" })
        wrow.addView(circleBtn("+") { store.addWater(1); waterText.text = "${store.water()} / ${store.waterGoal} ly" })
        waterC.addView(wrow)
        root.addView(waterC, cardLP())

        // Ghi cân nặng
        val weightC = card()
        weightC.addView(label("GHI CÂN NẶNG HÔM NAY"))
        val brow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(10), 0, 0)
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
        brow.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(dp(10), 1) })
        brow.addView(smallBtn("Lưu") {
            wInput.text.toString().toFloatOrNull()?.let { store.addWeight(it); build() }
        })
        weightC.addView(brow)
        root.addView(weightC, cardLP())

        // Điều hướng
        root.addView(ghostBtn("Bài tập & cấp độ") { startActivity(Intent(this, WorkoutListActivity::class.java)) })
        root.addView(ghostBtn("Tiến trình & biểu đồ") { startActivity(Intent(this, ProgressActivity::class.java)) })
        root.addView(ghostBtn("Ăn uống lành mạnh") { startActivity(Intent(this, NutritionActivity::class.java)) })

        setContentView(scroll)
    }

    private fun startWorkout(level: Int) {
        store.level = level
        startActivity(Intent(this, WorkoutPlayerActivity::class.java)
            .putExtra("level", level).putExtra("iso", store.isoMode))
    }

    private fun trim(f: Float): String =
        if (f == f.toLong().toFloat()) f.toLong().toString() else "%.1f".format(f)

    private fun progressBar(fraction: Float): View {
        val track = LinearLayout(this).apply {
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dp(6).toFloat(); setColor(C.CARD2)
            }
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(8))
                .apply { topMargin = dp(12) }
        }
        val f = fraction.coerceIn(0.02f, 1f)
        track.addView(View(this).apply {
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dp(6).toFloat(); setColor(C.ACCENT)
            }
            layoutParams = LinearLayout.LayoutParams(0, dp(8), f)
        })
        track.addView(View(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(8), 1f - f)
        })
        return track
    }

    private fun stat(value: String, cap: String): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        addView(TextView(context).apply {
            text = value; textSize = 20f; setTextColor(C.TEXT); gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
        })
        addView(TextView(context).apply {
            text = cap; textSize = 11.5f; setTextColor(C.MUTED); gravity = Gravity.CENTER
            setPadding(0, dp(3), 0, 0)
        })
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
        setPadding(dp(22), dp(13), dp(22), dp(13))
        background = android.graphics.drawable.GradientDrawable().apply {
            cornerRadius = dp(12).toFloat(); setColor(C.ACCENT)
        }
        isClickable = true; setOnClickListener { onClick() }
    }
}
