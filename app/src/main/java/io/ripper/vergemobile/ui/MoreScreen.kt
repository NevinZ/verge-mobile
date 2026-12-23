package io.ripper.vergemobile.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.ripper.vergemobile.ui.theme.AccentPalette
import io.ripper.vergemobile.ui.theme.LocalVergeDarkTheme
import io.ripper.vergemobile.ui.theme.tabular

@Composable
fun MoreScreen(
    ui: UiState,
    section: Int,
    onSelectSection: (Int) -> Unit,
    onCloseConnection: (String) -> Unit,
    onCloseAllConnections: () -> Unit,
    onClearLogs: () -> Unit,
    onUpdateProviders: () -> Unit,
    onLoadApps: () -> Unit,
    onToggleBypassedApp: (String) -> Unit,
    onClearBypassedApps: () -> Unit = {},
    onSetThemeMode: (ThemeMode) -> Unit = {},
    onSetAccentPalette: (AccentPalette) -> Unit = {},
    onSetAutoCheckUpdate: (Boolean) -> Unit = {},
    onCheckForUpdates: () -> Unit = {},
    onOpenUpdateDialog: () -> Unit = {},
    onSaveRule: (String?, String, String, String, Boolean, Boolean) -> Result<Unit> = { _, _, _, _, _, _ -> Result.success(Unit) },
    onToggleRule: (String, Boolean) -> Unit = { _, _ -> },
    onDeleteRule: (String) -> Unit = {},
    onApplyRules: () -> Unit = {}
) {
    val isDark = LocalVergeDarkTheme.current
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 10.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (isDark) Color(0xFF0E1420) else MaterialTheme.colorScheme.surfaceVariant)
                .then(
                    if (isDark) Modifier.border(
                        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        RoundedCornerShape(12.dp)
                    ) else Modifier
                )
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            MoreSegment(
                modifier = Modifier.weight(1f),
                title = "连接 (${ui.connections.size})",
                selected = section == 0,
                onClick = { onSelectSection(0) }
            )
            MoreSegment(
                modifier = Modifier.weight(1f),
                title = "规则",
                selected = section == 1,
                onClick = { onSelectSection(1) }
            )
            MoreSegment(
                modifier = Modifier.weight(1f),
                title = "日志",
                selected = section == 2,
                onClick = { onSelectSection(2) }
            )
            MoreSegment(
                modifier = Modifier.weight(1f),
                title = "设置",
                selected = section == 3,
                onClick = { onSelectSection(3) }
            )
        }

        Box(modifier = Modifier.weight(1f)) {
            when (section) {
                0 -> ConnectionsTabContent(
                    ui = ui,
                    onCloseConnection = onCloseConnection,
                    onCloseAllConnections = onCloseAllConnections
                )
                1 -> RulesTabContent(
                    ui = ui,
                    onSaveRule = onSaveRule,
                    onToggleRule = onToggleRule,
                    onDeleteRule = onDeleteRule,
                    onApplyRules = onApplyRules
                )
                2 -> LogsTabContent(
                    ui = ui,
                    onClearLogs = onClearLogs
                )
                else -> SettingsScreen(
                    ui = ui,
                    onUpdateProviders = onUpdateProviders,
                    onLoadApps = onLoadApps,
                    onToggleBypassedApp = onToggleBypassedApp,
                    onClearBypassedApps = onClearBypassedApps,
                    onSetThemeMode = onSetThemeMode,
                    onSetAccentPalette = onSetAccentPalette,
                    onSetAutoCheckUpdate = onSetAutoCheckUpdate,
                    onCheckForUpdates = onCheckForUpdates,
                    onOpenUpdateDialog = onOpenUpdateDialog
                )
            }
        }
    }
}

@Composable
private fun MoreSegment(
    modifier: Modifier = Modifier,
    title: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val isDark = LocalVergeDarkTheme.current
    val thumbColor = when {
        selected && isDark -> MaterialTheme.colorScheme.surfaceContainerHigh
        selected -> MaterialTheme.colorScheme.surface
        else -> Color.Transparent
    }
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(9.dp),
        color = thumbColor,
        shadowElevation = if (selected && !isDark) 1.dp else 0.dp
    ) {
        Box(
            modifier = Modifier.padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.tabular(),
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
