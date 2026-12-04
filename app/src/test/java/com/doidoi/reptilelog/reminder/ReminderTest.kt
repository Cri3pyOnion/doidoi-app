package com.doidoi.reptilelog.reminder

import android.app.AlarmManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
class ReminderTest {
    private val sh = ZoneId.of("Asia/Shanghai")

    @Test fun nextTrigger_laterToday() {
        val now = ZonedDateTime.of(2026, 9, 7, 10, 0, 0, 0, sh)
        assertEquals(ZonedDateTime.of(2026, 9, 7, 20, 0, 0, 0, sh), ReminderScheduler.nextTrigger(now, LocalTime.of(20, 0)))
    }

    @Test fun nextTrigger_alreadyPassed_tomorrow() {
        val now = ZonedDateTime.of(2026, 9, 7, 21, 0, 0, 0, sh)
        assertEquals(LocalDate.of(2026, 9, 8), ReminderScheduler.nextTrigger(now, LocalTime.of(20, 0)).toLocalDate())
    }

    @Test fun nextTrigger_exactlyNow_tomorrow() {
        val now = ZonedDateTime.of(2026, 9, 7, 20, 0, 0, 0, sh)
        assertEquals(LocalDate.of(2026, 9, 8), ReminderScheduler.nextTrigger(now, LocalTime.of(20, 0)).toLocalDate())
    }

    @Test fun nextTrigger_acrossDstGap_isValid() {
        val berlin = ZoneId.of("Europe/Berlin")
        val now = ZonedDateTime.of(2026, 3, 29, 0, 30, 0, 0, berlin)
        val t = ReminderScheduler.nextTrigger(now, LocalTime.of(2, 30))
        assertEquals(LocalDate.of(2026, 3, 29), t.toLocalDate())
        assert(t.isAfter(now))
    }

    @Test fun schedule_setsAlarm_cancel_clears() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val am = ctx.getSystemService(AlarmManager::class.java)
        val s = ReminderScheduler(ctx)
        s.schedule(LocalTime.of(20, 0))
        assertNotNull(shadowOf(am).nextScheduledAlarm)
        s.cancel()
        assertNull(shadowOf(am).nextScheduledAlarm)
    }
}
