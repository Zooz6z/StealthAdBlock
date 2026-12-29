package com.zeyad.stealthadblock

import android.content.SharedPreferences
import org.json.JSONObject

object AdBlockConfig {
    const val PACKAGE_NAME = "com.zeyad.stealthadblock"
    const val PREFS_NAME = "stealth_adblock_prefs"

    const val KEY_MASTER = "enable_master"
    const val KEY_DNS_SINKHOLE = "enable_dns_sinkhole"
    const val KEY_VIEW_COLLAPSE = "enable_view_collapse"
    const val KEY_WEBVIEW_SHIELD = "enable_webview_shield"
    const val KEY_CUSTOM_BLOCK = "custom_blocklist"
    const val KEY_CUSTOM_ALLOW = "custom_whitelist"

    val BUILTIN_AD_DOMAINS: Set<String> = setOf(
        // Google / AdMob / DoubleClick
        "doubleclick.net",
        "googleadservices.com",
        "googlesyndication.com",
        "adservice.google.com",
        "admob.com",
        "pagead2.googlesyndication.com",
        "tpc.googlesyndication.com",
        "googleads.g.doubleclick.net",
        "pubads.g.doubleclick.net",
        "securepubads.g.doubleclick.net",
        "app-measurement.com",
        "firebase-settings.crashlytics.com",
        // Xiaomi / MIUI / HyperOS Ads & Telemetry
        "ad.xiaomi.com",
        "api.ad.xiaomi.com",
        "sdkconfig.ad.xiaomi.com",
        "sdkconfig.ad.intl.xiaomi.com",
        "globalapi.ad.xiaomi.com",
        "new.api.ad.xiaomi.com",
        "test.ad.xiaomi.com",
        "tracking.miui.com",
        "tracking.intl.miui.com",
        "tracking.rus.miui.com",
        "data.mistat.xiaomi.com",
        "data.mistat.intl.xiaomi.com",
        "data.mistat.india.xiaomi.com",
        "data.mistat.rus.xiaomi.com",
        "sa.api.intl.miui.com",
        "abtest.mistat.xiaomi.com",
        "logupdate.avlyun.sec.miui.com",
        "mazu.sec.miui.com",
        // Mobile Ad SDKs
        "unityads.unity3d.com",
        "ads.unity3d.com",
        "applovin.com",
        "applvn.com",
        "vungle.com",
        "ironsrc.com",
        "is.com",
        "supersonicads.com",
        "chartboost.com",
        "inmobi.com",
        "mopub.com",
        "startappservice.com",
        "startappexchange.com",
        "pangle-ads.com",
        "pangolin-sdk-toutiao.com",
        "pangolin-sdk-toutiao-b.com",
        "an.facebook.com",
        "ads.tiktok.com",
        "analytics.tiktok.com",
        "ads.mopub.com",
        "adcolony.com",
        "tapjoy.com",
        "tapjoyads.com",
        "fyber.com",
        "inner-active.mobi",
        "smaato.net",
        "flurry.com",
        "adjust.com",
        "appsflyer.com",
        "branch.io",
        // Web Ad Networks
        "taboola.com",
        "outbrain.com",
        "criteo.com",
        "criteo.net",
        "pubmatic.com",
        "rubiconproject.com",
        "openx.net",
        "adnxs.com",
        "amazon-adsystem.com",
        "moatads.com",
        "scorecardresearch.com",
        "quantserve.com",
        "popads.net",
        "popcash.net",
        "propellerads.com",
        "exoclick.com",
        "mgid.com",
        "revcontent.com",
        "yandexadexchange.net"
    )

    val AD_VIEW_PREFIXES: List<String> = listOf(
        "com.google.android.gms.ads.",
        "com.google.ads.",
        "com.unity3d.services.banners.",
        "com.applovin.adview.",
        "com.applovin.mediation.ads.",
        "com.facebook.ads.AdView",
        "com.facebook.ads.NativeAdLayout",
        "com.bytedance.sdk.openadsdk.",
        "com.ironsource.mediationsdk.IronSourceBannerLayout",
        "com.vungle.ads.VungleBannerView",
        "com.inmobi.ads.InMobiBanner",
        "com.xiaomi.ad.",
        "com.miui.systemAdSolution."
    )

    fun parseDomainLines(raw: String?): Set<String> {
        if (raw.isNullOrBlank()) return emptySet()
        return raw.lineSequence()
            .map { it.trim().lowercase().removePrefix("http://").removePrefix("https://").substringBefore('/') }
            .filter { it.isNotEmpty() && !it.startsWith("#") && it.contains('.') }
            .toSet()
    }

    fun matchesAnyDomain(host: String, domains: Set<String>): Boolean {
        val h = host.trim().lowercase().trimEnd('.')
        if (h.isEmpty()) return false
        if (h in domains) return true
        var idx = h.indexOf('.')
        while (idx != -1 && idx + 1 < h.length) {
            val parent = h.substring(idx + 1)
            if (parent in domains) return true
            idx = h.indexOf('.', idx + 1)
        }
        return false
    }

    fun toJson(prefs: SharedPreferences): String {
        val obj = JSONObject().apply {
            put("schema", "StealthAdBlock-v1")
            put(KEY_MASTER, prefs.getBoolean(KEY_MASTER, true))
            put(KEY_DNS_SINKHOLE, prefs.getBoolean(KEY_DNS_SINKHOLE, true))
            put(KEY_VIEW_COLLAPSE, prefs.getBoolean(KEY_VIEW_COLLAPSE, true))
            put(KEY_WEBVIEW_SHIELD, prefs.getBoolean(KEY_WEBVIEW_SHIELD, true))
            put(KEY_CUSTOM_BLOCK, prefs.getString(KEY_CUSTOM_BLOCK, "") ?: "")
            put(KEY_CUSTOM_ALLOW, prefs.getString(KEY_CUSTOM_ALLOW, "") ?: "")
        }
        return obj.toString(2)
    }

    fun applyJson(prefs: SharedPreferences, raw: String): Boolean {
        return try {
            val obj = JSONObject(raw)
            val ed = prefs.edit()
            if (obj.has(KEY_MASTER)) ed.putBoolean(KEY_MASTER, obj.getBoolean(KEY_MASTER))
            if (obj.has(KEY_DNS_SINKHOLE)) ed.putBoolean(KEY_DNS_SINKHOLE, obj.getBoolean(KEY_DNS_SINKHOLE))
            if (obj.has(KEY_VIEW_COLLAPSE)) ed.putBoolean(KEY_VIEW_COLLAPSE, obj.getBoolean(KEY_VIEW_COLLAPSE))
            if (obj.has(KEY_WEBVIEW_SHIELD)) ed.putBoolean(KEY_WEBVIEW_SHIELD, obj.getBoolean(KEY_WEBVIEW_SHIELD))
            if (obj.has(KEY_CUSTOM_BLOCK)) ed.putString(KEY_CUSTOM_BLOCK, obj.getString(KEY_CUSTOM_BLOCK))
            if (obj.has(KEY_CUSTOM_ALLOW)) ed.putString(KEY_CUSTOM_ALLOW, obj.getString(KEY_CUSTOM_ALLOW))
            ed.apply()
            true
        } catch (_: Throwable) {
            false
        }
    }
}
