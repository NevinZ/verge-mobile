package io.ripper.vergemobile.api

import io.ripper.vergemobile.core.SubscriptionInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.OffsetDateTime
import java.util.concurrent.TimeUnit

data class ProxyGroupInfo(
    val name: String,
    val type: String,
    val now: String,
    val fixed: String?,
    val all: List<String>,
    val icon: String? = null
) {
    val isManualOrPinnable: Boolean
        get() = type == "Selector" || type == "URLTest" || type == "Fallback"
}

data class ProxyNodeInfo(
    val name: String,
    val type: String,
    val delayMs: Int? = null,
    val udp: Boolean = false,
    val xudp: Boolean = false,
    val providerName: String? = null
)

data class ProxiesSnapshot(
    val groups: List<ProxyGroupInfo>,
    val nodes: Map<String, ProxyNodeInfo>
)

data class TrafficSample(
    val upBytesPerSec: Long,
    val downBytesPerSec: Long
)

data class ConnectionItem(
    val id: String,
    val host: String,
    val network: String,
    val rule: String,
    val chains: List<String>,
    val uploadBytes: Long,
    val downloadBytes: Long
)

data class ProviderTrafficInfo(
    val name: String,
    val nodeCount: Int,
    val subscription: SubscriptionInfo
)

data class RulesSummary(
    val counts: Map<String, Int>,
    val matchProxy: String? = null
)

data class ProxyProviderInfo(
    val name: String,
    val vehicleType: String,
    val nodeCount: Int,
    val updatedAtEpochMs: Long?,
    val subscription: SubscriptionInfo?
)

data class ProvidersSnapshot(
    val subscriptions: List<ProviderTrafficInfo>,
    val nodes: Map<String, ProxyNodeInfo>,
    val providers: List<ProxyProviderInfo> = emptyList()
)

