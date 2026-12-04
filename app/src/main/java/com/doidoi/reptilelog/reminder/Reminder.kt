package com.doidoi.reptilelog.reminder

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.doidoi.reptilelog.MainActivity
import com.doidoi.reptilelog.R
import com.doidoi.reptilelog.ReptileLogApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.ZonedDateTime

class ReminderScheduler(private val context: Context) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    private fun pendingIntent(): PendingIntent = PendingIntent.getBroadcast(
        context, REQUEST_CODE,
        Intent(context, ReminderReceiver::class.java).setAction(ACTION_REMIND),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun schedule(time: LocalTime) {
        val trigger = nextTrigger(ZonedDateTime.now(), time).toInstant().toEpochMilli()
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pendingIntent())
    }

    fun cancel() = alarmManager.cancel(pendingIntent())

    companion object {
        const val ACTION_REMIND = "com.doidoi.reptilelog.action.REMIND"
        const val CHANNEL_ID = "daily_reminder"
        private const val REQUEST_CODE = 1001
        private const val NOTIFICATION_ID = 1

        /** Today at [time] if strictly after [now], else tomorrow at [time]. Handles DST gaps via ZonedDateTime. */
        fun nextTrigger(now: ZonedDateTime, time: LocalTime): ZonedDateTime {
            val today = now.toLocalDate().atTime(time).atZone(now.zone)
            return if (today.isAfter(now)) today else now.toLocalDate().plusDays(1).atTime(time).atZone(now.zone)
        }

        fun ensureChannel(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, context.getString(R.string.reminder_channel), NotificationManager.IMPORTANCE_DEFAULT),
            )
        }

        fun showNotification(context: Context) {
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) return
            ensureChannel(context)
            val open = PendingIntent.getActivity(
                context, 0,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE,
            )
            val n = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(context.getString(R.string.app_name))
                .setContentText(context.getString(R.string.reminder_text))
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, n)
        }

        /** Re-arm from stored settings (after an alarm fires, reboot or app update). */
        suspend fun rescheduleFromSettings(context: Context) {
            val app = context.applicationContext as ReptileLogApp
            val settings = app.container.settings
            val enabled = settings.reminderEnabled.first()
            val time = settings.reminderTime.first()
            val s = ReminderScheduler(context)
            if (enabled) s.schedule(time) else s.cancel()
        }

        /** Run [block] off the main thread while keeping the receiver alive (goAsync). */
        fun BroadcastReceiver.runAsync(block: suspend () -> Unit) {
            val pending = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try { block() } finally { pending.finish() }
            }
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ReminderScheduler.ACTION_REMIND) return
        ReminderScheduler.showNotification(context)
        with(ReminderScheduler) { runAsync { rescheduleFromSettings(context) } }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED ->
                with(ReminderScheduler) { runAsync { rescheduleFromSettings(context) } }
        }
    }
}
