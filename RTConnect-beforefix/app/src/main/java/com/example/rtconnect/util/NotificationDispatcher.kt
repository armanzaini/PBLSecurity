package com.example.rtconnect.util

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.rtconnect.data.model.AppNotification

/**
 * Satu pintu untuk menampilkan notifikasi status bar di sisi PENERIMA.
 * - Hanya notifikasi yang belum dibaca dan belum pernah dimunculkan.
 * - Notifikasi yang masuk saat user logout akan muncul ketika user login kembali.
 * - Login pertama kali (belum ada baseline) hanya mencatat data lama tanpa membanjiri status bar.
 */
object NotificationDispatcher {
    private const val MAX_POPUPS_PER_RUN = 5
    private val lock = Any()

    private fun baselineKey(userId: String) = "push_baseline_v2_$userId"

    fun hasPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun dispatch(context: Context, userId: String, notifications: List<AppNotification>) {
        if (userId.isBlank() || !hasPermission(context)) return
        val appCtx = context.applicationContext

        synchronized(lock) {
            val prefs = appCtx.getSharedPreferences(
                AnnouncementSyncScheduler.PUSH_PREFS_NAME,
                Context.MODE_PRIVATE
            )
            val pushedKey = AnnouncementSyncScheduler.pushedKeyForUser(userId)
            val pushed = HashSet(prefs.getStringSet(pushedKey, emptySet()) ?: emptySet())
            val hasBaseline = prefs.getBoolean(baselineKey(userId), false)

            if (!hasBaseline) {
                // Data belum termuat -> tunggu; jangan buat baseline dari daftar kosong.
                if (notifications.isEmpty()) return
                notifications.forEach { pushed.add(it.id) }
                prefs.edit()
                    .putStringSet(pushedKey, pushed)
                    .putBoolean(baselineKey(userId), true)
                    .commit()
                return
            }

            val fresh = notifications.filter { !it.isRead && it.id !in pushed }
            if (fresh.isEmpty()) return

            fresh.take(MAX_POPUPS_PER_RUN).forEach { NotificationHelper.showForNotification(appCtx, it) }
            fresh.forEach { pushed.add(it.id) }
            prefs.edit().putStringSet(pushedKey, pushed).commit()
        }
    }
}
