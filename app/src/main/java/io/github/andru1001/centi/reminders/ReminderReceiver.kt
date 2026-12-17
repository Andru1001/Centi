package io.github.andru1001.centi.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.andru1001.centi.CentiApp
import io.github.andru1001.centi.MainActivity
import io.github.andru1001.centi.util.Permissions
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != ACTION_REMIND && action != ACTION_MARK_DONE && action != ACTION_START) return
        val container = (context.applicationContext as CentiApp).container
        val eventId = intent.getLongExtra(MainActivity.EXTRA_EVENT_ID, -1L)
        val offset = intent.getIntExtra(EXTRA_OFFSET, 1)
        val pending = goAsync()
        container.applicationScope.launch {
            try {
                when (action) {
                    ACTION_REMIND -> {
                        if (!Permissions.notificationsEnabled(context)) return@launch
                        if (eventId == TEST_EVENT_ID) {
                            container.notificationHelper.showTest()
                        } else {
                            val event = container.repository.getById(eventId)
                            if (event != null && !event.isDone) {
                                val course = event.courseId?.let { container.courseRepository.getCourse(it) }
                                container.notificationHelper.show(event, course, offset)
                            }
                        }
                    }
                    ACTION_START -> {
                        if (!Permissions.notificationsEnabled(context)) return@launch
                        val event = container.repository.getById(eventId)
                        if (event != null && !event.isDone) {
                            val course = event.courseId?.let { container.courseRepository.getCourse(it) }
                            container.notificationHelper.showStart(event, course)
                        }
                    }
                    ACTION_MARK_DONE -> container.repository.markDoneById(eventId)
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_REMIND = "io.github.andru1001.centi.action.REMIND"
        const val ACTION_START = "io.github.andru1001.centi.action.START"
        const val ACTION_MARK_DONE = "io.github.andru1001.centi.action.MARK_DONE"
        const val EXTRA_OFFSET = "offset"
        const val TEST_EVENT_ID = -1L
    }
}
