package com.example.jobmatch

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class JobDetailActivity : Activity() {

    private val BG = 0xFF0E0E11.toInt()
    private val CARD = 0xFF1A1A1F.toInt()
    private val TEXT = 0xFFF3F3F6.toInt()
    private val MUTED = 0xFF9B9BA4.toInt()

    private lateinit var job: Job
    private lateinit var bodyInput: EditText
    private lateinit var subjectInput: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val e = intent
        job = Job(
            title = e.getStringExtra("title") ?: "",
            company = e.getStringExtra("company") ?: "",
            location = e.getStringExtra("location") ?: "",
            description = e.getStringExtra("desc") ?: "",
            tags = emptyList(),
            url = e.getStringExtra("url") ?: "",
            source = e.getStringExtra("source") ?: "",
            applyEmail = null,
        )
        val name = e.getStringExtra("name") ?: ""
        val skills = (e.getStringExtra("skills") ?: "").split(",").filter { it.isNotBlank() }

        val scroll = ScrollView(this).apply { setBackgroundColor(BG); isFillViewport = true }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(28))
        }
        scroll.addView(root)

        root.addView(TextView(this).apply {
            text = job.title
            textSize = 22f; setTextColor(TEXT); typeface = Typeface.DEFAULT_BOLD
        })
        root.addView(TextView(this).apply {
            text = listOf(job.company, job.location, job.source).filter { it.isNotBlank() }.joinToString(" · ")
            textSize = 13.5f; setTextColor(MUTED); setPadding(0, dp(4), 0, dp(16))
        })

        // Mô tả công việc
        val descCard = card()
        descCard.addView(label("MÔ TẢ CÔNG VIỆC"))
        descCard.addView(TextView(this).apply {
            text = if (job.description.isBlank()) "(Không có mô tả — xem trang ứng tuyển)"
                   else job.description.take(1500)
            textSize = 14f; setTextColor(0xFFD7D7DD.toInt()); setPadding(0, dp(8), 0, 0)
            setLineSpacing(dp(3).toFloat(), 1f)
        })
        root.addView(descCard, cardLP())

        // Đơn soạn sẵn
        val appCard = card()
        appCard.addView(label("ĐƠN ỨNG TUYỂN (soạn sẵn — xem lại rồi gửi)"))
        appCard.addView(small("Tiêu đề"))
        subjectInput = EditText(this).apply {
            setText(CoverLetter.subject(job))
            setTextColor(TEXT); textSize = 14f
            inputType = InputType.TYPE_CLASS_TEXT
            background = boxBg(); setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        appCard.addView(subjectInput, mw())
        appCard.addView(small("Nội dung"))
        bodyInput = EditText(this).apply {
            setText(CoverLetter.body(name, job, skills))
            setTextColor(TEXT); textSize = 14f; gravity = Gravity.TOP
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 8
            background = boxBg(); setPadding(dp(12), dp(10), dp(12), dp(10))
            setLineSpacing(dp(2).toFloat(), 1f)
        }
        appCard.addView(bodyInput, mw())
        root.addView(appCard, cardLP())

        root.addView(pill("Gửi đơn qua email / ứng dụng") { sendApplication() }.also {
            (it.layoutParams as LinearLayout.LayoutParams).topMargin = dp(16)
        })
        root.addView(outline("Mở trang ứng tuyển") { openUrl() })
        root.addView(TextView(this).apply {
            text = "Bạn luôn là người bấm gửi — app chỉ soạn sẵn để bạn kiểm tra."
            textSize = 12f; setTextColor(MUTED); gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, dp(14), 0, 0)
        })

        setContentView(scroll)
    }

    private fun sendApplication() {
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subjectInput.text.toString())
            putExtra(Intent.EXTRA_TEXT, bodyInput.text.toString())
        }
        startActivity(Intent.createChooser(share, "Gửi đơn ứng tuyển"))
    }

    private fun openUrl() {
        val u = job.url
        if (u.isBlank()) { Toast.makeText(this, "Tin này không có link", Toast.LENGTH_SHORT).show(); return }
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))) }
        catch (e: Exception) { Toast.makeText(this, "Không mở được link", Toast.LENGTH_SHORT).show() }
    }

    // helpers
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun mw() = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply { cornerRadius = dp(18).toFloat(); setColor(CARD) }
        setPadding(dp(18), dp(16), dp(18), dp(18))
    }
    private fun cardLP() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(14) }
    private fun label(t: String) = TextView(this).apply {
        text = t; textSize = 12f; setTextColor(MUTED); letterSpacing = 0.08f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    private fun small(t: String) = TextView(this).apply {
        text = t; textSize = 12.5f; setTextColor(MUTED); setPadding(0, dp(12), 0, dp(5))
    }
    private fun boxBg() = GradientDrawable().apply {
        cornerRadius = dp(12).toFloat(); setColor(0xFF121216.toInt()); setStroke(dp(1), 0x33FFFFFF)
    }
    private fun pill(text: String, onClick: () -> Unit) = Button(this).apply {
        this.text = text; textSize = 15f; isAllCaps = false
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        stateListAnimator = null; setTextColor(0xFF101013.toInt())
        background = GradientDrawable().apply { cornerRadius = dp(13).toFloat(); setColor(0xFF34C759.toInt()) }
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(50))
    }
    private fun outline(text: String, onClick: () -> Unit) = Button(this).apply {
        this.text = text; textSize = 15f; isAllCaps = false
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        stateListAnimator = null; setTextColor(TEXT)
        background = GradientDrawable().apply {
            cornerRadius = dp(13).toFloat(); setColor(0xFF26262C.toInt()); setStroke(dp(1), 0x33FFFFFF)
        }
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(50)).apply { topMargin = dp(10) }
    }
}
