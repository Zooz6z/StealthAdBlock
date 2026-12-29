package com.zeyad.stealthadblock

import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XC_MethodReplacement
import de.robv.android.xposed.XSharedPreferences
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage
import java.io.ByteArrayInputStream
import java.net.InetAddress
import java.net.UnknownHostException

class StealthAdBlockHook : IXposedHookLoadPackage {

    companion object {
        private const val TAG = "StealthAdBlock"
        private const val ANTI_ADBLOCK_JS =
            "(function(){try{" +
                "window.canRunAds=true;window.isAdBlockActive=false;window.adblock=false;" +
                "var s=document.createElement('style');" +
                "s.textContent='[id*=\"adblock\" i],[class*=\"adblock\" i],[class*=\"ad-banner\" i],[id*=\"google_ads_iframe\" i],ins.adsbygoogle{display:none!important;height:0!important;visibility:hidden!important;}';" +
                "(document.head||document.documentElement).appendChild(s);" +
                "}catch(e){}})();"
    }

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName == AdBlockConfig.PACKAGE_NAME) {
            runCatching {
                XposedHelpers.findAndHookMethod(
                    "${AdBlockConfig.PACKAGE_NAME}.MainActivity",
                    lpparam.classLoader,
                    "isModuleActive",
                    XC_MethodReplacement.returnConstant(true)
                )
            }
            return
        }

        // Strict safety guard: never touch core system or SystemUI
        if (lpparam.packageName == "android" || lpparam.packageName == "com.android.systemui") {
            return
        }

        val prefs = XSharedPreferences(AdBlockConfig.PACKAGE_NAME, AdBlockConfig.PREFS_NAME).apply {
            makeWorldReadable()
            reload()
        }

        if (!prefs.getBoolean(AdBlockConfig.KEY_MASTER, true)) return

        val enableDns = prefs.getBoolean(AdBlockConfig.KEY_DNS_SINKHOLE, true)
        val enableViewCollapse = prefs.getBoolean(AdBlockConfig.KEY_VIEW_COLLAPSE, true)
        val enableWebView = prefs.getBoolean(AdBlockConfig.KEY_WEBVIEW_SHIELD, true)

        val allowSet = AdBlockConfig.parseDomainLines(prefs.getString(AdBlockConfig.KEY_CUSTOM_ALLOW, ""))
        val blockSet = AdBlockConfig.BUILTIN_AD_DOMAINS +
            AdBlockConfig.parseDomainLines(prefs.getString(AdBlockConfig.KEY_CUSTOM_BLOCK, ""))

        fun isBlockedHost(host: String?): Boolean {
            if (host.isNullOrBlank()) return false
            if (allowSet.isNotEmpty() && AdBlockConfig.matchesAnyDomain(host, allowSet)) return false
            return AdBlockConfig.matchesAnyDomain(host, blockSet)
        }

        if (enableDns) {
            installDnsSinkholeHooks(::isBlockedHost)
        }
        if (enableViewCollapse) {
            installAdViewCollapseHooks()
        }
        if (enableWebView) {
            installWebViewShieldHooks(::isBlockedHost)
        }

        XposedBridge.log(
            "$TAG: Active in ${lpparam.packageName} " +
                "(DNS=$enableDns, ViewCollapse=$enableViewCollapse, WebView=$enableWebView)"
        )
    }

    private fun installDnsSinkholeHooks(isBlockedHost: (String?) -> Boolean) {
        val dnsHook = object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                try {
                    val host = param.args.firstOrNull() as? String ?: return
                    if (isBlockedHost(host)) {
                        param.throwable = UnknownHostException("Blocked by StealthAdBlock: $host")
                    }
                } catch (_: Throwable) {
                }
            }
        }
        runCatching {
            XposedHelpers.findAndHookMethod(InetAddress::class.java, "getByName", String::class.java, dnsHook)
        }
        runCatching {
            XposedHelpers.findAndHookMethod(InetAddress::class.java, "getAllByName", String::class.java, dnsHook)
        }
    }

    private fun installAdViewCollapseHooks() {
        runCatching {
            XposedHelpers.findAndHookMethod(
                ViewGroup::class.java,
                "addView",
                View::class.java,
                Int::class.javaPrimitiveType,
                ViewGroup.LayoutParams::class.java,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        try {
                            val child = param.args.firstOrNull() as? View ?: return
                            val clsName = child.javaClass.name
                            if (AdBlockConfig.AD_VIEW_PREFIXES.any { clsName.startsWith(it) }) {
                                child.visibility = View.GONE
                                (param.args.getOrNull(2) as? ViewGroup.LayoutParams)?.let { lp ->
                                    lp.width = 0
                                    lp.height = 0
                                }
                            }
                        } catch (_: Throwable) {
                        }
                    }
                }
            )
        }
    }

    private fun installWebViewShieldHooks(isBlockedHost: (String?) -> Boolean) {
        fun emptyResponse(): WebResourceResponse = WebResourceResponse(
            "text/plain",
            "utf-8",
            200,
            "OK",
            emptyMap(),
            ByteArrayInputStream(ByteArray(0))
        )

        runCatching {
            XposedHelpers.findAndHookMethod(
                WebViewClient::class.java,
                "shouldInterceptRequest",
                WebView::class.java,
                WebResourceRequest::class.java,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        try {
                            val req = param.args.getOrNull(1) as? WebResourceRequest ?: return
                            val host = req.url?.host
                            if (isBlockedHost(host)) {
                                param.result = emptyResponse()
                            }
                        } catch (_: Throwable) {
                        }
                    }
                }
            )
        }

        runCatching {
            XposedHelpers.findAndHookMethod(
                WebViewClient::class.java,
                "shouldInterceptRequest",
                WebView::class.java,
                String::class.java,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        try {
                            val url = param.args.getOrNull(1) as? String ?: return
                            val host = runCatching { Uri.parse(url).host }.getOrNull()
                            if (isBlockedHost(host)) {
                                param.result = emptyResponse()
                            }
                        } catch (_: Throwable) {
                        }
                    }
                }
            )
        }

        runCatching {
            XposedHelpers.findAndHookMethod(
                WebViewClient::class.java,
                "onPageFinished",
                WebView::class.java,
                String::class.java,
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        try {
                            val webView = param.args.firstOrNull() as? WebView ?: return
                            webView.evaluateJavascript(ANTI_ADBLOCK_JS, null)
                        } catch (_: Throwable) {
                        }
                    }
                }
            )
        }
    }
}
