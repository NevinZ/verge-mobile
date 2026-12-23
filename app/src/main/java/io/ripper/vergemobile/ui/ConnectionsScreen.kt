package io.ripper.vergemobile.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.ripper.vergemobile.ui.theme.LocalVergeDarkTheme
import io.ripper.vergemobile.ui.theme.VergeColors
import io.ripper.vergemobile.ui.theme.tabular
import kotlinx.coroutines.delay

@Composable
fun ConnectionsTabContent(
    ui: UiState,
    onCloseConnection: (String) -> Unit,
    onCloseAllConnections: () -> Unit
) {
    var connQuery by remember { mutableStateOf("") }
    var showCloseAllConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = connQuery,
                onValueChange = { connQuery = it },
                modifier = Modifier.weight(1f),
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                trailingIcon = if (connQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { connQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "清除", modifier = Modifier.size(16.dp))
                        }
                    }
                } else null,
                placeholder = { Text("过滤域名、规则或节点", style = MaterialTheme.typography.bodySmall) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )
            Text(
                text = "断开全部",
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = ui.connections.isNotEmpty()) {
                        showCloseAllConfirm = true
                    }
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (ui.connections.isNotEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        val filtered = remember(ui.connections, connQuery) {
            val q = connQuery.trim()
            if (q.isEmpty()) ui.connections
            else ui.connections.filter {
                it.host.contains(q, ignoreCase = true) ||
                    it.rule.contains(q, ignoreCase = true) ||
                    it.chains.any { c -> c.contains(q, ignoreCase = true) }
            }
        }

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = if (ui.connections.isEmpty()) "暂无活动连接" else "没有匹配的连接",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            Surface(
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                LazyColumn(contentPadding = PaddingValues(vertical = 2.dp)) {
                    itemsIndexed(filtered, key = { _, c -> c.id }) { index, conn ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = conn.host,
                                    style = MaterialTheme.typography.bodyMedium.tabular(),
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                                    ) {
                                        Text(
                                            text = conn.network.uppercase(),
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Text(
                                        text = "${conn.rule} -> ${conn.chains.reversed().joinToString(" / ")}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Text(
                                text = "↑${formatConnBytes(conn.uploadBytes)} ↓${formatConnBytes(conn.downloadBytes)}",
                                style = MaterialTheme.typography.bodySmall.tabular(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            IconButton(
                                onClick = { onCloseConnection(conn.id) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "关闭连接",
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (index < filtered.lastIndex) {
                            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
    }

    if (showCloseAllConfirm) {
        AlertDialog(
            onDismissRequest = { showCloseAllConfirm = false },
            title = { Text("断开全部连接") },
            text = { Text("确定要关闭当前全部 ${ui.connections.size} 个活动连接吗？") },
            confirmButton = {
                Button(
                    onClick = {
                        showCloseAllConfirm = false
                        onCloseAllConnections()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("断开")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCloseAllConfirm = false }) {
                    Text("取消")
                }
            }
        )
    }
}

data class ParsedLogEntry(
    val time: String,
    val level: String,
    val message: String,
    val raw: String
)

private val MIHOMO_TIME_REGEX = Regex("""time="([^"]+)"""")
private val MIHOMO_LEVEL_REGEX = Regex("""level=([a-zA-Z]+)""")
private val MIHOMO_MSG_REGEX = Regex("""msg="(.*)"""")

fun parseLogLine(raw: String): ParsedLogEntry {
    val timeRaw = MIHOMO_TIME_REGEX.find(raw)?.groupValues?.get(1).orEmpty()
    val timeFormatted = if (timeRaw.contains('T')) {
        timeRaw.substringAfter('T').take(8)
    } else {
        timeRaw.take(8)
    }
    val levelRaw = MIHOMO_LEVEL_REGEX.find(raw)?.groupValues?.get(1)?.lowercase()
    val level = when {
        levelRaw == "error" || levelRaw == "fatal" || levelRaw == "err" -> "ERROR"
        levelRaw == "warn" || levelRaw == "warning" -> "WARN"
        levelRaw == "debug" -> "DEBUG"
        levelRaw == "info" -> "INFO"
        raw.contains("fatal", ignoreCase = true) || raw.contains("error", ignoreCase = true) -> "ERROR"
        raw.contains("warn", ignoreCase = true) -> "WARN"
        raw.contains("debug", ignoreCase = true) -> "DEBUG"
        else -> "INFO"
    }
    val msgMatch = MIHOMO_MSG_REGEX.find(raw)
    val message = msgMatch?.groupValues?.get(1)?.replace("\\\"", "\"")?.trim().orEmpty().ifEmpty { raw.trim() }
    return ParsedLogEntry(
        time = timeFormatted,
        level = level,
        message = message,
        raw = raw
    )
}

@Composable
fun LogsTabContent(
    ui: UiState,
    onClearLogs: () -> Unit
) {
    val isDark = LocalVergeDarkTheme.current
    var logLevel by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }
    var isPaused by remember { mutableStateOf(false) }
    var pausedSnapshot by remember { mutableStateOf<List<String>>(emptyList()) }
    var copiedFeedback by remember { mutableStateOf<String?>(null) }
    val clipboard = LocalClipboardManager.current

    LaunchedEffect(copiedFeedback) {
        if (copiedFeedback != null) {
            delay(1500)
            copiedFeedback = null
        }
    }

    val sourceLogs = if (isPaused) pausedSnapshot else ui.logs
    val filteredLogs = remember(sourceLogs, logLevel, searchQuery) {
        val q = searchQuery.trim()
        sourceLogs.asReversed()
            .map(::parseLogLine)
            .filter { entry ->
                val levelOk = logLevel == "ALL" || entry.level == logLevel
                val queryOk = q.isEmpty() ||
                    entry.message.contains(q, ignoreCase = true) ||
                    entry.raw.contains(q, ignoreCase = true)
                levelOk && queryOk
            }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Compact search bar
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = if (isDark) Color(0xFF161E2E) else MaterialTheme.colorScheme.surface,
            border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 0.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Default.Search,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "搜索域名、规则、节点或错误…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary)
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "清除",
                        modifier = Modifier
                            .size(16.dp)
                            .clickable { searchQuery = "" },
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Level filter + Pause / Copy / Clear toolbar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("ALL" to "全部", "INFO" to "INFO", "WARN" to "WARN", "ERROR" to "ERR").forEach { (key, label) ->
                    val selected = logLevel == key
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { logLevel = key },
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        shadowElevation = 0.dp
                    ) {
                        Text(
                            text = label,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (isPaused) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = VergeColors.LatencyMedium.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "已暂停",
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = VergeColors.LatencyMedium
                        )
                    }
                } else if (copiedFeedback != null) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = VergeColors.LatencyGood.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = copiedFeedback.orEmpty(),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = VergeColors.LatencyGood
                        )
                    }
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(
                    onClick = {
                        if (!isPaused) {
                            pausedSnapshot = ui.logs
                            isPaused = true
                        } else {
                            isPaused = false
                        }
                    },
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                        contentDescription = if (isPaused) "继续滚动" else "暂停日志",
                        modifier = Modifier.size(18.dp),
                        tint = if (isPaused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = {
                        if (filteredLogs.isNotEmpty()) {
                            clipboard.setText(AnnotatedString(filteredLogs.joinToString("\n") { it.raw }))
                            copiedFeedback = "已复制"
                        }
                    },
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        Icons.Default.ContentCopy,
                        contentDescription = "复制日志",
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = {
                        pausedSnapshot = emptyList()
                        isPaused = false
                        onClearLogs()
                    },
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        Icons.Default.DeleteSweep,
                        contentDescription = "清空日志",
                        modifier = Modifier.size(17.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (filteredLogs.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (sourceLogs.isEmpty()) "暂无运行日志" else "当前筛选条件下无匹配日志",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                itemsIndexed(filteredLogs) { _, entry ->
                    val levelColor = when (entry.level) {
                        "ERROR" -> VergeColors.LatencyBad
                        "WARN" -> VergeColors.LatencyMedium
                        "DEBUG" -> MaterialTheme.colorScheme.onSurfaceVariant
                        else -> MaterialTheme.colorScheme.primary
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                clipboard.setText(AnnotatedString(entry.raw))
                                copiedFeedback = "已复制"
                            },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isDark) Color(0xFF121A2A) else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            if (isDark) 0.7.dp else 0.5.dp,
                            MaterialTheme.colorScheme.outlineVariant
                        ),
                        shadowElevation = 0.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .fillMaxHeight()
                                    .background(levelColor)
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(5.dp))
                                                .background(levelColor.copy(alpha = if (isDark) 0.20f else 0.12f))
                                                .padding(horizontal = 6.dp, vertical = 1.5.dp)
                                        ) {
                                            Text(
                                                text = entry.level,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                fontWeight = FontWeight.SemiBold,
                                                color = levelColor
                                            )
                                        }
                                        if (entry.time.isNotBlank()) {
                                            Text(
                                                text = entry.time,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp).tabular(),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = "复制单条",
                                        modifier = Modifier.size(13.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                    )
                                }
                                Text(
                                    text = entry.message,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 12.5.sp,
                                        lineHeight = 18.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatConnBytes(bytes: Long): String {
    return when {
        bytes >= 1024L * 1024L -> String.format("%.1fM", bytes / (1024.0 * 1024.0))
        bytes >= 1024L -> String.format("%.0fK", bytes / 1024.0)
        else -> "${bytes}B"
    }
}
