package dev.rafaelpalvador.protonphotosclone.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import dev.rafaelpalvador.protonphotosclone.domain.model.SyncStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface MediaMetadataDao {

    /**
     * Registra itens novos sem apagar o status de quem já existia:
     * conflito = ignora, então SYNCED/PENDING_UPLOAD sobrevivem à releitura.
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnoringExisting(items: List<MediaMetadataEntity>)

    @Query("SELECT * FROM media_metadata")
    suspend fun getAll(): List<MediaMetadataEntity>

    @Query("SELECT * FROM media_metadata WHERE sync_status = :status")
    fun observeBySyncStatus(status: SyncStatus): Flow<List<MediaMetadataEntity>>

    @Query("UPDATE media_metadata SET sync_status = :status WHERE id = :id")
    suspend fun updateSyncStatus(id: String, status: SyncStatus)

    @Query("UPDATE media_metadata SET last_seen_at_millis = :now WHERE id IN (:ids)")
    suspend fun touchLastSeen(ids: List<String>, now: Long)

    @Query("SELECT * FROM media_metadata WHERE sha256 = :sha256 LIMIT 1")
    suspend fun findBySha256(sha256: String): MediaMetadataEntity?

    @Query("UPDATE media_metadata SET sha256 = :sha256 WHERE id = :id")
    suspend fun updateSha256(id: String, sha256: String)

    @Query(
        "UPDATE media_metadata SET sync_status = :status, cloud_link_id = :linkId, " +
            "cloud_volume_id = :volumeId WHERE id = :id"
    )
    suspend fun updateCloudLink(id: String, status: SyncStatus, linkId: String?, volumeId: String?)

    @Query("SELECT DISTINCT bucket_name FROM media_metadata WHERE bucket_name IS NOT NULL ORDER BY bucket_name")
    suspend fun getBucketNames(): List<String>
}
