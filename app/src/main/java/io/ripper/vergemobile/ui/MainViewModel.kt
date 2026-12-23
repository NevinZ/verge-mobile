package io.ripper.vergemobile.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.ripper.vergemobile.api.ConnectionItem
import io.ripper.vergemobile.api.ProviderTrafficInfo
import io.ripper.vergemobile.api.ProxyGroupInfo
import io.ripper.vergemobile.api.ProxyNodeInfo
import io.ripper.vergemobile.api.TrafficSample
import io.ripper.vergemobile.core.ConfigSanitizer
import io.ripper.vergemobile.core.ProfileMeta
import io.ripper.vergemobile.core.ProfileRepository
import io.ripper.vergemobile.core.ProfileStats
import io.ripper.vergemobile.core.SecureStorage
import io.ripper.vergemobile.ui.theme.AccentPalette
import io.ripper.vergemobile.vpn.VergeVpnService
import io.ripper.vergemobile.vpn.VpnState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.Call
import okhttp3.EventListener
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.WebSocket
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit

enum class ThemeMode(val label: String) {
    SYSTEM("跟随系统"),
    LIGHT("浅色"),
    DARK("深色")
}

data class InstalledAppInfo(
    val packageName: String,
    val label: String
)

data class ConnectivityTarget(
    val name: String,
    val url: String
)

