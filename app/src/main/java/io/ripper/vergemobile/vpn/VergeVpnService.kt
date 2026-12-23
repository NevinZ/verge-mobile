package io.ripper.vergemobile.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import io.ripper.vergemobile.MainActivity
import io.ripper.vergemobile.R
import io.ripper.vergemobile.api.MihomoApiClient
import io.ripper.vergemobile.core.ConfigSanitizer
import io.ripper.vergemobile.core.CustomRule
import io.ripper.vergemobile.core.ProfileRepository
import io.ripper.vergemobile.core.SanitizeOptions
import io.ripper.vergemobile.core.SecureStorage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.security.SecureRandom

sealed interface VpnState {
    data object Stopped : VpnState
    data object Starting : VpnState
    data class Running(
        val apiPort: Int,
        val secret: String,
        val profileName: String,
        val connectedSinceEpochMs: Long = System.currentTimeMillis()
    ) : VpnState
    data class Error(val message: String) : VpnState
}

class VergeVpnService : VpnService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var processManager: MihomoProcessManager
    private var tunInterface: ParcelFileDescriptor? = null

    override fun onCreate() {
        super.onCreate()
        processManager = MihomoProcessManager(this)
        activeProcessManager = processManager
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopVpnInternal()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START, null -> {
                startForegroundCompat("VergeMobile 正在启动...")
                serviceScope.launch {
                    startVpnInternal()
                }
                return START_STICKY
            }
            else -> return START_NOT_STICKY
        }
    }

    override fun onRevoke() {
        stopVpnInternal()
        stopSelf()
        super.onRevoke()
    }

    override fun onDestroy() {
        stopVpnInternal()
        serviceScope.cancel()
        super.onDestroy()
    }

    private suspend fun startVpnInternal() {
        if (_state.value is VpnState.Running || _state.value is VpnState.Starting) {
            return
        }
        _state.value = VpnState.Starting
        try {
            val storage = SecureStorage(this)
            val repo = ProfileRepository(this, storage)
            val activeId = repo.getActiveProfileId()
                ?: throw IllegalStateException("请先导入或选择一个配置文件")
            val activeMeta = repo.listProfiles().firstOrNull { it.id == activeId }
                ?: throw IllegalStateException("当前配置不存在")
            val rawYaml = repo.readProfileYaml(activeId)
                ?: throw IllegalStateException("无法读取配置文件")

            val stripPrivateDns = storage.getBoolean(KEY_STRIP_PRIVATE_DNS, true)
            val customRules = CustomRule.deserializeList(storage.getString(KEY_CUSTOM_RULES, ""))
                .filter { it.enabled }
                .map { it.toMihomoRuleString() }
            val sessionSecret = generateRandomSecretHex()

            val sanitizedYaml = ConfigSanitizer.sanitize(
                rawYaml = rawYaml,
                options = SanitizeOptions(
                    apiPort = API_PORT,
                    proxyPort = PROXY_PORT,
                    dnsPort = DNS_PORT,
                    sessionSecret = sessionSecret,
                    stripPrivateDns = stripPrivateDns,
                    convertAutoGroupsToSelect = false,
                    prependRules = customRules
                )
            )

            val apiClient = processManager.start(
                runtimeYaml = sanitizedYaml,
                apiPort = API_PORT,
                secret = sessionSecret
            )

            val builder = Builder()
                .setSession("VergeMobile")
                .setMtu(MTU)
                .addAddress("198.18.0.1", 30)
                .addRoute("0.0.0.0", 0)
                .addDnsServer("198.18.0.2")
                .addDisallowedApplication(packageName)

            val bypassed = storage.getString(KEY_BYPASSED_PACKAGES, "")
                .split(',')
                .map { it.trim() }
                .filter { it.isNotEmpty() && it != packageName }
            for (pkg in bypassed) {
                runCatching { builder.addDisallowedApplication(pkg) }
            }

            val pfd = builder.establish()
                ?: throw IllegalStateException("系统拒绝创建 VPN 虚拟网卡")
            tunInterface = pfd

            TunBridge.start(
                workDir = processManager.workDir,
                tunFd = pfd.fd,
                socksPort = PROXY_PORT,
                mtu = MTU
            )

            activeApiClient = apiClient
            _state.value = VpnState.Running(
                apiPort = API_PORT,
                secret = sessionSecret,
                profileName = activeMeta.name
            )
            startForegroundCompat("运行中 · ${activeMeta.name}")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            stopVpnInternal()
            _state.value = VpnState.Error(e.message ?: "启动失败")
        }
    }

    private fun stopVpnInternal() {
        try {
            TunBridge.stop()
        } catch (_: Throwable) {
        }
        try {
            tunInterface?.close()
        } catch (_: Exception) {
        }
        tunInterface = null
        processManager.stop()
        activeApiClient = null
        if (_state.value !is VpnState.Error) {
            _state.value = VpnState.Stopped
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                "VergeMobile VPN 服务",
                NotificationManager.IMPORTANCE_LOW
            )
            nm.createNotificationChannel(channel)
        }
    }

    private fun startForegroundCompat(contentText: String) {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, VergeVpnService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        val notification = builder
            .setContentTitle("VergeMobile")
            .setContentText(contentText)
            .setSmallIcon(R.drawable.ic_vpn_notification)
            .setContentIntent(openIntent)
            .addAction(Notification.Action.Builder(null, "停止", stopIntent).build())
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun generateRandomSecretHex(): String {
        val bytes = ByteArray(24)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val ACTION_START = "io.ripper.vergemobile.START_VPN"
        const val ACTION_STOP = "io.ripper.vergemobile.STOP_VPN"
        const val KEY_STRIP_PRIVATE_DNS = "strip_private_dns"
        const val KEY_BYPASSED_PACKAGES = "bypassed_packages"
        const val KEY_CUSTOM_RULES = "custom_rules"

        private const val API_PORT = 19097
        private const val PROXY_PORT = 7890
        private const val DNS_PORT = 1053
        private const val MTU = 1500
        private const val CHANNEL_ID = "verge_vpn_channel"
        private const val NOTIFICATION_ID = 1001

        private val _state = MutableStateFlow<VpnState>(VpnState.Stopped)
        val state: StateFlow<VpnState> = _state.asStateFlow()

        @Volatile
        var activeApiClient: MihomoApiClient? = null
            private set

        @Volatile
        var activeProcessManager: MihomoProcessManager? = null
            private set
    }
}
