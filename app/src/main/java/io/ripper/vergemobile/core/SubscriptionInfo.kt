package io.ripper.vergemobile.core

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SubscriptionInfo(
    val uploadBytes: Long,
    val downloadBytes: Long,
    val totalBytes: Long,
    val expireEpochSec: Long
) {
    val usedBytes: Long
        get() = (uploadBytes.coerceAtLeast(0L) + downloadBytes.coerceAtLeast(0L))

    val remainingBytes: Long
        get() = (totalBytes - usedBytes).coerceAtLeast(0L)

    val usageFraction: Float
        get() = if (totalBytes > 0L) {
            (usedBytes.toDouble() / totalBytes.toDouble()).coerceIn(0.0, 1.0).toFloat()
        } else {
            0f
        }

    fun formattedExpireDate(): String {
        if (expireEpochSec <= 0L) return "长期有效"
        return SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            .format(Date(expireEpochSec * 1000L))
    }

    fun formattedSummary(): String {
        val usedStr = formatTrafficBytes(usedBytes)
        val totalStr = formatTrafficBytes(totalBytes)
        val remStr = formatTrafficBytes(remainingBytes)
        val expStr = if (expireEpochSec > 0L) "${formattedExpireDate()} 到期" else "长期有效"
        return "已用 $usedStr / $totalStr · 剩余 $remStr · $expStr"
    }

    fun serialize(): String = "$uploadBytes,$downloadBytes,$totalBytes,$expireEpochSec"

    companion object {
        fun parseHeader(header: String?): SubscriptionInfo? {
            if (header.isNullOrBlank()) return null
            var upload = 0L
            var download = 0L
            var total = 0L
            var expire = 0L
            for (part in header.split(';', ',')) {
                val kv = part.trim().split('=', limit = 2)
                if (kv.size != 2) continue
                val key = kv[0].trim().lowercase(Locale.ROOT)
                val value = kv[1].trim().toLongOrNull() ?: continue
                when (key) {
                    "upload" -> upload = value
                    "download" -> download = value
                    "total" -> total = value
                    "expire" -> expire = value
                }
            }
            if (total <= 0L) return null
            return SubscriptionInfo(
                uploadBytes = upload,
                downloadBytes = download,
                totalBytes = total,
                expireEpochSec = expire
            )
        }

        fun deserialize(raw: String?): SubscriptionInfo? {
            if (raw.isNullOrBlank()) return null
            val parts = raw.split(',')
            if (parts.size != 4) return null
            val up = parts[0].toLongOrNull() ?: return null
            val down = parts[1].toLongOrNull() ?: return null
            val total = parts[2].toLongOrNull() ?: return null
            val expire = parts[3].toLongOrNull() ?: return null
            if (total <= 0L) return null
            return SubscriptionInfo(up, down, total, expire)
        }

        fun formatTrafficBytes(bytes: Long): String {
            return when {
                bytes >= 1024L * 1024L * 1024L * 1024L ->
                    String.format(Locale.ROOT, "%.2f TB", bytes / (1024.0 * 1024.0 * 1024.0 * 1024.0))
                bytes >= 1024L * 1024L * 1024L ->
                    String.format(Locale.ROOT, "%.1f GB", bytes / (1024.0 * 1024.0 * 1024.0))
                bytes >= 1024L * 1024L ->
                    String.format(Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0))
                bytes >= 1024L ->
                    String.format(Locale.ROOT, "%.0f KB", bytes / 1024.0)
                else -> "$bytes B"
            }
        }
    }
}
