package com.doidoi.reptilelog.domain

import com.doidoi.reptilelog.data.db.LogEntry
import com.doidoi.reptilelog.data.db.PoopStatus
import com.doidoi.reptilelog.data.db.ShedStatus
import com.doidoi.reptilelog.data.db.SupplyItem
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit

enum class EntryKind { FEEDING, POOP, SHED, CLIMATE, NOTE }

fun LogEntry.kinds(): Set<EntryKind> = buildSet {
    if (offeredCount != null) add(EntryKind.FEEDING)
    if (poop != PoopStatus.NONE) add(EntryKind.POOP)
    if (shed != ShedStatus.NONE) add(EntryKind.SHED)
    if (temperatureC != null || humidityPct != null) add(EntryKind.CLIMATE)
    if (note.isNotBlank() || tags.isNotEmpty()) add(EntryKind.NOTE)
}

fun LogEntry.leftoverCount(): Int? {
    val o = offeredCount ?: return null
    val e = eatenCount ?: return null
    return o - e
}

fun LogEntry.refused(): Boolean = (offeredCount ?: 0) > 0 && eatenCount == 0

fun dayBounds(date: LocalDate, zone: ZoneId): Pair<Long, Long> =
    date.atStartOfDay(zone).toInstant().toEpochMilli() to
        date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()

fun monthBounds(month: YearMonth, zone: ZoneId): Pair<Long, Long> =
    month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli() to
        month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()

fun LogEntry.localDate(zone: ZoneId): LocalDate = Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate()

fun groupByDay(entries: List<LogEntry>, zone: ZoneId): List<Pair<LocalDate, List<LogEntry>>> =
    entries.groupBy { it.localDate(zone) }
        .map { (d, list) -> d to list.sortedByDescending { it.timestamp } }
        .sortedByDescending { it.first }

data class DaySummary(
    val date: LocalDate,
    val fed: Boolean,
    val offered: Int,
    val eaten: Int,
    val poop: PoopStatus,
    val shed: ShedStatus,
    val latestTempC: Double?,
    val latestHumidity: Int?,
    val entryCount: Int,
)

fun summarizeDay(date: LocalDate, entries: List<LogEntry>, zone: ZoneId): DaySummary {
    val day = entries.filter { it.localDate(zone) == date }.sortedByDescending { it.timestamp }
    val feedings = day.filter { it.offeredCount != null }
    return DaySummary(
        date = date,
        fed = feedings.any { (it.eatenCount ?: 0) > 0 },
        offered = feedings.sumOf { it.offeredCount ?: 0 },
        eaten = feedings.sumOf { it.eatenCount ?: 0 },
        poop = day.maxOfOrNull { it.poop } ?: PoopStatus.NONE,
        shed = day.firstOrNull { it.shed != ShedStatus.NONE }?.shed ?: ShedStatus.NONE,
        latestTempC = day.firstNotNullOfOrNull { it.temperatureC },
        latestHumidity = day.firstNotNullOfOrNull { it.humidityPct },
        entryCount = day.size,
    )
}

data class FeedingStats(
    val feedings: Int,
    val offered: Int,
    val eaten: Int,
    val refusals: Int,
    val acceptanceRate: Double?,
)

fun feedingStats(entries: List<LogEntry>): FeedingStats {
    val f = entries.filter { it.offeredCount != null }
    val offered = f.sumOf { it.offeredCount ?: 0 }
    val eaten = f.sumOf { it.eatenCount ?: 0 }
    return FeedingStats(
        feedings = f.size,
        offered = offered,
        eaten = eaten,
        refusals = f.count { it.refused() },
        acceptanceRate = if (offered == 0) null else eaten.toDouble() / offered,
    )
}

fun lastMatching(entries: List<LogEntry>, predicate: (LogEntry) -> Boolean): LogEntry? =
    entries.filter(predicate).maxByOrNull { it.timestamp }

fun daysSince(timestamp: Long?, today: LocalDate, zone: ZoneId): Int? {
    timestamp ?: return null
    val d = Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate()
    return ChronoUnit.DAYS.between(d, today).toInt()
}

fun SupplyItem.isLow(): Boolean = lowThreshold != null && quantity <= lowThreshold
