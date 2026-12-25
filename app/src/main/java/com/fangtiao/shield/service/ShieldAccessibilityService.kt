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
import android.view.accessibility.AccessibilityWindowInfo
import android.widget.Toast
import com.fangtiao.shield.data.ShieldPrefs
import com.fangtiao.shield.data.ShieldRules
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.ArrayDeque

/**
 * High-speed AccessibilityService providing:
 * 1. Instant splash-ad skipping across all apps (including WeChat/Alipay mini-programs):
 *    - Zero-delay burst scanning (+50ms..+1400ms) on app launch / window switch
 *    - 3-tier lookup: event.source O(1) -> native findAccessibilityNodeInfosByText -> reverse overlay scan + ad-SDK viewId matching
 *    - Instant ACTION_CLICK on node or compact clickable ancestor, falling back to 20ms dispatchGesture
 * 2. Instant anti-jump blocking: performs GLOBAL_ACTION_BACK before stats/toast work
 * 3. Automatic dismissal of third-party redirect confirmation dialogs
 */
class ShieldAccessibilityService : AccessibilityService() {

    private val mainHandler = Handler(Looper.getMainLooper())

    private var launcherPackages: Set<String> = emptySet()
    private var inputMethodPackages: Set<String> = emptySet()
    private var antiJumpWhitelist: Set<String> = emptySet()
    private var skipExcludedPackages: Set<String> = emptySet()

    private var lastForegroundPackage: String? = null
    private var burstPackage: String? = null
    private var burstStartTime: Long = 0L

    private var lastJumpBlockTime: Long = 0L
    private var lastSkipAttemptTime: Long = 0L
    private var lastSkipCountedTime: Long = 0L
    private var lastSkipCountedPackage: String? = null
    private var lastDialogCancelTime: Long = 0L
    private var lastContentScanTime: Long = 0L

    private val burstScanRunnables = mutableListOf<Runnable>()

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
                cancelBurstScans()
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

        // 1. Highest priority: instant anti-jump back action before any tree traversal
        if (antiJumpEnabled) {
            val blocked = checkAndBlockRedirect(currentPkg, eventType, now)
            if (blocked) {
                cancelBurstScans()
                return
            }
        }

        if (eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val isTransient = ShieldRules.isTransientPackage(currentPkg, inputMethodPackages)
            if (!isTransient) {
                val switchedApp = currentPkg != lastForegroundPackage
                lastForegroundPackage = currentPkg
                if (switchedApp && autoSkipEnabled && currentPkg !in skipExcludedPackages) {
                    armSplashBurst(currentPkg, now)
                }
            }
        } else {
            val inBurst = isInBurstWindow(currentPkg, now)
            val throttle = if (inBurst) BURST_CONTENT_THROTTLE_MS else NORMAL_CONTENT_THROTTLE_MS
            if (now - lastContentScanTime < throttle) {
                return
            }
            lastContentScanTime = now
        }

        // Brief post-back guard so we don't accidentally click while exiting a blocked app
        if (antiJumpEnabled && now - lastJumpBlockTime < POST_BLOCK_SUPPRESS_MS) {
            return
        }

        val inBurst = isInBurstWindow(currentPkg, now)

        // 2. Try splash-ad skip first (especially crucial during the first frames of app launch)
        if (autoSkipEnabled &&
            currentPkg !in skipExcludedPackages &&
            now - lastSkipAttemptTime >= SKIP_RETRY_COOLDOWN_MS
        ) {
            val strictMode = currentPkg in ShieldRules.STRICT_SKIP_PACKAGES
            val skipped = runFastSkipPass(event, currentPkg, strictMode, includeOtherWindows = inBurst)
            if (skipped) {
                onSkipTriggered(currentPkg, System.currentTimeMillis())
                return
            }
        }

