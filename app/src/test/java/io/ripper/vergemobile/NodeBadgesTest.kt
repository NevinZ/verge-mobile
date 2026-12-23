package io.ripper.vergemobile

import io.ripper.vergemobile.ui.detectGroupIcon
import io.ripper.vergemobile.ui.detectRegionBadge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NodeBadgesTest {

    @Test
    fun detectRegionBadgeMatchesCommonChineseAndEnglishNames() {
        assertEquals("🇭🇰", detectRegionBadge("香港 BGP 01"))
        assertEquals("🇯🇵", detectRegionBadge("JP-TYO-02"))
        assertEquals("🇺🇸", detectRegionBadge("Altare-LAX"))
        assertEquals("🇸🇬", detectRegionBadge("新加坡 狮城 01"))
        assertEquals("🇹🇼", detectRegionBadge("台湾 台北 01"))
        assertEquals("🇬🇧", detectRegionBadge("UK London 01"))
        assertEquals("🇩🇪", detectRegionBadge("德国 法兰克福"))
        assertEquals("🌐", detectRegionBadge("DIRECT"))
        assertEquals("🛡️", detectRegionBadge("REJECT"))
    }

    @Test
    fun detectRegionBadgeSkipsAlreadyFlaggedOrUnknownNames() {
        assertNull(detectRegionBadge("🇭🇰 香港 01"))
        assertNull(detectRegionBadge("ByWave"))
        assertNull(detectRegionBadge("CustomNode-01"))
        assertNull(detectRegionBadge("流量: 10.79 GB / 200 GB"))
    }

    @Test
    fun detectGroupIconMatchesSemanticGroupsAndFallsBackToRegion() {
        assertEquals("🧭", detectGroupIcon("手动切换"))
        assertEquals("✨", detectGroupIcon("AI"))
        assertEquals("▶️", detectGroupIcon("YouTube"))
        assertEquals("✈️", detectGroupIcon("Telegram"))
        assertEquals("🔍", detectGroupIcon("谷歌服务"))
        assertEquals("💻", detectGroupIcon("GitHub"))
        assertEquals("⚡", detectGroupIcon("Mix站点"))
        assertEquals("🇯🇵", detectGroupIcon("日本节点"))
        assertNull(detectGroupIcon("DefaultGroup"))
    }
}
