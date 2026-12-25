package com.fangtiao.shield.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fangtiao.shield.data.ShieldState
import com.fangtiao.shield.ui.theme.GlassPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ShieldScreen(
    shieldState: ShieldState,
    isServiceActive: Boolean,
    isIgnoringBatteryOpt: Boolean,
    onOpenAccessibilitySettings: () -> Unit,
    onToggleAutoSkip: (Boolean) -> Unit,
    onToggleAntiJump: (Boolean) -> Unit,
    onOpenBatteryOptimization: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        // Luminous refractive mesh backdrop flowing behind all glass cards
        LiquidAmbientBackdrop(isServiceActive = isServiceActive)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            HeaderSection(isServiceActive = isServiceActive)

            StatusHeroGlassCard(
                isServiceActive = isServiceActive,
                onOpenAccessibilitySettings = onOpenAccessibilitySettings
            )

            StatsGlassCard(state = shieldState, isServiceActive = isServiceActive)

            StrategyGlassCard(
                state = shieldState,
                onToggleAutoSkip = onToggleAutoSkip,
                onToggleAntiJump = onToggleAntiJump
            )

            KeepAliveGlassCard(
                isIgnoringBatteryOpt = isIgnoringBatteryOpt,
                onOpenBatteryOptimization = onOpenBatteryOptimization
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "纯本地无障碍内核 · 无网络权限 · 零广告",
                color = GlassPalette.InkMuted,
                fontSize = 11.5.sp,
                letterSpacing = 0.6.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
            )
        }
    }
}

@Composable
private fun LiquidAmbientBackdrop(isServiceActive: Boolean) {
    val transition = rememberInfiniteTransition(label = "liquidMesh")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "meshPhase"
    )

    val primaryOrb by animateColorAsState(
        targetValue = if (isServiceActive) GlassPalette.OrbEmerald else GlassPalette.OrbCoral,
        animationSpec = tween(durationMillis = 900),
        label = "primaryOrb"
    )
    val secondaryOrb by animateColorAsState(
        targetValue = if (isServiceActive) GlassPalette.OrbAqua else GlassPalette.OrbAmber,
        animationSpec = tween(durationMillis = 900),
        label = "secondaryOrb"
    )

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        GlassPalette.CanvasTop,
                        GlassPalette.CanvasMid,
                        GlassPalette.CanvasBottom
                    )
                )
            )
    ) {
        val w = size.width
        val h = size.height

        // Top-left luminous primary orb (emerald/aqua or coral/amber)
        val c1 = Offset(
            x = w * (0.18f + 0.08f * sin(phase)),
            y = h * (0.15f + 0.04f * cos(phase))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primaryOrb.copy(alpha = 0.56f),
                    primaryOrb.copy(alpha = 0.18f),
                    Color.Transparent
                ),
                center = c1,
                radius = w * 0.85f
            ),
            radius = w * 0.85f,
            center = c1
        )

        // Top-right sapphire refractive orb
        val c2 = Offset(
            x = w * (0.86f + 0.06f * cos(phase * 0.9f)),
            y = h * (0.24f + 0.06f * sin(phase * 0.9f))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    GlassPalette.OrbSky.copy(alpha = 0.54f),
                    GlassPalette.OrbSky.copy(alpha = 0.15f),
                    Color.Transparent
                ),
                center = c2,
                radius = w * 0.82f
            ),
            radius = w * 0.82f,
            center = c2
        )

        // Center-right aqua caustic glow
        val c3 = Offset(
            x = w * (0.76f + 0.09f * sin(phase + 1.4f)),
            y = h * (0.58f + 0.05f * cos(phase + 0.8f))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    secondaryOrb.copy(alpha = 0.44f),
                    secondaryOrb.copy(alpha = 0.12f),
                    Color.Transparent
                ),
                center = c3,
                radius = w * 0.78f
            ),
            radius = w * 0.78f,
            center = c3
        )

        // Bottom-left lavender prism orb
        val c4 = Offset(
            x = w * (0.14f + 0.07f * cos(phase + 2.2f)),
            y = h * (0.80f + 0.05f * sin(phase + 1.8f))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    GlassPalette.OrbLavender.copy(alpha = 0.52f),
                    GlassPalette.OrbLavender.copy(alpha = 0.14f),
                    Color.Transparent
                ),
                center = c4,
                radius = w * 0.80f
            ),
            radius = w * 0.80f,
            center = c4
        )

        // Whisper-soft warm pearl bounce in the upper center
        val c5 = Offset(
            x = w * (0.48f + 0.05f * sin(phase + 3.1f)),
            y = h * (0.42f + 0.03f * cos(phase * 1.2f))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    GlassPalette.OrbPearl.copy(alpha = 0.34f),
                    Color.Transparent
                ),
                center = c5,
                radius = w * 0.60f
            ),
            radius = w * 0.60f,
            center = c5
        )
    }
}

