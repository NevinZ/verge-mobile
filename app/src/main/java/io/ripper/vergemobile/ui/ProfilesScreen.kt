package io.ripper.vergemobile.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.ripper.vergemobile.api.ProviderTrafficInfo
import io.ripper.vergemobile.core.ProfileMeta
import io.ripper.vergemobile.core.ProfileStats
import io.ripper.vergemobile.core.SubscriptionInfo
import io.ripper.vergemobile.ui.theme.VergeColors
import io.ripper.vergemobile.ui.theme.tabular
import io.ripper.vergemobile.vpn.VpnState
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfilesScreen(
    ui: UiState,
    scannedUrl: String? = null,
    onConsumeScannedUrl: () -> Unit = {},
    onScanQr: () -> Unit = {},
    onPickLocalFile: () -> Unit,
    onImportUrl: (String, String) -> Unit,
    onUpdateRemoteProfile: (ProfileMeta) -> Unit,
    onActivateProfile: (String) -> Unit,
    onDeleteProfile: (String) -> Unit,
    onRenameProfile: (String, String) -> Unit = { _, _ -> },
    onReadProfileYaml: (String) -> String = { "" },
    onSaveProfileYaml: (String, String) -> Result<Unit> = { _, _ -> Result.success(Unit) },
    onToggleStripPrivateDns: (Boolean) -> Unit
) {
    var showUrlDialog by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<ProfileMeta?>(null) }
    var pendingRename by remember { mutableStateOf<ProfileMeta?>(null) }
    var inspectingProfile by remember { mutableStateOf<ProfileMeta?>(null) }
    var editingProfile by remember { mutableStateOf<ProfileMeta?>(null) }
    var urlDialogName by remember { mutableStateOf("ClashVerge同步") }
    var urlDialogValue by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current

    LaunchedEffect(scannedUrl) {
        if (!scannedUrl.isNullOrBlank()) {
            urlDialogValue = scannedUrl
            urlDialogName = deriveProfileNameFromUrl(scannedUrl)
            showUrlDialog = true
            onConsumeScannedUrl()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (ui.isBusy || ui.updatingProfileId != null) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
            )
        }

        // 3-tile commercial import bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ImportActionCard(
                modifier = Modifier.weight(1f),
                icon = Icons.Default.FileOpen,
                tint = MaterialTheme.colorScheme.primary,
                label = "本地导入",
                enabled = !ui.isBusy,
                onClick = onPickLocalFile
            )
            ImportActionCard(
                modifier = Modifier.weight(1f),
                icon = Icons.Default.Link,
                tint = VergeColors.LatencyGood,
                label = "URL 导入",
                enabled = !ui.isBusy,
                onClick = {
                    urlDialogName = "ClashVerge同步"
                    urlDialogValue = ""
                    showUrlDialog = true
                }
            )
            ImportActionCard(
                modifier = Modifier.weight(1f),
                icon = Icons.Default.QrCodeScanner,
                tint = Color(0xFF7C3AED),
                label = "扫码导入",
                enabled = !ui.isBusy,
                onClick = onScanQr
            )
        }

        // Mobile DNS sanitization toggle
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = "自动过滤内网 DNS",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "外出使用流量时跳过 10.x 与 192.168.x",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = ui.stripPrivateDns,
                    onCheckedChange = onToggleStripPrivateDns
                )
            }
        }

        Text(
            text = "我的配置 (${ui.profiles.size})",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )

        if (ui.profiles.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Text(
                    text = "暂无配置，请通过上方任一方式导入电脑端 YAML 或私有 Gist 链接。",
                    modifier = Modifier.padding(18.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 20.dp)
            ) {
                items(ui.profiles, key = { it.id }) { profile ->
                    val isActive = profile.id == ui.activeProfileId
                    val stats = ui.profileStats[profile.id]
                    SubscriptionCard(
                        profile = profile,
                        stats = stats,
                        isActive = isActive,
                        isUpdating = ui.updatingProfileId == profile.id,
                        onActivate = { onActivateProfile(profile.id) },
                        onUpdate = { onUpdateRemoteProfile(profile) },
                        onInspect = { inspectingProfile = profile },
                        onEditYaml = { editingProfile = profile },
                        onRename = { pendingRename = profile },
                        onDelete = { pendingDelete = profile }
                    )
                }

                if (ui.providerSubscriptions.isNotEmpty()) {
                    item(key = "provider_subscriptions_header") {
                        Text(
                            text = "机场套餐用量 (${ui.providerSubscriptions.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                    item(key = "provider_subscriptions_card") {
                        ProviderSubscriptionsCard(items = ui.providerSubscriptions)
                    }
                }
            }
        }
    }

    editingProfile?.let { target ->
        YamlEditorDialog(
            profile = target,
            initialYaml = remember(target.id) { onReadProfileYaml(target.id) },
            onDismiss = { editingProfile = null },
            onSave = { newYaml -> onSaveProfileYaml(target.id, newYaml) }
        )
    }

    inspectingProfile?.let { target ->
        val stats = ui.profileStats[target.id]
        ModalBottomSheet(
            onDismissRequest = { inspectingProfile = null }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = target.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "来源: ${if (target.remoteUrl != null) "远程订阅" else "本地 YAML 文件"}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (stats != null) {
                    Text(
                        text = "结构: ${stats.groupCount} 策略组 · ${stats.providerCount} 订阅源 · ${stats.ruleCount} 规则",
                        style = MaterialTheme.typography.bodyMedium.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                target.subscriptionInfo?.let { sub ->
                    TrafficUsageBlock(info = sub)
                }
                Text(
                    text = "更新时间: ${formatRelativeTime(target.updatedAtEpochMs)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!target.remoteUrl.isNullOrBlank()) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                clipboard.setText(AnnotatedString(target.remoteUrl))
                            },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = target.remoteUrl,
                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                Icons.Default.ContentCopy,
                                contentDescription = "复制链接",
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            inspectingProfile = null
                            editingProfile = target
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        Text("编辑 YAML", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    }
                    Button(
                        onClick = {
                            inspectingProfile = null
                            onActivateProfile(target.id)
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = if (ui.vpnState is VpnState.Running) "设为当前并重连" else "设为当前配置",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }

    pendingRename?.let { target ->
        var newName by remember(target.id) { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { pendingRename = null },
            title = { Text("重命名配置") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("配置名称") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingRename = null
                        onRenameProfile(target.id, newName)
                    },
                    enabled = newName.isNotBlank()
                ) {
                    Text("保存")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRename = null }) {
                    Text("取消")
                }
            }
        )
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除配置") },
            text = { Text("确定要删除「${target.name}」吗？此操作不可撤销。") },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDelete = null
                        onDeleteProfile(target.id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("删除")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("取消")
                }
            }
        )
    }

    if (showUrlDialog) {
        AlertDialog(
            onDismissRequest = { showUrlDialog = false },
            title = { Text("从 HTTPS URL 导入") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = urlDialogName,
                        onValueChange = { urlDialogName = it },
                        label = { Text("配置名称") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = urlDialogValue,
                        onValueChange = { urlDialogValue = it },
                        label = { Text("HTTPS 订阅或 Gist Raw 链接") },
                        maxLines = 3
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showUrlDialog = false
                        onImportUrl(urlDialogName, urlDialogValue)
                    },
                    enabled = urlDialogValue.isNotBlank()
                ) {
                    Text("导入")
                }
            },
            dismissButton = {
                TextButton(onClick = { showUrlDialog = false }) {
                    Text("取消")
                }
            }
        )
    }
}

