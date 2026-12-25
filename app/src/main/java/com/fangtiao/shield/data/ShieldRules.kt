package com.fangtiao.shield.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.view.inputmethod.InputMethodManager

/**
 * Centralized matching keywords, whitelist, and blacklist rules for 防跳护盾.
 */
object ShieldRules {
    const val MAX_SKIP_TEXT_LENGTH = 8

    // Splash-ad skip keywords (matched only when trimmed text length <= 8)
    val SKIP_KEYWORDS = listOf(
        "跳过广告",
        "关闭广告",
        "跳过"
    )

    // Phrases indicating a third-party app redirect confirmation dialog
    val REDIRECT_DIALOG_PHRASES = listOf(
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
    val CANCEL_BUTTON_KEYWORDS = listOf(
        "取消",
        "拒绝",
        "不允许"
    )

    // Normal usage whitelist (never considered a suspicious jump source or skipped unexpectedly)
    private val STATIC_WHITELIST = setOf(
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

    fun buildWhitelist(context: Context, launcherPackages: Set<String>): Set<String> {
        return STATIC_WHITELIST + launcherPackages + context.packageName
    }

    fun isTransientPackage(packageName: String, inputMethodPackages: Set<String>): Boolean {
        return packageName in TRANSIENT_SYSTEM_PACKAGES || packageName in inputMethodPackages
    }

    fun isSkipCandidateText(raw: CharSequence?): Boolean {
        val text = normalizeText(raw) ?: return false
        if (text.length > MAX_SKIP_TEXT_LENGTH) return false
        return SKIP_KEYWORDS.any { text.contains(it) }
    }

    fun isRedirectDialogText(raw: CharSequence?): Boolean {
        val text = normalizeText(raw) ?: return false
        return REDIRECT_DIALOG_PHRASES.any { text.contains(it) }
    }

    fun isCancelButtonText(raw: CharSequence?): Boolean {
        val text = normalizeText(raw) ?: return false
        if (text.length > 4) return false
        return CANCEL_BUTTON_KEYWORDS.any { text == it || text.contains(it) }
    }

    fun normalizeText(raw: CharSequence?): String? {
        if (raw.isNullOrBlank()) return null
        val normalized = raw.toString()
            .replace('\n', ' ')
            .replace('\r', ' ')
            .replace('\t', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
        return normalized.ifEmpty { null }
    }
}
