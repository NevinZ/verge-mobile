package io.ripper.vergemobile.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.ripper.vergemobile.BuildConfig
import io.ripper.vergemobile.api.ConnectionItem
import io.ripper.vergemobile.api.MihomoApiClient
import io.ripper.vergemobile.api.ProviderTrafficInfo
import io.ripper.vergemobile.api.ProxiesSnapshot
import io.ripper.vergemobile.api.ProxyGroupInfo
import io.ripper.vergemobile.api.ProxyNodeInfo
import io.ripper.vergemobile.api.ProxyProviderInfo
import io.ripper.vergemobile.api.RulesSummary
import io.ripper.vergemobile.api.TrafficSample
import io.ripper.vergemobile.core.AppReleaseInfo
import io.ripper.vergemobile.core.AppUpdater
import io.ripper.vergemobile.core.ConfigSanitizer
import io.ripper.vergemobile.core.CustomRule
import io.ripper.vergemobile.core.ProfileMeta
import io.ripper.vergemobile.core.ProfileRepository
import io.ripper.vergemobile.core.ProfileStats
import io.ripper.vergemobile.core.SecureStorage
import io.ripper.vergemobile.core.TrafficDates
import io.ripper.vergemobile.core.TrafficStatsAccumulator
import io.ripper.vergemobile.core.TrafficStatsSnapshot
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.Call
import okhttp3.EventListener
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.WebSocket
import kotlinx.coroutines.withContext
import java.io.File
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.UUID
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
    val ruleEntryCounts: Map<String, Int> = emptyMap(),
    val previewRuleEntryCounts: Map<String, Int> = emptyMap(),
    val defaultRuleEntry: String? = null,
    val previewDefaultRuleEntry: String? = null,
    val selectedRuleEntry: String? = null,
    val nodes: Map<String, ProxyNodeInfo> = emptyMap(),
    val profiles: List<ProfileMeta> = emptyList(),
    val profileStats: Map<String, ProfileStats> = emptyMap(),
    val providerSubscriptions: List<ProviderTrafficInfo> = emptyList(),
    val proxyProviders: List<ProxyProviderInfo> = emptyList(),
    val updatingProviderName: String? = null,
    val activeProfileId: String? = null,
    val stripPrivateDns: Boolean = true,
    val connections: List<ConnectionItem> = emptyList(),
    val traffic: TrafficSample = TrafficSample(0L, 0L),
    val trafficHistory: List<TrafficSample> = emptyList(),
    val totalUpBytes: Long = 0L,
    val totalDownBytes: Long = 0L,
    val trafficStats: TrafficStatsSnapshot = TrafficStatsSnapshot(),
    val bypassedPackages: Set<String> = emptySet(),
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val logs: List<String> = emptyList(),
    val statusMessage: String? = null,
    val isBusy: Boolean = false,
    val isRefreshingProviders: Boolean = false,
    val updatingProfileId: String? = null,
    val testingGroupName: String? = null,
    val testingNodeName: String? = null,
    val testingNodes: Set<String> = emptySet(),
    val connectivityTargets: List<ConnectivityTarget> = MainViewModel.DEFAULT_CONNECTIVITY_TARGETS,
    val connectivityResults: Map<String, Int> = emptyMap(),
    val isCheckingConnectivity: Boolean = false,
    val pinnedGroups: List<String> = emptyList(),
    val autoCheckUpdate: Boolean = true,
    val isCheckingUpdate: Boolean = false,
    val availableUpdate: AppReleaseInfo? = null,
    val showUpdateDialog: Boolean = false,
    val updateDownloadProgress: Int? = null,
    val downloadedUpdateApkPath: String? = null,
    val customRules: List<CustomRule> = emptyList(),
    val rulesDirty: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val storage = SecureStorage(application)
    private val profileRepo = ProfileRepository(application, storage)

    private val trafficLock = Any()
    private val trafficStatsAcc = TrafficStatsAccumulator.deserialize(storage.getString(KEY_TRAFFIC_STATS, ""))
    private var lastTrafficFlushMs = 0L
    private var lastTrafficSnapshotDate: String = TrafficDates.todayString()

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
            connectivityTargets = loadConnectivityTargets(storage),
            trafficStats = currentTrafficStatsSnapshot(),
            selectedRuleEntry = storage.getString(KEY_SELECTED_RULE_ENTRY, "").ifBlank { null },
            autoCheckUpdate = storage.getBoolean(KEY_AUTO_CHECK_UPDATE, true),
            customRules = CustomRule.deserializeList(storage.getString(VergeVpnService.KEY_CUSTOM_RULES, ""))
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
        if (_ui.value.autoCheckUpdate) {
            viewModelScope.launch {
                delay(3000)
                checkForUpdates(manual = false)
            }
        }
        viewModelScope.launch {
            VergeVpnService.state.collect { vpnState ->
                evictProbeConnections()
                _ui.value = _ui.value.copy(vpnState = vpnState)
                if (vpnState is VpnState.Running) {
                    _ui.value = _ui.value.copy(rulesDirty = false)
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
                        ruleEntryCounts = emptyMap(),
                        defaultRuleEntry = null,
                        nodes = emptyMap(),
                        providerSubscriptions = emptyList(),
                        proxyProviders = emptyList(),
                        updatingProviderName = null,
                        testingGroupName = null,
                        testingNodeName = null,
                        testingNodes = emptySet(),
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
            var tick = 0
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
                val current = _ui.value
                if (logs != current.logs || conns != current.connections) {
                    _ui.value = current.copy(logs = logs, connections = conns)
                }

                if (api == null) {
                    tick = 0
                } else {
                    tick++
                    if (tick % 3 == 0 && _ui.value.vpnState is VpnState.Running && _ui.value.testingGroupName == null) {
                        runCatching { fetchMergedProxies(api) }.onSuccess { merged ->
                            if (_ui.value.vpnState is VpnState.Running) {
                                _ui.update { current ->
                                    current.copy(
                                        groups = merged.snapshot.groups,
                                        nodes = merged.snapshot.nodes,
                                        providerSubscriptions = merged.subscriptions,
                                        proxyProviders = merged.providers
                                    )
                                }
                            }
                        }
                    }
                }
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

    private data class MergedRuntimeProxies(
        val snapshot: ProxiesSnapshot,
        val subscriptions: List<ProviderTrafficInfo>,
        val providers: List<ProxyProviderInfo>
    )

    private suspend fun fetchMergedProxies(api: MihomoApiClient): MergedRuntimeProxies {
        val snapshot = api.getProxies()
        val providersSnap = runCatching { api.getProvidersSnapshot() }.getOrNull()
        val withProviders = if (providersSnap != null) {
            MihomoApiClient.mergeNodes(snapshot.nodes, providersSnap.nodes)
        } else {
            snapshot.nodes
        }
        val prevNodes = _ui.value.nodes
        val mergedNodes = withProviders.toMutableMap()
        for ((name, prev) in prevNodes) {
            val fresh = mergedNodes[name]
            if (fresh != null && fresh.delayMs == null && prev.delayMs != null) {
                mergedNodes[name] = fresh.copy(delayMs = prev.delayMs)
            }
        }
        val subs = providersSnap?.subscriptions ?: _ui.value.providerSubscriptions
        val providers = providersSnap?.providers ?: _ui.value.proxyProviders
        return MergedRuntimeProxies(
            snapshot = ProxiesSnapshot(snapshot.groups, mergedNodes),
            subscriptions = subs,
            providers = providers
        )
    }

    fun refreshRuntimeData() {
        val api = VergeVpnService.activeApiClient ?: return
        viewModelScope.launch {
            try {
                val merged = fetchMergedProxies(api)
                val rulesSummary = runCatching { api.getRulesSummary() }
                    .getOrDefault(RulesSummary(_ui.value.ruleEntryCounts, _ui.value.defaultRuleEntry))
                val mode = api.getMode()
                val ver = api.getVersion()
                val trafficSnapshot = currentTrafficStatsSnapshot()
                _ui.update { current ->
                    current.copy(
                        groups = merged.snapshot.groups,
                        ruleEntryCounts = rulesSummary.counts,
                        defaultRuleEntry = rulesSummary.matchProxy,
                        nodes = merged.snapshot.nodes,
                        providerSubscriptions = merged.subscriptions,
                        proxyProviders = merged.providers,
                        mode = mode,
                        coreVersion = ver,
                        trafficStats = trafficSnapshot
                    )
                }
            } catch (e: Exception) {
                setMessage("刷新失败: ${e.message}")
            }
        }
    }

    fun selectRuleEntry(entryName: String) {
        storage.putString(KEY_SELECTED_RULE_ENTRY, entryName)
        _ui.value = _ui.value.copy(selectedRuleEntry = entryName)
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
                val merged = fetchMergedProxies(api)
                _ui.update { current ->
                    current.copy(
                        groups = merged.snapshot.groups,
                        nodes = merged.snapshot.nodes,
                        providerSubscriptions = merged.subscriptions,
                        proxyProviders = merged.providers
                    )
                }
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
                val merged = fetchMergedProxies(api)
                _ui.update { current ->
                    current.copy(
                        groups = merged.snapshot.groups,
                        nodes = merged.snapshot.nodes,
                        providerSubscriptions = merged.subscriptions,
                        proxyProviders = merged.providers
                    )
                }
            } catch (e: Exception) {
                setMessage("取消固定失败: ${e.message}")
            }
        }
    }

    fun testGroupDelay(groupName: String) {
        val api = VergeVpnService.activeApiClient ?: return
        val testedGroup = _ui.value.groups.firstOrNull { it.name == groupName }
        viewModelScope.launch {
            if (testedGroup != null && testedGroup.all.isNotEmpty()) {
                val targets = testedGroup.all.distinct()
                val targetSet = targets.toSet()
                _ui.update {
                    it.copy(
                        isBusy = true,
                        testingGroupName = groupName,
                        testingNodes = it.testingNodes + targetSet
                    )
                }
                try {
                    val semaphore = Semaphore(12)
                    val results = java.util.concurrent.ConcurrentHashMap<String, Int>()
                    coroutineScope {
                        targets.map { nodeName ->
                            async(Dispatchers.IO) {
                                val providerName = _ui.value.nodes[nodeName]?.providerName
                                val rawDelay = semaphore.withPermit {
                                    runCatching { api.testProxyDelay(nodeName, providerName = providerName) }.getOrDefault(-1)
                                }
                                val cleanDelay = if (rawDelay > 0) rawDelay else -1
                                results[nodeName] = cleanDelay
                                _ui.update { current ->
                                    val updatedNodes = current.nodes.toMutableMap()
                                    val existing = updatedNodes[nodeName]
                                    updatedNodes[nodeName] = if (existing != null) {
                                        existing.copy(delayMs = cleanDelay)
                                    } else {
                                        ProxyNodeInfo(name = nodeName, type = "Node", delayMs = cleanDelay)
                                    }
                                    current.copy(
                                        nodes = updatedNodes,
                                        testingNodes = current.testingNodes - nodeName
                                    )
                                }
                            }
                        }.awaitAll()
                    }
                    val merged = runCatching { fetchMergedProxies(api) }.getOrNull()
                    val okCount = results.values.count { it > 0 }
                    _ui.update { current ->
                        val baseNodes = (merged?.snapshot?.nodes ?: current.nodes).toMutableMap()
                        for ((nodeName, d) in results) {
                            val existing = baseNodes[nodeName]
                            baseNodes[nodeName] = if (existing != null) {
                                existing.copy(delayMs = d)
                            } else {
                                ProxyNodeInfo(name = nodeName, type = "Node", delayMs = d)
                            }
                        }
                        current.copy(
                            groups = merged?.snapshot?.groups ?: current.groups,
                            nodes = baseNodes,
                            providerSubscriptions = merged?.subscriptions ?: current.providerSubscriptions,
                            proxyProviders = merged?.providers ?: current.proxyProviders,
                            isBusy = false,
                            testingGroupName = null,
                            testingNodes = current.testingNodes - targetSet
                        )
                    }
                    setMessage("测速完成：$okCount/${targets.size} 可用")
                } catch (e: Exception) {
                    _ui.update {
                        it.copy(
                            isBusy = false,
                            testingGroupName = null,
                            testingNodes = it.testingNodes - targetSet
                        )
                    }
                    setMessage("测速失败: ${e.message}")
                }
                return@launch
            }

            _ui.update { it.copy(isBusy = true, testingGroupName = groupName) }
            try {
                val delayMap = api.testGroupDelay(groupName)
                val merged = fetchMergedProxies(api)
                val mergedNodes = merged.snapshot.nodes.toMutableMap()
                for ((nodeName, delay) in delayMap) {
                    val cleanDelay = if (delay > 0) delay else -1
                    val existing = mergedNodes[nodeName]
                    mergedNodes[nodeName] = if (existing != null) {
                        existing.copy(delayMs = cleanDelay)
                    } else {
                        ProxyNodeInfo(name = nodeName, type = "Node", delayMs = cleanDelay)
                    }
                }
                val okCount = delayMap.values.count { it > 0 }
                _ui.update { current ->
                    current.copy(
                        groups = merged.snapshot.groups,
                        nodes = mergedNodes,
                        providerSubscriptions = merged.subscriptions,
                        proxyProviders = merged.providers,
                        isBusy = false,
                        testingGroupName = null
                    )
                }
                setMessage("测速完成：$okCount/${delayMap.size} 可用")
            } catch (e: Exception) {
                _ui.update { it.copy(isBusy = false, testingGroupName = null) }
                setMessage("测速失败: ${e.message}")
            }
        }
    }

    fun testSingleNodeDelay(nodeName: String, fallbackGroupName: String? = null) {
        val api = VergeVpnService.activeApiClient ?: return
        viewModelScope.launch {
            _ui.update {
                it.copy(
                    testingNodeName = nodeName,
                    testingNodes = it.testingNodes + nodeName
                )
            }
            try {
                val providerName = _ui.value.nodes[nodeName]?.providerName
                var delay = api.testProxyDelay(nodeName, providerName = providerName)
                val groupResults = if (delay <= 0 && !fallbackGroupName.isNullOrBlank()) {
                    val delayMap = runCatching { api.testGroupDelay(fallbackGroupName) }.getOrNull()
                    if (!delayMap.isNullOrEmpty()) {
                        delay = delayMap[nodeName]?.takeIf { it > 0 } ?: -1
                    }
                    delayMap
                } else {
                    null
                }
                _ui.update { current ->
                    val updatedNodes = current.nodes.toMutableMap()
                    if (!groupResults.isNullOrEmpty()) {
                        for ((name, d) in groupResults) {
                            if (d > 0) {
                                val existingItem = updatedNodes[name]
                                updatedNodes[name] = if (existingItem != null) {
                                    existingItem.copy(delayMs = d)
                                } else {
                                    ProxyNodeInfo(name = name, type = "Node", delayMs = d)
                                }
                            }
                        }
                    }
                    val existing = updatedNodes[nodeName]
                    updatedNodes[nodeName] = if (existing != null) {
                        existing.copy(delayMs = delay)
                    } else {
                        ProxyNodeInfo(name = nodeName, type = "Node", delayMs = delay)
                    }
                    current.copy(
                        nodes = updatedNodes,
                        testingNodeName = if (current.testingNodeName == nodeName) null else current.testingNodeName,
                        testingNodes = current.testingNodes - nodeName
                    )
                }
            } catch (_: Exception) {
                _ui.update { current ->
                    current.copy(
                        testingNodeName = if (current.testingNodeName == nodeName) null else current.testingNodeName,
                        testingNodes = current.testingNodes - nodeName
                    )
                }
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
            _ui.update { it.copy(isBusy = true, isRefreshingProviders = true) }
            try {
                val (p, r) = api.updateAllProviders()
                val merged = fetchMergedProxies(api)
                _ui.update { current ->
                    current.copy(
                        groups = merged.snapshot.groups,
                        nodes = merged.snapshot.nodes,
                        providerSubscriptions = merged.subscriptions,
                        proxyProviders = merged.providers,
                        isBusy = false,
                        isRefreshingProviders = false
                    )
                }
                setMessage("已更新 $p 个代理集、$r 个规则集")
            } catch (e: Exception) {
                _ui.update { it.copy(isBusy = false, isRefreshingProviders = false) }
                setMessage("更新失败: ${e.message}")
            }
        }
    }

    fun updateSingleProvider(providerName: String) {
        val api = VergeVpnService.activeApiClient ?: return
        viewModelScope.launch {
            _ui.update { it.copy(updatingProviderName = providerName) }
            try {
                api.updateProxyProvider(providerName)
                val merged = fetchMergedProxies(api)
                _ui.update { current ->
                    current.copy(
                        groups = merged.snapshot.groups,
                        nodes = merged.snapshot.nodes,
                        providerSubscriptions = merged.subscriptions,
                        proxyProviders = merged.providers,
                        updatingProviderName = null
                    )
                }
                setMessage("已更新代理集合：$providerName")
            } catch (e: Exception) {
                _ui.update { it.copy(updatingProviderName = null) }
                setMessage("更新 $providerName 失败: ${e.message}")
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
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { proxyProbeClient.connectionPool.evictAll() }
            runCatching { directProbeClient.connectionPool.evictAll() }
        }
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

    fun setAutoCheckUpdate(enabled: Boolean) {
        storage.putBoolean(KEY_AUTO_CHECK_UPDATE, enabled)
        _ui.value = _ui.value.copy(autoCheckUpdate = enabled)
    }

    fun saveCustomRule(
        existingId: String?,
        type: String,
        payload: String,
        target: String,
        enabled: Boolean,
        noResolve: Boolean
    ): Result<Unit> {
        val err = CustomRule.validate(type, payload, target)
        if (err != null) return Result.failure(IllegalArgumentException(err))
        val cleanType = type.trim()
        val cleanPayload = payload.trim()
        val cleanTarget = target.trim()
        val cleanNoResolve = noResolve && cleanType in CustomRule.IP_TYPES
        val current = _ui.value.customRules
        val next = if (existingId == null) {
            val newRule = CustomRule(
                id = UUID.randomUUID().toString().take(8),
                type = cleanType,
                payload = cleanPayload,
                target = cleanTarget,
                enabled = enabled,
                noResolve = cleanNoResolve
            )
            listOf(newRule) + current
        } else {
            current.map { r ->
                if (r.id == existingId) {
                    r.copy(
                        type = cleanType,
                        payload = cleanPayload,
                        target = cleanTarget,
                        enabled = enabled,
                        noResolve = cleanNoResolve
                    )
                } else r
            }
        }
        val previewSummary = computePreviewRulesSummary(_ui.value.activeProfileId, next)
        storage.putString(VergeVpnService.KEY_CUSTOM_RULES, CustomRule.serializeList(next))
        _ui.value = _ui.value.copy(
            customRules = next,
            previewRuleEntryCounts = previewSummary.counts,
            previewDefaultRuleEntry = previewSummary.matchProxy,
            rulesDirty = _ui.value.vpnState is VpnState.Running
        )
        return Result.success(Unit)
    }

    fun toggleCustomRule(id: String, enabled: Boolean) {
        val next = _ui.value.customRules.map { r ->
            if (r.id == id) r.copy(enabled = enabled) else r
        }
        val previewSummary = computePreviewRulesSummary(_ui.value.activeProfileId, next)
        storage.putString(VergeVpnService.KEY_CUSTOM_RULES, CustomRule.serializeList(next))
        _ui.value = _ui.value.copy(
            customRules = next,
            previewRuleEntryCounts = previewSummary.counts,
            previewDefaultRuleEntry = previewSummary.matchProxy,
            rulesDirty = _ui.value.vpnState is VpnState.Running
        )
    }

    fun deleteCustomRule(id: String) {
        val next = _ui.value.customRules.filterNot { it.id == id }
        val previewSummary = computePreviewRulesSummary(_ui.value.activeProfileId, next)
        storage.putString(VergeVpnService.KEY_CUSTOM_RULES, CustomRule.serializeList(next))
        _ui.value = _ui.value.copy(
            customRules = next,
            previewRuleEntryCounts = previewSummary.counts,
            previewDefaultRuleEntry = previewSummary.matchProxy,
            rulesDirty = _ui.value.vpnState is VpnState.Running
        )
    }

    fun checkForUpdates(manual: Boolean) {
        if (_ui.value.isCheckingUpdate) return
        _ui.value = _ui.value.copy(isCheckingUpdate = true)
        viewModelScope.launch {
            try {
                val release = AppUpdater.fetchLatestRelease()
                val hasNewer = AppUpdater.isNewerVersion(release.versionName, BuildConfig.VERSION_NAME)
                if (hasNewer) {
                    _ui.value = _ui.value.copy(
                        isCheckingUpdate = false,
                        availableUpdate = release,
                        showUpdateDialog = true
                    )
                } else {
                    _ui.value = _ui.value.copy(
                        isCheckingUpdate = false,
                        availableUpdate = null
                    )
                    if (manual) {
                        setMessage("当前已是最新版本 (v${BuildConfig.VERSION_NAME})")
                    }
                }
            } catch (e: Exception) {
                _ui.value = _ui.value.copy(isCheckingUpdate = false)
                if (manual) {
                    setMessage("检查更新失败: ${e.message}")
                }
            }
        }
    }

    fun openUpdateDialog() {
        if (_ui.value.availableUpdate != null) {
            _ui.value = _ui.value.copy(showUpdateDialog = true)
        }
    }

    fun dismissUpdateDialog() {
        _ui.value = _ui.value.copy(showUpdateDialog = false)
    }

    fun downloadAndPrepareUpdate(onReadyToInstall: (File) -> Unit) {
        val release = _ui.value.availableUpdate ?: return
        if (_ui.value.updateDownloadProgress != null) return

        val cachedPath = _ui.value.downloadedUpdateApkPath
        val expectedName = (release.apkFileName ?: "VergeMobile-${release.tagName}.apk")
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
        val cachedFile = cachedPath?.let { File(it) }
        if (cachedFile != null && cachedFile.exists() && cachedFile.length() > 0L &&
            (cachedFile.name == expectedName || cachedFile.name.contains(release.tagName, ignoreCase = true))
        ) {
            _ui.value = _ui.value.copy(showUpdateDialog = false)
            viewModelScope.launch {
                if (_ui.value.vpnState is VpnState.Running) {
                    stopVpn()
                    delay(400)
                }
                withContext(Dispatchers.Main) {
                    onReadyToInstall(cachedFile)
                }
            }
            return
        }

        _ui.value = _ui.value.copy(updateDownloadProgress = 0)
        viewModelScope.launch {
            try {
                val apkFile = AppUpdater.downloadApk(getApplication(), release) { progress ->
                    _ui.value = _ui.value.copy(updateDownloadProgress = progress)
                }
                _ui.value = _ui.value.copy(
                    updateDownloadProgress = null,
                    downloadedUpdateApkPath = apkFile.absolutePath,
                    showUpdateDialog = false
                )
                if (_ui.value.vpnState is VpnState.Running) {
                    stopVpn()
                    delay(400)
                }
                withContext(Dispatchers.Main) {
                    onReadyToInstall(apkFile)
                }
            } catch (e: Exception) {
                _ui.value = _ui.value.copy(updateDownloadProgress = null)
                setMessage("下载更新失败: ${e.message}")
            }
        }
    }

    fun clearMessage() {
        _ui.value = _ui.value.copy(statusMessage = null)
    }

    fun resetTrafficStats() {
        val now = System.currentTimeMillis()
        val today = TrafficDates.todayString(now)
        val recent = TrafficDates.last7Days(now)
        val snapshot = synchronized(trafficLock) {
            trafficStatsAcc.reset()
            storage.putString(KEY_TRAFFIC_STATS, trafficStatsAcc.serialize())
            lastTrafficFlushMs = now
            lastTrafficSnapshotDate = today
            trafficStatsAcc.snapshot(
                todayDate = today,
                recentDates = recent
            )
        }
        _ui.update { current ->
            current.copy(
                trafficStats = snapshot,
                totalUpBytes = 0L,
                totalDownBytes = 0L
            )
        }
        setMessage("已清零流量统计")
    }

    private fun currentTrafficStatsSnapshot(): TrafficStatsSnapshot {
        val now = System.currentTimeMillis()
        val today = TrafficDates.todayString(now)
        val recent = TrafficDates.last7Days(now)
        return synchronized(trafficLock) {
            lastTrafficSnapshotDate = today
            trafficStatsAcc.snapshot(todayDate = today, recentDates = recent)
        }
    }

    private fun flushTrafficStats() {
        synchronized(trafficLock) {
            storage.putString(KEY_TRAFFIC_STATS, trafficStatsAcc.serialize())
            lastTrafficFlushMs = System.currentTimeMillis()
        }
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
        val activeYaml = activeId?.let { profileRepo.readProfileYaml(it) }
        val preview = activeYaml?.let { yaml ->
            ConfigSanitizer.extractPreviewGroups(yaml).map { (name, pair) ->
                ProxyGroupInfo(
                    name = name,
                    type = pair.first,
                    now = pair.second.firstOrNull().orEmpty(),
                    fixed = null,
                    all = pair.second
                )
            }
        } ?: emptyList()
        val previewSummary = activeYaml?.let { yaml ->
            ConfigSanitizer.extractRulesSummary(yaml, _ui.value.customRules)
        } ?: RulesSummary(emptyMap(), null)
        _ui.value = _ui.value.copy(
            profiles = allProfiles,
            profileStats = statsMap,
            activeProfileId = activeId,
            previewGroups = preview,
            previewRuleEntryCounts = previewSummary.counts,
            previewDefaultRuleEntry = previewSummary.matchProxy
        )
    }

    private fun computePreviewRulesSummary(
        activeId: String?,
        customRules: List<CustomRule>
    ): RulesSummary {
        val yaml = activeId?.let { profileRepo.readProfileYaml(it) } ?: return RulesSummary(emptyMap(), null)
        return ConfigSanitizer.extractRulesSummary(yaml, customRules)
    }

    private fun setMessage(msg: String) {
        _ui.value = _ui.value.copy(statusMessage = msg)
    }

    private fun attachTrafficSocket() {
        detachTrafficSocket()
        trafficSocket = VergeVpnService.activeApiClient?.openTrafficWebSocket { sample ->
            val now = System.currentTimeMillis()
            val today = TrafficDates.todayString(now)
            val hasDelta = sample.upBytesPerSec > 0L || sample.downBytesPerSec > 0L
            val statsSnapshot = synchronized(trafficLock) {
                val dateChanged = today != lastTrafficSnapshotDate
                if (hasDelta || dateChanged) {
                    if (hasDelta) {
                        trafficStatsAcc.addSample(today, sample.upBytesPerSec, sample.downBytesPerSec)
                        if (now - lastTrafficFlushMs >= 10_000L) {
                            storage.putString(KEY_TRAFFIC_STATS, trafficStatsAcc.serialize())
                            lastTrafficFlushMs = now
                        }
                    }
                    lastTrafficSnapshotDate = today
                    trafficStatsAcc.snapshot(
                        todayDate = today,
                        recentDates = TrafficDates.last7Days(now)
                    )
                } else {
                    null
                }
            }
            _ui.update { current ->
                current.copy(
                    traffic = sample,
                    trafficHistory = (current.trafficHistory + sample).takeLast(30),
                    totalUpBytes = current.totalUpBytes + sample.upBytesPerSec,
                    totalDownBytes = current.totalDownBytes + sample.downBytesPerSec,
                    trafficStats = statsSnapshot ?: current.trafficStats
                )
            }
        }
    }

    private fun detachTrafficSocket() {
        flushTrafficStats()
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
        private const val KEY_TRAFFIC_STATS = "traffic_stats_v1"
        private const val KEY_SELECTED_RULE_ENTRY = "selected_rule_entry"
        private const val KEY_AUTO_CHECK_UPDATE = "auto_check_update"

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
