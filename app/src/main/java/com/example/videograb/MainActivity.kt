package com.example.videograb

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.DownloadManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray

class MainActivity : Activity() {

    private lateinit var web: WebView
    private lateinit var urlBar: EditText
    private lateinit var grabBtn: Button
    private lateinit var incoBtn: Button
    private var incognito = false
    private val found = LinkedHashMap<String, Boolean>()   // url -> isStream
    private var pageUrl: String = ""
    private val main = Handler(Looper.getMainLooper())

    private val rescan = object : Runnable {
        override fun run() {
            injectScan()
            main.postDelayed(this, 2500)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 2)
        }

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(C.BG) }

        // Thanh địa chỉ (gọn: ô địa chỉ rộng + các nút biểu tượng nhỏ)
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(C.BAR); setPadding(dp(10), dp(8), dp(10), dp(8))
        }
        urlBar = EditText(this).apply {
            hint = "Tìm kiếm hoặc nhập địa chỉ"
            setText(""); setTextColor(C.TEXT); setHintTextColor(C.MUTED); textSize = 14f
            setSingleLine(true)
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_GO
            inputType = android.text.InputType.TYPE_TEXT_VARIATION_URI
            background = GradientDrawable().apply { cornerRadius = dp(22).toFloat(); setColor(C.FIELD) }
            setPadding(dp(16), dp(10), dp(16), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnEditorActionListener { _, _, _ -> go(); hideKeyboard(); true }
        }
        bar.addView(urlBar)
        bar.addView(iconBtn("→", C.FIELD, C.TEXT, 44) { go(); hideKeyboard() })
        incoBtn = iconBtn("🕶", C.FIELD, C.MUTED, 44) { toggleIncognito() }
        incoBtn.setOnLongClickListener { confirmClear(); true }
        bar.addView(incoBtn)
        grabBtn = iconBtn("⬇ 0", C.ACCENT, C.DARKTEXT, 56) { showFound() }
        bar.addView(grabBtn)
        root.addView(bar)

        // WebView
        web = WebView(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            @Suppress("DEPRECATION")
            settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            // Chặn popup: không cho JS tự mở cửa sổ mới
            settings.setSupportMultipleWindows(false)
            settings.javaScriptCanOpenWindowsAutomatically = false
            addJavascriptInterface(JsBridge(), "VGBridge")
            webViewClient = Client()
            webChromeClient = object : android.webkit.WebChromeClient() {
                override fun onCreateWindow(view: WebView?, isDialog: Boolean,
                    isUserGesture: Boolean, resultMsg: android.os.Message?): Boolean = false
            }
        }
        root.addView(web)

        setContentView(root)
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)
        web.loadUrl("https://www.google.com")
    }

    private fun toggleIncognito() {
        incognito = !incognito
        web.settings.cacheMode = if (incognito) WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT
        incoBtn.setTextColor(if (incognito) C.ACCENT else C.MUTED)
        if (incognito) {
            clearBrowsingData()
            Toast.makeText(this, "Đã bật ẩn danh: không lưu lịch sử/cookie, xóa sạch khi thoát.", Toast.LENGTH_LONG).show()
        } else {
            Toast.makeText(this, "Đã tắt ẩn danh.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun confirmClear() {
        AlertDialog.Builder(this)
            .setTitle("Xóa dữ liệu duyệt web?")
            .setMessage("Xóa cookie, cache và lịch sử của trình duyệt trong app ngay bây giờ.")
            .setPositiveButton("Xóa") { _, _ ->
                clearBrowsingData()
                Toast.makeText(this, "Đã xóa dữ liệu duyệt web.", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Huỷ", null)
            .show()
    }

    private fun clearBrowsingData() {
        try {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
            web.clearCache(true)
            web.clearHistory()
            web.clearFormData()
            WebStorage.getInstance().deleteAllData()
        } catch (_: Exception) {}
    }

    private fun go() {
        var u = urlBar.text.toString().trim()
        if (u.isEmpty()) return
        if (!u.startsWith("http://") && !u.startsWith("https://")) {
            u = if (u.contains(" ") || !u.contains("."))
                "https://www.google.com/search?q=" + Uri.encode(u) else "https://$u"
        }
        found.clear(); updateBadge()
        web.loadUrl(u)
    }

    private fun isVideo(url: String): Boolean = classify(url) != null

    /** @return false = file trực tiếp tải được, true = luồng (m3u8/mpd), null = không phải video. */
    private fun classify(url: String): Boolean? {
        val u = url.lowercase().substringBefore('?')
        return when {
            u.endsWith(".mp4") || u.endsWith(".webm") || u.endsWith(".mkv") ||
                u.endsWith(".mov") || u.endsWith(".m4v") || u.endsWith(".3gp") || u.endsWith(".ts") -> false
            u.endsWith(".m3u8") || u.endsWith(".mpd") -> true
            else -> null
        }
    }

    private fun addFound(url: String) {
        if (url.startsWith("blob:") || url.startsWith("data:")) return
        val s = classify(url) ?: return
        synchronized(found) {
            if (found.containsKey(url)) return
            found[url] = s
        }
        main.post { updateBadge() }
    }

    private fun updateBadge() {
        val n = synchronized(found) { found.size }
        grabBtn.text = "⬇ $n"
    }

    private fun injectScan() {
        web.evaluateJavascript(
            "(function(){try{var o=[];" +
                "document.querySelectorAll('video,source').forEach(function(e){" +
                "if(e.src)o.push(e.src);if(e.currentSrc)o.push(e.currentSrc);});" +
                "if(window.VGBridge)VGBridge.onVideos(JSON.stringify(o));}catch(e){}})();", null)
    }

    private fun showFound() {
        val entries = synchronized(found) { found.entries.toList() }
        if (entries.isEmpty()) {
            Toast.makeText(this, "Chưa tìm thấy video. Hãy bấm phát video trên trang rồi thử lại.", Toast.LENGTH_LONG).show()
            return
        }
        val labels = entries.map { (url, stream) ->
            val name = nameFrom(url)
            (if (stream) "[luồng] " else "") + name + "\n" + shorten(url)
        }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Video tìm thấy (${entries.size})")
            .setItems(labels) { _, i ->
                val (url, stream) = entries[i]
                if (stream) Toast.makeText(this,
                    "Đây là luồng HLS/DASH — app chưa ghép được để tải trực tiếp.", Toast.LENGTH_LONG).show()
                else download(url)
            }
            .setNegativeButton("Đóng", null)
            .show()
    }

    private fun download(url: String) {
        if (Build.VERSION.SDK_INT <= 28 &&
            checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE), 3)
            Toast.makeText(this, "Cấp quyền lưu rồi bấm tải lại", Toast.LENGTH_LONG).show()
            return
        }
        try {
            val name = nameFrom(url)
            val req = DownloadManager.Request(Uri.parse(url))
                .setTitle(name)
                .setDescription("VideoGrab")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(true)
            req.addRequestHeader("User-Agent", web.settings.userAgentString)
            if (pageUrl.isNotEmpty()) req.addRequestHeader("Referer", pageUrl)
            CookieManager.getInstance().getCookie(url)?.let { req.addRequestHeader("Cookie", it) }
            (getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(req)
            Toast.makeText(this, "Đang tải: $name (xem ở thư mục Download)", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Không tải được: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun nameFrom(url: String): String {
        var n = (Uri.parse(url).lastPathSegment ?: "").substringBefore('?')
        if (n.isBlank() || !n.contains('.')) n = "video_${System.currentTimeMillis()}.mp4"
        return n.replace(Regex("[^A-Za-z0-9._-]"), "_")
    }

    private fun shorten(url: String): String = if (url.length > 60) url.take(57) + "…" else url

    inner class JsBridge {
        @JavascriptInterface
        fun onVideos(json: String) {
            try {
                val arr = JSONArray(json)
                for (i in 0 until arr.length()) arr.optString(i)?.let { if (it.isNotBlank()) addFound(it) }
            } catch (_: Exception) {}
        }
    }

    inner class Client : WebViewClient() {
        override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
            val url = request?.url?.toString() ?: return null
            if (AdBlock.isAd(request.url.host)) return AdBlock.block()
            if (isVideo(url)) addFound(url)
            return null
        }
        override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
            super.onPageStarted(view, url, favicon)
            pageUrl = url ?: ""
            if (url != null) urlBar.setText(url)
        }
        override fun onPageFinished(view: WebView?, url: String?) {
            super.onPageFinished(view, url)
            injectScan()
            main.removeCallbacks(rescan); main.postDelayed(rescan, 1500)
        }
    }

    private fun iconBtn(text: String, bg: Int, fg: Int, widthDp: Int, onClick: () -> Unit): Button = Button(this).apply {
        this.text = text; textSize = 15f; isAllCaps = false
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        stateListAnimator = null; setTextColor(fg)
        background = GradientDrawable().apply { cornerRadius = dp(22).toFloat(); setColor(bg) }
        setPadding(0, 0, 0, 0)
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(dp(widthDp), dp(44)).apply { marginStart = dp(8) }
    }

    private fun hideKeyboard() {
        try {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
            imm.hideSoftInputFromWindow(urlBar.windowToken, 0)
        } catch (_: Exception) {}
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK && web.canGoBack()) { web.goBack(); return true }
        return super.onKeyDown(keyCode, event)
    }

    override fun onDestroy() {
        main.removeCallbacks(rescan)
        if (incognito) clearBrowsingData()
        super.onDestroy()
    }
}
