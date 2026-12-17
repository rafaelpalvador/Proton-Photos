package dev.rafaelpalvador.protonphotosclone.ui.viewer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import dev.rafaelpalvador.protonphotosclone.domain.model.MediaItem
import dev.rafaelpalvador.protonphotosclone.ui.theme.ProtonPalette
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Visualizador em tela cheia: swipe entre itens (HorizontalPager),
 * pinch-to-zoom + toque duplo nas fotos e ExoPlayer nos vídeos.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ViewerScreen(
    items: List<MediaItem>,
    initialIndex: Int,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    /** Baixa e descriptografa foto so da nuvem, devolvendo Uri local em cache. */
    resolveCloudUri: suspend (MediaItem) -> android.net.Uri? = { null }
) {
    BackHandler(onBack = onClose)
    if (items.isEmpty()) {
        LaunchedEffect(Unit) { onClose() }
        return
    }

    val pagerState = rememberPagerState(
        initialPage = initialIndex.coerceIn(0, items.lastIndex),
        pageCount = { items.size }
    )
    val currentItem = items[pagerState.currentPage]

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ProtonPalette.ViewerBackground)
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = 1
        ) { page ->
            val item = items[page]
            if (item.isVideo) {
                VideoPage(
                    item = item,
                    isCurrentPage = page == pagerState.currentPage,
                    resolveCloudUri = resolveCloudUri
                )
            } else {
                ZoomableImagePage(item = item, resolveCloudUri = resolveCloudUri)
            }
        }

        // Barra superior sobre a mídia
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .background(ProtonPalette.Scrim)
                .statusBarsPadding()
                .padding(horizontal = 4.dp, vertical = 6.dp)
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = onClose, modifier = Modifier.align(Alignment.CenterStart)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Voltar",
                        tint = ProtonPalette.OnMedia
                    )
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 52.dp, end = 16.dp)
                ) {
                    Text(
                        text = currentItem.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = ProtonPalette.OnMedia,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = formatDate(currentItem.dateTakenMillis) +
                            "  ·  ${pagerState.currentPage + 1} de ${items.size}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ProtonPalette.OnMedia
                    )
                }
            }
        }
    }
}

@Composable
private fun ZoomableImagePage(
    item: MediaItem,
    resolveCloudUri: suspend (MediaItem) -> android.net.Uri? = { null }
) {
    var resolvedUri by remember(item.id) {
        mutableStateOf(if (item.isCloudOnly) item.thumbnailUri else item.uri)
    }
    var isDownloading by remember(item.id) { mutableStateOf(item.isCloudOnly) }
    LaunchedEffect(item.id) {
        if (item.isCloudOnly) {
            resolvedUri = resolveCloudUri(item) ?: item.thumbnailUri
            isDownloading = false
        }
    }
    val context = LocalContext.current
    var scale by remember(item.id) { mutableFloatStateOf(1f) }
    var offset by remember(item.id) { mutableStateOf(Offset.Zero) }

    val transformableState = rememberTransformableState { zoomChange, panChange, _ ->
        scale = (scale * zoomChange).coerceIn(1f, 6f)
        offset = if (scale > 1f) offset + panChange else Offset.Zero
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(item.id) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.5f
                        }
                    }
                )
            }
            .transformable(state = transformableState),
        contentAlignment = Alignment.Center
    ) {
        if (isDownloading) {
            CircularProgressIndicator(color = ProtonPalette.OnMedia)
        }
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(resolvedUri)
                .crossfade(true)
                .build(),
            contentDescription = item.displayName,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offset.x,
                    translationY = offset.y
                )
        )
    }
}

@Composable
private fun VideoPage(
    item: MediaItem,
    isCurrentPage: Boolean,
    resolveCloudUri: suspend (MediaItem) -> android.net.Uri? = { null }
) {
    var resolvedUri by remember(item.id) {
        mutableStateOf(if (item.isCloudOnly) item.thumbnailUri else item.uri)
    }
    LaunchedEffect(item.id, isCurrentPage) {
        if (item.isCloudOnly && isCurrentPage) {
            resolvedUri = resolveCloudUri(item) ?: item.thumbnailUri
        }
    }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Player só existe na página atual: economiza memória e evita áudio fantasma.
    if (!isCurrentPage) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ProtonPalette.ViewerBackground),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context).data(resolvedUri).build(),
                contentDescription = item.displayName,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }
        return
    }

    val exoPlayer = remember(item.id, resolvedUri) {
        ExoPlayer.Builder(context).build().apply {
            resolvedUri?.let { setMediaItem(ExoMediaItem.fromUri(it)) }
            prepare()
            playWhenReady = true
        }
    }

    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> exoPlayer.pause()
                Lifecycle.Event.ON_RESUME -> exoPlayer.play()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            exoPlayer.release()
        }
    }

    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                player = exoPlayer
                useController = true
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}

private fun formatDate(millis: Long): String =
    SimpleDateFormat("d 'de' MMM 'de' yyyy, HH:mm", Locale("pt", "BR")).format(millis)
