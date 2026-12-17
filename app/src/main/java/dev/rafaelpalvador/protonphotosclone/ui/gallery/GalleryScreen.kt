package dev.rafaelpalvador.protonphotosclone.ui.gallery

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import dev.rafaelpalvador.protonphotosclone.domain.model.MediaItem
import dev.rafaelpalvador.protonphotosclone.domain.model.SyncStatus
import dev.rafaelpalvador.protonphotosclone.ui.theme.ProtonCorners
import dev.rafaelpalvador.protonphotosclone.ui.theme.ProtonPalette

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun GalleryScreen(
    state: GalleryUiState,
    isPartialAccess: Boolean,
    onRefresh: () -> Unit,
    onItemClick: (index: Int) -> Unit,
    modifier: Modifier = Modifier,
    accountLabel: String? = null,
    backupProgress: Float? = null,
    onProfileClick: () -> Unit = {},
    onSettingsClick: () -> Unit = {}
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "ProtonPhotosClone",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = when {
                                isPartialAccess -> "Acesso parcial às fotos selecionadas"
                                accountLabel != null -> accountLabel
                                else -> "Galeria local, sem conta"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Atualizar galeria")
                    }
                    IconButton(onClick = onSettingsClick) {
                        Icon(Icons.Filled.Settings, contentDescription = "Configurações")
                    }
                    IconButton(onClick = onProfileClick) {
                        Icon(
                            Icons.Filled.AccountCircle,
                            contentDescription = if (accountLabel != null) {
                                "Conta: $accountLabel"
                            } else {
                                "Entrar com conta Proton"
                            }
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (backupProgress != null) {
                LinearProgressIndicator(
                    progress = { backupProgress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Backup cifrado em andamento…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }
            if (state.cloudErrorMessage != null) {
                Text(
                    text = "Nuvem: ${state.cloudErrorMessage}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }
            Box(modifier = Modifier.fillMaxSize()) {
            when {
                state.isLoading && state.groups.isEmpty() -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                state.errorMessage != null && state.groups.isEmpty() -> {
                    EmptyMessage(
                        title = "Algo deu errado",
                        body = state.errorMessage,
                        actionLabel = "Tentar de novo",
                        onAction = onRefresh
                    )
                }
                state.isEmpty -> {
                    EmptyMessage(
                        title = "Nenhuma foto ou vídeo",
                        body = "Não encontramos mídia neste aparelho com o acesso atual.",
                        actionLabel = "Atualizar",
                        onAction = onRefresh
                    )
                }
                else -> {
                    // Índice global de cada item, para abrir o visualizador no ponto certo.
                    val indexById = state.allItems
                        .mapIndexed { index, item -> item.id to index }
                        .toMap()

                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 108.dp),
                        contentPadding = PaddingValues(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        state.groups.forEach { group ->
                            item(key = "header-${group.dayStartMillis}", span = { GridItemSpan(maxLineSpan) }) {
                                Text(
                                    text = group.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.background)
                                        .padding(horizontal = 10.dp, vertical = 12.dp)
                                )
                            }
                            items(
                                items = group.items,
                                key = { it.id },
                                span = { GridItemSpan(1) }
                            ) { item ->
                                MediaThumbnail(
                                    item = item,
                                    onClick = { indexById[item.id]?.let(onItemClick) }
                                )
                            }
                        }
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun MediaThumbnail(item: MediaItem, onClick: () -> Unit) {
    val context = LocalContext.current
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(ProtonCorners.Thumbnail)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
    ) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(item.thumbnailUri ?: item.uri)
                .size(360)
                .precision(Precision.INEXACT)
                .crossfade(true)
                .build(),
            contentDescription = item.displayName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        if (item.isVideo) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(5.dp)
                    .clip(ProtonCorners.Pill)
                    .background(ProtonPalette.Scrim)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = ProtonPalette.OnMedia,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = formatDuration(item.durationMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = ProtonPalette.OnMedia
                )
            }
        }

        when (item.syncStatus) {
            SyncStatus.SYNCED -> SyncBadge(
                icon = { Icon(Icons.Filled.CloudDone, null, tint = ProtonPalette.Success) },
                modifier = Modifier.align(Alignment.TopEnd)
            )
            SyncStatus.PENDING_UPLOAD -> SyncBadge(
                icon = { Icon(Icons.Filled.CloudUpload, null, tint = ProtonPalette.Warning) },
                modifier = Modifier.align(Alignment.TopEnd)
            )
            SyncStatus.CLOUD_ONLY -> SyncBadge(
                icon = { Icon(Icons.Filled.Cloud, null, tint = ProtonPalette.OnMedia) },
                modifier = Modifier.align(Alignment.TopEnd)
            )
            SyncStatus.LOCAL_ONLY -> Unit // local-first: sem selo, é o padrão
        }
        if (item.isCloudOnly && item.thumbnailUri == null) {
            Icon(
                imageVector = Icons.Filled.Cloud,
                contentDescription = "Foto apenas na nuvem",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(28.dp)
            )
        }
    }
}

@Composable
private fun SyncBadge(icon: @Composable () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .padding(5.dp)
            .clip(ProtonCorners.Pill)
            .background(ProtonPalette.Scrim)
            .padding(3.dp)
    ) {
        Box(modifier = Modifier.size(14.dp)) { icon() }
    }
}

@Composable
private fun EmptyMessage(
    title: String,
    body: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        content = {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PhotoLibrary,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(52.dp)
                    )
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Button(onClick = onAction, shape = MaterialTheme.shapes.medium) {
                        Text(actionLabel)
                    }
                }
            }
        }
    )
}

private fun formatDuration(durationMillis: Long): String {
    val totalSeconds = (durationMillis / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}
