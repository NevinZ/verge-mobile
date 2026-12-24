package io.ripper.vergemobile.core

import io.ripper.vergemobile.api.RulesSummary
import org.yaml.snakeyaml.DumperOptions
import org.yaml.snakeyaml.LoaderOptions
import org.yaml.snakeyaml.Yaml
import org.yaml.snakeyaml.constructor.SafeConstructor
import java.net.URI

data class ProfileStats(
    val groupCount: Int,
    val providerCount: Int,
    val ruleCount: Int
)

data class SanitizeOptions(
    val apiPort: Int = 19097,
    val proxyPort: Int = 7890,
    val dnsPort: Int = 1053,
    val sessionSecret: String,
    val stripPrivateDns: Boolean = true,
    val convertAutoGroupsToSelect: Boolean = false,
    val prependRules: List<String> = emptyList()
)

object ConfigSanitizer {
    private val DANGEROUS_ROOT_KEYS = listOf(
        "external-ui",
        "external-ui-url",
        "external-controller-unix",
        "external-controller-cors",
        "external-controller-tls",
        "authentication"
    )

    private val IPV4_REGEX = Regex("""^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})(:\d+)?$""")

    @Suppress("UNCHECKED_CAST")
    fun sanitize(rawYaml: String, options: SanitizeOptions): String {
        val loaderOptions = LoaderOptions().apply {
            maxAliasesForCollections = 128
            isAllowDuplicateKeys = true
        }
        val yaml = Yaml(SafeConstructor(loaderOptions))
        val loaded = yaml.load<Any?>(rawYaml)
            ?: throw IllegalArgumentException("YAML configuration is empty")
        if (loaded !is Map<*, *>) {
            throw IllegalArgumentException("Top-level YAML must be a mapping")
        }

        val root = deepCopyMutableMap(loaded as Map<String, Any?>)

        // 1. Remove dangerous / desktop-only keys
        for (key in DANGEROUS_ROOT_KEYS) {
            root.remove(key)
        }

        // 2. Sanitize provider paths against path traversal
        sanitizeProviderMap(root["proxy-providers"], "providers")
        sanitizeProviderMap(root["rule-providers"], "rules")

        // 3. Enforce loopback-only control plane & proxy ports
        root["mixed-port"] = options.proxyPort
        root["allow-lan"] = false
        root["external-controller"] = "127.0.0.1:${options.apiPort}"
        root["secret"] = options.sessionSecret

        // 4. Disable core TUN (Android VpnService owns TUN)
        val tunMap = (root["tun"] as? MutableMap<String, Any?>) ?: linkedMapOf()
        tunMap["enable"] = false
        root["tun"] = tunMap

        // 5. Enforce loopback-only DNS listener & optionally strip corporate RFC1918 direct-nameservers
        val dnsMap = (root["dns"] as? MutableMap<String, Any?>) ?: linkedMapOf()
        dnsMap["enable"] = true
        dnsMap["listen"] = "127.0.0.1:${options.dnsPort}"
        if (!dnsMap.containsKey("enhanced-mode")) {
            dnsMap["enhanced-mode"] = "fake-ip"
        }
        if (options.stripPrivateDns) {
            val directDns = dnsMap["direct-nameserver"] as? List<*>
            if (directDns != null) {
                val filtered = directDns
                    .mapNotNull { it?.toString()?.trim() }
                    .filter {
                        it.isNotEmpty() &&
                            !it.equals("system", ignoreCase = true) &&
                            !isPrivateIpv4Endpoint(it)
                    }
                    .toMutableList()
                if (filtered.isEmpty()) {
                    filtered.add("223.5.5.5")
                    filtered.add("119.29.29.29")
                }
                dnsMap["direct-nameserver"] = filtered
            }
        }
        val defaultDns = dnsMap["default-nameserver"] as? List<*>
        if (defaultDns.isNullOrEmpty()) {
            dnsMap["default-nameserver"] = mutableListOf("223.5.5.5", "119.29.29.29")
        }
        root["dns"] = dnsMap

        // 6. Persist selected nodes in Mihomo cache.db
        val profileMap = (root["profile"] as? MutableMap<String, Any?>) ?: linkedMapOf()
        profileMap["store-selected"] = true
        root["profile"] = profileMap

        // 7. Optional conversion of url-test/fallback groups to select
        if (options.convertAutoGroupsToSelect) {
            val groups = root["proxy-groups"] as? MutableList<*>
            groups?.forEach { item ->
                val group = item as? MutableMap<String, Any?> ?: return@forEach
                val type = group["type"]?.toString()
                if (type == "url-test" || type == "fallback") {
                    group["type"] = "select"
                }
            }
        }

        // 8. Prepend enabled custom routing rules at highest priority
        val cleanPrepend = options.prependRules.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleanPrepend.isNotEmpty()) {
            val existingRules = (root["rules"] as? List<*>)
                ?.mapNotNull { it?.toString() }
                .orEmpty()
            root["rules"] = (cleanPrepend + existingRules).toMutableList()
        }

