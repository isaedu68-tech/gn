package com.example.sublearn

import android.app.Activity
import android.os.Bundle
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class SettingsActivity : Activity() {

    private lateinit var store: Store
    // mã -> tên
    private val langs = listOf(
        "en" to "Tiếng Anh", "vi" to "Tiếng Việt", "ja" to "Tiếng Nhật",
        "ko" to "Tiếng Hàn", "zh" to "Tiếng Trung", "fr" to "Tiếng Pháp",
        "es" to "Tiếng Tây Ban Nha", "de" to "Tiếng Đức", "th" to "Tiếng Thái"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)
        build()
    }

    private fun build() {
        val scroll = ScrollView(this).apply { setBackgroundColor(C.BG); isFillViewport = true }
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(24), dp(18), dp(24)) }
        scroll.addView(root)
        root.addView(title("Ngôn ngữ"))
        root.addView(TextView(this).apply {
            text = "Ngôn ngữ phụ đề (nguồn) và ngôn ngữ muốn dịch sang (đích). Lần đầu chọn cặp mới cần mạng để tải gói dịch."
            textSize = 13f; setTextColor(C.MUTED); setPadding(0, dp(4), 0, dp(10)); setLineSpacing(dp(2).toFloat(), 1f)
        })

        val srcCard = card()
        srcCard.addView(label("PHỤ ĐỀ ĐANG XEM (NGUỒN)"))
        langs.forEach { (code, name) -> srcCard.addView(pick(name, code, store.srcLang == code) { store.srcLang = code; build() }) }
        root.addView(srcCard, cardLP())

        val tgtCard = card()
        tgtCard.addView(label("DỊCH SANG (ĐÍCH)"))
        langs.forEach { (code, name) -> tgtCard.addView(pick(name, code, store.tgtLang == code) { store.tgtLang = code; build() }) }
        root.addView(tgtCard, cardLP())

        setContentView(scroll)
    }

    private fun pick(name: String, code: String, selected: Boolean, onClick: () -> Unit) = TextView(this).apply {
        text = (if (selected) "●  " else "○  ") + "$name (${code.uppercase()})"
        textSize = 15f; setTextColor(if (selected) C.ACCENT else C.TEXT)
        setPadding(dp(4), dp(12), dp(4), dp(12))
        isClickable = true; setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    }
}
