package com.example.fitcoach

import android.app.Activity
import android.graphics.Typeface
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class WorkoutPlayerActivity : Activity() {

    private data class Phase(val rest: Boolean, val ex: Exercise, val next: Exercise?, val seconds: Int,
                             val roundNo: Int, val rounds: Int, val idx: Int, val total: Int)

    private lateinit var store: Store
    private lateinit var phases: List<Phase>
    private var pos = 0
    private var left = 0
    private var paused = false
    private var finished = false

    private val h = Handler(Looper.getMainLooper())
    private var tone: ToneGenerator? = null
    private lateinit var animator: ExerciseAnimator

    private lateinit var progressT: TextView
    private lateinit var phaseT: TextView
    private lateinit var nameT: TextView
    private lateinit var timerT: TextView
    private lateinit var icon: ImageView
    private lateinit var stepsBox: LinearLayout
    private lateinit var pauseBtn: TextView

    private val ticker = object : Runnable {
        override fun run() {
            if (paused || finished) return
            left--
            if (left in 1..3) beep(false)
            if (left <= 0) { nextPhase() } else { timerT.text = left.toString() }
            if (!finished) h.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        store = Store(this)
        val level = intent.getIntExtra("level", store.level)
        val iso = intent.getBooleanExtra("iso", store.isoMode)
        val wk = if (iso) ExerciseData.isoWorkoutFor(level) else ExerciseData.workoutFor(level)
        tone = try { ToneGenerator(AudioManager.STREAM_MUSIC, 90) } catch (_: Exception) { null }

        // Dựng chuỗi pha: mỗi vòng, mỗi động tác = tập + nghỉ (bỏ nghỉ ở pha cuối cùng)
        val list = ArrayList<Phase>()
        val n = wk.items.size
        for (r in 1..wk.rounds) for (i in 0 until n) {
            val ex = wk.items[i]
            list.add(Phase(false, ex, null, wk.workSec, r, wk.rounds, i, n))
            val isLast = (r == wk.rounds && i == n - 1)
            if (!isLast) {
                val next = if (i + 1 < n) wk.items[i + 1] else wk.items[0]
                list.add(Phase(true, ex, next, wk.restSec, r, wk.rounds, i, n))
            }
        }
        phases = list

        buildUi()
        startPhase(0)
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundColor(C.BG)
            setPadding(dp(22), dp(24), dp(22), dp(24))
        }
        progressT = TextView(this).apply { textSize = 13f; setTextColor(C.MUTED); gravity = Gravity.CENTER }
        root.addView(progressT)

        phaseT = TextView(this).apply {
            textSize = 15f; gravity = Gravity.CENTER; setPadding(0, dp(10), 0, 0)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL); letterSpacing = 0.15f
        }
        root.addView(phaseT)

        icon = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dp(16).toFloat(); setColor(0xFFFFFFFF.toInt())
            }
            setPadding(dp(4), dp(4), dp(4), dp(4))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(210))
                .apply { topMargin = dp(12) }
        }
        root.addView(icon)
        animator = ExerciseAnimator(icon)

        nameT = TextView(this).apply {
            textSize = 22f; setTextColor(C.TEXT); gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD; setPadding(0, dp(8), 0, 0)
        }
        root.addView(nameT)

        timerT = TextView(this).apply {
            textSize = 68f; setTextColor(C.ACCENT); gravity = Gravity.CENTER
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL); setPadding(0, dp(6), 0, dp(6))
        }
        root.addView(timerT)

        val sc = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        stepsBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        sc.addView(stepsBox)
        root.addView(sc)

        val controls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        pauseBtn = bigControl("Tạm dừng", C.ACCENT, C.DARKTEXT) { togglePause() }
        controls.addView(pauseBtn)
        controls.addView(android.view.View(this).apply { layoutParams = LinearLayout.LayoutParams(dp(12), 1) })
        controls.addView(bigControl("Bỏ qua", C.CARD2, C.TEXT) { skip() })
        root.addView(controls)

        setContentView(root)
    }

    private fun startPhase(i: Int) {
        if (i >= phases.size) { finishWorkout(); return }
        pos = i
        val p = phases[i]
        left = p.seconds
        beep(true)
        progressT.text = "Vòng ${p.roundNo}/${p.rounds}  ·  Động tác ${p.idx + 1}/${p.total}"
        timerT.text = left.toString()
        stepsBox.removeAllViews()
        if (p.rest) {
            phaseT.text = "NGHỈ"; phaseT.setTextColor(C.MUTED)
            nameT.text = "Tiếp theo: ${p.next?.name ?: ""}"
            animator.stop()
            val nx = p.next ?: p.ex
            val bmp = Images.bitmap(this, nx.asset, 0)
            if (bmp != null) icon.setImageBitmap(bmp) else icon.setImageResource(nx.icon)
            icon.alpha = 0.6f
            stepsBox.addView(TextView(this).apply {
                text = "Hít thở sâu, lắc tay chân thả lỏng. Chuẩn bị cho động tác tiếp theo."
                textSize = 14f; setTextColor(C.MUTED); gravity = Gravity.CENTER
                setPadding(0, dp(8), 0, 0)
            })
        } else {
            phaseT.text = "TẬP"; phaseT.setTextColor(C.ACCENT)
            nameT.text = p.ex.name
            icon.alpha = 1f
            animator.start(p.ex.asset, p.ex.icon)
            p.ex.steps.forEachIndexed { idx, s ->
                stepsBox.addView(TextView(this).apply {
                    text = "${idx + 1}. $s"; textSize = 14f; setTextColor(0xFFD7D7DD.toInt())
                    setPadding(0, dp(if (idx == 0) 4 else 6), 0, 0); setLineSpacing(dp(2).toFloat(), 1f)
                })
            }
            stepsBox.addView(TextView(this).apply {
                text = "💡 ${p.ex.tip}"; textSize = 12.5f; setTextColor(C.ACCENT)
                setPadding(0, dp(10), 0, 0); setLineSpacing(dp(2).toFloat(), 1f)
            })
            stepsBox.addView(ghostBtn("▶  Xem video hướng dẫn") {
                if (!paused) togglePause()   // tạm dừng đồng hồ khi đi xem video
                VideoLink.open(this, p.ex)
            })
        }
        h.removeCallbacks(ticker)
        if (!paused) h.postDelayed(ticker, 1000)
    }

    private fun nextPhase() {
        if (pos + 1 >= phases.size) finishWorkout() else startPhase(pos + 1)
    }

    private fun skip() { h.removeCallbacks(ticker); nextPhase() }

    private fun togglePause() {
        paused = !paused
        pauseBtn.text = if (paused) "Tiếp tục" else "Tạm dừng"
        if (!paused) h.postDelayed(ticker, 1000) else h.removeCallbacks(ticker)
    }

    private fun finishWorkout() {
        if (finished) return
        finished = true
        h.removeCallbacks(ticker)
        animator.stop()
        store.markWorkoutDone()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundColor(C.BG); gravity = Gravity.CENTER
            setPadding(dp(28), dp(28), dp(28), dp(28))
        }
        root.addView(TextView(this).apply {
            text = "✓"; textSize = 72f; setTextColor(C.ACCENT); gravity = Gravity.CENTER
        })
        root.addView(TextView(this).apply {
            text = "Hoàn thành!"; textSize = 26f; setTextColor(C.TEXT); gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD; setPadding(0, dp(8), 0, dp(6))
        })
        root.addView(TextView(this).apply {
            text = "Chuỗi ngày tập: ${store.streak()} 🔥\nNhớ uống nước và ăn đủ chất nhé."
            textSize = 14f; setTextColor(C.MUTED); gravity = Gravity.CENTER
            setLineSpacing(dp(3).toFloat(), 1f); setPadding(0, 0, 0, dp(24))
        })
        root.addView(primaryBtn("Xong") { finish() })
        setContentView(root)
        beep(true); h.postDelayed({ beep(true) }, 200)
    }

    private fun beep(long: Boolean) {
        try {
            tone?.startTone(
                if (long) ToneGenerator.TONE_PROP_BEEP2 else ToneGenerator.TONE_PROP_BEEP,
                if (long) 250 else 120
            )
        } catch (_: Exception) {}
    }

    private fun bigControl(text: String, bg: Int, fg: Int, onClick: () -> Unit) = TextView(this).apply {
        this.text = text; textSize = 16f; setTextColor(fg); gravity = Gravity.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        background = android.graphics.drawable.GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(bg) }
        isClickable = true; setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(0, dp(54), 1f)
    }

    override fun onDestroy() {
        h.removeCallbacks(ticker)
        if (::animator.isInitialized) animator.stop()
        try { tone?.release() } catch (_: Exception) {}
        super.onDestroy()
    }
}
