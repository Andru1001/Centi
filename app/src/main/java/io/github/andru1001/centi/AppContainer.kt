package io.github.andru1001.centi

import android.content.Context
import androidx.room.Room
import io.github.andru1001.centi.data.AppDatabase
import io.github.andru1001.centi.data.CourseRepository
import io.github.andru1001.centi.data.EventDao
import io.github.andru1001.centi.data.EventRepository
import io.github.andru1001.centi.data.MIGRATION_1_2
import io.github.andru1001.centi.data.MIGRATION_2_3
import io.github.andru1001.centi.data.SeedCallback
import io.github.andru1001.centi.files.AttachmentStore
import io.github.andru1001.centi.reminders.NotificationHelper
import io.github.andru1001.centi.reminders.ReminderScheduler
import io.github.andru1001.centi.settings.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** DI manual. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database: AppDatabase =
        Room.databaseBuilder(appContext, AppDatabase::class.java, "centi.db")
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
            .addCallback(SeedCallback)
            .build()
    val eventDao: EventDao = database.eventDao()

    val settings = AppSettings(appContext)

    val notificationHelper = NotificationHelper(appContext)
    val reminderScheduler = ReminderScheduler(
        appContext, notificationHelper,
        weighted = { settings.weightedReminders.value },
        startNudges = { settings.startNudges.value },
    )
    val attachmentStore = AttachmentStore(appContext)
    val repository = EventRepository(
        database, eventDao, database.subtaskDao(), database.attachmentDao(), attachmentStore, reminderScheduler,
    )
    val courseRepository = CourseRepository(
        database, database.courseDao(), database.cycleDao(), eventDao,
        database.classSessionDao(), database.attachmentDao(), attachmentStore,
    )

    /** Limpia archivos huérfanos de cierres inesperados. */
    suspend fun sweepAttachments() {
        attachmentStore.sweep(database.attachmentDao().getAllFileNames().toSet())
    }

    /** Cambia el ajuste y reprograma los avisos con las nuevas reglas. */
    fun setStartNudges(value: Boolean) {
        settings.setStartNudges(value)
        applicationScope.launch { repository.rescheduleAll() }
    }

    fun setWeightedReminders(value: Boolean) {
        settings.setWeightedReminders(value)
        applicationScope.launch { repository.rescheduleAll() }
    }
}
