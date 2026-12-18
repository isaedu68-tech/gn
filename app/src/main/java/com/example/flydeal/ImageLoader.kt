package com.example.flydeal

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.widget.ImageView
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

/** Tải ảnh (logo hãng bay, ảnh khách sạn) theo URL, có cache trong bộ nhớ. */
object ImageLoader {
    private val cache = ConcurrentHashMap<String, Bitmap>()

    fun load(url: String, into: ImageView) {
        if (url.isBlank()) return
        cache[url]?.let { into.setImageBitmap(it); return }
        into.setTag(url)
        Thread {
            try {
                val c = URL(url).openConnection() as HttpURLConnection
                c.connectTimeout = 12000
                c.readTimeout = 15000
                c.instanceFollowRedirects = true
                c.connect()
                if (c.responseCode in 200..299) {
                    val bmp = BitmapFactory.decodeStream(c.inputStream)
                    c.disconnect()
                    if (bmp != null) {
                        cache[url] = bmp
                        into.post { if (into.tag == url) into.setImageBitmap(bmp) }
                    }
                } else c.disconnect()
            } catch (_: Exception) {}
        }.start()
    }
}
