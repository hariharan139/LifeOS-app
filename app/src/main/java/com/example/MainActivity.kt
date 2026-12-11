package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.core.configureAppCheck
import com.example.notifications.ReminderScheduler
import com.example.ui.LifeOSRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // CRITICAL: Configure Firebase App Check FIRST before any Firebase SDK calls or setContent.
        configureAppCheck(this, intent)

        // Ensure Android notification channel is registered for Smart Reminders.
        ReminderScheduler.ensureNotificationChannel(this)

        enableEdgeToEdge()
        setContent {
            LifeOSRoot()
        }
    }
}