@Composable
private fun ImportActionCard(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    tint: Color,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(tint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = tint
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun SubscriptionCard(
    profile: ProfileMeta,
    stats: ProfileStats?,
    isActive: Boolean,
    isUpdating: Boolean,
    onActivate: () -> Unit,
    onUpdate: () -> Unit,
    onInspect: () -> Unit,
    onEditYaml: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val border = if (isActive) {
        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
    } else {
        BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onActivate),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = border,
        shadowElevation = if (isActive) 2.dp else 0.dp
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = profile.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isActive) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = "使用中",
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = formatRelativeTime(profile.updatedAtEpochMs),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                Icons.Default.MoreVert,
                                contentDescription = "更多操作",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("配置详情") },
                                leadingIcon = {
                                    Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                onClick = {
                                    menuExpanded = false
                                    onInspect()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("重命名") },
                                leadingIcon = {
                                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                onClick = {
                                    menuExpanded = false
                                    onRename()
                                }
                            )
                            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                            DropdownMenuItem(
                                text = { Text("删除配置", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.DeleteOutline,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onDelete()
                                }
                            )
                        }
                    }
                }
            }

            val hostLabel = profile.remoteUrl?.let {
                runCatching { URI(it).host }.getOrNull() ?: "远程订阅"
            } ?: "本地 YAML"
            val statsLabel = if (stats != null) {
                "$hostLabel · ${stats.groupCount} 策略组 · ${stats.providerCount} 订阅源 · ${stats.ruleCount} 规则"
            } else {
                hostLabel
            }
            Text(
                text = statsLabel,
                style = MaterialTheme.typography.bodySmall.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            profile.subscriptionInfo?.let { sub ->
                TrafficUsageBlock(info = sub)
            }

            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!profile.remoteUrl.isNullOrBlank()) {
                    val infiniteTransition = rememberInfiniteTransition(label = "profileRefresh")
                    val spinAngle by infiniteTransition.animateFloat(
                        initialValue = 0f,
                        targetValue = 360f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 850, easing = LinearEasing),
                            repeatMode = RepeatMode.Restart
                        ),
                        label = "profileRefreshAngle"
                    )
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(enabled = !isUpdating, onClick = onUpdate),
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = "更新订阅",
                                modifier = Modifier
                                    .size(15.dp)
                                    .rotate(if (isUpdating) spinAngle else 0f),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (isUpdating) "更新中" else "更新",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onEditYaml),
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            Icons.Default.Code,
                            contentDescription = "编辑 YAML",
                            modifier = Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "编辑 YAML",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrafficUsageBlock(info: SubscriptionInfo) {
    val barColor = when {
        info.usageFraction >= 0.9f -> VergeColors.LatencyBad
        info.usageFraction >= 0.7f -> VergeColors.LatencyMedium
        else -> VergeColors.LatencyGood
    }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        LinearProgressIndicator(
            progress = { info.usageFraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp)),
            color = barColor,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
        Text(
            text = info.formattedSummary(),
            style = MaterialTheme.typography.bodySmall.tabular(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ProviderSubscriptionsCard(items: List<ProviderTrafficInfo>) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column {
            items.forEachIndexed { idx, item ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${item.nodeCount} 节点",
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TrafficUsageBlock(info = item.subscription)
                }
                if (idx < items.lastIndex) {
                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun YamlEditorDialog(
    profile: ProfileMeta,
    initialYaml: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Result<Unit>
) {
    var content by remember(profile.id) { mutableStateOf(initialYaml) }
    var errorMsg by remember(profile.id) { mutableStateOf<String?>(null) }
    var searchOpen by remember(profile.id) { mutableStateOf(false) }
    var searchQuery by remember(profile.id) { mutableStateOf("") }

    val matchLines = remember(content, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) emptyList()
        else content.lines().mapIndexedNotNull { idx, line ->
            if (line.contains(q, ignoreCase = true)) idx + 1 else null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "关闭")
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = "编辑 YAML",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${profile.name} · ${content.lines().size} 行",
                                style = MaterialTheme.typography.bodySmall.tabular(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = {
                            searchOpen = !searchOpen
                            if (!searchOpen) searchQuery = ""
                        }) {
                            Icon(
                                imageVector = if (searchOpen) Icons.Default.Close else Icons.Default.Search,
                                contentDescription = "搜索关键字",
                                tint = if (searchOpen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = {
                                val res = onSave(content)
                                if (res.isSuccess) {
                                    onDismiss()
                                } else {
                                    errorMsg = res.exceptionOrNull()?.message ?: "YAML 校验失败"
                                }
                            },
                            modifier = Modifier.padding(end = 8.dp),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text("保存", fontWeight = FontWeight.SemiBold)
                        }
                    }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AnimatedVisibility(visible = searchOpen) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            modifier = Modifier.fillMaxWidth(),
                            leadingIcon = {
                                Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                            trailingIcon = if (searchQuery.isNotEmpty()) {
                                {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = "清除", modifier = Modifier.size(16.dp))
                                    }
                                }
                            } else null,
                            placeholder = { Text("搜索关键字（如 proxy-groups / rules）", style = MaterialTheme.typography.bodySmall) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                        if (searchQuery.isNotBlank()) {
                            val summary = if (matchLines.isNotEmpty()) {
                                "匹配 ${matchLines.size} 行：第 ${matchLines.take(8).joinToString(", ")} 行${if (matchLines.size > 8) " 等" else ""}"
                            } else {
                                "未找到匹配项"
                            }
                            Text(
                                text = summary,
                                style = MaterialTheme.typography.bodySmall.tabular(),
                                color = if (matchLines.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                    }
                }
                errorMsg?.let { err ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.10f),
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = err,
                            modifier = Modifier.padding(10.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                OutlinedTextField(
                    value = content,
                    onValueChange = {
                        content = it
                        if (errorMsg != null) errorMsg = null
                    },
                    modifier = Modifier.fillMaxSize(),
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    shape = RoundedCornerShape(12.dp)
                )
            }
        }
    }
}

private fun deriveProfileNameFromUrl(rawUrl: String): String {
    return try {
        val uri = URI(rawUrl.trim())
        val lastSeg = uri.path?.trimEnd('/')?.substringAfterLast('/')?.substringBeforeLast('.')
        lastSeg?.takeIf { it.isNotBlank() } ?: uri.host ?: "扫码配置"
    } catch (_: Exception) {
        "扫码配置"
    }
}

private fun formatRelativeTime(epochMs: Long): String {
    if (epochMs <= 0L) return "未知"
    val diffSec = ((System.currentTimeMillis() - epochMs) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60 -> "刚刚"
        diffSec < 3600 -> "${diffSec / 60} 分钟前"
        diffSec < 86400 -> "${diffSec / 3600} 小时前"
        else -> SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(epochMs))
    }
}
