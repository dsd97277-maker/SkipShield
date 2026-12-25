package com.fangtiao.shield.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.view.inputmethod.InputMethodManager

/**
 * Centralized high-speed matching rules for splash-ad skipping, ad-SDK resource IDs,
 * anti-jump whitelist/blacklist, and redirect confirmation dialogs.
 */
object ShieldRules {
    const val MAX_SKIP_TEXT_LENGTH = 10
    const val MAX_CANCEL_TEXT_LENGTH = 5

    // Fast native binder search queries (case-insensitive substring match via Android API)
    val FAST_TEXT_QUERIES = arrayOf("跳过", "关闭广告", "skip", "Skip")

    // Exact / strong skip phrases safe even inside super-apps (WeChat / Alipay mini-programs)
    private val STRONG_SKIP_PHRASES = arrayOf(
        "跳过广告",
        "关闭广告",
        "点击跳过",
        "立即跳过",
        "跳过开屏",
        "skip ad",
        "close ad",
        "skipad"
    )

    // General skip keywords matched in all regular apps (trimmed length <= MAX_SKIP_TEXT_LENGTH)
    private val SKIP_KEYWORDS = arrayOf(
        "跳过",
        "关闭广告",
        "skip ad",
        "close ad",
        "skip"
    )

    // Excludes obviously non-ad phrases containing "跳过" / "skip" in normal app UX
    private val SKIP_FALSE_POSITIVE_PHRASES = arrayOf(
        "跳过此步",
        "跳过引导",
        "跳过绑定",
        "跳过登录",
        "跳过验证",
        "跳过更新",
        "跳过片头",
        "跳过片尾",
        "跳过本章",
        "跳过设置",
        "跳过当前"
    )

    // Regex matching countdown tokens paired with "跳过" or "skip" (e.g. "3s跳过", "跳过 5", "5秒跳过", "Skip 3s")
    private val COUNTDOWN_SKIP_REGEX = Regex("(?i)(\\d\\s*(s|秒|后)?\\s*(跳过|skip)|(跳过|skip)\\s*[|·:：(\\[（]?\\s*\\d)")

    // Whitespace normalizer precompiled once
    private val WHITESPACE_REGEX = Regex("\\s+")

    // Well-known splash/ad skip viewIdResourceName substrings (CSJ/GDT/KS/Baidu/SigMob/TopOn/common apps)
    private val AD_SKIP_VIEW_ID_PATTERNS = arrayOf(
        "tt_splash_skip",
        "ksad_splash_skip",
        "ksad_splash_circle",
        "splash_skip",
        "splash_ad_skip",
        "ad_skip",
        "skip_ad",
        "btn_skip",
        "tv_skip",
        "iv_skip",
        "fl_skip",
        "ll_skip",
        "rl_skip",
        "skip_btn",
        "skip_view",
        "skip_text",
        "skip_tv",
        "skip_layout",
        "skip_container",
        "jump_ad",
        "ad_jump",
        "countdown_skip",
        "count_down_skip",
        "splash_close",
        "ad_close",
        "close_ad",
        "splash_count",
        "ad_countdown",
        "mimo_splash_skip",
        "bd_splash_skip",
        "gdt_splash_skip",
        "sigmob_skip",
        "anythink_myoffer_splash_skip",
        "beizi_skip",
        "jad_skip"
    )

    // Phrases indicating a third-party app redirect confirmation dialog
    private val REDIRECT_DIALOG_PHRASES = arrayOf(
        "即将打开",
        "即将跳转",
        "打开第三方",
        "跳转第三方",
        "跳转至",
        "跳转到",
        "离开当前应用",
        "离开当前页面",
        "前往第三方",
        "前往其他应用",
        "将要打开",
        "是否允许打开",
        "请求打开",
        "正在跳转",
        "将打开"
    )

    // Buttons used to reject or dismiss a third-party app redirect dialog
    private val CANCEL_BUTTON_KEYWORDS = arrayOf(
        "取消",
        "拒绝",
        "不允许"
    )

    // Super-apps kept in the anti-jump whitelist, where splash-skipping uses stricter confidence
    // (mini-program ads still get skipped without touching chat bubbles containing "跳过").
    val STRICT_SKIP_PACKAGES = setOf(
        "com.tencent.mm",
        "com.eg.android.AlipayGphone"
    )

    // Core system apps never scanned for splash ads
    private val STATIC_SYSTEM_SKIP_EXCLUDE = setOf(
        "com.android.settings",
        "com.android.systemui"
    )

    // Normal usage whitelist for anti-jump tracking
    private val STATIC_ANTI_JUMP_WHITELIST = setOf(
        "com.android.settings",
        "com.tencent.mm",
        "com.eg.android.AlipayGphone",
        "com.android.systemui"
    )

    // Known OEM launchers kept as a fallback alongside dynamic HOME intent resolution
    private val FALLBACK_LAUNCHERS = setOf(
        "com.android.launcher",
        "com.android.launcher2",
        "com.android.launcher3",
        "com.google.android.apps.nexuslauncher",
        "com.miui.home",
        "com.huawei.android.launcher",
        "com.hihonor.android.launcher",
        "com.oppo.launcher",
        "com.coloros.launcher",
        "com.bbk.launcher2",
        "com.vivo.launcher",
        "com.sec.android.app.launcher",
        "com.oneplus.launcher",
        "com.meizu.flyme.launcher"
    )

