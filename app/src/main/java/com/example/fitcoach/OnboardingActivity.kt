package com.example.fitcoach

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class OnboardingActivity : Activity() {

    private lateinit var nameI: EditText
    private lateinit var ageI: EditText
    private lateinit var heightI: EditText
    private lateinit var weightI: EditText
    private lateinit var targetI: EditText
    private lateinit var sexG: RadioGroup
    private lateinit var actG: RadioGroup

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = Store(this)
        if (store.hasProfile) { goMain(); return }

        val scroll = ScrollView(this).apply { setBackgroundColor(C.BG); isFillViewport = true }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(30), dp(20), dp(30))
        }
        scroll.addView(root)

        root.addView(title("Chào mừng 👋"))
        root.addView(TextView(this).apply {
            text = "Cho mình vài thông tin để lập kế hoạch giảm cân an toàn cho bạn."
            textSize = 13f; setTextColor(C.MUTED); setPadding(0, dp(4), 0, dp(16))
        })

        val card = card()
        nameI = field(card, "Tên của bạn", InputType.TYPE_CLASS_TEXT, "")
        card.addView(label2("Giới tính"))
        sexG = RadioGroup(this).apply {
            orientation = RadioGroup.HORIZONTAL
            addView(radio(1, "Nam")); addView(radio(2, "Nữ")); check(1)
        }
        card.addView(sexG)
        ageI = field(card, "Tuổi", InputType.TYPE_CLASS_NUMBER, "28")
        heightI = field(card, "Chiều cao (cm)", InputType.TYPE_CLASS_NUMBER, "168")
        weightI = field(card, "Cân nặng hiện tại (kg)", InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL, "70")
        targetI = field(card, "Cân nặng mục tiêu (kg)", InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL, "63")
        root.addView(card, cardLP())

        val card2 = card()
        card2.addView(label2("Mức vận động hằng ngày"))
        actG = RadioGroup(this).apply {
            addView(radio(1, "Ít vận động (ngồi nhiều)"))
            addView(radio(2, "Nhẹ (đi lại chút ít)"))
            addView(radio(3, "Vừa (vận động thường xuyên)"))
            addView(radio(4, "Nhiều (lao động/tập nặng)"))
            check(2)
        }
        card2.addView(actG)
        root.addView(card2, cardLP())

        root.addView(primaryBtn("Bắt đầu") { save(store) }.apply {
            (layoutParams as LinearLayout.LayoutParams).topMargin = dp(18)
        })
        root.addView(TextView(this).apply {
            text = "Thông tin chỉ lưu trên máy bạn. Các con số là ước lượng tham khảo, không thay thế tư vấn bác sĩ/chuyên gia dinh dưỡng."
            textSize = 11.5f; setTextColor(C.FAINT); setPadding(dp(2), dp(14), dp(2), 0)
            setLineSpacing(dp(2).toFloat(), 1f)
        })

        setContentView(scroll)
    }

    private fun save(store: Store) {
        val h = heightI.text.toString().toFloatOrNull()
        val w = weightI.text.toString().toFloatOrNull()
        val t = targetI.text.toString().toFloatOrNull()
        val a = ageI.text.toString().toIntOrNull()
        if (h == null || w == null || t == null || a == null || h < 100 || w < 25 || t < 25) {
            Toast.makeText(this, "Hãy nhập đủ và đúng các số", Toast.LENGTH_LONG).show(); return
        }
        val targetBmi = Health.bmi(t, h)
        if (targetBmi < 18.5f) {
            Toast.makeText(this,
                "Mục tiêu ${t}kg ứng với BMI ${"%.1f".format(targetBmi)} là thiếu cân. " +
                "Hãy chọn mục tiêu trong vùng khỏe mạnh.", Toast.LENGTH_LONG).show()
            return
        }
        store.name = nameI.text.toString()
        store.isMale = sexG.checkedRadioButtonId == 1
        store.age = a
        store.heightCm = h
        store.startWeight = w
        store.targetWeight = t
        store.activity = actG.checkedRadioButtonId
        store.addWeight(w)
        store.hasProfile = true
        goMain()
    }

    private fun goMain() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    // helpers
    private fun field(parent: LinearLayout, hintText: String, type: Int, default: String): EditText {
        parent.addView(label2(hintText))
        val e = EditText(this).apply {
            inputType = type; setText(default)
            setTextColor(C.TEXT); setHintTextColor(C.MUTED); textSize = 15f
            background = boxBg(); setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        parent.addView(e, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        return e
    }
    private fun label2(t: String) = TextView(this).apply {
        text = t; textSize = 13f; setTextColor(C.MUTED); setPadding(0, dp(12), 0, dp(5))
    }
    private fun radio(id0: Int, t: String) = RadioButton(this).apply {
        id = id0; text = t; textSize = 14f; setTextColor(C.TEXT)
        buttonTintList = android.content.res.ColorStateList.valueOf(C.ACCENT)
    }
    private fun boxBg() = android.graphics.drawable.GradientDrawable().apply {
        cornerRadius = dp(12).toFloat(); setColor(0xFF121216.toInt()); setStroke(dp(1), 0x33FFFFFF)
    }
}
