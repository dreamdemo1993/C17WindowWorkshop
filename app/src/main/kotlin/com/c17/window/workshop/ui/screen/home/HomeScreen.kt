package com.c17.window.workshop.ui.screen.home

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.c17.window.workshop.apps.SelectableEntry
import com.c17.window.workshop.config.OutsideTapCloseMode
import com.c17.window.workshop.config.TriggerShape
import com.c17.window.workshop.framework.FrameworkConnectionState
import com.c17.window.workshop.framework.FrameworkConnectionStatus
import com.c17.window.workshop.ui.theme.MistButton
import com.c17.window.workshop.ui.theme.MistCard
import com.c17.window.workshop.ui.theme.MistSectionTitle
import com.c17.window.workshop.ui.theme.MistTopBar
import com.c17.window.workshop.ui.theme.MistWindowIllustration
import com.c17.window.workshop.ui.theme.mistColors
import top.yukonga.miuix.kmp.basic.Text

@Composable
internal fun HomeScreen(
    state: FrameworkConnectionState,
    apps: List<SelectableEntry>,
    sidebarEntries: List<SelectableEntry>,
    bottomPadding: Dp = 0.dp,
    onToggleModule: (Boolean) -> Unit,
    onRequestScopes: () -> Unit,
    onCornerSidesChange: (Boolean, Boolean) -> Unit,
    onOutsideTapCloseModeChange: (OutsideTapCloseMode) -> Unit,
    onOpenPinnedApps: () -> Unit,
    onOpenGestureSettings: () -> Unit,
) {
    val colors = mistColors()
    val settings = state.settings
    val connected = state.status == FrameworkConnectionStatus.Connected
    val scopesReady = state.missingScopes.isEmpty()
    val running = connected && scopesReady && settings.enabled
    val statusText = when {
        !connected -> "等待框架服务"
        !scopesReady -> "缺少 ${state.missingScopes.size} 项作用域"
        settings.enabled -> "模块运行中"
        else -> "模块已停用"
    }
    val labels = remember(apps, sidebarEntries) {
        (apps + sidebarEntries).associate { it.target to it.label }
    }
    val pinnedLabels = settings.pinnedTargets.take(6).map { target ->
        labels[target] ?: "不可用"
    }
    val sideText = when {
        settings.leftCornerEnabled && settings.rightCornerEnabled -> "左右下角"
        settings.leftCornerEnabled -> "仅左下角"
        settings.rightCornerEnabled -> "仅右下角"
        else -> "未启用"
    }
    val shapeText = if (settings.triggerShape == TriggerShape.Triangle) "三角形" else "扇形"
    val rangeText = if (settings.triggerShape == TriggerShape.Triangle) {
        "${settings.triggerHorizontalDp} × ${settings.triggerVerticalDp} dp"
    } else {
        "${settings.cornerTriggerRangeDp} dp"
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = bottomPadding + 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp)) {
                MistTopBar(title = "C17小窗工坊", subtitle = "轻松呼出，快速处理")
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(Brush.linearGradient(listOf(colors.heroStart, colors.heroEnd)))
                        .padding(22.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(if (running) colors.success else colors.accent),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = statusText,
                                    color = colors.heroInk,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = if (connected) {
                                    "${state.frameworkName ?: "LSPosed"} · API ${state.apiVersion ?: "—"}"
                                } else {
                                    "等待 LSPosed 框架连接"
                                },
                                color = colors.heroSub,
                                fontSize = 13.sp,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (scopesReady) "作用域 4 / 4" else "作用域 ${4 - state.missingScopes.size} / 4",
                                color = colors.heroSub,
                                fontSize = 13.sp,
                            )
                            Spacer(Modifier.height(16.dp))
                            if (!scopesReady && connected) {
                                MistButton(text = "授权作用域", onClick = onRequestScopes)
                            } else {
                                MistButton(
                                    text = if (settings.enabled) "停用模块" else "启用模块",
                                    onClick = { onToggleModule(!settings.enabled) },
                                    enabled = connected,
                                    primary = !settings.enabled,
                                )
                            }
                        }
                        MistWindowIllustration(modifier = Modifier.size(width = 132.dp, height = 118.dp))
                    }
                }

                MistSectionTitle(title = "快捷项", trailing = "${pinnedLabels.size} / 6")
                MistCard(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    onClick = onOpenPinnedApps,
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        if (pinnedLabels.isEmpty()) {
                            Text(text = "还没有固定项，点击添加应用或工具", color = colors.subText, fontSize = 14.sp)
                        } else {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                pinnedLabels.forEach { label ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(colors.accentSoft)
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                    ) {
                                        Text(text = label, color = colors.accent, fontSize = 13.sp, maxLines = 1)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(text = "管理快捷项  ›", color = colors.accent, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                }

                MistSectionTitle(title = "手势概览")
                MistCard(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    onClick = onOpenGestureSettings,
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        HomeInfoRow("触发位置", sideText)
                        HomeInfoRow("触发热区", shapeText)
                        HomeInfoRow("触发范围", rangeText)
                        HomeInfoRow("图标距离角落", "${settings.radialRadiusPercent}%")
                        HomeInfoRow("窗外关闭", settings.outsideTapCloseMode.displayName())
                        HomeInfoRow("上滑迷你窗", if (settings.handleSwipeUpToMiniEnabled) "开启" else "关闭")
                    }
                }

                MistSectionTitle(title = "设备信息")
                MistCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        HomeInfoRow("Android", Build.VERSION.RELEASE)
                        HomeInfoRow("设备", "${Build.MANUFACTURER} ${Build.MODEL}")
                        HomeInfoRow("模块版本", "v${com.c17.window.workshop.BuildConfig.VERSION_NAME}")
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun HomeInfoRow(label: String, value: String) {
    val colors = mistColors()
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text = label, color = colors.subText, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(text = value, color = colors.text, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

private fun OutsideTapCloseMode.displayName(): String = when (this) {
    OutsideTapCloseMode.Disabled -> "关闭"
    OutsideTapCloseMode.SingleTap -> "单击"
    OutsideTapCloseMode.DoubleTap -> "双击"
}
