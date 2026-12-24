package io.ripper.vergemobile

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import java.io.File
import io.ripper.vergemobile.ui.DashboardScreen
import io.ripper.vergemobile.ui.MainViewModel
import io.ripper.vergemobile.ui.MoreScreen
import io.ripper.vergemobile.ui.ProfilesScreen
import io.ripper.vergemobile.ui.ProxiesScreen
import io.ripper.vergemobile.ui.ProxyProvidersSheet
import io.ripper.vergemobile.ui.ThemeMode
import io.ripper.vergemobile.ui.theme.LocalVergeAccent
import io.ripper.vergemobile.ui.theme.VergeMobileTheme
import io.ripper.vergemobile.ui.theme.tabular
import io.ripper.vergemobile.vpn.VpnState

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val ui by viewModel.ui.collectAsState()
            val systemDark = isSystemInDarkTheme()
            val isDark = when (ui.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            LaunchedEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    }
                )
            }
            VergeMobileTheme(darkTheme = isDark, accent = ui.accentPalette) {
                VergeMobileApp(viewModel = viewModel, isDark = isDark)
            }
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun VergeMobileApp(viewModel: MainViewModel, isDark: Boolean) {
        val ui by viewModel.ui.collectAsState()
        var currentTab by remember { mutableIntStateOf(0) }
        var moreSection by remember { mutableIntStateOf(0) }
        var scannedUrl by remember { mutableStateOf<String?>(null) }
        var showProxyProvidersSheet by remember { mutableStateOf(false) }
        val snackbarHostState = remember { SnackbarHostState() }

        val qrScanLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
            val raw = result.contents?.trim()
            if (!raw.isNullOrEmpty()) {
                scannedUrl = raw
                currentTab = 2
            }
        }

        val vpnPermissionLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                viewModel.startVpn()
            }
        }

        val openFileLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocument()
        ) { uri ->
            if (uri != null) {
                val name = queryDisplayName(uri) ?: "导入配置.yaml"
                viewModel.importLocalUri(uri, name)
            }
        }

        LaunchedEffect(ui.statusMessage) {
            val msg = ui.statusMessage
            if (!msg.isNullOrBlank()) {
                snackbarHostState.showSnackbar(msg)
                viewModel.clearMessage()
            }
        }

        val notifPermissionLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { _ ->
            // Start VPN regardless of notification grant
            val prepareIntent: Intent? = VpnService.prepare(this)
            if (prepareIntent != null) {
                vpnPermissionLauncher.launch(prepareIntent)
            } else {
                viewModel.startVpn()
            }
        }

        val startVpnWithPermission: () -> Unit = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                val prepareIntent: Intent? = VpnService.prepare(this)
                if (prepareIntent != null) {
                    vpnPermissionLauncher.launch(prepareIntent)
                } else {
                    viewModel.startVpn()
                }
            }
        }

        val tabTitles = listOf("仪表盘", "代理", "配置", "更多")
        val tabIcons = listOf(
            Icons.Filled.Dashboard to Icons.Outlined.Dashboard,
            Icons.Filled.Public to Icons.Outlined.Public,
            Icons.Filled.Folder to Icons.Outlined.Folder,
            Icons.Filled.Tune to Icons.Outlined.Tune
        )

        val accent = LocalVergeAccent.current
        val showAmbientGlow = isDark && ui.vpnState is VpnState.Running && (currentTab == 0 || currentTab == 1)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            if (showAmbientGlow) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(420.dp)
                ) {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                accent.heroDarkGlow.copy(alpha = 0.16f),
                                accent.heroDarkGlow.copy(alpha = 0.05f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.5f, 0f),
                            radius = size.width * 0.95f
                        )
                    )
                }
            }

            Scaffold(
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onBackground,
                topBar = {
                    if (currentTab != 0) {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = Color.Transparent,
                                titleContentColor = MaterialTheme.colorScheme.onBackground
                            ),
                            title = {
                                Text(
                                    text = tabTitles[currentTab],
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            actions = {
                                if (currentTab == 1 && ui.vpnState is VpnState.Running && ui.proxyProviders.isNotEmpty()) {
                                    Surface(
                                        modifier = Modifier
                                            .padding(end = 14.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable { showProxyProvidersSheet = true },
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.16f else 0.10f),
                                        border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                        shadowElevation = 0.dp
                                    ) {
                                        Text(
                                            text = "代理集合 (${ui.proxyProviders.size})",
                                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                                            style = MaterialTheme.typography.labelSmall.tabular(),
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        )
                    }
                },
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        shape = RoundedCornerShape(14.dp),
                        containerColor = if (isDark) {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        contentColor = if (isDark) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onPrimary
                        },
                        actionColor = if (isDark) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onPrimary
                        }
                    )
                }
            },
            bottomBar = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = if (isDark) 0.dp else 8.dp,
                        border = BorderStroke(
                            if (isDark) 1.dp else 0.5.dp,
                            MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            tabTitles.forEachIndexed { index, title ->
                                val selected = currentTab == index
                                val (filledIcon, outlinedIcon) = tabIcons[index]
                                val tint = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable { currentTab = index }
                                        .padding(vertical = 2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(
                                                if (selected) {
                                                    MaterialTheme.colorScheme.primary.copy(
                                                        alpha = if (isDark) 0.16f else 0.11f
                                                    )
                                                } else {
                                                    androidx.compose.ui.graphics.Color.Transparent
                                                }
                                            )
                                            .padding(horizontal = 16.dp, vertical = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (selected) filledIcon else outlinedIcon,
                                            contentDescription = title,
                                            modifier = Modifier.size(20.dp),
                                            tint = tint
                                        )
                                    }
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = tint,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            val topModifier = if (currentTab == 0) {
                Modifier
                    .padding(bottom = innerPadding.calculateBottomPadding())
                    .windowInsetsPadding(WindowInsets.statusBars)
            } else {
                Modifier.padding(innerPadding)
            }
            Box(modifier = topModifier) {
                Crossfade(
                    targetState = currentTab,
                    animationSpec = tween(durationMillis = 160),
                    label = "tabCrossfade"
                ) { tab ->
                    when (tab) {
                        0 -> DashboardScreen(
                            ui = ui,
                            onStartVpn = startVpnWithPermission,
                            onStopVpn = viewModel::stopVpn,
                            onSwitchMode = viewModel::switchMode,
                            onCheckConnectivity = viewModel::checkConnectivity,
                            onCheckSingleConnectivity = viewModel::checkSingleConnectivity,
                            onAddConnectivityTarget = viewModel::addConnectivityTarget,
                            onRemoveConnectivityTarget = viewModel::removeConnectivityTarget,
                            onResetConnectivityTargets = viewModel::resetConnectivityTargets,
                            onResetTrafficStats = viewModel::resetTrafficStats,
                            onSelectProxy = viewModel::selectProxy,
                            onSelectRuleEntry = viewModel::selectRuleEntry,
                            onUnfixProxy = viewModel::unfixProxy,
                            onTestSingleNode = { node, group -> viewModel.testSingleNodeDelay(node, group) },
                            onTestGroup = viewModel::testGroupDelay,
                            onNavigateToProxies = { currentTab = 1 },
                            onNavigateToProfiles = { currentTab = 2 },
                            onNavigateToConnections = {
                                moreSection = 0
                                currentTab = 3
                            },
                            onNavigateToLogs = {
                                moreSection = 2
                                currentTab = 3
                            },
                            onNavigateToSettings = {
                                moreSection = 3
                                currentTab = 3
                            }
                        )
                        1 -> ProxiesScreen(
                            ui = ui,
                            onStartVpn = startVpnWithPermission,
                            onNavigateToProfiles = { currentTab = 2 },
                            onSelectProxy = viewModel::selectProxy,
                            onUnfixProxy = viewModel::unfixProxy,
                            onTestGroup = viewModel::testGroupDelay,
                            onTestSingleNode = { node, group -> viewModel.testSingleNodeDelay(node, group) },
                            onRefresh = viewModel::updateProviders,
                            onTogglePinGroup = viewModel::togglePinGroup
                        )
                        2 -> ProfilesScreen(
                            ui = ui,
                            scannedUrl = scannedUrl,
                            onConsumeScannedUrl = { scannedUrl = null },
                            onScanQr = {
                                val opts = ScanOptions().apply {
                                    setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                                    setPrompt("扫描 GitHub Gist 或订阅二维码")
                                    setBeepEnabled(false)
                                    setOrientationLocked(true)
                                }
                                qrScanLauncher.launch(opts)
                            },
                            onPickLocalFile = {
                                openFileLauncher.launch(arrayOf("text/*", "application/x-yaml", "application/octet-stream", "*/*"))
                            },
                            onImportUrl = viewModel::importRemoteUrl,
                            onUpdateRemoteProfile = viewModel::updateRemoteProfile,
                            onActivateProfile = viewModel::activateProfile,
                            onDeleteProfile = viewModel::deleteProfile,
                            onRenameProfile = viewModel::renameProfile,
                            onReadProfileYaml = viewModel::readProfileYaml,
                            onSaveProfileYaml = viewModel::saveEditedProfileYaml,
                            onToggleStripPrivateDns = viewModel::setStripPrivateDns
                        )
                        3 -> MoreScreen(
                            ui = ui,
                            section = moreSection,
                            onSelectSection = { moreSection = it },
                            onCloseConnection = viewModel::closeConnection,
                            onCloseAllConnections = viewModel::closeAllConnections,
                            onClearLogs = viewModel::clearLogs,
                            onUpdateProviders = viewModel::updateProviders,
                            onLoadApps = viewModel::loadInstalledApps,
                            onToggleBypassedApp = viewModel::toggleBypassedPackage,
                            onClearBypassedApps = viewModel::clearBypassedPackages,
                            onSetThemeMode = viewModel::setThemeMode,
                            onSetAccentPalette = viewModel::setAccentPalette,
                            onSetAutoCheckUpdate = viewModel::setAutoCheckUpdate,
                            onCheckForUpdates = { viewModel.checkForUpdates(manual = true) },
                            onOpenUpdateDialog = viewModel::openUpdateDialog,
                            onSaveRule = viewModel::saveCustomRule,
                            onToggleRule = viewModel::toggleCustomRule,
                            onDeleteRule = viewModel::deleteCustomRule,
                            onApplyRules = viewModel::restartVpn
                        )
                    }
                }
            }
        }
        }

        val release = ui.availableUpdate
        if (showProxyProvidersSheet) {
            ProxyProvidersSheet(
                providers = ui.proxyProviders,
                isRefreshingAll = ui.isRefreshingProviders,
                updatingProviderName = ui.updatingProviderName,
                onUpdateAll = viewModel::updateProviders,
                onUpdateSingle = viewModel::updateSingleProvider,
                onDismiss = { showProxyProvidersSheet = false }
            )
        }
        if (ui.showUpdateDialog && release != null) {
            val progress = ui.updateDownloadProgress
            val sizeText = if (release.apkSizeBytes > 0L) {
                String.format("%.1f MB", release.apkSizeBytes / (1024.0 * 1024.0))
            } else {
                ""
            }
            AlertDialog(
                onDismissRequest = { if (progress == null) viewModel.dismissUpdateDialog() },
                title = {
                    Text(text = "发现新版本 v${release.versionName}", fontWeight = FontWeight.Bold)
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (sizeText.isNotEmpty()) {
                            Text(
                                text = "安装包大小：$sizeText",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = release.releaseNotes,
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (progress != null) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                LinearProgressIndicator(
                                    progress = { (progress / 100f).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(
                                    text = "正在下载安装包… $progress%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        enabled = progress == null,
                        onClick = {
                            if (release.apkDownloadUrl != null) {
                                viewModel.downloadAndPrepareUpdate { apkFile ->
                                    installApkFile(apkFile)
                                }
                            } else {
                                viewModel.dismissUpdateDialog()
                                runCatching {
                                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(release.htmlUrl)))
                                }
                            }
                        }
                    ) {
                        Text(if (release.apkDownloadUrl != null) "立即更新" else "前往下载")
                    }
                },
                dismissButton = {
                    TextButton(
                        enabled = progress == null,
                        onClick = viewModel::dismissUpdateDialog
                    ) {
                        Text("稍后")
                    }
                }
            )
        }
    }

    private fun installApkFile(apkFile: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !packageManager.canRequestPackageInstalls()) {
            Toast.makeText(this, "请先允许安装未知来源应用，授权后再次点击安装", Toast.LENGTH_LONG).show()
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
            return
        }
        val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", apkFile)
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivity(installIntent)
    }

    private fun queryDisplayName(uri: android.net.Uri): String? {
        return contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
        }
    }
}
