package dev.rafaelpalvador.protonphotosclone.data.drive

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import me.proton.core.network.data.protonApi.BaseRetrofitApi
import okhttp3.MultipartBody
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Url

/**
 * Endpoints do volume de Fotos do Proton Drive.
 *
 * A instancia e criada pelo ApiProvider do Proton Core, que injeta os
 * headers de autenticacao da sessao ativa (Authorization, x-pm-uid,
 * x-pm-appversion e o nosso User-Agent transparente).
 */
interface DriveApi : BaseRetrofitApi {

    @GET("drive/volumes")
    suspend fun getVolumes(): VolumesResponse

    @GET("drive/v2/shares/photos")
    suspend fun getPhotosShare(): PhotosShareResponse

    @GET("drive/shares/{shareId}")
    suspend fun getShareBootstrap(@Path("shareId") shareId: String): ShareBootstrapResponse

    /** Lista cronologica das fotos do volume, paginada pelo ultimo LinkID. */
    @GET("drive/volumes/{volumeId}/photos")
    suspend fun getPhotoLinks(
        @Path("volumeId") volumeId: String,
        @Query("PreviousPageLastLinkID") anchorId: String? = null
    ): PhotoLinksResponse

    @POST("drive/photos/volumes/{volumeId}/links")
    suspend fun batchGetLinks(
        @Path("volumeId") volumeId: String,
        @Body request: BatchLinksRequest
    ): BatchLinksResponse

    @GET("drive/shares/{shareId}/links/{linkId}")
    suspend fun getFullLinkDetails(
        @Path("shareId") shareId: String,
        @Path("linkId") linkId: String
    ): FullLinkResponse

    @POST("drive/volumes/{volumeId}/thumbnails")
    suspend fun getThumbnailUrls(
        @Path("volumeId") volumeId: String,
        @Body request: ThumbnailBatchRequest
    ): ThumbnailBatchResponse

    @GET("drive/v2/volumes/{volumeId}/files/{linkId}/revisions/{revisionId}")
    suspend fun getRevisionByVolume(
        @Path("volumeId") volumeId: String,
        @Path("linkId") linkId: String,
        @Path("revisionId") revisionId: String
    ): RevisionResponse

    @POST("drive/v2/volumes/{volumeId}/files")
    suspend fun createFileByVolume(
        @Path("volumeId") volumeId: String,
        @Body request: CreateFileRequest
    ): CreateFileResponse

    @GET("drive/shares/{shareId}/links/{linkId}/revisions/{revisionId}/verification")
    suspend fun getVerificationData(
        @Path("shareId") shareId: String,
        @Path("linkId") linkId: String,
        @Path("revisionId") revisionId: String
    ): VerificationDataResponse

    @POST("drive/blocks")
    suspend fun requestUploadLinks(@Body request: UploadBlockRequest): UploadBlockResponse

    /** Upload de um bloco cifrado para a URL temporaria do CDN. */
    @Multipart
    @POST
    suspend fun uploadBlockCdn(
        @Url url: String,
        @Part block: MultipartBody.Part,
        @Header("pm-storage-token") storageToken: String
    ): BaseResponse

    @PUT("drive/v2/volumes/{volumeId}/files/{linkId}/revisions/{revisionId}")
    suspend fun commitRevisionByVolume(
        @Path("volumeId") volumeId: String,
        @Path("linkId") linkId: String,
        @Path("revisionId") revisionId: String,
        @Body request: CommitRevisionV2Request
    ): BaseResponse
}

@Serializable
data class BaseResponse(@SerialName("Code") val code: Int)

@Serializable
data class VolumesResponse(
    @SerialName("Volumes") val volumes: List<VolumeDto> = emptyList(),
    @SerialName("Code") val code: Int
)

/** Type: 1 = regular, 2 = fotos. State: 1 = ativo. */
@Serializable
data class VolumeDto(
    @SerialName("VolumeID") val volumeId: String,
    @SerialName("Type") val type: Int,
    @SerialName("State") val state: Int,
    @SerialName("Share") val share: VolumeShareDto? = null
)

@Serializable
data class VolumeShareDto(
    @SerialName("ShareID") val shareId: String,
    @SerialName("LinkID") val linkId: String? = null
)

@Serializable
data class PhotosShareResponse(
    @SerialName("Volume") val volume: PhotosVolumeDto,
    @SerialName("Share") val share: PhotosShareDto,
    @SerialName("Code") val code: Int
)

@Serializable
data class PhotosVolumeDto(
    @SerialName("VolumeID") val volumeId: String,
    @SerialName("ShareID") val shareId: String? = null
)

