package dev.rafaelpalvador.protonphotosclone.data.local

import androidx.room.TypeConverter
import dev.rafaelpalvador.protonphotosclone.domain.model.SyncStatus

/** Guarda o enum como texto legível no SQLite (LOCAL_ONLY, SYNCED, ...). */
class Converters {
    @TypeConverter
    fun syncStatusToString(status: SyncStatus): String = status.name

    @TypeConverter
    fun stringToSyncStatus(value: String): SyncStatus =
        runCatching { SyncStatus.valueOf(value) }.getOrDefault(SyncStatus.LOCAL_ONLY)
}
