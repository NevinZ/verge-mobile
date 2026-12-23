package io.ripper.vergemobile.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.ripper.vergemobile.core.CustomRule
import io.ripper.vergemobile.ui.theme.LocalVergeDarkTheme
import io.ripper.vergemobile.ui.theme.VergeColors
import io.ripper.vergemobile.ui.theme.tabular
import io.ripper.vergemobile.vpn.VpnState

@Composable
fun RulesTabContent(
    ui: UiState,
    onSaveRule: (String?, String, String, String, Boolean, Boolean) -> Result<Unit>,
    onToggleRule: (String, Boolean) -> Unit,
    onDeleteRule: (String) -> Unit,
    onApplyRules: () -> Unit
) {
    val isDark = LocalVergeDarkTheme.current
    var searchQuery by remember { mutableStateOf("") }
    var editingRule by remember { mutableStateOf<CustomRule?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val availableTargets = remember(ui.groups, ui.previewGroups) {
        val groupNames = (if (ui.groups.isNotEmpty()) ui.groups else ui.previewGroups).map { it.name }
        (listOf("DIRECT", "REJECT") + groupNames).distinct()
    }

    val enabledCount = remember(ui.customRules) { ui.customRules.count { it.enabled } }
    val filteredRules = remember(ui.customRules, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) ui.customRules
        else ui.customRules.filter {
            it.type.contains(q, ignoreCase = true) ||
                it.payload.contains(q, ignoreCase = true) ||
                it.target.contains(q, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header row: summary + Add button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "共 ${ui.customRules.size} 条 · 已启用 $enabledCount 条",
                style = MaterialTheme.typography.bodySmall.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable { showCreateDialog = true },
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.primary,
                shadowElevation = 0.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                    Text(
                        text = "新增",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }

        // Pending reload banner
        if (ui.rulesDirty && ui.vpnState is VpnState.Running) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = VergeColors.LatencyMedium.copy(alpha = if (isDark) 0.16f else 0.12f),
                border = BorderStroke(0.6.dp, VergeColors.LatencyMedium.copy(alpha = 0.45f)),
                shadowElevation = 0.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "自定义规则已修改，重载后生效",
                        style = MaterialTheme.typography.bodySmall,
                        color = VergeColors.LatencyMedium,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onApplyRules),
                        shape = RoundedCornerShape(999.dp),
                        color = VergeColors.LatencyMedium,
                        shadowElevation = 0.dp
                    ) {
                        Text(
                            text = "立即生效",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }
            }
        }

        // Search bar when > 5 rules
        if (ui.customRules.size > 5) {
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
                                text = "搜索类型、域名、IP 或策略…",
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
        }

        if (filteredRules.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                if (ui.customRules.isEmpty()) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "暂无自定义规则",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "自定义规则会在启动时置顶注入，优先级高于订阅规则，更新 Gist 或订阅不会被覆盖。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = { showCreateDialog = true },
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text("新增第一条规则")
                        }
                    }
                } else {
                    Text(
                        text = "未找到匹配规则",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(filteredRules, key = { it.id }) { rule ->
                    val targetColor = when (rule.target.uppercase()) {
                        "DIRECT" -> VergeColors.LatencyGood
                        "REJECT" -> VergeColors.LatencyBad
                        else -> MaterialTheme.colorScheme.primary
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .alpha(if (rule.enabled) 1f else 0.62f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { editingRule = rule },
                        shape = RoundedCornerShape(14.dp),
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
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.12f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = rule.type,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (rule.noResolve && rule.type in CustomRule.IP_TYPES) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(VergeColors.LatencyMedium.copy(alpha = 0.14f))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = "no-resolve",
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                color = VergeColors.LatencyMedium
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = rule.payload,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(targetColor.copy(alpha = if (isDark) 0.18f else 0.12f))
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "→ ${rule.target}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = targetColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Switch(
                                    checked = rule.enabled,
                                    onCheckedChange = { onToggleRule(rule.id, it) }
                                )
                                IconButton(
                                    onClick = { onDeleteRule(rule.id) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "删除规则",
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        RuleEditorDialog(
            initialRule = null,
            availableTargets = availableTargets,
            onDismiss = { showCreateDialog = false },
            onSave = { type, payload, target, enabled, noResolve ->
                val result = onSaveRule(null, type, payload, target, enabled, noResolve)
                if (result.isSuccess) showCreateDialog = false
                result.exceptionOrNull()?.message
            }
        )
    }

    val activeEdit = editingRule
    if (activeEdit != null) {
        RuleEditorDialog(
            initialRule = activeEdit,
            availableTargets = availableTargets,
            onDismiss = { editingRule = null },
            onSave = { type, payload, target, enabled, noResolve ->
                val result = onSaveRule(activeEdit.id, type, payload, target, enabled, noResolve)
                if (result.isSuccess) editingRule = null
                result.exceptionOrNull()?.message
            }
        )
    }
}

@Composable
private fun RuleEditorDialog(
    initialRule: CustomRule?,
    availableTargets: List<String>,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Boolean, Boolean) -> String?
) {
    var selectedType by remember { mutableStateOf(initialRule?.type ?: "DOMAIN-SUFFIX") }
    var payload by remember { mutableStateOf(initialRule?.payload.orEmpty()) }
    var target by remember { mutableStateOf(initialRule?.target ?: "DIRECT") }
    var enabled by remember { mutableStateOf(initialRule?.enabled ?: true) }
    var noResolve by remember { mutableStateOf(initialRule?.noResolve ?: (selectedType in CustomRule.IP_TYPES)) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val payloadHint = when (selectedType) {
        "DOMAIN-SUFFIX" -> "例如：example.com"
        "DOMAIN" -> "例如：api.example.com"
        "DOMAIN-KEYWORD" -> "例如：openai"
        "IP-CIDR" -> "例如：192.168.0.0/16"
        "IP-CIDR6" -> "例如：fe80::/10"
        "GEOIP" -> "例如：CN"
        "GEOSITE" -> "例如：cn"
        "PROCESS-NAME" -> "例如：com.example.app"
        else -> "输入匹配值"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialRule == null) "新增规则" else "编辑规则",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "规则类型",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CustomRule.SUPPORTED_TYPES.forEach { t ->
                        val selected = selectedType == t
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    selectedType = t
                                    errorMsg = null
                                },
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            shadowElevation = 0.dp
                        ) {
                            Text(
                                text = t,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = payload,
                    onValueChange = {
                        payload = it
                        errorMsg = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("匹配内容") },
                    placeholder = { Text(payloadHint, style = MaterialTheme.typography.bodySmall) },
                    singleLine = true
                )

                Text(
                    text = "快捷选择目标策略",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    availableTargets.forEach { candidate ->
                        val selected = target == candidate
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    target = candidate
                                    errorMsg = null
                                },
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            shadowElevation = 0.dp
                        ) {
                            Text(
                                text = candidate,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = target,
                    onValueChange = {
                        target = it
                        errorMsg = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("目标策略") },
                    placeholder = { Text("DIRECT / REJECT / 策略组名", style = MaterialTheme.typography.bodySmall) },
                    singleLine = true
                )

                if (selectedType in CustomRule.IP_TYPES) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { noResolve = !noResolve },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = noResolve, onCheckedChange = { noResolve = it })
                        Text(
                            text = "no-resolve（不触发 DNS 解析）",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("启用此规则", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }

                if (errorMsg != null) {
                    Text(
                        text = errorMsg.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    errorMsg = onSave(selectedType, payload, target, enabled, noResolve)
                }
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}
