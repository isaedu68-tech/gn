package com.example.dataguard

import android.content.Context

/** Lưu danh sách app bị chặn mạng và trạng thái chặn toàn bộ. */
class Prefs(ctx: Context) {
    private val p = ctx.applicationContext.getSharedPreferences("dataguard", Context.MODE_PRIVATE)

    var killAll: Boolean
        get() = p.getBoolean("killAll", false)
        set(v) = p.edit().putBoolean("killAll", v).apply()

    fun blocked(): MutableSet<String> =
        HashSet(p.getStringSet("blocked", emptySet()) ?: emptySet())

    fun isBlocked(pkg: String) = blocked().contains(pkg)

    fun setBlocked(pkg: String, block: Boolean) {
        val s = blocked()
        if (block) s.add(pkg) else s.remove(pkg)
        p.edit().putStringSet("blocked", s).apply()
    }

    fun blockedCount() = blocked().size
}
