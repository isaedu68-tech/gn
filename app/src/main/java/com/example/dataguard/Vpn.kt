package com.example.dataguard

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.VpnService

/** Khởi động/áp dụng/tắt tường lửa; xin phép VPN khi cần. */
object Vpn {
    const val REQ_PREPARE = 9001

    /** @return true nếu đã bắt đầu; false nếu cần xin phép (đã mở hộp thoại qua act). */
    fun applyOrPrepare(act: Activity): Boolean {
        val intent = VpnService.prepare(act)
        return if (intent != null) {
            act.startActivityForResult(intent, REQ_PREPARE); false
        } else { start(act); true }
    }

    fun start(ctx: Context) {
        ctx.startService(Intent(ctx, BlockerVpnService::class.java).setAction(BlockerVpnService.ACTION_START))
    }

    fun stop(ctx: Context) {
        ctx.startService(Intent(ctx, BlockerVpnService::class.java).setAction(BlockerVpnService.ACTION_STOP))
    }

    /** Gọi lại sau khi danh sách chặn thay đổi để áp dụng ngay (nếu đang bật). */
    fun reapply(ctx: Context) {
        if (BlockerVpnService.active || Prefs(ctx).killAll || Prefs(ctx).blockedCount() > 0) start(ctx)
    }
}
