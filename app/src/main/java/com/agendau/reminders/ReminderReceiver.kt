package com.agendau.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.agendau.AgendaApp
import com.agendau.MainActivity
import com.agendau.util.Permissions
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != ACTION_REMIND && action != ACTION_MARK_DONE) return
        val container = (context.applicationContext as AgendaApp).container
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
                            if (event != null && !event.completed) {
                                container.notificationHelper.show(event, offset)
                            }
                        }
                    }
                    ACTION_MARK_DONE -> container.repository.setCompleted(eventId, true)
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_REMIND = "com.agendau.action.REMIND"
        const val ACTION_MARK_DONE = "com.agendau.action.MARK_DONE"
        const val EXTRA_OFFSET = "offset"
        const val TEST_EVENT_ID = -1L
    }
}
