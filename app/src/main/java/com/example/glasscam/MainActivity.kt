package com.example.glasscam

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var urlField: EditText
    private lateinit var image: ImageView
    private lateinit var status: TextView
    private lateinit var connectBtn: Button
    private lateinit var recBtn: Button

    private var stream: MjpegStream? = null
    private val main = Handler(Looper.getMainLooper())

    @Volatile private var lastJpeg: ByteArray? = null
    @Volatile private var recording = false
    private var encoder: Mp4Encoder? = null
    private var pfd: ParcelFileDescriptor? = null
    private var videoUri: android.net.Uri? = null
    private var recStartMs = 0L

    private val DEFAULT_URL = "http://192.168.4.1/stream"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(C.BG) }

        // Thanh địa chỉ camera
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(C.BAR); setPadding(dp(10), dp(8), dp(10), dp(8))
        }
        urlField = EditText(this).apply {
            setText(DEFAULT_URL); setTextColor(C.TEXT); setHintTextColor(C.MUTED); textSize = 13f
            setSingleLine(true); inputType = InputType.TYPE_TEXT_VARIATION_URI
            background = GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(C.FIELD) }
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        bar.addView(urlField)
        connectBtn = pill("Kết nối", C.ACCENT, C.DARKTEXT) { toggleConnect() }
        bar.addView(connectBtn)
        root.addView(bar)

        // Khung hình trực tiếp
        image = ImageView(this).apply {
            setBackgroundColor(0xFF000000.toInt())
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        root.addView(image)

        status = TextView(this).apply {
            text = "Nhập địa chỉ camera rồi bấm Kết nối"
            textSize = 13f; setTextColor(C.MUTED); gravity = Gravity.CENTER
            setPadding(dp(12), dp(8), dp(12), dp(8)); setBackgroundColor(C.BAR)
        }
        root.addView(status)

        // Nút chụp / quay
        val ctrl = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; setBackgroundColor(C.BAR)
            setPadding(dp(12), dp(8), dp(12), dp(14)); gravity = Gravity.CENTER
        }
        ctrl.addView(pill("📷  Chụp ảnh", C.FIELD, C.TEXT) { snapshot() }.apply {
            (layoutParams as LinearLayout.LayoutParams).apply { width = 0; weight = 1f }
        })
        recBtn = pill("⏺  Quay", C.DANGER, C.TEXT) { toggleRecord() }.apply {
            (layoutParams as LinearLayout.LayoutParams).apply { width = 0; weight = 1f }
        }
        ctrl.addView(recBtn)
        root.addView(ctrl)

        setContentView(root)
    }

    private var netCb: ConnectivityManager.NetworkCallback? = null

    private fun toggleConnect() {
        if (stream != null) { disconnect(); return }
        val url = urlField.text.toString().trim().ifEmpty { DEFAULT_URL }
        status.text = "Đang bám Wi-Fi của kính…"
        connectBtn.text = "Ngắt"
        bindWifiThen {
            status.text = "Đang kết nối tới $url…"
            stream = MjpegStream(url, ::onFrame, ::onError).also { it.start() }
        }
    }

    /** Buộc kết nối đi qua Wi-Fi (kể cả Wi-Fi không có Internet như của ESP32-CAM). */
    private fun bindWifiThen(then: () -> Unit) {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val req = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        var done = false
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                try { cm.bindProcessToNetwork(network) } catch (_: Exception) {}
                if (!done) { done = true; main.post { then() } }
            }
            override fun onUnavailable() {
                if (!done) { done = true; main.post { then() } }
            }
        }
        netCb = cb
        try { cm.requestNetwork(req, cb, 8000) } catch (_: Exception) { main.post { then() } }
    }

    private fun disconnect() {
        if (recording) toggleRecord()
        stream?.stop(); stream = null
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        try { cm.bindProcessToNetwork(null) } catch (_: Exception) {}
        netCb?.let { try { cm.unregisterNetworkCallback(it) } catch (_: Exception) {} }
        netCb = null
        connectBtn.text = "Kết nối"
        main.post { status.text = "Đã ngắt kết nối" }
    }

    private fun onFrame(jpeg: ByteArray) {
        lastJpeg = jpeg
        val bmp = try { BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size) } catch (_: Exception) { null } ?: return
        if (recording) {
            try {
                if (encoder == null) startEncoder(bmp.width, bmp.height)
                encoder?.encode(bmp)
            } catch (_: Exception) {}
        }
        main.post {
            image.setImageBitmap(bmp)
            if (!recording && stream != null) status.text = "Đang xem trực tiếp · ${bmp.width}×${bmp.height}"
        }
    }

    private fun onError(msg: String) {
        main.post {
            status.text = "Lỗi: $msg. Kiểm tra bạn đã nối Wi-Fi của kính và địa chỉ đúng."
            connectBtn.text = "Kết nối"
        }
        stream = null
    }

    private fun snapshot() {
        val data = lastJpeg
        if (data == null) { toast("Chưa có hình để chụp"); return }
        try {
            val name = "GlassCam_" + stamp() + ".jpg"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/GlassCam")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return
            contentResolver.openOutputStream(uri)?.use { it.write(data) }
            contentResolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
            toast("Đã lưu ảnh vào Pictures/GlassCam")
        } catch (e: Exception) { toast("Không lưu được ảnh: ${e.message}") }
    }

    private fun toggleRecord() {
        if (!recording) {
            if (stream == null) { toast("Hãy kết nối camera trước"); return }
            try {
                val name = "GlassCam_" + stamp() + ".mp4"
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, name)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/GlassCam")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                videoUri = contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                pfd = videoUri?.let { contentResolver.openFileDescriptor(it, "rw") }
                if (pfd == null) { toast("Không tạo được file video"); return }
                recording = true
                recStartMs = System.currentTimeMillis()
                recBtn.text = "⏹  Dừng"
                main.post(recTick)
            } catch (e: Exception) { toast("Không quay được: ${e.message}") }
        } else {
            recording = false
            main.removeCallbacks(recTick)
            recBtn.text = "⏺  Quay"
            val ok = try { encoder?.stop() ?: false } catch (_: Exception) { false }
            encoder = null
            try { pfd?.close() } catch (_: Exception) {}
            pfd = null
            videoUri?.let { uri ->
                try {
                    if (ok) contentResolver.update(uri, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
                    else contentResolver.delete(uri, null, null)
                } catch (_: Exception) {}
            }
            videoUri = null
            status.text = if (ok) "Đã lưu video vào Movies/GlassCam" else "Video quá ngắn hoặc lỗi"
        }
    }

    private fun startEncoder(w: Int, h: Int) {
        val fd = pfd?.fileDescriptor ?: return
        encoder = Mp4Encoder(w, h, fd)
    }

    private val recTick = object : Runnable {
        override fun run() {
            if (!recording) return
            val s = (System.currentTimeMillis() - recStartMs) / 1000
            status.text = "● ĐANG QUAY  ${"%02d:%02d".format(s / 60, s % 60)}"
            main.postDelayed(this, 1000)
        }
    }

    private fun stamp() = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    private fun pill(text: String, bg: Int, fg: Int, onClick: () -> Unit): Button = Button(this).apply {
        this.text = text; textSize = 14f; isAllCaps = false
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        stateListAnimator = null; setTextColor(fg)
        background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(bg) }
        setPadding(dp(16), dp(6), dp(16), dp(6))
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(48))
            .apply { marginStart = dp(8) }
    }

    override fun onDestroy() {
        disconnect()
        super.onDestroy()
    }
}
