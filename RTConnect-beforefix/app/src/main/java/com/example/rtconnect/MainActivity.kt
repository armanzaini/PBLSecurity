package com.example.rtconnect

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import com.example.rtconnect.data.model.UserRole
import com.example.rtconnect.data.repository.AppRepository
import com.example.rtconnect.util.AnnouncementSyncScheduler
import com.example.rtconnect.util.NotificationHelper
import com.example.rtconnect.util.SessionManager

class MainActivity : ComponentActivity() {

    private val openPengumumanTrigger = mutableStateOf(0)

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val saved = SessionManager.getValidSession(this)
            if (SessionManager.shouldReceiveBackgroundNotifications(saved)) {
                AnnouncementSyncScheduler.startPolling(this)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                Color.TRANSPARENT,
                Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                Color.WHITE,
                Color.WHITE
            )
        )

        // Initialize SessionManager & restore active login session if valid
        SessionManager.init(applicationContext)
        SessionManager.getValidSession(this)?.let { savedProfile ->
            AppRepository.restoreSession(savedProfile)
            if (SessionManager.shouldReceiveBackgroundNotifications(savedProfile)) {
                AnnouncementSyncScheduler.startPolling(this)
            } else {
                AnnouncementSyncScheduler.stopPolling(this)
            }
        }

        if (intent?.getBooleanExtra(NotificationHelper.EXTRA_OPEN_PENGUMUMAN, false) == true) {
            openPengumumanTrigger.value += 1
            intent?.removeExtra(NotificationHelper.EXTRA_OPEN_PENGUMUMAN)
        }

        // Initialize heads-up notification channel
        NotificationHelper.createNotificationChannel(this)

        // Request runtime permission for Android 13+ (TIRAMISU)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        setContent {
            RTConnectApp(openPengumumanTrigger = openPengumumanTrigger.value)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(NotificationHelper.EXTRA_OPEN_PENGUMUMAN, false)) {
            openPengumumanTrigger.value += 1
            intent.removeExtra(NotificationHelper.EXTRA_OPEN_PENGUMUMAN)
        }
    }

    override fun onStop() {
        super.onStop()
        val saved = SessionManager.getValidSession(this)
        if (SessionManager.shouldReceiveBackgroundNotifications(saved)) {
            AnnouncementSyncScheduler.scheduleNextFastPoll(this, delaySeconds = 10L)
        }
    }
}
