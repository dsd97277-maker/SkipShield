package com.fangtiao.shield.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fangtiao.shield.data.ShieldState
import com.fangtiao.shield.ui.theme.FilmPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
    val todayLabel = remember {
        SimpleDateFormat("yyyy · MM · dd", Locale.US).format(Date())
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(FilmPalette.PaperBg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            HeaderSection(dateLabel = todayLabel)

            StatusHeroCard(
                isServiceActive = isServiceActive,
                onOpenAccessibilitySettings = onOpenAccessibilitySettings
            )

            StatsSummaryCard(state = shieldState)

            FeatureTogglesCard(
                state = shieldState,
                onToggleAutoSkip = onToggleAutoSkip,
                onToggleAntiJump = onToggleAntiJump
            )

            KeepAliveCard(
                isIgnoringBatteryOpt = isIgnoringBatteryOpt,
                onOpenBatteryOptimization = onOpenBatteryOptimization
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "纯本地无障碍守护 · 无网络权限 · 无广告",
                color = FilmPalette.InkMuted,
                fontSize = 11.5.sp,
                letterSpacing = 0.6.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            )
        }
    }
}

@Composable
private fun HeaderSection(dateLabel: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BrandMark(
                modifier = Modifier.size(38.dp),
                tint = FilmPalette.Sage,
                background = FilmPalette.SageSoft
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "防跳护盾",
                    color = FilmPalette.Ink,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.2.sp
                )
                Text(
                    text = "静默拦截开屏与恶意跳转",
                    color = FilmPalette.InkSecondary,
                    fontSize = 12.sp,
                    letterSpacing = 0.4.sp
                )
            }
        }

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(FilmPalette.SoftTonal)
                .border(1.dp, FilmPalette.Hairline, RoundedCornerShape(8.dp))
                .padding(horizontal = 9.dp, vertical = 5.dp)
        ) {
            Text(
                text = dateLabel,
                color = FilmPalette.InkSecondary,
                fontSize = 10.5.sp,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 0.5.sp
            )
        }
    }
}

@Composable
private fun BrandMark(
    modifier: Modifier = Modifier,
    tint: Color,
    background: Color
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(background)
            .border(1.dp, FilmPalette.Hairline, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(22.dp)) {
            val w = size.width
            val h = size.height
            val shieldPath = Path().apply {
                moveTo(w * 0.5f, h * 0.1f)
                lineTo(w * 0.86f, h * 0.25f)
                lineTo(w * 0.82f, h * 0.58f)
                cubicTo(w * 0.78f, h * 0.76f, w * 0.65f, h * 0.87f, w * 0.5f, h * 0.92f)
                cubicTo(w * 0.35f, h * 0.87f, w * 0.22f, h * 0.76f, w * 0.18f, h * 0.58f)
                lineTo(w * 0.14f, h * 0.25f)
                close()
            }
            drawPath(
                path = shieldPath,
                color = tint,
                style = Stroke(width = w * 0.085f, join = StrokeJoin.Round)
            )
            // Subtle inner check/deflect bar symbolizing blocking forced jumps
            drawLine(
                color = tint,
                start = Offset(w * 0.34f, h * 0.52f),
                end = Offset(w * 0.46f, h * 0.63f),
                strokeWidth = w * 0.085f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = tint,
                start = Offset(w * 0.46f, h * 0.63f),
                end = Offset(w * 0.68f, h * 0.39f),
                strokeWidth = w * 0.085f,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun StatusHeroCard(
    isServiceActive: Boolean,
    onOpenAccessibilitySettings: () -> Unit
) {
    val accentColor by animateColorAsState(
        targetValue = if (isServiceActive) FilmPalette.Sage else FilmPalette.Terracotta,
        label = "statusAccent"
    )
    val badgeBg by animateColorAsState(
        targetValue = if (isServiceActive) FilmPalette.SageSoft else FilmPalette.TerracottaSoft,
        label = "statusBg"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isServiceActive) 0.42f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    FilmCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .alpha(pulseAlpha)
                                .clip(CircleShape)
                                .background(accentColor)
                        )
                        Text(
                            text = if (isServiceActive) "护盾运行中" else "护盾未开启",
                            color = FilmPalette.Ink,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.5.sp
                        )
                    }
                    Text(
                        text = if (isServiceActive) {
                            "无障碍服务已授权，正在实时守护屏幕与跳转安全。"
                        } else {
                            "点击下方按钮前往系统「无障碍」设置，找到「防跳护盾」并开启。"
                        },
                        color = FilmPalette.InkSecondary,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(badgeBg)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = if (isServiceActive) "已授权" else "待开启",
                        color = accentColor,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            if (isServiceActive) {
                OutlinedButton(
                    onClick = onOpenAccessibilitySettings,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, FilmPalette.Hairline),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = FilmPalette.PaperBg,
                        contentColor = FilmPalette.Ink
                    ),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "打开系统无障碍设置",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.4.sp
                    )
                }
            } else {
                Button(
                    onClick = onOpenAccessibilitySettings,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FilmPalette.Sage,
                        contentColor = Color(0xFFFFFDFA)
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                    contentPadding = PaddingValues(vertical = 13.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "一键开启无障碍权限",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.6.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun StatsSummaryCard(state: ShieldState) {
    FilmCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "今日累计拦截",
                        color = FilmPalette.InkSecondary,
                        fontSize = 12.5.sp,
                        letterSpacing = 0.5.sp
                    )
                    Text(
                        text = "每日零点自动归零统计",
                        color = FilmPalette.InkMuted,
                        fontSize = 11.sp
                    )
                }

                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = state.todayTotalCount.toString(),
                        color = FilmPalette.Ink,
                        style = TextStyle(
                            fontSize = 38.sp,
                            fontWeight = FontWeight.Light,
                            fontFamily = FontFamily.Serif,
                            fontFeatureSettings = "tnum"
                        )
                    )
                    Text(
                        text = "次",
                        color = FilmPalette.InkSecondary,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(bottom = 7.dp)
                    )
                }
            }

            HorizontalDivider(thickness = 1.dp, color = FilmPalette.Hairline)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatSubItem(
                    label = "开屏跳过",
                    count = state.todaySkipCount,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(26.dp)
                        .background(FilmPalette.Hairline)
                )
                StatSubItem(
                    label = "强跳拦截",
                    count = state.todayJumpBlockCount,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(26.dp)
                        .background(FilmPalette.Hairline)
                )
                StatSubItem(
                    label = "弹窗取消",
                    count = state.todayDialogCancelCount,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun StatSubItem(
    label: String,
    count: Int,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = count.toString(),
            color = FilmPalette.Ink,
            style = TextStyle(
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum"
            )
        )
        Text(
            text = label,
            color = FilmPalette.InkMuted,
            fontSize = 11.5.sp
        )
    }
}