@Serializable
data class PhotosShareDto(
    @SerialName("ShareID") val shareId: String,
    @SerialName("LinkID") val linkId: String? = null,
    @SerialName("CreatorEmail") val creatorEmail: String? = null,
    @SerialName("Key") val key: String? = null,
    @SerialName("Passphrase") val passphrase: String? = null,
    @SerialName("PassphraseSignature") val passphraseSignature: String? = null
)

@Serializable
data class ShareBootstrapResponse(
    @SerialName("Code") val code: Int,
    @SerialName("ShareID") val shareId: String,
    @SerialName("LinkID") val linkId: String? = null,
    @SerialName("VolumeID") val volumeId: String? = null,
    @SerialName("Key") val key: String? = null,
    @SerialName("Passphrase") val passphrase: String? = null,
    @SerialName("AddressID") val addressId: String? = null,
    @SerialName("Creator") val creator: String? = null
)

@Serializable
data class PhotoLinksResponse(
    @SerialName("Photos") val links: List<PhotoLinkDto> = emptyList(),
    @SerialName("Code") val code: Int
)

@Serializable
data class PhotoLinkDto(
    @SerialName("LinkID") val linkId: String,
    @SerialName("CaptureTime") val captureTime: Long? = null,
    @SerialName("Hash") val hash: String? = null,
    @SerialName("ContentHash") val contentHash: String? = null
)

@Serializable
data class BatchLinksRequest(@SerialName("LinkIDs") val linkIds: List<String>)

@Serializable
data class BatchLinksResponse(
    @SerialName("Links") val links: List<BatchLinkDto> = emptyList(),
    @SerialName("Code") val code: Int
)

@Serializable
data class BatchLinkDto(
    @SerialName("Link") val link: LinkCoreDto,
    @SerialName("Folder") val folder: LinkFolderDto? = null
)

@Serializable
data class LinkFolderDto(
    @SerialName("NodeHashKey") val nodeHashKey: String? = null,
    @SerialName("XAttr") val xAttr: String? = null
)

@Serializable
data class FullLinkResponse(
    @SerialName("Link") val link: LinkCoreDto,
    @SerialName("Code") val code: Int
)

@Serializable
data class LinkCoreDto(
    @SerialName("LinkID") val linkId: String,
    @SerialName("Type") val type: Int = 2,
    @SerialName("Name") val name: String? = null,
    @SerialName("Hash") val hash: String? = null,
    @SerialName("ParentLinkID") val parentLinkId: String? = null,
    @SerialName("CreateTime") val createTime: Long? = null,
    @SerialName("ModifyTime") val modifyTime: Long? = null,
    @SerialName("MIMEType") val mimeType: String? = null,
    @SerialName("Size") val size: Long? = null,
    @SerialName("NodeKey") val nodeKey: String? = null,
    @SerialName("NodePassphrase") val nodePassphrase: String? = null,
    @SerialName("NodeHashKey") val nodeHashKey: String? = null,
    @SerialName("SignatureEmail") val signatureEmail: String? = null,
    @SerialName("FileProperties") val fileProperties: LinkFilePropertiesDto? = null,
    @SerialName("ActiveRevision") val activeRevision: ActiveRevisionDto? = null
)

@Serializable
data class LinkFilePropertiesDto(
    @SerialName("ContentKeyPacket") val contentKeyPacket: String? = null,
    @SerialName("ContentKeyPacketSignature") val contentKeyPacketSignature: String? = null,
    @SerialName("ActiveRevision") val activeRevision: ActiveRevisionDto? = null
)

@Serializable
data class ActiveRevisionDto(
    @SerialName("ID") val id: String? = null,
    @SerialName("ContentKeyPacket") val contentKeyPacket: String? = null,
    @SerialName("XAttr") val xAttr: String? = null,
    @SerialName("Thumbnails") val thumbnails: List<ThumbnailEntryDto>? = null
)

@Serializable
data class ThumbnailEntryDto(
    @SerialName("ThumbnailID") val thumbnailId: String,
    @SerialName("Type") val type: Int = 1,
    @SerialName("Hash") val hash: String? = null,
    @SerialName("Size") val size: Long? = null
)

@Serializable
data class ThumbnailBatchRequest(
    @SerialName("ThumbnailIDs") val thumbnailIds: List<String>
)

@Serializable
data class ThumbnailBatchResponse(
    @SerialName("Thumbnails") val thumbnails: List<ThumbnailUrlDto> = emptyList(),
    @SerialName("Code") val code: Int
)

