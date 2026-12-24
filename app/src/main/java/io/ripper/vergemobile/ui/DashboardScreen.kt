package io.ripper.vergemobile.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AltRoute
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.ripper.vergemobile.R
import io.ripper.vergemobile.api.ProxyGroupInfo
import io.ripper.vergemobile.api.ProxyNodeInfo
import io.ripper.vergemobile.api.TrafficSample
import io.ripper.vergemobile.core.TrafficStatsSnapshot
import io.ripper.vergemobile.ui.theme.LocalVergeAccent
import io.ripper.vergemobile.ui.theme.LocalVergeDarkTheme
import io.ripper.vergemobile.ui.theme.VergeColors
import io.ripper.vergemobile.ui.theme.tabular
import io.ripper.vergemobile.vpn.VpnState
import kotlinx.coroutines.delay
import kotlin.math.max

@Composable
fun DashboardScreen(
    ui: UiState,
    onStartVpn: () -> Unit,
    onStopVpn: () -> Unit,
    onSwitchMode: (String) -> Unit,
    onCheckConnectivity: () -> Unit,
    onCheckSingleConnectivity: (ConnectivityTarget) -> Unit = {},
    onAddConnectivityTarget: (String, String) -> Result<Unit> = { _, _ -> Result.success(Unit) },
    onRemoveConnectivityTarget: (String) -> Unit = {},
    onResetConnectivityTargets: () -> Unit = {},
    onResetTrafficStats: () -> Unit = {},
    onSelectProxy: (String, String) -> Unit = { _, _ -> },
    onSelectRuleEntry: (String) -> Unit = {},
    onUnfixProxy: (String) -> Unit = {},
    onTestSingleNode: (String, String?) -> Unit = { _, _ -> },
    onTestGroup: (String) -> Unit = {},
    onNavigateToProxies: () -> Unit,
    onNavigateToProfiles: () -> Unit,
    onNavigateToConnections: () -> Unit,
    onNavigateToLogs: () -> Unit,
    onNavigateToSettings: () -> Unit
) {
    val isRunning = ui.vpnState is VpnState.Running
    val isStarting = ui.vpnState is VpnState.Starting
    val hasProfile = ui.activeProfileId != null
    val haptic = LocalHapticFeedback.current
    val isDark = LocalVergeDarkTheme.current

    var elapsedSec by remember(ui.vpnState) { mutableLongStateOf(0L) }
    LaunchedEffect(ui.vpnState) {
        val runningState = ui.vpnState as? VpnState.Running
        if (runningState == null) {
            elapsedSec = 0L
        } else {
            while (true) {
                elapsedSec = ((System.currentTimeMillis() - runningState.connectedSinceEpochMs) / 1000L).coerceAtLeast(0L)
                delay(1000L)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
        // 1. Custom Brand Header
        BrandTopHeader(
            isRunning = isRunning,
            isStarting = isStarting,
            elapsedSec = elapsedSec
        )

        // 2. Hero Connection Card with Concentric Arcs & 3-Column Telemetry
        HeroConnectionCard(
            ui = ui,
            isRunning = isRunning,
            isStarting = isStarting,
            hasProfile = hasProfile,
            onPrimaryAction = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                when {
                    isRunning -> onStopVpn()
                    !hasProfile -> onNavigateToProfiles()
                    !isStarting -> onStartVpn()
                }
            }
        )

        // Dedicated Error Recovery Banner
        val errState = ui.vpnState as? VpnState.Error
        if (errState != null) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.error.copy(alpha = 0.08f),
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.ErrorOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = errState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = onNavigateToLogs) { Text("查看日志") }
                        TextButton(onClick = onStartVpn) { Text("重试") }
                    }
                }
            }
        }

        // 3. Connected 3-Way Segmented Outbound Mode Control with Icons
        ConnectedModeSegmentedControl(
            mode = ui.mode,
            enabled = isRunning,
            onSwitchMode = { newMode ->
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSwitchMode(newMode)
            }
        )

        // 3.5 Cascading Current Node Selector (规则入口 -> 代理组 -> 节点)
        val activeGroups = if (isRunning && ui.groups.isNotEmpty()) ui.groups else ui.previewGroups
        val activeRuleCounts = if (isRunning && ui.ruleEntryCounts.isNotEmpty()) ui.ruleEntryCounts else ui.previewRuleEntryCounts
        val activeDefaultRuleEntry = if (isRunning && ui.ruleEntryCounts.isNotEmpty()) ui.defaultRuleEntry else ui.previewDefaultRuleEntry
        if (activeGroups.isNotEmpty()) {
            CurrentNodeCascadeCard(
                groups = activeGroups,
                ruleEntryCounts = activeRuleCounts,
                defaultRuleEntry = activeDefaultRuleEntry,
                selectedRuleEntry = ui.selectedRuleEntry,
                nodes = ui.nodes,
                isRunning = isRunning,
                testingNodeName = ui.testingNodeName,
                testingGroupName = ui.testingGroupName,
                testingNodes = ui.testingNodes,
                onSelectRuleEntry = onSelectRuleEntry,
                onSelectProxy = { groupName, nodeName ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelectProxy(groupName, nodeName)
                },
                onUnfixProxy = onUnfixProxy,
                onTestSingleNode = { nodeName, groupName ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onTestSingleNode(nodeName, groupName)
                },
                onTestGroup = { groupName ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onTestGroup(groupName)
                },
                onNavigateToProxies = onNavigateToProxies
            )
        }

        // 4. 2-Column Bento Shortcut Cards
        val activeProfileTitle = ui.profiles.firstOrNull { it.id == ui.activeProfileId }?.name ?: "管理配置"
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BentoShortcutCard(
                modifier = Modifier.weight(1f),
                icon = Icons.Default.Folder,
                iconTint = MaterialTheme.colorScheme.primary,
                title = "配置文件",
                subtitle = activeProfileTitle,
                onClick = onNavigateToProfiles
            )
            BentoShortcutCard(
                modifier = Modifier.weight(1f),
                icon = Icons.Default.Dns,
                iconTint = VergeColors.LatencyGood,
                title = "活动连接",
                subtitle = "${ui.connections.size} 个连接",
                onClick = onNavigateToConnections
            )
        }

        // 4.5 Connectivity Check Card
        ConnectivityCheckCard(
            targets = ui.connectivityTargets,
            results = ui.connectivityResults,
            isChecking = ui.isCheckingConnectivity,
            onCheck = onCheckConnectivity,
            onCheckSingle = onCheckSingleConnectivity,
            onAddTarget = onAddConnectivityTarget,
            onRemoveTarget = onRemoveConnectivityTarget,
            onResetTargets = onResetConnectivityTargets
        )

        // 5. Compact Dashed-Grid Traffic Sparkline & Persistent Stats Card
        CompactSparklineCard(
            traffic = ui.traffic,
            history = ui.trafficHistory,
            trafficStats = ui.trafficStats,
            onResetTrafficStats = onResetTrafficStats
        )

        // 6. Security Status Banner
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .clickable(onClick = onNavigateToSettings),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = if (isDark) 0.dp else 2.dp,
            border = if (isDark) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(VergeColors.LatencyGood.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Shield,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = VergeColors.LatencyGood
                        )
                    }
                    Text(
                        text = "回环隔离 · 动态密钥 · 分应用直连 (${ui.bypassedPackages.size})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun BrandTopHeader(
    isRunning: Boolean,
    isStarting: Boolean,
    elapsedSec: Long
) {
    val accent = LocalVergeAccent.current
    val isDark = LocalVergeDarkTheme.current
    val wordmarkBrush = Brush.linearGradient(
        colors = if (isDark) {
            listOf(Color.White, Color(0xFFBAE6FD), Color(0xFF38BDF8))
        } else {
            listOf(Color(0xFF0F172A), accent.heroLightStart, accent.heroLightEnd)
        }
    )
    val wordmark = buildAnnotatedString {
        withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold)) {
            append("Verge")
        }
        withStyle(SpanStyle(fontWeight = FontWeight.Medium)) {
            append("Mobile")
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF0F172A),
                                Color(0xFF172554),
                                Color(0xFF0C4A6E)
                            )
                        )
                    )
                    .then(
                        if (isDark) {
                            Modifier.border(
                                BorderStroke(0.6.dp, Color(0xFF38BDF8).copy(alpha = 0.30f)),
                                RoundedCornerShape(10.dp)
                            )
                        } else {
                            Modifier
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_launcher_foreground),
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxSize()
                        .scale(1.36f)
                )
            }
            Text(
                text = wordmark,
                style = TextStyle(
                    brush = wordmarkBrush,
                    fontFamily = FontFamily.Serif,
                    fontStyle = FontStyle.Italic,
                    fontSize = 21.sp,
                    letterSpacing = (-0.4).sp
                ),
                maxLines = 1
            )
        }

        val pillBg = when {
            isRunning -> VergeColors.LatencyGood.copy(alpha = 0.12f)
            isStarting -> VergeColors.LatencyMedium.copy(alpha = 0.12f)
            else -> MaterialTheme.colorScheme.surfaceVariant
        }
        val pillTextColor = when {
            isRunning -> VergeColors.LatencyGood
            isStarting -> VergeColors.LatencyMedium
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = pillBg
        ) {
            Text(
                text = when {
                    isRunning -> "已连接 · ${formatDuration(elapsedSec)}"
                    isStarting -> "启动中..."
                    else -> "未连接"
                },
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                style = MaterialTheme.typography.bodySmall.tabular(),
                fontWeight = FontWeight.SemiBold,
                color = pillTextColor
            )
        }
    }
}

