package com.example.rtconnect.util

import android.content.Context
import androidx.core.app.NotificationManagerCompat

/**
 * Menyimpan status "sudah dibaca" notifikasi secara permanen per akun (SharedPreferences),
 * sehingga tetap diingat setelah logout/login maupun aplikasi ditutup.
 */
object NotificationStateStore {
    private const val PREF_NAME = "rtconnect_notif_state"

    @Volatile
    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    fun isReady(): Boolean = appContext != null

    private fun prefs() = appContext?.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    private fun key(userId: String) = "read_ids_$userId"

    fun getReadIds(userId: String): Set<String> {
        if (userId.isBlank()) return emptySet()
        val stored = prefs()?.getStringSet(key(userId), emptySet()) ?: return emptySet()
        return HashSet(stored)
    }

    @Synchronized
    fun addReadIds(userId: String, ids: Collection<String>) {
        if (userId.isBlank() || ids.isEmpty()) return
        val p = prefs() ?: return
        val merged = HashSet(p.getStringSet(key(userId), emptySet()) ?: emptySet())
        merged.addAll(ids)
        p.edit().putStringSet(key(userId), merged).apply()
    }

    /** Hapus notifikasi status bar untuk notifikasi in-app tertentu (dipanggil saat sudah dibaca). */
    fun cancelSystemNotification(notificationId: String) {
        val ctx = appContext ?: return
        runCatching { NotificationManagerCompat.from(ctx).cancel(notificationId.hashCode()) }
    }

    /** Bersihkan semua notifikasi status bar (dipanggil saat logout / sesi berakhir). */
    fun cancelAllSystemNotifications() {
        val ctx = appContext ?: return
        runCatching { NotificationManagerCompat.from(ctx).cancelAll() }
    }
}
