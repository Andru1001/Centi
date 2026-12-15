package io.github.andru1001.centi

import android.content.Context
import androidx.room.Room
import io.github.andru1001.centi.data.AppDatabase
import io.github.andru1001.centi.data.EventDao
import io.github.andru1001.centi.data.EventRepository
import io.github.andru1001.centi.reminders.NotificationHelper
import io.github.andru1001.centi.reminders.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** DI manual. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database: AppDatabase =
        Room.databaseBuilder(appContext, AppDatabase::class.java, "centi.db").build()
    val eventDao: EventDao = database.eventDao()

    val cycleSettings = io.github.andru1001.centi.settings.CycleSettings(appContext)

    val notificationHelper = NotificationHelper(appContext)
    val reminderScheduler = ReminderScheduler(appContext, notificationHelper)
    val repository = EventRepository(eventDao, reminderScheduler)
}