@Composable
private fun HeaderSection(isServiceActive: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LiquidShieldOrb(
                isServiceActive = isServiceActive,
                modifier = Modifier.size(44.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = "防跳护盾",
                    color = GlassPalette.Ink,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp
                )
                Text(
                    text = "毫秒级开屏跳过 · 拦截恶意跳转",
                    color = GlassPalette.InkSecondary,
                    fontSize = 12.sp,
                    letterSpacing = 0.2.sp
                )
            }
        }

        GlassChip(
            text = "v1.1",
            textColor = GlassPalette.InkSecondary,
            tintColor = Color.White.copy(alpha = 0.56f)
        )
    }
}

@Composable
private fun LiquidShieldOrb(
    isServiceActive: Boolean,
    modifier: Modifier = Modifier
) {
    val startColor by animateColorAsState(
        targetValue = if (isServiceActive) GlassPalette.AccentActiveStart else GlassPalette.AccentIdleStart,
        animationSpec = tween(600),
        label = "orbStart"
    )
    val endColor by animateColorAsState(
        targetValue = if (isServiceActive) GlassPalette.AccentActiveEnd else GlassPalette.AccentIdleEnd,
        animationSpec = tween(600),
        label = "orbEnd"
    )

    Box(
        modifier = modifier
            .shadow(
                elevation = 14.dp,
                shape = RoundedCornerShape(15.dp),
                ambientColor = startColor.copy(alpha = 0.35f),
                spotColor = endColor.copy(alpha = 0.35f)
            )
            .clip(RoundedCornerShape(15.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(startColor, endColor)
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.78f),
                        Color.White.copy(alpha = 0.20f)
                    )
                ),
                shape = RoundedCornerShape(15.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        // Specular liquid gloss crescent on top half
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.44f),
                        Color.White.copy(alpha = 0.04f)
                    ),
                    startY = 0f,
                    endY = h * 0.56f
                ),
                cornerRadius = CornerRadius(w * 0.32f, w * 0.32f),
                size = androidx.compose.ui.geometry.Size(w, h * 0.54f)
            )
            val shieldPath = Path().apply {
                moveTo(w * 0.50f, h * 0.21f)
                lineTo(w * 0.74f, h * 0.31f)
                lineTo(w * 0.71f, h * 0.55f)
                cubicTo(w * 0.68f, h * 0.69f, w * 0.60f, h * 0.77f, w * 0.50f, h * 0.81f)
                cubicTo(w * 0.40f, h * 0.77f, w * 0.32f, h * 0.69f, w * 0.29f, h * 0.55f)
                lineTo(w * 0.26f, h * 0.31f)
                close()
            }
            drawPath(
                path = shieldPath,
                color = Color.White.copy(alpha = 0.96f),
                style = Stroke(width = w * 0.068f, join = StrokeJoin.Round)
            )
            drawLine(
                color = Color.White,
                start = Offset(w * 0.39f, h * 0.52f),
                end = Offset(w * 0.47f, h * 0.60f),
                strokeWidth = w * 0.068f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.White,
                start = Offset(w * 0.47f, h * 0.60f),
                end = Offset(w * 0.62f, h * 0.43f),
                strokeWidth = w * 0.068f,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun StatusHeroGlassCard(
    isServiceActive: Boolean,
    onOpenAccessibilitySettings: () -> Unit
) {
    val accentStart by animateColorAsState(
        targetValue = if (isServiceActive) GlassPalette.AccentActiveStart else GlassPalette.AccentIdleStart,
        animationSpec = tween(500),
        label = "heroAccentStart"
    )
    val accentEnd by animateColorAsState(
        targetValue = if (isServiceActive) GlassPalette.AccentActiveEnd else GlassPalette.AccentIdleEnd,
        animationSpec = tween(500),
        label = "heroAccentEnd"
    )
    val badgeTextColor by animateColorAsState(
        targetValue = if (isServiceActive) GlassPalette.AccentActiveText else GlassPalette.AccentIdleText,
        animationSpec = tween(500),
        label = "badgeText"
    )

    val pulseTransition = rememberInfiniteTransition(label = "heroPulse")
    val haloScale by pulseTransition.animateFloat(
        initialValue = 0.9f,
        targetValue = 1.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "haloScale"
    )
    val haloAlpha by pulseTransition.animateFloat(
        initialValue = 0.48f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "haloAlpha"
    )

    LiquidGlassCard(cornerRadius = 28.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(18.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isServiceActive) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    drawCircle(
                                        color = accentStart.copy(alpha = haloAlpha),
                                        radius = (size.minDimension * 0.45f) * haloScale
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(accentStart, accentEnd)
                                        )
                                    )
                                    .border(1.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                            )
                        }

                        Text(
                            text = if (isServiceActive) "护盾运行中" else "护盾未开启",
                            color = GlassPalette.Ink,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.3.sp
                        )
                    }

                    Text(
                        text = if (isServiceActive) {
                            "极速连扫引擎已就绪，应用启动瞬间自动识别并秒跳广告。"
                        } else {
                            "请前往系统「无障碍」设置中开启「防跳护盾」，即刻启用全局防护。"
                        },
                        color = GlassPalette.InkSecondary,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                GlassChip(
                    text = if (isServiceActive) "已授权" else "待开启",
                    textColor = badgeTextColor,
                    tintColor = if (isServiceActive) {
                        Color(0xFFDCF6F0).copy(alpha = 0.72f)
                    } else {
                        Color(0xFFFDE4DC).copy(alpha = 0.76f)
                    }
                )
            }

            if (isServiceActive) {
                SecondaryGlassButton(
                    text = "管理无障碍权限",
                    onClick = onOpenAccessibilitySettings
                )
            } else {
                PrimaryLiquidButton(
                    text = "一键开启无障碍权限",
                    startColor = accentStart,
                    endColor = accentEnd,
                    onClick = onOpenAccessibilitySettings
                )
            }
        }
    }
}

