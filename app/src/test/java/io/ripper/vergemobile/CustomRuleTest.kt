package io.ripper.vergemobile

import io.ripper.vergemobile.core.ConfigSanitizer
import io.ripper.vergemobile.core.CustomRule
import io.ripper.vergemobile.core.SanitizeOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.yaml.snakeyaml.Yaml

class CustomRuleTest {

    @Test
    fun serializesAndDeserializesRulesCleanly() {
        val rules = listOf(
            CustomRule("r1", "DOMAIN-SUFFIX", "example.com", "DIRECT", enabled = true, noResolve = false),
            CustomRule("r2", "IP-CIDR", "192.168.0.0/16", "DIRECT", enabled = false, noResolve = true)
        )
        val raw = CustomRule.serializeList(rules)
        val parsed = CustomRule.deserializeList(raw)
        assertEquals(rules, parsed)
        assertEquals("DOMAIN-SUFFIX,example.com,DIRECT", parsed[0].toMihomoRuleString())
        assertEquals("IP-CIDR,192.168.0.0/16,DIRECT,no-resolve", parsed[1].toMihomoRuleString())
    }

    @Test
    fun validatesRuleInputs() {
        assertNull(CustomRule.validate("DOMAIN-SUFFIX", "openai.com", "AI"))
        assertNotNull(CustomRule.validate("INVALID", "openai.com", "AI"))
        assertNotNull(CustomRule.validate("DOMAIN", "", "DIRECT"))
        assertNotNull(CustomRule.validate("DOMAIN", "a,b.com", "DIRECT"))
        assertNotNull(CustomRule.validate("DOMAIN", "example.com", ""))
    }

    @Test
    fun sanitizerPrependsCustomRulesBeforeExistingRules() {
        val yaml = """
            mixed-port: 7890
            rules:
              - DOMAIN-SUFFIX,google.com,PROXY
              - MATCH,DIRECT
        """.trimIndent()

        val sanitized = ConfigSanitizer.sanitize(
            yaml,
            SanitizeOptions(
                sessionSecret = "test-secret",
                prependRules = listOf(
                    "DOMAIN-SUFFIX,custom.local,DIRECT",
                    "IP-CIDR,10.0.0.0/8,DIRECT,no-resolve"
                )
            )
        )
        @Suppress("UNCHECKED_CAST")
        val loaded = Yaml().load<Map<String, Any?>>(sanitized)
        @Suppress("UNCHECKED_CAST")
        val rules = loaded["rules"] as List<String>
        assertEquals(4, rules.size)
        assertEquals("DOMAIN-SUFFIX,custom.local,DIRECT", rules[0])
        assertEquals("IP-CIDR,10.0.0.0/8,DIRECT,no-resolve", rules[1])
        assertEquals("DOMAIN-SUFFIX,google.com,PROXY", rules[2])
        assertTrue(rules[3].startsWith("MATCH"))
    }
}
