package com.fangtiao.shield.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ComponentName
import android.content.Context
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.util.DisplayMetrics
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import com.fangtiao.shield.data.ShieldPrefs
import com.fangtiao.shield.data.ShieldRules
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.ArrayDeque

/**
 * AccessibilityService providing:
 * 1. Auto-skip for splash screen ads via ACTION_CLICK or dispatchGesture fallback.
 * 2. Instant back-navigation blocking when a non-whitelisted app force-opens a blacklisted app.
 * 3. Automatic dismissal of third-party redirect confirmation dialogs.
 */
class ShieldAccessibilityService : AccessibilityService() {

    private val mainHandler = Handler(Looper.getMainLooper())

    private var launcherPackages: Set<String> = emptySet()
    private var inputMethodPackages: Set<String> = emptySet()
    private var whitelistPackages: Set<String> = emptySet()

    private var lastForegroundPackage: String? = null
    private var lastJumpBlockTime: Long = 0L
    private var lastSkipActionTime: Long = 0L
    private var lastDialogCancelTime: Long = 0L
    private var lastContentScanTime: Long = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        ShieldPrefs.ensureLoaded(this)
        refreshPackageCaches()
        _isServiceConnected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        val eventType = event.eventType
        if (eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        ) {
            return
        }

        val currentPkg = event.packageName?.toString()?.takeIf { it.isNotBlank() } ?: return
        if (currentPkg == packageName) {
            if (eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                lastForegroundPackage = currentPkg
            }
            return
        }

        val autoSkipEnabled = ShieldPrefs.isAutoSkipEnabled(this)
        val antiJumpEnabled = ShieldPrefs.isAntiJumpEnabled(this)
        if (!autoSkipEnabled && !antiJumpEnabled) {
            if (eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
                !ShieldRules.isTransientPackage(currentPkg, inputMethodPackages)
            ) {
                lastForegroundPackage = currentPkg
            }
            return
        }

        val now = System.currentTimeMillis()

        if (eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            handleWindowStateChanged(currentPkg, now, antiJumpEnabled)
        } else {
            // Throttle rapid content-changed bursts from animated splash screens
            if (now - lastContentScanTime < CONTENT_SCAN_THROTTLE_MS) {
                return
            }
            lastContentScanTime = now
        }

        // Skip node inspection when a back-navigation block just fired
        if (antiJumpEnabled && now - lastJumpBlockTime < POST_BLOCK_SUPPRESS_MS) {
            return
        }

