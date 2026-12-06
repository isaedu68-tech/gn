package com.example.dataguard

import android.Manifest
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable

data class AppItem(
    val pkg: String,
    val label: String,
    val icon: Drawable?,
    val risk: Int,
    val riskPerms: List<String>,   // nhãn tiếng Việt các quyền nhạy cảm đang được cấp
    val hasInternet: Boolean,
    val system: Boolean,
)

object AppScan {

    // quyền nhạy cảm -> (điểm, nhãn)
    private val SENSITIVE: List<Triple<String, Int, String>> = listOf(
        Triple(Manifest.permission.CAMERA, 3, "Camera"),
        Triple(Manifest.permission.RECORD_AUDIO, 3, "Micro"),
        Triple(Manifest.permission.ACCESS_FINE_LOCATION, 2, "Vị trí chính xác"),
        Triple(Manifest.permission.ACCESS_COARSE_LOCATION, 1, "Vị trí"),
        Triple("android.permission.ACCESS_BACKGROUND_LOCATION", 3, "Vị trí nền"),
        Triple(Manifest.permission.READ_CONTACTS, 2, "Danh bạ"),
        Triple(Manifest.permission.READ_SMS, 3, "Đọc tin nhắn"),
        Triple(Manifest.permission.RECEIVE_SMS, 3, "Nhận tin nhắn"),
        Triple(Manifest.permission.READ_CALL_LOG, 2, "Nhật ký cuộc gọi"),
        Triple(Manifest.permission.READ_PHONE_STATE, 1, "Thông tin điện thoại"),
        Triple(Manifest.permission.READ_CALENDAR, 1, "Lịch"),
        Triple(Manifest.permission.READ_EXTERNAL_STORAGE, 1, "Bộ nhớ"),
        Triple("android.permission.BODY_SENSORS", 1, "Cảm biến cơ thể"),
        Triple(Manifest.permission.SYSTEM_ALERT_WINDOW, 1, "Hiện đè lên app khác"),
    )

    fun scan(ctx: Context, includeSystem: Boolean): List<AppItem> {
        val pm = ctx.packageManager
        val mine = ctx.packageName
        val pkgs: List<PackageInfo> = try {
            pm.getInstalledPackages(PackageManager.GET_PERMISSIONS)
        } catch (_: Exception) { emptyList() }

        val out = ArrayList<AppItem>()
        for (pi in pkgs) {
            val ai = pi.applicationInfo ?: continue
            if (pi.packageName == mine) continue
            val isSystem = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            if (isSystem && !includeSystem) continue

            val req = pi.requestedPermissions
            val flags = pi.requestedPermissionsFlags
            var risk = 0
            val perms = ArrayList<String>()
            var internet = false
            if (req != null) {
                for (i in req.indices) {
                    val granted = flags != null && i < flags.size &&
                        (flags[i] and PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0
                    val name = req[i]
                    if (name == Manifest.permission.INTERNET) internet = true
                    if (!granted) continue
                    SENSITIVE.firstOrNull { it.first == name }?.let {
                        risk += it.second
                        if (!perms.contains(it.third)) perms.add(it.third)
                    }
                }
            }
            if (internet && perms.isNotEmpty()) risk += 1  // vừa truy cập dữ liệu nhạy cảm vừa ra mạng

            out.add(AppItem(
                pkg = pi.packageName,
                label = runCatching { pm.getApplicationLabel(ai).toString() }.getOrDefault(pi.packageName),
                icon = runCatching { pm.getApplicationIcon(ai) }.getOrNull(),
                risk = risk,
                riskPerms = perms,
                hasInternet = internet,
                system = isSystem,
            ))
        }
        return out.sortedWith(compareByDescending<AppItem> { it.risk }.thenBy { it.label.lowercase() })
    }

    fun riskLabel(risk: Int): String = when {
        risk >= 6 -> "Cao"
        risk >= 3 -> "Trung bình"
        risk >= 1 -> "Thấp"
        else -> "Tối thiểu"
    }

    fun riskColor(risk: Int): Int = when {
        risk >= 6 -> C.DANGER
        risk >= 3 -> C.WARN
        else -> C.ACCENT
    }
}
