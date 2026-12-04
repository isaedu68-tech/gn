package com.example.screenrecorder

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs

/**
 * Nút nổi hiển thị đè lên mọi màn hình trong lúc quay.
 * - Khi đếm ngược: hiện số 3-2-1.
 * - Khi đang quay: chấm đỏ "REC" + thời lượng; chạm để DỪNG; giữ kéo để di chuyển.
 * Nhờ vậy người dùng không phải mở lại app (tránh quay nhầm thao tác chỉnh app).
 */
class OverlayController(private val context: Context) {

    private val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var view: LinearLayout? = null
    private var label: TextView? = null
    private var params: WindowManager.LayoutParams? = null
    private var onStop: (() -> Unit)? = null
    private var stoppable = false

    fun isSupported(): Boolean =
        Build.VERSION.SDK_INT < 23 || android.provider.Settings.canDrawOverlays(context)

    /** Tạo nút nổi (gọi trên main thread). */
    fun show(onStop: () -> Unit) {
        if (view != null || !isSupported()) return
        this.onStop = onStop

        val dp = context.resources.displayMetrics.density
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding((14 * dp).toInt(), (10 * dp).toInt(), (14 * dp).toInt(), (10 * dp).toInt())
            background = GradientDrawable().apply {
                cornerRadius = 28 * dp
                setColor(Color.parseColor("#CC000000"))
            }
        }
        val dot = TextView(context).apply {
            text = "●"
            setTextColor(Color.parseColor("#FF3B30"))
            textSize = 16f
        }
        val text = TextView(context).apply {
            setTextColor(Color.WHITE)
            textSize = 15f
            setPadding((8 * dp).toInt(), 0, 0, 0)
        }
        root.addView(dot)
        root.addView(text)
        label = text

        val type = if (Build.VERSION.SDK_INT >= 26)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (16 * dp).toInt()
            y = (120 * dp).toInt()
        }
        params = lp

        // Chạm để dừng, giữ kéo để di chuyển
        var downX = 0f; var downY = 0f; var startX = 0; var startY = 0; var moved = false
        root.setOnTouchListener { v, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX; downY = e.rawY
                    startX = lp.x; startY = lp.y; moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (e.rawX - downX).toInt(); val dy = (e.rawY - downY).toInt()
                    if (abs(dx) > 10 || abs(dy) > 10) moved = true
                    lp.x = startX + dx; lp.y = startY + dy
                    runCatching { wm.updateViewLayout(v, lp) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved && stoppable) this.onStop?.invoke()
                    true
                }
                else -> false
            }
        }

        view = root
        runCatching { wm.addView(root, lp) }
        setCountdown(0)
    }

    /** n>0: hiển thị đếm ngược, chưa cho dừng. n==0: chuyển sang trạng thái đang quay. */
    fun setCountdown(n: Int) {
        val l = label ?: return
        if (n > 0) {
            stoppable = false
            l.text = "Bắt đầu sau $n…"
        } else {
            stoppable = true
            l.text = "00:00  ·  Chạm để dừng"
        }
    }

    /** Cập nhật thời lượng đang quay (giây). */
    fun setElapsed(sec: Long) {
        if (!stoppable) return
        val mm = sec / 60; val ss = sec % 60
        label?.text = String.format("%02d:%02d  ·  Chạm để dừng", mm, ss)
    }

    fun hide() {
        view?.let { v -> runCatching { wm.removeView(v) } }
        view = null; label = null; params = null; onStop = null; stoppable = false
    }
}
