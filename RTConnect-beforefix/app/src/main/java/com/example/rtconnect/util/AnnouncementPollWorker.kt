package com.example.rtconnect.util

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.rtconnect.data.repository.AppRepository
import java.util.concurrent.TimeUnit

object AnnouncementSyncScheduler {
    private const val UNIQUE_FAST_POLL_WORK = "rtconnect_announcement_fast_poll"
    private const val UNIQUE_PERIODIC_POLL_WORK = "rtconnect_announcement_periodic_poll"

    const val PUSH_PREFS_NAME = "rtconnect_warga_push_prefs"

    fun pushedKeyForUser(userId: String): String = "pushed_ids_$userId"

    private fun networkConstraints(): Constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    fun startPolling(context: Context) {
        val appCtx = context.applicationContext
        runCatching {
            val periodicRequest = PeriodicWorkRequestBuilder<AnnouncementPollWorker>(15, TimeUnit.MINUTES)
                .setConstraints(networkConstraints())
                .build()

            WorkManager.getInstance(appCtx).enqueueUniquePeriodicWork(
                UNIQUE_PERIODIC_POLL_WORK,
                ExistingPeriodicWorkPolicy.KEEP,
                periodicRequest
            )
            scheduleNextFastPoll(appCtx, delaySeconds = 10L)
        }
    }

    fun scheduleNextFastPoll(context: Context, delaySeconds: Long = 15L) {
        val appCtx = context.applicationContext
        runCatching {
            val fastRequest = OneTimeWorkRequestBuilder<AnnouncementPollWorker>()
                .setInitialDelay(delaySeconds.coerceAtLeast(5L), TimeUnit.SECONDS)
                .setConstraints(networkConstraints())
                .build()

            WorkManager.getInstance(appCtx).enqueueUniqueWork(
                UNIQUE_FAST_POLL_WORK,
                ExistingWorkPolicy.REPLACE,
                fastRequest
            )
        }
    }

    fun stopPolling(context: Context) {
        val appCtx = context.applicationContext
        runCatching {
            val wm = WorkManager.getInstance(appCtx)
            wm.cancelUniqueWork(UNIQUE_FAST_POLL_WORK)
            wm.cancelUniqueWork(UNIQUE_PERIODIC_POLL_WORK)
        }
    }
}

class AnnouncementPollWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        SessionManager.init(applicationContext)
        val session = SessionManager.getValidSession(applicationContext)
        if (!SessionManager.shouldReceiveBackgroundNotifications(session) || session == null) {
            AnnouncementSyncScheduler.stopPolling(applicationContext)
            return Result.success()
        }

        try {
            if (NotificationDispatcher.hasPermission(applicationContext)) {
                // Ambil data terbaru (pengumuman, bansos, iuran, laporan / log aktivitas) lalu
                // munculkan notifikasi status bar HANYA yang belum dibaca & belum pernah muncul.
                AppRepository.refreshForBackgroundNotifications(session)

                // Pastikan user belum logout selama proses ambil data berjalan
                val stillActive = SessionManager.getValidSession(applicationContext)
                if (stillActive != null && stillActive.id == session.id) {
                    NotificationDispatcher.dispatch(
                        applicationContext,
                        session.id,
                        AppRepository.getNotificationsForCurrentUser()
                    )
                } else {
                    AppRepository.clearUserIfStillActive(session.id)
                }
            }
        } catch (e: Exception) {
            Log.w("AnnouncementPollWorker", "Background poll error: ${e.message}")
        } finally {
            val activeAfter = SessionManager.getValidSession(applicationContext)
            if (SessionManager.shouldReceiveBackgroundNotifications(activeAfter)) {
                AnnouncementSyncScheduler.scheduleNextFastPoll(applicationContext, delaySeconds = 15L)
            }
        }

        return Result.success()
    }
}
