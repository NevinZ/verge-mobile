package io.ripper.vergemobile.core

import android.content.Context
import io.ripper.vergemobile.vpn.VergeVpnService
import io.ripper.vergemobile.vpn.VpnState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit

data class AppReleaseInfo(
    val tagName: String,
    val versionName: String,
    val title: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val apkFileName: String?,
    val apkSizeBytes: Long
)

object AppUpdater {
    const val REPO_PATH = "NevinZ/verge-mobile"
    const val LATEST_RELEASE_API = "https://api.github.com/repos/$REPO_PATH/releases/latest"
    const val LATEST_RELEASE_WEB = "https://github.com/$REPO_PATH/releases/latest"

    private val directClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(false)
            .build()
    }

    private val proxyClient: OkHttpClient by lazy {
        directClient.newBuilder()
            .proxy(Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", 7890)))
            .build()
    }

    private val noRedirectDirectClient: OkHttpClient by lazy {
        directClient.newBuilder()
            .followRedirects(false)
            .build()
    }

    private val noRedirectProxyClient: OkHttpClient by lazy {
        proxyClient.newBuilder()
            .followRedirects(false)
            .build()
    }

    suspend fun fetchLatestRelease(): AppReleaseInfo = withContext(Dispatchers.IO) {
        val apiRequest = Request.Builder()
            .url(LATEST_RELEASE_API)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "VergeMobile-Updater")
            .get()
            .build()
        val apiResult = runCatching {
            val body = executeWithProxyFallback(apiRequest) { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("GitHub API 返回 HTTP ${resp.code}")
                }
                resp.body?.string() ?: throw IllegalStateException("空响应")
            }
            parseReleaseJson(body)
        }
        if (apiResult.isSuccess) {
            return@withContext apiResult.getOrThrow()
        }
        fetchLatestReleaseViaWeb()
    }

    private fun fetchLatestReleaseViaWeb(): AppReleaseInfo {
        val redirectReq = Request.Builder()
            .url(LATEST_RELEASE_WEB)
            .header("User-Agent", "VergeMobile-Updater")
            .get()
            .build()
        val location = executeWithProxyFallback(redirectReq, noRedirectDirectClient, noRedirectProxyClient) { resp ->
            if (resp.code !in 300..399) {
                throw IllegalStateException("GitHub Releases 返回 HTTP ${resp.code}")
            }
            resp.header("Location")
                ?: throw IllegalStateException("GitHub Releases 未返回跳转地址")
        }
        val tagName = extractTagFromReleaseUrl(location)
            ?: throw IllegalStateException("无法解析最新版本号: $location")
        val versionName = normalizeVersion(tagName)
        val htmlUrl = "https://github.com/$REPO_PATH/releases/tag/$tagName"

        val assetsUrl = "https://github.com/$REPO_PATH/releases/expanded_assets/$tagName"
        val assetsReq = Request.Builder()
            .url(assetsUrl)
            .header("User-Agent", "VergeMobile-Updater")
            .get()
            .build()
        val parsedAsset = runCatching {
            val html = executeWithProxyFallback(assetsReq) { resp ->
                if (!resp.isSuccessful) "" else resp.body?.string().orEmpty()
            }
            extractApkFromExpandedAssetsHtml(html, tagName)
        }.getOrNull()

        val fallbackName = "VergeMobile-$tagName-arm64-v8a.apk"
        val fallbackUrl = "https://github.com/$REPO_PATH/releases/download/$tagName/$fallbackName"
        val (apkFileName, apkDownloadUrl) = parsedAsset ?: (fallbackName to fallbackUrl)

        return AppReleaseInfo(
            tagName = tagName,
            versionName = versionName,
            title = "VergeMobile $tagName",
            releaseNotes = "发现新版本 $tagName，点击下方立即更新下载安装（完整更新说明请查看 GitHub Release 页面）。",
            htmlUrl = htmlUrl,
            apkDownloadUrl = apkDownloadUrl,
            apkFileName = apkFileName,
            apkSizeBytes = 0L
        )
    }

    suspend fun downloadApk(
        context: Context,
        release: AppReleaseInfo,
        onProgress: (Int) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val rawUrl = release.apkDownloadUrl
            ?: throw IllegalStateException("当前版本未提供 APK 下载附件")
        val validatedUri = ConfigSanitizer.validateRemoteUrl(rawUrl, allowHttp = false, label = "APK 下载地址")
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        updatesDir.listFiles()?.forEach { old ->
            if (old.isFile && old.name.endsWith(".apk", ignoreCase = true)) {
                old.delete()
            }
        }
        val safeName = (release.apkFileName ?: "VergeMobile-${release.tagName}.apk")
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
        val targetFile = File(updatesDir, safeName)
        val tempFile = File(updatesDir, "$safeName.part")

        val request = Request.Builder()
            .url(validatedUri.toString())
            .header("User-Agent", "VergeMobile-Updater")
            .get()
            .build()

        executeWithProxyFallback(request) { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("下载失败: HTTP ${resp.code}")
            }
            val body = resp.body ?: throw IllegalStateException("下载响应为空")
            val totalBytes = if (body.contentLength() > 0L) body.contentLength() else release.apkSizeBytes
            var downloaded = 0L
            var lastPercent = -1
            body.byteStream().use { input ->
                tempFile.outputStream().use { output ->
                    val buffer = ByteArray(8192)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (totalBytes > 0L) {
                            val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                            if (pct != lastPercent) {
                                lastPercent = pct
                                onProgress(pct)
                            }
                        }
                    }
                }
            }
        }
        if (targetFile.exists()) targetFile.delete()
        if (!tempFile.renameTo(targetFile)) {
            tempFile.copyTo(targetFile, overwrite = true)
            tempFile.delete()
        }
        onProgress(100)
        targetFile
    }

    private fun <T> executeWithProxyFallback(
        request: Request,
        direct: OkHttpClient = directClient,
        proxied: OkHttpClient = proxyClient,
        handler: (okhttp3.Response) -> T
    ): T {
        return if (VergeVpnService.state.value is VpnState.Running) {
            try {
                proxied.newCall(request).execute().use(handler)
            } catch (_: Exception) {
                direct.newCall(request).execute().use(handler)
            }
        } else {
            direct.newCall(request).execute().use(handler)
        }
    }

    fun extractTagFromReleaseUrl(url: String): String? {
        val marker = "/releases/tag/"
        val idx = url.indexOf(marker)
        if (idx < 0) return null
        val tail = url.substring(idx + marker.length)
            .substringBefore("?")
            .substringBefore("#")
            .trim('/')
        return tail.ifEmpty { null }
    }

    fun extractApkFromExpandedAssetsHtml(html: String, tagName: String): Pair<String, String>? {
        if (html.isBlank()) return null
        val regex = Regex("""href="([^"]*?/releases/download/[^"]*?\.apk)"""", RegexOption.IGNORE_CASE)
        var chosen: Pair<String, String>? = null
        for (match in regex.findAll(html)) {
            val rawHref = match.groupValues[1].trim()
            val fullUrl = when {
                rawHref.startsWith("https://") -> rawHref
                rawHref.startsWith("/") -> "https://github.com$rawHref"
                else -> continue
            }
            val validated = runCatching {
                ConfigSanitizer.validateRemoteUrl(fullUrl, allowHttp = false, label = "APK asset").toString()
            }.getOrNull() ?: continue
            val fileName = validated.substringAfterLast('/').ifBlank { "VergeMobile-$tagName.apk" }
            val isArm64 = fileName.contains("arm64", ignoreCase = true)
            if (chosen == null || isArm64) {
                chosen = fileName to validated
                if (isArm64) break
            }
        }
        return chosen
    }

    fun parseReleaseJson(jsonBody: String): AppReleaseInfo {
        val root = JSONObject(jsonBody)
        val tagName = root.optString("tag_name").trim()
        if (tagName.isEmpty()) {
            throw IllegalStateException("Release 缺少 tag_name")
        }
        val versionName = normalizeVersion(tagName)
        val title = root.optString("name").ifBlank { tagName }
        val releaseNotes = root.optString("body").ifBlank { "暂无更新说明" }
        val htmlUrl = root.optString("html_url").ifBlank {
            "https://github.com/NevinZ/verge-mobile/releases/tag/$tagName"
        }

        val assets = root.optJSONArray("assets") ?: JSONArray()
        var chosenUrl: String? = null
        var chosenName: String? = null
        var chosenSize = 0L
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val name = asset.optString("name")
            if (!name.endsWith(".apk", ignoreCase = true)) continue
            val url = asset.optString("browser_download_url").trim()
            if (url.isEmpty()) continue
            val validated = runCatching {
                ConfigSanitizer.validateRemoteUrl(url, allowHttp = false, label = "APK asset").toString()
            }.getOrNull() ?: continue
            val size = asset.optLong("size", 0L)
            val isArm64 = name.contains("arm64", ignoreCase = true)
            if (chosenUrl == null || isArm64) {
                chosenUrl = validated
                chosenName = name
                chosenSize = size
                if (isArm64) break
            }
        }

        return AppReleaseInfo(
            tagName = tagName,
            versionName = versionName,
            title = title,
            releaseNotes = releaseNotes,
            htmlUrl = htmlUrl,
            apkDownloadUrl = chosenUrl,
            apkFileName = chosenName,
            apkSizeBytes = chosenSize
        )
    }

    fun isNewerVersion(remoteVersion: String, currentVersion: String): Boolean {
        val remoteParts = parseNumericParts(remoteVersion)
        val currentParts = parseNumericParts(currentVersion)
        if (remoteParts.isEmpty() || currentParts.isEmpty()) return false
        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        return false
    }

    private fun normalizeVersion(raw: String): String {
        return raw.trim().removePrefix("v").removePrefix("V")
    }

    private fun parseNumericParts(raw: String): List<Int> {
        val core = normalizeVersion(raw).substringBefore("-").substringBefore("+")
        return core.split(".").mapNotNull { it.trim().toIntOrNull() }
    }
}
