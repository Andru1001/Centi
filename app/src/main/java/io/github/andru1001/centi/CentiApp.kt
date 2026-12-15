package io.github.andru1001.centi

import android.app.Application
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class CentiApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.notificationHelper.createChannels()
        // Idempotente: cubre forzar detención o que el sistema mate la app.
        container.applicationScope.launch { container.repository.rescheduleAll() }
        container.applicationScope.launch(Dispatchers.IO) { container.sweepAttachments() }
    }
}
