package com.example.fitcoach

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Lưu toàn bộ dữ liệu người dùng trên máy (SharedPreferences + JSON). Offline-first. */
class Store(ctx: Context) {
    private val p = ctx.getSharedPreferences("fitcoach", Context.MODE_PRIVATE)
    private val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    fun today(): String = dayFmt.format(Date())

    // ----- Hồ sơ -----
    var hasProfile: Boolean get() = p.getBoolean("hasProfile", false); set(v) = p.edit().putBoolean("hasProfile", v).apply()
    var name: String get() = p.getString("name", "") ?: ""; set(v) = p.edit().putString("name", v).apply()
    var isMale: Boolean get() = p.getBoolean("male", true); set(v) = p.edit().putBoolean("male", v).apply()
    var age: Int get() = p.getInt("age", 28); set(v) = p.edit().putInt("age", v).apply()
    var heightCm: Float get() = p.getFloat("height", 168f); set(v) = p.edit().putFloat("height", v).apply()
    var startWeight: Float get() = p.getFloat("startW", 70f); set(v) = p.edit().putFloat("startW", v).apply()
    var targetWeight: Float get() = p.getFloat("targetW", 63f); set(v) = p.edit().putFloat("targetW", v).apply()
    var activity: Int get() = p.getInt("activity", 2); set(v) = p.edit().putInt("activity", v).apply()  // 1..4
    var level: Int get() = p.getInt("level", 0); set(v) = p.edit().putInt("level", v).apply()           // 0 beginner
    var waterGoal: Int get() = p.getInt("waterGoal", 8); set(v) = p.edit().putInt("waterGoal", v).apply()

    // Thiên về bài tập tĩnh (isometric)
    var isoMode: Boolean get() = p.getBoolean("isoMode", false); set(v) = p.edit().putBoolean("isoMode", v).apply()

    // Kế hoạch
    var planStart: String get() = p.getString("planStart", today()) ?: today(); set(v) = p.edit().putString("planStart", v).apply()

    // Nhắc giờ tập
    var reminderOn: Boolean get() = p.getBoolean("remOn", false); set(v) = p.edit().putBoolean("remOn", v).apply()
    var reminderHour: Int get() = p.getInt("remH", 18); set(v) = p.edit().putInt("remH", v).apply()
    var reminderMin: Int get() = p.getInt("remM", 0); set(v) = p.edit().putInt("remM", v).apply()

    fun resetAll() = p.edit().clear().apply()

    /** Số ngày kể từ khi bắt đầu kế hoạch (ngày đầu = 1). */
    fun planDay(): Int {
        return try {
            val s = dayFmt.parse(planStart) ?: return 1
            val diff = (Date().time - s.time) / (1000L * 60 * 60 * 24)
            (diff + 1).toInt().coerceAtLeast(1)
        } catch (_: Exception) { 1 }
    }

    // ----- Cân nặng (nhật ký) -----
    fun weights(): List<Pair<String, Float>> {
        val arr = JSONArray(p.getString("weights", "[]"))
        val out = ArrayList<Pair<String, Float>>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out.add(o.getString("d") to o.getDouble("w").toFloat())
        }
        return out
    }

    fun latestWeight(): Float = weights().lastOrNull()?.second ?: startWeight

    fun addWeight(w: Float) {
        val arr = JSONArray(p.getString("weights", "[]"))
        val d = today()
        // thay thế nếu đã có bản ghi hôm nay
        var replaced = false
        for (i in 0 until arr.length()) {
            if (arr.getJSONObject(i).getString("d") == d) {
                arr.getJSONObject(i).put("w", w.toDouble()); replaced = true; break
            }
        }
        if (!replaced) arr.put(JSONObject().put("d", d).put("w", w.toDouble()))
        p.edit().putString("weights", arr.toString()).apply()
    }

    // ----- Nước (theo ngày) -----
    fun water(): Int = p.getInt("water_" + today(), 0)
    fun addWater(n: Int) = p.edit().putInt("water_" + today(), (water() + n).coerceAtLeast(0)).apply()

    // ----- Buổi tập đã hoàn thành -----
    fun completedDays(): Set<String> = p.getStringSet("done", emptySet()) ?: emptySet()
    fun markWorkoutDone() {
        val s = HashSet(completedDays()); s.add(today())
        p.edit().putStringSet("done", s).apply()
    }
    fun workoutDoneToday(): Boolean = completedDays().contains(today())

    fun streak(): Int {
        val done = completedDays()
        var count = 0
        val cal = java.util.Calendar.getInstance()
        // nếu hôm nay chưa tập, bắt đầu đếm từ hôm qua
        if (!done.contains(today())) cal.add(java.util.Calendar.DAY_OF_YEAR, -1)
        while (true) {
            val d = dayFmt.format(cal.time)
            if (done.contains(d)) { count++; cal.add(java.util.Calendar.DAY_OF_YEAR, -1) } else break
        }
        return count
    }
}
