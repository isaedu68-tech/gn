package com.example.glasscam

import android.content.Context

object C {
    const val BG = 0xFF0E0E11.toInt()
    const val BAR = 0xFF1A1A1F.toInt()
    const val FIELD = 0xFF121216.toInt()
    const val TEXT = 0xFFF3F3F6.toInt()
    const val MUTED = 0xFF9B9BA4.toInt()
    const val ACCENT = 0xFF34C759.toInt()
    const val DANGER = 0xFFFF453A.toInt()
    const val DARKTEXT = 0xFF101013.toInt()
}

fun Context.dp(v: Int) = (v * resources.displayMetrics.density).toInt()
