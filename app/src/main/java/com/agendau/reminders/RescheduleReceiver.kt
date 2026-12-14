package com.agendau.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.agendau.AgendaApp
import kotlinx.coroutines.launch

class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in ACTIONS) return
        val container = (context.applicationContext as AgendaApp).container
        val pending = goAsync()
        container.applicationScope.launch {
            try {
                container.repository.rescheduleAll()
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private val ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
        )
    }
}
