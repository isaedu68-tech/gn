package com.example.screenrecorder

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import android.widget.Toast
import androidx.camera.core.CameraSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Quay video từ camera, chạy bằng foreground service nên tiếp tục quay khi màn hình tắt
 * hoặc khi chuyển sang app khác. KHÔNG ẩn: luôn có thông báo "đang quay" + chấm báo camera
 * của hệ thống. Dùng cho camera trông nhà, ghi buổi học, quay vlog của chính mình.
 */
class CameraService : LifecycleService() {

    companion object {
        const val ACTION_START = "cam_start"
        const val ACTION_STOP = "cam_stop"
        const val EXTRA_FRONT = "front"
        const val EXTRA_MIC = "mic"

        private const val CHANNEL = "camera_recording"
        private const val NOTIF_ID = 2
        private const val TAG = "CameraService"

        @Volatile var isRecording = false
            private set
        @Volatile var lastMessage: String? = null
            private set
        var onStateChanged: (() -> Unit)? = null
    }

    private var videoCapture: VideoCapture<Recorder>? = null
    private var recording: Recording? = null
    private var provider: ProcessCameraProvider? = null
    private val main = Handler(Looper.getMainLooper())
    private val overlay by lazy { OverlayController(this) }
    private var startedAtMs = 0L
    private val ticker = object : Runnable {
        override fun run() {
            if (!isRecording) return
            overlay.setElapsed((System.currentTimeMillis() - startedAtMs) / 1000)
            main.postDelayed(this, 1000)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_START -> if (!isRecording) start(intent)
            ACTION_STOP -> stopRecording("Đã lưu video vào Movies/CameraRecorder")
        }
        return START_NOT_STICKY
    }

    private fun start(intent: Intent) {
        val useMic = intent.getBooleanExtra(EXTRA_MIC, true)
        val front = intent.getBooleanExtra(EXTRA_FRONT, false)

        var fgType = ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
        if (useMic) fgType = fgType or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        startForeground(NOTIF_ID, buildNotification(), fgType)

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            != PackageManager.PERMISSION_GRANTED) {
            fail("Chưa có quyền camera")
            return
        }

        overlay.show(onStop = { main.post { stopRecording("Đã lưu video vào Movies/CameraRecorder") } })

        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            try {
                val cp = future.get()
                provider = cp
                val recorder = Recorder.Builder()
                    .setQualitySelector(
                        QualitySelector.fromOrderedList(
                            listOf(Quality.FHD, Quality.HD, Quality.SD),
                            FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)
                        )
                    )
                    .build()
                val vc = VideoCapture.withOutput(recorder)
                videoCapture = vc
                val selector = if (front) CameraSelector.DEFAULT_FRONT_CAMERA
                else CameraSelector.DEFAULT_BACK_CAMERA
                cp.unbindAll()
                cp.bindToLifecycle(this, selector, vc)
                beginRecording(vc, useMic)
            } catch (e: Exception) {
                Log.e(TAG, "camera init", e)
                fail("Lỗi camera: ${e.message}")
            }
        }, ContextCompat.getMainExecutor(this))
    }

    @SuppressLint("MissingPermission")
    private fun beginRecording(vc: VideoCapture<Recorder>, useMic: Boolean) {
        val name = "Camera_" +
            SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + ".mp4"
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/CameraRecorder")
        }
        val opts = MediaStoreOutputOptions
            .Builder(contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
            .setContentValues(values)
            .build()

        val micGranted = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

        val pending = vc.output.prepareRecording(this, opts).apply {
            if (useMic && micGranted) withAudioEnabled()
        }
        recording = pending.start(ContextCompat.getMainExecutor(this)) { event ->
            when (event) {
                is VideoRecordEvent.Start -> {
                    isRecording = true
                    lastMessage = null
                    startedAtMs = System.currentTimeMillis()
                    overlay.setCountdown(0)
                    main.postDelayed(ticker, 1000)
                    onStateChanged?.invoke()
                }
                is VideoRecordEvent.Finalize -> {
                    if (event.hasError()) {
                        Log.e(TAG, "record error ${event.error}")
                        lastMessage = "Quay lỗi (mã ${event.error})"
                    }
                    finishCleanup()
                }
            }
        }
    }

    private fun stopRecording(okMsg: String) {
        val r = recording
        if (r == null) { finishCleanup(); return }
        lastMessage = okMsg
        try { r.stop() } catch (e: Exception) { Log.e(TAG, "stop", e) }
        recording = null
        // Finalize callback sẽ gọi finishCleanup()
    }

    private fun fail(msg: String) {
        lastMessage = msg
        toast(msg)
        finishCleanup()
    }

    private fun finishCleanup() {
        main.removeCallbacks(ticker)
        overlay.hide()
        try { recording?.stop() } catch (_: Exception) {}
        recording = null
        try { provider?.unbindAll() } catch (_: Exception) {}
        videoCapture = null
        val wasRecording = isRecording
        isRecording = false
        onStateChanged?.invoke()
        if (wasRecording && lastMessage != null) toast(lastMessage!!)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun buildNotification(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Đang quay camera", NotificationManager.IMPORTANCE_LOW)
        )
        val stopPi = PendingIntent.getService(
            this, 0,
            Intent(this, CameraService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val openPi = PendingIntent.getActivity(
            this, 1, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_rec)
            .setContentTitle("Đang quay camera")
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
        main.removeCallbacks(ticker)
        overlay.hide()
        try { recording?.stop() } catch (_: Exception) {}
        try { provider?.unbindAll() } catch (_: Exception) {}
        super.onDestroy()
    }
}
