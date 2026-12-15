package com.example.rtconnect.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            SessionManager.init(context.applicationContext)
            val savedSession = SessionManager.getValidSession(context.applicationContext)
            if (SessionManager.shouldReceiveBackgroundNotifications(savedSession)) {
                AnnouncementSyncScheduler.startPolling(context.applicationContext)
            }
        }
    }
}

