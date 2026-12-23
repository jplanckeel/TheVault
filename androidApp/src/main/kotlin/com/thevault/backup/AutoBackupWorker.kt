package com.thevault.backup

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.thevault.MainActivity
import com.thevault.domain.repository.SettingsRepository
import com.thevault.domain.usecase.AutoBackupResult
import com.thevault.domain.usecase.AutoBackupUseCase
import com.thevault.ui.screen.collection.VaultEntriesSource
import kotlinx.coroutines.flow.first
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.util.concurrent.TimeUnit

/** Daily backup of the collection to the account; notifies once when it needs the user. */
class AutoBackupWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params),
    KoinComponent {
    private val source: VaultEntriesSource by inject()
    private val autoBackup: AutoBackupUseCase by inject()
    private val settings: SettingsRepository by inject()

    override suspend fun doWork(): Result {
        val previous = settings.get(AutoBackupUseCase.KEY_STATUS)
        val result = autoBackup(source.entries().first().associate { it.id to it.value })
        if (result.name != previous) message(result)?.let(::notify)
        return if (result == AutoBackupResult.FAILED && runAttemptCount < MAX_RETRIES) Result.retry() else Result.success()
    }

    private fun message(result: AutoBackupResult): String? =
        when (result) {
            AutoBackupResult.SESSION_EXPIRED -> "Reconnecte-toi dans Réglages › Compte et partage pour la reprendre."
            AutoBackupResult.NEEDS_CONFIRMATION ->
                "Ce téléphone a bien moins d'objets que ta sauvegarde. " +
                    "Ouvre Réglages › Compte et partage."
            else -> null
        }

    @Suppress("MissingPermission") // checked first
    private fun notify(text: String) {
        val context = applicationContext
        val allowed =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!allowed) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context
                .getSystemService(NotificationManager::class.java)
                .createNotificationChannel(NotificationChannel(CHANNEL, "Sauvegarde", NotificationManager.IMPORTANCE_DEFAULT))
        }
        val open =
            PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE,
            )
        val notification =
            NotificationCompat
                .Builder(context, CHANNEL)
                .setSmallIcon(android.R.drawable.stat_notify_error)
                .setContentTitle("Sauvegarde en pause")
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }

    /** Scheduling. */
    companion object {
        private const val WORK_NAME = "auto-backup"
        private const val CHANNEL = "backup"
        private const val NOTIFICATION_ID = 4202
        private const val MAX_RETRIES = 3
        private const val BACKOFF_MINUTES = 15L

        /** Schedules the daily backup (kept when already scheduled). */
        fun schedule(context: Context) {
            val request =
                PeriodicWorkRequestBuilder<AutoBackupWorker>(1, TimeUnit.DAYS)
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_MINUTES, TimeUnit.MINUTES)
                    .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