@Composable
private fun HeroConnectionCard(
    ui: UiState,
    isRunning: Boolean,
    isStarting: Boolean,
    hasProfile: Boolean,
    onPrimaryAction: () -> Unit
) {
    val accent = LocalVergeAccent.current
    val isDark = LocalVergeDarkTheme.current
    val targetStart = when {
        isDark && isRunning -> accent.heroDarkGlow.copy(alpha = 0.24f).compositeOver(Color(0xFF121826))
        isDark -> Color(0xFF141B2B)
        isRunning -> accent.heroLightStart
        else -> Color(0xFF334155)
    }
    val targetEnd = when {
        isDark && isRunning -> Color(0xFF0E1420)
        isDark -> Color(0xFF0D1320)
        isRunning -> accent.heroLightEnd
        else -> Color(0xFF475569)
    }
    val startColor by animateColorAsState(
        targetValue = targetStart,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "heroStart"
    )
    val endColor by animateColorAsState(
        targetValue = targetEnd,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "heroEnd"
    )
    val heroBorder = if (isDark) {
        BorderStroke(
            1.dp,
            if (isRunning) accent.darkPrimary.copy(alpha = 0.38f) else MaterialTheme.colorScheme.outlineVariant
        )
    } else {
        null
    }
    val powerBg = when {
        isRunning && isDark -> Color(0xFFEF4444).copy(alpha = 0.14f)
        isRunning -> Color.White.copy(alpha = 0.94f)
        isDark && hasProfile -> accent.darkPrimary.copy(alpha = 0.16f)
        isDark -> Color(0xFF94A3B8).copy(alpha = 0.14f)
        hasProfile -> Color.White.copy(alpha = 0.24f)
        else -> Color.White.copy(alpha = 0.22f)
    }
    val powerBorder = when {
        isRunning && isDark -> BorderStroke(1.dp, Color(0xFFF87171).copy(alpha = 0.42f))
        isRunning -> BorderStroke(1.dp, Color.White)
        isDark && hasProfile -> BorderStroke(1.dp, accent.darkPrimary.copy(alpha = 0.42f))
        isDark -> BorderStroke(1.dp, Color(0xFF94A3B8).copy(alpha = 0.22f))
        else -> BorderStroke(1.dp, Color.White.copy(alpha = 0.38f))
    }
    val powerIconTint = when {
        isRunning && isDark -> Color(0xFFF87171)
        isRunning -> Color(0xFFEF4444)
        isDark && hasProfile -> accent.darkPrimary
        else -> Color.White
    }
    val heroMetaColor = if (isDark) Color(0xFFCBD5E1) else Color.White.copy(alpha = 0.90f)
    val heroSubColor = if (isDark) Color(0xFF94A3B8) else Color.White.copy(alpha = 0.84f)
    val uploadValueColor = if (isDark) Color(0xFF7DD3FC) else Color.White
    val totalValueColor = if (isDark) Color(0xFFE2E8F0) else Color.White

    val activeProfileName = when (val s = ui.vpnState) {
        is VpnState.Running -> s.profileName
        else -> ui.profiles.firstOrNull { it.id == ui.activeProfileId }?.name ?: "尚未导入配置"
    }

    val pulseTransition = rememberInfiniteTransition(label = "heroPulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "heroPulseAlpha"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(startColor, endColor),
                    start = Offset.Zero,
                    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
                )
            )
            .then(
                if (heroBorder != null) Modifier.border(heroBorder, RoundedCornerShape(26.dp))
                else Modifier
            )
    ) {
        // Subtle concentric decorative signal arcs on the right side
        Canvas(
            modifier = Modifier
                .matchParentSize()
        ) {
            val cx = size.width - 52.dp.toPx()
            val cy = 58.dp.toPx()
            val arcColor = Color.White.copy(alpha = if (isRunning) 0.08f else 0.04f)
            listOf(52.dp, 82.dp, 114.dp).forEach { r ->
                drawCircle(
                    color = arcColor,
                    radius = r.toPx(),
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.dp.toPx())
                )
            }
        }

        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    if (isRunning) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .alpha(pulseAlpha)
                                .clip(CircleShape)
                                .background(Color(0xFF34D399))
                        )
                    }
                    Text(
                        text = when {
                            isRunning -> "Mihomo 内核运行中"
                            isStarting -> "正在启动 VPN 隧道..."
                            !hasProfile -> "快速开始"
                            else -> "准备就绪"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = heroMetaColor,
                        fontWeight = FontWeight.Medium
                    )
                }
                if (ui.coreVersion != "-") {
                    Text(
                        text = ui.coreVersion,
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = heroSubColor
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 14.dp)) {
                    Text(
                        text = activeProfileName,
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = when {
                            isRunning -> "TUN 虚拟网卡已接管系统流量"
                            !hasProfile -> "点击右侧按钮前往导入 YAML 配置"
                            else -> "点击右侧播放键连接网络"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = heroSubColor
                    )
                }

                // Compact circular action button
                Surface(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(enabled = !isStarting, onClick = onPrimaryAction),
                    shape = CircleShape,
                    color = powerBg,
                    border = powerBorder,
                    shadowElevation = 0.dp
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        when {
                            isStarting -> CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = powerIconTint,
                                strokeWidth = 2.2.dp
                            )
                            !hasProfile -> Icon(
                                imageVector = Icons.Default.FileOpen,
                                contentDescription = "导入配置",
                                modifier = Modifier.size(22.dp),
                                tint = powerIconTint
                            )
                            isRunning -> Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = "停止",
                                modifier = Modifier.size(28.dp),
                                tint = powerIconTint
                            )
                            else -> Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "启动",
                                modifier = Modifier
                                    .size(30.dp)
                                    .padding(start = 2.dp),
                                tint = powerIconTint
                            )
                        }
                    }
                }
            }

            // Clean hairline 3-column telemetry row
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = if (isDark) Color(0xFF94A3B8).copy(alpha = 0.16f) else Color.White.copy(alpha = 0.22f)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                TelemetryColumn(
                    modifier = Modifier.weight(1f),
                    label = "↓ 下载",
                    value = formatRate(ui.traffic.downBytesPerSec),
                    valueColor = Color.White,
                    labelColor = heroSubColor
                )
                Box(modifier = Modifier.width(0.5.dp).height(26.dp).background(Color.White.copy(alpha = 0.16f)))
                TelemetryColumn(
                    modifier = Modifier.weight(1f),
                    label = "↑ 上传",
                    value = formatRate(ui.traffic.upBytesPerSec),
                    valueColor = uploadValueColor,
                    labelColor = heroSubColor
                )
                Box(modifier = Modifier.width(0.5.dp).height(26.dp).background(Color.White.copy(alpha = 0.16f)))
                TelemetryColumn(
                    modifier = Modifier.weight(1f),
                    label = "本次累计",
                    value = formatBytes(ui.totalDownBytes + ui.totalUpBytes),
                    valueColor = totalValueColor,
                    labelColor = heroSubColor
                )
            }
            }
        }
    }
}