class MihomoApiClient(
    private val port: Int,
    private val secret: String
) {
    private val baseUrl = "http://127.0.0.1:$port"
    private val wsBaseUrl = "ws://127.0.0.1:$port"
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .build()

    private fun authRequest(path: String): Request.Builder {
        return Request.Builder()
            .url("$baseUrl$path")
            .header("Authorization", "Bearer $secret")
    }

    private fun authRequest(url: HttpUrl): Request.Builder {
        return Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $secret")
    }

    private fun buildApiUrl(
        vararg pathSegments: String,
        queryParams: Map<String, String> = emptyMap()
    ): HttpUrl {
        val builder = baseUrl.toHttpUrl().newBuilder()
        for (segment in pathSegments) {
            builder.addPathSegment(segment)
        }
        for ((k, v) in queryParams) {
            builder.addQueryParameter(k, v)
        }
        return builder.build()
    }

    suspend fun getVersion(): String = withContext(Dispatchers.IO) {
        client.newCall(authRequest("/version").get().build()).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            val body = resp.body?.string().orEmpty()
            JSONObject(body).optString("version", "unknown")
        }
    }

    suspend fun getMode(): String = withContext(Dispatchers.IO) {
        client.newCall(authRequest("/configs").get().build()).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            val body = resp.body?.string().orEmpty()
            JSONObject(body).optString("mode", "rule")
        }
    }

    suspend fun getRulesSummary(): RulesSummary = withContext(Dispatchers.IO) {
        client.newCall(authRequest("/rules").get().build()).execute().use { resp ->
            if (!resp.isSuccessful) return@use RulesSummary(emptyMap(), null)
            parseRulesSummary(resp.body?.string().orEmpty())
        }
    }

    suspend fun getRuleProxyCounts(): Map<String, Int> = getRulesSummary().counts

    suspend fun patchMode(mode: String) = withContext(Dispatchers.IO) {
        val payload = JSONObject().put("mode", mode).toString().toRequestBody(jsonMediaType)
        client.newCall(authRequest("/configs").patch(payload).build()).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("Failed to switch mode: HTTP ${resp.code}")
        }
    }

    suspend fun getProxies(): ProxiesSnapshot = withContext(Dispatchers.IO) {
        client.newCall(authRequest("/proxies").get().build()).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            parseProxiesSnapshot(resp.body?.string().orEmpty())
        }
    }

    suspend fun selectProxy(groupName: String, proxyName: String) = withContext(Dispatchers.IO) {
        val url = buildApiUrl("proxies", groupName)
        val payload = JSONObject().put("name", proxyName).toString().toRequestBody(jsonMediaType)
        client.newCall(authRequest(url).put(payload).build()).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("Failed to select '$proxyName' in '$groupName': HTTP ${resp.code}")
            }
        }
    }

    suspend fun unfixProxy(groupName: String) = withContext(Dispatchers.IO) {
        val url = buildApiUrl("proxies", groupName)
        client.newCall(authRequest(url).delete().build()).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("Failed to unfix '$groupName': HTTP ${resp.code}")
            }
        }
    }

    suspend fun testProxyDelay(
        proxyName: String,
        testUrl: String = DEFAULT_DELAY_TEST_URL,
        timeoutMs: Int = 5000,
        providerName: String? = null
    ): Int = withContext(Dispatchers.IO) {
        if (!providerName.isNullOrBlank()) {
            val (primaryCode, primaryDelay) = executeProviderProxyDelay(providerName, proxyName, testUrl, timeoutMs)
            if (primaryDelay > 0) return@withContext primaryDelay
            if (primaryCode == 404) {
                val (directCode, directDelay) = executeProxyDelay(proxyName, testUrl, timeoutMs)
                if (directDelay > 0) return@withContext directDelay
                if (directCode != 404 && testUrl != FALLBACK_DELAY_TEST_URL) {
                    val (_, fallbackDirect) = executeProxyDelay(proxyName, FALLBACK_DELAY_TEST_URL, 5000)
                    if (fallbackDirect > 0) return@withContext fallbackDirect
                }
                return@withContext -1
            }
            if (testUrl != FALLBACK_DELAY_TEST_URL) {
                val (_, fallbackDelay) = executeProviderProxyDelay(providerName, proxyName, FALLBACK_DELAY_TEST_URL, 5000)
                if (fallbackDelay > 0) return@withContext fallbackDelay
            }
            return@withContext -1
        }

        val (primaryCode, primaryDelay) = executeProxyDelay(proxyName, testUrl, timeoutMs)
        if (primaryDelay > 0) return@withContext primaryDelay
        if (primaryCode != 404 && testUrl != FALLBACK_DELAY_TEST_URL) {
            val (_, fallbackDelay) = executeProxyDelay(proxyName, FALLBACK_DELAY_TEST_URL, 5000)
            if (fallbackDelay > 0) return@withContext fallbackDelay
        }
        -1
    }

    private fun executeProviderProxyDelay(
        providerName: String,
        proxyName: String,
        testUrl: String,
        timeoutMs: Int
    ): Pair<Int, Int> {
        val url = buildApiUrl(
            "providers",
            "proxies",
            providerName,
            proxyName,
            "healthcheck",
            queryParams = mapOf("url" to testUrl, "timeout" to timeoutMs.toString())
        )
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $secret")
            .get()
            .build()
        return try {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return resp.code to -1
                val obj = JSONObject(resp.body?.string().orEmpty())
                val d = obj.optInt("delay", -1)
                resp.code to if (d > 0) d else -1
            }
        } catch (_: Exception) {
            0 to -1
        }
    }

    private fun executeProxyDelay(
        proxyName: String,
        testUrl: String,
        timeoutMs: Int
    ): Pair<Int, Int> {
        val url = buildApiUrl(
            "proxies",
            proxyName,
            "delay",
            queryParams = mapOf("url" to testUrl, "timeout" to timeoutMs.toString())
        )
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $secret")
            .get()
            .build()
        return try {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return resp.code to -1
                val obj = JSONObject(resp.body?.string().orEmpty())
                val d = obj.optInt("delay", -1)
                resp.code to if (d > 0) d else -1
            }
        } catch (_: Exception) {
            0 to -1
        }
    }

    suspend fun testGroupDelay(
        groupName: String,
        testUrl: String = DEFAULT_DELAY_TEST_URL,
        timeoutMs: Int = 5000
    ): Map<String, Int> = withContext(Dispatchers.IO) {
        val groupClient = client.newBuilder()
            .readTimeout(45, TimeUnit.SECONDS)
            .build()
        val (primaryCode, primaryMap) = executeGroupDelay(groupClient, groupName, testUrl, timeoutMs)
        if (primaryMap.isNotEmpty() && primaryMap.values.any { it > 0 }) {
            return@withContext primaryMap
        }
        if (primaryCode != 404 && testUrl != FALLBACK_DELAY_TEST_URL &&
            (primaryMap.isEmpty() || primaryCode >= 500 || primaryCode == 0)
        ) {
            val (fallbackCode, fallbackMap) = executeGroupDelay(groupClient, groupName, FALLBACK_DELAY_TEST_URL, 5000)
            if (fallbackMap.isNotEmpty()) {
                return@withContext fallbackMap
            }
            if (fallbackCode !in 200..299 && fallbackCode != 0 && primaryCode !in 200..299) {
                throw IllegalStateException("测速接口返回 HTTP $fallbackCode")
            }
        } else if (primaryCode !in 200..299) {
            val msg = if (primaryCode == 0) "测速请求超时" else "测速接口返回 HTTP $primaryCode"
            throw IllegalStateException(msg)
        }
        primaryMap
    }

    private fun executeGroupDelay(
        groupClient: OkHttpClient,
        groupName: String,
        testUrl: String,
        timeoutMs: Int
    ): Pair<Int, Map<String, Int>> {
        val url = buildApiUrl(
            "group",
            groupName,
            "delay",
            queryParams = mapOf("url" to testUrl, "timeout" to timeoutMs.toString())
        )
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $secret")
            .get()
            .build()
        return try {
            groupClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return resp.code to emptyMap()
                }
                val obj = JSONObject(resp.body?.string().orEmpty())
                val out = linkedMapOf<String, Int>()
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    out[k] = obj.optInt(k, -1)
                }
                resp.code to out
            }
        } catch (_: Exception) {
            0 to emptyMap()
        }
    }

    suspend fun getConnections(): List<ConnectionItem> = withContext(Dispatchers.IO) {
        client.newCall(authRequest("/connections").get().build()).execute().use { resp ->
            if (!resp.isSuccessful) return@use emptyList()
            val root = JSONObject(resp.body?.string().orEmpty())
            val arr = root.optJSONArray("connections") ?: JSONArray()
            val list = ArrayList<ConnectionItem>(arr.length())
            for (i in 0 until arr.length()) {
                val item = arr.getJSONObject(i)
                val meta = item.optJSONObject("metadata") ?: JSONObject()
                val host = meta.optString("host").ifBlank { meta.optString("destinationIP", "unknown") }
                val port = meta.optString("destinationPort")
                val chainsArr = item.optJSONArray("chains") ?: JSONArray()
                val chains = (0 until chainsArr.length()).map { chainsArr.optString(it) }
                list.add(
                    ConnectionItem(
                        id = item.optString("id"),
                        host = if (port.isNotBlank()) "$host:$port" else host,
                        network = meta.optString("network", "tcp"),
                        rule = item.optString("rule", ""),
                        chains = chains,
                        uploadBytes = item.optLong("upload", 0L),
                        downloadBytes = item.optLong("download", 0L)
                    )
                )
            }
            list
        }
    }

    suspend fun closeConnection(id: String) = withContext(Dispatchers.IO) {
        client.newCall(authRequest(buildApiUrl("connections", id)).delete().build()).execute().close()
    }

    suspend fun closeAllConnections() = withContext(Dispatchers.IO) {
        client.newCall(authRequest("/connections").delete().build()).execute().close()
    }

    suspend fun getProvidersSnapshot(): ProvidersSnapshot = withContext(Dispatchers.IO) {
        client.newCall(authRequest("/providers/proxies").get().build()).execute().use { resp ->
            if (!resp.isSuccessful) return@use ProvidersSnapshot(emptyList(), emptyMap(), emptyList())
            val body = resp.body?.string().orEmpty()
            ProvidersSnapshot(
                subscriptions = parseProviderSubscriptions(body),
                nodes = parseProviderNodes(body),
                providers = parseProxyProviders(body)
            )
        }
    }

    suspend fun getProviderSubscriptions(): List<ProviderTrafficInfo> = getProvidersSnapshot().subscriptions

    suspend fun updateProxyProvider(providerName: String) = withContext(Dispatchers.IO) {
        val req = authRequest(buildApiUrl("providers", "proxies", providerName))
            .put("".toRequestBody(null))
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("HTTP ${resp.code}")
            }
        }
    }

    suspend fun updateAllProviders(): Pair<Int, Int> = withContext(Dispatchers.IO) {
        var proxyUpdated = 0
        var ruleUpdated = 0
        client.newCall(authRequest("/providers/proxies").get().build()).execute().use { resp ->
            if (resp.isSuccessful) {
                val providers = JSONObject(resp.body?.string().orEmpty()).optJSONObject("providers")
                providers?.keys()?.forEach { name ->
                    val vehicle = providers.optJSONObject(name)?.optString("vehicleType", "")?.trim().orEmpty()
                    val isExternalProvider = name != "default" &&
                        (vehicle.equals("HTTP", ignoreCase = true) || vehicle.equals("File", ignoreCase = true))
                    if (isExternalProvider) {
                        client.newCall(
                            authRequest(buildApiUrl("providers", "proxies", name))
                                .put("".toRequestBody(null))
                                .build()
                        ).execute().close()
                        proxyUpdated++
                    }
                }
            }
        }
        client.newCall(authRequest("/providers/rules").get().build()).execute().use { resp ->
            if (resp.isSuccessful) {
                val providers = JSONObject(resp.body?.string().orEmpty()).optJSONObject("providers")
                providers?.keys()?.forEach { name ->
                    client.newCall(
                        authRequest(buildApiUrl("providers", "rules", name))
                            .put("".toRequestBody(null))
                            .build()
                    ).execute().close()
                    ruleUpdated++
                }
            }
        }
        proxyUpdated to ruleUpdated
    }

    fun openTrafficWebSocket(onSample: (TrafficSample) -> Unit): WebSocket {
        val req = Request.Builder()
            .url("$wsBaseUrl/traffic")
            .header("Authorization", "Bearer $secret")
            .build()
        return client.newWebSocket(req, object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val obj = JSONObject(text)
                    onSample(
                        TrafficSample(
                            upBytesPerSec = obj.optLong("up", 0L),
                            downBytesPerSec = obj.optLong("down", 0L)
                        )
                    )
                } catch (_: Exception) {
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            }
        })
    }

    companion object {
        const val DEFAULT_DELAY_TEST_URL = "https://cp.cloudflare.com/generate_204"
        const val FALLBACK_DELAY_TEST_URL = "http://www.gstatic.com/generate_204"
        private val GROUP_TYPES = setOf("Selector", "URLTest", "Fallback", "LoadBalance")

        fun parseRulesSummary(jsonBody: String): RulesSummary {
            val root = try {
                JSONObject(jsonBody)
            } catch (_: Exception) {
                return RulesSummary(emptyMap(), null)
            }
            val rules = root.optJSONArray("rules") ?: return RulesSummary(emptyMap(), null)
            val counts = linkedMapOf<String, Int>()
            var matchProxy: String? = null
            for (i in 0 until rules.length()) {
                val obj = rules.optJSONObject(i) ?: continue
                val proxy = obj.optString("proxy").trim()
                if (proxy.isNotEmpty()) {
                    counts[proxy] = (counts[proxy] ?: 0) + 1
                    if (obj.optString("type").equals("Match", ignoreCase = true)) {
                        matchProxy = proxy
                    }
                }
            }
            return RulesSummary(counts = counts, matchProxy = matchProxy)
        }

        fun parseRuleProxyCounts(jsonBody: String): Map<String, Int> =
            parseRulesSummary(jsonBody).counts

        fun parseIsoTimestampMs(raw: String?): Long? {
            if (raw.isNullOrBlank()) return null
            val trimmed = raw.trim()
            if (trimmed.startsWith("0001-01-01")) return null
            return runCatching { OffsetDateTime.parse(trimmed).toInstant().toEpochMilli() }
                .recoverCatching { Instant.parse(trimmed).toEpochMilli() }
                .getOrNull()
        }

        fun parseProxyProviders(jsonBody: String): List<ProxyProviderInfo> {
            val root = try {
                JSONObject(jsonBody)
            } catch (_: Exception) {
                return emptyList()
            }
            val providers = root.optJSONObject("providers") ?: return emptyList()
            val result = mutableListOf<ProxyProviderInfo>()
            val keys = providers.keys()
            while (keys.hasNext()) {
                val name = keys.next()
                if (name == "default") continue
                val obj = providers.optJSONObject(name) ?: continue
                val vehicleRaw = obj.optString("vehicleType", "").trim()
                if (!vehicleRaw.equals("HTTP", ignoreCase = true) &&
                    !vehicleRaw.equals("File", ignoreCase = true)
                ) continue
                val vehicleType = vehicleRaw.uppercase()
                val nodeCount = obj.optJSONArray("proxies")?.length() ?: 0
                val updatedAtMs = parseIsoTimestampMs(obj.optString("updatedAt", ""))
                val subObj = obj.optJSONObject("subscriptionInfo")
                val subscription = if (subObj != null) {
                    val upload = subObj.optLong("Upload", subObj.optLong("upload", 0L))
                    val download = subObj.optLong("Download", subObj.optLong("download", 0L))
                    val total = subObj.optLong("Total", subObj.optLong("total", 0L))
                    val expire = subObj.optLong("Expire", subObj.optLong("expire", 0L))
                    if (total > 0L) {
                        SubscriptionInfo(
                            uploadBytes = upload,
                            downloadBytes = download,
                            totalBytes = total,
                            expireEpochSec = expire
                        )
                    } else {
                        null
                    }
                } else {
                    null
                }
                result.add(
                    ProxyProviderInfo(
                        name = name,
                        vehicleType = vehicleType,
                        nodeCount = nodeCount,
                        updatedAtEpochMs = updatedAtMs,
                        subscription = subscription
                    )
                )
            }
            return result.sortedBy { it.name.lowercase() }
        }

        fun parseProviderSubscriptions(jsonBody: String): List<ProviderTrafficInfo> {
            val root = try {
                JSONObject(jsonBody)
            } catch (_: Exception) {
                return emptyList()
            }
            val providers = root.optJSONObject("providers") ?: return emptyList()
            val result = mutableListOf<ProviderTrafficInfo>()
            val keys = providers.keys()
            while (keys.hasNext()) {
                val name = keys.next()
                if (name == "default") continue
                val obj = providers.optJSONObject(name) ?: continue
                val subObj = obj.optJSONObject("subscriptionInfo") ?: continue
                val upload = subObj.optLong("Upload", subObj.optLong("upload", 0L))
                val download = subObj.optLong("Download", subObj.optLong("download", 0L))
                val total = subObj.optLong("Total", subObj.optLong("total", 0L))
                val expire = subObj.optLong("Expire", subObj.optLong("expire", 0L))
                if (total <= 0L) continue
                val nodeCount = obj.optJSONArray("proxies")?.length() ?: 0
                result.add(
                    ProviderTrafficInfo(
                        name = name,
                        nodeCount = nodeCount,
                        subscription = SubscriptionInfo(
                            uploadBytes = upload,
                            downloadBytes = download,
                            totalBytes = total,
                            expireEpochSec = expire
                        )
                    )
                )
            }
            return result.sortedBy { it.name.lowercase() }
        }

        fun parseProviderNodes(jsonBody: String): Map<String, ProxyNodeInfo> {
            val root = try {
                JSONObject(jsonBody)
            } catch (_: Exception) {
                return emptyMap()
            }
            val providers = root.optJSONObject("providers") ?: return emptyMap()
            val result = linkedMapOf<String, ProxyNodeInfo>()
            val keys = providers.keys()
            while (keys.hasNext()) {
                val providerName = keys.next()
                val obj = providers.optJSONObject(providerName) ?: continue
                val vehicleType = obj.optString("vehicleType", "").trim()
                val realProvider = if (!providerName.equals("default", ignoreCase = true) &&
                    !vehicleType.equals("Compatible", ignoreCase = true)
                ) {
                    providerName
                } else {
                    null
                }
                val proxies = obj.optJSONArray("proxies") ?: continue
                for (i in 0 until proxies.length()) {
                    val p = proxies.optJSONObject(i) ?: continue
                    val name = p.optString("name")
                    if (name.isBlank()) continue
                    val type = p.optString("type").ifBlank { "" }
                    val udp = p.optBoolean("udp", false)
                    val xudp = p.optBoolean("xudp", false)
                    val history = p.optJSONArray("history")
                    val lastDelay = if (history != null && history.length() > 0) {
                        val d = history.getJSONObject(history.length() - 1).optInt("delay", -1)
                        if (d > 0) d else -1
                    } else {
                        null
                    }
                    val existing = result[name]
                    if (existing == null) {
                        result[name] = ProxyNodeInfo(
                            name = name,
                            type = type,
                            delayMs = lastDelay,
                            udp = udp,
                            xudp = xudp,
                            providerName = realProvider
                        )
                    } else {
                        val bestType = if (existing.type.isNotBlank() && existing.type != "Node") {
                            existing.type
                        } else {
                            type.ifBlank { existing.type }
                        }
                        val bestDelay = when {
                            existing.delayMs != null && existing.delayMs > 0 -> existing.delayMs
                            lastDelay != null && lastDelay > 0 -> lastDelay
                            else -> existing.delayMs ?: lastDelay
                        }
                        result[name] = ProxyNodeInfo(
                            name = name,
                            type = bestType,
                            delayMs = bestDelay,
                            udp = existing.udp || udp,
                            xudp = existing.xudp || xudp,
                            providerName = existing.providerName ?: realProvider
                        )
                    }
                }
            }
            return result
        }

        fun mergeNodes(
            base: Map<String, ProxyNodeInfo>,
            extra: Map<String, ProxyNodeInfo>
        ): Map<String, ProxyNodeInfo> {
            if (extra.isEmpty()) return base
            val merged = base.toMutableMap()
            for ((name, extraInfo) in extra) {
                val existing = merged[name]
                if (existing == null) {
                    merged[name] = extraInfo
                } else {
                    val bestType = if (existing.type.isNotBlank() && existing.type != "Node") {
                        existing.type
                    } else {
                        extraInfo.type.ifBlank { existing.type }
                    }
                    val bestDelay = existing.delayMs ?: extraInfo.delayMs
                    merged[name] = ProxyNodeInfo(
                        name = name,
                        type = bestType,
                        delayMs = bestDelay,
                        udp = existing.udp || extraInfo.udp,
                        xudp = existing.xudp || extraInfo.xudp,
                        providerName = existing.providerName ?: extraInfo.providerName
                    )
                }
            }
            return merged
        }

        fun parseProxiesSnapshot(jsonBody: String): ProxiesSnapshot {
            val root = JSONObject(jsonBody)
            val proxiesObj = root.optJSONObject("proxies") ?: return ProxiesSnapshot(emptyList(), emptyMap())

            val nodes = linkedMapOf<String, ProxyNodeInfo>()
            val groupMap = linkedMapOf<String, ProxyGroupInfo>()

            val keys = proxiesObj.keys()
            while (keys.hasNext()) {
                val name = keys.next()
                val obj = proxiesObj.optJSONObject(name) ?: continue
                val type = obj.optString("type")
                val udp = obj.optBoolean("udp", false)
                val xudp = obj.optBoolean("xudp", false)
                val history = obj.optJSONArray("history")
                val lastDelay = if (history != null && history.length() > 0) {
                    val d = history.getJSONObject(history.length() - 1).optInt("delay", -1)
                    if (d > 0) d else -1
                } else {
                    null
                }
                nodes[name] = ProxyNodeInfo(
                    name = name,
                    type = type,
                    delayMs = lastDelay,
                    udp = udp,
                    xudp = xudp
                )

                if (type in GROUP_TYPES && name != "GLOBAL") {
                    val allArr = obj.optJSONArray("all") ?: JSONArray()
                    val all = (0 until allArr.length()).map { allArr.optString(it) }
                    val fixedRaw = obj.optString("fixed", "").ifBlank { null }
                    groupMap[name] = ProxyGroupInfo(
                        name = name,
                        type = type,
                        now = obj.optString("now", ""),
                        fixed = fixedRaw,
                        all = all,
                        icon = obj.optString("icon", "").ifBlank { null }
                    )
                }
            }

            // Preserve GLOBAL ordering if present, otherwise insertion order
            val globalOrder = proxiesObj.optJSONObject("GLOBAL")?.optJSONArray("all")
            val orderedGroups = mutableListOf<ProxyGroupInfo>()
            if (globalOrder != null) {
                for (i in 0 until globalOrder.length()) {
                    val name = globalOrder.optString(i)
                    groupMap.remove(name)?.let { orderedGroups.add(it) }
                }
            }
            orderedGroups.addAll(groupMap.values)

            return ProxiesSnapshot(groups = orderedGroups, nodes = nodes)
        }
    }
}
