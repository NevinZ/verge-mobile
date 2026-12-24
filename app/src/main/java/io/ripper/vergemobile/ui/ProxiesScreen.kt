package io.ripper.vergemobile.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.ripper.vergemobile.api.ProxyGroupInfo
import io.ripper.vergemobile.api.ProxyProviderInfo
import io.ripper.vergemobile.core.SubscriptionInfo
import io.ripper.vergemobile.ui.theme.LocalVergeDarkTheme
import io.ripper.vergemobile.ui.theme.VergeColors
import io.ripper.vergemobile.ui.theme.tabular
import io.ripper.vergemobile.vpn.VpnState
import kotlinx.coroutines.launch

private val PROXY_GROUP_TYPES = setOf("Selector", "URLTest", "Fallback", "LoadBalance")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ProxiesScreen(
    ui: UiState,
    onStartVpn: () -> Unit,
    onNavigateToProfiles: () -> Unit,
    onSelectProxy: (String, String) -> Unit,
    onUnfixProxy: (String) -> Unit,
    onTestGroup: (String) -> Unit,
    onTestSingleNode: (String, String?) -> Unit = { _, _ -> },
    onRefresh: () -> Unit = {},
    onTogglePinGroup: (String) -> Unit = {}
) {
    val isRunning = ui.vpnState is VpnState.Running
    val activeGroups = if (isRunning && ui.groups.isNotEmpty()) ui.groups else ui.previewGroups
    val haptic = LocalHapticFeedback.current
    val isDark = LocalVergeDarkTheme.current

    if (ui.activeProfileId == null && activeGroups.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Public,
                        contentDescription = null,
                        modifier = Modifier.size(30.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = "尚未导入配置",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "导入电脑端 Clash Verge Rev 配置后，即可在此管理所有策略组与节点。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onNavigateToProfiles,
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 11.dp)
                ) {
                    Text("前往导入配置", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        return
    }

    if (activeGroups.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
        }
        return
    }

    val orderedGroups = remember(activeGroups, ui.pinnedGroups) {
        val byName = activeGroups.associateBy { it.name }
        val pinnedSet = ui.pinnedGroups.toSet()
        val pinnedFirst = ui.pinnedGroups.mapNotNull { byName[it] }
        val rest = activeGroups.filterNot { it.name in pinnedSet }
        pinnedFirst + rest
    }
    val pinnedSet = remember(ui.pinnedGroups) { ui.pinnedGroups.toSet() }

    val pagerState = rememberPagerState(pageCount = { orderedGroups.size })
    val pillListState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    var selectedGroupName by remember { mutableStateOf(orderedGroups.first().name) }
    var showAllGroupsSheet by remember { mutableStateOf(false) }
    var sheetSearchQuery by remember { mutableStateOf("") }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var sortByDelay by remember { mutableStateOf(false) }
    var hideTimeouts by remember { mutableStateOf(false) }
    var singleColumn by remember { mutableStateOf(false) }

    val safeIndex = pagerState.currentPage.coerceIn(0, orderedGroups.lastIndex)
    val currentGroup: ProxyGroupInfo = orderedGroups[safeIndex]
    val hiddenTimeoutCount = remember(currentGroup.all, currentGroup.now, hideTimeouts, ui.nodes) {
        if (!hideTimeouts) 0
        else currentGroup.all.count { nodeName ->
            nodeName != currentGroup.now && ui.nodes[nodeName]?.delayMs?.let { it <= 0 } == true
        }
    }

    LaunchedEffect(orderedGroups) {
        val targetIndex = orderedGroups.indexOfFirst { it.name == selectedGroupName }
        if (targetIndex >= 0 && targetIndex != pagerState.currentPage) {
            pagerState.scrollToPage(targetIndex)
        } else if (targetIndex < 0) {
            selectedGroupName = orderedGroups[pagerState.currentPage.coerceIn(0, orderedGroups.lastIndex)].name
        }
    }

    LaunchedEffect(pagerState.settledPage) {
        val settled = orderedGroups.getOrNull(pagerState.settledPage)
        if (settled != null) {
            selectedGroupName = settled.name
        }
    }

    LaunchedEffect(safeIndex) {
        pillListState.animateScrollToItem(safeIndex)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (!isRunning) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "代理未启动 · 当前为配置预览",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(onClick = onStartVpn),
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.onPrimary
                                )
                                Text(
                                    text = "启动",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }
                }
            }

            // Pill-style horizontal group selector + pinned right-side "全部" drawer button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LazyRow(
                    state = pillListState,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 18.dp, end = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(orderedGroups, key = { _, g -> g.name }) { index, group ->
                        val selected = index == safeIndex
                        val isPinned = group.name in pinnedSet
                        val groupIcon = detectGroupIcon(group.name)
                        val pillBg by animateColorAsState(
                            targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            animationSpec = tween(durationMillis = 160),
                            label = "groupPillBg"
                        )
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .combinedClickable(
                                    onClick = {
                                        selectedGroupName = group.name
                                        coroutineScope.launch { pagerState.animateScrollToPage(index) }
                                    },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onTogglePinGroup(group.name)
                                    }
                                ),
                            shape = RoundedCornerShape(999.dp),
                            color = pillBg,
                            shadowElevation = if (selected || isDark) 0.dp else 1.5.dp,
                            border = when {
                                selected -> null
                                isDark -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                else -> null
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (isPinned) {
                                    Icon(
                                        imageVector = Icons.Default.PushPin,
                                        contentDescription = null,
                                        modifier = Modifier.size(12.dp),
                                        tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(
                                    text = buildString {
                                        if (groupIcon != null) append("$groupIcon ")
                                        append("${group.name} (${group.all.size})")
                                    },
                                    style = MaterialTheme.typography.bodySmall.tabular(),
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                Surface(
                    modifier = Modifier
                        .padding(start = 6.dp, end = 16.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { showAllGroupsSheet = true },
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = if (isDark) 0.dp else 1.5.dp,
                    border = BorderStroke(
                        if (isDark) 1.dp else 0.5.dp,
                        MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.GridView,
                            contentDescription = "全部分组",
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "全部",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (ui.isRefreshingProviders) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                )
            }

            // Inline metadata + unfix + refresh + search + sort + layout toggle strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val metadataText = buildString {
                    append("${currentGroup.type} · ${currentGroup.now.ifBlank { "自动" }}")
                    if (hideTimeouts && hiddenTimeoutCount > 0) {
                        append(" · 已隐藏 $hiddenTimeoutCount 项")
                    }
                }
                Text(
                    text = metadataText,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isRunning && !currentGroup.fixed.isNullOrBlank() && currentGroup.type != "Selector") {
                        Text(
                            text = "取消固定",
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onUnfixProxy(currentGroup.name) }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (isRunning) {
                        val infiniteTransition = rememberInfiniteTransition(label = "proxiesRefresh")
                        val spinAngle by infiniteTransition.animateFloat(
                            initialValue = 0f,
                            targetValue = 360f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(durationMillis = 850, easing = LinearEasing),
                                repeatMode = RepeatMode.Restart
                            ),
                            label = "proxiesRefreshAngle"
                        )
                        IconButton(
                            onClick = onRefresh,
                            enabled = !ui.isRefreshingProviders,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "刷新节点",
                                modifier = Modifier
                                    .size(18.dp)
                                    .rotate(if (ui.isRefreshingProviders) spinAngle else 0f),
                                tint = if (ui.isRefreshingProviders) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            searchOpen = !searchOpen
                            if (!searchOpen) searchQuery = ""
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = if (searchOpen) Icons.Default.Close else Icons.Default.Search,
                            contentDescription = "搜索节点",
                            modifier = Modifier.size(18.dp),
                            tint = if (searchOpen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { sortByDelay = !sortByDelay },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Sort,
                            contentDescription = "按延迟排序",
                            modifier = Modifier.size(18.dp),
                            tint = if (sortByDelay) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { hideTimeouts = !hideTimeouts },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.FilterAlt,
                            contentDescription = "隐藏超时节点",
                            modifier = Modifier.size(18.dp),
                            tint = if (hideTimeouts) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { singleColumn = !singleColumn },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = if (singleColumn) Icons.Default.GridView else Icons.Default.ViewAgenda,
                            contentDescription = "切换单列/双列",
                            modifier = Modifier.size(18.dp),
                            tint = if (singleColumn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            AnimatedVisibility(visible = searchOpen) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, bottom = 10.dp),
                    placeholder = { Text("过滤节点名称（如 日本 / 美国）", style = MaterialTheme.typography.bodySmall) },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "清除", modifier = Modifier.size(16.dp))
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { pageIndex ->
                val pageGroup = orderedGroups[pageIndex]
                val filteredNodes = remember(pageGroup.all, pageGroup.now, searchQuery, sortByDelay, hideTimeouts, ui.nodes) {
                    val searched = if (searchQuery.isBlank()) {
                        pageGroup.all
                    } else {
                        pageGroup.all.filter { it.contains(searchQuery.trim(), ignoreCase = true) }
                    }
                    val base = if (hideTimeouts) {
                        searched.filterNot { nodeName ->
                            nodeName != pageGroup.now && ui.nodes[nodeName]?.delayMs?.let { it <= 0 } == true
                        }
                    } else {
                        searched
                    }
                    if (sortByDelay) {
                        base.sortedWith(compareBy { d ->
                            val v = ui.nodes[d]?.delayMs
                            if (v != null && v > 0) v else Int.MAX_VALUE
                        })
                    } else {
                        base
                    }
                }

                PullToRefreshBox(
                    isRefreshing = ui.isRefreshingProviders,
                    onRefresh = { if (isRunning) onRefresh() },
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (filteredNodes.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "当前筛选条件下无可用节点",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(if (singleColumn) 1 else 2),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 18.dp,
                                end = 18.dp,
                                top = 2.dp,
                                bottom = 88.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                            verticalArrangement = Arrangement.spacedBy(if (singleColumn) 7.dp else 9.dp)
                        ) {
                            items(filteredNodes, key = { "${pageGroup.name}:$it" }) { nodeName ->
                                val isSelected = isRunning && nodeName == pageGroup.now
                                val nodeInfo = ui.nodes[nodeName]
                                val isNodeTesting = ui.testingNodeName == nodeName || nodeName in ui.testingNodes
                                val canTapTest = isRunning
                                CommercialNodeTile(
                                    name = nodeName,
                                    protocol = nodeInfo?.type.orEmpty(),
                                    udp = nodeInfo?.udp == true,
                                    xudp = nodeInfo?.xudp == true,
                                    delayMs = nodeInfo?.delayMs,
                                    isTesting = isNodeTesting,
                                    canTapTest = canTapTest,
                                    selected = isSelected,
                                    singleColumn = singleColumn,
                                    enabled = isRunning && pageGroup.isManualOrPinnable,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectProxy(pageGroup.name, nodeName)
                                    },
                                    onTestClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onTestSingleNode(nodeName, pageGroup.name)
                                    },
                                    onLongClick = {
                                        if (isRunning) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onTestSingleNode(nodeName, pageGroup.name)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (isRunning) {
            FloatingActionButton(
                onClick = {
                    if (ui.testingGroupName == null) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onTestGroup(currentGroup.name)
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp),
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                if (ui.testingGroupName == currentGroup.name) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.5.dp
                    )
                } else {
                    Icon(Icons.Default.Bolt, contentDescription = "测速")
                }
            }
        }
    }

    if (showAllGroupsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val filteredGroups = remember(orderedGroups, sheetSearchQuery) {
            val q = sheetSearchQuery.trim()
            if (q.isEmpty()) orderedGroups
            else orderedGroups.filter {
                it.name.contains(q, ignoreCase = true) || it.now.contains(q, ignoreCase = true)
            }
        }
        ModalBottomSheet(
            onDismissRequest = {
                showAllGroupsSheet = false
                sheetSearchQuery = ""
            },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "全部分组",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "共 ${orderedGroups.size} 组 · 点图钉置顶常用组",
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = {
                            showAllGroupsSheet = false
                            sheetSearchQuery = ""
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "关闭",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                OutlinedTextField(
                    value = sheetSearchQuery,
                    onValueChange = { sheetSearchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text("搜索策略组或当前节点…", style = MaterialTheme.typography.bodySmall)
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = if (sheetSearchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { sheetSearchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "清除", modifier = Modifier.size(16.dp))
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )

                if (filteredGroups.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "未找到匹配的策略组",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredGroups, key = { it.name }) { group ->
                            val isCurrent = group.name == currentGroup.name
                            val isPinned = group.name in pinnedSet
                            val cardBg = if (isCurrent) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                                    .compositeOver(MaterialTheme.colorScheme.surface)
                            } else {
                                MaterialTheme.colorScheme.background
                            }
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        val targetIdx = orderedGroups.indexOfFirst { it.name == group.name }
                                        selectedGroupName = group.name
                                        showAllGroupsSheet = false
                                        sheetSearchQuery = ""
                                        if (targetIdx >= 0) {
                                            coroutineScope.launch { pagerState.scrollToPage(targetIdx) }
                                        }
                                    },
                                shape = RoundedCornerShape(12.dp),
                                color = cardBg,
                                border = BorderStroke(
                                    if (isCurrent) 1.5.dp else 0.5.dp,
                                    if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                shadowElevation = 0.dp
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        val groupIcon = detectGroupIcon(group.name)
                                        Text(
                                            text = if (groupIcon != null) "$groupIcon ${group.name}" else group.name,
                                            modifier = Modifier.weight(1f).padding(end = 4.dp),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        IconButton(
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onTogglePinGroup(group.name)
                                            },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.PushPin,
                                                contentDescription = if (isPinned) "取消置顶" else "置顶",
                                                modifier = Modifier
                                                    .size(15.dp)
                                                    .rotate(if (isPinned) 0f else 45f),
                                                tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(end = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${group.type} · ${group.now.ifBlank { "自动" }}",
                                            modifier = Modifier.weight(1f).padding(end = 6.dp),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${group.all.size}",
                                            style = MaterialTheme.typography.bodySmall.tabular(),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CommercialNodeTile(
    name: String,
    protocol: String,
    udp: Boolean = false,
    xudp: Boolean = false,
    delayMs: Int?,
    isTesting: Boolean,
    canTapTest: Boolean,
    selected: Boolean,
    singleColumn: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    onTestClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val isDark = LocalVergeDarkTheme.current
    val regionBadge = remember(name) { detectRegionBadge(name) }
    val displayTitle = remember(regionBadge, name) {
        if (regionBadge != null) "$regionBadge $name" else name
    }
    val selectedBg = MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.16f else 0.09f)
        .compositeOver(MaterialTheme.colorScheme.surface)
    val bgColor by animateColorAsState(
        targetValue = if (selected) selectedBg else MaterialTheme.colorScheme.surface,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "nodeTileBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "nodeTileBorder"
    )
    val tileBorder = when {
        selected -> BorderStroke(1.5.dp, borderColor)
        isDark -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        else -> null
    }
    val cornerRadius = if (singleColumn) 13.dp else 15.dp

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (singleColumn) 52.dp else 82.dp)
            .clip(RoundedCornerShape(cornerRadius))
            .combinedClickable(
                enabled = enabled,
                onClick = onClick,
                onLongClick = onLongClick
            ),
        shape = RoundedCornerShape(cornerRadius),
        color = bgColor,
        border = tileBorder,
        shadowElevation = if (selected || isDark) 0.dp else 2.dp
    ) {
        if (singleColumn) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    if (selected) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = displayTitle,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        ProtocolChip(
                            protocol = protocol,
                            udp = udp,
                            xudp = xudp,
                            selected = selected,
                            compact = true
                        )
                    }
                }
                SignalLatencyIndicator(
                    delayMs = delayMs,
                    isTesting = isTesting,
                    compact = false,
                    showUntestedAction = canTapTest,
                    onClick = if (canTapTest) onTestClick else null
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = displayTitle,
                        modifier = Modifier.weight(1f).padding(end = 4.dp),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.5.sp,
                            lineHeight = 16.sp
                        ),
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (selected) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ProtocolChip(
                        modifier = Modifier.weight(1f, fill = false).padding(end = 4.dp),
                        protocol = protocol,
                        udp = udp,
                        xudp = xudp,
                        selected = selected,
                        compact = true
                    )
                    SignalLatencyIndicator(
                        delayMs = delayMs,
                        isTesting = isTesting,
                        compact = true,
                        showUntestedAction = canTapTest,
                        onClick = if (canTapTest) onTestClick else null
                    )
                }
            }
        }
    }
}

@Composable
private fun ProtocolChip(
    modifier: Modifier = Modifier,
    protocol: String,
    udp: Boolean = false,
    xudp: Boolean = false,
    selected: Boolean = false,
    compact: Boolean = false
) {
    val rawProtocol = protocol.ifBlank { "Node" }
    val displayProtocol = if (compact) {
        when (rawProtocol.lowercase()) {
            "shadowsocks" -> "SS"
            "shadowsocksr" -> "SSR"
            "hysteria2" -> "Hy2"
            "hysteria" -> "Hy"
            "wireguard" -> "WG"
            else -> rawProtocol
        }
    } else {
        rawProtocol
    }
    val chipBg = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
            .compositeOver(MaterialTheme.colorScheme.surface)
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val showCap = protocol !in PROXY_GROUP_TYPES && (xudp || udp)
    val capLabel = if (xudp) "XUDP" else "UDP"
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 4.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = chipBg
        ) {
            Text(
                text = displayProtocol,
                modifier = Modifier.padding(
                    horizontal = if (compact) 4.dp else 5.dp,
                    vertical = 1.dp
                ),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = if (compact) 9.5.sp else 10.5.sp
                ),
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (showCap) {
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = Color.Transparent,
                border = BorderStroke(
                    0.6.dp,
                    if (selected) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    }
                )
            ) {
                Text(
                    text = capLabel,
                    modifier = Modifier.padding(horizontal = if (compact) 3.5.dp else 4.dp, vertical = 1.dp),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = if (compact) 8.5.sp else 9.5.sp),
                    fontWeight = FontWeight.Medium,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun SignalLatencyIndicator(
    delayMs: Int?,
    isTesting: Boolean,
    compact: Boolean = false,
    showUntestedAction: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val hitModifier = Modifier
        .clip(RoundedCornerShape(6.dp))
        .then(if (onClick != null && !isTesting) Modifier.clickable(onClick = onClick) else Modifier)
        .padding(horizontal = 4.dp, vertical = 2.dp)

    if (isTesting) {
        Box(modifier = hitModifier, contentAlignment = Alignment.Center) {
            CircularProgressIndicator(
                modifier = Modifier.size(13.dp),
                strokeWidth = 1.8.dp,
                color = MaterialTheme.colorScheme.primary
            )
        }
        return
    }
    if (delayMs == null) {
        if (showUntestedAction) {
            Text(
                text = "--",
                modifier = hitModifier,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp).tabular(),
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
        }
        return
    }

    val color = when {
        delayMs <= 0 -> VergeColors.LatencyBad
        delayMs < 200 -> VergeColors.LatencyGood
        delayMs < 600 -> VergeColors.LatencyMedium
        else -> VergeColors.LatencyBad
    }
    val activeBars = when {
        delayMs <= 0 -> 0
        delayMs < 200 -> 3
        delayMs < 600 -> 2
        else -> 1
    }
    val mutedColor = MaterialTheme.colorScheme.outlineVariant

    Row(
        modifier = hitModifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 5.dp)
    ) {
        if (compact) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Text(
                text = if (delayMs <= 0) "超时" else "${delayMs}ms",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp).tabular(),
                fontWeight = FontWeight.SemiBold,
                color = color,
                maxLines = 1,
                softWrap = false
            )
        } else {
            Canvas(modifier = Modifier.size(width = 13.dp, height = 11.dp)) {
                val barWidth = 2.8.dp.toPx()
                val gap = 1.8.dp.toPx()
                val heights = listOf(0.4f, 0.7f, 1.0f)
                heights.forEachIndexed { idx, frac ->
                    val barH = size.height * frac
                    val x = idx * (barWidth + gap)
                    val y = size.height - barH
                    drawRoundRect(
                        color = if (idx < activeBars) color else mutedColor,
                        topLeft = Offset(x, y),
                        size = Size(barWidth, barH),
                        cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
                    )
                }
            }
            Text(
                text = if (delayMs <= 0) "超时" else "$delayMs ms",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp).tabular(),
                fontWeight = FontWeight.SemiBold,
                color = color,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProxyProvidersSheet(
    providers: List<ProxyProviderInfo>,
    isRefreshingAll: Boolean,
    updatingProviderName: String?,
    onUpdateAll: () -> Unit,
    onUpdateSingle: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = LocalVergeDarkTheme.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val spinTransition = rememberInfiniteTransition(label = "providerSpin")
    val spinAngle by spinTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "providerSpinAngle"
    )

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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "代理集合",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Button(
                    onClick = onUpdateAll,
                    enabled = !isRefreshingAll,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    if (isRefreshingAll) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        text = "更新全部",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (providers.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "当前配置没有代理集合",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 500.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(providers, key = { it.name }) { provider ->
                        val isRefreshingThis = isRefreshingAll || updatingProviderName == provider.name
                        val canRefresh = provider.vehicleType != "INLINE" && !isRefreshingThis
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = if (isDark) Color(0xFF161E2E) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                            shadowElevation = 0.dp
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(end = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Text(
                                                text = provider.name,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            ProviderTagBadge(text = provider.nodeCount.toString())
                                            ProviderTagBadge(text = provider.vehicleType)
                                        }
                                        Text(
                                            text = "更新于: ${formatRelativeTime(provider.updatedAtEpochMs)}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp).tabular(),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }

                                    val sub = provider.subscription
                                    if (sub != null) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "${SubscriptionInfo.formatTrafficBytes(sub.usedBytes)} / ${SubscriptionInfo.formatTrafficBytes(sub.totalBytes)}",
                                                style = MaterialTheme.typography.labelSmall.tabular(),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = if (sub.expireEpochSec > 0L) sub.formattedExpireDate() else "-",
                                                style = MaterialTheme.typography.labelSmall.tabular(),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.20f))
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(sub.usageFraction.coerceAtLeast(if (sub.usedBytes > 0L) 0.02f else 0f))
                                                    .height(6.dp)
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .background(
                                                        if (sub.usageFraction >= 0.9f) VergeColors.LatencyBad
                                                        else MaterialTheme.colorScheme.primary
                                                    )
                                            )
                                        }
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .width(0.6.dp)
                                        .height(if (provider.subscription != null) 46.dp else 28.dp)
                                        .background(MaterialTheme.colorScheme.outlineVariant)
                                )
                                IconButton(
                                    onClick = { onUpdateSingle(provider.name) },
                                    enabled = canRefresh,
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = "更新 ${provider.name}",
                                        modifier = Modifier
                                            .size(19.dp)
                                            .rotate(if (isRefreshingThis) spinAngle else 0f),
                                        tint = when {
                                            isRefreshingThis -> MaterialTheme.colorScheme.primary
                                            provider.vehicleType == "INLINE" -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                            else -> MaterialTheme.colorScheme.primary
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp)
                ) {
                    Text("关闭", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun ProviderTagBadge(text: String) {
    Surface(
        shape = RoundedCornerShape(5.dp),
        color = Color.Transparent,
        border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        shadowElevation = 0.dp
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp).tabular(),
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1
        )
    }
}

private fun formatRelativeTime(epochMs: Long?, nowMs: Long = System.currentTimeMillis()): String {
    if (epochMs == null || epochMs <= 0L) return "-"
    val diffSec = ((nowMs - epochMs) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60L -> "几秒前"
        diffSec < 3600L -> "${diffSec / 60L} 分钟前"
        diffSec < 86400L -> "${diffSec / 3600L} 小时前"
        else -> "${diffSec / 86400L} 天前"
    }
}
