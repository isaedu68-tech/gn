package com.example.sublearn

import android.app.Activity
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class SettingsActivity : Activity() {

    private lateinit var store: Store

    // Ngôn ngữ phụ đề (NGUỒN) — chỉ các hệ chữ OCR đọc được
    private val sourceLangs = listOf(
        "en" to "Tiếng Anh", "vi" to "Tiếng Việt", "id" to "Indonesia", "ms" to "Mã Lai",
        "tl" to "Philippines", "fr" to "Pháp", "es" to "Tây Ban Nha", "de" to "Đức",
        "it" to "Ý", "pt" to "Bồ Đào Nha", "nl" to "Hà Lan", "tr" to "Thổ Nhĩ Kỳ",
        "pl" to "Ba Lan", "sv" to "Thụy Điển",
        "zh" to "Trung (Hán)", "ja" to "Nhật", "ko" to "Hàn", "hi" to "Hindi"
    )

    // Dịch SANG (ĐÍCH) — bộ ngôn ngữ dịch của ML Kit
    private val targetLangs = listOf(
        "vi" to "Tiếng Việt", "en" to "Tiếng Anh", "zh" to "Trung", "ja" to "Nhật",
        "ko" to "Hàn", "id" to "Indonesia", "ms" to "Mã Lai", "th" to "Thái",
        "ar" to "Ả Rập", "hi" to "Hindi", "fr" to "Pháp", "es" to "Tây Ban Nha",
        "de" to "Đức", "it" to "Ý", "pt" to "Bồ Đào Nha", "ru" to "Nga",
        "nl" to "Hà Lan", "tr" to "Thổ Nhĩ Kỳ", "pl" to "Ba Lan", "uk" to "Ukraina",
        "fa" to "Ba Tư", "ta" to "Tamil", "bn" to "Bengali", "ur" to "Urdu",
        "sv" to "Thụy Điển", "tl" to "Philippines"
    )

    private val colors = listOf(
        0xFFF3F3F6.toInt() to "Trắng", 0xFFFFD60A.toInt() to "Vàng",
        0xFF34C759.toInt() to "Xanh lá", 0xFF64D2FF.toInt() to "Xanh dương"
    )
    private val sizes = listOf(14, 16, 18, 22)
    private val fonts = listOf("sans" to "Mặc định", "serif" to "Serif", "mono" to "Mono")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)
        build()
    }

    private fun build() {
        val scroll = ScrollView(this).apply { setBackgroundColor(C.BG); isFillViewport = true }
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(24), dp(18), dp(24)) }
        scroll.addView(root)
        root.addView(title("Cài đặt"))

        // Nguồn
        val sc = card()
        sc.addView(label("PHỤ ĐỀ ĐANG XEM (NGUỒN)"))
        sc.addView(TextView(this).apply {
            text = "Chỉ các hệ chữ mà OCR đọc được: chữ Latinh (Anh, Việt, Indo, Mã Lai…), Trung, Nhật, Hàn, Hindi. Ả Rập, Thái, Khmer chưa đọc được từ màn hình."
            textSize = 12f; setTextColor(C.FAINT); setPadding(0, dp(6), 0, dp(4)); setLineSpacing(dp(2).toFloat(), 1f)
        })
        sourceLangs.forEach { (c, n) -> sc.addView(pick("$n (${c.uppercase()})", store.srcLang == c) { store.srcLang = c; build() }) }
        root.addView(sc, cardLP())

        // Đích
        val tc = card()
        tc.addView(label("DỊCH SANG (ĐÍCH)"))
        targetLangs.forEach { (c, n) -> tc.addView(pick("$n (${c.uppercase()})", store.tgtLang == c) { store.tgtLang = c; build() }) }
        root.addView(tc, cardLP())

        // Hiển thị
        val dc = card()
        dc.addView(label("HIỂN THỊ CHỮ"))
        dc.addView(sub("Cỡ chữ"))
        dc.addView(rowOf(sizes.map { sz -> chip("$sz", store.textSize == sz) { store.textSize = sz; build() } }))
        dc.addView(sub("Màu chữ"))
        dc.addView(rowOf(colors.map { (col, nm) -> chip(nm, store.textColor == col, col) { store.textColor = col; build() } }))
        dc.addView(sub("Phông chữ"))
        dc.addView(rowOf(fonts.map { (k, nm) -> chip(nm, store.fontKind == k) { store.fontKind = k; build() } }))
        dc.addView(TextView(this).apply {
            text = "Xem trước câu thoại"
            textSize = store.textSize.toFloat(); setTextColor(store.textColor); typeface = typefaceOf(store.fontKind)
            setPadding(0, dp(14), 0, 0)
        })
        root.addView(dc, cardLP())

        setContentView(scroll)
    }

    private fun sub(t: String) = TextView(this).apply {
        text = t; textSize = 13f; setTextColor(C.MUTED); setPadding(0, dp(14), 0, dp(6))
    }

    private fun pick(name: String, selected: Boolean, onClick: () -> Unit) = TextView(this).apply {
        text = (if (selected) "●  " else "○  ") + name
        textSize = 15f; setTextColor(if (selected) C.ACCENT else C.TEXT)
        setPadding(dp(4), dp(11), dp(4), dp(11))
        isClickable = true; setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun rowOf(views: List<TextView>): LinearLayout {
        val r = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        views.forEach { r.addView(it) }
        return r
    }

    private fun chip(text: String, selected: Boolean, dot: Int? = null, onClick: () -> Unit) = TextView(this).apply {
        this.text = (if (dot != null) "● " else "") + text
        textSize = 14f; gravity = Gravity.CENTER
        setTextColor(if (dot != null) dot else if (selected) C.DARKTEXT else C.TEXT)
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setPadding(dp(14), dp(9), dp(14), dp(9))
        background = android.graphics.drawable.GradientDrawable().apply {
            cornerRadius = dp(10).toFloat()
            setColor(if (selected) C.ACCENT else C.CARD2)
            if (!selected) setStroke(dp(1), 0x33FFFFFF)
        }
        isClickable = true; setOnClickListener { onClick() }
        (ViewGroup.MarginLayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            .also { it.marginEnd = dp(8); it.topMargin = dp(2); layoutParams = it }
    }
}
