package com.example.fitcoach

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

/** Mở video hướng dẫn thật cho một động tác (ưu tiên app YouTube, nếu không thì trình duyệt). */
object VideoLink {
    fun open(ctx: Context, ex: Exercise) {
        val q = ex.name.substringBefore("(").trim() + " hướng dẫn tập đúng cách"
        // Thử mở trong app YouTube với truy vấn tìm kiếm
        try {
            val yt = Intent(Intent.ACTION_SEARCH).apply {
                setPackage("com.google.android.youtube")
                putExtra("query", q)
            }
            if (yt.resolveActivity(ctx.packageManager) != null) { ctx.startActivity(yt); return }
        } catch (_: Exception) {}
        // Dự phòng: mở trang kết quả YouTube trên trình duyệt
        try {
            val url = "https://www.youtube.com/results?search_query=" + Uri.encode(q)
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            Toast.makeText(ctx, "Không mở được video", Toast.LENGTH_SHORT).show()
        }
    }
}
