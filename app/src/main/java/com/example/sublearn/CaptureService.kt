package com.example.sublearn

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

class CaptureService : Service() {

    companion object {
        const val ACTION_START = "start"
        const val ACTION_STOP = "stop"
        const val EXTRA_CODE = "code"
        const val EXTRA_DATA = "data"
        const val EXTRA_W = "w"; const val EXTRA_H = "h"; const val EXTRA_DPI = "dpi"
        private const val CH = "capture"; private const val NID = 1; private const val TAG = "CaptureSvc"
        @Volatile var active = false; private set
        var onChanged: (() -> Unit)? = null
    }

    private lateinit var store: Store
    private var projection: MediaProjection? = null
    private var reader: ImageReader? = null
    private var vdisplay: VirtualDisplay? = null
    private val main = Handler(Looper.getMainLooper())
    private var recognizer: TextRecognizer? = null
    private var w = 720; private var h = 1280; private var dpi = 320
    private var busy = false
    private var lastLine = ""
    private var saved = 0

    // overlay
    private var badge: TextView? = null

    private val tick = object : Runnable {
        override fun run() {
            grabAndOcr()
            main.postDelayed(this, 2200)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) { stopAll(); return START_NOT_STICKY }
        if (active) return START_STICKY
        store = Store(this)
        recognizer = recognizerFor(store.srcLang)
        startForeground(NID, notif(),
            if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION else 0)
        try {
            val code = intent!!.getIntExtra(EXTRA_CODE, Activity.RESULT_CANCELED)
            @Suppress("DEPRECATION")
            val data: Intent = intent.getParcelableExtra(EXTRA_DATA)!!
            w = intent.getIntExtra(EXTRA_W, w); h = intent.getIntExtra(EXTRA_H, h); dpi = intent.getIntExtra(EXTRA_DPI, dpi)
            val mpm = getSystemService(MediaProjectionManager::class.java)
            val mp = mpm.getMediaProjection(code, data) ?: throw IllegalStateException("no projection")
            projection = mp
            mp.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() { main.post { stopAll() } }
            }, main)
            reader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2)
            vdisplay = mp.createVirtualDisplay("SubLearn", w, h, dpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader!!.surface, null, null)
            showBadge()
            active = true; onChanged?.invoke()
            main.postDelayed(tick, 1500)
        } catch (e: Exception) {
            Log.e(TAG, "start", e); stopAll()
        }
        return START_STICKY
    }

    private fun grabAndOcr() {
        if (busy) return
        val img = try { reader?.acquireLatestImage() } catch (_: Exception) { null } ?: return
        try {
            val plane = img.planes[0]
            val buffer = plane.buffer
            val pixelStride = plane.pixelStride
            val rowStride = plane.rowStride
            val rowPadding = rowStride - pixelStride * w
            val bmpW = w + if (pixelStride > 0) rowPadding / pixelStride else 0
            val full = Bitmap.createBitmap(bmpW.coerceAtLeast(w), h, Bitmap.Config.ARGB_8888)
            full.copyPixelsFromBuffer(buffer)
            img.close()
            val top = (h * 0.55).toInt()
            val sub = Bitmap.createBitmap(full, 0, top, w, h - top)
            val rec = recognizer ?: run { busy = false; return }
            busy = true
            rec.process(InputImage.fromBitmap(sub, 0))
                .addOnSuccessListener { vt -> onText(vt.textBlocks.flatMap { it.lines }.map { it.text }) }
                .addOnFailureListener { busy = false }
                .addOnCompleteListener { busy = false }
        } catch (e: Exception) {
            try { img.close() } catch (_: Exception) {}
            busy = false
        }
    }

    private fun onText(lines: List<String>) {
        val best = lines.map { it.trim() }.filter { it.length >= 4 }.maxByOrNull { it.length } ?: return
        val norm = best.lowercase()
        if (norm == lastLine || (lastLine.isNotEmpty() && (norm.contains(lastLine) || lastLine.contains(norm)))) return
        lastLine = norm
        store.addLine(best, "")
        val index = store.lines().size - 1
        saved++; updateBadge(); onChanged?.invoke()
        Translator.translate(best, store.srcLang, store.tgtLang) { tr ->
            store.setLineTrans(index, tr ?: "[chưa dịch được – chạm để thử lại]")
            onChanged?.invoke()
        }
    }

    // ---- overlay badge ----
    private fun showBadge() {
        val dp = resources.displayMetrics.density
        val tv = TextView(this).apply {
            text = "CC 0 · Dừng"
            setTextColor(Color.WHITE); textSize = 13f
            setPadding((14 * dp).toInt(), (8 * dp).toInt(), (14 * dp).toInt(), (8 * dp).toInt())
            background = GradientDrawable().apply { cornerRadius = 24 * dp; setColor(0xCC000000.toInt()) }
            setOnClickListener { stopAll() }
        }
        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            type, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.END; x = (16 * dp).toInt(); y = (40 * dp).toInt() }
        badge = tv
        try { (getSystemService(Context.WINDOW_SERVICE) as WindowManager).addView(tv, lp) } catch (_: Exception) {}
    }

    private fun updateBadge() { main.post { badge?.text = "CC $saved · Dừng" } }

    private fun stopAll() {
        main.removeCallbacks(tick)
        badge?.let { b -> try { (getSystemService(Context.WINDOW_SERVICE) as WindowManager).removeView(b) } catch (_: Exception) {} }
        badge = null
        try { vdisplay?.release() } catch (_: Exception) {}
        try { reader?.close() } catch (_: Exception) {}
        try { projection?.stop() } catch (_: Exception) {}
        vdisplay = null; reader = null; projection = null
        active = false; onChanged?.invoke()
        stopForeground(STOP_FOREGROUND_REMOVE); stopSelf()
    }

    private fun notif(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH, "Bắt phụ đề", NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(this, 0,
            Intent(this, CaptureService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val open = PendingIntent.getActivity(this, 1, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return Notification.Builder(this, CH)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("Đang bắt phụ đề")
            .setContentText("Chạm để mở app · nút nổi để dừng")
            .setContentIntent(open).setOngoing(true)
            .addAction(Notification.Action.Builder(null, "Dừng", stop).build())
            .build()
    }

    override fun onDestroy() {
        main.removeCallbacks(tick)
        try { recognizer?.close() } catch (_: Exception) {}
        super.onDestroy()
    }

    private fun recognizerFor(lang: String): TextRecognizer = when (lang) {
        "zh" -> TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
        "ja" -> TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
        "ko" -> TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
        "hi", "mr", "ne" -> TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
        else -> TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }
}
