package com.agendau

import android.content.Context
import androidx.room.Room
import com.agendau.data.AppDatabase
import com.agendau.data.EventDao
import com.agendau.data.EventRepository
import com.agendau.reminders.NotificationHelper
import com.agendau.reminders.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** DI manual. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database: AppDatabase =
        Room.databaseBuilder(appContext, AppDatabase::class.java, "agenda-u.db").build()
    val eventDao: EventDao = database.eventDao()

    val notificationHelper = NotificationHelper(appContext)
    val reminderScheduler = ReminderScheduler(appContext, notificationHelper)
    val repository = EventRepository(eventDao, reminderScheduler)
}
