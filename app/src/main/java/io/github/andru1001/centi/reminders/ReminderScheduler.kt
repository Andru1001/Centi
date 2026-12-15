package io.github.andru1001.centi.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import io.github.andru1001.centi.MainActivity
import io.github.andru1001.centi.data.Event
import java.time.Instant
import java.time.ZoneId

class ReminderScheduler(
    private val context: Context,
    private val notificationHelper: NotificationHelper,
    private val weighted: () -> Boolean,
) {
    private val alarmManager: AlarmManager = context.getSystemService(AlarmManager::class.java)

    fun schedule(event: Event) {
        cancelAlarms(event.id)
        if (event.isDone) return
        val offsets = reminderOffsets(event.type, event.valueKind, event.value, weighted())
        val triggers = computeTriggers(event.dueDate, offsets, Instant.now(), ZoneId.systemDefault())
        for ((offset, instant) in triggers) {
            val intent = reminderIntent()
                .putExtra(MainActivity.EXTRA_EVENT_ID, event.id)
                .putExtra(ReminderReceiver.EXTRA_OFFSET, offset)
            val pi = PendingIntent.getBroadcast(
                context,
                NotificationHelper.requestCode(event.id, offset),
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            setAlarm(instant.toEpochMilli(), pi)
        }
    }

    fun cancel(eventId: Long) {
        cancelAlarms(eventId)
        for (offset in ALL_REMINDER_OFFSETS) {
            notificationHelper.cancel(NotificationHelper.requestCode(eventId, offset))
        }
    }

    fun rescheduleAll(events: List<Event>) {
        events.forEach { schedule(it) }
    }

    /** Programa una notificación de prueba dentro de 1 minuto. */
    fun scheduleTest() {
        val intent = reminderIntent()
            .putExtra(MainActivity.EXTRA_EVENT_ID, ReminderReceiver.TEST_EVENT_ID)
        val pi = PendingIntent.getBroadcast(
            context,
            NotificationHelper.TEST_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        setAlarm(System.currentTimeMillis() + 60_000L, pi)
    }

    private fun reminderIntent(): Intent =
        Intent(context, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_REMIND)

    private fun cancelAlarms(eventId: Long) {
        for (offset in ALL_REMINDER_OFFSETS) {
            val pi = PendingIntent.getBroadcast(
                context,
                NotificationHelper.requestCode(eventId, offset),
                reminderIntent(),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            )
            if (pi != null) {
                alarmManager.cancel(pi)
                pi.cancel()
            }
        }
    }

    private fun setAlarm(triggerAtMillis: Long, pi: PendingIntent) {
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        if (exact) {
            try {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
                return
            } catch (_: SecurityException) {
                // Cae al respaldo inexacto.
            }
        }
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
    }
}
