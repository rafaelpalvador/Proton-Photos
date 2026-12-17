package dev.rafaelpalvador.protonphotosclone.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import dev.rafaelpalvador.protonphotosclone.domain.model.SyncStatus

/**
 * Metadados locais de cada mídia conhecida pelo app.
 * A mídia em si continua no MediaStore; aqui guardamos só o que é nosso,
 * principalmente o status de sincronização para as fases seguintes.
 */
@Entity(
    tableName = "media_metadata",
    indices = [Index(value = ["sync_status"]), Index(value = ["date_taken_millis"])]
)
data class MediaMetadataEntity(
    /** Mesmo id do domínio: "<tipo>:<id do MediaStore>". */
    @PrimaryKey val id: String,
    @ColumnInfo(name = "media_store_id") val mediaStoreId: Long,
    val uri: String,
    @ColumnInfo(name = "display_name") val displayName: String,
    /** IMAGE ou VIDEO (nome do enum MediaType). */
    @ColumnInfo(name = "media_type") val mediaType: String,
    @ColumnInfo(name = "mime_type") val mimeType: String?,
    @ColumnInfo(name = "date_taken_millis") val dateTakenMillis: Long,
    @ColumnInfo(name = "size_bytes") val sizeBytes: Long,
    val width: Int,
    val height: Int,
    @ColumnInfo(name = "duration_millis") val durationMillis: Long,
    @ColumnInfo(name = "sync_status") val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY,
    /** Última vez que vimos este item no MediaStore. */
    @ColumnInfo(name = "last_seen_at_millis") val lastSeenAtMillis: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "sha256") val sha256: String? = null,
    @ColumnInfo(name = "cloud_link_id") val cloudLinkId: String? = null,
    @ColumnInfo(name = "cloud_volume_id") val cloudVolumeId: String? = null,
    @ColumnInfo(name = "bucket_name") val bucketName: String? = null
)