@Composable
private fun StatsGlassCard(
    state: ShieldState,
    isServiceActive: Boolean
) {
    val numeralAccent = if (isServiceActive) {
        Brush.linearGradient(
            colors = listOf(GlassPalette.Ink, GlassPalette.AccentActiveText)
        )
    } else {
        Brush.linearGradient(
            colors = listOf(GlassPalette.Ink, GlassPalette.InkSecondary)
        )
    }

    LiquidGlassCard(cornerRadius = 26.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "今日累计拦截",
                        color = GlassPalette.Ink,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.3.sp
                    )
                    Text(
                        text = "零点自动重置 · 实时统计",
                        color = GlassPalette.InkMuted,
                        fontSize = 11.5.sp
                    )
                }

                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = state.todayTotalCount.toString(),
                        style = TextStyle(
                            brush = numeralAccent,
                            fontSize = 46.sp,
                            fontWeight = FontWeight.Light,
                            fontFeatureSettings = "tnum",
                            letterSpacing = (-1.5).sp
                        )
                    )
                    Text(
                        text = "次",
                        color = GlassPalette.InkSecondary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(bottom = 9.dp)
                    )
                }
            }

            GlassSeamDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassStatCell(
                    label = "开屏跳过",
                    count = state.todaySkipCount,
                    modifier = Modifier.weight(1f)
                )
                VerticalGlassSeam()
                GlassStatCell(
                    label = "强跳拦截",
                    count = state.todayJumpBlockCount,
                    modifier = Modifier.weight(1f)
                )
                VerticalGlassSeam()
                GlassStatCell(
                    label = "弹窗取消",
                    count = state.todayDialogCancelCount,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun GlassStatCell(
    label: String,
    count: Int,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = count.toString(),
            color = GlassPalette.Ink,
            style = TextStyle(
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            )
        )
        Text(
            text = label,
            color = GlassPalette.InkMuted,
            fontSize = 11.5.sp,
            letterSpacing = 0.2.sp
        )
    }
}

