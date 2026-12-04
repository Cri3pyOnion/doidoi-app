package com.doidoi.reptilelog.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.doidoi.reptilelog.R
import com.doidoi.reptilelog.data.db.FeederType
import com.doidoi.reptilelog.data.db.LogEntry
import com.doidoi.reptilelog.data.db.NoteTag
import com.doidoi.reptilelog.memoryDb
import com.doidoi.reptilelog.repo
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class DaoTest {
    private val db = memoryDb()
    private val r = repo(db)

    @After fun close() = db.close()

    @Test fun appNameResolves() {
        assertEquals("doidoi 记录", ApplicationProvider.getApplicationContext<Context>().getString(R.string.app_name))
    }

    @Config(qualifiers = "zh")
    @Test fun chineseStringsResolve() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("过往", ctx.getString(R.string.tab_history))
        assertEquals("豹纹守宫", ctx.getString(R.string.default_pet_species))
    }

    @Test fun upsertThenObserveBetween_returnsOnlyEntriesInRange_newestFirst() = runTest {
        listOf(1000L, 2000L, 2500L, 3000L).forEach { r.entries.upsert(LogEntry(timestamp = it, note = "x")) }
        val got = r.entries.observeBetween(1500, 3000).first().map { it.timestamp }
        assertEquals(listOf(2500L, 2000L), got)
    }

    @Test fun tagsRoundTrip() = runTest {
        val id = r.entries.upsert(LogEntry(timestamp = 1, tags = setOf(NoteTag.PUSHED_HIDE, NoteTag.APPETITE_POOR)))
        assertEquals(setOf(NoteTag.PUSHED_HIDE, NoteTag.APPETITE_POOR), r.entries.byId(id)!!.tags)
    }

    @Test fun nullClimateRoundTrip() = runTest {
        val id = r.entries.upsert(LogEntry(timestamp = 1, note = "n"))
        val e = r.entries.byId(id)!!
        assertNull(e.temperatureC); assertNull(e.humidityPct)
    }

    @Test fun ensureSeeded_insertsFourFeedersAndPetOnce() = runTest {
        r.ensureSeeded(); r.ensureSeeded()
        assertEquals(4, r.feeders.count())
        assertEquals(1L, r.pet.get()!!.id)
        assertEquals("doidoi", r.pet.get()!!.name)
    }

    @Test fun removeFeederType_referenced_archives() = runTest {
        val id = r.feeders.upsert(FeederType(name = "蟋蟀"))
        r.entries.upsert(LogEntry(timestamp = 1, feederTypeId = id, offeredCount = 3))
        r.removeFeederType(r.feeders.getAll().first { it.id == id })
        assertTrue(r.feeders.observeActive().first().none { it.id == id })
        assertTrue(r.feeders.getAll().first { it.id == id }.archived)
    }

    @Test fun removeFeederType_unreferenced_deletes() = runTest {
        val id = r.feeders.upsert(FeederType(name = "x"))
        r.removeFeederType(r.feeders.getAll().first { it.id == id })
        assertTrue(r.feeders.getAll().none { it.id == id })
    }
}
