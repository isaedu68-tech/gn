package com.example.flydeal

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

object Theme {
    const val NAVY = 0xFF0C2A6B.toInt()
    const val BLUE = 0xFF2563EB.toInt()
    const val BG = 0xFFF4F6FB.toInt()
    const val CARD = 0xFFFFFFFF.toInt()
    const val INK = 0xFF0F172A.toInt()
    const val MUTED = 0xFF64748B.toInt()
    const val FAINT = 0xFF94A3B8.toInt()
    const val CORAL = 0xFFFB5D3C.toInt()
    const val RED = 0xFFE11D48.toInt()
    const val GREEN = 0xFF16A34A.toInt()
    const val LINE = 0xFFE6EAF3.toInt()
    const val FIELDBG = 0xFFEEF2FB.toInt()
}

object Ui {
    fun Context.dp(v: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

    fun rounded(color: Int, radius: Float, stroke: Int = 0, strokeColor: Int = 0): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(color)
        g.cornerRadius = radius
        if (stroke > 0) g.setStroke(stroke, strokeColor)
        return g
    }

    fun Context.card(): LinearLayout {
        val l = LinearLayout(this)
        l.orientation = LinearLayout.VERTICAL
        l.background = rounded(Theme.CARD, dp(18).toFloat())
        l.setPadding(dp(16), dp(16), dp(16), dp(16))
        l.layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        return l
    }

    fun Context.text(s: String, size: Float, color: Int, bold: Boolean = false): TextView {
        val t = TextView(this)
        t.text = s
        t.textSize = size
        t.setTextColor(color)
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD)
        return t
    }

    fun Context.vgap(h: Int): View {
        val v = View(this)
        v.layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, dp(h))
        return v
    }

    fun Context.primaryButton(label: String, onClick: () -> Unit): TextView {
        val b = TextView(this)
        b.text = label
        b.textSize = 15f
        b.setTextColor(Color.WHITE)
        b.setTypeface(Typeface.DEFAULT, Typeface.BOLD)
        b.gravity = Gravity.CENTER
        b.background = rounded(Theme.BLUE, dp(14).toFloat())
        b.setPadding(dp(14), dp(14), dp(14), dp(14))
        b.isClickable = true
        b.setOnClickListener { onClick() }
        b.layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        return b
    }

    // Labeled input inside a rounded box
    fun Context.field(label: String, hint: String, preset: String = "", number: Boolean = false): Pair<LinearLayout, EditText> {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.background = rounded(Theme.CARD, dp(14).toFloat(), dp(1), Theme.LINE)
        box.setPadding(dp(14), dp(10), dp(14), dp(10))
        box.layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        box.addView(text(label, 11f, Theme.MUTED))
        val e = EditText(this)
        e.setText(preset)
        e.hint = hint
        e.setHintTextColor(Theme.FAINT)
        e.textSize = 14f
        e.setTextColor(Theme.INK)
        e.setPadding(0, dp(2), 0, 0)
        e.background = null
        if (number) e.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        box.addView(e)
        return Pair(box, e)
    }

    fun Context.badge(s: String, bg: Int, fg: Int): TextView {
        val t = TextView(this)
        t.text = s
        t.textSize = 10f
        t.setTypeface(Typeface.DEFAULT, Typeface.BOLD)
        t.setTextColor(fg)
        t.background = rounded(bg, dp(20).toFloat())
        t.setPadding(dp(8), dp(3), dp(8), dp(3))
        return t
    }

    fun lp(w: Int, h: Int, weight: Float = 0f): LinearLayout.LayoutParams {
        val p = LinearLayout.LayoutParams(w, h)
        if (weight > 0) p.weight = weight
        return p
    }
}
