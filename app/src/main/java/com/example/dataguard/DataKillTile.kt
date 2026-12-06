package com.example.dataguard

import android.app.PendingIntent
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/** Ô Cài đặt nhanh: một chạm để ngắt / mở lại toàn bộ dữ liệu. */
class DataKillTile : TileService() {

    override fun onStartListening() { updateTile() }

    override fun onClick() {
        val prefs = Prefs(this)
        if (prefs.killAll) {
            prefs.killAll = false
            Vpn.stop(this)
            updateTile()
            return
        }
        // Lần đầu cần cấp quyền VPN -> mở app để bấm đồng ý
        val prep = VpnService.prepare(this)
        if (prep != null) { openApp(); return }
        prefs.killAll = true
        Vpn.start(this)
        updateTile()
    }

    private fun updateTile() {
        val t: Tile = qsTile ?: return
        val on = Prefs(this).killAll
        t.state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        t.label = if (on) "Đã ngắt dữ liệu" else "Ngắt dữ liệu"
        t.updateTile()
    }

    private fun openApp() {
        val i = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            val pi = PendingIntent.getActivity(this, 0, i,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated")
            startActivityAndCollapse(i)
        }
    }
}
