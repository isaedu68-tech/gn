package com.example.sublearn

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class VocabActivity : Activity() {

    private lateinit var store: Store
    private lateinit var tts: Tts

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this); tts = Tts(this)
        build()
    }

    override fun onDestroy() { tts.shutdown(); super.onDestroy() }

    private fun build() {
        val scroll = ScrollView(this).apply { setBackgroundColor(C.BG); isFillViewport = true }
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(24), dp(18), dp(24)) }
        scroll.addView(root)
        root.addView(title("Từ vựng"))

        val vocab = store.vocab().asReversed()
        root.addView(TextView(this).apply {
            text = "${vocab.size} từ đã lưu · chạm ▶ để nghe"
            textSize = 13f; setTextColor(C.MUTED); setPadding(0, dp(4), 0, dp(12))
        })
        if (vocab.isNotEmpty()) root.addView(ghostBtn("Xoá tất cả từ vựng") {
            AlertDialog.Builder(this).setTitle("Xoá tất cả?")
                .setPositiveButton("Xoá") { _, _ -> store.clearVocab(); build() }
                .setNegativeButton("Huỷ", null).show()
        })

        if (vocab.isEmpty()) root.addView(TextView(this).apply {
            text = "Chưa có từ nào. Ở màn chính, bấm “＋ Lưu từ” dưới mỗi câu."
            textSize = 14f; setTextColor(C.MUTED); setPadding(dp(2), dp(10), 0, 0)
        })

        vocab.forEach { (word, tr) ->
            val c = card().apply { layoutParams = cardLP() }
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            col.addView(TextView(this).apply { text = word; textSize = 17f; setTextColor(C.TEXT); typeface = Typeface.DEFAULT_BOLD })
            col.addView(TextView(this).apply {
                text = if (tr.isBlank()) "(chưa dịch)" else tr
                textSize = 14f; setTextColor(C.ACCENT); setPadding(0, dp(3), 0, 0)
            })
            row.addView(col)
            row.addView(TextView(this).apply {
                text = "▶"; textSize = 20f; setTextColor(C.TEXT); gravity = Gravity.CENTER
                width = dp(46); height = dp(46)
                background = android.graphics.drawable.GradientDrawable().apply {
                    shape = android.graphics.drawable.GradientDrawable.OVAL; setColor(C.CARD2)
                }
                isClickable = true; setOnClickListener { tts.speak(word, store.srcLang) }
            })
            c.addView(row)
            root.addView(c)
        }
        setContentView(scroll)
    }
}