        val dumperOptions = DumperOptions().apply {
            defaultFlowStyle = DumperOptions.FlowStyle.BLOCK
            isPrettyFlow = true
            indent = 2
            isAllowUnicode = true
        }
        return Yaml(dumperOptions).dump(root)
    }

    @Suppress("UNCHECKED_CAST")
    private fun sanitizeProviderMap(providersObj: Any?, defaultSubdir: String) {
        val providers = providersObj as? MutableMap<String, Any?> ?: return
        for ((name, value) in providers) {
            val provider = value as? MutableMap<String, Any?> ?: continue
            val rawPath = provider["path"]?.toString()?.trim()
            if (!rawPath.isNullOrEmpty()) {
                if (rawPath.startsWith("/") || rawPath.startsWith("\\") || rawPath.contains("..")) {
                    throw SecurityException("Unsafe provider path in '$name': $rawPath")
                }
                val fileName = rawPath.substringAfterLast('/').substringAfterLast('\\')
                if (fileName.isEmpty() || fileName == "." || fileName == "..") {
                    throw SecurityException("Invalid provider filename in '$name': $rawPath")
                }
                provider["path"] = "./$defaultSubdir/$fileName"
            }
            val url = provider["url"]?.toString()?.trim()
            if (!url.isNullOrEmpty()) {
                validateRemoteUrl(url, allowHttp = false, label = "provider '$name'")
            }
        }
    }

    fun validateRemoteUrl(url: String, allowHttp: Boolean = false, label: String = "URL"): URI {
        val uri = try {
            URI(url.trim())
        } catch (e: Exception) {
            throw IllegalArgumentException("Invalid $label: ${e.message}")
        }
        val scheme = uri.scheme?.lowercase() ?: ""
        if (scheme != "https" && !(allowHttp && scheme == "http")) {
            throw SecurityException("Only HTTPS URLs are allowed for $label (got '$scheme')")
        }
        if (uri.host.isNullOrBlank()) {
            throw IllegalArgumentException("Missing host in $label")
        }
        return uri
    }

    fun isPrivateIpv4Endpoint(entry: String): Boolean {
        val match = IPV4_REGEX.matchEntire(entry.trim()) ?: return false
        val a = match.groupValues[1].toIntOrNull() ?: return false
        val b = match.groupValues[2].toIntOrNull() ?: return false
        return a == 10 ||
            (a == 172 && b in 16..31) ||
            (a == 192 && b == 168)
    }

    fun extractProfileStats(rawYaml: String): ProfileStats {
        return try {
            val loaderOptions = LoaderOptions().apply {
                maxAliasesForCollections = 128
                isAllowDuplicateKeys = true
            }
            val loaded = Yaml(SafeConstructor(loaderOptions)).load<Any?>(rawYaml) as? Map<*, *>
                ?: return ProfileStats(0, 0, 0)
            val groups = (loaded["proxy-groups"] as? List<*>)?.size ?: 0
            val providers = (loaded["proxy-providers"] as? Map<*, *>)?.size ?: 0
            val rules = (loaded["rules"] as? List<*>)?.size ?: 0
            ProfileStats(groupCount = groups, providerCount = providers, ruleCount = rules)
        } catch (_: Exception) {
            ProfileStats(0, 0, 0)
        }
    }

    @Suppress("UNCHECKED_CAST")
    fun extractPreviewGroups(rawYaml: String): List<Pair<String, Pair<String, List<String>>>> {
        return try {
            val loaderOptions = LoaderOptions().apply {
                maxAliasesForCollections = 128
                isAllowDuplicateKeys = true
            }
            val loaded = Yaml(SafeConstructor(loaderOptions)).load<Any?>(rawYaml) as? Map<*, *> ?: return emptyList()
            val groups = loaded["proxy-groups"] as? List<*> ?: return emptyList()
            groups.mapNotNull { item ->
                val map = item as? Map<*, *> ?: return@mapNotNull null
                val name = map["name"]?.toString()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val rawType = map["type"]?.toString() ?: "select"
                val displayType = when (rawType) {
                    "select" -> "Selector"
                    "url-test" -> "URLTest"
                    "fallback" -> "Fallback"
                    "load-balance" -> "LoadBalance"
                    else -> rawType
                }
                val proxies = (map["proxies"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                name to (displayType to proxies)
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun extractRulesSummary(
        rawYaml: String,
        customRules: List<CustomRule> = emptyList()
    ): RulesSummary {
        val counts = linkedMapOf<String, Int>()
        var matchProxy: String? = null
        try {
            val loaderOptions = LoaderOptions().apply {
                maxAliasesForCollections = 128
                isAllowDuplicateKeys = true
            }
            val loaded = Yaml(SafeConstructor(loaderOptions)).load<Any?>(rawYaml) as? Map<*, *>
            val rules = loaded?.get("rules") as? List<*>
            rules?.forEach { item ->
                val raw = item?.toString()?.trim().orEmpty()
                if (raw.isEmpty()) return@forEach
                val parts = raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                val target = when {
                    parts.size == 2 -> parts[1]
                    parts.size >= 3 -> {
                        val last = parts.last()
                        if ((last.equals("no-resolve", ignoreCase = true) || last.equals("src", ignoreCase = true)) && parts.size >= 4) {
                            parts[parts.size - 2]
                        } else {
                            parts[2]
                        }
                    }
                    else -> ""
                }
                if (target.isNotEmpty()) {
                    counts[target] = (counts[target] ?: 0) + 1
                    if (parts.firstOrNull()?.equals("MATCH", ignoreCase = true) == true) {
                        matchProxy = target
                    }
                }
            }
        } catch (_: Exception) {
        }
        customRules.forEach { rule ->
            if (rule.enabled) {
                val target = rule.target.trim()
                if (target.isNotEmpty()) {
                    counts[target] = (counts[target] ?: 0) + 1
                }
            }
        }
        return RulesSummary(counts = counts, matchProxy = matchProxy)
    }

    fun extractRuleProxyCounts(
        rawYaml: String,
        customRules: List<CustomRule> = emptyList()
    ): Map<String, Int> = extractRulesSummary(rawYaml, customRules).counts

    @Suppress("UNCHECKED_CAST")
    private fun deepCopyMutableMap(source: Map<String, Any?>): MutableMap<String, Any?> {
        val copy = linkedMapOf<String, Any?>()
        for ((k, v) in source) {
            copy[k] = deepCopyValue(v)
        }
        return copy
    }

    @Suppress("UNCHECKED_CAST")
    private fun deepCopyValue(value: Any?): Any? {
        return when (value) {
            is Map<*, *> -> deepCopyMutableMap(value as Map<String, Any?>)
            is List<*> -> value.map { deepCopyValue(it) }.toMutableList()
            else -> value
        }
    }
}
