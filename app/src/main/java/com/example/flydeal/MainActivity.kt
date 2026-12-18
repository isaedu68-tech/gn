package com.example.flydeal

import android.Manifest
import android.app.Activity
import android.app.DatePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import com.example.flydeal.Ui.badge
import com.example.flydeal.Ui.card
import com.example.flydeal.Ui.dp
import com.example.flydeal.Ui.field
import com.example.flydeal.Ui.primaryButton
import com.example.flydeal.Ui.rounded
import com.example.flydeal.Ui.text
import com.example.flydeal.Ui.vgap

class MainActivity : Activity() {

    private lateinit var content: FrameLayout
    private lateinit var nav: LinearLayout
    private var current = 0

    // Trạng thái tìm kiếm dùng chung
    private var sOrigin = "SGN"
    private var sDest = "BKK"
    private var sMonth = ymNow()
    private var sCity = "Bangkok"
    private var sOneWay = true

    private val money = NumberFormat.getInstance(Locale("vi", "VN"))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(Theme.BG)

        content = FrameLayout(this)
        root.addView(content, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))

        nav = buildNav()
        root.addView(nav, LinearLayout.LayoutParams(MATCH_PARENT, dp(64)))

        setContentView(root)
        showScreen(0)

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        if (Store.hasToken(this)) PriceMonitorService.ensureRunning(this)
    }

    // ------------------------------------------------- Nav
    private fun buildNav(): LinearLayout {
        val bar = LinearLayout(this)
        bar.orientation = LinearLayout.HORIZONTAL
        bar.setBackgroundColor(Color.WHITE)
        bar.gravity = Gravity.CENTER
        val labels = listOf("Trang chủ", "Vé", "Khách sạn", "Báo deal", "Cài đặt")
        labels.forEachIndexed { i, label ->
            val item = LinearLayout(this)
            item.orientation = LinearLayout.VERTICAL
            item.gravity = Gravity.CENTER
            val dot = View(this)
            dot.background = rounded(Theme.BLUE, dp(5).toFloat())
            item.addView(dot, LinearLayout.LayoutParams(dp(8), dp(8)))
            val t = text(label, 11f, Theme.FAINT)
            t.setPadding(0, dp(5), 0, 0)
            item.addView(t)
            item.setOnClickListener { showScreen(i) }
            item.tag = Pair(dot, t)
            bar.addView(item, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        }
        return bar
    }

    private fun refreshNav() {
        for (i in 0 until nav.childCount) {
            val item = nav.getChildAt(i)
            @Suppress("UNCHECKED_CAST")
            val pair = item.tag as Pair<View, TextView>
            val dot = pair.first
            val t = pair.second
            val active = i == current
            dot.background = rounded(if (active) Theme.BLUE else Color.TRANSPARENT, dp(5).toFloat())
            t.setTextColor(if (active) Theme.BLUE else Theme.FAINT)
            t.setTypeface(Typeface.DEFAULT, if (active) Typeface.BOLD else Typeface.NORMAL)
        }
    }

    private fun showScreen(i: Int) {
        current = i
        content.removeAllViews()
        val v = when (i) {
            0 -> homeScreen()
            1 -> flightsScreen()
            2 -> hotelsScreen()
            3 -> alertsScreen()
            else -> settingsScreen()
        }
        content.addView(v, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        refreshNav()
    }

    // ------------------------------------------------- Shared pieces
    private fun header(title: String, subtitle: String): LinearLayout {
        val h = LinearLayout(this)
        h.orientation = LinearLayout.VERTICAL
        h.setBackgroundColor(Theme.NAVY)
        h.setPadding(dp(20), dp(22), dp(20), dp(20))
        h.layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        val t = text(title, 20f, Color.WHITE, true)
        h.addView(t)
        if (subtitle.isNotBlank()) {
            val s = text(subtitle, 12.5f, 0xFFAFC0E8.toInt())
            s.setPadding(0, dp(4), 0, 0)
            h.addView(s)
        }
        return h
    }

    private fun scroller(inner: View): ScrollView {
        val sv = ScrollView(this)
        sv.isFillViewport = true
        inner.layoutParams = FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        sv.addView(inner)
        return sv
    }

    private fun column(padTop: Int = 16): LinearLayout {
        val l = LinearLayout(this)
        l.orientation = LinearLayout.VERTICAL
        l.setPadding(dp(16), dp(padTop), dp(16), dp(20))
        l.layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        return l
    }

    private fun openUrl(url: String) {
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        catch (e: Exception) { toast("Không mở được liên kết") }
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    private fun <T> runAsync(work: () -> T, onOk: (T) -> Unit, onErr: (Exception) -> Unit) {
        Thread {
            try { val r = work(); runOnUiThread { onOk(r) } }
            catch (e: Exception) { runOnUiThread { onErr(e) } }
        }.start()
    }

    // Nút nhỏ (inline), không chiếm hết chiều ngang
    private fun inlineButton(label: String, onClick: () -> Unit): TextView {
        val b = primaryButton(label, onClick)
        b.setPadding(dp(20), dp(10), dp(20), dp(10))
        b.layoutParams = LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT)
        return b
    }

    // Gắn bộ chọn ngày vào ô nhập. monthOnly=true -> YYYY-MM, ngược lại YYYY-MM-DD
    private fun attachDatePicker(e: EditText, monthOnly: Boolean) {
        e.isFocusable = false
        e.isClickable = true
        e.setOnClickListener {
            val cal = Calendar.getInstance()
            try {
                val parts = e.text.toString().split("-")
                if (parts.size >= 2) { cal.set(Calendar.YEAR, parts[0].toInt()); cal.set(Calendar.MONTH, parts[1].toInt() - 1) }
                if (parts.size >= 3) cal.set(Calendar.DAY_OF_MONTH, parts[2].toInt())
            } catch (_: Exception) {}
            val dlg = DatePickerDialog(this, { _, y, m, d ->
                e.setText(if (monthOnly) String.format("%04d-%02d", y, m + 1) else String.format("%04d-%02d-%02d", y, m + 1, d))
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH))
            dlg.datePicker.minDate = System.currentTimeMillis() - 1000
            dlg.show()
        }
    }

    // Nút đảo chiều điểm đi/điểm đến
    private fun swapButton(fromE: EditText, toE: EditText): TextView {
        val b = TextView(this)
        b.text = "⇅"
        b.textSize = 20f
        b.setTextColor(Theme.BLUE)
        b.setTypeface(Typeface.DEFAULT, Typeface.BOLD)
        b.gravity = Gravity.CENTER
        b.background = rounded(Theme.FIELDBG, dp(12).toFloat())
        b.setOnClickListener {
            val tmp = fromE.text.toString(); fromE.setText(toE.text.toString()); toE.setText(tmp)
        }
        b.layoutParams = LinearLayout.LayoutParams(dp(46), dp(46))
        return b
    }

    // Bộ chọn Một chiều / Khứ hồi
    private fun tripToggle(): LinearLayout {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.background = rounded(Theme.FIELDBG, dp(12).toFloat())
        row.setPadding(dp(4), dp(4), dp(4), dp(4))
        row.layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        val labels = listOf("Một chiều", "Khứ hồi")
        labels.forEachIndexed { i, label ->
            val active = (i == 0) == sOneWay
            val t = text(label, 13f, if (active) Color.WHITE else Theme.MUTED, active)
            t.gravity = Gravity.CENTER
            t.setPadding(0, dp(9), 0, dp(9))
            if (active) t.background = rounded(Theme.BLUE, dp(9).toFloat())
            t.setOnClickListener {
                if (sOneWay != (i == 0)) { sOneWay = (i == 0); showScreen(1) }
            }
            row.addView(t, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        }
        return row
    }

    // ------------------------------------------------- HOME
    private fun homeScreen(): View {
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL

        // header
        val head = LinearLayout(this)
        head.orientation = LinearLayout.VERTICAL
        head.gravity = Gravity.CENTER_HORIZONTAL
        head.setBackgroundColor(Theme.NAVY)
        head.setPadding(dp(20), dp(24), dp(20), dp(26))
        head.layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        head.addView(text("FlyDeal", 22f, Color.WHITE, true))
        val tag = text("DU LỊCH THÔNG MINH", 10f, 0xFF9FB4E6.toInt())
        tag.letterSpacing = 0.25f
        tag.setPadding(0, dp(4), 0, 0)
        head.addView(tag)
        col.addView(head)

        val body = column(16)

        // search card
        val sc = card()
        sc.addView(text("Tìm vé máy bay", 15f, Theme.INK, true))
        sc.addView(vgap(12))
        val (fromBox, fromE) = field("Điểm đi (mã sân bay)", "VD: SGN", sOrigin)
        val (toBox, toE) = field("Điểm đến (mã sân bay)", "VD: BKK", sDest)
        val rowFT = LinearLayout(this)
        rowFT.orientation = LinearLayout.HORIZONTAL
        rowFT.gravity = Gravity.CENTER_VERTICAL
        rowFT.layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        rowFT.addView(fromBox, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        rowFT.addView(swapButton(fromE, toE), LinearLayout.LayoutParams(dp(46), dp(46)).also { it.leftMargin = dp(8); it.rightMargin = dp(8) })
        rowFT.addView(toBox, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        sc.addView(rowFT); sc.addView(vgap(9))
        val (mBox, mE) = field("Tháng đi", "VD: $sMonth", sMonth); attachDatePicker(mE, true)
        sc.addView(mBox); sc.addView(vgap(14))
        sc.addView(primaryButton("Tìm chuyến bay") {
            sOrigin = fromE.text.toString().trim().ifBlank { "SGN" }
            sDest = toE.text.toString().trim().ifBlank { "BKK" }
            sMonth = mE.text.toString().trim().ifBlank { ymNow() }
            showScreen(1)
        })
        body.addView(sc)
        body.addView(vgap(14))

        // explore banner
        val banner = LinearLayout(this)
        banner.orientation = LinearLayout.VERTICAL
        banner.background = rounded(Theme.NAVY, dp(18).toFloat())
        banner.setPadding(dp(18), dp(16), dp(18), dp(16))
        banner.layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        banner.addView(text("Khám phá deal thế giới", 16f, Color.WHITE, true))
        banner.addView(text("Giá rẻ nhất cập nhật mỗi ngày", 12f, 0xFFAFC0E8.toInt()))
        banner.setOnClickListener { showScreen(3) }
        body.addView(banner)
        body.addView(vgap(18))

        // popular destinations
        body.addView(text("Điểm đến phổ biến", 17f, Theme.INK, true))
        body.addView(vgap(10))
        body.addView(destRow(listOf(
            Triple("Santorini", "Hy Lạp", "8.9tr"),
            Triple("Paris", "Pháp", "12.5tr"),
            Triple("Bangkok", "Thái Lan", "0.98tr")
        )))
        body.addView(vgap(18))

        // why choose
        body.addView(text("Vì sao chọn FlyDeal", 17f, Theme.INK, true))
        body.addView(vgap(10))
        val why = LinearLayout(this)
        why.orientation = LinearLayout.HORIZONTAL
        why.layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        why.addView(feature("Giá tốt nhất", "So giá mọi hãng", 0xFFEAF1FF.toInt()))
        why.addView(vgap(0).also { it.layoutParams = LinearLayout.LayoutParams(dp(10), 1) })
        why.addView(feature("Báo giá giảm", "Nhắc đúng lúc", 0xFFE8F7EE.toInt()))
        why.addView(vgap(0).also { it.layoutParams = LinearLayout.LayoutParams(dp(10), 1) })
        why.addView(feature("Hỗ trợ 24/7", "Luôn sẵn sàng", 0xFFFFF0E8.toInt()))
        body.addView(why)

        col.addView(body)
        return scroller(col)
    }

    private fun feature(title: String, sub: String, iconBg: Int): LinearLayout {
        val c = LinearLayout(this)
        c.orientation = LinearLayout.VERTICAL
        c.gravity = Gravity.CENTER
        c.background = rounded(Theme.CARD, dp(16).toFloat())
        c.setPadding(dp(8), dp(14), dp(8), dp(14))
        val icon = View(this)
        icon.background = rounded(iconBg, dp(12).toFloat())
        c.addView(icon, LinearLayout.LayoutParams(dp(40), dp(40)))
        c.addView(vgap(8))
        c.addView(text(title, 12f, Theme.INK, true).also { it.gravity = Gravity.CENTER })
        c.addView(text(sub, 10f, Theme.MUTED).also { it.gravity = Gravity.CENTER })
        return c.also { it.layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f) }
    }

    private fun destRow(items: List<Triple<String, String, String>>): LinearLayout {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        items.forEachIndexed { idx, item ->
            val (name, country, price) = item
            val c = LinearLayout(this)
            c.orientation = LinearLayout.VERTICAL
            c.background = rounded(Theme.CARD, dp(16).toFloat())
            val img = View(this)
            img.background = rounded(0xFFD3E0F2.toInt(), dp(12).toFloat())
            c.addView(img, LinearLayout.LayoutParams(MATCH_PARENT, dp(84)))
            val pad = LinearLayout(this); pad.orientation = LinearLayout.VERTICAL
            pad.setPadding(dp(10), dp(8), dp(10), dp(10))
            pad.addView(text(name, 14f, Theme.INK, true))
            pad.addView(text(country, 11f, Theme.MUTED))
            pad.addView(text("từ $price", 12f, Theme.NAVY, true))
            c.addView(pad)
            c.setOnClickListener { showScreen(1) }
            val lp = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
            if (idx > 0) lp.leftMargin = dp(10)
            row.addView(c, lp)
        }
        return row
    }

    // ------------------------------------------------- FLIGHTS
    private fun flightsScreen(): View {
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.addView(header("Tìm vé", "Giá vé rẻ nhất gần đây từ Aviasales"))

        val body = column()
        val sc = card()
        sc.addView(tripToggle()); sc.addView(vgap(12))
        val (fromBox, fromE) = field("Điểm đi", "SGN", sOrigin)
        val (toBox, toE) = field("Điểm đến", "BKK", sDest)
        val (mBox, mE) = field("Tháng đi", sMonth, sMonth); attachDatePicker(mE, true)
        val rowTop = LinearLayout(this)
        rowTop.orientation = LinearLayout.HORIZONTAL
        rowTop.gravity = Gravity.CENTER_VERTICAL
        rowTop.layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        rowTop.addView(fromBox, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        rowTop.addView(swapButton(fromE, toE), LinearLayout.LayoutParams(dp(46), dp(46)).also { it.leftMargin = dp(8); it.rightMargin = dp(8) })
        rowTop.addView(toBox, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        sc.addView(rowTop); sc.addView(vgap(9))
        sc.addView(mBox); sc.addView(vgap(12))
        val results = LinearLayout(this); results.orientation = LinearLayout.VERTICAL
        results.layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        sc.addView(primaryButton("Tìm deal rẻ nhất") {
            sOrigin = fromE.text.toString().trim().uppercase()
            sDest = toE.text.toString().trim().uppercase()
            sMonth = mE.text.toString().trim()
            loadFlights(results)
        })
        body.addView(sc)
        body.addView(vgap(14))
        body.addView(results)
        col.addView(body)

        // tự tìm luôn khi mở
        loadFlights(results)
        return scroller(col)
    }

    private fun loadFlights(container: LinearLayout) {
        container.removeAllViews()
        if (!Store.hasToken(this)) { container.addView(hint("Vào Cài đặt để nhập API token trước khi tìm.")); return }
        container.addView(text("Đang tìm…", 13f, Theme.MUTED))
        runAsync({ Api.searchFlights(this, sOrigin, sDest, sMonth, sOneWay) }, { list ->
            container.removeAllViews()
            if (list.isEmpty()) { container.addView(hint("Không có kết quả cho tuyến/tháng này.")); return@runAsync }
            val maxP = list.maxOf { it.price }
            container.addView(summaryBar(list))
            container.addView(vgap(10))
            container.addView(text("${list.size} kết quả · $sOrigin → $sDest · rẻ nhất trước", 13f, Theme.MUTED))
            container.addView(vgap(10))
            list.take(20).forEach { container.addView(flightCard(it, maxP)); container.addView(vgap(10)) }
        }, { e ->
            container.removeAllViews(); container.addView(hint(e.message ?: "Lỗi tải dữ liệu."))
        })
    }

    private fun summaryBar(list: List<FlightDeal>): LinearLayout {
        val best = list.minByOrNull { it.price } ?: list.first()
        val bar = LinearLayout(this)
        bar.orientation = LinearLayout.HORIZONTAL
        bar.background = rounded(Theme.CARD, dp(16).toFloat())
        bar.setPadding(dp(14), dp(12), dp(14), dp(12))
        bar.layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        fun cell(label: String, value: String, color: Int): LinearLayout {
            val c = LinearLayout(this); c.orientation = LinearLayout.VERTICAL
            c.addView(text(label, 10f, Theme.MUTED))
            c.addView(text(value, 14f, color, true).also { it.setPadding(0, dp(3), 0, 0) })
            return c
        }
        bar.addView(cell("NGÀY ĐI", if (best.departureAt.isNotBlank()) best.departureAt else sMonth, Theme.INK),
            LinearLayout.LayoutParams(0, WRAP_CONTENT, 1.2f))
        bar.addView(cell("GIÁ TỐT NHẤT", "${money.format(best.price)}đ", Theme.RED),
            LinearLayout.LayoutParams(0, WRAP_CONTENT, 1.3f))
        bar.addView(cell("LOẠI VÉ", if (sOneWay) "Một chiều" else "Khứ hồi", Theme.NAVY),
            LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        return bar
    }

    private fun flightCard(d: FlightDeal, maxPrice: Long): LinearLayout {
        val c = card()
        // Hàng 1: logo + tên hãng + số hiệu + badge tiết kiệm
        val top = LinearLayout(this); top.orientation = LinearLayout.HORIZONTAL; top.gravity = Gravity.CENTER_VERTICAL
        top.layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        val logo = ImageView(this)
        logo.background = rounded(Theme.FIELDBG, dp(9).toFloat())
        logo.setPadding(dp(5), dp(5), dp(5), dp(5))
        ImageLoader.load(d.logoUrl, logo)
        top.addView(logo, LinearLayout.LayoutParams(dp(34), dp(34)).also { it.rightMargin = dp(9) })
        val nameCol = LinearLayout(this); nameCol.orientation = LinearLayout.VERTICAL
        nameCol.addView(text(d.airlineName, 13f, Theme.INK, true))
        nameCol.addView(text(listOf(d.airline, d.flightNumber).filter { it.isNotBlank() }.joinToString(" "), 11f, Theme.MUTED))
        top.addView(nameCol, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        if (maxPrice > 0 && d.price < maxPrice) {
            val pct = ((maxPrice - d.price) * 100 / maxPrice).toInt()
            if (pct >= 3) top.addView(badge("Tiết kiệm $pct%", 0xFFE8F7EE.toInt(), Theme.GREEN))
        }
        c.addView(top)
        c.addView(vgap(12))
        // Hàng 2: giờ đi — thời lượng/plane — giờ đến
        val times = LinearLayout(this); times.orientation = LinearLayout.HORIZONTAL; times.gravity = Gravity.CENTER_VERTICAL
        times.layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        val depCol = LinearLayout(this); depCol.orientation = LinearLayout.VERTICAL; depCol.gravity = Gravity.CENTER
        depCol.addView(text(if (d.departTime.isNotBlank()) d.departTime else "--:--", 20f, Theme.INK, true))
        depCol.addView(text(d.origin, 11f, Theme.MUTED))
        times.addView(depCol)
        // giữa
        val mid = LinearLayout(this); mid.orientation = LinearLayout.VERTICAL; mid.gravity = Gravity.CENTER
        if (d.durationText.isNotBlank()) mid.addView(text(d.durationText, 10f, Theme.MUTED).also { it.gravity = Gravity.CENTER })
        val lineRow = LinearLayout(this); lineRow.orientation = LinearLayout.HORIZONTAL; lineRow.gravity = Gravity.CENTER_VERTICAL
        lineRow.setPadding(0, dp(3), 0, dp(3))
        val l1 = View(this); l1.setBackgroundColor(Theme.LINE)
        lineRow.addView(l1, LinearLayout.LayoutParams(0, dp(1), 1f))
        lineRow.addView(text("✈", 13f, Theme.BLUE).also { it.setPadding(dp(5), 0, dp(5), 0) })
        val l2 = View(this); l2.setBackgroundColor(Theme.LINE)
        lineRow.addView(l2, LinearLayout.LayoutParams(0, dp(1), 1f))
        mid.addView(lineRow, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        val stops = if (d.transfers == 0) "Bay thẳng" else "${d.transfers} điểm dừng"
        mid.addView(text(stops, 10f, if (d.transfers == 0) Theme.GREEN else Theme.MUTED).also { it.gravity = Gravity.CENTER })
        times.addView(mid, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).also { it.leftMargin = dp(12); it.rightMargin = dp(12) })
        val arrCol = LinearLayout(this); arrCol.orientation = LinearLayout.VERTICAL; arrCol.gravity = Gravity.CENTER
        arrCol.addView(text(if (d.arriveTime.isNotBlank()) d.arriveTime else "--:--", 20f, Theme.INK, true))
        arrCol.addView(text(d.destination, 11f, Theme.MUTED))
        times.addView(arrCol)
        c.addView(times)
        c.addView(vgap(12))
        val div = View(this); div.setBackgroundColor(0xFFF1F4FA.toInt())
        c.addView(div, LinearLayout.LayoutParams(MATCH_PARENT, dp(1)))
        c.addView(vgap(12))
        // Hàng 3: giá + nút đặt
        val bottom = LinearLayout(this); bottom.orientation = LinearLayout.HORIZONTAL; bottom.gravity = Gravity.CENTER_VERTICAL
        bottom.layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        val priceCol = LinearLayout(this); priceCol.orientation = LinearLayout.VERTICAL
        priceCol.addView(text("Giá chỉ từ", 11f, Theme.MUTED))
        priceCol.addView(text("${money.format(d.price)}đ", 19f, Theme.RED, true))
        bottom.addView(priceCol, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        bottom.addView(inlineButton("Đặt vé  ›") { openUrl(d.bookingUrl) })
        c.addView(bottom)
        return c
    }

    // ------------------------------------------------- HOTELS
    private fun hotelsScreen(): View {
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.addView(header("Tìm khách sạn", "Giá tốt nhất tổng hợp qua Hotellook"))
        val body = column()
        val sc = card()
        val (cityBox, cityE) = field("Thành phố", "Bangkok", sCity)
        val (inBox, inE) = field("Nhận phòng", dPlus(7), dPlus(7)); attachDatePicker(inE, false)
        val (outBox, outE) = field("Trả phòng", dPlus(9), dPlus(9)); attachDatePicker(outE, false)
        sc.addView(cityBox); sc.addView(vgap(9))
        val rowD = LinearLayout(this); rowD.orientation = LinearLayout.HORIZONTAL
        rowD.layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        rowD.addView(inBox, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        rowD.addView(View(this), LinearLayout.LayoutParams(dp(10), 1))
        rowD.addView(outBox, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        sc.addView(rowD); sc.addView(vgap(12))
        val results = LinearLayout(this); results.orientation = LinearLayout.VERTICAL
        results.layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        sc.addView(primaryButton("Tìm khách sạn") {
            sCity = cityE.text.toString().trim().ifBlank { "Bangkok" }
            loadHotels(results, inE.text.toString().trim(), outE.text.toString().trim())
        })
        body.addView(sc); body.addView(vgap(14)); body.addView(results)
        col.addView(body)
        return scroller(col)
    }

    private fun loadHotels(container: LinearLayout, checkIn: String, checkOut: String) {
        container.removeAllViews()
        if (!Store.hasToken(this)) { container.addView(hint("Vào Cài đặt để nhập API token trước khi tìm.")); return }
        container.addView(text("Đang tìm…", 13f, Theme.MUTED))
        runAsync({ Api.searchHotels(this, sCity, checkIn, checkOut) }, { list ->
            container.removeAllViews()
            if (list.isEmpty()) { container.addView(hint("Không có khách sạn cho tìm kiếm này.")); return@runAsync }
            container.addView(text("${list.size} khách sạn · Gợi ý tốt nhất", 13f, Theme.MUTED))
            container.addView(vgap(10))
            list.take(25).forEach { container.addView(hotelCard(it)); container.addView(vgap(10)) }
        }, { e ->
            container.removeAllViews(); container.addView(hint(e.message ?: "Lỗi tải dữ liệu."))
        })
    }

    private fun hotelCard(h: HotelDeal): LinearLayout {
        val c = LinearLayout(this)
        c.orientation = LinearLayout.HORIZONTAL
        c.background = rounded(Theme.CARD, dp(16).toFloat())
        c.setPadding(dp(10), dp(10), dp(12), dp(10))
        c.layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        val photo = ImageView(this)
        photo.scaleType = ImageView.ScaleType.CENTER_CROP
        photo.background = rounded(0xFFDDE7F5.toInt(), dp(12).toFloat())
        photo.clipToOutline = true
        c.addView(photo, LinearLayout.LayoutParams(dp(100), dp(112)).also { it.rightMargin = dp(12) })
        ImageLoader.load(h.photoUrl, photo)
        val info = LinearLayout(this); info.orientation = LinearLayout.VERTICAL
        val nameT = text(h.name, 14f, Theme.INK, true); nameT.maxLines = 2
        info.addView(nameT)
        info.addView(vgap(3))
        if (h.stars > 0) info.addView(text("★".repeat(h.stars.coerceIn(1, 5)), 12f, 0xFFF5A623.toInt()))
        info.addView(text(h.location, 12f, Theme.MUTED))
        info.addView(vgap(10))
        val bottom = LinearLayout(this); bottom.orientation = LinearLayout.HORIZONTAL; bottom.gravity = Gravity.CENTER_VERTICAL
        bottom.layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        val priceCol = LinearLayout(this); priceCol.orientation = LinearLayout.VERTICAL
        priceCol.addView(text("Giá mỗi đêm", 10f, Theme.MUTED))
        priceCol.addView(text(if (h.price > 0) "${money.format(h.price)} VND" else "Xem giá", 14f, Theme.NAVY, true))
        bottom.addView(priceCol, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        bottom.addView(inlineButton("Đặt phòng") { openUrl(h.bookingUrl) })
        info.addView(bottom)
        c.addView(info, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        return c
    }

    // ------------------------------------------------- ALERTS
    private fun alertsScreen(): View {
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.addView(header("Báo deal giá", "Theo dõi tuyến bay, báo khi giá giảm"))
        val body = column()

        val add = primaryButton("+ Thêm tuyến theo dõi") { showAddWatch() }
        body.addView(add); body.addView(vgap(14))

        val arr = Store.watches(this)
        if (arr.length() == 0) {
            body.addView(hint("Chưa theo dõi tuyến nào. Thêm tuyến để được báo khi giá giảm."))
        } else {
            body.addView(text("Đang theo dõi · ${arr.length()} tuyến", 14f, Theme.INK, true))
            body.addView(vgap(10))
            for (i in 0 until arr.length()) {
                val w = arr.getJSONObject(i)
                val c = card()
                val topRow = LinearLayout(this); topRow.orientation = LinearLayout.HORIZONTAL; topRow.gravity = Gravity.CENTER_VERTICAL
        topRow.layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
                val info = LinearLayout(this); info.orientation = LinearLayout.VERTICAL
                info.addView(text("${w.optString("origin")} → ${w.optString("destination")}", 15f, Theme.INK, true))
                val target = w.optLong("target", 0L)
                val tgtText = if (target > 0) "Mục tiêu: dưới ${money.format(target)}đ" else "Theo dõi mọi mức giá"
                info.addView(text("${w.optString("month")} · $tgtText", 11f, Theme.MUTED))
                topRow.addView(info, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                val last = w.optLong("last", 0L)
                val lastText = if (last > 0) "${money.format(last)}đ" else "—"
                topRow.addView(text(lastText, 15f, Theme.NAVY, true))
                c.addView(topRow)
                c.addView(vgap(10))
                val del = TextView(this)
                del.text = "Bỏ theo dõi"
                del.textSize = 12f
                del.setTextColor(Theme.CORAL)
                del.setTypeface(Typeface.DEFAULT, Typeface.BOLD)
                val idx = i
                del.setOnClickListener {
                    Store.removeWatch(this, idx)
                    if (Store.watches(this).length() == 0) PriceMonitorService.stop(this)
                    showScreen(3)
                }
                c.addView(del)
                body.addView(c); body.addView(vgap(10))
            }
        }
        col.addView(body)
        return scroller(col)
    }

    private fun showAddWatch() {
        val pad = dp(20)
        val box = LinearLayout(this); box.orientation = LinearLayout.VERTICAL
        box.setPadding(pad, dp(8), pad, 0)
        val (b1, e1) = field("Điểm đi", "SGN", sOrigin)
        val (b2, e2) = field("Điểm đến", "BKK", sDest)
        val (b3, e3) = field("Tháng (YYYY-MM)", sMonth, sMonth)
        val (b4, e4) = field("Giá mục tiêu (đ, tùy chọn)", "VD: 800000", "", number = true)
        box.addView(b1); box.addView(vgap(8)); box.addView(b2); box.addView(vgap(8))
        box.addView(b3); box.addView(vgap(8)); box.addView(b4)
        android.app.AlertDialog.Builder(this)
            .setTitle("Thêm tuyến theo dõi")
            .setView(box)
            .setPositiveButton("Lưu") { _, _ ->
                val o = e1.text.toString().trim().ifBlank { "SGN" }
                val d = e2.text.toString().trim().ifBlank { "BKK" }
                val m = e3.text.toString().trim().ifBlank { ymNow() }
                val tg = e4.text.toString().trim().toLongOrNull() ?: 0L
                Store.addWatch(this, o, d, m, tg)
                PriceMonitorService.ensureRunning(this)
                toast("Đã thêm tuyến theo dõi")
                showScreen(3)
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    // ------------------------------------------------- SETTINGS
    private fun settingsScreen(): View {
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.addView(header("Cài đặt", "Kết nối Travelpayouts để lấy dữ liệu & hoa hồng"))
        val body = column()

        val sc = card()
        val status = LinearLayout(this); status.orientation = LinearLayout.HORIZONTAL; status.gravity = Gravity.CENTER_VERTICAL
        status.layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        status.addView(text("Kết nối Travelpayouts", 15f, Theme.INK, true), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        val connected = Store.hasToken(this)
        status.addView(badge(if (connected) "Đã kết nối" else "Chưa kết nối",
            if (connected) 0xFFE8F7EE.toInt() else 0xFFFDE8E2.toInt(),
            if (connected) Theme.GREEN else Theme.CORAL))
        sc.addView(status); sc.addView(vgap(14))

        val (tokBox, tokE) = field("API Token", "Dán token của bạn", Store.token(this))
        tokE.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        sc.addView(tokBox); sc.addView(vgap(10))
        val (mkBox, mkE) = field("Partner ID (marker)", "VD: 123456", Store.marker(this))
        sc.addView(mkBox); sc.addView(vgap(10))
        val (curBox, curE) = field("Tiền tệ (mã)", "vnd", Store.currency(this))
        sc.addView(curBox); sc.addView(vgap(14))
        sc.addView(primaryButton("Lưu & kiểm tra kết nối") {
            val tk = tokE.text.toString().trim()
            if (tk.isBlank()) { toast("Hãy nhập API token"); return@primaryButton }
            Store.saveConfig(this, tk, mkE.text.toString(), curE.text.toString().ifBlank { "vnd" })
            toast("Đang kiểm tra…")
            runAsync({ Api.searchFlights(this, "SGN", "BKK", ymNow()) }, {
                toast("Kết nối thành công")
                PriceMonitorService.ensureRunning(this)
                showScreen(4)
            }, { e -> toast("Lỗi: ${e.message?.take(60)}") })
        })
        val note = text("Token lưu trên máy bạn, không chia sẻ. Lấy tại Travelpayouts → Profile → API token.", 11f, Theme.MUTED)
        note.setPadding(dp(2), dp(11), dp(2), 0)
        sc.addView(note)
        body.addView(sc)
        col.addView(body)
        return scroller(col)
    }

    // ------------------------------------------------- helpers
    private fun hint(msg: String): LinearLayout {
        val c = card()
        c.addView(text(msg, 13f, Theme.MUTED))
        return c
    }

    private fun ymNow(): String = SimpleDateFormat("yyyy-MM", Locale.US).format(Calendar.getInstance().time)

    private fun dPlus(days: Int): String {
        val cal = Calendar.getInstance(); cal.add(Calendar.DAY_OF_YEAR, days)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }
}
