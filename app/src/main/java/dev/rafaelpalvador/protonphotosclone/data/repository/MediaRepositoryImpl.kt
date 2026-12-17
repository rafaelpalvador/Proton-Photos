package dev.rafaelpalvador.protonphotosclone.data.repository

import dev.rafaelpalvador.protonphotosclone.data.local.MediaMetadataDao
import dev.rafaelpalvador.protonphotosclone.data.local.MediaMetadataEntity
import dev.rafaelpalvador.protonphotosclone.data.mediastore.MediaStoreDataSource
import dev.rafaelpalvador.protonphotosclone.domain.model.MediaItem
import dev.rafaelpalvador.protonphotosclone.domain.model.SyncStatus
import dev.rafaelpalvador.protonphotosclone.domain.repository.MediaRepository

/**
 * Combina MediaStore (fonte da mídia) com Room (metadados + status).
 * Cada leitura registra itens novos como LOCAL_ONLY e devolve os itens
 * já com o status guardado no banco.
 */
class MediaRepositoryImpl(
    private val mediaStore: MediaStoreDataSource,
    private val dao: MediaMetadataDao
) : MediaRepository {

    override suspend fun loadGalleryMedia(): List<MediaItem> {
        val media = mediaStore.loadAllMedia()
        if (media.isEmpty()) return emptyList()

        dao.insertAllIgnoringExisting(media.map { it.toEntity() })
        val now = System.currentTimeMillis()
        media.map { it.id }.chunked(400).forEach { dao.touchLastSeen(it, now) }

        val storedById = dao.getAll().associateBy { it.id }
        return media.map { item ->
            val stored = storedById[item.id]
            item.copy(
                syncStatus = stored?.syncStatus ?: SyncStatus.LOCAL_ONLY,
                cloudLinkId = stored?.cloudLinkId,
                cloudVolumeId = stored?.cloudVolumeId,
                sha256 = stored?.sha256
            )
        }
    }

    override suspend fun updateSyncStatus(mediaId: String, status: SyncStatus) {
        dao.updateSyncStatus(mediaId, status)
    }

    private fun MediaItem.toEntity() = MediaMetadataEntity(
        id = id,
        mediaStoreId = mediaStoreId,
        uri = uri.toString(),
        displayName = displayName,
        mediaType = type.name,
        mimeType = mimeType,
        dateTakenMillis = dateTakenMillis,
        sizeBytes = sizeBytes,
        width = width,
        height = height,
        durationMillis = durationMillis,
        syncStatus = syncStatus,
        bucketName = bucketName
    )
}
