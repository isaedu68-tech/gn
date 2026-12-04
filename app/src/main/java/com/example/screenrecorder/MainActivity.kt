package com.example.screenrecorder

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    companion object {
        private const val REQ_PERMS = 1
        private const val REQ_CAPTURE = 2
        private const val REQ_CAM_PERMS = 3

        private val BG = 0xFF0E0E11.toInt()
        private val CARD = 0xFF1A1A1F.toInt()
        private val BTN_DARK = 0xFF26262C.toInt()
        private val TEXT = 0xFFF3F3F6.toInt()
        private val MUTED = 0xFF9B9BA4.toInt()
        private val FAINT = 0xFF6E6E77.toInt()
        private val ACCENT = 0xFFFFFFFF.toInt()
    }

    private lateinit var radioGroup: RadioGroup
    private lateinit var countdownGroup: RadioGroup
    private lateinit var button: Button
    private lateinit var status: TextView
    private lateinit var camFacingGroup: RadioGroup
    private lateinit var camMicGroup: RadioGroup
    private lateinit var camButton: Button
    private var askedOverlay = false

    private val modeIds = mapOf(
        AudioMode.NONE to 101,
        AudioMode.MIC to 102,
        AudioMode.INTERNAL to 103,
        AudioMode.BOTH to 104,
    )

    // id -> số giây đếm ngược
    private val countdownIds = mapOf(201 to 3, 202 to 5, 203 to 0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val scroll = ScrollView(this).apply {
            setBackgroundColor(BG)
            isFillViewport = true
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(30), dp(20), dp(30))
        }
        scroll.addView(root)

        // Tiêu đề
        root.addView(TextView(this).apply {
            text = "SRecord"
            textSize = 32f
            setTextColor(TEXT)
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            letterSpacing = 0.03f
        })
        root.addView(TextView(this).apply {
            text = "Ghi màn hình & camera"
            textSize = 13f
            setTextColor(MUTED)
            setPadding(0, dp(3), 0, dp(22))
        })

        // ---------------- Thẻ MÀN HÌNH ----------------
        val c1 = card()
        c1.addView(label("MÀN HÌNH"))
        c1.addView(sub("Nguồn âm thanh"))
        radioGroup = RadioGroup(this).apply {
            addView(radio(modeIds[AudioMode.INTERNAL]!!, "Âm thanh trong máy"))
            addView(radio(modeIds[AudioMode.MIC]!!, "Micro (giọng nói)"))
            addView(radio(modeIds[AudioMode.BOTH]!!, "Cả hai"))
            addView(radio(modeIds[AudioMode.NONE]!!, "Không âm thanh"))
            check(modeIds[AudioMode.INTERNAL]!!)
        }
        c1.addView(radioGroup)
        c1.addView(sub("Đếm ngược"))
        countdownGroup = RadioGroup(this).apply {
            orientation = RadioGroup.HORIZONTAL
            addView(radio(201, "3 giây"))
            addView(radio(202, "5 giây"))
            addView(radio(203, "Tắt"))
            check(201)
        }
        c1.addView(countdownGroup)
        button = pill("Bắt đầu quay") { onButton() }
        c1.addView(button, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(52)
        ).apply { topMargin = dp(16) })
        status = TextView(this).apply {
            textSize = 13f
            setTextColor(MUTED)
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, dp(12), 0, 0)
        }
        c1.addView(status)
        root.addView(c1, cardLP())

        // ---------------- Thẻ CAMERA ----------------
        val c2 = card()
        c2.addView(label("CAMERA"))
        c2.addView(sub("Màn hình tắt vẫn quay tiếp"))
        camFacingGroup = RadioGroup(this).apply {
            orientation = RadioGroup.HORIZONTAL
            addView(radio(301, "Sau"))
            addView(radio(302, "Trước"))
            check(301)
        }
        c2.addView(camFacingGroup)
        camMicGroup = RadioGroup(this).apply {
            orientation = RadioGroup.HORIZONTAL
            addView(radio(311, "Có tiếng"))
            addView(radio(312, "Không tiếng"))
            check(311)
        }
        c2.addView(camMicGroup)
        camButton = pill("Bắt đầu quay camera") { onCameraButton() }
        c2.addView(camButton, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(52)
        ).apply { topMargin = dp(16) })
        root.addView(c2, cardLP())

        // Ghi chú
        root.addView(TextView(this).apply {
            text = "Đang quay sẽ có một nút tròn trắng nổi trên màn hình — chạm để dừng, giữ để kéo đi chỗ khác.\n\n" +
                "Màn hình → Movies/ScreenRecorder\nCamera → Movies/CameraRecorder"
            textSize = 12f
            setTextColor(FAINT)
            setPadding(dp(4), dp(20), dp(4), 0)
            setLineSpacing(dp(3).toFloat(), 1f)
        })

        setContentView(scroll)
        RecorderService.onStateChanged = { runOnUiThread { refresh() } }
        CameraService.onStateChanged = { runOnUiThread { refresh() } }
    }

    // ---------- Thành phần giao diện tối giản ----------

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply {
            cornerRadius = dp(22).toFloat()
            setColor(CARD)
        }
        setPadding(dp(20), dp(18), dp(20), dp(20))
    }

    private fun cardLP() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = dp(16) }

    private fun label(t: String) = TextView(this).apply {
        text = t
        textSize = 12f
        setTextColor(MUTED)
        letterSpacing = 0.12f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    private fun sub(t: String) = TextView(this).apply {
        text = t
        textSize = 14f
        setTextColor(TEXT)
        setPadding(0, dp(14), 0, dp(2))
    }

    private fun radio(rid: Int, t: String) = RadioButton(this).apply {
        id = rid
        text = t
        textSize = 14f
        setTextColor(TEXT)
        buttonTintList = android.content.res.ColorStateList.valueOf(ACCENT)
    }

    private fun pill(text: String, onClick: () -> Unit) = Button(this).apply {
        this.text = text
        textSize = 15f
        isAllCaps = false
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        stateListAnimator = null
        setOnClickListener { onClick() }
    }

    /** primary = nút trắng đặc (bắt đầu); false = nút tối (đang quay/dừng). */
    private fun styleButton(btn: Button, primary: Boolean) {
        btn.background = GradientDrawable().apply {
            cornerRadius = dp(14).toFloat()
            setColor(if (primary) ACCENT else BTN_DARK)
            if (!primary) setStroke(dp(1), 0x33FFFFFF)
        }
        btn.setTextColor(if (primary) 0xFF101013.toInt() else TEXT)
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onDestroy() {
        RecorderService.onStateChanged = null
        CameraService.onStateChanged = null
        super.onDestroy()
    }

    private fun refresh() {
        val screenRec = RecorderService.isRecording
        val camRec = CameraService.isRecording
        button.text = if (screenRec) "Dừng" else "Bắt đầu quay"
        camButton.text = if (camRec) "Dừng" else "Bắt đầu quay camera"
        styleButton(button, primary = !screenRec)
        styleButton(camButton, primary = !camRec)

        // Mỗi lúc chỉ chạy một chế độ
        button.isEnabled = !camRec
        camButton.isEnabled = !screenRec
        button.alpha = if (camRec) 0.4f else 1f
        camButton.alpha = if (screenRec) 0.4f else 1f
        for (i in 0 until radioGroup.childCount) radioGroup.getChildAt(i).isEnabled = !screenRec && !camRec
        for (i in 0 until countdownGroup.childCount) countdownGroup.getChildAt(i).isEnabled = !screenRec && !camRec
        for (i in 0 until camFacingGroup.childCount) camFacingGroup.getChildAt(i).isEnabled = !screenRec && !camRec
        for (i in 0 until camMicGroup.childCount) camMicGroup.getChildAt(i).isEnabled = !screenRec && !camRec

        status.text = when {
            screenRec -> "Đang quay màn hình… (dừng bằng nút nổi hoặc thanh thông báo)"
            camRec -> "Đang quay camera… (dừng bằng nút nổi hoặc thanh thông báo)"
            CameraService.lastMessage != null -> CameraService.lastMessage
            RecorderService.lastMessage != null -> RecorderService.lastMessage
            else -> ""
        }
    }

    private fun selectedMode(): AudioMode =
        modeIds.entries.first { it.value == radioGroup.checkedRadioButtonId }.key

    private fun selectedCountdown(): Int =
        countdownIds[countdownGroup.checkedRadioButtonId] ?: 3

    private fun onButton() {
        if (RecorderService.isRecording) {
            startService(Intent(this, RecorderService::class.java).setAction(RecorderService.ACTION_STOP))
            return
        }
        val needed = mutableListOf<String>()
        if (selectedMode() != AudioMode.NONE) needed += Manifest.permission.RECORD_AUDIO
        if (Build.VERSION.SDK_INT >= 33) needed += Manifest.permission.POST_NOTIFICATIONS
        val missing = needed.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) requestPermissions(missing.toTypedArray(), REQ_PERMS)
        else ensureOverlayThenCapture()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        when (requestCode) {
            REQ_PERMS -> {
                if (selectedMode() != AudioMode.NONE &&
                    checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED
                ) {
                    Toast.makeText(this, "Cần quyền ghi âm để quay có âm thanh", Toast.LENGTH_LONG).show()
                    return
                }
                ensureOverlayThenCapture()
            }
            REQ_CAM_PERMS -> {
                if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                    Toast.makeText(this, "Cần quyền camera để quay", Toast.LENGTH_LONG).show()
                    return
                }
                ensureOverlayThenStartCamera()
            }
        }
    }

    // ---------------- Camera ----------------

    private fun camUseMic(): Boolean = camMicGroup.checkedRadioButtonId == 311

    private fun onCameraButton() {
        if (CameraService.isRecording) {
            startService(Intent(this, CameraService::class.java).setAction(CameraService.ACTION_STOP))
            return
        }
        val needed = mutableListOf(Manifest.permission.CAMERA)
        if (camUseMic()) needed += Manifest.permission.RECORD_AUDIO
        if (Build.VERSION.SDK_INT >= 33) needed += Manifest.permission.POST_NOTIFICATIONS
        val missing = needed.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) requestPermissions(missing.toTypedArray(), REQ_CAM_PERMS)
        else ensureOverlayThenStartCamera()
    }

    private fun ensureOverlayThenStartCamera() {
        val canOverlay = Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this)
        if (!canOverlay && !askedOverlay) {
            askedOverlay = true
            Toast.makeText(
                this,
                "Bật quyền “Hiển thị trên ứng dụng khác” để có nút dừng nổi, rồi bấm lại",
                Toast.LENGTH_LONG
            ).show()
            runCatching {
                startActivity(Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                ))
            }
            return
        }
        val intent = Intent(this, CameraService::class.java)
            .setAction(CameraService.ACTION_START)
            .putExtra(CameraService.EXTRA_FRONT, camFacingGroup.checkedRadioButtonId == 302)
            .putExtra(CameraService.EXTRA_MIC, camUseMic())
        startForegroundService(intent)
        Toast.makeText(this, "Đang quay camera — có thể tắt màn hình, video vẫn được quay", Toast.LENGTH_LONG).show()
        moveTaskToBack(true)
    }

    /** Nút nổi cần quyền "Hiển thị trên ứng dụng khác". Mở cài đặt lần đầu; nếu người dùng
     *  không bật thì vẫn cho quay (dừng bằng nút trên thanh thông báo). */
    private fun ensureOverlayThenCapture() {
        val canOverlay = Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this)
        if (!canOverlay && !askedOverlay) {
            askedOverlay = true
            Toast.makeText(
                this,
                "Bật quyền “Hiển thị trên ứng dụng khác” để có nút dừng nổi, rồi bấm Bắt đầu lại",
                Toast.LENGTH_LONG
            ).show()
            runCatching {
                startActivity(Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                ))
            }
            return
        }
        askCapture()
    }

    private fun askCapture() {
        val mpm = getSystemService(MediaProjectionManager::class.java)
        @Suppress("DEPRECATION")
        startActivityForResult(mpm.createScreenCaptureIntent(), REQ_CAPTURE)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_CAPTURE) return
        if (resultCode != RESULT_OK || data == null) {
            Toast.makeText(this, "Đã hủy quyền quay màn hình", Toast.LENGTH_SHORT).show()
            return
        }
        val (w, h, dpi) = screenSize()
        val intent = Intent(this, RecorderService::class.java)
            .setAction(RecorderService.ACTION_START)
            .putExtra(RecorderService.EXTRA_RESULT_CODE, resultCode)
            .putExtra(RecorderService.EXTRA_DATA, data)
            .putExtra(RecorderService.EXTRA_AUDIO_MODE, selectedMode().name)
            .putExtra(RecorderService.EXTRA_WIDTH, w)
            .putExtra(RecorderService.EXTRA_HEIGHT, h)
            .putExtra(RecorderService.EXTRA_DPI, dpi)
            .putExtra(RecorderService.EXTRA_COUNTDOWN, selectedCountdown())
        startForegroundService(intent)
        // Thu nhỏ app để bắt đầu quay màn hình khác
        moveTaskToBack(true)
    }

    private fun screenSize(): Triple<Int, Int, Int> {
        val dpi = resources.displayMetrics.densityDpi
        return if (Build.VERSION.SDK_INT >= 30) {
            val b = windowManager.maximumWindowMetrics.bounds
            Triple(b.width(), b.height(), dpi)
        } else {
            val m = DisplayMetrics()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealMetrics(m)
            Triple(m.widthPixels, m.heightPixels, dpi)
        }
    }
}
