package io.ripper.vergemobile.ui

fun detectRegionBadge(name: String): String? {
    if (hasRegionalFlagEmoji(name)) return null
    val upper = name.uppercase()
    return when {
        upper.contains("DIRECT") || name.contains("直连") -> "🌐"
        upper.contains("REJECT") || name.contains("拦截") -> "🛡️"
        name.contains("香港") || containsToken(upper, "HK", "HONGKONG", "HONG KONG") -> "🇭🇰"
        name.contains("台湾") || name.contains("台北") || containsToken(upper, "TW", "TAIWAN", "TAIPEI") -> "🇹🇼"
        name.contains("日本") || name.contains("东京") || name.contains("大阪") || containsToken(upper, "JP", "JAPAN", "TYO", "TOKYO", "OSA", "OSAKA") -> "🇯🇵"
        name.contains("新加坡") || name.contains("狮城") || containsToken(upper, "SG", "SINGAPORE", "SGP") -> "🇸🇬"
        name.contains("美国") || name.contains("洛杉矶") || name.contains("圣何塞") || name.contains("西雅图") || name.contains("纽约") ||
            containsToken(upper, "US", "USA", "LAX", "SJC", "SEA", "NYC", "AMERICA", "UNITED STATES") -> "🇺🇸"
        name.contains("英国") || name.contains("伦敦") || containsToken(upper, "UK", "GBR", "LONDON", "BRITAIN") -> "🇬🇧"
        name.contains("德国") || name.contains("法兰克福") || containsToken(upper, "DE", "GERMANY", "FRA", "FRANKFURT") -> "🇩🇪"
        name.contains("韩国") || name.contains("首尔") || containsToken(upper, "KR", "KOREA", "SEOUL", "ICN") -> "🇰🇷"
        name.contains("加拿大") || name.contains("多伦多") || name.contains("温哥华") || containsToken(upper, "CA", "CANADA", "TORONTO") -> "🇨🇦"
        name.contains("法国") || name.contains("巴黎") || containsToken(upper, "FR", "FRANCE", "PARIS") -> "🇫🇷"
        name.contains("荷兰") || name.contains("阿姆斯特丹") || containsToken(upper, "NL", "NETHERLANDS", "AMS") -> "🇳🇱"
        name.contains("澳大利亚") || name.contains("澳洲") || name.contains("悉尼") || containsToken(upper, "AU", "AUSTRALIA", "SYD") -> "🇦🇺"
        name.contains("印度") || name.contains("孟买") || containsToken(upper, "IN", "INDIA", "MUMBAI") -> "🇮🇳"
        name.contains("土耳其") || name.contains("伊斯坦布尔") || containsToken(upper, "TR", "TURKEY", "IST") -> "🇹🇷"
        else -> null
    }
}

fun detectGroupIcon(name: String): String? {
    val upper = name.uppercase()
    return when {
        name.contains("手动") -> "🧭"
        upper.contains("OPENAI") || upper.contains("CLAUDE") || upper.contains("GEMINI") || upper.contains("GPT") || containsToken(upper, "AI") -> "✨"
        upper.contains("YOUTUBE") -> "▶️"
        upper.contains("TELEGRAM") -> "✈️"
        upper.contains("GOOGLE") || name.contains("谷歌") -> "🔍"
        upper.contains("GITHUB") -> "💻"
        upper.contains("NETFLIX") || name.contains("流媒体") || name.contains("奈飞") -> "🎬"
        upper.contains("SPOTIFY") || name.contains("音乐") -> "🎵"
        upper.contains("APPLE") || name.contains("苹果") -> "🍎"
        name.contains("游戏") || upper.contains("GAME") || upper.contains("STEAM") -> "🎮"
        upper.contains("MIX") -> "⚡"
        else -> detectRegionBadge(name)
    }
}

private fun hasRegionalFlagEmoji(text: String): Boolean {
    return text.codePoints().anyMatch { it in 0x1F1E6..0x1F1FF }
}

private fun containsToken(upper: String, vararg tokens: String): Boolean {
    val parts = upper.split(Regex("[^A-Z0-9]+")).filter { it.isNotEmpty() }
    return tokens.any { token ->
        if (token.contains(' ')) upper.contains(token)
        else parts.contains(token) || (token.length >= 4 && upper.contains(token))
    }
}
