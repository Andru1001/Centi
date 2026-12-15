package io.github.andru1001.centi

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.andru1001.centi.ui.navigation.CentiNavHost
import io.github.andru1001.centi.ui.theme.CentiTheme

class MainActivity : ComponentActivity() {
    private var pendingEventId by mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            pendingEventId = intent.eventIdOrNull()
        }
        setContent {
            CentiTheme {
                CentiNavHost(
                    pendingEventId = pendingEventId,
                    onPendingEventConsumed = { pendingEventId = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingEventId = intent.eventIdOrNull()
    }

    private fun Intent?.eventIdOrNull(): Long? {
        val id = this?.getLongExtra(EXTRA_EVENT_ID, -1L) ?: -1L
        return if (id > 0L) id else null
    }

    companion object {
        const val EXTRA_EVENT_ID = "eventId"
    }
}
