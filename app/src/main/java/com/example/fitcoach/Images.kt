package com.example.fitcoach

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.widget.ImageView

/** Nạp ảnh thật của động tác từ assets và chuyển qua lại 2 khung để thể hiện chuyển động. */
object Images {
    private val cache = HashMap<String, Bitmap?>()

    fun bitmap(ctx: Context, asset: String, frame: Int): Bitmap? {
        val key = "$asset/$frame"
        cache[key]?.let { return it }
        return try {
            ctx.assets.open("ex/$asset/$frame.jpg").use {
                BitmapFactory.decodeStream(it)
            }.also { cache[key] = it }
        } catch (_: Exception) { null }
    }
}

/** Gắn vào một ImageView, đổi giữa khung 0 và 1 mỗi ~650ms để trông như đang tập. */
class ExerciseAnimator(private val view: ImageView) {
    private val h = Handler(Looper.getMainLooper())
    private var frame = 0
    private var asset: String? = null
    private var fallback = 0

    private val tick = object : Runnable {
        override fun run() {
            val a = asset ?: return
            val bmp = Images.bitmap(view.context, a, frame)
            if (bmp != null) view.setImageBitmap(bmp) else view.setImageResource(fallback)
            frame = if (frame == 0) 1 else 0
            h.postDelayed(this, 650)
        }
    }

    fun start(assetKey: String, fallbackRes: Int) {
        stop()
        asset = assetKey; fallback = fallbackRes; frame = 0
        h.post(tick)
    }

    fun stop() {
        h.removeCallbacks(tick)
    }
}
