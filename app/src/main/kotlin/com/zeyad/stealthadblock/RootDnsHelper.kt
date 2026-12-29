package com.zeyad.stealthadblock

object RootDnsHelper {

    data class RootResult(val ok: Boolean, val message: String)

    fun runSu(command: String): RootResult {
        return try {
            val proc = Runtime.getRuntime().exec(arrayOf("su", "-c", command))
            val out = proc.inputStream.bufferedReader().use { it.readText() }.trim()
            val err = proc.errorStream.bufferedReader().use { it.readText() }.trim()
            val code = proc.waitFor()
            if (code == 0) {
                RootResult(true, out.ifEmpty { "تم التنفيذ بنجاح" })
            } else {
                RootResult(false, err.ifEmpty { "فشل التنفيذ (كود $code) — تأكد من منح صلاحية Root في KernelSU" })
            }
        } catch (t: Throwable) {
            RootResult(false, "تعذر الحصول على Root: ${t.message}")
        }
    }

    fun setPrivateDns(hostname: String?): RootResult {
        return if (hostname.isNullOrBlank()) {
            runSu(
                "settings put global private_dns_mode off; " +
                    "settings delete global private_dns_specifier; " +
                    "ndc resolver flushdefaultif 2>/dev/null || true"
            )
        } else {
            runSu(
                "settings put global private_dns_mode hostname && " +
                    "settings put global private_dns_specifier $hostname && " +
                    "(ndc resolver flushdefaultif 2>/dev/null || true)"
            )
        }
    }

    fun getCurrentPrivateDns(): String {
        val mode = runSu("settings get global private_dns_mode").message
        if (mode != "hostname") return "غير مفعّل ($mode)"
        val host = runSu("settings get global private_dns_specifier").message
        return host.ifEmpty { "غير محدد" }
    }

    fun disableXiaomiAds(): RootResult {
        val cmd = """
            pm disable-user --user 0 com.miui.msa.global 2>/dev/null || true
            pm disable-user --user 0 com.miui.systemAdSolution 2>/dev/null || true
            pm disable-user --user 0 com.miui.analytics 2>/dev/null || true
            settings put global personalized_ad_enabled 0 2>/dev/null || true
            settings put secure upload_log_pref 0 2>/dev/null || true
            echo "تم تعطيل إعلانات شاومي (msa + analytics + systemAdSolution)"
        """.trimIndent()
        return runSu(cmd)
    }

    fun restoreXiaomiAds(): RootResult {
        val cmd = """
            pm enable com.miui.msa.global 2>/dev/null || true
            pm enable com.miui.systemAdSolution 2>/dev/null || true
            pm enable com.miui.analytics 2>/dev/null || true
            echo "تم استعادة خدمات شاومي الافتراضية"
        """.trimIndent()
        return runSu(cmd)
    }
}
