package com.example.screenrecorder

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.util.DisplayMetrics
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    companion object {
        private const val REQ_PERMS = 1
        private const val REQ_CAPTURE = 2
    }

    private lateinit var radioGroup: RadioGroup
    private lateinit var button: Button
    private lateinit var status: TextView

    private val modeIds = mapOf(
        AudioMode.NONE to 101,
        AudioMode.MIC to 102,
        AudioMode.INTERNAL to 103,
        AudioMode.BOTH to 104,
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (24 * resources.displayMetrics.density).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        root.addView(TextView(this).apply {
            text = "Nguồn âm thanh"
            textSize = 18f
            setTextColor(Color.BLACK)
        })

        radioGroup = RadioGroup(this).apply {
            addView(RadioButton(context).apply { id = modeIds[AudioMode.INTERNAL]!!; text = "Âm thanh trong máy (game, video…)" })
            addView(RadioButton(context).apply { id = modeIds[AudioMode.MIC]!!; text = "Micro (giọng nói)" })
            addView(RadioButton(context).apply { id = modeIds[AudioMode.BOTH]!!; text = "Cả hai: trong máy + micro" })
            addView(RadioButton(context).apply { id = modeIds[AudioMode.NONE]!!; text = "Không có âm thanh" })
            check(modeIds[AudioMode.INTERNAL]!!)
        }
        root.addView(radioGroup)

        button = Button(this).apply {
            textSize = 18f
            setOnClickListener { onButton() }
        }
        root.addView(button, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = pad })

        status = TextView(this).apply {
            textSize = 14f
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, pad / 2, 0, 0)
        }
        root.addView(status)

        root.addView(TextView(this).apply {
            text = "\nVideo được lưu vào thư viện: Movies/ScreenRecorder.\n" +
                "Lưu ý: một số app (Netflix, ngân hàng…) chặn thu âm thanh/hình ảnh, khi đó sẽ bị im lặng hoặc màn hình đen."
            textSize = 13f
            setTextColor(Color.DKGRAY)
        })

        setContentView(root)
        RecorderService.onStateChanged = { runOnUiThread { refresh() } }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onDestroy() {
        RecorderService.onStateChanged = null
        super.onDestroy()
    }

    private fun refresh() {
        val rec = RecorderService.isRecording
        button.text = if (rec) "■  DỪNG QUAY" else "●  BẮT ĐẦU QUAY"
        for (i in 0 until radioGroup.childCount) radioGroup.getChildAt(i).isEnabled = !rec
        status.text = when {
            rec -> "Đang quay… (có thể dừng từ thanh thông báo)"
            RecorderService.lastMessage != null -> RecorderService.lastMessage
            else -> ""
        }
    }

    private fun selectedMode(): AudioMode =
        modeIds.entries.first { it.value == radioGroup.checkedRadioButtonId }.key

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
        else askCapture()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQ_PERMS) return
        if (selectedMode() != AudioMode.NONE &&
            checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED
        ) {
            Toast.makeText(this, "Cần quyền ghi âm để quay có âm thanh", Toast.LENGTH_LONG).show()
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