@Serializable
data class ThumbnailUrlDto(
    @SerialName("ThumbnailID") val thumbnailId: String,
    @SerialName("BareURL") val bareUrl: String? = null,
    @SerialName("Token") val token: String? = null
)

@Serializable
data class RevisionResponse(
    @SerialName("Revision") val revision: RevisionWithBlocksDto,
    @SerialName("Code") val code: Int
)

@Serializable
data class RevisionWithBlocksDto(
    @SerialName("ID") val id: String,
    @SerialName("Blocks") val blocks: List<RevisionBlockDto> = emptyList(),
    @SerialName("XAttr") val xAttr: String? = null,
    @SerialName("ContentKeyPacket") val contentKeyPacket: String? = null
)

@Serializable
data class RevisionBlockDto(
    @SerialName("Index") val index: Int,
    @SerialName("BareURL") val bareUrl: String? = null,
    @SerialName("Token") val token: String? = null,
    @SerialName("Hash") val hash: String? = null,
    @SerialName("Size") val size: Long? = null
)

@Serializable
data class CreateFileRequest(
    @SerialName("Name") val name: String,
    @SerialName("Hash") val hash: String,
    @SerialName("ParentLinkID") val parentLinkId: String,
    @SerialName("MIMEType") val mimeType: String,
    @SerialName("NodeKey") val nodeKey: String,
    @SerialName("NodePassphrase") val nodePassphrase: String,
    @SerialName("NodePassphraseSignature") val nodePassphraseSignature: String,
    @SerialName("SignatureAddress") val signatureAddress: String,
    @SerialName("ContentKeyPacket") val contentKeyPacket: String,
    @SerialName("ContentKeyPacketSignature") val contentKeyPacketSignature: String
)

@Serializable
data class CreateFileResponse(
    @SerialName("File") val file: CreatedFileDto,
    @SerialName("Code") val code: Int
)

@Serializable
data class CreatedFileDto(
    @SerialName("ID") val id: String,
    @SerialName("RevisionID") val revisionId: String
)

@Serializable
data class VerificationDataResponse(
    @SerialName("Code") val code: Int,
    @SerialName("VerificationCode") val verificationCode: String,
    @SerialName("ContentKeyPacket") val contentKeyPacket: String? = null
)

@Serializable
data class UploadBlockRequest(
    @SerialName("BlockList") val blockList: List<BlockUploadInfoDto>,
    @SerialName("AddressID") val addressId: String,
    @SerialName("ShareID") val shareId: String,
    @SerialName("LinkID") val linkId: String,
    @SerialName("RevisionID") val revisionId: String,
    @SerialName("ThumbnailList") val thumbnailList: List<ThumbnailUploadInfoDto> = emptyList()
)

@Serializable
data class BlockUploadInfoDto(
    @SerialName("Index") val index: Int,
    @SerialName("Hash") val hash: String,
    @SerialName("EncSignature") val encSignature: String,
    @SerialName("Size") val size: Long,
    @SerialName("Verifier") val verifier: VerifierDto? = null
)

@Serializable
data class VerifierDto(@SerialName("Token") val token: String)

@Serializable
data class ThumbnailUploadInfoDto(@SerialName("Type") val type: Int)

@Serializable
data class UploadBlockResponse(
    @SerialName("UploadLinks") val uploadLinks: List<UploadLinkDto> = emptyList(),
    @SerialName("ThumbnailLinks") val thumbnailLinks: List<ThumbnailLinkDto> = emptyList(),
    @SerialName("Code") val code: Int
)

@Serializable
data class UploadLinkDto(
    @SerialName("Index") val index: Int,
    @SerialName("BareURL") val bareUrl: String,
    @SerialName("Token") val token: String
)

@Serializable
data class ThumbnailLinkDto(
    @SerialName("BareURL") val bareUrl: String,
    @SerialName("Token") val token: String,
    @SerialName("ThumbnailType") val thumbnailType: Int = 0
)

@Serializable
data class CommitRevisionV2Request(
    @SerialName("ManifestSignature") val manifestSignature: String,
    @SerialName("SignatureAddress") val signatureAddress: String,
    @SerialName("XAttr") val xAttr: String? = null,
    @SerialName("Photo") val photo: PhotoMetaDto? = null,
    @SerialName("ContentKeyPacket") val contentKeyPacket: String? = null,
    @SerialName("ContentKeyPacketSignature") val contentKeyPacketSignature: String? = null
)

@Serializable
data class PhotoMetaDto(
    @SerialName("CaptureTime") val captureTime: Long,
    @SerialName("ContentHash") val contentHash: String? = null,
    @SerialName("Tags") val tags: List<Long> = emptyList()
)