@Composable
private fun StrategyGlassCard(
    state: ShieldState,
    onToggleAutoSkip: (Boolean) -> Unit,
    onToggleAntiJump: (Boolean) -> Unit
) {
    LiquidGlassCard(cornerRadius = 26.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "核心防护",
                    color = GlassPalette.InkMuted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.8.sp
                )
                GlassChip(
                    text = "全应用极速版",
                    textColor = GlassPalette.AccentActiveText,
                    tintColor = Color(0xFFDDF5F0).copy(alpha = 0.62f)
                )
            }

            LiquidToggleRow(
                title = "开屏广告极速跳过",
                subtitle = "全应用（含小程序）启动高频连扫，识别中英文「跳过」、倒计时与主流广告 SDK 控件 ID",
                checked = state.autoSkipEnabled,
                onCheckedChange = onToggleAutoSkip
            )

            GlassSeamDivider()

            LiquidToggleRow(
                title = "防应用恶意跳转",
                subtitle = "非白名单应用强拉购物/短视频时零延迟退回，并自动拒绝跳转确认弹窗",
                checked = state.antiJumpEnabled,
                onCheckedChange = onToggleAntiJump
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.36f))
                    .border(
                        width = 0.8.dp,
                        color = Color.White.copy(alpha = 0.66f),
                        shape = RoundedCornerShape(16.dp)
                    )
                    .padding(horizontal = 13.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                RuleHintLine(
                    label = "防跳白名单",
                    value = "桌面 · 设置 · 微信 · 支付宝（小程序开屏照常跳过）"
                )
                RuleHintLine(
                    label = "强拉拦截",
                    value = "淘宝 · 拼多多 · 京东 · 抖音"
                )
            }
        }
    }
}

@Composable
private fun LiquidToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                color = GlassPalette.Ink,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                color = GlassPalette.InkSecondary,
                fontSize = 12.sp,
                lineHeight = 17.5.sp
            )
        }

        LiquidGlassSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

/**
 * Custom Liquid Glass capsule switch with spring-animated glossy 3D glass thumb.
 */
@Composable
private fun LiquidGlassSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 24.dp else 3.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "switchOffset"
    )
    val trackStart by animateColorAsState(
        targetValue = if (checked) GlassPalette.AccentActiveStart else Color(0xFFBAC6D6).copy(alpha = 0.56f),
        animationSpec = tween(260),
        label = "trackStart"
    )
    val trackEnd by animateColorAsState(
        targetValue = if (checked) GlassPalette.AccentActiveEnd else Color(0xFFCFD9E6).copy(alpha = 0.52f),
        animationSpec = tween(260),
        label = "trackEnd"
    )

    Box(
        modifier = Modifier
            .width(54.dp)
            .height(32.dp)
            .clip(CircleShape)
            .background(Brush.linearGradient(colors = listOf(trackStart, trackEnd)))
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = if (checked) 0.52f else 0.78f),
                shape = CircleShape
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                onCheckedChange(!checked)
            },
        contentAlignment = Alignment.CenterStart
    ) {
        // Subtle glossy sheen along top inner edge
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.36f),
                        Color.Transparent
                    ),
                    endY = size.height * 0.5f
                ),
                cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                size = androidx.compose.ui.geometry.Size(size.width, size.height * 0.52f)
            )
        }

        // Translucent 3D spherical glass thumb
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(26.dp)
                .shadow(
                    elevation = 5.dp,
                    shape = CircleShape,
                    ambientColor = GlassPalette.GlassShadow.copy(alpha = 0.25f),
                    spotColor = GlassPalette.GlassShadow.copy(alpha = 0.25f)
                )
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White,
                            Color(0xFFF1F5FB)
                        )
                    )
                )
                .border(0.8.dp, Color.White.copy(alpha = 0.9f), CircleShape)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.9f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.34f, size.height * 0.28f),
                        radius = size.width * 0.38f
                    )
                )
            }
        }
    }
}

@Composable
private fun RuleHintLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            color = GlassPalette.InkMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.width(60.dp)
        )
        Text(
            text = value,
            color = GlassPalette.InkSecondary,
            fontSize = 11.sp,
            lineHeight = 15.5.sp,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun KeepAliveGlassCard(
    isIgnoringBatteryOpt: Boolean,
    onOpenBatteryOptimization: () -> Unit
) {
    LiquidGlassCard(cornerRadius = 26.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "后台保活建议",
                    color = GlassPalette.Ink,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                GlassChip(
                    text = if (isIgnoringBatteryOpt) "已忽略优化" else "建议开启",
                    textColor = if (isIgnoringBatteryOpt) {
                        GlassPalette.AccentActiveText
                    } else {
                        GlassPalette.InkSecondary
                    },
                    tintColor = if (isIgnoringBatteryOpt) {
                        Color(0xFFDCF6F0).copy(alpha = 0.72f)
                    } else {
                        Color.White.copy(alpha = 0.56f)
                    }
                )
            }

            Text(
                text = "为避免系统省电策略中断无障碍守护，请将「防跳护盾」加入忽略电池优化名单，并在最近任务界面上锁固定。",
                color = GlassPalette.InkSecondary,
                fontSize = 12.sp,
                lineHeight = 18.sp
            )

            SecondaryGlassButton(
                text = if (isIgnoringBatteryOpt) "查看电池优化设置" else "忽略电池优化",
                onClick = onOpenBatteryOptimization
            )
        }
    }
}