@Composable
private fun TelemetryColumn(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    valueColor: Color,
    labelColor: Color = Color(0xFF94A3B8)
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = labelColor
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.tabular(),
            fontWeight = FontWeight.SemiBold,
            color = valueColor,
            maxLines = 1
        )
    }
}

private enum class CascadeNodeSort(val label: String) {
    DEFAULT("默认"),
    DELAY("延迟"),
    NAME("名称");

    fun next(): CascadeNodeSort = when (this) {
        DEFAULT -> DELAY
        DELAY -> NAME
        NAME -> DEFAULT
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CurrentNodeCascadeCard(
    groups: List<ProxyGroupInfo>,
    ruleEntryCounts: Map<String, Int>,
    defaultRuleEntry: String?,
    selectedRuleEntry: String?,
    nodes: Map<String, ProxyNodeInfo>,
    isRunning: Boolean,
    testingNodeName: String?,
    testingGroupName: String?,
    testingNodes: Set<String> = emptySet(),
    onSelectRuleEntry: (String) -> Unit,
    onSelectProxy: (String, String) -> Unit,
    onUnfixProxy: (String) -> Unit,
    onTestSingleNode: (String, String?) -> Unit,
    onTestGroup: (String) -> Unit,
    onNavigateToProxies: () -> Unit
) {
    val isDark = LocalVergeDarkTheme.current
    val haptic = LocalHapticFeedback.current
    val groupByName = remember(groups) { groups.associateBy { it.name } }
    val ruleEntryGroups = remember(groups, ruleEntryCounts) {
        val withRules = groups.filter { (ruleEntryCounts[it.name] ?: 0) > 0 }
            .sortedByDescending { ruleEntryCounts[it.name] ?: 0 }
        if (withRules.isNotEmpty()) withRules else groups
    }
    val entryGroup = ruleEntryGroups.firstOrNull { it.name == selectedRuleEntry }
        ?: groupByName[selectedRuleEntry]
        ?: ruleEntryGroups.firstOrNull { it.name == defaultRuleEntry }
        ?: groupByName[defaultRuleEntry]
        ?: ruleEntryGroups.first()

    val chain = remember(entryGroup, groupByName) {
        val list = mutableListOf<ProxyGroupInfo>()
        val visited = mutableSetOf<String>()
        var cursor: ProxyGroupInfo? = entryGroup
        repeat(6) {
            val g = cursor ?: return@repeat
            if (!visited.add(g.name)) return@repeat
            list.add(g)
            val next = groupByName[g.now]
            cursor = if (next != null && next.name !in visited) next else null
        }
        list
    }
    val intermediateHops = chain.dropLast(1)
    val leafGroup = chain.last()
    val leafNodeName = leafGroup.now.ifBlank { "未选择" }
    val leafNodeInfo = nodes[leafGroup.now]
    val leafRegion = remember(leafNodeName) { detectRegionBadge(leafNodeName) }
    val leafDelay = leafNodeInfo?.delayMs
    val isTestingLeaf = leafGroup.now.isNotBlank() && (testingNodeName == leafGroup.now || leafGroup.now in testingNodes)
    val isTestingLeafGroup = testingGroupName == leafGroup.name

    var pickingEntry by remember { mutableStateOf(false) }
    var pickingHopGroup by remember { mutableStateOf<ProxyGroupInfo?>(null) }
    var nodeSort by remember { mutableStateOf(CascadeNodeSort.DEFAULT) }

    val statusWifiTint = when {
        leafDelay == null -> MaterialTheme.colorScheme.primary
        leafDelay <= 0 || leafDelay >= 600 -> VergeColors.LatencyBad
        leafDelay < 200 -> VergeColors.LatencyGood
        else -> VergeColors.LatencyMedium
    }

    val bannerBg = MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.14f else 0.08f)
        .compositeOver(MaterialTheme.colorScheme.surface)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = if (isDark) 0.dp else 2.dp,
        border = if (isDark) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(statusWifiTint.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Wifi,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = statusWifiTint
                        )
                    }
                    Text(
                        text = "当前节点",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isRunning && leafGroup.now.isNotBlank()) {
                        IconButton(
                            onClick = { onTestGroup(leafGroup.name) },
                            enabled = !isTestingLeaf && !isTestingLeafGroup,
                            modifier = Modifier.size(30.dp)
                        ) {
                            if (isTestingLeaf || isTestingLeafGroup) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Bolt,
                                    contentDescription = "测速当前代理组",
                                    modifier = Modifier.size(17.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            nodeSort = nodeSort.next()
                        },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Sort,
                            contentDescription = "节点排序：${nodeSort.label}",
                            modifier = Modifier.size(17.dp),
                            tint = if (nodeSort != CascadeNodeSort.DEFAULT) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onNavigateToProxies),
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "代理",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Active Leaf Node Banner
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(enabled = isRunning && leafGroup.now.isNotBlank() && !isTestingLeaf) {
                        onTestSingleNode(leafGroup.now, leafGroup.name)
                    },
                shape = RoundedCornerShape(14.dp),
                color = bannerBg,
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)),
                shadowElevation = 0.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f).padding(end = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (leafRegion != null) {
                                Text(text = leafRegion, style = MaterialTheme.typography.bodyMedium)
                            }
                            Text(
                                text = leafNodeName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (!leafGroup.fixed.isNullOrBlank() && leafGroup.type != "Selector") {
                                Icon(
                                    imageVector = Icons.Default.PushPin,
                                    contentDescription = "已固定",
                                    modifier = Modifier.size(13.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = leafNodeInfo?.type?.ifBlank { leafGroup.type } ?: leafGroup.type,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val capTag = when {
                                leafNodeInfo?.xudp == true -> "XUDP"
                                leafNodeInfo?.udp == true -> "UDP"
                                else -> null
                            }
                            if (capTag != null) {
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = Color.Transparent,
                                    border = BorderStroke(
                                        0.6.dp,
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.40f)
                                    ),
                                    shadowElevation = 0.dp
                                ) {
                                    Text(
                                        text = capTag,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 0.5.dp),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    DelayBadgePill(
                        delayMs = leafDelay,
                        isTesting = isTestingLeaf
                    )
                }
            }

            // Cascading Outlined Fields: 规则入口 -> 代理组 (2-col) -> 节点
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val entryRuleCount = ruleEntryCounts[entryGroup.name]?.takeIf { it > 0 }
                CascadeOutlinedField(
                    modifier = Modifier.fillMaxWidth(),
                    label = "规则入口",
                    value = entryGroup.name,
                    meta = entryRuleCount?.let { "$it 条规则" } ?: "${entryGroup.all.size} 项",
                    delayMs = null,
                    showEmptyDelayDash = false,
                    isPinned = false,
                    compact = false,
                    enabled = true,
                    onClick = { pickingEntry = true }
                )

                intermediateHops.chunked(2).forEach { rowHops ->
                    val isTwoCol = rowHops.size == 2
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowHops.forEach { hopGroup ->
                            val hopTarget = hopGroup.now.ifBlank { "自动" }
                            val hopDelay = nodes[hopGroup.now]?.delayMs
                            val hopTesting = hopGroup.now.isNotBlank() && (testingNodeName == hopGroup.now || hopGroup.now in testingNodes)
                            val hopPinned = !hopGroup.fixed.isNullOrBlank() && hopGroup.type != "Selector"
                            CascadeOutlinedField(
                                modifier = Modifier.weight(1f),
                                label = "代理组",
                                value = hopTarget,
                                meta = null,
                                delayMs = hopDelay,
                                isTesting = hopTesting,
                                showEmptyDelayDash = true,
                                isPinned = hopPinned,
                                onUnfix = if (isRunning && hopPinned) {
                                    {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onUnfixProxy(hopGroup.name)
                                    }
                                } else {
                                    null
                                },
                                compact = isTwoCol,
                                enabled = isRunning && hopGroup.isManualOrPinnable,
                                onClick = { pickingHopGroup = hopGroup }
                            )
                        }
                    }
                }

                val leafPinned = !leafGroup.fixed.isNullOrBlank() && leafGroup.type != "Selector"
                CascadeOutlinedField(
                    modifier = Modifier.fillMaxWidth(),
                    label = "节点",
                    value = leafNodeName,
                    meta = null,
                    delayMs = leafDelay,
                    isTesting = isTestingLeaf,
                    showEmptyDelayDash = true,
                    isPinned = leafPinned,
                    onUnfix = if (isRunning && leafPinned) {
                        {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onUnfixProxy(leafGroup.name)
                        }
                    } else {
                        null
                    },
                    compact = false,
                    enabled = isRunning && leafGroup.isManualOrPinnable,
                    onClick = { pickingHopGroup = leafGroup }
                )
            }
        }
    }

    if (pickingEntry) {
        val entryMeta = remember(ruleEntryGroups, ruleEntryCounts) {
            ruleEntryGroups.associate { g ->
                val c = ruleEntryCounts[g.name] ?: 0
                g.name to if (c > 0) "$c 条规则" else "${g.all.size} 项"
            }
        }
        CascadePickerSheet(
            title = "选择规则入口",
            subtitle = "共 ${ruleEntryGroups.size} 个规则入口",
            options = ruleEntryGroups.map { it.name },
            currentSelection = entryGroup.name,
            nodes = nodes,
            groupByName = groupByName,
            optionMeta = entryMeta,
            showUnfix = false,
            onUnfix = {},
            onSelect = { name ->
                onSelectRuleEntry(name)
                pickingEntry = false
            },
            onDismiss = { pickingEntry = false }
        )
    }

    val activeHop = pickingHopGroup
    if (activeHop != null) {
        val showUnfix = isRunning && !activeHop.fixed.isNullOrBlank() && activeHop.type != "Selector"
        CascadePickerSheet(
            title = activeHop.name,
            subtitle = "${activeHop.type} · ${activeHop.all.size} 项",
            options = activeHop.all,
            currentSelection = activeHop.now,
            nodes = nodes,
            groupByName = groupByName,
            showUnfix = showUnfix,
            isTestingGroup = testingGroupName == activeHop.name,
            testingNodes = testingNodes,
            nodeSort = nodeSort,
            onCycleSort = { nodeSort = nodeSort.next() },
            onTestGroup = if (isRunning) ({ onTestGroup(activeHop.name) }) else null,
            onUnfix = {
                onUnfixProxy(activeHop.name)
                pickingHopGroup = null
            },
            onSelect = { option ->
                onSelectProxy(activeHop.name, option)
                pickingHopGroup = null
            },
            onDismiss = { pickingHopGroup = null }
        )
    }
}

