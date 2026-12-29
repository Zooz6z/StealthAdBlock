package com.zeyad.stealthadblock

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    companion object {
        private const val REQ_EXPORT_JSON = 2001
        private const val REQ_IMPORT_JSON = 2002
    }

    private var isWorldReadable = true
    private lateinit var prefs: SharedPreferences

    private lateinit var masterSw: Switch
    private lateinit var dnsSw: Switch
    private lateinit var viewCollapseSw: Switch
    private lateinit var webViewSw: Switch
    private lateinit var customBlockInput: EditText
    private lateinit var customAllowInput: EditText
    private lateinit var dnsStatusTv: TextView

    // Hooked by StealthAdBlockHook to return true when active in Vector/LSPosed
    private fun isModuleActive(): Boolean = false

    @Suppress("DEPRECATION")
    private fun openPrefs(): SharedPreferences {
        return try {
            getSharedPreferences(AdBlockConfig.PREFS_NAME, Context.MODE_WORLD_READABLE)
        } catch (_: SecurityException) {
            isWorldReadable = false
            getSharedPreferences(AdBlockConfig.PREFS_NAME, Context.MODE_PRIVATE)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        prefs = openPrefs()
        val active = isModuleActive()

        val isDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

        val bgColor = if (isDark) Color.parseColor("#0B0F17") else Color.parseColor("#EEF3F9")
        val cardBg = if (isDark) Color.parseColor("#CC161E2E") else Color.parseColor("#D9FFFFFF")
        val cardStroke = if (isDark) Color.parseColor("#33FFFFFF") else Color.parseColor("#80FFFFFF")
        val inputBg = if (isDark) Color.parseColor("#990D1320") else Color.parseColor("#CCF2F6FC")
        val textPrimary = if (isDark) Color.parseColor("#F5F8FF") else Color.parseColor("#0F172A")
        val textSecondary = if (isDark) Color.parseColor("#94A3B8") else Color.parseColor("#475569")
        val accent = Color.parseColor("#0A84FF")
        val green = Color.parseColor("#30D158")
        val orange = Color.parseColor("#FF9F0A")
        val red = Color.parseColor("#FF453A")

        window.statusBarColor = bgColor
        window.navigationBarColor = bgColor

        fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

        fun glassCard(): LinearLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(16))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(24).toFloat()
                setColor(cardBg)
                setStroke(dp(1), cardStroke)
            }
            elevation = dp(4).toFloat()
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14) }
        }

        fun sectionTitle(label: String): TextView = TextView(this).apply {
            text = label
            textSize = 14.5f
            setTextColor(textSecondary)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }

        fun switchRow(title: String, subtitle: String? = null): Pair<LinearLayout, Switch> {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
            }
            val textCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val tv = TextView(this).apply {
                text = title
                textSize = 15.5f
                setTextColor(textPrimary)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            }
            textCol.addView(tv)
            if (subtitle != null) {
                val sub = TextView(this).apply {
                    text = subtitle
                    textSize = 12f
                    setTextColor(textSecondary)
                }
                textCol.addView(sub)
            }
            val sw = Switch(this)
            row.addView(textCol)
            row.addView(sw)
            return Pair(row, sw)
        }

        fun pillButton(label: String, color: Int, onClick: () -> Unit): TextView = TextView(this).apply {
            text = label
            textSize = 13f
            setTextColor(color)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(10), dp(10), dp(10))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(16).toFloat()
                setColor(Color.argb(28, Color.red(color), Color.green(color), Color.blue(color)))
                setStroke(dp(1), Color.argb(95, Color.red(color), Color.green(color), Color.blue(color)))
            }
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(6)
            }
            setOnClickListener { onClick() }
        }

        fun multiLineInput(hintText: String): EditText = EditText(this).apply {
            hint = hintText
            minLines = 3
            maxLines = 6
            gravity = Gravity.TOP
            setTextColor(textPrimary)
            setHintTextColor(textSecondary)
            textSize = 13.5f
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(16).toFloat()
                setColor(inputBg)
                setStroke(dp(1), cardStroke)
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(4); bottomMargin = dp(10) }
        }

        fun runRootAsync(action: () -> RootDnsHelper.RootResult) {
            Thread {
                val res = action()
                val currentDns = RootDnsHelper.getCurrentPrivateDns()
                runOnUiThread {
                    dnsStatusTv.text = "الـ Private DNS الحالي: $currentDns"
                    Toast.makeText(this, res.message, Toast.LENGTH_LONG).show()
                }
            }.start()
        }

        val root = ScrollView(this).apply {
            setBackgroundColor(bgColor)
            isFillViewport = true
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(22), dp(18), dp(36))
        }

        // Title & Status
        container.addView(TextView(this).apply {
            text = "Stealth AdBlock"
            textSize = 26f
            setTextColor(textPrimary)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        })
        container.addView(TextView(this).apply {
            text = if (active && isWorldReadable) {
                "● مفعّل في Vector — الحماية المتخفية شغالة (${AdBlockConfig.BUILTIN_AD_DOMAINS.size} دومين مدمج)"
            } else {
                "● فعّل الموديول في Vector للتطبيقات (أو استخدم أدوات الـ Root تحت فورًا)"
            }
            textSize = 13f
            setTextColor(if (active && isWorldReadable) green else orange)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(16).toFloat()
                setColor(if (active && isWorldReadable) Color.argb(30, 48, 209, 88) else Color.argb(30, 255, 159, 10))
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8); bottomMargin = dp(16) }
        })

        // Layer 1: Root Private DNS & Xiaomi Ad Disabler (Zero VPN!)
        val rootCard = glassCard()
        rootCard.addView(sectionTitle("حماية النظام بالروت (بدون VPN وبدون ريبوت)"))
        dnsStatusTv = TextView(this).apply {
            text = "الـ Private DNS الحالي: جاري الفحص..."
            textSize = 13f
            setTextColor(textPrimary)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }
        rootCard.addView(dnsStatusTv)

        val dnsRow1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }
        dnsRow1.addView(pillButton("AdGuard DNS", accent) {
            runRootAsync { RootDnsHelper.setPrivateDns("dns.adguard-dns.com") }
        })
        dnsRow1.addView(pillButton("Mullvad AdBlock", accent) {
            runRootAsync { RootDnsHelper.setPrivateDns("adblock.dns.mullvad.net") }
        })

        val dnsRow2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }
        dnsRow2.addView(pillButton("ControlD", accent) {
            runRootAsync { RootDnsHelper.setPrivateDns("p2.freedns.controld.com") }
        })
        dnsRow2.addView(pillButton("إيقاف DNS", orange) {
            runRootAsync { RootDnsHelper.setPrivateDns(null) }
        })

        val xiaomiRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        xiaomiRow.addView(pillButton("تعطيل إعلانات شاومي (msa)", red) {
            runRootAsync { RootDnsHelper.disableXiaomiAds() }
        })
        xiaomiRow.addView(pillButton("استعادة خدمات شاومي", green) {
            runRootAsync { RootDnsHelper.restoreXiaomiAds() }
        })

        rootCard.addView(dnsRow1)
        rootCard.addView(dnsRow2)
        rootCard.addView(xiaomiRow)
        container.addView(rootCard)

        // Layer 2: LSPosed Stealth Hooks
        val hookCard = glassCard()
        hookCard.addView(sectionTitle("طبقات الحجب المتخفي (Vector / LSPosed)"))
        val (mRow, mSw) = switchRow("تفعيل مانع الإعلانات المتخفي")
        val (dRow, dSw) = switchRow("حجب DNS داخل التطبيقات (InetAddress Sinkhole)", "يمنع طلبات شبكات الإعلانات قبل خروجها")
        val (vRow, vSw) = switchRow("إخفاء بانرات الإعلانات الفارغة (Ad View Collapse)", "يحذف الفراغ الأبيض مكان إعلانات AdMob/Unity/AppLovin")
        val (wRow, wSw) = switchRow("درع WebView وتخطي كاشف مانع الإعلانات", "يحجب إعلانات المتصفح الداخلي ويخفي رسائل Anti-AdBlock")
        masterSw = mSw
        dnsSw = dSw
        viewCollapseSw = vSw
        webViewSw = wSw
        hookCard.addView(mRow)
        hookCard.addView(dRow)
        hookCard.addView(vRow)
        hookCard.addView(wRow)
        container.addView(hookCard)

        // Custom Lists Card
        val listsCard = glassCard()
        listsCard.addView(sectionTitle("قوائم مخصصة (دومين في كل سطر)"))
        listsCard.addView(TextView(this).apply {
            text = "دومينات إضافية للحجب (Blocklist):"
            textSize = 13f
            setTextColor(textPrimary)
        })
        customBlockInput = multiLineInput("مثال:\nads.example.com\ntracker.site.net")
        listsCard.addView(customBlockInput)

        listsCard.addView(TextView(this).apply {
            text = "استثناءات مسموح بها (Whitelist):"
            textSize = 13f
            setTextColor(textPrimary)
        })
        customAllowInput = multiLineInput("مثال:\napi.allowed-site.com")
        listsCard.addView(customAllowInput)

        val jsonRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        jsonRow.addView(pillButton("تصدير JSON", accent) {
            savePrefs(silent = true)
            val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "application/json"
                putExtra(Intent.EXTRA_TITLE, "stealth_adblock_rules.json")
            }
            startActivityForResult(intent, REQ_EXPORT_JSON)
        })
        jsonRow.addView(pillButton("استيراد JSON", green) {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
            }
            startActivityForResult(intent, REQ_IMPORT_JSON)
        })
        listsCard.addView(jsonRow)
        container.addView(listsCard)

        // Save button
        container.addView(Button(this).apply {
            text = "حفظ الإعدادات"
            textSize = 16f
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            isAllCaps = false
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(20).toFloat()
                setColor(accent)
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setOnClickListener { savePrefs(silent = false) }
        })

        root.addView(container)
        setContentView(root)
        loadPrefs()

        // Async check current Private DNS status
        Thread {
            val currentDns = RootDnsHelper.getCurrentPrivateDns()
            runOnUiThread { dnsStatusTv.text = "الـ Private DNS الحالي: $currentDns" }
        }.start()
    }

    private fun loadPrefs() {
        masterSw.isChecked = prefs.getBoolean(AdBlockConfig.KEY_MASTER, true)
        dnsSw.isChecked = prefs.getBoolean(AdBlockConfig.KEY_DNS_SINKHOLE, true)
        viewCollapseSw.isChecked = prefs.getBoolean(AdBlockConfig.KEY_VIEW_COLLAPSE, true)
        webViewSw.isChecked = prefs.getBoolean(AdBlockConfig.KEY_WEBVIEW_SHIELD, true)
        customBlockInput.setText(prefs.getString(AdBlockConfig.KEY_CUSTOM_BLOCK, ""))
        customAllowInput.setText(prefs.getString(AdBlockConfig.KEY_CUSTOM_ALLOW, ""))
    }

    private fun savePrefs(silent: Boolean) {
        prefs.edit()
            .putBoolean(AdBlockConfig.KEY_MASTER, masterSw.isChecked)
            .putBoolean(AdBlockConfig.KEY_DNS_SINKHOLE, dnsSw.isChecked)
            .putBoolean(AdBlockConfig.KEY_VIEW_COLLAPSE, viewCollapseSw.isChecked)
            .putBoolean(AdBlockConfig.KEY_WEBVIEW_SHIELD, webViewSw.isChecked)
            .putString(AdBlockConfig.KEY_CUSTOM_BLOCK, customBlockInput.text.toString())
            .putString(AdBlockConfig.KEY_CUSTOM_ALLOW, customAllowInput.text.toString())
            .apply()
        if (!silent) {
            Toast.makeText(
                this,
                "تم الحفظ! اعمل Force Stop للتطبيقات المختارة في Vector للتطبيق فورًا.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    @Deprecated("Lightweight Activity result without AndroidX ActivityResult overhead")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri: Uri = data?.data ?: return
        when (requestCode) {
            REQ_EXPORT_JSON -> {
                runCatching {
                    contentResolver.openOutputStream(uri)?.use {
                        it.write(AdBlockConfig.toJson(prefs).toByteArray(Charsets.UTF_8))
                    }
                    Toast.makeText(this, "تم تصدير القواعد بنجاح!", Toast.LENGTH_SHORT).show()
                }
            }
            REQ_IMPORT_JSON -> {
                runCatching {
                    val raw = contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    if (!raw.isNullOrBlank() && AdBlockConfig.applyJson(prefs, raw)) {
                        loadPrefs()
                        Toast.makeText(this, "تم استيراد القواعد بنجاح!", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(this, "ملف JSON غير صالح", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }
}