/**
 * Multi-layer Liquid Glass card with translucent frosted fill, top-left caustic sheen,
 * prismatic specular rim border, and soft atmospheric depth shadow.
 */
@Composable
private fun LiquidGlassCard(
    cornerRadius: Dp = 26.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 18.dp,
                shape = shape,
                ambientColor = GlassPalette.GlassShadow.copy(alpha = 0.14f),
                spotColor = GlassPalette.GlassShadow.copy(alpha = 0.14f)
            )
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.68f),
                        Color.White.copy(alpha = 0.42f),
                        Color.White.copy(alpha = 0.54f)
                    )
                )
            )
            .drawBehind {
                // Top-left liquid refraction sheen
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.52f),
                            Color.White.copy(alpha = 0.10f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.12f, size.height * 0.0f),
                        radius = size.width * 0.72f
                    ),
                    radius = size.width * 0.72f,
                    center = Offset(size.width * 0.12f, size.height * 0.0f)
                )
                // Bottom-right subtle prismatic bounce
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            GlassPalette.GlassBorderTint.copy(alpha = 0.28f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.92f, size.height * 1.0f),
                        radius = size.width * 0.55f
                    ),
                    radius = size.width * 0.55f,
                    center = Offset(size.width * 0.92f, size.height * 1.0f)
                )
            }
            .border(
                width = 1.15.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.92f),
                        Color.White.copy(alpha = 0.34f),
                        GlassPalette.GlassBorderTint.copy(alpha = 0.78f),
                        Color.White.copy(alpha = 0.70f)
                    )
                ),
                shape = shape
            )
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
private fun PrimaryLiquidButton(
    text: String,
    startColor: Color,
    endColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .shadow(
                elevation = 14.dp,
                shape = CircleShape,
                ambientColor = startColor.copy(alpha = 0.38f),
                spotColor = endColor.copy(alpha = 0.38f)
            )
            .clip(CircleShape)
            .background(Brush.linearGradient(colors = listOf(startColor, endColor)))
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.68f),
                        Color.White.copy(alpha = 0.14f)
                    )
                ),
                shape = CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.30f),
                        Color.Transparent
                    ),
                    endY = size.height * 0.52f
                ),
                cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                size = androidx.compose.ui.geometry.Size(size.width, size.height * 0.52f)
            )
        }
        Text(
            text = text,
            color = Color.White,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.5.sp
        )
    }
}

@Composable
private fun SecondaryGlassButton(
    text: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.72f),
                        Color.White.copy(alpha = 0.44f)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.92f),
                        GlassPalette.GlassBorderTint.copy(alpha = 0.68f)
                    )
                ),
                shape = CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = GlassPalette.Ink,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.4.sp
        )
    }
}

@Composable
private fun GlassChip(
    text: String,
    textColor: Color,
    tintColor: Color
) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(tintColor)
            .border(0.9.dp, Color.White.copy(alpha = 0.80f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.3.sp
        )
    }
}

@Composable
private fun GlassSeamDivider() {
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.75.dp)
                .background(GlassPalette.GlassSeamDark.copy(alpha = 0.10f))
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.75.dp)
                .background(Color.White.copy(alpha = 0.65f))
        )
    }
}

@Composable
private fun VerticalGlassSeam() {
    Row(modifier = Modifier.height(28.dp)) {
        Box(
            modifier = Modifier
                .width(0.75.dp)
                .height(28.dp)
                .background(GlassPalette.GlassSeamDark.copy(alpha = 0.10f))
        )
        Box(
            modifier = Modifier
                .width(0.75.dp)
                .height(28.dp)
                .background(Color.White.copy(alpha = 0.65f))
        )
    }
}
