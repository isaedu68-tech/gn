package com.example.videograb

import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream

/** Chặn quảng cáo/theo dõi theo danh sách tên miền phổ biến (khớp theo tên miền để tránh chặn nhầm). */
object AdBlock {
    var enabled = true
    var blockedCount = 0; private set

    private val domains = setOf(
        "doubleclick.net", "googlesyndication.com", "googleadservices.com",
        "google-analytics.com", "googletagmanager.com", "googletagservices.com",
        "adservice.google.com", "pagead2.googlesyndication.com",
        "adnxs.com", "amazon-adsystem.com", "criteo.com", "criteo.net",
        "taboola.com", "outbrain.com", "scorecardresearch.com", "moatads.com",
        "pubmatic.com", "rubiconproject.com", "openx.net", "adsrvr.org",
        "zedo.com", "popads.net", "popcash.net", "propellerads.com",
        "adcash.com", "mgid.com", "revcontent.com", "adform.net",
        "yieldmo.com", "smartadserver.com", "teads.tv", "bidswitch.net",
        "casalemedia.com", "contextweb.com", "sharethrough.com", "33across.com",
        "quantserve.com", "quantcount.com", "exoclick.com", "juicyads.com",
        "trafficjunky.net", "hilltopads.net", "adsterra.com", "onclickads.net",
        "ad.doubleclick.net", "securepubads.g.doubleclick.net", "app-measurement.com",
        "branch.io", "appsflyer.com", "adjust.com", "crashlytics.com",
        "facebook.net", "connect.facebook.net", "ads-twitter.com", "analytics.tiktok.com"
    )

    fun isAd(host: String?): Boolean {
        if (!enabled || host == null) return false
        val h = host.lowercase()
        return domains.any { h == it || h.endsWith(".$it") }
    }

    fun block(): WebResourceResponse {
        blockedCount++
        return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
    }
}
