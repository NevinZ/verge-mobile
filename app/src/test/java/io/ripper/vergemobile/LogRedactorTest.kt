package io.ripper.vergemobile

import io.ripper.vergemobile.core.LogRedactor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class LogRedactorTest {
    @Test
    fun redactsCredentialsTokensAndAuthHeaders() {
        val raw = "GET https://user:myAppPass@dav.example.com/file?token=abc123&OwO=xyz999 Authorization: Bearer secretJwtToken"
        val redacted = LogRedactor.redact(raw)

        assertFalse(redacted.contains("myAppPass"))
        assertFalse(redacted.contains("abc123"))
        assertFalse(redacted.contains("xyz999"))
        assertFalse(redacted.contains("secretJwtToken"))
        assertEquals("GET https://***:***@dav.example.com/file?token=***&OwO=*** Authorization: Bearer ***", redacted)
    }
}