        // 3. Auto-cancel third-party app redirect confirmation dialogs
        if (antiJumpEnabled && now - lastDialogCancelTime >= DIALOG_CANCEL_COOLDOWN_MS) {
            val root = rootInActiveWindow ?: return
            try {
                if (tryCancelRedirectDialog(root)) {
                    lastDialogCancelTime = System.currentTimeMillis()
                    ShieldPrefs.incrementDialogCancelCount(this)
                }
            } finally {
                recycleSafely(root)
            }
        }
    }

    /**
     * Checks whether a non-whitelisted app just force-launched a blacklisted app.
     * Fires GLOBAL_ACTION_BACK FIRST for minimal visible latency.
     */
    private fun checkAndBlockRedirect(currentPkg: String, eventType: Int, now: Long): Boolean {
        if (currentPkg !in ShieldRules.BLACKLIST_PACKAGES) {
            return false
        }
        val prevPkg = lastForegroundPackage ?: return false
        if (prevPkg == currentPkg || prevPkg in antiJumpWhitelist) {
            return false
        }
        // Check both STATE_CHANGED and fast-arriving CONTENT_CHANGED from the target app
        if (eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        ) {
            return false
        }

        if (now - lastJumpBlockTime >= JUMP_BLOCK_COOLDOWN_MS) {
            lastJumpBlockTime = now
            // Execute global back immediately before any prefs write or Toast post
            performGlobalAction(GLOBAL_ACTION_BACK)
            ShieldPrefs.incrementJumpBlockCount(this)
            showBlockedToast()
        }
        // Preserve prevPkg so repeated force-launch attempts remain blocked
        return true
    }

    /**
     * Arms a short high-frequency burst window and schedules active follow-up scans
     * to catch splash buttons the exact millisecond they render or become enabled.
     */
    private fun armSplashBurst(targetPkg: String, now: Long) {
        cancelBurstScans()
        burstPackage = targetPkg
        burstStartTime = now
        lastContentScanTime = 0L

        for (delayMs in BURST_PROBE_DELAYS_MS) {
            val runnable = Runnable {
                if (!ShieldPrefs.isAutoSkipEnabled(this)) return@Runnable
                val current = burstPackage ?: return@Runnable
                if (current != targetPkg || current in skipExcludedPackages) return@Runnable
                val probeNow = System.currentTimeMillis()
                if (probeNow - lastSkipAttemptTime < SKIP_RETRY_COOLDOWN_MS) return@Runnable
                if (ShieldPrefs.isAntiJumpEnabled(this) &&
                    probeNow - lastJumpBlockTime < POST_BLOCK_SUPPRESS_MS
                ) {
                    return@Runnable
                }
                val strictMode = targetPkg in ShieldRules.STRICT_SKIP_PACKAGES
                val skipped = runFastSkipPass(
                    event = null,
                    currentPkg = targetPkg,
                    strictMode = strictMode,
                    includeOtherWindows = true
                )
                if (skipped) {
                    onSkipTriggered(targetPkg, System.currentTimeMillis())
                }
            }
            burstScanRunnables.add(runnable)
            mainHandler.postDelayed(runnable, delayMs)
        }
    }

    private fun cancelBurstScans() {
        for (r in burstScanRunnables) {
            mainHandler.removeCallbacks(r)
        }
        burstScanRunnables.clear()
    }

    private fun isInBurstWindow(pkg: String, now: Long): Boolean {
        return pkg == burstPackage && (now - burstStartTime) <= BURST_WINDOW_MS
    }

    private fun onSkipTriggered(pkg: String, now: Long) {
        lastSkipAttemptTime = now
        // Avoid inflating today's count if rapid retry taps fire on the same splash screen
        val isDuplicateBurst = pkg == lastSkipCountedPackage &&
            (now - lastSkipCountedTime) < SKIP_STAT_DEDUP_MS
        if (!isDuplicateBurst) {
            lastSkipCountedPackage = pkg
            lastSkipCountedTime = now
            ShieldPrefs.incrementSkipCount(this)
        }
    }

    /**
     * 3-tier skip detection:
     * Tier 1: Direct O(1) check on event.source (and immediate parent)
     * Tier 2: Native binder-accelerated findAccessibilityNodeInfosByText
     * Tier 3: Fast reverse-order overlay scan matching text, contentDescription, and ad-SDK viewIds
     */
    private fun runFastSkipPass(
        event: AccessibilityEvent?,
        currentPkg: String,
        strictMode: Boolean,
        includeOtherWindows: Boolean
    ): Boolean {
        val metrics = resources.displayMetrics
        val screenW = metrics.widthPixels.coerceAtLeast(1)
        val screenH = metrics.heightPixels.coerceAtLeast(1)

        // Tier 1: Direct event.source hit (sub-millisecond)
        if (event != null) {
            val source = try {
                event.source
            } catch (_: Exception) {
                null
            }
            if (source != null) {
                try {
                    if (matchesAndClickSkipNode(source, strictMode, screenW, screenH)) {
                        return true
                    }
                    val parent = source.parent
                    if (parent != null) {
                        try {
                            if (matchesAndClickSkipNode(parent, strictMode, screenW, screenH)) {
                                return true
                            }
                        } finally {
                            recycleSafely(parent)
                        }
                    }
                } finally {
                    recycleSafely(source)
                }
            }
        }

        // Primary active window
        val activeRoot = rootInActiveWindow
        if (activeRoot != null) {
            try {
                if (scanWindowForSkip(activeRoot, strictMode, screenW, screenH)) {
                    return true
                }
            } finally {
                recycleSafely(activeRoot)
            }
        }

        // Secondary application windows (PopupWindow / Dialog splash overlays during burst)
        if (includeOtherWindows) {
            val windowList = try {
                windows
            } catch (_: Exception) {
                emptyList<AccessibilityWindowInfo>()
            }
            for (win in windowList) {
                if (win.type != AccessibilityWindowInfo.TYPE_APPLICATION) continue
                if (win.isActive) continue
                val winRoot = win.root ?: continue
                try {
                    val winPkg = winRoot.packageName?.toString()
                    if (winPkg != null && (winPkg == packageName || winPkg in skipExcludedPackages)) {
                        continue
                    }
                    val winStrict = winPkg in ShieldRules.STRICT_SKIP_PACKAGES || strictMode
                    if (scanWindowForSkip(winRoot, winStrict, screenW, screenH)) {
                        return true
                    }
                } finally {
                    recycleSafely(winRoot)
                }
            }
        }
        return false
    }

    private fun scanWindowForSkip(
        root: AccessibilityNodeInfo,
        strictMode: Boolean,
        screenW: Int,
        screenH: Int
    ): Boolean {
        // Tier 2: Native findAccessibilityNodeInfosByText (fast C++ lookup)
        for (query in ShieldRules.FAST_TEXT_QUERIES) {
            val matches = try {
                root.findAccessibilityNodeInfosByText(query)
            } catch (_: Exception) {
                emptyList()
            }
            if (matches.isEmpty()) continue
            try {
                for (node in matches) {
                    if (matchesAndClickSkipNode(node, strictMode, screenW, screenH)) {
                        return true
                    }
                }
            } finally {
                for (node in matches) {
                    recycleSafely(node)
                }
            }
        }

        // Tier 3: Fast reverse-order DFS/BFS (floating skip buttons usually sit at the END of root children)
        val stack = ArrayDeque<AccessibilityNodeInfo>()
        stack.addFirst(root)
        var visited = 0

        try {
            while (stack.isNotEmpty() && visited < MAX_VISITED_NODES) {
                val node = stack.removeFirst()
                visited++
                try {
                    if (!node.isVisibleToUser) continue

                    if (matchesAndClickSkipNode(node, strictMode, screenW, screenH)) {
                        return true
                    }

                    // Push children forward so popFirst processes last-added overlay children FIRST
                    val childCount = node.childCount
                    for (i in 0 until childCount) {
                        val child = node.getChild(i) ?: continue
                        stack.addFirst(child)
                    }
                } finally {
                    if (node !== root) {
                        recycleSafely(node)
                    }
                }
            }
        } finally {
            while (stack.isNotEmpty()) {
                val remaining = stack.removeFirst()
                if (remaining !== root) {
                    recycleSafely(remaining)
                }
            }
        }
        return false
    }

    private fun matchesAndClickSkipNode(
        node: AccessibilityNodeInfo,
        strictMode: Boolean,
        screenW: Int,
        screenH: Int
    ): Boolean {
        if (!node.isVisibleToUser) return false

        val text = node.text
        val desc = node.contentDescription
        val viewId = node.viewIdResourceName

        val idMatch = ShieldRules.isSkipResourceId(viewId)
        val textMatch = idMatch ||
            ShieldRules.isSkipCandidateText(text, strictMode) ||
            ShieldRules.isSkipCandidateText(desc, strictMode)

        val rect = Rect()
        node.getBoundsInScreen(rect)
        if (!isCompactClickableRect(rect, screenW, screenH)) {
            return false
        }

        val finalMatch = if (textMatch) {
            true
        } else if (strictMode) {
            // In WeChat/Alipay, still allow bare "跳过" / "Skip" when floating in a corner
            isCornerRect(rect, screenW, screenH) &&
                (ShieldRules.isCornerSkipText(text) || ShieldRules.isCornerSkipText(desc))
        } else {
            false
        }

        if (!finalMatch) return false

        return performClickOrGesture(node, rect, screenW, screenH)
    }

    private fun tryCancelRedirectDialog(root: AccessibilityNodeInfo): Boolean {
        val metrics: DisplayMetrics = resources.displayMetrics
        val screenW = metrics.widthPixels.coerceAtLeast(1)
        val screenH = metrics.heightPixels.coerceAtLeast(1)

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

                    val childCount = node.childCount
                    for (i in 0 until childCount) {
                        val child = node.getChild(i) ?: continue
                        queue.add(child)
                    }
                } finally {
                    if (!keepNode && node !== root) {
                        recycleSafely(node)
                    }
                }
            }

            if (hasRedirectWarning) {
                val ordered = cancelCandidates.sortedByDescending { it.isClickable }
                for (candidate in ordered) {
                    val rect = Rect()
                    candidate.getBoundsInScreen(rect)
                    if (rect.isEmpty) continue
                    if (performClickOrGesture(candidate, rect, screenW, screenH)) {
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

    /**
     * Fastest possible click chain:
     * 1. Native ACTION_CLICK on node itself
     * 2. Native ACTION_CLICK on up to 3 compact clickable ancestors (never full-screen ad wrapper!)
     * 3. Ultra-fast 20ms dispatchGesture tap at boundsInScreen center
     */
    private fun performClickOrGesture(
        node: AccessibilityNodeInfo,
        nodeRect: Rect,
        screenW: Int,
        screenH: Int
    ): Boolean {
        if (node.isClickable && node.isEnabled) {
            if (node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                return true
            }
        }

        var ancestor = node.parent
        var depth = 0
        while (ancestor != null && depth < MAX_CLICKABLE_ANCESTOR_DEPTH) {
            val nextParent = try {
                if (ancestor.isClickable && ancestor.isEnabled) {
                    val pRect = Rect()
                    ancestor.getBoundsInScreen(pRect)
                    if (isCompactClickableRect(pRect, screenW, screenH)) {
                        if (ancestor.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                            return true
                        }
                    }
                }
                ancestor.parent
            } finally {
                recycleSafely(ancestor)
            }
            ancestor = nextParent
            depth++
        }
        if (ancestor != null) {
            recycleSafely(ancestor)
        }

        return tapRectCenter(nodeRect, screenW, screenH)
    }

    private fun tapRectCenter(rect: Rect, screenW: Int, screenH: Int): Boolean {
        if (rect.isEmpty || rect.width() <= 0 || rect.height() <= 0) {
            return false
        }
        val cx = rect.exactCenterX().coerceIn(1f, (screenW - 1).coerceAtLeast(1).toFloat())
        val cy = rect.exactCenterY().coerceIn(1f, (screenH - 1).coerceAtLeast(1).toFloat())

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

    private fun isCompactClickableRect(rect: Rect, screenW: Int, screenH: Int): Boolean {
        if (rect.isEmpty) return false
        val w = rect.width()
        val h = rect.height()
        val maxW = (screenW * 0.45f).toInt().coerceAtLeast(120)
        val maxH = (screenH * 0.18f).toInt().coerceAtLeast(80)
        return w in 8..maxW && h in 8..maxH &&
            rect.right > 0 && rect.bottom > 0 &&
            rect.left < screenW && rect.top < screenH
    }

    private fun isCornerRect(rect: Rect, screenW: Int, screenH: Int): Boolean {
        val nearRight = rect.right >= (screenW * 0.62f).toInt()
        val nearTop = rect.top <= (screenH * 0.25f).toInt()
        val nearBottom = rect.bottom >= (screenH * 0.72f).toInt()
        return nearRight && (nearTop || nearBottom)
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
        antiJumpWhitelist = ShieldRules.buildAntiJumpWhitelist(this, launcherPackages)
        skipExcludedPackages = ShieldRules.buildSkipExcludedPackages(
            this,
            launcherPackages,
            inputMethodPackages
        )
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
        cancelBurstScans()
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        cancelBurstScans()
        _isServiceConnected.value = false
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        cancelBurstScans()
        _isServiceConnected.value = false
        super.onDestroy()
    }

    companion object {
        private const val MAX_VISITED_NODES = 600
        private const val MAX_CLICKABLE_ANCESTOR_DEPTH = 3

        private const val BURST_WINDOW_MS = 6000L
        private const val BURST_CONTENT_THROTTLE_MS = 25L
        private const val NORMAL_CONTENT_THROTTLE_MS = 100L
        private val BURST_PROBE_DELAYS_MS = longArrayOf(50L, 120L, 220L, 380L, 600L, 950L, 1400L)

        private const val SKIP_RETRY_COOLDOWN_MS = 180L
        private const val SKIP_STAT_DEDUP_MS = 2500L
        private const val DIALOG_CANCEL_COOLDOWN_MS = 1000L
        private const val JUMP_BLOCK_COOLDOWN_MS = 1500L
        private const val POST_BLOCK_SUPPRESS_MS = 350L
        private const val TAP_DURATION_MS = 20L

        private val _isServiceConnected = MutableStateFlow(false)
        val isServiceConnected: StateFlow<Boolean> = _isServiceConnected.asStateFlow()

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
