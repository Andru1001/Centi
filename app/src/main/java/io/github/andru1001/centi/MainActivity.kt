package io.github.andru1001.centi

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andru1001.centi.settings.ThemeMode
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
        val settings = (application as CentiApp).container.settings
        setContent {
            val mode by settings.themeMode.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val dark = when (mode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            LaunchedEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT,
                    ) { dark },
                    navigationBarStyle = SystemBarStyle.auto(0xE6FFFFFF.toInt(), 0x801B1B1B.toInt()) { dark },
                )
            }
            CentiTheme(darkTheme = dark) {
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
