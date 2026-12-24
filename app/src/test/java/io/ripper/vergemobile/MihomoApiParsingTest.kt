package io.ripper.vergemobile

import io.ripper.vergemobile.api.MihomoApiClient
import io.ripper.vergemobile.core.SubscriptionInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MihomoApiParsingTest {
    @Test
    fun parsesSelectorUrlTestAndFixedGroups() {
        val json = """
            {
              "proxies": {
                "GLOBAL": {
                  "type": "Selector",
                  "all": ["Manual", "ProviderA", "MixSite"]
                },
                "Manual": {
                  "type": "Selector",
                  "now": "ProviderA",
                  "all": ["ProviderA", "DIRECT"]
                },
                "ProviderA": {
                  "type": "URLTest",
                  "now": "US-01",
                  "fixed": "US-01",
                  "all": ["US-01", "JP-01"]
                },
                "MixSite": {
                  "type": "Fallback",
                  "now": "JP-01",
                  "all": ["JP-01", "US-01"]
                },
                "US-01": {
                  "type": "Trojan",
                  "history": [{"delay": 145}]
                },
                "JP-01": {
                  "type": "AnyTLS",
                  "history": [{"delay": 88}]
                }
              }
            }
        """.trimIndent()

        val snapshot = MihomoApiClient.parseProxiesSnapshot(json)
        assertEquals(3, snapshot.groups.size)

        val providerA = snapshot.groups.first { it.name == "ProviderA" }
        assertEquals("URLTest", providerA.type)
        assertEquals("US-01", providerA.fixed)
        assertTrue(providerA.isManualOrPinnable)

        val mix = snapshot.groups.first { it.name == "MixSite" }
        assertEquals("Fallback", mix.type)
        assertNull(mix.fixed)
        assertTrue(mix.isManualOrPinnable)

        assertEquals(145, snapshot.nodes["US-01"]?.delayMs)
        assertEquals(88, snapshot.nodes["JP-01"]?.delayMs)
    }

    @Test
    fun parsesSubscriptionUserinfoHeader() {
        val info = SubscriptionInfo.parseHeader("upload=1073741824; download=2147483648; total=10737418240; expire=1807804800")!!
        assertEquals(3221225472L, info.usedBytes)
        assertEquals(7516192768L, info.remainingBytes)
        assertEquals(1807804800L, info.expireEpochSec)
        assertEquals(0.3f, info.usageFraction, 0.001f)

        val noExpire = SubscriptionInfo.parseHeader("upload=0; download=512; total=1024")!!
        assertEquals("长期有效", noExpire.formattedExpireDate())
        assertNull(SubscriptionInfo.parseHeader("upload=100; total=0"))
    }

    @Test
    fun parsesProviderSubscriptionsFromMihomoApi() {
        val json = """
            {
              "providers": {
                "default": {"proxies": []},
                "Subscribe1": {
                  "proxies": [{"name": "A"}, {"name": "B"}],
                  "subscriptionInfo": {
                    "Upload": 100,
                    "Download": 200,
                    "Total": 1000,
                    "Expire": 1800000000
                  }
                },
                "Subscribe2": {
                  "proxies": [{"name": "C"}]
                }
              }
            }
        """.trimIndent()

        val list = MihomoApiClient.parseProviderSubscriptions(json)
        assertEquals(1, list.size)
        assertEquals("Subscribe1", list[0].name)
        assertEquals(2, list[0].nodeCount)
        assertEquals(300L, list[0].subscription.usedBytes)
        assertEquals(1000L, list[0].subscription.totalBytes)
    }

    @Test
    fun parsesAndMergesProviderNodesMetadata() {
        val providersJson = """
            {
              "providers": {
                "default": {
                  "vehicleType": "Compatible",
                  "proxies": [{"name": "InlineDirect", "type": "Direct", "udp": true}]
                },
                "AI": {
                  "vehicleType": "Compatible",
                  "proxies": [{"name": "GroupNode", "type": "Selector"}]
                },
                "MixProvider": {
                  "vehicleType": "HTTP",
                  "proxies": [
                    {
                      "name": "JP-AnyTLS-01",
                      "type": "AnyTLS",
                      "udp": true,
                      "xudp": false,
                      "history": [{"delay": 112}]
                    },
                    {
                      "name": "US-Trojan-01",
                      "type": "Trojan",
                      "udp": true,
                      "xudp": true,
                      "history": [{"delay": 0}]
                    },
                    {
                      "name": "HK-NoHistory",
                      "type": "Shadowsocks",
                      "history": []
                    }
                  ]
                }
              }
            }
        """.trimIndent()

        val providerNodes = MihomoApiClient.parseProviderNodes(providersJson)
        assertEquals(5, providerNodes.size)
        assertEquals("Direct", providerNodes["InlineDirect"]?.type)
        assertTrue(providerNodes["InlineDirect"]?.udp == true)
        assertNull(providerNodes["InlineDirect"]?.providerName)
        assertNull(providerNodes["GroupNode"]?.providerName)
        assertEquals("AnyTLS", providerNodes["JP-AnyTLS-01"]?.type)
        assertEquals(112, providerNodes["JP-AnyTLS-01"]?.delayMs)
        assertEquals("MixProvider", providerNodes["JP-AnyTLS-01"]?.providerName)
        assertTrue(providerNodes["JP-AnyTLS-01"]?.udp == true)
        assertEquals("Trojan", providerNodes["US-Trojan-01"]?.type)
        assertEquals(-1, providerNodes["US-Trojan-01"]?.delayMs)
        assertEquals("MixProvider", providerNodes["US-Trojan-01"]?.providerName)
        assertTrue(providerNodes["US-Trojan-01"]?.xudp == true)
        assertEquals("Shadowsocks", providerNodes["HK-NoHistory"]?.type)
        assertNull(providerNodes["HK-NoHistory"]?.delayMs)

        val base = mapOf(
            "US-Trojan-01" to io.ripper.vergemobile.api.ProxyNodeInfo(
                name = "US-Trojan-01",
                type = "Node",
                delayMs = 240,
                udp = false,
                xudp = false
            ),
            "ExistingGroup" to io.ripper.vergemobile.api.ProxyNodeInfo(
                name = "ExistingGroup",
                type = "Fallback",
                delayMs = null
            )
        )
        val merged = MihomoApiClient.mergeNodes(base, providerNodes)
        assertEquals(6, merged.size)
        assertEquals("AnyTLS", merged["JP-AnyTLS-01"]?.type)
        assertEquals(112, merged["JP-AnyTLS-01"]?.delayMs)
        assertEquals("MixProvider", merged["JP-AnyTLS-01"]?.providerName)
        assertEquals("Trojan", merged["US-Trojan-01"]?.type)
        assertEquals(240, merged["US-Trojan-01"]?.delayMs)
        assertEquals("MixProvider", merged["US-Trojan-01"]?.providerName)
        assertTrue(merged["US-Trojan-01"]?.udp == true)
        assertTrue(merged["US-Trojan-01"]?.xudp == true)
        assertEquals("Fallback", merged["ExistingGroup"]?.type)
    }

    @Test
    fun parsesRuleProxyCountsFromMihomoApi() {
        val rulesJson = """
            {
              "rules": [
                {"type": "DomainSuffix", "payload": "google.com", "proxy": "Foreign"},
                {"type": "DomainSuffix", "payload": "youtube.com", "proxy": "Foreign"},
                {"type": "GeoIP", "payload": "CN", "proxy": "DIRECT"},
                {"type": "Match", "payload": "", "proxy": "Manual"},
                {"type": "Domain", "payload": "empty.test", "proxy": "  "}
              ]
            }
        """.trimIndent()

        val counts = MihomoApiClient.parseRuleProxyCounts(rulesJson)
        assertEquals(3, counts.size)
        assertEquals(2, counts["Foreign"])
        assertEquals(1, counts["DIRECT"])
        assertEquals(1, counts["Manual"])

        val summary = MihomoApiClient.parseRulesSummary(rulesJson)
        assertEquals("Manual", summary.matchProxy)
        assertEquals(counts, summary.counts)
    }

    @Test
    fun parsesProxyProvidersWithMetadataAndUpdatedAt() {
        val json = """
            {
              "providers": {
                "default": {"vehicleType": "Compatible", "proxies": []},
                "AI": {"vehicleType": "Compatible", "proxies": [{"name": "G1"}]},
                "SubscriptionEgress": {"vehicleType": "Inline", "proxies": [{"name": "E1"}]},
                "Altare": {
                  "vehicleType": "HTTP",
                  "updatedAt": "2026-12-24T02:00:00Z",
                  "proxies": [{"name": "A1"}, {"name": "A2"}]
                },
                "Subscribe1": {
                  "vehicleType": "HTTP",
                  "updatedAt": "2026-12-23T06:00:00+08:00",
                  "proxies": [{"name": "S1"}, {"name": "S2"}, {"name": "S3"}],
                  "subscriptionInfo": {
                    "Upload": 100,
                    "Download": 200,
                    "Total": 1000,
                    "Expire": 1807804800
                  }
                }
              }
            }
        """.trimIndent()

        val list = MihomoApiClient.parseProxyProviders(json)
        assertEquals(2, list.size)

        val altare = list[0]
        assertEquals("Altare", altare.name)
        assertEquals("HTTP", altare.vehicleType)
        assertEquals(2, altare.nodeCount)
        assertTrue((altare.updatedAtEpochMs ?: 0L) > 0L)
        assertNull(altare.subscription)

        val sub1 = list[1]
        assertEquals("Subscribe1", sub1.name)
        assertEquals("HTTP", sub1.vehicleType)
        assertEquals(3, sub1.nodeCount)
        assertTrue((sub1.updatedAtEpochMs ?: 0L) > 0L)
        assertEquals(300L, sub1.subscription?.usedBytes)
        assertEquals(1000L, sub1.subscription?.totalBytes)
        assertEquals(1807804800L, sub1.subscription?.expireEpochSec)
    }
}
