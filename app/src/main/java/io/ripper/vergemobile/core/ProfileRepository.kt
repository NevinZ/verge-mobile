package io.ripper.vergemobile.core

import android.content.Context
import io.ripper.vergemobile.vpn.VergeVpnService
import io.ripper.vergemobile.vpn.VpnState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.UUID
import java.util.concurrent.TimeUnit

data class ProfileMeta(
    val id: String,
    val name: String,
    val fileName: String,
    val remoteUrl: String? = null,
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
    val subscriptionInfo: SubscriptionInfo? = null
)

class ProfileRepository(
    private val context: Context,
    private val storage: SecureStorage
) {
    private val profilesDir: File = File(context.filesDir, "profiles").apply { mkdirs() }

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(false)
        .build()

    private val proxyHttpClient: OkHttpClient by lazy {
        httpClient.newBuilder()
            .proxy(Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", 7890)))
            .build()
    }

    fun listProfiles(): List<ProfileMeta> {
        val raw = storage.getString(KEY_PROFILES_INDEX, "")
        if (raw.isBlank()) return emptyList()
        return raw.lines().mapNotNull { line ->
            val parts = line.split("\t")
            if (parts.size < 4) return@mapNotNull null
            val id = parts[0]
            val name = parts[1]
            val fileName = parts[2]
            val updated = parts[3].toLongOrNull() ?: 0L
            val remoteUrl = parts.getOrNull(4)?.ifBlank { null }
            val subInfo = SubscriptionInfo.deserialize(parts.getOrNull(5))
            if (!File(profilesDir, fileName).exists()) return@mapNotNull null
            ProfileMeta(
                id = id,
                name = name,
                fileName = fileName,
                remoteUrl = remoteUrl,
                updatedAtEpochMs = updated,
                subscriptionInfo = subInfo
            )
        }
    }

    fun getActiveProfileId(): String? = storage.getString(KEY_ACTIVE_PROFILE_ID, "").ifBlank { null }

    fun setActiveProfile(id: String) {
        storage.putString(KEY_ACTIVE_PROFILE_ID, id)
    }

    fun readProfileYaml(id: String): String? {
        val meta = listProfiles().firstOrNull { it.id == id } ?: return null
        val file = File(profilesDir, meta.fileName)
        return if (file.exists()) file.readText(Charsets.UTF_8) else null
    }

    fun saveLocalProfile(
        name: String,
        yamlContent: String,
        remoteUrl: String? = null,
        existingId: String? = null,
        subscriptionInfo: SubscriptionInfo? = null
    ): ProfileMeta {
        // Validate YAML before saving
        ConfigSanitizer.sanitize(
            yamlContent,
            SanitizeOptions(sessionSecret = "validation-only")
        )

        val id = existingId ?: UUID.randomUUID().toString().take(8)
        val fileName = "$id.yaml"
        File(profilesDir, fileName).writeText(yamlContent, Charsets.UTF_8)

        val cleanName = name.trim().ifEmpty { "Profile-$id" }.replace("\t", " ").replace("\n", " ")
        val cleanUrl = remoteUrl?.trim()?.replace("\t", "")?.replace("\n", "")
        val meta = ProfileMeta(
            id = id,
            name = cleanName,
            fileName = fileName,
            remoteUrl = cleanUrl,
            updatedAtEpochMs = System.currentTimeMillis(),
            subscriptionInfo = subscriptionInfo
        )
        val updated = listProfiles().filterNot { it.id == id } + meta
        saveIndex(updated)
        if (getActiveProfileId() == null) {
            setActiveProfile(id)
        }
        return meta
    }

    suspend fun importFromUrl(name: String, url: String, existingId: String? = null): ProfileMeta = withContext(Dispatchers.IO) {
        val normalized = normalizeImportUrl(url)
        val uri = ConfigSanitizer.validateRemoteUrl(normalized, allowHttp = false, label = "profile URL")
        val request = Request.Builder()
            .url(uri.toString())
            .header("User-Agent", "VergeMobile/1.0")
            .get()
            .build()
        val (body, subInfo) = if (VergeVpnService.state.value is VpnState.Running) {
            try {
                fetchUrl(proxyHttpClient, request)
            } catch (_: Exception) {
                fetchUrl(httpClient, request)
            }
        } else {
            fetchUrl(httpClient, request)
        }
        saveLocalProfile(
            name = name,
            yamlContent = body,
            remoteUrl = uri.toString(),
            existingId = existingId,
            subscriptionInfo = subInfo
        )
    }

    private fun fetchUrl(client: OkHttpClient, request: Request): Pair<String, SubscriptionInfo?> {
        return client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("HTTP ${resp.code} while fetching profile")
            }
            val subInfo = SubscriptionInfo.parseHeader(resp.header("Subscription-Userinfo"))
            val body = resp.body?.string() ?: throw IllegalStateException("Empty response body")
            body to subInfo
        }
    }

    fun updateProfileYaml(id: String, newYaml: String): ProfileMeta? {
        val existing = listProfiles().firstOrNull { it.id == id } ?: return null
        // Validate YAML and security constraints before overwriting
        ConfigSanitizer.sanitize(
            newYaml,
            SanitizeOptions(sessionSecret = "validation-only")
        )
        File(profilesDir, existing.fileName).writeText(newYaml, Charsets.UTF_8)
        val updatedMeta = existing.copy(updatedAtEpochMs = System.currentTimeMillis())
        val updatedList = listProfiles().map { if (it.id == id) updatedMeta else it }
        saveIndex(updatedList)
        return updatedMeta
    }

    fun deleteProfile(id: String) {
        val remaining = listProfiles().filterNot { meta ->
            if (meta.id == id) {
                File(profilesDir, meta.fileName).delete()
                true
            } else {
                false
            }
        }
        saveIndex(remaining)
        if (getActiveProfileId() == id) {
            storage.putString(KEY_ACTIVE_PROFILE_ID, remaining.firstOrNull()?.id ?: "")
        }
    }

    fun renameProfile(id: String, newName: String): ProfileMeta? {
        val cleanName = newName.trim().replace("\t", " ").replace("\n", " ")
        if (cleanName.isEmpty()) return null
        var updatedMeta: ProfileMeta? = null
        val updated = listProfiles().map { meta ->
            if (meta.id == id) {
                meta.copy(name = cleanName).also { updatedMeta = it }
            } else {
                meta
            }
        }
        if (updatedMeta != null) {
            saveIndex(updated)
        }
        return updatedMeta
    }

    private fun saveIndex(items: List<ProfileMeta>) {
        val encoded = items.joinToString("\n") { meta ->
            listOf(
                meta.id,
                meta.name,
                meta.fileName,
                meta.updatedAtEpochMs.toString(),
                meta.remoteUrl.orEmpty(),
                meta.subscriptionInfo?.serialize().orEmpty()
            ).joinToString("\t")
        }
        storage.putString(KEY_PROFILES_INDEX, encoded)
    }

    companion object {
        private const val KEY_PROFILES_INDEX = "profiles_index"
        private const val KEY_ACTIVE_PROFILE_ID = "active_profile_id"

        private val GIST_PAGE_REGEX = Regex("""^https://gist\.github\.com/([^/]+)/([a-fA-F0-9]+)(?:/raw(/.*)?)?/?$""")

        fun normalizeImportUrl(rawUrl: String): String {
            val trimmed = rawUrl.trim()
            val match = GIST_PAGE_REGEX.matchEntire(trimmed) ?: return trimmed
            val user = match.groupValues[1]
            val gistId = match.groupValues[2]
            val rawSuffix = match.groupValues[3]
            return if (rawSuffix.isNotEmpty()) {
                "https://gist.githubusercontent.com/$user/$gistId/raw$rawSuffix"
            } else {
                "https://gist.githubusercontent.com/$user/$gistId/raw"
            }
        }
    }
}
