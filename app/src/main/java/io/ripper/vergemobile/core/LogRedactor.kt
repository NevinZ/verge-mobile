package io.ripper.vergemobile.core

object LogRedactor {
    private val SENSITIVE_PARAM_REGEX = Regex(
        """(?i)\b(password|secret|token|authorization|owo|sid|api_key|apikey)=([^\s&"',;]+)""",
    )
    private val BEARER_REGEX = Regex("""(?i)(Bearer\s+)[A-Za-z0-9._\-+/=]+""")
    private val BASIC_AUTH_URL_REGEX = Regex("""(https?://)([^:\s/@]+):([^@\s/]+)@""")
    private val YAML_SECRET_LINE_REGEX = Regex("""(?i)(password|secret)\s*:\s*([^\s#]+)""")

    fun redact(input: String): String {
        if (input.isEmpty()) return input
        var out = input
        out = BASIC_AUTH_URL_REGEX.replace(out) { "${it.groupValues[1]}***:***@" }
        out = BEARER_REGEX.replace(out) { "${it.groupValues[1]}***" }
        out = SENSITIVE_PARAM_REGEX.replace(out) { "${it.groupValues[1]}=***" }
        out = YAML_SECRET_LINE_REGEX.replace(out) { "${it.groupValues[1]}: ***" }
        return out
    }
}
