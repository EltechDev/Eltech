package com.rozetka.epolitech.weights
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
class NotificationSettingsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == "com.rozetka.epolitech.NOTIFICATION_SETTINGS_CHANGED") MessagePollingWorker.schedule(context)
    }
}
