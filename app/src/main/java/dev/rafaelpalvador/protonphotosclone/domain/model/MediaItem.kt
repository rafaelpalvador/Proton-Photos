package dev.rafaelpalvador.protonphotosclone.domain.model

import android.net.Uri

enum class MediaType { IMAGE, VIDEO }

/** Status de sincronização guardado no Room (preparado para as próximas fases). */
enum class SyncStatus { LOCAL_ONLY, SYNCED, PENDING_UPLOAD, CLOUD_ONLY }

/**
 * Item de mídia do domínio. A UI só conhece este modelo,
 * nunca Cursor/MediaStore/Room diretamente.
 */
data class MediaItem(
    /** Id estável: "<tipo>:<id do MediaStore>", ex.: "IMAGE:1234". */
    val id: String,
    val mediaStoreId: Long,
    val uri: Uri,
    val displayName: String,
    val type: MediaType,
    val mimeType: String?,
    /** Epoch millis da captura (ou da modificação, como fallback). */
    val dateTakenMillis: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    /** Só para vídeo; 0 em imagens. */
    val durationMillis: Long = 0L,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY,
    /** Link da foto no volume de Fotos do Proton Drive, quando existe. */
    val cloudLinkId: String? = null,
    val cloudVolumeId: String? = null,
    /** SHA-256 do conteudo local, usado para nao duplicar backup. */
    val sha256: String? = null,
    /** Pasta do MediaStore (Camera, Screenshots, WhatsApp...). */
    val bucketName: String? = null,
    /** Miniatura ja descriptografada em cache, para itens so da nuvem. */
    val thumbnailUri: Uri? = null
) {
    val isVideo: Boolean get() = type == MediaType.VIDEO
    val isCloudOnly: Boolean get() = syncStatus == SyncStatus.CLOUD_ONLY
    val isSynced: Boolean get() = syncStatus == SyncStatus.SYNCED
}

/** Grupo cronológico exibido na galeria (ex.: "Hoje", "12 de dezembro de 2026"). */
data class MediaGroup(
    val title: String,
    val dayStartMillis: Long,
    val items: List<MediaItem>
)
