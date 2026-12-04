package com.doidoi.reptilelog.domain

import com.doidoi.reptilelog.data.db.LogEntry
import com.doidoi.reptilelog.data.db.NoteTag
import com.doidoi.reptilelog.data.db.PoopStatus
import com.doidoi.reptilelog.data.db.ShedStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EntryFormTest {
    private val now = 1_800_000_000_000L
    private fun form(vararg mods: (EntryForm) -> EntryForm) = mods.fold(EntryForm(timestamp = now)) { f, m -> m(f) }
    private fun errors(f: EntryForm) = (f.validate(now) as Validation.Errors).errors
    private fun ok(f: EntryForm) = (f.validate(now) as Validation.Ok).entry

    @Test fun eatenGreaterThanOffered_error() =
        assertEquals(setOf(FormError.EATEN_EXCEEDS_OFFERED), errors(form({ it.copy(offered = "3", eaten = "5") })))

    @Test fun eatenWithoutOffered_error() =
        assertEquals(setOf(FormError.EATEN_WITHOUT_OFFERED), errors(form({ it.copy(eaten = "2") })))

    @Test fun offeredFiveEatenZero_ok_refused() {
        val e = ok(form({ it.copy(offered = "5", eaten = "0", calcium = true) }))
        assertTrue(e.refused()); assertTrue(e.calcium); assertEquals(5, e.leftoverCount())
    }

    @Test fun temperatureCommaDecimal_parses() {
        assertEquals(27.5, ok(form({ it.copy(temperature = "27,5") })).temperatureC!!, 0.0)
        assertEquals(27.5, ok(form({ it.copy(temperature = " 27.5 ") })).temperatureC!!, 0.0)
    }

    @Test fun temperatureOutOfRange() = assertEquals(setOf(FormError.TEMP_OUT_OF_RANGE), errors(form({ it.copy(temperature = "61") })))
    @Test fun temperatureGarbage() = assertEquals(setOf(FormError.TEMP_INVALID), errors(form({ it.copy(temperature = "1e3") })))
    @Test fun humidityOutOfRange() = assertEquals(setOf(FormError.HUMIDITY_OUT_OF_RANGE), errors(form({ it.copy(humidity = "101") })))
    @Test fun humidityInvalid() = assertEquals(setOf(FormError.HUMIDITY_INVALID), errors(form({ it.copy(humidity = "abc") })))
    @Test fun countNotNumeric() = assertEquals(setOf(FormError.OFFERED_INVALID), errors(form({ it.copy(offered = "-1") })))
    @Test fun allBlank_emptyEntry() = assertEquals(setOf(FormError.EMPTY_ENTRY), errors(form()))
    @Test fun whitespaceNoteOnly_emptyEntry() = assertEquals(setOf(FormError.EMPTY_ENTRY), errors(form({ it.copy(note = "   ") })))
    @Test fun tagsOnly_ok() { ok(form({ it.copy(tags = setOf(NoteTag.PUSHED_HIDE)) })) }
    @Test fun poopOnly_ok() { ok(form({ it.copy(poop = PoopStatus.NORMAL) })) }
    @Test fun futureTime_error() = assertTrue(FormError.FUTURE_TIME in errors(form({ it.copy(timestamp = now + 3_600_000, poop = PoopStatus.NORMAL) })))
    @Test fun noteTooLong_error() = assertTrue(FormError.NOTE_TOO_LONG in errors(form({ it.copy(note = "x".repeat(MAX_NOTE_LENGTH + 1)) })))

    @Test fun calciumWithoutFeeding_dropped() {
        val e = ok(form({ it.copy(calcium = true, poop = PoopStatus.NORMAL) }))
        assertEquals(false, e.calcium)
    }

    @Test fun fromEntry_roundTrips() {
        val e = LogEntry(
            id = 7, timestamp = now - 1000, feederTypeId = 2, offeredCount = 6, eatenCount = 4, calcium = true, vitamin = true,
            shed = ShedStatus.COMPLETE, poop = PoopStatus.NORMAL, temperatureC = 29.5, humidityPct = 45,
            tags = setOf(NoteTag.ACTIVE), note = "好",
        )
        assertEquals(Validation.Ok(e), EntryForm.from(e).validate(now))
        assertEquals("30", EntryForm.from(e.copy(temperatureC = 30.0)).temperature)
    }
}
