package io.ripper.vergemobile

import io.ripper.vergemobile.core.ConfigSanitizer
import io.ripper.vergemobile.core.ProfileRepository
import io.ripper.vergemobile.core.SanitizeOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.yaml.snakeyaml.Yaml

class ConfigSanitizerTest {

    private val vergeLikeYaml = """
        p: &p {type: http, interval: 86400, health-check: {enable: true, url: https://example.com/204, interval: 1800, timeout: 3000}}
        pg: &pg {type: select, proxies: [US-Nodes, Manual, DIRECT, ProviderA]}
        url-test: &url-test {type: url-test, url: https://example.com/204, interval: 300, timeout: 1000, tolerance: 100, include-all: true, lazy: false}
        fallback: &fallback {type: fallback, url: https://example.com/204, interval: 3000, timeout: 1000, tolerance: 50, include-all: true, lazy: false}

        allow-lan: true
        external-controller: 0.0.0.0:9090
        secret: weak-static-secret
        external-ui: /tmp/ui
        external-controller-cors:
          allow-origins:
            - "*"
        tun:
          enable: true
        dns:
          enable: true
          listen: :1053
          enhanced-mode: fake-ip
          direct-nameserver:
            - 10.177.20.4
            - 192.168.1.1
            - 223.5.5.5
            - system
          proxy-server-nameserver-policy:
            '+.example.net':
              - udp://127.0.0.1:1053

        proxy-providers:
          Subscribe1:
            <<: *p
            url: https://sub.example.com/sub1
            path: ./providers/sub1.yaml

        rule-providers:
          AD:
            type: http
            behavior: domain
            format: yaml
            path: ./rules/AD.list
            url: https://rules.example.com/AD.list

        proxy-groups:
          - {name: Manual, type: select, proxies: [MixSite, ProviderA, DIRECT]}
          - {name: MixSite, <<: *fallback, include-all: false, use: [Subscribe1]}
          - {name: AI, <<: *pg}
          - {name: ProviderA, <<: *url-test, include-all: false, use: [Subscribe1]}

        hosts:
          edge.example.net: origin.example.net
    """.trimIndent()

    @Test
    @Suppress("UNCHECKED_CAST")
    fun sanitizesVergeConfigAndStripsPrivateDns() {
        val output = ConfigSanitizer.sanitize(
            vergeLikeYaml,
            SanitizeOptions(
                apiPort = 19097,
                proxyPort = 7890,
                dnsPort = 1053,
                sessionSecret = "random-session-secret-123",
                stripPrivateDns = true,
                convertAutoGroupsToSelect = false
            )
        )

        val parsed = Yaml().load<Map<String, Any?>>(output)
        assertEquals("127.0.0.1:19097", parsed["external-controller"])
        assertEquals("random-session-secret-123", parsed["secret"])
        assertEquals(7890, parsed["mixed-port"])
        assertEquals(false, parsed["allow-lan"])
        assertFalse(parsed.containsKey("external-ui"))
        assertFalse(parsed.containsKey("external-controller-cors"))

        val tun = parsed["tun"] as Map<String, Any?>
        assertEquals(false, tun["enable"])

        val dns = parsed["dns"] as Map<String, Any?>
        assertEquals("127.0.0.1:1053", dns["listen"])
        val directDns = dns["direct-nameserver"] as List<String>
        assertFalse(directDns.contains("10.177.20.4"))
        assertFalse(directDns.contains("192.168.1.1"))
        assertFalse(directDns.contains("system"))
        assertTrue(directDns.contains("223.5.5.5"))

        val groups = parsed["proxy-groups"] as List<Map<String, Any?>>
        val providerA = groups.first { it["name"] == "ProviderA" }
        assertEquals("url-test", providerA["type"])
    }

    @Test
    fun rejectsPathTraversalInProviderPath() {
        val maliciousYaml = """
            rule-providers:
              Evil:
                type: http
                path: ../../etc/passwd
                url: https://rules.example.com/evil.list
        """.trimIndent()

        assertThrows(SecurityException::class.java) {
            ConfigSanitizer.sanitize(
                maliciousYaml,
                SanitizeOptions(sessionSecret = "secret")
            )
        }
    }

    @Test
    fun rejectsCleartextHttpProviderUrl() {
        val insecureYaml = """
            proxy-providers:
              Insecure:
                type: http
                url: http://sub.example.com/plain
        """.trimIndent()

        assertThrows(SecurityException::class.java) {
            ConfigSanitizer.sanitize(
                insecureYaml,
                SanitizeOptions(sessionSecret = "secret")
            )
        }
    }

    @Test
    fun normalizesGitHubGistUrlsToRaw() {
        assertEquals(
            "https://gist.githubusercontent.com/alice/0123456789abcdef0123456789abcdef/raw",
            ProfileRepository.normalizeImportUrl("https://gist.github.com/alice/0123456789abcdef0123456789abcdef")
        )
        assertEquals(
            "https://gist.githubusercontent.com/alice/0123456789abcdef0123456789abcdef/raw/t8.yaml",
            ProfileRepository.normalizeImportUrl("https://gist.github.com/alice/0123456789abcdef0123456789abcdef/raw/t8.yaml")
        )
        assertEquals(
            "https://gist.githubusercontent.com/alice/0123456789abcdef0123456789abcdef/raw/t8.yaml",
            ProfileRepository.normalizeImportUrl("https://gist.githubusercontent.com/alice/0123456789abcdef0123456789abcdef/raw/t8.yaml")
        )
    }

    @Test
    fun extractsRuleProxyCountsFromYamlAndCustomRules() {
        val yaml = """
            rules:
              - DOMAIN-SUFFIX,google.com,Foreign
              - DOMAIN-KEYWORD,openai,AI
              - IP-CIDR,192.168.0.0/16,DIRECT,no-resolve
              - GEOIP,CN,DIRECT,src
              - MATCH,Manual
        """.trimIndent()
        val customRules = listOf(
            io.ripper.vergemobile.core.CustomRule(
                id = "1",
                type = "DOMAIN-SUFFIX",
                payload = "example.com",
                target = "Foreign",
                enabled = true
            ),
            io.ripper.vergemobile.core.CustomRule(
                id = "2",
                type = "DOMAIN-SUFFIX",
                payload = "disabled.com",
                target = "AI",
                enabled = false
            )
        )

        val counts = ConfigSanitizer.extractRuleProxyCounts(yaml, customRules)
        assertEquals(2, counts["Foreign"])
        assertEquals(1, counts["AI"])
        assertEquals(2, counts["DIRECT"])
        assertEquals(1, counts["Manual"])

        val summary = ConfigSanitizer.extractRulesSummary(yaml, customRules)
        assertEquals("Manual", summary.matchProxy)
        assertEquals(counts, summary.counts)
    }
}
