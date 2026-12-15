package io.github.andru1001.centi.reminders

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import io.github.andru1001.centi.MainActivity
import io.github.andru1001.centi.R
import io.github.andru1001.centi.data.Course
import io.github.andru1001.centi.data.Event
import io.github.andru1001.centi.util.DateFormats
import io.github.andru1001.centi.util.ValueFormats
import io.github.andru1001.centi.util.valueLabel

class NotificationHelper(private val context: Context) {

    fun createChannels() {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.channel_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply { description = context.getString(R.string.channel_description) },
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_START_ID,
                context.getString(R.string.channel_start_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { description = context.getString(R.string.channel_start_description) },
        )
    }

    /** "Hoy es buen día para empezar": aviso de trabajos (nunca de clases). */
    @SuppressLint("MissingPermission")
    fun showStart(event: Event, course: Course?) {
        val requestCode = requestCode(event.id, START_CODE)
        val weight = event.value?.let { " (${ValueFormats.number(it)}%)" }.orEmpty()
        val text = context.getString(R.string.notif_start_text, event.title, course?.name ?: context.getString(R.string.notif_start_course_fallback)) + weight
        val openIntent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(MainActivity.EXTRA_EVENT_ID, event.id)
        val contentPi = PendingIntent.getActivity(
            context, requestCode, openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_START_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.notif_start_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentPi)
            .build()
        NotificationManagerCompat.from(context).notify(requestCode, notification)
    }

    @SuppressLint("MissingPermission")
    fun show(event: Event, course: Course?, offset: Int) {
        val requestCode = requestCode(event.id, offset)
        val title = when (offset) {
            1 -> context.getString(R.string.notif_tomorrow, event.title)
            7 -> context.getString(R.string.notif_in_week, event.title)
            else -> context.getString(R.string.notif_in_days, offset, event.title)
        }
        val text = listOf(
            event.type.badgeText,
            course?.shortName.orEmpty(),
            event.valueLabel().orEmpty(),
            "${DateFormats.longDate(event.dueDate)} ${DateFormats.time(event.dueMinuteOfDay)}",
        ).filter { it.isNotBlank() }.joinToString(" · ")

        val openIntent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(MainActivity.EXTRA_EVENT_ID, event.id)
        val contentPi = PendingIntent.getActivity(
            context, requestCode, openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val doneIntent = Intent(context, ReminderReceiver::class.java)
            .setAction(ReminderReceiver.ACTION_MARK_DONE)
            .putExtra(MainActivity.EXTRA_EVENT_ID, event.id)
        val donePi = PendingIntent.getBroadcast(
            context, requestCode, doneIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPi)
            .addAction(0, context.getString(R.string.notif_mark_done), donePi)
            .build()
        NotificationManagerCompat.from(context).notify(requestCode, notification)
    }

    @SuppressLint("MissingPermission")
    fun showTest() {
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.notif_test_title))
            .setContentText(context.getString(R.string.notif_test_text))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(TEST_REQUEST_CODE, notification)
    }

    fun cancel(id: Int) {
        NotificationManagerCompat.from(context).cancel(id)
    }

    companion object {
        const val CHANNEL_ID = "recordatorios"
        const val CHANNEL_START_ID = "empezar"
        const val START_CODE = 5
        const val TEST_REQUEST_CODE = Int.MAX_VALUE

        fun requestCode(eventId: Long, offset: Int): Int = (eventId * 10 + offset).toInt()
    }
}
