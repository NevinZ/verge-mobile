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
}
