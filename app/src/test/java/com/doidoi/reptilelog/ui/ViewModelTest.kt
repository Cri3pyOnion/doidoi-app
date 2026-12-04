package com.doidoi.reptilelog.ui

import com.doidoi.reptilelog.ZONE
import com.doidoi.reptilelog.data.db.LogEntry
import com.doidoi.reptilelog.data.db.PoopStatus
import com.doidoi.reptilelog.data.db.ShedStatus
import com.doidoi.reptilelog.data.db.SupplyItem
import com.doidoi.reptilelog.domain.EntryKind
import com.doidoi.reptilelog.domain.FormError
import com.doidoi.reptilelog.domain.GreetingPeriod
import com.doidoi.reptilelog.memoryDb
import com.doidoi.reptilelog.repo
import com.doidoi.reptilelog.ts
import com.doidoi.reptilelog.ui.entry.EntryEditorViewModel
import com.doidoi.reptilelog.ui.history.HistoryViewModel
import com.doidoi.reptilelog.ui.overview.OverviewViewModel
import com.doidoi.reptilelog.ui.pet.computeStats
import com.doidoi.reptilelog.ui.supplies.SuppliesViewModel
import com.doidoi.reptilelog.ui.supplies.sortSupplies
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ViewModelTest {
    private val db = memoryDb()
    private val r = repo(db)
    private val now = ts(2026, 9, 7, 22, 14)
    private val clock = Clock.fixed(java.time.Instant.ofEpochMilli(now), ZONE)

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() { Dispatchers.resetMain(); db.close() }

    private fun <T> await(timeoutMs: Long = 5000, block: suspend () -> T?): T = runBlocking {
        withTimeout(timeoutMs) {
            var v: T? = block()
            while (v == null) { kotlinx.coroutines.delay(20); v = block() }
            v
        }
    }

    @Test fun editor_saveValid_persists() {
        val vm = EntryEditorViewModel(r, 0, null, clock = { now }, zone = ZONE)
        vm.update { it.copy(offered = "5", eaten = "3") }
        var saved = false
        vm.save { saved = true }
        await { if (saved) true else null }
        val all = runBlocking { r.entries.getAll() }
        assertEquals(1, all.size); assertEquals(5, all[0].offeredCount); assertEquals(3, all[0].eatenCount)
    }

    @Test fun editor_eatenExceeds_doesNotPersist_exposesError() {
        val vm = EntryEditorViewModel(r, 0, null, clock = { now }, zone = ZONE)
        vm.update { it.copy(offered = "2", eaten = "5") }
        vm.save { }
        assertEquals(setOf(FormError.EATEN_EXCEEDS_OFFERED), vm.errors.value)
        assertTrue(runBlocking { r.entries.getAll() }.isEmpty())
    }

    @Test fun editor_editExisting_loadsForm() {
        val id = runBlocking { r.entries.upsert(LogEntry(timestamp = now - 1000, offeredCount = 5)) }
        val vm = EntryEditorViewModel(r, id, null, clock = { now }, zone = ZONE)
        await { if (vm.loaded.value) true else null }
        assertEquals("5", vm.form.value.offered)
    }

    @Test fun editor_initialEpochDay_setsTimestampOnThatDay_neverFuture() {
        val yesterday = LocalDate.of(2026, 9, 6)
        val vm = EntryEditorViewModel(r, 0, yesterday.toEpochDay(), clock = { now }, zone = ZONE)
        assertEquals(ts(2026, 9, 6, 22, 14), vm.form.value.timestamp)
        val future = EntryEditorViewModel(r, 0, LocalDate.of(2026, 9, 9).toEpochDay(), clock = { now }, zone = ZONE)
        assertEquals(now, future.form.value.timestamp)
    }

    @Test fun overview_greetingEvening_selectYesterday_lowSupplies() {
        runBlocking {
            r.entries.upsert(LogEntry(timestamp = ts(2026, 9, 6, 9), poop = PoopStatus.NORMAL))
            r.entries.upsert(LogEntry(timestamp = ts(2026, 9, 7, 9), offeredCount = 3, eatenCount = 3))
            r.supplies.upsert(SupplyItem(name = "钙粉", quantity = 1, unit = "瓶", lowThreshold = 1, updatedAt = 0))
            r.supplies.upsert(SupplyItem(name = "蟋蟀", quantity = 50, unit = "只", lowThreshold = 10, updatedAt = 0))
        }
        val vm = OverviewViewModel(r, clock)
        await { vm.state.value.takeIf { it.dayEntries.isNotEmpty() } }
        assertEquals(GreetingPeriod.EVENING, vm.state.value.greeting)
        assertTrue(vm.state.value.summary.fed)
        assertEquals(listOf("钙粉"), vm.state.value.lowSupplies.map { it.name })
        vm.select(LocalDate.of(2026, 9, 6))
        await { vm.state.value.takeIf { it.selected == LocalDate.of(2026, 9, 6) && it.dayEntries.size == 1 && it.dayEntries[0].poop == PoopStatus.NORMAL } }
    }

    @Test fun overview_recentCappedAt5() {
        runBlocking { repeat(8) { r.entries.upsert(LogEntry(timestamp = now - it * 1000L, note = "n$it")) } }
        val vm = OverviewViewModel(r, clock)
        await { vm.state.value.recent.takeIf { it.isNotEmpty() } }
        assertEquals(5, vm.state.value.recent.size)
    }

    @Test fun history_monthAndFilter() {
        runBlocking {
            r.entries.upsert(LogEntry(timestamp = ts(2026, 9, 1), offeredCount = 2))
            r.entries.upsert(LogEntry(timestamp = ts(2026, 9, 3), poop = PoopStatus.NORMAL))
            r.entries.upsert(LogEntry(timestamp = ts(2026, 8, 31, 23, 59), poop = PoopStatus.NORMAL))
        }
        val vm = HistoryViewModel(r, clock)
        await { vm.state.value.days.takeIf { it.size == 2 } }
        vm.setFilter(EntryKind.FEEDING)
        await { vm.state.value.days.takeIf { it.size == 1 && it[0].first == LocalDate.of(2026, 9, 1) } }
        vm.setFilter(null); vm.setMonth(YearMonth.of(2026, 8))
        await { vm.state.value.days.takeIf { it.size == 1 && it[0].first == LocalDate.of(2026, 8, 31) } }
    }

    @Test fun petStats() {
        val list = listOf(
            LogEntry(timestamp = ts(2026, 9, 5), offeredCount = 5, eatenCount = 4),
            LogEntry(timestamp = ts(2026, 9, 6), shed = ShedStatus.PRE_SHED),
            LogEntry(timestamp = ts(2026, 8, 20), shed = ShedStatus.COMPLETE),
            LogEntry(timestamp = ts(2026, 7, 1), offeredCount = 10, eatenCount = 0),
        )
        val s = computeStats(list, clock)
        assertEquals(2, s.daysSinceFeeding)
        assertEquals(ShedStatus.COMPLETE, s.lastShed!!.shed)
        assertEquals(5, s.last30.offered)
        assertEquals(0, s.last30.refusals)
        assertNull(s.lastPoop)
    }

    @Test fun supplies_clampAndSort() {
        val vm = SuppliesViewModel(r) { 1L }
        val item = SupplyItem(id = 1, name = "a", quantity = 0, unit = "", updatedAt = 0)
        runBlocking { r.supplies.upsert(item) }
        vm.adjust(item, -1)
        await { runBlocking { r.supplies.getAll() }.firstOrNull()?.takeIf { it.updatedAt == 1L } }
        assertEquals(0, runBlocking { r.supplies.getAll() }[0].quantity)
        val sorted = sortSupplies(listOf(
            SupplyItem(1, "b", 50, "", 10, "", 0), SupplyItem(2, "z", 1, "", 5, "", 0), SupplyItem(3, "a", 50, "", null, "", 0),
        ))
        assertEquals(listOf("z", "a", "b"), sorted.map { it.name })
    }

    @Test fun deleteRemovesEntry() {
        val id = runBlocking { r.entries.upsert(LogEntry(timestamp = now, note = "x")) }
        val vm = HistoryViewModel(r, clock)
        vm.delete(runBlocking { r.entries.byId(id)!! })
        await { if (runBlocking { r.entries.getAll() }.isEmpty()) true else null }
    }

    @Test fun firstFlowEmits() { assertTrue(runBlocking { r.entries.observeAll().first() }.isEmpty()) }
}
