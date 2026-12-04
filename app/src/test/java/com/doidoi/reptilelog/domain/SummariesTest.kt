package com.doidoi.reptilelog.domain

import com.doidoi.reptilelog.ZONE
import com.doidoi.reptilelog.data.db.LogEntry
import com.doidoi.reptilelog.data.db.NoteTag
import com.doidoi.reptilelog.data.db.PoopStatus
import com.doidoi.reptilelog.data.db.ShedStatus
import com.doidoi.reptilelog.data.db.SupplyItem
import com.doidoi.reptilelog.entry
import com.doidoi.reptilelog.ts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class SummariesTest {
    @Test fun entryAt2359_and_entryAt0001_groupIntoDifferentDays() {
        val a = entry(ts(2026, 9, 6, 23, 59), id = 1)
        val b = entry(ts(2026, 9, 7, 0, 1), id = 2)
        val g = groupByDay(listOf(a, b), ZONE)
        assertEquals(listOf(LocalDate.of(2026, 9, 7), LocalDate.of(2026, 9, 6)), g.map { it.first })
    }

    @Test fun groupByDay_ordersDaysDescending_entriesDescending() {
        val e = listOf(entry(ts(2026, 9, 6, 8), 1), entry(ts(2026, 9, 6, 20), 2), entry(ts(2026, 9, 7, 9), 3))
        val g = groupByDay(e, ZONE)
        assertEquals(listOf(3L), g[0].second.map { it.id })
        assertEquals(listOf(2L, 1L), g[1].second.map { it.id })
    }

    @Test fun dayBounds_endIsNextMidnight() {
        val (s, e) = dayBounds(LocalDate.of(2026, 9, 6), ZONE)
        assertEquals(86_400_000L, e - s)
        assertEquals(ts(2026, 9, 6, 0, 0), s)
    }

    @Test fun leftover_isOfferedMinusEaten() {
        assertEquals(2, entry(1, offered = 5, eaten = 3).leftoverCount())
        assertNull(entry(1, offered = 5).leftoverCount())
    }

    @Test fun refused_trueOnlyWhenOfferedPositiveAndEatenZero() {
        assertTrue(entry(1, offered = 5, eaten = 0).refused())
        assertFalse(entry(1, offered = 0, eaten = 0).refused())
        assertFalse(entry(1, offered = 5, eaten = 1).refused())
        assertFalse(entry(1, offered = 5).refused())
    }

    @Test fun summarizeDay_takesWorstPoop_newestShed_newestClimate() {
        val d = LocalDate.of(2026, 9, 6)
        val list = listOf(
            LogEntry(timestamp = ts(2026, 9, 6, 8), poop = PoopStatus.ABNORMAL, shed = ShedStatus.PRE_SHED, temperatureC = 25.0),
            LogEntry(timestamp = ts(2026, 9, 6, 20), poop = PoopStatus.NORMAL, shed = ShedStatus.COMPLETE, temperatureC = 28.5, humidityPct = 40),
            LogEntry(timestamp = ts(2026, 9, 7, 1), poop = PoopStatus.NORMAL, temperatureC = 30.0),
        )
        val s = summarizeDay(d, list, ZONE)
        assertEquals(PoopStatus.ABNORMAL, s.poop)
        assertEquals(ShedStatus.COMPLETE, s.shed)
        assertEquals(28.5, s.latestTempC!!, 0.0)
        assertEquals(40, s.latestHumidity)
        assertEquals(2, s.entryCount)
    }

    @Test fun feedingStats_acceptanceRate() {
        val f = feedingStats(listOf(entry(1, offered = 5, eaten = 3), entry(2, offered = 4, eaten = 0)))
        assertEquals(2, f.feedings); assertEquals(9, f.offered); assertEquals(3, f.eaten); assertEquals(1, f.refusals)
        assertEquals(3.0 / 9, f.acceptanceRate!!, 1e-9)
    }

    @Test fun feedingStats_noFeedings_rateNull() = assertNull(feedingStats(emptyList()).acceptanceRate)

    @Test fun kinds_detectsEachKind() {
        assertEquals(setOf(EntryKind.FEEDING), entry(1, offered = 1).kinds())
        assertEquals(setOf(EntryKind.POOP), LogEntry(timestamp = 1, poop = PoopStatus.NORMAL).kinds())
        assertEquals(setOf(EntryKind.SHED), LogEntry(timestamp = 1, shed = ShedStatus.STUCK).kinds())
        assertEquals(setOf(EntryKind.CLIMATE), LogEntry(timestamp = 1, humidityPct = 30).kinds())
        assertEquals(setOf(EntryKind.NOTE), LogEntry(timestamp = 1, tags = setOf(NoteTag.ACTIVE)).kinds())
        assertTrue(LogEntry(timestamp = 1, note = "  ").kinds().isEmpty())
    }

    @Test fun daysSince_yesterday_is1_null_isNull() {
        assertEquals(1, daysSince(ts(2026, 9, 6, 23), LocalDate.of(2026, 9, 7), ZONE))
        assertNull(daysSince(null, LocalDate.of(2026, 9, 7), ZONE))
    }

    @Test fun greetingFor_boundaries() {
        assertEquals(GreetingPeriod.MORNING, greetingFor(LocalTime.of(5, 0)))
        assertEquals(GreetingPeriod.MORNING, greetingFor(LocalTime.of(11, 59)))
        assertEquals(GreetingPeriod.AFTERNOON, greetingFor(LocalTime.of(12, 0)))
        assertEquals(GreetingPeriod.EVENING, greetingFor(LocalTime.of(18, 0)))
        assertEquals(GreetingPeriod.EVENING, greetingFor(LocalTime.of(4, 59)))
    }

    @Test fun weekStrip_has7_todayInMiddle() {
        val t = LocalDate.of(2026, 9, 14)
        val w = weekStrip(t)
        assertEquals(7, w.size); assertEquals(t, w[3]); assertEquals(LocalDate.of(2026, 9, 11), w[0])
    }

    @Test fun isLow_rules() {
        assertFalse(SupplyItem(name = "a", quantity = 0, unit = "", lowThreshold = null, updatedAt = 0).isLow())
        assertTrue(SupplyItem(name = "a", quantity = 5, unit = "", lowThreshold = 5, updatedAt = 0).isLow())
        assertFalse(SupplyItem(name = "a", quantity = 6, unit = "", lowThreshold = 5, updatedAt = 0).isLow())
    }
}
