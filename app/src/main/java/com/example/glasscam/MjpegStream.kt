package com.example.glasscam

import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Đọc luồng MJPEG (multipart JPEG) từ camera Wi-Fi (ESP32-CAM, IP cam…) và
 * tách từng khung ảnh JPEG (giữa marker FFD8 … FFD9).
 */
class MjpegStream(
    private val url: String,
    private val onFrame: (ByteArray) -> Unit,
    private val onError: (String) -> Unit,
) {
    @Volatile private var running = false
    private var thread: Thread? = null

    fun start() {
        running = true
        thread = Thread({ run() }, "mjpeg").also { it.start() }
    }

    fun stop() {
        running = false
        thread?.interrupt()
    }

    private fun run() {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 10000
                doInput = true
            }
            conn.connect()
            val input = BufferedInputStream(conn.inputStream, 1 shl 16)
            val buf = ByteArrayOutputStream(1 shl 16)
            var prev = -1
            var inFrame = false
            while (running) {
                val b = input.read()
                if (b < 0) break
                if (!inFrame) {
                    if (prev == 0xFF && b == 0xD8) {
                        inFrame = true; buf.reset(); buf.write(0xFF); buf.write(0xD8)
                    }
                } else {
                    buf.write(b)
                    if (prev == 0xFF && b == 0xD9) {
                        onFrame(buf.toByteArray()); inFrame = false
                    }
                }
                prev = b
            }
        } catch (e: Exception) {
            if (running) onError(e.message ?: "lỗi kết nối")
        } finally {
            try { conn?.disconnect() } catch (_: Exception) {}
        }
    }
}
