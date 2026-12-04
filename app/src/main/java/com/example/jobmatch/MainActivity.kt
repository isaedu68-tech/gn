package com.example.jobmatch

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import java.util.concurrent.Executors

class MainActivity : Activity() {

    companion object {
        private const val REQ_PICK = 10
        private val BG = 0xFF0E0E11.toInt()
        private val CARD = 0xFF1A1A1F.toInt()
        private val TEXT = 0xFFF3F3F6.toInt()
        private val MUTED = 0xFF9B9BA4.toInt()
        private val ACCENT = 0xFF34C759.toInt()
        private val CHIP = 0xFF26262C.toInt()
    }

    private val io = Executors.newSingleThreadExecutor()

    private lateinit var nameInput: EditText
    private lateinit var cvInput: EditText
    private lateinit var affidInput: EditText
    private lateinit var skillsBox: TextView
    private lateinit var status: TextView
    private lateinit var results: LinearLayout

    private var cvKeywords: List<String> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PDFBoxResourceLoader.init(applicationContext)

        val scroll = ScrollView(this).apply { setBackgroundColor(BG); isFillViewport = true }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(28), dp(20), dp(28))
        }
        scroll.addView(root)

        root.addView(TextView(this).apply {
            text = "JobFit"
            textSize = 32f; setTextColor(TEXT)
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
        })
        root.addView(TextView(this).apply {
            text = "Đưa CV vào → gợi ý việc phù hợp → soạn sẵn đơn"
            textSize = 13f; setTextColor(MUTED); setPadding(0, dp(3), 0, dp(20))
        })

        val card = card()
        card.addView(sub("Tên của bạn (để ghi vào đơn)"))
        nameInput = EditText(this).apply {
            hint = "Nguyễn Văn A"
            setText("")
            setTextColor(TEXT); setHintTextColor(MUTED); textSize = 15f
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
            background = lineBg()
            setPadding(0, dp(8), 0, dp(8))
        }
        card.addView(nameInput)

        card.addView(sub("CV"))
        card.addView(pill("Chọn file CV (PDF / TXT)") { pickCv() })
        card.addView(TextView(this).apply {
            text = "hoặc dán nội dung CV vào ô dưới"
            textSize = 12.5f; setTextColor(MUTED); setPadding(0, dp(10), 0, dp(6))
        })
        cvInput = EditText(this).apply {
            hint = "Dán nội dung CV tại đây…"
            setTextColor(TEXT); setHintTextColor(MUTED); textSize = 14f
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 4; maxLines = 8; gravity = Gravity.TOP
            background = boxBg(); setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        card.addView(cvInput, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        card.addView(pill("Phân tích CV") { analyze() }.also {
            (it.layoutParams as? LinearLayout.LayoutParams)?.topMargin = dp(14)
        })
        skillsBox = TextView(this).apply {
            textSize = 13f; setTextColor(ACCENT); setPadding(0, dp(12), 0, 0)
            visibility = View.GONE
        }
        card.addView(skillsBox)
        root.addView(card, cardLP())

        // Nguồn việc Việt Nam (tuỳ chọn, cần affiliate ID miễn phí của Careerjet)
        val vnCard = card()
        vnCard.addView(sub("Nguồn việc Việt Nam (tuỳ chọn)"))
        affidInput = EditText(this).apply {
            hint = "Careerjet affiliate ID"
            setTextColor(TEXT); setHintTextColor(MUTED); textSize = 15f
            inputType = InputType.TYPE_CLASS_TEXT
            background = boxBg(); setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        vnCard.addView(affidInput, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        vnCard.addView(TextView(this).apply {
            text = "Lấy ID miễn phí tại careerjet.com/partners rồi dán vào đây để có thêm việc ở Việt Nam. Bỏ trống thì chỉ hiện việc remote/quốc tế."
            textSize = 12f; setTextColor(MUTED); setPadding(0, dp(8), 0, 0)
            setLineSpacing(dp(2).toFloat(), 1f)
        })
        root.addView(vnCard, cardLP())

        // Khôi phục affiliate ID đã lưu
        affidInput.setText(getSharedPreferences("jobfit", MODE_PRIVATE).getString("affid", "") ?: "")

        root.addView(pill("Tìm việc phù hợp") { search() }.also {
            (it.layoutParams as? LinearLayout.LayoutParams)?.let { lp -> lp.topMargin = dp(16); lp.height = dp(52) }
        })

        status = TextView(this).apply {
            textSize = 13f; setTextColor(MUTED); gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, dp(14), 0, 0)
        }
        root.addView(status)

        results = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(results)

        setContentView(scroll)
    }

    private fun pickCv() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("application/pdf", "text/plain"))
        }
        startActivityForResult(intent, REQ_PICK)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_PICK || resultCode != RESULT_OK) return
        val uri: Uri = data?.data ?: return
        status.text = "Đang đọc CV…"
        io.execute {
            val text = try { CvParser.readText(this, uri) } catch (e: Exception) { "" }
            runOnUiThread {
                if (text.isBlank()) {
                    status.text = "Không đọc được file. Thử dán nội dung CV vào ô."
                } else {
                    cvInput.setText(text)
                    status.text = ""
                    analyze()
                }
            }
        }
    }

    private fun analyze() {
        val cv = cvInput.text.toString()
        if (cv.isBlank()) { toast("Hãy chọn file CV hoặc dán nội dung CV"); return }
        cvKeywords = Matcher.extractKeywords(cv)
        if (cvKeywords.isEmpty()) {
            skillsBox.visibility = View.GONE
            toast("Chưa nhận ra kỹ năng nào — CV có thể quá ngắn")
            return
        }
        skillsBox.visibility = View.VISIBLE
        skillsBox.text = "Kỹ năng nhận ra: " + cvKeywords.take(15).joinToString(" · ")
    }

    private fun search() {
        if (cvKeywords.isEmpty()) analyze()
        if (cvKeywords.isEmpty()) return
        val affid = affidInput.text.toString().trim()
        getSharedPreferences("jobfit", MODE_PRIVATE).edit().putString("affid", affid).apply()
        results.removeAllViews()
        status.text = "Đang tải việc làm…"
        io.execute {
            val jobs = JobRepository.fetchAll(cvKeywords, affid) { msg -> runOnUiThread { status.text = msg } }
            val ranked = Matcher.rank(cvKeywords, jobs).take(40)
            runOnUiThread {
                status.text = if (ranked.isEmpty())
                    "Không tìm thấy việc khớp (hoặc không có mạng). Thử lại sau."
                else "Tìm thấy ${ranked.size} việc phù hợp (từ ${jobs.size} tin)."
                ranked.forEach { results.addView(resultRow(it)) }
            }
        }
    }

    private fun resultRow(m: Match): View {
        val row = card().apply {
            (layoutParams)
            isClickable = true
            setOnClickListener { openDetail(m) }
        }
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        top.addView(TextView(this).apply {
            text = m.job.title
            textSize = 16f; setTextColor(TEXT); typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        top.addView(TextView(this).apply {
            text = "${m.score}%"
            textSize = 15f; setTextColor(ACCENT); typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(8), 0, 0, 0)
        })
        row.addView(top)
        row.addView(TextView(this).apply {
            text = listOf(m.job.company, m.job.location, m.job.source)
                .filter { it.isNotBlank() }.joinToString(" · ")
            textSize = 13f; setTextColor(MUTED); setPadding(0, dp(3), 0, 0)
        })
        if (m.matchedSkills.isNotEmpty()) row.addView(TextView(this).apply {
            text = "Khớp: " + m.matchedSkills.take(6).joinToString(", ")
            textSize = 12.5f; setTextColor(0xFF7FD79A.toInt()); setPadding(0, dp(6), 0, 0)
        })
        val lp = cardLP(); lp.topMargin = dp(10); row.layoutParams = lp
        return row
    }

    private fun openDetail(m: Match) {
        startActivity(Intent(this, JobDetailActivity::class.java).apply {
            putExtra("name", nameInput.text.toString())
            putExtra("title", m.job.title)
            putExtra("company", m.job.company)
            putExtra("location", m.job.location)
            putExtra("source", m.job.source)
            putExtra("url", m.job.url)
            putExtra("desc", m.job.description)
            putExtra("skills", m.matchedSkills.joinToString(","))
        })
    }

    // ---------- UI helpers ----------
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply { cornerRadius = dp(18).toFloat(); setColor(CARD) }
        setPadding(dp(18), dp(16), dp(18), dp(18))
    }
    private fun cardLP() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = dp(16) }

    private fun sub(t: String) = TextView(this).apply {
        text = t; textSize = 13f; setTextColor(MUTED); setPadding(0, dp(12), 0, dp(6))
    }
    private fun pill(text: String, onClick: () -> Unit) = Button(this).apply {
        this.text = text; textSize = 15f; isAllCaps = false
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        stateListAnimator = null
        setTextColor(0xFF101013.toInt())
        background = GradientDrawable().apply { cornerRadius = dp(13).toFloat(); setColor(0xFFFFFFFF.toInt()) }
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(48)).apply { topMargin = dp(8) }
    }
    private fun boxBg() = GradientDrawable().apply {
        cornerRadius = dp(12).toFloat(); setColor(0xFF121216.toInt()); setStroke(dp(1), 0x33FFFFFF)
    }
    private fun lineBg() = GradientDrawable().apply {
        setColor(0x00000000); setStroke(dp(1), 0x33FFFFFF)
    }
}
