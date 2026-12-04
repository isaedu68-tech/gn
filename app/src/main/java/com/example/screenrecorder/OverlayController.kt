package com.example.screenrecorder

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import kotlin.math.abs

/**
 * Nút nổi tối giản: một chấm tròn trắng trong suốt (kiểu "crystal") đè lên mọi màn hình.
 * - Lúc đếm ngược: mờ đi, chưa bấm được.
 * - Lúc đang quay: rõ hơn; chạm để DỪNG, giữ rồi kéo để di chuyển.
 * Không màu đỏ, không chữ, không số — gọn gàng.
 */
class OverlayController(private val context: Context) {

    private val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var dot: View? = null
    private var params: WindowManager.LayoutParams? = null
    private var onStop: (() -> Unit)? = null
    private var stoppable = false

    fun isSupported(): Boolean =
        Build.VERSION.SDK_INT < 23 || android.provider.Settings.canDrawOverlays(context)

    fun show(onStop: () -> Unit) {
        if (dot != null || !isSupported()) return
        this.onStop = onStop

        val dp = context.resources.displayMetrics.density
        val size = (58 * dp).toInt()

        val circle = View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                // Trắng mờ như thủy tinh + viền sáng nhẹ
                setColor(0xD9FFFFFF.toInt())
                setStroke((1.5f * dp).toInt(), 0x59FFFFFF)
            }
            alpha = 0.35f
            elevation = 6 * dp
        }

        val type = if (Build.VERSION.SDK_INT >= 26)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

        val lp = WindowManager.LayoutParams(
            size, size, type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = (16 * dp).toInt()
            y = (120 * dp).toInt()
        }
        params = lp

        var downX = 0f; var downY = 0f; var startX = 0; var startY = 0; var moved = false
        circle.setOnTouchListener { v, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX; downY = e.rawY; startX = lp.x; startY = lp.y; moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    // gravity END: tăng x = sang trái
                    val dx = (downX - e.rawX).toInt(); val dy = (e.rawY - downY).toInt()
                    if (abs(e.rawX - downX) > 12 || abs(dy) > 12) moved = true
                    lp.x = (startX + dx).coerceAtLeast(0)
                    lp.y = (startY + dy).coerceAtLeast(0)
                    runCatching { wm.updateViewLayout(v, lp) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved && stoppable) {
                        v.animate().scaleX(0.85f).scaleY(0.85f).setDuration(80).withEndAction {
                            v.animate().scaleX(1f).scaleY(1f).setDuration(80).start()
                            this.onStop?.invoke()
                        }.start()
                    }
                    true
                }
                else -> false
            }
        }

        dot = circle
        runCatching { wm.addView(circle, lp) }
    }

    /** n>0: đang đếm ngược (mờ, chưa bấm được). n==0: đang quay (rõ, chạm để dừng). */
    fun setCountdown(n: Int) {
        val d = dot ?: return
        if (n > 0) {
            stoppable = false
            d.animate().alpha(0.35f).setDuration(200).start()
        } else {
            stoppable = true
            d.animate().alpha(0.92f).setDuration(200).start()
        }
    }

    /** Giữ chữ ký cũ cho Service gọi — nút tối giản nên không hiển thị thời lượng. */
    fun setElapsed(sec: Long) { /* no-op */ }

    fun hide() {
        dot?.let { v -> runCatching { wm.removeView(v) } }
        dot = null; params = null; onStop = null; stoppable = false
    }
}