data class UiState(
    val vpnState: VpnState = VpnState.Stopped,
    val mode: String = "rule",
    val coreVersion: String = "-",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentPalette: AccentPalette = AccentPalette.OCEAN,
    val groups: List<ProxyGroupInfo> = emptyList(),
    val previewGroups: List<ProxyGroupInfo> = emptyList(),
    val nodes: Map<String, ProxyNodeInfo> = emptyMap(),
    val profiles: List<ProfileMeta> = emptyList(),
    val profileStats: Map<String, ProfileStats> = emptyMap(),
    val providerSubscriptions: List<ProviderTrafficInfo> = emptyList(),
    val activeProfileId: String? = null,
    val stripPrivateDns: Boolean = true,
    val connections: List<ConnectionItem> = emptyList(),
    val traffic: TrafficSample = TrafficSample(0L, 0L),
    val trafficHistory: List<TrafficSample> = emptyList(),
    val totalUpBytes: Long = 0L,
    val totalDownBytes: Long = 0L,
    val bypassedPackages: Set<String> = emptySet(),
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val logs: List<String> = emptyList(),
    val statusMessage: String? = null,
    val isBusy: Boolean = false,
    val isRefreshingProviders: Boolean = false,
    val updatingProfileId: String? = null,
    val testingGroupName: String? = null,
    val testingNodeName: String? = null,
    val connectivityTargets: List<ConnectivityTarget> = MainViewModel.DEFAULT_CONNECTIVITY_TARGETS,
    val connectivityResults: Map<String, Int> = emptyMap(),
    val isCheckingConnectivity: Boolean = false,
    val pinnedGroups: List<String> = emptyList()
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val storage = SecureStorage(application)
    private val profileRepo = ProfileRepository(application, storage)

    private val _ui = MutableStateFlow(
        UiState(
            themeMode = runCatching {
                ThemeMode.valueOf(storage.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name))
            }.getOrDefault(ThemeMode.SYSTEM),
            accentPalette = runCatching {
                AccentPalette.valueOf(storage.getString(KEY_ACCENT_PALETTE, AccentPalette.OCEAN.name))
            }.getOrDefault(AccentPalette.OCEAN),
            profiles = profileRepo.listProfiles(),
            activeProfileId = profileRepo.getActiveProfileId(),
            stripPrivateDns = storage.getBoolean(VergeVpnService.KEY_STRIP_PRIVATE_DNS, true),
            bypassedPackages = storage.getString(VergeVpnService.KEY_BYPASSED_PACKAGES, "")
                .split(',')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet(),
            pinnedGroups = storage.getString(KEY_PINNED_GROUPS, "")
                .lines()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct(),
            connectivityTargets = loadConnectivityTargets(storage)
        )
    )
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    private var trafficSocket: WebSocket? = null

    private val proxyProbeClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .callTimeout(6, TimeUnit.SECONDS)
            .followRedirects(false)
            .proxy(Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", 7890)))
            .build()
    }

    private val directProbeClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .callTimeout(6, TimeUnit.SECONDS)
            .followRedirects(false)
            .build()
    }

    init {
        refreshProfiles()
        viewModelScope.launch {
            VergeVpnService.state.collect { vpnState ->
                evictProbeConnections()
                _ui.value = _ui.value.copy(vpnState = vpnState)
                if (vpnState is VpnState.Running) {
                    refreshRuntimeData()
                    attachTrafficSocket()
                    viewModelScope.launch {
                        delay(3000)
                        if (_ui.value.vpnState is VpnState.Running) refreshRuntimeData()
                        delay(5000)
                        if (_ui.value.vpnState is VpnState.Running) refreshRuntimeData()
                    }
                } else {
                    detachTrafficSocket()
                    _ui.value = _ui.value.copy(
                        groups = emptyList(),
                        nodes = emptyMap(),
                        providerSubscriptions = emptyList(),
                        connections = emptyList(),
                        traffic = TrafficSample(0L, 0L),
                        trafficHistory = emptyList(),
                        totalUpBytes = 0L,
                        totalDownBytes = 0L,
                        connectivityResults = emptyMap()
                    )
                }
            }
        }
        viewModelScope.launch {
            while (true) {
                val logs = VergeVpnService.activeProcessManager?.logs?.value ?: emptyList()
                val api = VergeVpnService.activeApiClient
                val conns = if (api != null) {
                    try {
                        api.getConnections()
                    } catch (_: Exception) {
                        _ui.value.connections
                    }
                } else {
                    emptyList()
                }
                _ui.value = _ui.value.copy(logs = logs, connections = conns)
                delay(2000)
            }
        }
    }

    fun startVpn() {
        val ctx = getApplication<Application>()
        val intent = Intent(ctx, VergeVpnService::class.java).setAction(VergeVpnService.ACTION_START)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ctx.startForegroundService(intent)
        } else {
            ctx.startService(intent)
        }
    }

    fun stopVpn() {
        val ctx = getApplication<Application>()
        val intent = Intent(ctx, VergeVpnService::class.java).setAction(VergeVpnService.ACTION_STOP)
        ctx.startService(intent)
    }

    fun restartVpn() {
        viewModelScope.launch {
            stopVpn()
            delay(450)
            startVpn()
        }
    }

    fun refreshRuntimeData() {
        val api = VergeVpnService.activeApiClient ?: return
        viewModelScope.launch {
            try {
                val snapshot = api.getProxies()
                val mode = api.getMode()
                val ver = api.getVersion()
                val providerSubs = runCatching { api.getProviderSubscriptions() }.getOrDefault(emptyList())
                _ui.value = _ui.value.copy(
                    groups = snapshot.groups,
                    nodes = snapshot.nodes,
                    providerSubscriptions = providerSubs,
                    mode = mode,
                    coreVersion = ver
                )
            } catch (e: Exception) {
                setMessage("刷新失败: ${e.message}")
            }
        }
    }

    fun switchMode(mode: String) {
        val api = VergeVpnService.activeApiClient ?: return
        viewModelScope.launch {
            try {
                api.patchMode(mode)
                evictProbeConnections()
                _ui.value = _ui.value.copy(mode = mode)
            } catch (e: Exception) {
                setMessage("切换模式失败: ${e.message}")
            }
        }
    }

    fun selectProxy(groupName: String, proxyName: String) {
        val api = VergeVpnService.activeApiClient ?: return
        viewModelScope.launch {
            try {
                api.selectProxy(groupName, proxyName)
                evictProbeConnections()
                val snapshot = api.getProxies()
                _ui.value = _ui.value.copy(groups = snapshot.groups, nodes = snapshot.nodes)
            } catch (e: Exception) {
                setMessage("切换节点失败: ${e.message}")
            }
        }
    }

    fun unfixProxy(groupName: String) {
        val api = VergeVpnService.activeApiClient ?: return
        viewModelScope.launch {
            try {
                api.unfixProxy(groupName)
                evictProbeConnections()
                val snapshot = api.getProxies()
                _ui.value = _ui.value.copy(groups = snapshot.groups, nodes = snapshot.nodes)
            } catch (e: Exception) {
                setMessage("取消固定失败: ${e.message}")
            }
        }
    }

    fun testGroupDelay(groupName: String) {
        val api = VergeVpnService.activeApiClient ?: return
        viewModelScope.launch {
            _ui.value = _ui.value.copy(isBusy = true, testingGroupName = groupName)
            try {
                val delayMap = api.testGroupDelay(groupName)
                val snapshot = api.getProxies()
                val mergedNodes = snapshot.nodes.toMutableMap()
                for ((nodeName, delay) in delayMap) {
                    val cleanDelay = if (delay > 0) delay else -1
                    val existing = mergedNodes[nodeName]
                    mergedNodes[nodeName] = if (existing != null) {
                        existing.copy(delayMs = cleanDelay)
                    } else {
                        ProxyNodeInfo(name = nodeName, type = "Node", delayMs = cleanDelay)
                    }
                }
                val groupTypes = setOf("Selector", "URLTest", "Fallback", "LoadBalance")
                val testedGroup = snapshot.groups.firstOrNull { it.name == groupName }
                if (testedGroup != null) {
                    for (nodeName in testedGroup.all) {
                        val existing = mergedNodes[nodeName]
                        if (existing?.type in groupTypes) continue
                        if (nodeName !in delayMap && existing?.delayMs == null) {
                            mergedNodes[nodeName] = if (existing != null) {
                                existing.copy(delayMs = -1)
                            } else {
                                ProxyNodeInfo(name = nodeName, type = "Node", delayMs = -1)
                            }
                        }
                    }
                }
                val okCount = delayMap.values.count { it > 0 }
                val totalCount = testedGroup?.all?.size ?: delayMap.size
                _ui.value = _ui.value.copy(
                    groups = snapshot.groups,
                    nodes = mergedNodes,
                    isBusy = false,
                    testingGroupName = null
                )
                setMessage("测速完成：$okCount/$totalCount 可用")
            } catch (e: Exception) {
                _ui.value = _ui.value.copy(isBusy = false, testingGroupName = null)
                setMessage("测速失败: ${e.message}")
            }
        }
    }

    fun testSingleNodeDelay(nodeName: String, fallbackGroupName: String? = null) {
        val api = VergeVpnService.activeApiClient ?: return
        viewModelScope.launch {
            _ui.value = _ui.value.copy(testingNodeName = nodeName)
            try {
                var delay = api.testProxyDelay(nodeName)
                val updatedNodes = _ui.value.nodes.toMutableMap()
                if (delay <= 0 && !fallbackGroupName.isNullOrBlank()) {
                    val delayMap = runCatching { api.testGroupDelay(fallbackGroupName) }.getOrNull()
                    if (!delayMap.isNullOrEmpty()) {
                        for ((name, d) in delayMap) {
                            if (d > 0) {
                                val existingItem = updatedNodes[name]
                                updatedNodes[name] = if (existingItem != null) {
                                    existingItem.copy(delayMs = d)
                                } else {
                                    ProxyNodeInfo(name = name, type = "Node", delayMs = d)
                                }
                            }
                        }
                        delay = delayMap[nodeName]?.takeIf { it > 0 } ?: -1
                    }
                }
                val existing = updatedNodes[nodeName]
                updatedNodes[nodeName] = if (existing != null) {
                    existing.copy(delayMs = delay)
                } else {
                    ProxyNodeInfo(name = nodeName, type = "Node", delayMs = delay)
                }
                _ui.value = _ui.value.copy(nodes = updatedNodes, testingNodeName = null)
            } catch (_: Exception) {
                _ui.value = _ui.value.copy(testingNodeName = null)
            }
        }
    }

    fun closeConnection(id: String) {
        val api = VergeVpnService.activeApiClient ?: return
        viewModelScope.launch {
            try {
                api.closeConnection(id)
                _ui.value = _ui.value.copy(
                    connections = _ui.value.connections.filterNot { it.id == id }
                )
            } catch (e: Exception) {
                setMessage("断开失败: ${e.message}")
            }
        }
    }

    fun closeAllConnections() {
        val api = VergeVpnService.activeApiClient ?: return
        viewModelScope.launch {
            try {
                api.closeAllConnections()
                _ui.value = _ui.value.copy(connections = emptyList())
                setMessage("已关闭全部连接")
            } catch (e: Exception) {
                setMessage("操作失败: ${e.message}")
            }
        }
    }

    fun updateProviders() {
        val api = VergeVpnService.activeApiClient ?: return
        viewModelScope.launch {
            _ui.value = _ui.value.copy(isBusy = true, isRefreshingProviders = true)
            try {
                val (p, r) = api.updateAllProviders()
                val snapshot = api.getProxies()
                val providerSubs = runCatching { api.getProviderSubscriptions() }.getOrDefault(emptyList())
                _ui.value = _ui.value.copy(
                    groups = snapshot.groups,
                    nodes = snapshot.nodes,
                    providerSubscriptions = providerSubs,
                    isBusy = false,
                    isRefreshingProviders = false
                )
                setMessage("已更新 $p 个代理集、$r 个规则集")
            } catch (e: Exception) {
                _ui.value = _ui.value.copy(isBusy = false, isRefreshingProviders = false)
                setMessage("更新失败: ${e.message}")
            }
        }
    }

    fun importLocalUri(uri: Uri, displayName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            _ui.value = _ui.value.copy(isBusy = true)
            try {
                val text = getApplication<Application>().contentResolver
                    .openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: throw IllegalStateException("无法读取所选文件")
                val meta = profileRepo.saveLocalProfile(name = displayName, yamlContent = text)
                profileRepo.setActiveProfile(meta.id)
                refreshProfiles()
                setMessage("已导入并激活配置: ${meta.name}")
            } catch (e: Exception) {
                setMessage("导入失败: ${e.message}")
            } finally {
                _ui.value = _ui.value.copy(isBusy = false)
            }
        }
    }

    fun importRemoteUrl(name: String, url: String) {
        viewModelScope.launch {
            _ui.value = _ui.value.copy(isBusy = true)
            try {
                val meta = profileRepo.importFromUrl(name = name, url = url)
                profileRepo.setActiveProfile(meta.id)
                refreshProfiles()
                setMessage("已从 URL 导入并激活: ${meta.name}")
            } catch (e: Exception) {
                setMessage("导入失败: ${e.message}")
            } finally {
                _ui.value = _ui.value.copy(isBusy = false)
            }
        }
    }

    fun updateRemoteProfile(meta: ProfileMeta) {
        val url = meta.remoteUrl ?: return
        viewModelScope.launch {
            _ui.value = _ui.value.copy(isBusy = true, updatingProfileId = meta.id)
            try {
                profileRepo.importFromUrl(name = meta.name, url = url, existingId = meta.id)
                refreshProfiles()
                setMessage("已更新订阅: ${meta.name}")
            } catch (e: Exception) {
                setMessage("更新失败: ${e.message}")
            } finally {
                _ui.value = _ui.value.copy(isBusy = false, updatingProfileId = null)
            }
        }
    }

    fun renameProfile(id: String, newName: String) {
        val renamed = profileRepo.renameProfile(id, newName) ?: return
        refreshProfiles()
        setMessage("已重命名为: ${renamed.name}")
    }

    fun readProfileYaml(id: String): String {
        return profileRepo.readProfileYaml(id).orEmpty()
    }

    fun saveEditedProfileYaml(id: String, newYaml: String): Result<Unit> {
        return try {
            profileRepo.updateProfileYaml(id, newYaml)
                ?: throw IllegalStateException("找不到要保存的配置")
            refreshProfiles()
            if (id == _ui.value.activeProfileId && _ui.value.vpnState is VpnState.Running) {
                setMessage("已保存配置并正在重连...")
                restartVpn()
            } else {
                setMessage("配置已保存")
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun activateProfile(id: String) {
        profileRepo.setActiveProfile(id)
        refreshProfiles()
        if (_ui.value.vpnState is VpnState.Running) {
            setMessage("已切换配置并正在重连...")
            restartVpn()
        } else {
            setMessage("已设为当前配置")
        }
    }

    fun deleteProfile(id: String) {
        profileRepo.deleteProfile(id)
        refreshProfiles()
    }

    fun checkConnectivity() {
        if (_ui.value.isCheckingConnectivity) return
        val targets = _ui.value.connectivityTargets
        if (targets.isEmpty()) return
        _ui.value = _ui.value.copy(isCheckingConnectivity = true)
        viewModelScope.launch(Dispatchers.IO) {
            val client = if (_ui.value.vpnState is VpnState.Running) proxyProbeClient else directProbeClient
            val results = coroutineScope {
                targets.map { target ->
                    async { target.name to probeUrl(client, target.url) }
                }.awaitAll().toMap()
            }
            _ui.value = _ui.value.copy(
                connectivityResults = results,
                isCheckingConnectivity = false
            )
        }
    }

    fun checkSingleConnectivity(target: ConnectivityTarget) {
        viewModelScope.launch(Dispatchers.IO) {
            val client = if (_ui.value.vpnState is VpnState.Running) proxyProbeClient else directProbeClient
            val ms = probeUrl(client, target.url)
            val next = _ui.value.connectivityResults.toMutableMap()
            next[target.name] = ms
            _ui.value = _ui.value.copy(connectivityResults = next)
        }
    }

    fun addConnectivityTarget(rawName: String, rawUrl: String): Result<Unit> {
        return try {
            val trimmedUrl = rawUrl.trim()
            if (trimmedUrl.isEmpty()) {
                return Result.failure(IllegalArgumentException("请输入检测网址"))
            }
            val normalizedUrl = if (trimmedUrl.contains("://")) trimmedUrl else "https://$trimmedUrl"
            val uri = ConfigSanitizer.validateRemoteUrl(normalizedUrl, allowHttp = false, label = "检测网址")
            val cleanUrl = uri.toString().replace("\t", "").replace("\n", "")
            val cleanName = rawName.trim()
                .ifEmpty { uri.host.removePrefix("www.") }
                .replace("\t", " ")
                .replace("\n", " ")
            val next = _ui.value.connectivityTargets.filterNot { it.name == cleanName } +
                ConnectivityTarget(name = cleanName, url = cleanUrl)
            saveConnectivityTargets(next)
            _ui.value = _ui.value.copy(connectivityTargets = next)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun removeConnectivityTarget(name: String) {
        val next = _ui.value.connectivityTargets.filterNot { it.name == name }
        saveConnectivityTargets(next)
        _ui.value = _ui.value.copy(
            connectivityTargets = next,
            connectivityResults = _ui.value.connectivityResults - name
        )
    }

    fun resetConnectivityTargets() {
        saveConnectivityTargets(DEFAULT_CONNECTIVITY_TARGETS)
        _ui.value = _ui.value.copy(
            connectivityTargets = DEFAULT_CONNECTIVITY_TARGETS,
            connectivityResults = emptyMap()
        )
    }

    private fun evictProbeConnections() {
        proxyProbeClient.connectionPool.evictAll()
        directProbeClient.connectionPool.evictAll()
    }

    private fun probeUrl(baseClient: OkHttpClient, url: String): Int {
        return try {
            var reqStartNs = 0L
            var respStartNs = 0L
            val listener = object : EventListener() {
                override fun requestHeadersStart(call: Call) {
                    reqStartNs = System.nanoTime()
                }

                override fun responseHeadersStart(call: Call) {
                    respStartNs = System.nanoTime()
                }
            }
            val callClient = baseClient.newBuilder()
                .eventListener(listener)
                .build()
            val req = Request.Builder().url(url).get().build()
            val fallbackStart = System.currentTimeMillis()
            callClient.newCall(req).execute().use { resp ->
                if (resp.code !in 200..399) return -1
                if (reqStartNs > 0L && respStartNs >= reqStartNs) {
                    ((respStartNs - reqStartNs) / 1_000_000L).toInt().coerceAtLeast(1)
                } else {
                    (System.currentTimeMillis() - fallbackStart).toInt().coerceAtLeast(1)
                }
            }
        } catch (_: Exception) {
            -1
        }
    }

    private fun saveConnectivityTargets(targets: List<ConnectivityTarget>) {
        val serialized = targets.joinToString("\n") { "${it.name}\t${it.url}" }
        storage.putString(KEY_CONNECTIVITY_TARGETS, serialized)
    }

    fun clearLogs() {
        VergeVpnService.activeProcessManager?.clearLogs()
        _ui.value = _ui.value.copy(logs = emptyList())
    }

    fun loadInstalledApps() {
        if (_ui.value.installedApps.isNotEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            val pm = ctx.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolved = pm.queryIntentActivities(intent, 0)
            val apps = resolved
                .mapNotNull { info ->
                    val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                    if (pkg == ctx.packageName) return@mapNotNull null
                    val label = info.loadLabel(pm).toString().ifBlank { pkg }
                    InstalledAppInfo(packageName = pkg, label = label)
                }
                .distinctBy { it.packageName }
                .sortedBy { it.label.lowercase() }
            _ui.value = _ui.value.copy(installedApps = apps)
        }
    }

    fun toggleBypassedPackage(packageName: String) {
        val current = _ui.value.bypassedPackages
        val next = if (packageName in current) current - packageName else current + packageName
        storage.putString(VergeVpnService.KEY_BYPASSED_PACKAGES, next.joinToString(","))
        _ui.value = _ui.value.copy(bypassedPackages = next)
    }

    fun clearBypassedPackages() {
        storage.putString(VergeVpnService.KEY_BYPASSED_PACKAGES, "")
        _ui.value = _ui.value.copy(bypassedPackages = emptySet())
    }

    fun setThemeMode(mode: ThemeMode) {
        storage.putString(KEY_THEME_MODE, mode.name)
        _ui.value = _ui.value.copy(themeMode = mode)
    }

    fun setAccentPalette(palette: AccentPalette) {
        storage.putString(KEY_ACCENT_PALETTE, palette.name)
        _ui.value = _ui.value.copy(accentPalette = palette)
    }

    fun setStripPrivateDns(enabled: Boolean) {
        storage.putBoolean(VergeVpnService.KEY_STRIP_PRIVATE_DNS, enabled)
        _ui.value = _ui.value.copy(stripPrivateDns = enabled)
    }

    fun togglePinGroup(groupName: String) {
        val trimmed = groupName.trim()
        if (trimmed.isEmpty()) return
        val current = _ui.value.pinnedGroups
        val next = if (trimmed in current) current - trimmed else current + trimmed
        storage.putString(KEY_PINNED_GROUPS, next.joinToString("\n"))
        _ui.value = _ui.value.copy(pinnedGroups = next)
    }

    fun clearMessage() {
        _ui.value = _ui.value.copy(statusMessage = null)
    }

    private fun refreshProfiles() {
        val allProfiles = profileRepo.listProfiles()
        val activeId = profileRepo.getActiveProfileId()
        val statsMap = linkedMapOf<String, ProfileStats>()
        for (meta in allProfiles) {
            profileRepo.readProfileYaml(meta.id)?.let { yaml ->
                statsMap[meta.id] = ConfigSanitizer.extractProfileStats(yaml)
            }
        }
        val preview = activeId?.let { id ->
            profileRepo.readProfileYaml(id)?.let { yaml ->
                ConfigSanitizer.extractPreviewGroups(yaml).map { (name, pair) ->
                    ProxyGroupInfo(
                        name = name,
                        type = pair.first,
                        now = pair.second.firstOrNull().orEmpty(),
                        fixed = null,
                        all = pair.second
                    )
                }
            }
        } ?: emptyList()
        _ui.value = _ui.value.copy(
            profiles = allProfiles,
            profileStats = statsMap,
            activeProfileId = activeId,
            previewGroups = preview
        )
    }

    private fun setMessage(msg: String) {
        _ui.value = _ui.value.copy(statusMessage = msg)
    }

    private fun attachTrafficSocket() {
        detachTrafficSocket()
        trafficSocket = VergeVpnService.activeApiClient?.openTrafficWebSocket { sample ->
            val nextHistory = (_ui.value.trafficHistory + sample).takeLast(30)
            _ui.value = _ui.value.copy(
                traffic = sample,
                trafficHistory = nextHistory,
                totalUpBytes = _ui.value.totalUpBytes + sample.upBytesPerSec,
                totalDownBytes = _ui.value.totalDownBytes + sample.downBytesPerSec
            )
        }
    }

    private fun detachTrafficSocket() {
        trafficSocket?.close(1000, null)
        trafficSocket = null
    }

    override fun onCleared() {
        detachTrafficSocket()
        super.onCleared()
    }

    companion object {
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_ACCENT_PALETTE = "accent_palette"
        private const val KEY_PINNED_GROUPS = "pinned_groups"
        private const val KEY_CONNECTIVITY_TARGETS = "connectivity_targets"

        val DEFAULT_CONNECTIVITY_TARGETS = listOf(
            ConnectivityTarget("Google", "https://www.google.com/generate_204"),
            ConnectivityTarget("GitHub", "https://github.com/robots.txt"),
            ConnectivityTarget("YouTube", "https://www.youtube.com/generate_204"),
            ConnectivityTarget("Cloudflare", "https://cp.cloudflare.com/generate_204")
        )

        private fun loadConnectivityTargets(storage: SecureStorage): List<ConnectivityTarget> {
            val raw = storage.getString(KEY_CONNECTIVITY_TARGETS, "")
            if (raw.isBlank()) return DEFAULT_CONNECTIVITY_TARGETS
            val parsed = raw.lines().mapNotNull { line ->
                val parts = line.split("\t")
                if (parts.size < 2) return@mapNotNull null
                val name = parts[0].trim()
                val url = parts[1].trim()
                if (name.isEmpty() || url.isEmpty()) null else ConnectivityTarget(name, url)
            }
            return if (parsed.isEmpty()) DEFAULT_CONNECTIVITY_TARGETS else parsed
        }
    }
}