@Composable
private fun CascadeOutlinedField(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    meta: String? = null,
    delayMs: Int? = null,
    isTesting: Boolean = false,
    showEmptyDelayDash: Boolean = false,
    isPinned: Boolean = false,
    onUnfix: (() -> Unit)? = null,
    compact: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val isDark = LocalVergeDarkTheme.current
    val pinTint = if (isDark) Color(0xFFF87171) else Color(0xFFEF4444)
    Box(modifier = modifier) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 7.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(enabled = enabled, onClick = onClick),
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant
            ),
            shadowElevation = 0.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (compact) 10.dp else 12.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp)
            ) {
                Text(
                    text = value,
                    modifier = Modifier.weight(1f),
                    style = (if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium),
                    fontWeight = FontWeight.Medium,
                    color = if (enabled) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
                ) {
                    if (meta != null) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    when {
                        isTesting -> DelayBadgePill(delayMs = delayMs, isTesting = true)
                        delayMs != null -> DelayBadgePill(delayMs = delayMs, isTesting = false)
                        showEmptyDelayDash -> Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shadowElevation = 0.dp
                        ) {
                            Text(
                                text = "-",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall.tabular(),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Text(
            text = label,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 10.dp)
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 4.dp),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )

        if (isPinned) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 22.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .then(
                        if (onUnfix != null) Modifier.clickable(onClick = onUnfix)
                        else Modifier
                    )
                    .padding(horizontal = 3.dp, vertical = 1.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PushPin,
                    contentDescription = "点击取消固定",
                    modifier = Modifier.size(13.dp),
                    tint = pinTint
                )
            }
        }
    }
}

