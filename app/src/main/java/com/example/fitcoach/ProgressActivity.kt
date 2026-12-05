package com.example.fitcoach

import android.app.Activity
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class ProgressActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = Store(this)

        val scroll = ScrollView(this).apply { setBackgroundColor(C.BG); isFillViewport = true }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(26), dp(20), dp(28))
        }
        scroll.addView(root)

        root.addView(title("Tiến trình"))

        val weights = store.weights()
        val current = store.latestWeight()
        val lost = (store.startWeight - current)

        // Thẻ số liệu
        val stats = card()
        val r1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        r1.addView(stat("${trim(store.startWeight)}kg", "Ban đầu"))
        r1.addView(stat("${trim(current)}kg", "Hiện tại"))
        r1.addView(stat("${trim(store.targetWeight)}kg", "Mục tiêu"))
        stats.addView(r1)
        val r2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; }
        r2.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(14) }
        r2.addView(stat(if (lost >= 0) "${trim(lost)}kg" else "+${trim(-lost)}kg", "Đã giảm"))
        r2.addView(stat("${store.streak()} 🔥", "Chuỗi ngày"))
        r2.addView(stat("${store.completedDays().size}", "Buổi tập"))
        stats.addView(r2)
        root.addView(stats, cardLP())

        // Biểu đồ
        val chartCard = card()
        chartCard.addView(label("CÂN NẶNG THEO THỜI GIAN"))
        chartCard.addView(WeightChartView(this).apply {
            setData(weights.map { it.second }, store.targetWeight)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = dp(8) }
        })
        val weeks = Health.weeksToTarget(current, store.targetWeight)
        chartCard.addView(TextView(this).apply {
            text = if (weeks > 0) "Với tốc độ an toàn, dự kiến ~$weeks tuần nữa để đạt mục tiêu."
                   else "Bạn đã đạt vùng mục tiêu — hãy duy trì!"
            textSize = 12.5f; setTextColor(C.FAINT); setPadding(0, dp(10), 0, 0)
        })
        root.addView(chartCard, cardLP())

        // Nhật ký
        val logCard = card()
        logCard.addView(label("NHẬT KÝ CÂN NẶNG"))
        if (weights.isEmpty()) logCard.addView(body("Chưa có dữ liệu.", C.MUTED))
        else weights.asReversed().forEach { (d, wv) ->
            val rr = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(8), 0, dp(8))
            }
            rr.addView(TextView(this).apply {
                text = d; textSize = 14f; setTextColor(C.MUTED)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            rr.addView(TextView(this).apply {
                text = "${trim(wv)} kg"; textSize = 15f; setTextColor(C.TEXT)
                typeface = Typeface.DEFAULT_BOLD
            })
            logCard.addView(rr)
        }
        root.addView(logCard, cardLP())

        setContentView(scroll)
    }

    private fun trim(f: Float) = if (f == f.toLong().toFloat()) f.toLong().toString() else "%.1f".format(f)

    private fun stat(value: String, cap: String): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        addView(TextView(context).apply {
            text = value; textSize = 18f; setTextColor(C.TEXT); gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
        })
        addView(TextView(context).apply {
            text = cap; textSize = 11.5f; setTextColor(C.MUTED); gravity = Gravity.CENTER
            setPadding(0, dp(3), 0, 0)
        })
    }
}
