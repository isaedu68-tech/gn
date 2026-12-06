package com.example.dataguard

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

object C {
    const val BG = 0xFF0E0E11.toInt()
    const val CARD = 0xFF1A1A1F.toInt()
    const val CARD2 = 0xFF24242B.toInt()
    const val TEXT = 0xFFF3F3F6.toInt()
    const val MUTED = 0xFF9B9BA4.toInt()
    const val FAINT = 0xFF6E6E77.toInt()
    const val ACCENT = 0xFF34C759.toInt()
    const val WARN = 0xFFFF9F0A.toInt()
    const val DANGER = 0xFFFF453A.toInt()
    const val DARKTEXT = 0xFF101013.toInt()
}

fun Context.dp(v: Int) = (v * resources.displayMetrics.density).toInt()

fun Context.card(): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    background = GradientDrawable().apply { cornerRadius = dp(18).toFloat(); setColor(C.CARD) }
    setPadding(dp(18), dp(16), dp(18), dp(18))
}

fun Context.cardLP(): LinearLayout.LayoutParams = LinearLayout.LayoutParams(
    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
).apply { topMargin = dp(14) }

fun Context.title(t: String): TextView = TextView(this).apply {
    text = t; textSize = 30f; setTextColor(C.TEXT)
    typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
}

fun Context.label(t: String): TextView = TextView(this).apply {
    text = t; textSize = 12f; setTextColor(C.MUTED); letterSpacing = 0.1f
    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
}

fun Context.body(t: String, color: Int = C.TEXT): TextView = TextView(this).apply {
    text = t; textSize = 14f; setTextColor(color); setLineSpacing(dp(3).toFloat(), 1f)
}

fun Context.primaryBtn(text: String, onClick: () -> Unit): Button = Button(this).apply {
    this.text = text; textSize = 15f; isAllCaps = false
    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    stateListAnimator = null; setTextColor(C.DARKTEXT)
    background = GradientDrawable().apply { cornerRadius = dp(13).toFloat(); setColor(C.ACCENT) }
    setOnClickListener { onClick() }
    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52))
}

fun Context.ghostBtn(text: String, onClick: () -> Unit): Button = Button(this).apply {
    this.text = text; textSize = 15f; isAllCaps = false
    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    stateListAnimator = null; setTextColor(C.TEXT)
    background = GradientDrawable().apply {
        cornerRadius = dp(13).toFloat(); setColor(C.CARD2); setStroke(dp(1), 0x33FFFFFF)
    }
    setOnClickListener { onClick() }
    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(50))
        .apply { topMargin = dp(10) }
}
