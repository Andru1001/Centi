package com.agendau

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.agendau.ui.settings.PermissionsScreen
import com.agendau.ui.theme.AgendaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AgendaTheme {
                PermissionsScreen(onBack = {})
            }
        }
    }

    companion object {
        const val EXTRA_EVENT_ID = "eventId"
    }
}
