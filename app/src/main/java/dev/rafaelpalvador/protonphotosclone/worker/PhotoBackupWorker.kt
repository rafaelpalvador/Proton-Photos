package dev.rafaelpalvador.protonphotosclone.worker

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dev.rafaelpalvador.protonphotosclone.R
import dev.rafaelpalvador.protonphotosclone.data.drive.PhotoUploadService
import dev.rafaelpalvador.protonphotosclone.data.local.ProtonPhotosDatabase
import dev.rafaelpalvador.protonphotosclone.data.mediastore.MediaStoreDataSource
import dev.rafaelpalvador.protonphotosclone.data.settings.BackupPreferences
import dev.rafaelpalvador.protonphotosclone.data.settings.BackupSettings
import dev.rafaelpalvador.protonphotosclone.domain.model.SyncStatus
import kotlinx.coroutines.flow.first
import me.proton.core.accountmanager.domain.AccountManager
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * Backup automatico: compara o MediaStore com o diario local (Room),
 * pula o que ja foi enviado pelo hash SHA-256 e sobe o resto cifrado.
 */
@HiltWorker
class PhotoBackupWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val accountManager: AccountManager,
    private val backupSettings: BackupSettings,
    private val uploadService: PhotoUploadService
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val prefs = backupSettings.state.value
        if (!prefs.autoBackupEnabled && !inputData.getBoolean(KEY_MANUAL, false)) {
            return Result.success()
        }
        val userId = accountManager.getPrimaryUserId().first()
            ?: return Result.success() // sem conta, nada a fazer

        val dao = ProtonPhotosDatabase.getInstance(applicationContext).mediaMetadataDao()
        val media = MediaStoreDataSource(applicationContext).loadAllMedia()
            .filter { item ->
                prefs.includedBuckets.isEmpty() || item.bucketName in prefs.includedBuckets
            }

        val storedById = dao.getAll().associateBy { it.id }
        val pending = media.filter { item ->
            val stored = storedById[item.id]
            stored == null || stored.syncStatus != SyncStatus.SYNCED
        }
        if (pending.isEmpty()) return Result.success()

        setForeground(foregroundInfo(0, pending.size))
        var done = 0
        var failures = 0
        for (item in pending) {
            try {
                val sha256 = storedById[item.id]?.sha256 ?: computeSha256(item.uri).also {
                    dao.updateSha256(item.id, it)
                }
                val alreadyUploaded = dao.findBySha256(sha256)
                    ?.takeIf { it.syncStatus == SyncStatus.SYNCED && it.cloudLinkId != null }
                if (alreadyUploaded != null) {
                    // Mesmo conteudo ja esta na nuvem: so marca como sincronizado.
                    dao.updateCloudLink(
                        item.id, SyncStatus.SYNCED,
                        alreadyUploaded.cloudLinkId, alreadyUploaded.cloudVolumeId
                    )
                } else {
                    dao.updateSyncStatus(item.id, SyncStatus.PENDING_UPLOAD)
                    val linkId = uploadService.upload(userId, item, sha256) { fraction ->
                        // Progresso fino dentro do arquivo atual.
                        setProgressAsync(
                            workDataOf(
                                KEY_PROGRESS_DONE to done,
                                KEY_PROGRESS_TOTAL to pending.size,
                                KEY_PROGRESS_FRACTION to fraction
                            )
                        )
                    }
                    dao.updateCloudLink(item.id, SyncStatus.SYNCED, linkId, null)
                }
            } catch (e: Exception) {
                failures++
                dao.updateSyncStatus(item.id, SyncStatus.LOCAL_ONLY)
            }
            done++
            setProgress(workDataOf(KEY_PROGRESS_DONE to done, KEY_PROGRESS_TOTAL to pending.size))
            setForeground(foregroundInfo(done, pending.size))
        }
        return if (failures > 0 && done == failures) Result.retry() else Result.success()
    }

    private fun computeSha256(uri: android.net.Uri): String {
        val digest = MessageDigest.getInstance("SHA-256")
        applicationContext.contentResolver.openInputStream(uri)?.use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        } ?: error("Nao foi possivel ler o arquivo para hash")
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun foregroundInfo(done: Int, total: Int): ForegroundInfo {
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Backup ProtonPhotosClone")
            .setContentText("Enviando fotos cifradas: $done de $total")
            .setProgress(total, done, total == 0)
            .setOngoing(true)
            .build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        const val CHANNEL_ID = "backup"
        const val NOTIFICATION_ID = 4201
        const val KEY_MANUAL = "manual"
        const val KEY_PROGRESS_DONE = "progress_done"
        const val KEY_PROGRESS_TOTAL = "progress_total"
        const val KEY_PROGRESS_FRACTION = "progress_fraction"
        private const val PERIODIC_NAME = "photo_backup_periodic"
        private const val ONETIME_NAME = "photo_backup_now"

        private fun constraints(prefs: BackupPreferences): Constraints =
            Constraints.Builder()
                .setRequiredNetworkType(
                    if (prefs.wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
                )
                .setRequiresCharging(prefs.chargingOnly)
                .build()

        /** Liga/desliga o backup periodico conforme as preferencias. */
        fun applySchedule(context: Context, prefs: BackupPreferences) {
            val workManager = WorkManager.getInstance(context)
            if (!prefs.autoBackupEnabled) {
                workManager.cancelUniqueWork(PERIODIC_NAME)
                return
            }
            val request = PeriodicWorkRequestBuilder<PhotoBackupWorker>(6, TimeUnit.HOURS)
                .setConstraints(constraints(prefs))
                .addTag("photo_backup")
                .build()
            workManager.enqueueUniquePeriodicWork(
                PERIODIC_NAME, ExistingPeriodicWorkPolicy.UPDATE, request
            )
        }

        fun backupNow(context: Context, prefs: BackupPreferences) {
            val request = OneTimeWorkRequestBuilder<PhotoBackupWorker>()
                .setConstraints(constraints(prefs))
                .setInputData(workDataOf(KEY_MANUAL to true))
                .addTag("photo_backup")
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                ONETIME_NAME, ExistingWorkPolicy.KEEP, request
            )
        }
    }
}
