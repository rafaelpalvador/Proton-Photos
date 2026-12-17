package dev.rafaelpalvador.protonphotosclone.di

import android.content.Context
import dev.rafaelpalvador.protonphotosclone.data.local.ProtonPhotosDatabase
import dev.rafaelpalvador.protonphotosclone.data.mediastore.MediaStoreDataSource
import dev.rafaelpalvador.protonphotosclone.data.repository.MediaRepositoryImpl
import dev.rafaelpalvador.protonphotosclone.domain.repository.MediaRepository
import dev.rafaelpalvador.protonphotosclone.domain.usecase.GetGalleryMediaUseCase

/**
 * Injeção de dependência manual (sem Hilt nesta fase, para manter a base leve).
 * Se o projeto crescer, este é o ponto único para migrar.
 */
class AppContainer(context: Context) {

    private val database: ProtonPhotosDatabase =
        ProtonPhotosDatabase.getInstance(context)

    val mediaRepository: MediaRepository = MediaRepositoryImpl(
        mediaStore = MediaStoreDataSource(context),
        dao = database.mediaMetadataDao()
    )

    val getGalleryMedia: GetGalleryMediaUseCase =
        GetGalleryMediaUseCase(mediaRepository)
}