@Composable
private fun FeatureTogglesCard(
    state: ShieldState,
    onToggleAutoSkip: (Boolean) -> Unit,
    onToggleAntiJump: (Boolean) -> Unit
) {
    FilmCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "防护策略",
                color = FilmPalette.InkMuted,
                fontSize = 11.5.sp,
                letterSpacing = 0.8.sp
            )

            ToggleRow(
                title = "开屏广告自动跳过",
                subtitle = "匹配含「跳过 / 跳过广告 / 关闭广告」且不超过 8 字的按钮，优先点击或模拟手势跳过",
                checked = state.autoSkipEnabled,
                onCheckedChange = onToggleAutoSkip
            )

            HorizontalDivider(thickness = 1.dp, color = FilmPalette.Hairline)

            ToggleRow(
                title = "防应用恶意跳转",
                subtitle = "检测到非白名单应用瞬间强拉购物/短视频应用时立即退回，并自动拒绝跳转确认弹窗",
                checked = state.antiJumpEnabled,
                onCheckedChange = onToggleAntiJump
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(FilmPalette.SoftTonal.copy(alpha = 0.65f))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                RuleHintLine(label = "白名单", value = "桌面 · 系统设置 · 微信 · 支付宝 · 本应用")
                RuleHintLine(label = "强拉拦截", value = "淘宝 · 拼多多 · 京东 · 抖音")
            }
        }
    }
}

@Composable
private fun ToggleRow(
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
                color = FilmPalette.Ink,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                color = FilmPalette.InkSecondary,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
        }

        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFFFFFDFA),
                checkedTrackColor = FilmPalette.Sage,
                checkedBorderColor = FilmPalette.Sage,
                uncheckedThumbColor = FilmPalette.CardSurface,
                uncheckedTrackColor = FilmPalette.Hairline,
                uncheckedBorderColor = FilmPalette.Hairline
            )
        )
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
            color = FilmPalette.InkMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.width(48.dp)
        )
        Text(
            text = value,
            color = FilmPalette.InkSecondary,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun KeepAliveCard(
    isIgnoringBatteryOpt: Boolean,
    onOpenBatteryOptimization: () -> Unit
) {
    FilmCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "后台保活建议",
                    color = FilmPalette.Ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            if (isIgnoringBatteryOpt) FilmPalette.SageSoft else FilmPalette.SoftTonal
                        )
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (isIgnoringBatteryOpt) "已忽略电池优化" else "建议开启",
                        color = if (isIgnoringBatteryOpt) FilmPalette.Sage else FilmPalette.InkSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Text(
                text = "为避免系统省电策略回收无障碍服务，请将「防跳护盾」加入忽略电池优化名单；国产 ROM 也可在最近任务中上锁固定。",
                color = FilmPalette.InkSecondary,
                fontSize = 12.sp,
                lineHeight = 18.sp
            )

            OutlinedButton(
                onClick = onOpenBatteryOptimization,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, FilmPalette.Hairline),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = FilmPalette.PaperBg,
                    contentColor = if (isIgnoringBatteryOpt) FilmPalette.InkSecondary else FilmPalette.Ink
                ),
                contentPadding = PaddingValues(vertical = 11.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (isIgnoringBatteryOpt) "查看电池优化设置" else "忽略电池优化",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.4.sp
                )
            }
        }
    }
}

@Composable
private fun FilmCard(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = FilmPalette.CardSurface,
        border = BorderStroke(1.dp, FilmPalette.Hairline),
        shadowElevation = 0.dp,
        content = content
    )
}
