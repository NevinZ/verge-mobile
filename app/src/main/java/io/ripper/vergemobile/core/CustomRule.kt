package io.ripper.vergemobile.core

data class CustomRule(
    val id: String,
    val type: String,
    val payload: String,
    val target: String,
    val enabled: Boolean = true,
    val noResolve: Boolean = false
) {
    fun toMihomoRuleString(): String {
        val base = "${type.trim()},${payload.trim()},${target.trim()}"
        return if (noResolve && type.trim() in IP_TYPES) "$base,no-resolve" else base
    }

    companion object {
        val SUPPORTED_TYPES = listOf(
            "DOMAIN-SUFFIX",
            "DOMAIN",
            "DOMAIN-KEYWORD",
            "IP-CIDR",
            "IP-CIDR6",
            "GEOIP",
            "GEOSITE",
            "PROCESS-NAME"
        )

        val IP_TYPES = setOf("IP-CIDR", "IP-CIDR6", "GEOIP")

        fun validate(type: String, payload: String, target: String): String? {
            val cleanType = type.trim()
            val cleanPayload = payload.trim()
            val cleanTarget = target.trim()
            if (cleanType !in SUPPORTED_TYPES) return "不支持的规则类型: $cleanType"
            if (cleanPayload.isEmpty()) return "请输入匹配内容（域名 / IP / 关键词等）"
            if (cleanPayload.contains(',') || cleanPayload.contains('\n') || cleanPayload.contains('\t')) {
                return "匹配内容不能包含逗号或换行"
            }
            if (cleanTarget.isEmpty()) return "请选择或输入目标策略"
            if (cleanTarget.contains(',') || cleanTarget.contains('\n') || cleanTarget.contains('\t')) {
                return "目标策略不能包含逗号或换行"
            }
            return null
        }

        fun serializeList(rules: List<CustomRule>): String {
            return rules.joinToString("\n") { r ->
                listOf(
                    r.id.replace("\t", "").replace("\n", ""),
                    r.type.trim(),
                    r.payload.trim().replace("\t", "").replace("\n", ""),
                    r.target.trim().replace("\t", "").replace("\n", ""),
                    r.enabled.toString(),
                    r.noResolve.toString()
                ).joinToString("\t")
            }
        }

        fun deserializeList(raw: String): List<CustomRule> {
            if (raw.isBlank()) return emptyList()
            return raw.lines().mapNotNull { line ->
                val parts = line.split("\t")
                if (parts.size < 4) return@mapNotNull null
                val id = parts[0].trim()
                val type = parts[1].trim()
                val payload = parts[2].trim()
                val target = parts[3].trim()
                if (id.isEmpty() || type.isEmpty() || payload.isEmpty() || target.isEmpty()) {
                    return@mapNotNull null
                }
                val enabled = parts.getOrNull(4)?.toBooleanStrictOrNull() ?: true
                val noResolve = parts.getOrNull(5)?.toBooleanStrictOrNull() ?: false
                CustomRule(
                    id = id,
                    type = type,
                    payload = payload,
                    target = target,
                    enabled = enabled,
                    noResolve = noResolve
                )
            }
        }
    }
}
