package com.example.rtconnect.util

import android.content.Context
import com.example.rtconnect.data.model.UserProfile
import com.example.rtconnect.data.model.UserRole
import com.google.gson.Gson

object SessionManager {
    private const val PREF_NAME = "rtconnect_session_prefs"
    private const val KEY_PROFILE_JSON = "key_user_profile_json"
    private const val KEY_EXPIRES_AT = "key_session_expires_at"

    // Sesi berlaku selama 7 hari sejak login terakhir (atau sampai user menekan tombol Logout)
    const val SESSION_DURATION_MS: Long = 7L * 24 * 60 * 60 * 1000L

    private val gson = Gson()

    @Volatile
    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
        NotificationStateStore.init(context)
    }

    /** Akun yang menerima notifikasi latar belakang: Warga & Pengurus RT (Admin). */
    fun shouldReceiveBackgroundNotifications(profile: UserProfile?): Boolean {
        return profile != null && profile.id.isNotBlank() &&
            (profile.role == UserRole.WARGA || profile.role == UserRole.ADMIN)
    }

    private fun resolveContext(context: Context? = null): Context? {
        val ctx = context?.applicationContext ?: appContext
        if (ctx != null && appContext == null) {
            appContext = ctx
        }
        return ctx
    }

    fun saveSession(
        profile: UserProfile,
        context: Context? = null,
        durationMs: Long = SESSION_DURATION_MS
    ) {
        val ctx = resolveContext(context) ?: return
        if (profile.id.isBlank() && profile.username.isBlank() && profile.email.isBlank()) return

        val expiresAt = System.currentTimeMillis() + durationMs
        val prefs = ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_PROFILE_JSON, gson.toJson(profile))
            .putLong(KEY_EXPIRES_AT, expiresAt)
            .commit()

        if (shouldReceiveBackgroundNotifications(profile)) {
            AnnouncementSyncScheduler.startPolling(ctx)
        } else {
            AnnouncementSyncScheduler.stopPolling(ctx)
        }
    }

    fun updateSavedProfileIfActive(profile: UserProfile, context: Context? = null) {
        val ctx = resolveContext(context) ?: return
        if (profile.id.isBlank()) return
        val prefs = ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val expiresAt = prefs.getLong(KEY_EXPIRES_AT, 0L)
        if (expiresAt <= System.currentTimeMillis()) return

        val existingJson = prefs.getString(KEY_PROFILE_JSON, null) ?: return
        val existing = runCatching { gson.fromJson(existingJson, UserProfile::class.java) }.getOrNull() ?: return
        if (existing.role == profile.role) {
            prefs.edit()
                .putString(KEY_PROFILE_JSON, gson.toJson(profile))
                .commit()
        }
    }

    fun getValidSession(context: Context? = null): UserProfile? {
        val ctx = resolveContext(context) ?: return null
        val prefs = ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val json = prefs.getString(KEY_PROFILE_JSON, null) ?: return null
        val expiresAt = prefs.getLong(KEY_EXPIRES_AT, 0L)

        if (expiresAt <= System.currentTimeMillis()) {
            clearSession(ctx)
            return null
        }

        val profile = runCatching { gson.fromJson(json, UserProfile::class.java) }.getOrNull()
        if (profile == null || (profile.id.isBlank() && profile.username.isBlank() && profile.email.isBlank())) {
            clearSession(ctx)
            return null
        }
        return profile
    }

    fun clearSession(context: Context? = null) {
        val ctx = resolveContext(context) ?: return
        val prefs = ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        AnnouncementSyncScheduler.stopPolling(ctx)
        // Logout / sesi berakhir: bersihkan notifikasi status bar milik akun sebelumnya
        NotificationStateStore.cancelAllSystemNotifications()
    }
}

