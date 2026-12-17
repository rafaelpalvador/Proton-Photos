package dev.rafaelpalvador.protonphotosclone.data.drive

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.rafaelpalvador.protonphotosclone.data.crypto.DriveCryptoHelper
import dev.rafaelpalvador.protonphotosclone.data.settings.SecureStore
import dev.rafaelpalvador.protonphotosclone.domain.model.MediaItem
import dev.rafaelpalvador.protonphotosclone.domain.model.MediaType
import dev.rafaelpalvador.protonphotosclone.domain.model.SyncStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.proton.core.domain.entity.UserId
import me.proton.core.network.data.ApiProvider
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Volume de Fotos resolvido, com as chaves ja descriptografadas em memoria. */
data class PhotosVolume(
    val volumeId: String,
    val shareId: String,
    val rootLinkId: String,
    val rootLinkKeyBytes: ByteArray,
    val rootNodeHashKeyBytes: ByteArray?,
    val rootPublicKeyArmored: String
)

/**
 * Acesso ao volume de Fotos do Proton Drive.
 *
 * Lista fotos, descriptografa nomes/metadados/miniaturas e baixa o
 * conteudo completo sob demanda, com cache em disco ja descriptografado
 * apenas no cache privado do app.
 */
@Singleton
class DriveRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val apiProvider: ApiProvider,
    private val crypto: DriveCryptoHelper,
    private val secureStore: SecureStore
) {
    private val httpClient = OkHttpClient()
    @Volatile private var cachedVolume: PhotosVolume? = null
    @Volatile private var cachedUserId: String? = null

    private suspend fun api(userId: UserId) = apiProvider.get<DriveApi>(userId)

    /**
     * Resolve volumeId/shareId/link raiz e descriptografa as chaves da raiz.
     * Se a conta ainda nao tem volume de Fotos, o erro sobe para a UI:
     * criar volume e uma operacao separada e explicita.
     */
    suspend fun photosVolume(userId: UserId): PhotosVolume = withContext(Dispatchers.IO) {
        cachedVolume?.takeIf { cachedUserId == userId.id }?.let { return@withContext it }
        val manager = api(userId)
        val shareResponse = manager.invoke { getPhotosShare() }.valueOrThrow
        val volumeId = shareResponse.volume.volumeId
        val shareId = shareResponse.share.shareId
        val rootLinkId = shareResponse.share.linkId
            ?: error("Share de fotos sem link raiz")
        val shareKey = shareResponse.share.key
            ?: error("Share de fotos sem chave")
        val sharePassphrase = shareResponse.share.passphrase
            ?: error("Share de fotos sem passphrase")

        val shareKeyBytes = crypto.decryptShareKey(userId, shareKey, sharePassphrase)

        val batch = manager.invoke {
            batchGetLinks(volumeId, BatchLinksRequest(listOf(rootLinkId)))
        }.valueOrThrow
        val root = batch.links.firstOrNull()
            ?: error("Link raiz nao encontrado no volume de fotos")
        val rootNodeKey = root.link.nodeKey ?: error("Link raiz sem NodeKey")
        val rootNodePassphrase = root.link.nodePassphrase
            ?: error("Link raiz sem NodePassphrase")
        val rootLinkKeyBytes = crypto.decryptNodeKey(
            rootNodeKey, rootNodePassphrase, shareKeyBytes
        )
        val rootNodeHashKeyBytes = root.folder?.nodeHashKey?.let { encrypted ->
            runCatching { decryptWithRootKey(encrypted, rootLinkKeyBytes) }.getOrNull()
        }

        val volume = PhotosVolume(
            volumeId = volumeId,
            shareId = shareId,
            rootLinkId = rootLinkId,
            rootLinkKeyBytes = rootLinkKeyBytes,
            rootNodeHashKeyBytes = rootNodeHashKeyBytes,
            rootPublicKeyArmored = publicKeyOf(rootNodeKey)
        )
        cachedVolume = volume
        cachedUserId = userId.id
        secureStore.put("photos_volume_id", volumeId)
        secureStore.put("photos_share_id", shareId)
        volume
    }

    private fun decryptWithRootKey(armored: String, rootKeyBytes: ByteArray): ByteArray =
        crypto.decryptDataBytes(armored, rootKeyBytes)

    private fun publicKeyOf(privateKeyArmored: String): String =
        crypto.publicKeyArmored(privateKeyArmored)

    /**
     * Fotos que existem so na nuvem, ja com nome e data descriptografados.
     * Pagina ate acabar ou ate [maxItems].
     */
    suspend fun loadCloudPhotos(userId: UserId, maxItems: Int = 500): List<MediaItem> =
        withContext(Dispatchers.IO) {
            val volume = photosVolume(userId)
            val manager = api(userId)
            val items = mutableListOf<MediaItem>()
            var anchor: String? = null
            while (items.size < maxItems) {
                val page = manager.invoke {
                    getPhotoLinks(volume.volumeId, anchor)
                }.valueOrThrow
                if (page.links.isEmpty()) break
                // Detalhes em lotes para nome/chave de cada foto.
                page.links.chunked(50).forEach { chunk ->
                    val details = runCatching {
                        manager.invoke {
                            batchGetLinks(
                                volume.volumeId,
                                BatchLinksRequest(chunk.map { it.linkId })
                            )
                        }.valueOrThrow.links.associateBy { it.link.linkId }
                    }.getOrDefault(emptyMap())
                    chunk.forEach { photo ->
                        val link = details[photo.linkId]?.link
                        items += photo.toMediaItem(volume, link)
                    }
                }
                anchor = page.links.last().linkId
            }
            items.sortedByDescending { it.dateTakenMillis }
        }

    private fun PhotoLinkDto.toMediaItem(volume: PhotosVolume, link: LinkCoreDto?): MediaItem {
        val nodeKeyBytes = link?.let {
            val nodeKey = it.nodeKey
            val nodePassphrase = it.nodePassphrase
            if (nodeKey != null && nodePassphrase != null) {
                runCatching {
                    crypto.decryptNodeKey(nodeKey, nodePassphrase, volume.rootLinkKeyBytes)
                }.getOrNull()
            } else null
        }
        val decryptedName = link?.name?.let { encrypted ->
            nodeKeyBytes?.let { crypto.decryptLinkName(encrypted, it) }
        }
        val xAttr = link?.activeRevision?.xAttr
            ?: link?.fileProperties?.activeRevision?.xAttr
        val xAttrJson = xAttr?.let { encrypted ->
            nodeKeyBytes?.let { crypto.decryptXAttr(encrypted, it) }
        }
        val captureMillis = parseCaptureMillis(xAttrJson)
            ?: captureTime?.times(1000L)
            ?: link?.createTime?.times(1000L)
            ?: 0L
        val mime = link?.mimeType
        val isVideo = mime?.startsWith("video/") == true
        return MediaItem(
            id = "CLOUD:$linkId",
            mediaStoreId = -1L,
            uri = Uri.EMPTY,
            displayName = decryptedName ?: "Foto da nuvem",
            type = if (isVideo) MediaType.VIDEO else MediaType.IMAGE,
            mimeType = mime,
            dateTakenMillis = captureMillis,
            sizeBytes = link?.size ?: 0L,
            width = parseDimension(xAttrJson, "Width"),
            height = parseDimension(xAttrJson, "Height"),
            syncStatus = SyncStatus.CLOUD_ONLY,
            cloudLinkId = linkId,
            cloudVolumeId = volume.volumeId
        )
    }

    private fun parseCaptureMillis(xAttrJson: String?): Long? {
        if (xAttrJson.isNullOrBlank()) return null
        return runCatching {
            val root = JSONObject(xAttrJson)
            val common = root.optJSONObject("Common")
            val capture = common?.optLong("CaptureTime", 0L) ?: 0L
            if (capture > 0) capture * 1000L else null
        }.getOrNull()
    }

    private fun parseDimension(xAttrJson: String?, field: String): Int {
        if (xAttrJson.isNullOrBlank()) return 0
        return runCatching {
            JSONObject(xAttrJson).optJSONObject("Media")?.optInt(field, 0) ?: 0
        }.getOrDefault(0)
    }

    /**
     * Miniatura descriptografada em cache. Devolve Uri de arquivo local
     * pronto para o Coil, ou null se nao deu.
     */
    suspend fun downloadThumbnail(userId: UserId, item: MediaItem): Uri? =
        withContext(Dispatchers.IO) {
            val linkId = item.cloudLinkId ?: return@withContext null
            val cacheFile = File(thumbnailCacheDir(), "$linkId.jpg")
            if (cacheFile.exists() && cacheFile.length() > 0) {
                return@withContext Uri.fromFile(cacheFile)
            }
            runCatching {
                val volume = photosVolume(userId)
                val manager = api(userId)
                val link = manager.invoke {
                    getFullLinkDetails(volume.shareId, linkId)
                }.valueOrThrow.link
                val nodeKeyBytes = crypto.decryptNodeKey(
                    link.nodeKey ?: error("Foto sem NodeKey"),
                    link.nodePassphrase ?: error("Foto sem NodePassphrase"),
                    volume.rootLinkKeyBytes
                )
                val thumbnail = link.fileProperties?.activeRevision?.thumbnails
                    ?.minByOrNull { it.type }
                    ?: link.activeRevision?.thumbnails?.minByOrNull { it.type }
                    ?: error("Foto sem miniatura")
                val urls = manager.invoke {
                    getThumbnailUrls(
                        volume.volumeId,
                        ThumbnailBatchRequest(listOf(thumbnail.thumbnailId))
                    )
                }.valueOrThrow
                val url = urls.thumbnails.firstOrNull { it.thumbnailId == thumbnail.thumbnailId }
                    ?: urls.thumbnails.firstOrNull()
                    ?: error("Sem URL de miniatura")
                val encrypted = downloadBytes(
                    url.bareUrl ?: error("Miniatura sem URL"), url.token
                )
                val contentKeyPacket = link.fileProperties?.contentKeyPacket
                    ?: link.activeRevision?.contentKeyPacket
                val plain = decryptContent(encrypted, contentKeyPacket, nodeKeyBytes)
                    ?: error("Nao foi possivel descriptografar a miniatura")
                cacheFile.parentFile?.mkdirs()
                cacheFile.writeBytes(plain)
                Uri.fromFile(cacheFile)
            }.getOrNull()
        }

    /**
     * Baixa e descriptografa a foto em alta resolucao, bloco a bloco,
     * com cache em disco. Devolve o arquivo local pronto para exibicao.
     */
    suspend fun downloadFullPhoto(userId: UserId, item: MediaItem): File? =
        withContext(Dispatchers.IO) {
            val linkId = item.cloudLinkId ?: return@withContext null
            val extension = item.displayName.substringAfterLast('.', "jpg")
                .lowercase().filter { it.isLetterOrDigit() }.ifBlank { "jpg" }
            val cacheFile = File(fullCacheDir(), "$linkId.$extension")
            if (cacheFile.exists() && cacheFile.length() > 0) return@withContext cacheFile
            runCatching {
                val volume = photosVolume(userId)
                val manager = api(userId)
                val link = manager.invoke {
                    getFullLinkDetails(volume.shareId, linkId)
                }.valueOrThrow.link
                val nodeKeyBytes = crypto.decryptNodeKey(
                    link.nodeKey ?: error("Foto sem NodeKey"),
                    link.nodePassphrase ?: error("Foto sem NodePassphrase"),
                    volume.rootLinkKeyBytes
                )
                val revisionId = link.fileProperties?.activeRevision?.id
                    ?: link.activeRevision?.id
                    ?: error("Foto sem revisao ativa")
                val revision = manager.invoke {
                    getRevisionByVolume(volume.volumeId, linkId, revisionId)
                }.valueOrThrow.revision
                val contentKeyPacket = link.fileProperties?.contentKeyPacket
                    ?: link.activeRevision?.contentKeyPacket
                    ?: revision.contentKeyPacket
                val sessionKey = contentKeyPacket?.let {
                    crypto.decryptSessionKey(it, nodeKeyBytes)
                }
                cacheFile.parentFile?.mkdirs()
                val tempFile = File(cacheFile.parentFile, "$linkId.part")
                tempFile.outputStream().use { output ->
                    revision.blocks.sortedBy { it.index }.forEach { block ->
                        val encrypted = downloadBytes(
                            block.bareUrl ?: error("Bloco sem URL"), block.token
                        )
                        val plain = when {
                            sessionKey != null -> crypto.decryptWithSessionKey(sessionKey, encrypted)
                            else -> crypto.decryptBinaryBlock(encrypted, nodeKeyBytes)
                                ?: error("Bloco nao descriptografou")
                        }
                        output.write(plain)
                    }
                }
                tempFile.renameTo(cacheFile)
                cacheFile
            }.getOrNull()
        }

    private fun decryptContent(
        encrypted: ByteArray,
        contentKeyPacket: String?,
        nodeKeyBytes: ByteArray
    ): ByteArray? {
        val sessionKey = contentKeyPacket?.let { crypto.decryptSessionKey(it, nodeKeyBytes) }
        return if (sessionKey != null) {
            runCatching { crypto.decryptWithSessionKey(sessionKey, encrypted) }.getOrNull()
                ?: crypto.decryptBinaryBlock(encrypted, nodeKeyBytes)
        } else {
            crypto.decryptBinaryBlock(encrypted, nodeKeyBytes)
        }
    }

    private fun downloadBytes(url: String, token: String?): ByteArray {
        val request = Request.Builder().url(url).apply {
            if (!token.isNullOrBlank()) header("pm-storage-token", token)
        }.build()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("Download falhou: HTTP ${response.code}")
            return response.body?.bytes() ?: error("Download vazio")
        }
    }

    private fun thumbnailCacheDir(): File = File(context.cacheDir, "cloud_thumbnails")
    private fun fullCacheDir(): File = File(context.cacheDir, "cloud_full")

    fun clearKeyCache() {
        cachedVolume = null
        cachedUserId = null
        crypto.clearCache()
    }

    companion object {
        /** Miniatura JPEG pequena a partir dos bytes originais, para upload. */
        fun makeThumbnailJpeg(originalBytes: ByteArray, maxSide: Int = 512): ByteArray? {
            val bitmap = BitmapFactory.decodeByteArray(originalBytes, 0, originalBytes.size)
                ?: return null
            val scale = maxSide.toFloat() / maxOf(bitmap.width, bitmap.height).coerceAtLeast(1)
            val scaled = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * scale).toInt().coerceAtLeast(1),
                    (bitmap.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else bitmap
            val output = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 80, output)
            return output.toByteArray()
        }
    }
}
