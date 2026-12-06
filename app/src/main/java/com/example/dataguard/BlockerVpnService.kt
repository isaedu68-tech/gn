package com.example.dataguard

import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor
import android.util.Log
import java.io.FileInputStream

/**
 * Tường lửa không cần root: tạo một VPN cục bộ và cho các app bị chặn đi qua VPN,
 * rồi KHÔNG chuyển tiếp gói nào -> lưu lượng của chúng bị bỏ -> mất mạng.
 * Các app khác được cho đi thẳng (addDisallowedApplication) nên không ảnh hưởng.
 * Không gửi dữ liệu đi đâu cả — chỉ chặn.
 */
class BlockerVpnService : VpnService() {

    companion object {
        const val ACTION_START = "start"
        const val ACTION_STOP = "stop"
        private const val TAG = "BlockerVpn"
        @Volatile var active = false
            private set
        var onStateChanged: (() -> Unit)? = null
    }

    private var iface: ParcelFileDescriptor? = null
    private var worker: Thread? = null
    @Volatile private var running = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> { stopVpn(); return START_NOT_STICKY }
            else -> startVpn()
        }
        return START_STICKY
    }

    private fun startVpn() {
        val prefs = Prefs(this)
        val blocked = prefs.blocked()
        val killAll = prefs.killAll
        if (!killAll && blocked.isEmpty()) { stopVpn(); return }

        teardown()
        try {
            val b = Builder()
                .setSession("DataGuard")
                .setBlocking(true)
                .addAddress("10.111.222.2", 32)
                .addRoute("0.0.0.0", 0)
            try { b.addAddress("fd00:1:2:3::2", 64); b.addRoute("::", 0) } catch (_: Exception) {}

            if (killAll) {
                // chặn tất cả: mọi app đi qua VPN rồi bị bỏ; trừ chính app này
                try { b.addDisallowedApplication(packageName) } catch (_: Exception) {}
            } else {
                // chỉ các app bị chặn đi qua VPN (rồi bị bỏ)
                var added = 0
                for (pkg in blocked) {
                    if (pkg == packageName) continue
                    try { b.addAllowedApplication(pkg); added++ } catch (_: Exception) {}
                }
                if (added == 0) { stopVpn(); return }
            }

            iface = b.establish()
            if (iface == null) { stopVpn(); return }
            running = true
            active = true
            onStateChanged?.invoke()
            worker = Thread({ drain() }, "vpn-drain").also { it.start() }
        } catch (e: Exception) {
            Log.e(TAG, "startVpn", e)
            stopVpn()
        }
    }

    /** Đọc và bỏ mọi gói từ các app bị chặn (không chuyển tiếp = chặn). */
    private fun drain() {
        val fd = iface?.fileDescriptor ?: return
        val input = FileInputStream(fd)
        val buf = ByteArray(32767)
        try {
            while (running) {
                val n = input.read(buf)
                if (n < 0) break
                // bỏ qua, không làm gì -> gói bị chặn
            }
        } catch (_: Exception) {
            // iface đóng -> thoát
        }
    }

    private fun stopVpn() {
        teardown()
        active = false
        onStateChanged?.invoke()
        stopSelf()
    }

    private fun teardown() {
        running = false
        try { iface?.close() } catch (_: Exception) {}
        iface = null
        worker = null
    }

    override fun onRevoke() {
        stopVpn()
        super.onRevoke()
    }

    override fun onDestroy() {
        teardown()
        active = false
        super.onDestroy()
    }
}