    // Transient system overlays / permission dialogs that should not overwrite previous foreground app
    private val TRANSIENT_SYSTEM_PACKAGES = setOf(
        "com.android.systemui",
        "android",
        "com.android.intentresolver",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.lbe.security.miui"
    )

    // Shopping / short-video targets frequently force-launched by ad SDKs
    val BLACKLIST_PACKAGES = setOf(
        "com.taobao.taobao",
        "com.xunmeng.pinduoduo",
        "com.jingdong.app.mall",
        "com.ss.android.ugc.aweme"
    )

    fun resolveLauncherPackages(context: Context): Set<String> {
        val result = mutableSetOf<String>()
        result.addAll(FALLBACK_LAUNCHERS)
        try {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val activities = context.packageManager.queryIntentActivities(
                intent,
                PackageManager.MATCH_DEFAULT_ONLY
            )
            for (info in activities) {
                val pkg = info.activityInfo?.packageName
                if (!pkg.isNullOrBlank()) {
                    result.add(pkg)
                }
            }
            val resolved = context.packageManager.resolveActivity(
                intent,
                PackageManager.MATCH_DEFAULT_ONLY
            )
            resolved?.activityInfo?.packageName?.takeIf { it.isNotBlank() }?.let {
                result.add(it)
            }
        } catch (_: Exception) {
            // Fall back to known launcher package list
        }
        return result
    }

    fun resolveInputMethodPackages(context: Context): Set<String> {
        return try {
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.enabledInputMethodList
                ?.mapNotNull { it.packageName }
                ?.filter { it.isNotBlank() }
                ?.toSet()
                ?: emptySet()
        } catch (_: Exception) {
            emptySet()
        }
    }

    fun buildAntiJumpWhitelist(context: Context, launcherPackages: Set<String>): Set<String> {
        return STATIC_ANTI_JUMP_WHITELIST + launcherPackages + context.packageName
    }

    fun buildSkipExcludedPackages(
        context: Context,
        launcherPackages: Set<String>,
        inputMethodPackages: Set<String>
    ): Set<String> {
        return STATIC_SYSTEM_SKIP_EXCLUDE + launcherPackages + inputMethodPackages + context.packageName
    }

    fun isTransientPackage(packageName: String, inputMethodPackages: Set<String>): Boolean {
        return packageName in TRANSIENT_SYSTEM_PACKAGES || packageName in inputMethodPackages
    }

    /**
     * Matches splash-ad skip text (Chinese + English + countdown patterns) with fast precompiled regex.
     * In strict mode (WeChat / Alipay), requires strong ad phrasing or countdown digits.
     */
    fun isSkipCandidateText(raw: CharSequence?, strictMode: Boolean = false): Boolean {
        val text = normalizeText(raw) ?: return false
        if (text.length > MAX_SKIP_TEXT_LENGTH) return false
        val lower = text.lowercase()

        for (blocked in SKIP_FALSE_POSITIVE_PHRASES) {
            if (lower.contains(blocked)) return false
        }

        if (strictMode) {
            for (strong in STRONG_SKIP_PHRASES) {
                if (lower.contains(strong)) return true
            }
            return COUNTDOWN_SKIP_REGEX.containsMatchIn(lower)
        }

        for (kw in SKIP_KEYWORDS) {
            if (lower.contains(kw)) return true
        }
        return false
    }

    /**
     * Matches exact corner-floating "跳过" style text even in strict super-app mode.
     */
    fun isCornerSkipText(raw: CharSequence?): Boolean {
        val text = normalizeText(raw) ?: return false
        if (text.length > MAX_SKIP_TEXT_LENGTH) return false
        val lower = text.lowercase()
        for (blocked in SKIP_FALSE_POSITIVE_PHRASES) {
            if (lower.contains(blocked)) return false
        }
        return lower == "跳过" || lower == "skip" || isSkipCandidateText(raw, strictMode = true)
    }

    /**
     * Matches known splash/ad SDK skip button resource IDs (catches icon-only & custom canvas skip views).
     */
    fun isSkipResourceId(viewId: String?): Boolean {
        if (viewId.isNullOrBlank()) return false
        val idPart = viewId.substringAfter(":id/", viewId).lowercase()
        for (pattern in AD_SKIP_VIEW_ID_PATTERNS) {
            if (idPart.contains(pattern)) return true
        }
        return false
    }

    fun isRedirectDialogText(raw: CharSequence?): Boolean {
        val text = normalizeText(raw) ?: return false
        for (phrase in REDIRECT_DIALOG_PHRASES) {
            if (text.contains(phrase)) return true
        }
        return false
    }

    fun isCancelButtonText(raw: CharSequence?): Boolean {
        val text = normalizeText(raw) ?: return false
        if (text.length > MAX_CANCEL_TEXT_LENGTH) return false
        for (kw in CANCEL_BUTTON_KEYWORDS) {
            if (text == kw || text.contains(kw)) return true
        }
        return false
    }

    fun normalizeText(raw: CharSequence?): String? {
        if (raw.isNullOrBlank()) return null
        val s = raw.toString()
        if (s.length > 64) {
            // Fast path: long prose cannot match skip/cancel buttons; still allow redirect dialog check
            return s.trim().ifEmpty { null }
        }
        val normalized = WHITESPACE_REGEX.replace(s, " ").trim()
        return normalized.ifEmpty { null }
    }
}