        val root = rootInActiveWindow ?: return
        try {
            // 1. Auto-cancel third-party app redirect confirmation dialogs
            if (antiJumpEnabled && now - lastDialogCancelTime >= DIALOG_CANCEL_COOLDOWN_MS) {
                if (tryCancelRedirectDialog(root)) {
                    lastDialogCancelTime = System.currentTimeMillis()
                    ShieldPrefs.incrementDialogCancelCount(this)
                    return
                }
            }

            // 2. Auto-skip splash screen ads outside whitelisted system/core apps
            if (autoSkipEnabled &&
                currentPkg !in whitelistPackages &&
                currentPkg !in inputMethodPackages &&
                now - lastSkipActionTime >= SKIP_ACTION_COOLDOWN_MS
            ) {
                if (trySkipSplashAd(root)) {
                    lastSkipActionTime = System.currentTimeMillis()
                    ShieldPrefs.incrementSkipCount(this)
                }
            }
        } finally {
            recycleSafely(root)
        }
    }

    private fun handleWindowStateChanged(
        currentPkg: String,
        now: Long,
        antiJumpEnabled: Boolean
    ) {
        if (ShieldRules.isTransientPackage(currentPkg, inputMethodPackages)) {
            return
        }

        val prevPkg = lastForegroundPackage
        if (antiJumpEnabled &&
            prevPkg != null &&
            prevPkg != currentPkg &&
            prevPkg !in whitelistPackages &&
            currentPkg in ShieldRules.BLACKLIST_PACKAGES
        ) {
            if (now - lastJumpBlockTime >= JUMP_BLOCK_COOLDOWN_MS) {
                lastJumpBlockTime = now
                performGlobalAction(GLOBAL_ACTION_BACK)
                ShieldPrefs.incrementJumpBlockCount(this)
                showBlockedToast()
            }
            // Keep prevPkg so repeated forced-jump attempts from the same source app stay blocked
            return
        }

        lastForegroundPackage = currentPkg
    }

    private fun trySkipSplashAd(root: AccessibilityNodeInfo): Boolean {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0

        try {
            while (queue.isNotEmpty() && visited < MAX_VISITED_NODES) {
                val node = queue.removeFirst()
                visited++
                try {
                    if (!node.isVisibleToUser) continue

                    val matches = ShieldRules.isSkipCandidateText(node.text) ||
                        ShieldRules.isSkipCandidateText(node.contentDescription)

                    if (matches && performClickOrGesture(node)) {
                        return true
                    }

                    enqueueChildren(node, queue)
                } finally {
                    if (node !== root) {
                        recycleSafely(node)
                    }
                }
            }
        } finally {
            while (queue.isNotEmpty()) {
                val remaining = queue.removeFirst()
                if (remaining !== root) {
                    recycleSafely(remaining)
                }
            }
        }
        return false
    }

    private fun tryCancelRedirectDialog(root: AccessibilityNodeInfo): Boolean {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        var hasRedirectWarning = false
        val cancelCandidates = mutableListOf<AccessibilityNodeInfo>()

        try {
            while (queue.isNotEmpty() && visited < MAX_VISITED_NODES) {
                val node = queue.removeFirst()
                visited++
                var keepNode = false
                try {
                    if (!node.isVisibleToUser) continue

                    if (!hasRedirectWarning) {
                        if (ShieldRules.isRedirectDialogText(node.text) ||
                            ShieldRules.isRedirectDialogText(node.contentDescription)
                        ) {
                            hasRedirectWarning = true
                        }
                    }

                    if (ShieldRules.isCancelButtonText(node.text) ||
                        ShieldRules.isCancelButtonText(node.contentDescription)
                    ) {
                        cancelCandidates.add(node)
                        keepNode = true
                    }

                    enqueueChildren(node, queue)
                } finally {
                    if (!keepNode && node !== root) {
                        recycleSafely(node)
                    }
                }
            }

            if (hasRedirectWarning) {
                // Prefer clickable cancel buttons first, then fall back to gesture tap
                val ordered = cancelCandidates.sortedByDescending { it.isClickable }
                for (candidate in ordered) {
                    if (performClickOrGesture(candidate)) {
                        return true
                    }
                }
            }
            return false
        } finally {
            for (candidate in cancelCandidates) {
                if (candidate !== root) {
                    recycleSafely(candidate)
                }
            }
            while (queue.isNotEmpty()) {
                val remaining = queue.removeFirst()
                if (remaining !== root) {
                    recycleSafely(remaining)
                }
            }
        }
    }

    private fun enqueueChildren(
        parent: AccessibilityNodeInfo,
        queue: ArrayDeque<AccessibilityNodeInfo>
    ) {
        val childCount = parent.childCount
        for (i in 0 until childCount) {
            val child = parent.getChild(i) ?: continue
            queue.add(child)
        }
    }

    /**
     * Prefers native ACTION_CLICK when clickable; otherwise taps boundsInScreen center via dispatchGesture.
     */
    private fun performClickOrGesture(node: AccessibilityNodeInfo): Boolean {
        if (node.isClickable && node.isEnabled) {
            val clicked = node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            if (clicked) {
                return true
            }
        }
        return tapNodeBoundsCenter(node)
    }

    private fun tapNodeBoundsCenter(node: AccessibilityNodeInfo): Boolean {
        val rect = Rect()
        node.getBoundsInScreen(rect)
        if (rect.isEmpty || rect.width() <= 0 || rect.height() <= 0) {
            return false
        }

        val metrics: DisplayMetrics = resources.displayMetrics
        val cx = rect.exactCenterX().coerceIn(1f, (metrics.widthPixels - 1).coerceAtLeast(1).toFloat())
        val cy = rect.exactCenterY().coerceIn(1f, (metrics.heightPixels - 1).coerceAtLeast(1).toFloat())

        val path = Path().apply {
            moveTo(cx, cy)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, TAP_DURATION_MS)
        val gesture = GestureDescription.Builder()
            .addStroke(stroke)
            .build()

        return try {
            dispatchGesture(gesture, null, null)
        } catch (_: Exception) {
            false
        }
    }

    private fun showBlockedToast() {
        mainHandler.post {
            Toast.makeText(
                applicationContext,
                "已拦截广告自动跳转",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun refreshPackageCaches() {
        launcherPackages = ShieldRules.resolveLauncherPackages(this)
        inputMethodPackages = ShieldRules.resolveInputMethodPackages(this)
        whitelistPackages = ShieldRules.buildWhitelist(this, launcherPackages)
    }

    private fun recycleSafely(node: AccessibilityNodeInfo) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            @Suppress("DEPRECATION")
            try {
                node.recycle()
            } catch (_: Exception) {
                // Ignore already-recycled nodes
            }
        }
    }

    override fun onInterrupt() {
        // No-op
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        _isServiceConnected.value = false
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        _isServiceConnected.value = false
        super.onDestroy()
    }

    companion object {
        private const val MAX_VISITED_NODES = 350
        private const val CONTENT_SCAN_THROTTLE_MS = 160L
        private const val SKIP_ACTION_COOLDOWN_MS = 1000L
        private const val DIALOG_CANCEL_COOLDOWN_MS = 1200L
        private const val JUMP_BLOCK_COOLDOWN_MS = 1500L
        private const val POST_BLOCK_SUPPRESS_MS = 400L
        private const val TAP_DURATION_MS = 50L

        private val _isServiceConnected = MutableStateFlow(false)
        val isServiceConnected: StateFlow<Boolean> = _isServiceConnected.asStateFlow()

        /**
         * Checks system settings in addition to live service connection state.
         */
        fun isServiceEnabledInSettings(context: Context): Boolean {
            val expectedComponent = ComponentName(context, ShieldAccessibilityService::class.java)
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false

            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(enabledServices)
            while (splitter.hasNext()) {
                val componentNameString = splitter.next()
                val enabledComponent = ComponentName.unflattenFromString(componentNameString)
                if (enabledComponent != null && enabledComponent == expectedComponent) {
                    return true
                }
            }
            return false
        }
    }
}
