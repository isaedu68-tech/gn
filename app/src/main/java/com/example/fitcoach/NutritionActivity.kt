package com.example.fitcoach

import android.app.Activity
import android.graphics.Typeface
import android.os.Bundle
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class NutritionActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = Store(this)
        val w = store.latestWeight()

        val scroll = ScrollView(this).apply { setBackgroundColor(C.BG); isFillViewport = true }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(26), dp(20), dp(28))
        }
        scroll.addView(root)

        root.addView(title("Ăn uống"))
        root.addView(TextView(this).apply {
            text = "Giảm cân bền vững là ăn đủ chất với mức năng lượng hợp lý — không nhịn đói cực đoan."
            textSize = 13f; setTextColor(C.MUTED); setPadding(0, dp(4), 0, dp(14)); setLineSpacing(dp(2).toFloat(), 1f)
        })

        // Mức năng lượng (khoảng, có sàn an toàn)
        val maint = Health.maintenanceKcal(store.isMale, w, store.heightCm, store.age, store.activity)
        val target = Health.targetKcal(store.isMale, w, store.heightCm, store.age, store.activity)
        val kcalCard = card()
        kcalCard.addView(label("MỨC NĂNG LƯỢNG GỢI Ý (tham khảo)"))
        kcalCard.addView(TextView(this).apply {
            text = "~$target kcal/ngày"
            textSize = 26f; setTextColor(C.ACCENT); typeface = Typeface.DEFAULT_BOLD; setPadding(0, dp(8), 0, 0)
        })
        kcalCard.addView(body("Để duy trì cân nặng bạn cần khoảng $maint kcal/ngày. Mức gợi ý để giảm cân là thâm hụt vừa phải (~500 kcal), đã có sàn an toàn để không ăn quá ít.", C.MUTED).apply {
            setPadding(0, dp(8), 0, 0)
        })
        root.addView(kcalCard, cardLP())

        // Phương pháp thâm hụt calo
        val def = card()
        def.addView(label("PHƯƠNG PHÁP THÂM HỤT CALO"))
        def.addView(body("Giảm mỡ xảy ra khi bạn nạp vào ÍT hơn mức cơ thể tiêu thụ. Cách áp dụng an toàn:", C.MUTED).apply {
            setPadding(0, dp(8), 0, dp(4))
        })
        listOf(
            "Biết mức duy trì (TDEE): ~$maint kcal/ngày với bạn hiện tại.",
            "Ăn thấp hơn khoảng 300–500 kcal/ngày → mục tiêu ~$target kcal.",
            "1 kg mỡ ≈ 7.700 kcal, nên thâm hụt ~500/ngày ≈ giảm ~0.5 kg/tuần.",
            "Không cắt sâu hơn: ăn quá ít gây mất cơ, mệt, dễ ăn bù.",
            "Ưu tiên đạm + rau để no lâu; theo dõi cân mỗi tuần để chỉnh."
        ).forEach { s ->
            def.addView(TextView(this).apply {
                text = "•  $s"; textSize = 13.5f; setTextColor(0xFFD7D7DD.toInt())
                setPadding(0, dp(6), 0, 0); setLineSpacing(dp(2).toFloat(), 1f)
            })
        }
        root.addView(def, cardLP())

        // Về giảm mỡ bụng (nói thật)
        val belly = card()
        belly.addView(label("VỀ GIẢM MỠ BỤNG"))
        belly.addView(body("Sự thật quan trọng: KHÔNG có cách giảm mỡ ở riêng một vùng. Gập bụng nhiều không làm tan mỡ bụng.", C.TEXT).apply {
            setPadding(0, dp(8), 0, dp(6))
        })
        belly.addView(body("Mỡ bụng giảm khi TỔNG mỡ cơ thể giảm — tức là nhờ thâm hụt calo đều đặn. Bài tập lõi (plank, side plank…) giúp bụng SĂN CHẮC và thắt eo trông gọn, cộng thêm ngủ đủ và giảm căng thẳng (cortisol cao làm tích mỡ bụng).", C.MUTED))
        root.addView(belly, cardLP())

        root.addView(sectionCard("ĐĨA ĂN CÂN BẰNG", listOf(
            "½ đĩa là rau củ và trái cây.",
            "¼ đĩa là đạm: thịt nạc, cá, trứng, đậu phụ, tôm.",
            "¼ đĩa là tinh bột tốt: gạo lứt, yến mạch, khoai, ngô.",
            "Thêm một ít chất béo tốt: dầu ô liu, bơ, các loại hạt."
        )))

        root.addView(sectionCard("THÓI QUEN GIÚP GIẢM CÂN", listOf(
            "Ăn chậm, nhai kỹ; dừng khi thấy no khoảng 80%.",
            "Ưu tiên đạm và rau trong mỗi bữa để no lâu.",
            "Hạn chế đồ chiên, nước ngọt, bánh kẹo, rượu bia.",
            "Ngủ đủ 7–8 tiếng — thiếu ngủ làm thèm ăn và khó giảm cân."
        )))

        root.addView(sectionCard("GỢI Ý GIỜ ĂN", listOf(
            "Sáng: đủ đạm + tinh bột tốt để có năng lượng.",
            "Trưa: bữa chính cân bằng theo 'đĩa ăn' ở trên.",
            "Tối: ăn nhẹ hơn, nhiều rau và đạm, ít tinh bột.",
            "Đói giữa buổi: trái cây, sữa chua không đường, hạt."
        )))

        // Nước
        val waterCard = card()
        waterCard.addView(label("NƯỚC"))
        waterCard.addView(body("Mục tiêu ~${store.waterGoal} ly (khoảng 2 lít) mỗi ngày. Uống một ly trước mỗi bữa giúp ăn vừa phải hơn. Ghi lại ở màn hình chính."))
        root.addView(waterCard, cardLP())

        // Khuyến cáo
        root.addView(TextView(this).apply {
            text = "Đây là hướng dẫn chung mang tính tham khảo. Nếu bạn có bệnh nền, đang mang thai, dùng thuốc, hoặc muốn giảm cân nhiều, hãy hỏi bác sĩ hoặc chuyên gia dinh dưỡng để có kế hoạch phù hợp và an toàn."
            textSize = 12f; setTextColor(C.FAINT); setPadding(dp(2), dp(18), dp(2), 0); setLineSpacing(dp(3).toFloat(), 1f)
        })

        setContentView(scroll)
    }

    private fun sectionCard(head: String, items: List<String>): LinearLayout {
        val c = card()
        c.addView(label(head))
        items.forEach { s ->
            c.addView(TextView(this).apply {
                text = "•  $s"; textSize = 14f; setTextColor(0xFFD7D7DD.toInt())
                setPadding(0, dp(8), 0, 0); setLineSpacing(dp(2).toFloat(), 1f)
            })
        }
        (c.layoutParams)
        c.layoutParams = cardLP()
        return c
    }
}
