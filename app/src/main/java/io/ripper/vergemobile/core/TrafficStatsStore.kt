package io.ripper.vergemobile.core

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class DailyTraffic(
    val date: String,
    val upBytes: Long,
    val downBytes: Long
) {
    val totalBytes: Long
        get() = upBytes + downBytes
}

data class TrafficStatsSnapshot(
    val todayUp: Long = 0L,
    val todayDown: Long = 0L,
    val weekUp: Long = 0L,
    val weekDown: Long = 0L,
    val monthUp: Long = 0L,
    val monthDown: Long = 0L,
    val totalUp: Long = 0L,
    val totalDown: Long = 0L,
    val recentDays: List<DailyTraffic> = emptyList()
) {
    val todayTotal: Long get() = todayUp + todayDown
    val weekTotal: Long get() = weekUp + weekDown
    val monthTotal: Long get() = monthUp + monthDown
    val allTimeTotal: Long get() = totalUp + totalDown
}

object TrafficDates {
    private const val PATTERN = "yyyy-MM-dd"

    fun todayString(nowMs: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        return SimpleDateFormat(PATTERN, Locale.US).format(cal.time)
    }

    fun last7Days(nowMs: Long = System.currentTimeMillis()): List<String> {
        val fmt = SimpleDateFormat(PATTERN, Locale.US)
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val result = ArrayList<String>(7)
        cal.add(Calendar.DAY_OF_YEAR, -6)
        repeat(7) {
            result.add(fmt.format(cal.time))
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return result
    }
}

class TrafficStatsAccumulator(
    private var totalUp: Long = 0L,
    private var totalDown: Long = 0L,
    private val dailyMap: LinkedHashMap<String, Pair<Long, Long>> = linkedMapOf()
) {
    fun addSample(date: String, upBytes: Long, downBytes: Long) {
        val safeUp = upBytes.coerceAtLeast(0L)
        val safeDown = downBytes.coerceAtLeast(0L)
        if (safeUp == 0L && safeDown == 0L) return
        totalUp += safeUp
        totalDown += safeDown
        val existing = dailyMap[date]
        dailyMap[date] = if (existing == null) {
            safeUp to safeDown
        } else {
            (existing.first + safeUp) to (existing.second + safeDown)
        }
        pruneOldEntries()
    }

    private fun pruneOldEntries() {
        if (dailyMap.size <= 40) return
        val keepKeys = dailyMap.keys.sorted().takeLast(35).toSet()
        val iterator = dailyMap.entries.iterator()
        while (iterator.hasNext()) {
            if (iterator.next().key !in keepKeys) {
                iterator.remove()
            }
        }
    }

    fun snapshot(
        todayDate: String,
        recentDates: List<String>
    ): TrafficStatsSnapshot {
        val todayPair = dailyMap[todayDate] ?: (0L to 0L)
        val monthPrefix = if (todayDate.length >= 7) todayDate.substring(0, 7) else todayDate

        var weekUp = 0L
        var weekDown = 0L
        val recentDays = recentDates.map { d ->
            val pair = dailyMap[d] ?: (0L to 0L)
            weekUp += pair.first
            weekDown += pair.second
            DailyTraffic(date = d, upBytes = pair.first, downBytes = pair.second)
        }

        var monthUp = 0L
        var monthDown = 0L
        for ((d, pair) in dailyMap) {
            if (d.startsWith(monthPrefix)) {
                monthUp += pair.first
                monthDown += pair.second
            }
        }

        return TrafficStatsSnapshot(
            todayUp = todayPair.first,
            todayDown = todayPair.second,
            weekUp = weekUp,
            weekDown = weekDown,
            monthUp = monthUp,
            monthDown = monthDown,
            totalUp = totalUp,
            totalDown = totalDown,
            recentDays = recentDays
        )
    }

    fun reset() {
        totalUp = 0L
        totalDown = 0L
        dailyMap.clear()
    }

    fun serialize(): String {
        val sb = StringBuilder()
        sb.append("ALL\t").append(totalUp).append('\t').append(totalDown)
        dailyMap.keys.sorted().forEach { d ->
            val pair = dailyMap[d] ?: return@forEach
            sb.append('\n').append(d).append('\t').append(pair.first).append('\t').append(pair.second)
        }
        return sb.toString()
    }

    companion object {
        fun deserialize(raw: String): TrafficStatsAccumulator {
            if (raw.isBlank()) return TrafficStatsAccumulator()
            var totalUp = 0L
            var totalDown = 0L
            val daily = linkedMapOf<String, Pair<Long, Long>>()
            for (line in raw.lineSequence()) {
                val parts = line.split('\t')
                if (parts.size < 3) continue
                val key = parts[0].trim()
                val up = parts[1].trim().toLongOrNull()?.coerceAtLeast(0L) ?: continue
                val down = parts[2].trim().toLongOrNull()?.coerceAtLeast(0L) ?: continue
                if (key == "ALL") {
                    totalUp = up
                    totalDown = down
                } else if (key.matches(Regex("""\d{4}-\d{2}-\d{2}"""))) {
                    daily[key] = up to down
                }
            }
            return TrafficStatsAccumulator(
                totalUp = totalUp,
                totalDown = totalDown,
                dailyMap = daily
            )
        }
    }
}
