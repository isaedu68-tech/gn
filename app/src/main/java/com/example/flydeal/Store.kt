package com.example.flydeal

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Lưu cấu hình và danh sách tuyến theo dõi trong SharedPreferences (trên máy, không chia sẻ). */
object Store {
    private const val PREF = "flydeal"

    fun sp(ctx: Context) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun token(ctx: Context): String = sp(ctx).getString("token", "") ?: ""
    fun marker(ctx: Context): String = sp(ctx).getString("marker", "") ?: ""
    fun currency(ctx: Context): String = sp(ctx).getString("currency", "vnd") ?: "vnd"

    fun saveConfig(ctx: Context, token: String, marker: String, currency: String) {
        sp(ctx).edit()
            .putString("token", token.trim())
            .putString("marker", marker.trim())
            .putString("currency", currency.trim().lowercase())
            .apply()
    }

    fun hasToken(ctx: Context): Boolean = token(ctx).isNotBlank()

    // ----- Tuyến theo dõi -----
    // Mỗi tuyến: {origin, destination, month, target, last}
    fun watches(ctx: Context): JSONArray {
        val raw = sp(ctx).getString("watches", "[]") ?: "[]"
        return try { JSONArray(raw) } catch (e: Exception) { JSONArray() }
    }

    fun saveWatches(ctx: Context, arr: JSONArray) {
        sp(ctx).edit().putString("watches", arr.toString()).apply()
    }

    fun addWatch(ctx: Context, origin: String, destination: String, month: String, target: Long) {
        val arr = watches(ctx)
        val o = JSONObject()
        o.put("origin", origin.uppercase())
        o.put("destination", destination.uppercase())
        o.put("month", month)
        o.put("target", target)
        o.put("last", 0L)
        arr.put(o)
        saveWatches(ctx, arr)
    }

    fun removeWatch(ctx: Context, index: Int) {
        val arr = watches(ctx)
        if (index < 0 || index >= arr.length()) return
        val out = JSONArray()
        for (i in 0 until arr.length()) if (i != index) out.put(arr.get(i))
        saveWatches(ctx, out)
    }
}
