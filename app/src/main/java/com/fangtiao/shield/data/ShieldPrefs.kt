package com.fangtiao.shield.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ShieldState(
    val autoSkipEnabled: Boolean = true,
    val antiJumpEnabled: Boolean = true,
    val todaySkipCount: Int = 0,
    val todayJumpBlockCount: Int = 0,
    val todayDialogCancelCount: Int = 0
) {
    val todayTotalCount: Int
        get() = todaySkipCount + todayJumpBlockCount + todayDialogCancelCount
}

/**
 * Lightweight local storage backed by SharedPreferences with zero-lock volatile read caches
 * and automatic daily rollover.
 */
object ShieldPrefs {
    private const val PREFS_NAME = "fangtiao_shield_prefs"
    private const val KEY_AUTO_SKIP = "auto_skip_enabled"
    private const val KEY_ANTI_JUMP = "anti_jump_enabled"
    private const val KEY_TODAY_DATE = "today_date"
    private const val KEY_SKIP_COUNT = "today_skip_count"
    private const val KEY_JUMP_BLOCK_COUNT = "today_jump_block_count"
    private const val KEY_DIALOG_CANCEL_COUNT = "today_dialog_cancel_count"

    private val _state = MutableStateFlow(ShieldState())
    val state: StateFlow<ShieldState> = _state.asStateFlow()

    @Volatile
    private var initialized = false

    @Volatile
    private var cachedAutoSkip = true

    @Volatile
    private var cachedAntiJump = true

    @Volatile
    private var cachedDate: String? = null

    private val dateFormatter = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat {
            return SimpleDateFormat("yyyy-MM-dd", Locale.US)
        }
    }

    private fun prefs(context: Context): SharedPreferences {
        return context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private fun todayString(): String {
        return dateFormatter.get()?.format(Date()) ?: ""
    }

    @Synchronized
    fun ensureLoaded(context: Context) {
        val sp = prefs(context)
        rolloverIfNeeded(sp)
        val current = readState(sp)
        cachedAutoSkip = current.autoSkipEnabled
        cachedAntiJump = current.antiJumpEnabled
        _state.value = current
        initialized = true
    }

    @Synchronized
    fun setAutoSkipEnabled(context: Context, enabled: Boolean) {
        cachedAutoSkip = enabled
        val sp = prefs(context)
        sp.edit().putBoolean(KEY_AUTO_SKIP, enabled).apply()
        _state.value = readState(sp)
    }

    @Synchronized
    fun setAntiJumpEnabled(context: Context, enabled: Boolean) {
        cachedAntiJump = enabled
        val sp = prefs(context)
        sp.edit().putBoolean(KEY_ANTI_JUMP, enabled).apply()
        _state.value = readState(sp)
    }

    @Synchronized
    fun incrementSkipCount(context: Context) {
        incrementKey(context, KEY_SKIP_COUNT)
    }

    @Synchronized
    fun incrementJumpBlockCount(context: Context) {
        incrementKey(context, KEY_JUMP_BLOCK_COUNT)
    }

    @Synchronized
    fun incrementDialogCancelCount(context: Context) {
        incrementKey(context, KEY_DIALOG_CANCEL_COUNT)
    }

    fun isAutoSkipEnabled(context: Context): Boolean {
        if (!initialized) ensureLoaded(context)
        return cachedAutoSkip
    }

    fun isAntiJumpEnabled(context: Context): Boolean {
        if (!initialized) ensureLoaded(context)
        return cachedAntiJump
    }

    private fun incrementKey(context: Context, key: String) {
        val sp = prefs(context)
        rolloverIfNeeded(sp)
        val next = sp.getInt(key, 0) + 1
        sp.edit().putInt(key, next).apply()
        _state.value = readState(sp)
    }

    private fun rolloverIfNeeded(sp: SharedPreferences) {
        val today = todayString()
        if (cachedDate == today) return
        val storedDate = sp.getString(KEY_TODAY_DATE, null)
        if (storedDate != today) {
            sp.edit()
                .putString(KEY_TODAY_DATE, today)
                .putInt(KEY_SKIP_COUNT, 0)
                .putInt(KEY_JUMP_BLOCK_COUNT, 0)
                .putInt(KEY_DIALOG_CANCEL_COUNT, 0)
                .apply()
        }
        cachedDate = today
    }

    private fun readState(sp: SharedPreferences): ShieldState {
        return ShieldState(
            autoSkipEnabled = sp.getBoolean(KEY_AUTO_SKIP, true),
            antiJumpEnabled = sp.getBoolean(KEY_ANTI_JUMP, true),
            todaySkipCount = sp.getInt(KEY_SKIP_COUNT, 0),
            todayJumpBlockCount = sp.getInt(KEY_JUMP_BLOCK_COUNT, 0),
            todayDialogCancelCount = sp.getInt(KEY_DIALOG_CANCEL_COUNT, 0)
        )
    }
}
