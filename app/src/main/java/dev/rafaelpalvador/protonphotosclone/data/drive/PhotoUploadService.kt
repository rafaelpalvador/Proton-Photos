package dev.rafaelpalvador.protonphotosclone.data.drive

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.rafaelpalvador.protonphotosclone.data.crypto.DriveCryptoHelper
import dev.rafaelpalvador.protonphotosclone.domain.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.proton.core.domain.entity.UserId
import me.proton.core.network.data.ApiProvider
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Upload cifrado em blocos para o volume de Fotos.
 *
 * Passos: gerar chave do arquivo, criar o link no volume, pedir os links
 * de upload dos blocos, enviar cada bloco cifrado (4 MiB) e a miniatura
 * cifrada para o CDN, e confirmar a revisao com a assinatura do manifesto.
 */
@Singleton
class PhotoUploadService @Inject constructor(
    @ApplicationContext private val context: Context,
    private val apiProvider: ApiProvider,
    private val driveRepository: DriveRepository,
    private val crypto: DriveCryptoHelper
) {

    /** Devolve o LinkID criado na nuvem. */
    suspend fun upload(
        userId: UserId,
        item: MediaItem,
        sha256Hex: String,
        onProgress: (Float) -> Unit = {}
    ): String = withContext(Dispatchers.IO) {
        val volume = driveRepository.photosVolume(userId)
        val manager = apiProvider.get<DriveApi>(userId)
        val signingKey = crypto.addressSigningKey(userId)

        val originalBytes = context.contentResolver.openInputStream(item.uri)?.use {
            it.readBytes()
        } ?: error("Nao foi possivel ler ${item.displayName}")

        val nodeKey = crypto.generateNodeKey(
            userId, volume.rootLinkKeyBytes, volume.rootPublicKeyArmored
        )
        val sessionKey = crypto.generateSessionKey()
        val contentKeyPacket = crypto.encryptSessionKey(sessionKey, nodeKey.nodeKeyPublicArmored)
        val contentKeyPacketSignature = crypto.signWithAddressKey(
            userId,
            android.util.Base64.decode(contentKeyPacket, android.util.Base64.DEFAULT)
        )

        val nameHash = volume.rootNodeHashKeyBytes?.let {
            DriveCryptoHelper.nameHash(item.displayName, it)
        } ?: sha256Hex

        val created = manager.invoke {
            createFileByVolume(
                volume.volumeId,
                CreateFileRequest(
                    name = crypto.encryptName(item.displayName, volume.rootPublicKeyArmored),
                    hash = nameHash,
                    parentLinkId = volume.rootLinkId,
                    mimeType = item.mimeType ?: "image/jpeg",
                    nodeKey = nodeKey.nodeKeyArmored,
                    nodePassphrase = nodeKey.nodePassphraseArmored,
                    nodePassphraseSignature = nodeKey.nodePassphraseSignature,
                    signatureAddress = signingKey.email,
                    contentKeyPacket = contentKeyPacket,
                    contentKeyPacketSignature = contentKeyPacketSignature
                )
            )
        }.valueOrThrow
        val linkId = created.file.id
        val revisionId = created.file.revisionId

        val verification = manager.invoke {
            getVerificationData(volume.shareId, linkId, revisionId)
        }.valueOrThrow

        // Blocos de ate 4 MiB, cifrados um a um com a chave de sessao.
        val plainBlocks = if (originalBytes.isEmpty()) {
            listOf(ByteArray(0))
        } else {
            (originalBytes.indices step BLOCK_SIZE).map { start ->
                originalBytes.copyOfRange(
                    start, minOf(start + BLOCK_SIZE, originalBytes.size)
                )
            }
        }
        val encryptedBlocks = plainBlocks.map { crypto.encryptBlock(sessionKey, it) }
        val blockHashes = encryptedBlocks.map { DriveCryptoHelper.sha256Base64(it) }

        val thumbnailPlain = DriveRepository.makeThumbnailJpeg(originalBytes)
        val thumbnailEncrypted = thumbnailPlain?.let { crypto.encryptBlock(sessionKey, it) }

        val uploadLinks = manager.invoke {
            requestUploadLinks(
                UploadBlockRequest(
                    blockList = encryptedBlocks.mapIndexed { index, block ->
                        BlockUploadInfoDto(
                            index = index + 1,
                            hash = blockHashes[index],
                            encSignature = crypto.signBlockEncrypted(
                                sessionKey,
                                android.util.Base64.decode(
                                    blockHashes[index], android.util.Base64.DEFAULT
                                ),
                                nodeKey.nodeKeyBytes
                            ),
                            size = block.size.toLong(),
                            verifier = VerifierDto(verification.verificationCode)
                        )
                    },
                    addressId = signingKey.addressId,
                    shareId = volume.shareId,
                    linkId = linkId,
                    revisionId = revisionId,
                    thumbnailList = if (thumbnailEncrypted != null) {
                        listOf(ThumbnailUploadInfoDto(type = 1))
                    } else emptyList()
                )
            )
        }.valueOrThrow

        uploadLinks.uploadLinks.sortedBy { it.index }.forEach { link ->
            val block = encryptedBlocks[link.index - 1]
            manager.invoke {
                uploadBlockCdn(
                    url = link.bareUrl,
                    block = MultipartBody.Part.createFormData(
                        "Block", "block-${link.index}",
                        block.toRequestBody("application/octet-stream".toMediaType())
                    ),
                    storageToken = link.token
                )
            }.valueOrThrow
            onProgress(link.index.toFloat() / encryptedBlocks.size.toFloat())
        }

        if (thumbnailEncrypted != null) {
            uploadLinks.thumbnailLinks.firstOrNull()?.let { thumbLink ->
                manager.invoke {
                    uploadBlockCdn(
                        url = thumbLink.bareUrl,
                        block = MultipartBody.Part.createFormData(
                            "Thumbnail", "thumbnail",
                            thumbnailEncrypted.toRequestBody(
                                "application/octet-stream".toMediaType()
                            )
                        ),
                        storageToken = thumbLink.token
                    )
                }.valueOrThrow
            }
        }

        // Manifesto: hashes dos blocos concatenados, assinado pelo endereco.
        val manifest = blockHashes.joinToString("") { hash ->
            android.util.Base64.decode(hash, android.util.Base64.DEFAULT)
                .joinToString("") { "%02x".format(it) }
        }
        val manifestSignature = crypto.signWithAddressKey(
            userId, manifest.toByteArray(Charsets.UTF_8)
        )

        val xAttrJson = JSONObject().apply {
            put("Common", JSONObject().apply {
                put("ModificationTime", item.dateTakenMillis / 1000)
                put("Size", originalBytes.size)
                put("BlockSizes", org.json.JSONArray(encryptedBlocks.map { it.size }))
                put("CaptureTime", item.dateTakenMillis / 1000)
            })
            put("Media", JSONObject().apply {
                put("Width", item.width)
                put("Height", item.height)
                put("Duration", item.durationMillis / 1000)
            })
        }.toString()

        manager.invoke {
            commitRevisionByVolume(
                volume.volumeId, linkId, revisionId,
                CommitRevisionV2Request(
                    manifestSignature = manifestSignature,
                    signatureAddress = signingKey.email,
                    xAttr = crypto.encryptXAttr(xAttrJson, nodeKey.nodeKeyPublicArmored),
                    photo = PhotoMetaDto(
                        captureTime = item.dateTakenMillis / 1000,
                        contentHash = volume.rootNodeHashKeyBytes?.let {
                            DriveCryptoHelper.contentHash(sha256Hex, it)
                        },
                        tags = emptyList()
                    ),
                    contentKeyPacket = contentKeyPacket,
                    contentKeyPacketSignature = contentKeyPacketSignature
                )
            )
        }.valueOrThrow

        onProgress(1f)
        linkId
    }

    private companion object {
        const val BLOCK_SIZE = 4 * 1024 * 1024
    }
}
