package com.example.fitcoach

/**
 * Kế hoạch 28 ngày: 5 ngày tập + 2 ngày nghỉ mỗi tuần, cường độ tăng dần theo tuần.
 * Sau 28 ngày thì duy trì ở mức Nâng cao.
 */
object Plan {
    const val LENGTH = 28

    private fun cycleDay(day: Int): Int = ((day - 1) % 7) + 1   // 1..7
    private fun week(day: Int): Int = if (day > LENGTH) 4 else ((day - 1) / 7) + 1  // 1..4

    fun isRest(day: Int): Boolean = cycleDay(day) == 4 || cycleDay(day) == 7

    fun levelFor(day: Int): Int = when (week(day)) {
        1 -> 0
        2 -> 1
        3 -> 1
        else -> 2
    }

    fun weekLabel(day: Int): String = "Tuần ${week(day)} · " + ExerciseData.levelNames[levelFor(day)]

    /** null nếu hôm nay là ngày nghỉ. */
    fun workout(day: Int): Workout? = workout(day, false)

    fun workout(day: Int, iso: Boolean): Workout? {
        if (isRest(day)) return null
        val lv = levelFor(day)
        return if (iso) ExerciseData.isoWorkoutFor(lv) else ExerciseData.workoutFor(lv)
    }
}
