package com.fangtiao.shield

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fangtiao.shield.data.ShieldPrefs
import com.fangtiao.shield.service.ShieldAccessibilityService
import com.fangtiao.shield.ui.ShieldScreen
import com.fangtiao.shield.ui.theme.SkipShieldTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ShieldPrefs.ensureLoaded(this)

        val transparent = Color.Transparent.toArgb()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(transparent, transparent),
            navigationBarStyle = SystemBarStyle.light(transparent, transparent)
        )

        setContent {
            SkipShieldTheme {
                val shieldState by ShieldPrefs.state.collectAsStateWithLifecycle()
                val serviceConnected by ShieldAccessibilityService.isServiceConnected
                    .collectAsStateWithLifecycle()

                var enabledInSettings by remember {
                    mutableStateOf(ShieldAccessibilityService.isServiceEnabledInSettings(this))
                }
                var ignoringBatteryOpt by remember {
                    mutableStateOf(isIgnoringBatteryOptimizations(this))
                }

                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            ShieldPrefs.ensureLoaded(this@MainActivity)
                            enabledInSettings = ShieldAccessibilityService
                                .isServiceEnabledInSettings(this@MainActivity)
                            ignoringBatteryOpt = isIgnoringBatteryOptimizations(this@MainActivity)
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                ShieldScreen(
                    shieldState = shieldState,
                    isServiceActive = serviceConnected || enabledInSettings,
                    isIgnoringBatteryOpt = ignoringBatteryOpt,
                    onOpenAccessibilitySettings = { openAccessibilitySettings() },
                    onToggleAutoSkip = { enabled ->
                        ShieldPrefs.setAutoSkipEnabled(this, enabled)
                    },
                    onToggleAntiJump = { enabled ->
                        ShieldPrefs.setAntiJumpEnabled(this, enabled)
                    },
                    onOpenBatteryOptimization = { openBatteryOptimizationSettings() }
                )
            }
        }
    }

    private fun openAccessibilitySettings() {
        try {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(this, "无法打开无障碍设置，请前往系统设置手动开启", Toast.LENGTH_SHORT).show()
        }
    }

    @SuppressLint("BatteryLife")
    private fun openBatteryOptimizationSettings() {
        if (!isIgnoringBatteryOptimizations(this)) {
            try {
                val directIntent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:$packageName")
                }
                startActivity(directIntent)
                return
            } catch (_: Exception) {
                // Fall back to system list below
            }
        }
        try {
            val listIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(listIntent)
        } catch (_: Exception) {
            Toast.makeText(this, "无法打开电池优化设置，请前往系统设置手动配置", Toast.LENGTH_SHORT).show()
        }
    }

    private fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }
}
