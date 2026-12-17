package dev.rafaelpalvador.protonphotosclone.ui.gallery

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.rafaelpalvador.protonphotosclone.data.drive.DriveRepository
import dev.rafaelpalvador.protonphotosclone.domain.model.MediaGroup
import dev.rafaelpalvador.protonphotosclone.domain.model.MediaItem
import dev.rafaelpalvador.protonphotosclone.domain.model.SyncStatus
import dev.rafaelpalvador.protonphotosclone.domain.usecase.GetGalleryMediaUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import me.proton.core.domain.entity.UserId

data class GalleryUiState(
    val isLoading: Boolean = true,
    val groups: List<MediaGroup> = emptyList(),
    val errorMessage: String? = null,
    val cloudErrorMessage: String? = null
) {
    val allItems: List<MediaItem> get() = groups.flatMap { it.items }
    val isEmpty: Boolean get() = !isLoading && errorMessage == null && groups.isEmpty()
}

/**
 * Galeria unificada: fotos locais e fotos so da nuvem na mesma grade
 * cronologica. Sem conta, funciona 100% offline so com o local.
 */
class GalleryViewModel(
    private val getGalleryMedia: GetGalleryMediaUseCase,
    private val driveRepository: DriveRepository? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(GalleryUiState())
    val uiState: StateFlow<GalleryUiState> = _uiState.asStateFlow()

    private var localItems: List<MediaItem> = emptyList()
    private var cloudItems: List<MediaItem> = emptyList()

    fun load(userId: UserId? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching { getGalleryMedia.group(localItemsFromRepository()) }
                .onSuccess { groups ->
                    _uiState.update { it.copy(isLoading = false, groups = groups) }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = error.message ?: "Nao foi possivel ler a galeria."
                        )
                    }
                }
            if (userId != null) loadCloud(userId)
        }
    }

    private suspend fun localItemsFromRepository(): List<MediaItem> {
        // Reusa o caso de uso para ler o local e guarda a lista achatada.
        val groups = getGalleryMedia()
        localItems = groups.flatMap { it.items }
        return merge()
    }

    fun loadCloud(userId: UserId) {
        val repository = driveRepository ?: return
        viewModelScope.launch {
            runCatching { repository.loadCloudPhotos(userId) }
                .onSuccess { cloud ->
                    cloudItems = cloud
                    _uiState.update {
                        it.copy(
                            groups = getGalleryMedia.group(merge()),
                            cloudErrorMessage = null
                        )
                    }
                    loadThumbnails(userId)
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            cloudErrorMessage = error.message
                                ?: "Nao foi possivel carregar as fotos da nuvem."
                        )
                    }
                }
        }
    }

    private fun loadThumbnails(userId: UserId) {
        val repository = driveRepository ?: return
        viewModelScope.launch {
            cloudItems.forEach { item ->
                if (item.thumbnailUri == null) {
                    val uri = repository.downloadThumbnail(userId, item)
                    if (uri != null) {
                        cloudItems = cloudItems.map {
                            if (it.id == item.id) it.copy(thumbnailUri = uri) else it
                        }
                        _uiState.update { it.copy(groups = getGalleryMedia.group(merge())) }
                    }
                }
            }
        }
    }

    /**
     * Une local e nuvem sem duplicar: foto local ja sincronizada aparece
     * uma vez, com selo de sincronizada; a copia so da nuvem entra ao lado.
     */
    private fun merge(): List<MediaItem> {
        val syncedLinkIds = localItems.mapNotNull { it.cloudLinkId }.toSet()
        val cloudOnly = cloudItems.filter { it.cloudLinkId !in syncedLinkIds }
        return (localItems + cloudOnly).sortedByDescending { it.dateTakenMillis }
    }

    fun clearCloud() {
        cloudItems = emptyList()
        _uiState.update {
            it.copy(groups = getGalleryMedia.group(localItems), cloudErrorMessage = null)
        }
    }

    companion object {
        fun factory(
            getGalleryMedia: GetGalleryMediaUseCase,
            driveRepository: DriveRepository? = null
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    GalleryViewModel(getGalleryMedia, driveRepository) as T
            }
    }
}
