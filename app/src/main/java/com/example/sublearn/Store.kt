package com.example.sublearn

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class Store(ctx: Context) {
    private val p = ctx.applicationContext.getSharedPreferences("sublearn", Context.MODE_PRIVATE)

    var srcLang: String get() = p.getString("src", "en") ?: "en"; set(v) = p.edit().putString("src", v).apply()
    var tgtLang: String get() = p.getString("tgt", "vi") ?: "vi"; set(v) = p.edit().putString("tgt", v).apply()

    // Hiển thị
    var textSize: Int get() = p.getInt("tsize", 16); set(v) = p.edit().putInt("tsize", v).apply()
    var textColor: Int get() = p.getInt("tcolor", 0xFFF3F3F6.toInt()); set(v) = p.edit().putInt("tcolor", v).apply()
    var fontKind: String get() = p.getString("font", "sans") ?: "sans"; set(v) = p.edit().putString("font", v).apply()

    private fun read(key: String): MutableList<Pair<String, String>> {
        val arr = JSONArray(p.getString(key, "[]"))
        val out = ArrayList<Pair<String, String>>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out.add(o.optString("t") to o.optString("r"))
        }
        return out
    }

    private fun write(key: String, list: List<Pair<String, String>>) {
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("t", it.first).put("r", it.second)) }
        p.edit().putString(key, arr.toString()).apply()
    }

    fun lines() = read("lines")
    fun vocab() = read("vocab")

    fun addLine(text: String, trans: String) {
        val l = read("lines")
        l.add(text to trans)
        if (l.size > 500) l.removeAt(0)
        write("lines", l)
    }

    fun setLineTrans(index: Int, trans: String) {
        val l = read("lines")
        if (index in l.indices) { l[index] = l[index].first to trans; write("lines", l) }
    }

    fun updateTransWhere(text: String, trans: String) {
        val l = read("lines"); var ch = false
        for (i in l.indices) if (l[i].first == text) { l[i] = l[i].first to trans; ch = true }
        if (ch) write("lines", l)
    }

    fun addVocab(word: String, trans: String) {
        val v = read("vocab")
        if (v.none { it.first.equals(word, true) }) { v.add(word to trans); write("vocab", v) }
    }

    fun clearLines() = p.edit().remove("lines").apply()
    fun clearVocab() = p.edit().remove("vocab").apply()
}