@Composable
private fun DelayBadgePill(delayMs: Int?, isTesting: Boolean) {
    if (isTesting) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
                CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 1.8.dp)
            }
        }
        return
    }
    val (bgColor, fgColor, label) = when {
        delayMs == null -> Triple(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
            "--"
        )
        delayMs <= 0 -> Triple(
            VergeColors.LatencyBad,
            Color.White,
            "超时"
        )
        delayMs < 200 -> Triple(
            VergeColors.LatencyGood,
            Color.White,
            "$delayMs"
        )
        delayMs < 600 -> Triple(
            VergeColors.LatencyMedium,
            Color.White,
            "$delayMs"
        )
        else -> Triple(
            VergeColors.LatencyBad,
            Color.White,
            "$delayMs"
        )
    }
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bgColor
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall.tabular(),
            fontWeight = FontWeight.SemiBold,
            color = fgColor,
            maxLines = 1
        )
    }
}

@Composable
private fun SoftDelayPill(delayMs: Int?) {
    val isDark = LocalVergeDarkTheme.current
    val (tint, label) = when {
        delayMs == null -> MaterialTheme.colorScheme.onSurfaceVariant to "--"
        delayMs <= 0 -> VergeColors.LatencyBad to "超时"
        delayMs < 200 -> VergeColors.LatencyGood to "$delayMs ms"
        delayMs < 600 -> VergeColors.LatencyMedium to "$delayMs ms"
        else -> VergeColors.LatencyBad to "$delayMs ms"
    }
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = tint.copy(alpha = if (isDark) 0.16f else 0.12f),
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(tint)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.tabular(),
                fontWeight = FontWeight.SemiBold,
                color = tint,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CascadePickerSheet(
    title: String,
    subtitle: String,
    options: List<String>,
    currentSelection: String,
    nodes: Map<String, ProxyNodeInfo>,
    groupByName: Map<String, ProxyGroupInfo>,
    optionMeta: Map<String, String> = emptyMap(),
    showUnfix: Boolean,
    isTestingGroup: Boolean = false,
    testingNodes: Set<String> = emptySet(),
    nodeSort: CascadeNodeSort = CascadeNodeSort.DEFAULT,
    onCycleSort: (() -> Unit)? = null,
    onTestGroup: (() -> Unit)? = null,
    onUnfix: () -> Unit,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = LocalVergeDarkTheme.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    var useGrid by remember(title, options.size) { mutableStateOf(options.size > 10) }
    val filtered = remember(options, query, nodeSort, nodes, onCycleSort) {
        val q = query.trim()
        val matched = if (q.isEmpty()) options else options.filter { it.contains(q, ignoreCase = true) }
        if (onCycleSort == null) {
            matched
        } else {
            when (nodeSort) {
                CascadeNodeSort.DEFAULT -> matched
                CascadeNodeSort.DELAY -> matched.sortedWith(
                    compareBy<String> { name ->
                        val d = nodes[name]?.delayMs
                        if (d != null && d > 0) d else Int.MAX_VALUE
                    }.thenBy { it.lowercase() }
                )
                CascadeNodeSort.NAME -> matched.sortedBy { it.lowercase() }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (onCycleSort != null) {
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(onClick = onCycleSort),
                            shape = RoundedCornerShape(999.dp),
                            color = if (nodeSort != CascadeNodeSort.DEFAULT) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                            },
                            shadowElevation = 0.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Sort,
                                    contentDescription = "切换排序",
                                    modifier = Modifier.size(14.dp),
                                    tint = if (nodeSort != CascadeNodeSort.DEFAULT) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                                Text(
                                    text = nodeSort.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (nodeSort != CascadeNodeSort.DEFAULT) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    if (options.size > 6) {
                        IconButton(
                            onClick = { useGrid = !useGrid },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = if (useGrid) Icons.Default.ViewAgenda else Icons.Default.GridView,
                                contentDescription = if (useGrid) "切换列表视图" else "切换网格视图",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (onTestGroup != null) {
                        IconButton(
                            onClick = onTestGroup,
                            enabled = !isTestingGroup,
                            modifier = Modifier.size(34.dp)
                        ) {
                            if (isTestingGroup) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(15.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Bolt,
                                    contentDescription = "测速该组",
                                    modifier = Modifier.size(19.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                    if (showUnfix) {
                        TextButton(onClick = onUnfix) {
                            Text("取消固定")
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "关闭",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (options.size > 6) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = if (isDark) Color(0xFF161E2E) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant),
                    shadowElevation = 0.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (query.isEmpty()) {
                                Text(
                                    text = "搜索名称…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            BasicTextField(
                                value = query,
                                onValueChange = { query = it },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary)
                            )
                        }
                        if (query.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "清除",
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable { query = "" },
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "未找到匹配项",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else if (useGrid) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it }) { option ->
                        val isSelected = option == currentSelection
                        val isGroup = option in groupByName
                        val badge = if (isGroup) (detectGroupIcon(option) ?: detectRegionBadge(option)) else detectRegionBadge(option)
                        val displayTitle = if (badge != null) "$badge $option" else option
                        val nodeInfo = nodes[option]
                        val infoType = groupByName[option]?.type ?: nodeInfo?.type.orEmpty()
                        val capTag = if (!isGroup) {
                            when {
                                nodeInfo?.xudp == true -> "XUDP"
                                nodeInfo?.udp == true -> "UDP"
                                else -> null
                            }
                        } else null
                        val customMeta = optionMeta[option]
                        val metaText = when {
                            !customMeta.isNullOrBlank() -> customMeta
                            isGroup && infoType.isNotBlank() -> "$infoType · ${groupByName[option]?.all?.size ?: 0}项"
                            infoType.isNotBlank() && capTag != null -> "$infoType · $capTag"
                            infoType.isNotBlank() -> infoType
                            capTag != null -> capTag
                            else -> ""
                        }
                        val delay = nodeInfo?.delayMs
                        val isItemTesting = option in testingNodes
                        val tileBg = if (isSelected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.16f else 0.10f)
                                .compositeOver(MaterialTheme.colorScheme.surface)
                        } else if (isDark) {
                            Color(0xFF161E2E)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
                                .compositeOver(MaterialTheme.colorScheme.surface)
                        }
                        val borderColor = if (isSelected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.7f else 0.6f)
                        }

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelect(option) },
                            shape = RoundedCornerShape(12.dp),
                            color = tileBg,
                            border = BorderStroke(
                                width = if (isSelected) 1.2.dp else if (isDark) 0.6.dp else 0.5.dp,
                                color = borderColor
                            ),
                            shadowElevation = 0.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 9.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = displayTitle,
                                        modifier = Modifier.weight(1f),
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "当前选中",
                                            modifier = Modifier.size(14.dp),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                if (metaText.isNotBlank() || delay != null || isItemTesting) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = metaText,
                                            modifier = Modifier.weight(1f).padding(end = 4.dp),
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp).tabular(),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (isItemTesting) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(13.dp),
                                                strokeWidth = 1.8.dp,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        } else if (delay != null) {
                                            val delayColor = when {
                                                delay <= 0 -> VergeColors.LatencyBad
                                                delay < 200 -> VergeColors.LatencyGood
                                                delay < 600 -> VergeColors.LatencyMedium
                                                else -> VergeColors.LatencyBad
                                            }
                                            Text(
                                                text = if (delay <= 0) "超时" else "${delay}ms",
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp).tabular(),
                                                fontWeight = FontWeight.SemiBold,
                                                color = delayColor,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    items(filtered, key = { it }) { option ->
                        val isSelected = option == currentSelection
                        val isGroup = option in groupByName
                        val badge = if (isGroup) (detectGroupIcon(option) ?: detectRegionBadge(option)) else detectRegionBadge(option)
                        val displayTitle = if (badge != null) "$badge $option" else option
                        val nodeInfo = nodes[option]
                        val infoType = groupByName[option]?.type ?: nodeInfo?.type.orEmpty()
                        val capTag = if (!isGroup) {
                            when {
                                nodeInfo?.xudp == true -> "XUDP"
                                nodeInfo?.udp == true -> "UDP"
                                else -> null
                            }
                        } else null
                        val delay = nodeInfo?.delayMs
                        val isItemTesting = option in testingNodes
                        val rowBg = if (isSelected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.16f else 0.09f)
                                .compositeOver(MaterialTheme.colorScheme.surface)
                        } else if (isDark) {
                            Color(0xFF161E2E)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
                                .compositeOver(MaterialTheme.colorScheme.surface)
                        }
                        val borderColor = if (isSelected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.7f else 0.6f)
                        }

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelect(option) },
                            shape = RoundedCornerShape(12.dp),
                            color = rowBg,
                            border = BorderStroke(
                                width = if (isSelected) 1.2.dp else if (isDark) 0.6.dp else 0.5.dp,
                                color = borderColor
                            ),
                            shadowElevation = 0.dp
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = displayTitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (infoType.isNotBlank()) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(
                                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.10f)
                                                    )
                                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                                            ) {
                                                Text(
                                                    text = infoType,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1
                                                )
                                            }
                                            if (capTag != null) {
                                                Surface(
                                                    shape = RoundedCornerShape(5.dp),
                                                    color = Color.Transparent,
                                                    border = BorderStroke(
                                                        0.6.dp,
                                                        MaterialTheme.colorScheme.outlineVariant
                                                    ),
                                                    shadowElevation = 0.dp
                                                ) {
                                                    Text(
                                                        text = capTag,
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                            if (isGroup) {
                                                Text(
                                                    text = "· ${groupByName[option]?.all?.size ?: 0} 项",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp).tabular(),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val customMeta = optionMeta[option]
                                    if (!customMeta.isNullOrBlank()) {
                                        Text(
                                            text = customMeta,
                                            style = MaterialTheme.typography.labelSmall.tabular(),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                    if (isItemTesting) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(13.dp),
                                            strokeWidth = 1.8.dp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    } else if (delay != null) {
                                        SoftDelayPill(delayMs = delay)
                                    }
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "当前选中",
                                            modifier = Modifier.size(17.dp),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectedModeSegmentedControl(
    mode: String,
    enabled: Boolean,
    onSwitchMode: (String) -> Unit
) {
    val isDark = LocalVergeDarkTheme.current
    val items = listOf(
        Triple("rule", "规则模式", Icons.AutoMirrored.Filled.AltRoute),
        Triple("global", "全局代理", Icons.Default.Public),
        Triple("direct", "直接连接", Icons.Default.LinkOff)
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (isDark) Color(0xFF0E1420) else MaterialTheme.colorScheme.surfaceVariant)
            .then(
                if (isDark) Modifier.border(
                    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    RoundedCornerShape(14.dp)
                ) else Modifier
            )
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        items.forEach { (key, title, icon) ->
            val selected = mode == key
            val targetThumb = when {
                selected && isDark -> MaterialTheme.colorScheme.surfaceContainerHigh
                selected -> MaterialTheme.colorScheme.surface
                else -> Color.Transparent
            }
            val thumbColor by animateColorAsState(
                targetValue = targetThumb,
                animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                label = "modeThumb"
            )
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = enabled) { onSwitchMode(key) },
                shape = RoundedCornerShape(10.dp),
                color = thumbColor,
                shadowElevation = if (selected && !isDark) 1.dp else 0.dp
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 9.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.size(5.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun BentoShortcutCard(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val isDark = LocalVergeDarkTheme.current
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = if (isDark) 0.dp else 2.dp,
        border = if (isDark) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconTint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp),
                    tint = iconTint
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ConnectivityCheckCard(
    targets: List<ConnectivityTarget>,
    results: Map<String, Int>,
    isChecking: Boolean,
    onCheck: () -> Unit,
    onCheckSingle: (ConnectivityTarget) -> Unit,
    onAddTarget: (String, String) -> Result<Unit>,
    onRemoveTarget: (String) -> Unit,
    onResetTargets: () -> Unit
) {
    val isDark = LocalVergeDarkTheme.current
    var showManageDialog by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = if (isDark) 0.dp else 2.dp,
        border = if (isDark) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.NetworkCheck,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = "连通性检测",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = { showManageDialog = true },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "自定义检测网址",
                            modifier = Modifier.size(17.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(enabled = !isChecking && targets.isNotEmpty(), onClick = onCheck),
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isChecking) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                Text(
                                    text = "检测",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            if (targets.isEmpty()) {
                Text(
                    text = "暂无检测网址，点击右上角图标添加或恢复默认",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    targets.chunked(2).forEach { rowTargets ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowTargets.forEach { target ->
                                val latency = results[target.name]
                                val statusColor = when {
                                    latency == null -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                    latency <= 0 -> VergeColors.LatencyBad
                                    latency < 200 -> VergeColors.LatencyGood
                                    latency < 600 -> VergeColors.LatencyMedium
                                    else -> VergeColors.LatencyBad
                                }
                                val statusText = when {
                                    latency == null -> "未检测"
                                    latency <= 0 -> "超时"
                                    else -> "$latency ms"
                                }
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onCheckSingle(target) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isDark) Color(0xFF182032) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    border = if (isDark) BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant) else null,
                                    shadowElevation = 0.dp
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f).padding(end = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(statusColor)
                                            )
                                            Text(
                                                text = target.name,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = statusText,
                                            style = MaterialTheme.typography.bodySmall.tabular(),
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (latency == null) MaterialTheme.colorScheme.onSurfaceVariant else statusColor,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                            if (rowTargets.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showManageDialog) {
        ConnectivityTargetsDialog(
            targets = targets,
            onDismiss = { showManageDialog = false },
            onAddTarget = onAddTarget,
            onRemoveTarget = onRemoveTarget,
            onResetTargets = onResetTargets
        )
    }
}

@Composable
private fun ConnectivityTargetsDialog(
    targets: List<ConnectivityTarget>,
    onDismiss: () -> Unit,
    onAddTarget: (String, String) -> Result<Unit>,
    onRemoveTarget: (String) -> Unit,
    onResetTargets: () -> Unit
) {
    var nameInput by remember { mutableStateOf("") }
    var urlInput by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("自定义检测网址", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 200.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(targets, key = { it.name }) { target ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 4.dp)) {
                                    Text(
                                        text = target.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = target.url,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onRemoveTarget(target.name) },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "删除",
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

                OutlinedTextField(
                    value = nameInput,
                    onValueChange = {
                        nameInput = it
                        errorMsg = null
                    },
                    label = { Text("名称（可选）", style = MaterialTheme.typography.bodySmall) },
                    placeholder = { Text("如 ChatGPT", style = MaterialTheme.typography.bodySmall) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = {
                        urlInput = it
                        errorMsg = null
                    },
                    label = { Text("HTTPS 网址", style = MaterialTheme.typography.bodySmall) },
                    placeholder = { Text("https://example.com", style = MaterialTheme.typography.bodySmall) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) {
                    Text(
                        text = errorMsg.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Button(
                    onClick = {
                        val res = onAddTarget(nameInput, urlInput)
                        res.onSuccess {
                            nameInput = ""
                            urlInput = ""
                            errorMsg = null
                        }.onFailure { err ->
                            errorMsg = err.message ?: "添加失败"
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("添加网址")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    onResetTargets()
                    errorMsg = null
                }
            ) {
                Text("恢复默认")
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("完成")
            }
        }
    )
}

@Composable
private fun CompactSparklineCard(
    traffic: TrafficSample,
    history: List<TrafficSample>,
    trafficStats: TrafficStatsSnapshot,
    onResetTrafficStats: () -> Unit
) {
    val isDark = LocalVergeDarkTheme.current
    val downloadColor = MaterialTheme.colorScheme.primary
    val uploadColor = MaterialTheme.colorScheme.secondary
    var showDetailDialog by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = if (isDark) 0.dp else 2.dp,
        border = if (isDark) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "流量统计",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(downloadColor))
                        Text("下载", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(uploadColor))
                        Text("上传", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "峰值 ${formatRate(max(traffic.downBytesPerSec, history.maxOfOrNull { it.downBytesPerSec } ?: 0L))}",
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { showDetailDialog = true },
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                        shadowElevation = 0.dp
                    ) {
                        Text(
                            text = "明细",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            val samples = if (history.size >= 2) history else listOf(TrafficSample(0, 0), TrafficSample(0, 0))
            val maxPeak = max(2048L, samples.maxOf { max(it.downBytesPerSec, it.upBytesPerSec) }).toFloat()
            val gridColor = MaterialTheme.colorScheme.outlineVariant

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            ) {
                val w = size.width
                val h = size.height
                val stepX = w / (samples.size - 1).coerceAtLeast(1)
                val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)

                listOf(0.25f, 0.6f, 0.96f).forEach { ratio ->
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, h * ratio),
                        end = Offset(w, h * ratio),
                        strokeWidth = 1f,
                        pathEffect = dash
                    )
                }

                val downPoints = samples.mapIndexed { i, s ->
                    Offset(i * stepX, h - (s.downBytesPerSec / maxPeak) * (h * 0.85f) - 2f)
                }
                val upPoints = samples.mapIndexed { i, s ->
                    Offset(i * stepX, h - (s.upBytesPerSec / maxPeak) * (h * 0.85f) - 2f)
                }

                val downLine = smoothBezierPath(downPoints)
                val downArea = smoothBezierPath(downPoints).apply {
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                val upLine = smoothBezierPath(upPoints)

                drawPath(
                    path = downArea,
                    brush = Brush.verticalGradient(
                        listOf(downloadColor.copy(alpha = if (isDark) 0.28f else 0.18f), Color.Transparent)
                    )
                )
                drawPath(
                    path = downLine,
                    color = downloadColor,
                    style = Stroke(width = 3f, cap = StrokeCap.Round)
                )
                drawPath(
                    path = upLine,
                    color = uploadColor,
                    style = Stroke(width = 2f, cap = StrokeCap.Round)
                )
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant
            )
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { showDetailDialog = true }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TrafficSummaryColumn(
                    modifier = Modifier.weight(1f),
                    label = "今日",
                    value = formatBytes(trafficStats.todayTotal)
                )
                TrafficSummaryColumn(
                    modifier = Modifier.weight(1f),
                    label = "近7天",
                    value = formatBytes(trafficStats.weekTotal)
                )
                TrafficSummaryColumn(
                    modifier = Modifier.weight(1f),
                    label = "本月",
                    value = formatBytes(trafficStats.monthTotal)
                )
                TrafficSummaryColumn(
                    modifier = Modifier.weight(1f),
                    label = "累计",
                    value = formatBytes(trafficStats.allTimeTotal)
                )
            }
        }
    }

    if (showDetailDialog) {
        TrafficStatsDetailDialog(
            stats = trafficStats,
            onReset = {
                onResetTrafficStats()
            },
            onDismiss = { showDetailDialog = false }
        )
    }
}

@Composable
private fun TrafficSummaryColumn(
    modifier: Modifier = Modifier,
    label: String,
    value: String
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.tabular(),
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}

@Composable
private fun TrafficStatsDetailDialog(
    stats: TrafficStatsSnapshot,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = LocalVergeDarkTheme.current
    var confirmReset by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "流量统计明细",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TrafficDetailTile(
                        modifier = Modifier.weight(1f),
                        title = "今日",
                        total = stats.todayTotal,
                        down = stats.todayDown,
                        up = stats.todayUp,
                        isDark = isDark
                    )
                    TrafficDetailTile(
                        modifier = Modifier.weight(1f),
                        title = "近 7 天",
                        total = stats.weekTotal,
                        down = stats.weekDown,
                        up = stats.weekUp,
                        isDark = isDark
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TrafficDetailTile(
                        modifier = Modifier.weight(1f),
                        title = "本月",
                        total = stats.monthTotal,
                        down = stats.monthDown,
                        up = stats.monthUp,
                        isDark = isDark
                    )
                    TrafficDetailTile(
                        modifier = Modifier.weight(1f),
                        title = "总计",
                        total = stats.allTimeTotal,
                        down = stats.totalDown,
                        up = stats.totalUp,
                        isDark = isDark
                    )
                }

                if (stats.recentDays.isNotEmpty()) {
                    val maxDay = max(1L, stats.recentDays.maxOf { it.totalBytes })
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "近 7 天每日用量",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            stats.recentDays.forEachIndexed { idx, day ->
                                val ratio = (day.totalBytes.toFloat() / maxDay.toFloat()).coerceIn(0f, 1f)
                                val isToday = idx == stats.recentDays.lastIndex
                                val shortLabel = if (day.date.length >= 10) day.date.substring(5) else day.date
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Bottom
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(74.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(
                                                MaterialTheme.colorScheme.surfaceVariant.copy(
                                                    alpha = if (isDark) 0.35f else 0.55f
                                                )
                                            ),
                                        contentAlignment = Alignment.BottomCenter
                                    ) {
                                        if (day.totalBytes > 0L) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height((ratio * 74f).coerceAtLeast(4f).dp)
                                                    .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                                    .background(
                                                        if (isToday) MaterialTheme.colorScheme.primary
                                                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.58f)
                                                    )
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = shortLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp).tabular(),
                                        color = if (isToday) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            if (confirmReset) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = {
                            confirmReset = false
                            onReset()
                        }
                    ) {
                        Text("确认清零", color = MaterialTheme.colorScheme.error)
                    }
                    TextButton(onClick = { confirmReset = false }) {
                        Text("取消")
                    }
                }
            } else {
                TextButton(onClick = { confirmReset = true }) {
                    Text("清零统计", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("关闭")
            }
        }
    )
}

@Composable
private fun TrafficDetailTile(
    modifier: Modifier = Modifier,
    title: String,
    total: Long,
    down: Long,
    up: Long,
    isDark: Boolean
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = if (isDark) Color(0xFF161E2E) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = formatBytes(total),
                style = MaterialTheme.typography.bodyMedium.tabular(),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = "↓ ${formatBytes(down)} · ↑ ${formatBytes(up)}",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp).tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun smoothBezierPath(points: List<Offset>): Path {
    val path = Path()
    if (points.isEmpty()) return path
    path.moveTo(points[0].x, points[0].y)
    for (i in 0 until points.lastIndex) {
        val p0 = points[i]
        val p1 = points[i + 1]
        val cx = (p0.x + p1.x) / 2f
        path.cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
    }
    return path
}

private fun formatDuration(totalSeconds: Long): String {
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return String.format("%02d:%02d:%02d", h, m, s)
}

private fun formatRate(bytesPerSec: Long): String {
    return when {
        bytesPerSec >= 1024 * 1024 -> String.format("%.1f MB/s", bytesPerSec / (1024.0 * 1024.0))
        bytesPerSec >= 1024 -> String.format("%.1f KB/s", bytesPerSec / 1024.0)
        else -> "$bytesPerSec B/s"
    }
}

private fun formatBytes(bytes: Long): String {
    return when {
        bytes >= 1024L * 1024L * 1024L -> String.format("%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
        bytes >= 1024L * 1024L -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
        bytes >= 1024L -> String.format("%.1f KB", bytes / 1024.0)
        else -> "$bytes B"
    }
}
