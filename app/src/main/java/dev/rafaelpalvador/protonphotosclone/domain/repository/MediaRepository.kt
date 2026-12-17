package dev.rafaelpalvador.protonphotosclone.domain.repository

import dev.rafaelpalvador.protonphotosclone.domain.model.MediaItem
import dev.rafaelpalvador.protonphotosclone.domain.model.SyncStatus

/**
 * Contrato do domínio. A implementação (data/) combina MediaStore + Room;
 * ViewModels dependem só desta interface.
 */
interface MediaRepository {

    /** Fotos e vídeos do dispositivo, do mais recente para o mais antigo. */
    suspend fun loadGalleryMedia(): List<MediaItem>

    /** Atualiza o status de sincronização de um item no banco local. */
    suspend fun updateSyncStatus(mediaId: String, status: SyncStatus)
}
