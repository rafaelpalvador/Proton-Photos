package dev.rafaelpalvador.protonphotosclone.data.mediastore

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import dev.rafaelpalvador.protonphotosclone.domain.model.MediaItem
import dev.rafaelpalvador.protonphotosclone.domain.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Lê fotos e vídeos do dispositivo via MediaStore (local-first:
 * nada sai do aparelho nesta fase).
 */
class MediaStoreDataSource(context: Context) {

    private val contentResolver = context.applicationContext.contentResolver

    suspend fun loadAllMedia(): List<MediaItem> = withContext(Dispatchers.IO) {
        val images = queryCollection(
            collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            type = MediaType.IMAGE,
            durationColumn = null
        )
        val videos = queryCollection(
            collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            type = MediaType.VIDEO,
            durationColumn = MediaStore.Video.Media.DURATION
        )
        (images + videos).sortedByDescending { it.dateTakenMillis }
    }

    private fun queryCollection(
        collection: Uri,
        type: MediaType,
        durationColumn: String?
    ): List<MediaItem> {
        val projection = buildList {
            add(MediaStore.MediaColumns._ID)
            add(MediaStore.MediaColumns.DISPLAY_NAME)
            add(MediaStore.MediaColumns.MIME_TYPE)
            add(MediaStore.MediaColumns.DATE_TAKEN)
            add(MediaStore.MediaColumns.DATE_MODIFIED)
            add(MediaStore.MediaColumns.SIZE)
            add(MediaStore.MediaColumns.WIDTH)
            add(MediaStore.MediaColumns.HEIGHT)
            add(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
            if (durationColumn != null) add(durationColumn)
        }.toTypedArray()

        // No Android 10+ ignoramos itens pendentes (ainda sendo gravados).
        val selection: String?
        val selectionArgs: Array<String>?
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            selection = "${MediaStore.MediaColumns.IS_PENDING} = 0"
            selectionArgs = null
        } else {
            selection = null
            selectionArgs = null
        }

        val sortOrder = "${MediaStore.MediaColumns.DATE_TAKEN} DESC, " +
            "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"

        val result = mutableListOf<MediaItem>()
        contentResolver.query(collection, projection, selection, selectionArgs, sortOrder)
            ?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
                val takenCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_TAKEN)
                val modifiedCol =
                    cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                val widthCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.WIDTH)
                val heightCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.HEIGHT)
                val bucketCol = cursor.getColumnIndex(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
                val durationCol = durationColumn?.let { cursor.getColumnIndex(it) } ?: -1

                while (cursor.moveToNext()) {
                    val mediaStoreId = cursor.getLong(idCol)
                    val dateTaken = cursor.getLong(takenCol)
                    // DATE_MODIFIED vem em segundos; DATE_TAKEN em millis.
                    val dateMillis = if (dateTaken > 0) dateTaken
                    else cursor.getLong(modifiedCol) * 1000L

                    result += MediaItem(
                        id = "${type.name}:$mediaStoreId",
                        mediaStoreId = mediaStoreId,
                        uri = ContentUris.withAppendedId(collection, mediaStoreId),
                        displayName = cursor.getString(nameCol) ?: "Sem nome",
                        type = type,
                        mimeType = cursor.getString(mimeCol),
                        dateTakenMillis = dateMillis,
                        sizeBytes = cursor.getLong(sizeCol),
                        width = cursor.getInt(widthCol),
                        height = cursor.getInt(heightCol),
                        durationMillis = if (durationCol >= 0) cursor.getLong(durationCol) else 0L,
                        bucketName = if (bucketCol >= 0) cursor.getString(bucketCol) else null
                    )
                }
            }
        return result
    }
}
