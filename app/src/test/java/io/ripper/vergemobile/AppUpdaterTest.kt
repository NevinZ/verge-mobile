package io.ripper.vergemobile

import io.ripper.vergemobile.core.AppUpdater
import io.ripper.vergemobile.ui.parseLogLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdaterTest {

    @Test
    fun comparesSemanticVersionsProperly() {
        assertTrue(AppUpdater.isNewerVersion("v1.0.1", "1.0.0"))
        assertTrue(AppUpdater.isNewerVersion("1.1.0", "1.0.9"))
        assertTrue(AppUpdater.isNewerVersion("v2.0.0", "1.9.9"))
        assertTrue(AppUpdater.isNewerVersion("1.0.1-beta.1", "1.0.0"))
        assertFalse(AppUpdater.isNewerVersion("v1.0.0", "1.0.0"))
        assertFalse(AppUpdater.isNewerVersion("1.0.0", "1.0.1"))
        assertFalse(AppUpdater.isNewerVersion("v0.9.9", "1.0.0"))
    }

    @Test
    fun parsesReleaseJsonAndPrefersArm64Apk() {
        val json = """
            {
              "tag_name": "v1.2.0",
              "name": "VergeMobile v1.2.0",
              "body": "Bug fixes and improvements",
              "html_url": "https://github.com/NevinZ/verge-mobile/releases/tag/v1.2.0",
              "assets": [
                {
                  "name": "VergeMobile-v1.2.0-universal.apk",
                  "browser_download_url": "https://github.com/NevinZ/verge-mobile/releases/download/v1.2.0/VergeMobile-v1.2.0-universal.apk",
                  "size": 40000000
                },
                {
                  "name": "VergeMobile-v1.2.0-arm64-v8a.apk",
                  "browser_download_url": "https://github.com/NevinZ/verge-mobile/releases/download/v1.2.0/VergeMobile-v1.2.0-arm64-v8a.apk",
                  "size": 31000000
                }
              ]
            }
        """.trimIndent()

        val release = AppUpdater.parseReleaseJson(json)
        assertEquals("v1.2.0", release.tagName)
        assertEquals("1.2.0", release.versionName)
        assertEquals("VergeMobile-v1.2.0-arm64-v8a.apk", release.apkFileName)
        assertEquals(31000000L, release.apkSizeBytes)
        assertTrue(release.apkDownloadUrl!!.endsWith("arm64-v8a.apk"))
    }

    @Test
    fun parsesStructuredMihomoAndPlainLogLines() {
        val infoLine = """time="2026-12-23T15:30:45+08:00" level=info msg="[TCP] 127.0.0.1:5000 --> google.com:443 match RuleSet(google) using AI[日本中心机]""""
        val parsedInfo = parseLogLine(infoLine)
        assertEquals("15:30:45", parsedInfo.time)
        assertEquals("INFO", parsedInfo.level)
        assertTrue(parsedInfo.message.startsWith("[TCP]"))

        val warnLine = """time="2026-12-23T15:31:00+08:00" level=warning msg="dial timeout""""
        val parsedWarn = parseLogLine(warnLine)
        assertEquals("WARN", parsedWarn.level)
        assertEquals("dial timeout", parsedWarn.message)

        val fatalLine = """time="2026-12-23T15:32:00+08:00" level=fatal msg="bind failed""""
        val parsedFatal = parseLogLine(fatalLine)
        assertEquals("ERROR", parsedFatal.level)
        assertEquals("bind failed", parsedFatal.message)

        val plainLine = "unexpected crash error occurred"
        val parsedPlain = parseLogLine(plainLine)
        assertEquals("", parsedPlain.time)
        assertEquals("ERROR", parsedPlain.level)
        assertEquals(plainLine, parsedPlain.message)
    }

    @Test
    fun extractsTagAndApkFromWebFallbackResponses() {
        assertEquals(
            "v1.0.1",
            AppUpdater.extractTagFromReleaseUrl("https://github.com/NevinZ/verge-mobile/releases/tag/v1.0.1")
        )
        assertEquals(
            "v1.2.3",
            AppUpdater.extractTagFromReleaseUrl("https://github.com/NevinZ/verge-mobile/releases/tag/v1.2.3?ref=app")
        )
        assertEquals(null, AppUpdater.extractTagFromReleaseUrl("https://github.com/NevinZ/verge-mobile/releases"))

        val html = """
            <ul>
              <li><a href="/NevinZ/verge-mobile/releases/download/v1.0.1/VergeMobile-v1.0.1-universal.apk">u</a></li>
              <li><a href="/NevinZ/verge-mobile/releases/download/v1.0.1/VergeMobile-v1.0.1-arm64-v8a.apk">a</a></li>
            </ul>
        """.trimIndent()
        val asset = AppUpdater.extractApkFromExpandedAssetsHtml(html, "v1.0.1")!!
        assertEquals("VergeMobile-v1.0.1-arm64-v8a.apk", asset.first)
        assertEquals(
            "https://github.com/NevinZ/verge-mobile/releases/download/v1.0.1/VergeMobile-v1.0.1-arm64-v8a.apk",
            asset.second
        )
    }
}
