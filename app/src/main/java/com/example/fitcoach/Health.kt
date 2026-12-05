package com.example.fitcoach

import kotlin.math.roundToInt

/**
 * Tính toán sức khỏe với mốc AN TOÀN làm mặc định:
 * - Tốc độ giảm khuyến nghị 0.5–0.75 kg/tuần (thâm hụt ~500 kcal/ngày).
 * - Không gợi ý ăn dưới ngưỡng sàn an toàn (~1500 nam / ~1200 nữ).
 * - Không đẩy mục tiêu xuống dưới BMI 18.5 (sẽ cảnh báo).
 * Đây là ước lượng tham khảo, không thay thế tư vấn của bác sĩ/chuyên gia.
 */
object Health {

    fun bmi(weightKg: Float, heightCm: Float): Float {
        val m = heightCm / 100f
        if (m <= 0f) return 0f
        return weightKg / (m * m)
    }

    fun bmiLabel(bmi: Float): String = when {
        bmi < 18.5f -> "Thiếu cân"
        bmi < 23f -> "Bình thường"
        bmi < 25f -> "Hơi thừa cân"
        bmi < 30f -> "Thừa cân"
        else -> "Béo phì"
    }

    /** Khoảng cân nặng khỏe mạnh theo BMI 18.5–23 (chuẩn châu Á). */
    fun healthyRange(heightCm: Float): Pair<Int, Int> {
        val m = heightCm / 100f
        return (18.5f * m * m).roundToInt() to (23f * m * m).roundToInt()
    }

    private fun bmr(male: Boolean, weightKg: Float, heightCm: Float, age: Int): Float {
        // Mifflin-St Jeor
        val base = 10 * weightKg + 6.25f * heightCm - 5 * age
        return if (male) base + 5 else base - 161
    }

    private fun activityFactor(level: Int): Float = when (level) {
        1 -> 1.2f   // ít vận động
        2 -> 1.375f // nhẹ
        3 -> 1.55f  // vừa
        else -> 1.725f // nhiều
    }

    fun maintenanceKcal(male: Boolean, weightKg: Float, heightCm: Float, age: Int, activity: Int): Int =
        (bmr(male, weightKg, heightCm, age) * activityFactor(activity)).roundToInt()

    /** Mục tiêu calo để giảm cân an toàn: thâm hụt ~500, nhưng không dưới sàn an toàn. */
    fun targetKcal(male: Boolean, weightKg: Float, heightCm: Float, age: Int, activity: Int): Int {
        val maint = maintenanceKcal(male, weightKg, heightCm, age, activity)
        val floor = if (male) 1500 else 1200
        return (maint - 500).coerceAtLeast(floor)
    }

    /** Số tuần dự kiến để về mục tiêu với tốc độ an toàn ~0.6 kg/tuần. */
    fun weeksToTarget(current: Float, target: Float): Int {
        val diff = (current - target).coerceAtLeast(0f)
        return Math.ceil((diff / 0.6f).toDouble()).toInt()
    }
}
