package com.example.fitcoach

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.View

/** Biểu đồ đường đơn giản cho nhật ký cân nặng, có đường mục tiêu. */
class WeightChartView(ctx: Context) : View(ctx) {

    private var values: List<Float> = emptyList()
    private var target: Float = 0f
    private val d = resources.displayMetrics.density

    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = C.ACCENT; style = Paint.Style.STROKE; strokeWidth = 3 * d
        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = C.ACCENT; style = Paint.Style.FILL }
    private val targetPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF6E6E77.toInt(); style = Paint.Style.STROKE; strokeWidth = 1.5f * d
        pathEffect = android.graphics.DashPathEffect(floatArrayOf(10f, 8f), 0f)
    }
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF9B9BA4.toInt(); textSize = 11 * d }

    fun setData(values: List<Float>, target: Float) {
        this.values = values; this.target = target; invalidate()
    }

    override fun onMeasure(w: Int, h: Int) {
        setMeasuredDimension(MeasureSpec.getSize(w), (180 * d).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        val padL = 36 * d; val padR = 12 * d; val padT = 14 * d; val padB = 20 * d
        val w = width - padL - padR; val hgt = height - padT - padB
        if (values.size < 2) {
            canvas.drawText("Cần ít nhất 2 lần ghi cân để vẽ biểu đồ", padL, height / 2f, txt)
            return
        }
        val all = values + target
        var mn = all.min(); var mx = all.max()
        if (mx - mn < 1f) { mx += 1f; mn -= 1f }
        fun x(i: Int) = padL + w * i / (values.size - 1)
        fun y(v: Float) = padT + hgt * (mx - v) / (mx - mn)

        // đường mục tiêu
        val ty = y(target)
        canvas.drawLine(padL, ty, width - padR, ty, targetPaint)
        canvas.drawText("MT ${trim(target)}", 2 * d, ty + 4 * d, txt)

        // trục nhãn min/max
        canvas.drawText(trim(mx), 2 * d, padT + 4 * d, txt)
        canvas.drawText(trim(mn), 2 * d, padT + hgt, txt)

        val path = Path()
        values.forEachIndexed { i, v ->
            val px = x(i); val py = y(v)
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        canvas.drawPath(path, line)
        values.forEachIndexed { i, v -> canvas.drawCircle(x(i), y(v), 4 * d, dot) }
    }

    private fun trim(f: Float) = if (f == f.toLong().toFloat()) f.toLong().toString() else "%.1f".format(f)
}
