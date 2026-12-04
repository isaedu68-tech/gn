package com.example.screenrecorder

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.util.Log
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class RecorderService : Service() {

    companion object {
        const val ACTION_START = "start"
        const val ACTION_STOP = "stop"
        const val EXTRA_RESULT_CODE = "code"
        const val EXTRA_DATA = "data"
        const val EXTRA_AUDIO_MODE = "audio"
        const val EXTRA_WIDTH = "w"
        const val EXTRA_HEIGHT = "h"
        const val EXTRA_DPI = "dpi"
        const val EXTRA_COUNTDOWN = "countdown"

        private const val CHANNEL = "recording"
        private const val NOTIF_ID = 1
        private const val TAG = "RecorderService"

        @Volatile var isRecording = false
            private set
        @Volatile var lastMessage: String? = null
            private set
        var onStateChanged: (() -> Unit)? = null
    }

    private var projection: MediaProjection? = null
    private var recorder: ScreenRecorder? = null
    private var pfd: ParcelFileDescriptor? = null
    private var videoUri: Uri? = null
    private val main = Handler(Looper.getMainLooper())
    private val overlay by lazy { OverlayController(this) }
    private var startedAtMs = 0L
    private var starting = false
    private val ticker = object : Runnable {
        override fun run() {
            if (!isRecording) return
            overlay.setElapsed((System.currentTimeMillis() - startedAtMs) / 1000)
            main.postDelayed(this, 1000)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) return START_NOT_STICKY
        when (intent.action) {
            ACTION_START -> if (!isRecording && !starting) start(intent)
            ACTION_STOP -> stopRecording()
        }
        return START_NOT_STICKY
    }

    private fun start(intent: Intent) {
        val mode = AudioMode.valueOf(intent.getStringExtra(EXTRA_AUDIO_MODE) ?: AudioMode.NONE.name)

        // Bắt buộc gọi startForeground TRƯỚC khi lấy MediaProjection (Android 10+/14)
        var fgType = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
        if (mode.usesMic) fgType = fgType or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        startForeground(NOTIF_ID, buildNotification(), fgType)

        // Nút nổi + đếm ngược để người dùng kịp thoát khỏi app trước khi quay
        starting = true
        overlay.show(onStop = { main.post { stopRecording() } })
        val countdown = intent.getIntExtra(EXTRA_COUNTDOWN, 3).coerceIn(0, 10)
        scheduleCountdown(countdown) { beginRecording(intent, mode) }
    }

    private fun scheduleCountdown(n: Int, onDone: () -> Unit) {
        if (n <= 0) { overlay.setCountdown(0); onDone(); return }
        overlay.setCountdown(n)
        main.postDelayed({ scheduleCountdown(n - 1, onDone) }, 1000)
    }

    private fun beginRecording(intent: Intent, mode: AudioMode) {
        starting = false
        try {
            val code = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
            @Suppress("DEPRECATION")
            val data: Intent = intent.getParcelableExtra(EXTRA_DATA)!!
            val mpm = getSystemService(MediaProjectionManager::class.java)
            val mp = mpm.getMediaProjection(code, data)
                ?: throw IllegalStateException("Không lấy được quyền quay màn hình")
            projection = mp
            mp.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    main.post { stopRecording() }
                }
            }, main)

            val name = "ScreenRecord_" +
                SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + ".mp4"
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, name)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/ScreenRecorder")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val uri = contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Không tạo được file video")
            videoUri = uri
            val fd = contentResolver.openFileDescriptor(uri, "rw")
                ?: throw IllegalStateException("Không mở được file video")
            pfd = fd

            recorder = ScreenRecorder(
                projection = mp,
                width = intent.getIntExtra(EXTRA_WIDTH, 1080),
                height = intent.getIntExtra(EXTRA_HEIGHT, 1920),
                dpi = intent.getIntExtra(EXTRA_DPI, 320),
                audioMode = mode,
                output = fd.fileDescriptor,
            ).also { it.start() }

            isRecording = true
            lastMessage = null
            startedAtMs = System.currentTimeMillis()
            overlay.setCountdown(0)
            main.postDelayed(ticker, 1000)
            onStateChanged?.invoke()
        } catch (e: Exception) {
            Log.e(TAG, "start failed", e)
            lastMessage = "Lỗi: ${e.message}"
            toast(lastMessage!!)
            cleanup(success = false)
        }
    }

    private fun stopRecording() {
        // Bấm dừng khi vẫn đang đếm ngược (chưa quay) -> huỷ hẳn
        if (starting && recorder == null) {
            starting = false
            main.removeCallbacksAndMessages(null)
            lastMessage = "Đã huỷ"
            cleanup(success = false)
            return
        }
        if (!isRecording && recorder == null) {
            cleanup(success = false)
            return
        }
        val ok = try {
            recorder?.stop() ?: false
        } catch (e: Exception) {
            Log.e(TAG, "stop failed", e)
            false
        }
        cleanup(success = ok)
        lastMessage = if (ok) "Đã lưu video vào Movies/ScreenRecorder" else "Quay thất bại hoặc quá ngắn"
        toast(lastMessage!!)
    }

    private fun cleanup(success: Boolean) {
        starting = false
        main.removeCallbacks(ticker)
        overlay.hide()
        recorder = null
        try { pfd?.close() } catch (_: Exception) {}
        pfd = null
        videoUri?.let { uri ->
            try {
                if (success) {
                    contentResolver.update(uri, ContentValues().apply {
                        put(MediaStore.Video.Media.IS_PENDING, 0)
                    }, null, null)
                } else {
                    contentResolver.delete(uri, null, null)
                }
            } catch (e: Exception) { Log.e(TAG, "media store", e) }
        }
        videoUri = null
        try { projection?.stop() } catch (_: Exception) {}
        projection = null
        isRecording = false
        onStateChanged?.invoke()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun buildNotification(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Đang quay màn hình", NotificationManager.IMPORTANCE_LOW)
        )
        val stopPi = PendingIntent.getService(
            this, 0,
            Intent(this, RecorderService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val openPi = PendingIntent.getActivity(
            this, 1, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_rec)
            .setContentTitle("Đang quay màn hình")
            .setContentText("Chạm “Dừng” để kết thúc và lưu video")
            .setContentIntent(openPi)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, "■ Dừng", stopPi).build())
            .build()
    }

    private fun toast(msg: String) = main.post {
        Toast.makeText(applicationContext, msg, Toast.LENGTH_LONG).show()
    }

    override fun onDestroy() {
        if (recorder != null) {
            try { recorder?.stop() } catch (_: Exception) {}
            cleanup(success = true)
        } else {
            // Bị huỷ khi đang đếm ngược: dọn nút nổi để không bị kẹt trên màn hình
            main.removeCallbacks(ticker)
            overlay.hide()
        }
        super.onDestroy()
    }
}
