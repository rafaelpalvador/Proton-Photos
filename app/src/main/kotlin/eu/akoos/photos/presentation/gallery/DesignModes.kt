/*
 * Photos for Proton
 * Copyright (C) 2026 Akoos <https://akoos.eu>
 *
 * Source:  https://github.com/gitakoos/proton-photos
 * Website: https://www.photosforproton.eu
 *
 * This file is part of Photos for Proton.
 *
 * Photos for Proton is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License version 3 as
 * published by the Free Software Foundation.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */

package eu.akoos.photos.presentation.gallery

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import eu.akoos.photos.R
import eu.akoos.photos.data.preferences.SettingsKeys
import eu.akoos.photos.data.preferences.settingsDataStore
import eu.akoos.photos.domain.entity.GalleryItem
import eu.akoos.photos.presentation.places.PlacesViewModel
import eu.akoos.photos.presentation.theme.AppColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * The design modes Rafa approved on 24/12/2026, each behind its own switch in
 * Appearance > Design. Presentation only: nothing here touches login, crypto,
 * sync or the database. Absent keys read as the defaults below, so an install
 * from before the redesign opens with the new look and can turn it all off.
 */
data class DesignPrefs(
    val aurora: Boolean = true,
    val vaultHeader: Boolean = true,
    val photoOfDay: Boolean = true,
    val placesStrip: Boolean = true,
    val peopleBubbles: Boolean = true,
    val vaultBreathe: Boolean = true,
    val albumTheme: Boolean = true,
    val heatCalendar: Boolean = true,
    val frameMode: Boolean = false,
)

@Composable
internal fun rememberDesignPrefs(): DesignPrefs {
    val context = LocalContext.current
    val prefs by remember {
        context.settingsDataStore.data.map {
            DesignPrefs(
                aurora = it[SettingsKeys.DESIGN_AURORA] ?: true,
                vaultHeader = it[SettingsKeys.DESIGN_VAULT_HEADER] ?: true,
                photoOfDay = it[SettingsKeys.DESIGN_PHOTO_OF_DAY] ?: true,
                placesStrip = it[SettingsKeys.DESIGN_PLACES_STRIP] ?: true,
                peopleBubbles = it[SettingsKeys.DESIGN_PEOPLE_BUBBLES] ?: true,
                vaultBreathe = it[SettingsKeys.DESIGN_VAULT_BREATHE] ?: true,
                albumTheme = it[SettingsKeys.DESIGN_ALBUM_THEME] ?: true,
                heatCalendar = it[SettingsKeys.DESIGN_HEAT_CALENDAR] ?: true,
                frameMode = it[SettingsKeys.DESIGN_FRAME_MODE] ?: false,
            )
        }
    }.collectAsState(initial = DesignPrefs())
    return prefs
}

/**
 * Living aurora: a soft purple glow behind the timeline whose hue follows the
 * hour (rosy at dawn, violet at night). Drawn behind the grid, never over the
 * photos, and kept faint in the light theme.
 */
@Composable
internal fun AuroraBackground(modifier: Modifier = Modifier) {
    val colors = AppColors.current
    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val (top, side) = when (hour) {
        in 5..8 -> Color(0xFFFF8A65) to Color(0xFFD86CFF)   // dawn
        in 9..16 -> Color(0xFF6D4AFF) to Color(0xFF4C7DFF)  // day
        in 17..20 -> Color(0xFFD86CFF) to Color(0xFFFF8A65) // dusk
        else -> Color(0xFF6D4AFF) to Color(0xFFD86CFF)      // night
    }
    val strength = if (colors.isLight) 0.16f else 0.34f
    Box(
        modifier = modifier.background(
            Brush.radialGradient(
                colors = listOf(top.copy(alpha = strength), Color.Transparent),
                center = androidx.compose.ui.geometry.Offset(900f, -100f),
                radius = 1100f,
            ),
        ),
    ) {
        Box(
            modifier = Modifier.fillMaxSize().background(
                Brush.radialGradient(
                    colors = listOf(side.copy(alpha = strength * 0.7f), Color.Transparent),
                    center = androidx.compose.ui.geometry.Offset(-150f, 700f),
                    radius = 900f,
                ),
            ),
        )
    }
}

/** Real data the design header reads; every number comes from the gallery state. */
internal data class DesignHeaderData(
    val items: List<GalleryItem>,
    val people: List<PersonUi>,
    val selectedPersonId: Long?,
    val isSyncing: Boolean,
    val pendingUploads: Int,
    val hiddenCount: Int,
    val favoriteIds: Set<String>,
    val thumbnailUrls: State<Map<String, String>>,
)

/**
 * The design header above the timeline grid: search pill, vault cards, photo of
 * the day, people bubbles, places strip, heat calendar and the frame-mode card.
 * Each piece renders only while its switch is on and its data exists, so an
 * empty library never shows empty placeholders.
 */
@Composable
internal fun DesignHeader(
    prefs: DesignPrefs,
    data: DesignHeaderData,
    onSearchClick: () -> Unit,
    onHiddenClick: () -> Unit,
    onPhotoClick: (items: List<GalleryItem>, index: Int) -> Unit,
    onPersonSelected: (Long?) -> Unit,
    onPlaceClick: (latitude: Double, longitude: Double) -> Unit,
) {
    val colors = AppColors.current
    var frameOpen by remember { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp)) {
        // Search pill, glass over the aurora.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(999.dp))
                .background(colors.cardBg.copy(alpha = 0.72f))
                .border(0.5.dp, colors.cardBorder, RoundedCornerShape(999.dp))
                .clickable(onClick = onSearchClick)
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.Default.Search, contentDescription = null, tint = colors.fgMute, modifier = Modifier.size(20.dp))
            Text(stringResource(R.string.design_search_hint), color = colors.fgMute, fontSize = 15.sp)
        }

        if (prefs.vaultHeader) {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                VaultCard(
                    icon = Icons.Default.Lock,
                    title = stringResource(R.string.design_encrypted),
                    subtitle = stringResource(R.string.design_items_count, data.items.size),
                    breathe = prefs.vaultBreathe && data.isSyncing,
                    modifier = Modifier.weight(1f),
                )
                VaultCard(
                    icon = Icons.Default.CloudDone,
                    title = stringResource(
                        if (data.isSyncing) R.string.design_backup_active else R.string.design_backup_done,
                    ),
                    subtitle = if (data.pendingUploads > 0) {
                        stringResource(R.string.design_backup_pending, data.pendingUploads)
                    } else {
                        stringResource(R.string.design_items_count, data.items.size)
                    },
                    breathe = false,
                    modifier = Modifier.weight(1f),
                )
                VaultCard(
                    icon = Icons.Default.VisibilityOff,
                    title = stringResource(R.string.design_hidden),
                    subtitle = stringResource(R.string.design_items_count, data.hiddenCount),
                    breathe = false,
                    modifier = Modifier.weight(1f).clickable(onClick = onHiddenClick),
                )
            }
        }

        if (prefs.photoOfDay) PhotoOfDay(data, onPhotoClick)
        if (prefs.peopleBubbles && data.people.isNotEmpty()) {
            SectionTitle(stringResource(R.string.design_people_title))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                data.people.take(24).forEach { person ->
                    PersonTile(
                        person = person,
                        selected = data.selectedPersonId == person.personId,
                        onClick = {
                            onPersonSelected(
                                if (data.selectedPersonId == person.personId) null else person.personId,
                            )
                        },
                    )
                }
            }
        }
        if (prefs.placesStrip) PlacesStrip(onPlaceClick)
        if (prefs.heatCalendar) HeatCalendar(data.items)
        if (prefs.frameMode) {
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.linearGradient(listOf(colors.accent, colors.accent2)),
                    )
                    .clickable { frameOpen = true }
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = Color.White)
                Column {
                    Text(
                        stringResource(R.string.design_frame_title),
                        color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                    )
                    Text(
                        stringResource(R.string.design_frame_desc),
                        color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp,
                    )
                }
            }
        }
    }
    if (frameOpen) {
        FrameModeDialog(data = data, onDismiss = { frameOpen = false })
    }
}

@Composable
private fun SectionTitle(text: String) {
    val colors = AppColors.current
    Text(
        text = text,
        color = colors.fgPrimary,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 20.dp, bottom = 10.dp),
    )
}

@Composable
private fun VaultCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    breathe: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = AppColors.current
    // Breathing vault: the lock pulses while a backup runs.
    val scale = if (breathe) {
        val transition = rememberInfiniteTransition(label = "vaultBreathe")
        val s by transition.animateFloat(
            initialValue = 1f,
            targetValue = 1.18f,
            animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
            label = "vaultScale",
        )
        s
    } else {
        1f
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(colors.cardBg.copy(alpha = 0.72f))
            .border(0.5.dp, colors.cardBorder, RoundedCornerShape(22.dp))
            .padding(horizontal = 10.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (breathe) Color(0xFF30D158) else colors.accent,
            modifier = Modifier.size(22.dp).scale(scale),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            title, color = colors.fgPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Text(subtitle, color = colors.fgMute, fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
private fun PhotoOfDay(
    data: DesignHeaderData,
    onPhotoClick: (items: List<GalleryItem>, index: Int) -> Unit,
) {
    val colors = AppColors.current
    // Deterministic per calendar day, favourites first, so it changes daily and
    // never reshuffles on recomposition.
    val pick = remember(data.items, data.favoriteIds) {
        val favourites = data.items.filter { isItemFavorite(it, data.favoriteIds) }
        val pool = favourites.ifEmpty { data.items }
        if (pool.isEmpty()) {
            null
        } else {
            val day = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
            pool[(day * 31 + Calendar.getInstance().get(Calendar.YEAR)) % pool.size]
        }
    } ?: return
    val cloudId = (pick as? GalleryItem.CloudOnly)?.cloud?.linkId
        ?: (pick as? GalleryItem.Synced)?.cloud?.linkId
    val inputs = remember(pick, data.thumbnailUrls.value) {
        photoCellInputsFor(pick, cloudThumbnailUrl = cloudId?.let { data.thumbnailUrls.value[it] })
    }
    val dateLabel = remember(pick) {
        SimpleDateFormat("d MMMM yyyy", Locale.getDefault()).format(Date(pick.captureTimeMs))
    }
    SectionTitle(stringResource(R.string.design_photo_of_day_title))
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1.9f)
            .clip(RoundedCornerShape(26.dp))
            .background(colors.cardBg)
            .clickable {
                val index = data.items.indexOf(pick).coerceAtLeast(0)
                onPhotoClick(data.items, index)
            },
    ) {
        AsyncImage(
            model = inputs.imageData,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)),
                ),
            ),
        )
        Text(
            dateLabel,
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.align(Alignment.BottomStart).padding(16.dp),
        )
    }
}

@Composable
private fun PlacesStrip(onPlaceClick: (latitude: Double, longitude: Double) -> Unit) {
    val colors = AppColors.current
    val viewModel: PlacesViewModel = hiltViewModel()
    val places by viewModel.places.collectAsStateWithLifecycle()
    if (places.cities.isEmpty()) return
    SectionTitle(stringResource(R.string.design_places_title))
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        places.cities.take(16).forEach { city ->
            Column(
                modifier = Modifier
                    .width(156.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onPlaceClick(city.latitude, city.longitude) },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.35f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            Brush.linearGradient(listOf(colors.accent, colors.accent2)),
                        ),
                ) {
                    val cover = city.cover
                    if (cover != null) {
                        val inputs = remember(cover) { photoCellInputsFor(cover) }
                        AsyncImage(
                            model = inputs.imageData,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                Spacer(Modifier.height(7.dp))
                Text(
                    city.city, color = colors.fgPrimary, fontSize = 14.sp,
                    fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${city.countryName} · ${stringResource(R.string.design_items_count, city.count)}",
                    color = colors.fgMute, fontSize = 12.sp, maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun HeatCalendar(items: List<GalleryItem>) {
    val colors = AppColors.current
    // Counts per day for the last 53 weeks, computed once per item list.
    val weeks = remember(items) {
        val dayMs = 86_400_000L
        val today = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val counts = HashMap<Long, Int>()
        items.forEach { item ->
            val day = (item.captureTimeMs / dayMs) * dayMs
            counts[day] = (counts[day] ?: 0) + 1
        }
        val start = today - 52 * 7 * dayMs
        (0 until 53).map { week ->
            (0 until 7).map { dow -> counts[start + (week * 7 + dow) * dayMs] ?: 0 }
        }
    }
    if (weeks.all { week -> week.all { it == 0 } }) return
    val max = weeks.maxOf { week -> week.max() }.coerceAtLeast(1)
    SectionTitle(stringResource(R.string.design_heat_title))
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        weeks.forEach { week ->
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                week.forEach { count ->
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(
                                if (count == 0) {
                                    colors.cardBg
                                } else {
                                    colors.accent.copy(alpha = 0.25f + 0.75f * count / max)
                                },
                            ),
                    )
                }
            }
        }
    }
}

/**
 * Frame mode, minimum safe version: a fullscreen favourites slideshow while it
 * is open, tap to stop. No wakelock and no background work, so it can never
 * drain the battery behind the user's back.
 */
@Composable
private fun FrameModeDialog(data: DesignHeaderData, onDismiss: () -> Unit) {
    val pool = remember(data.items, data.favoriteIds) {
        data.items.filter { isItemFavorite(it, data.favoriteIds) }.ifEmpty { data.items }
    }
    if (pool.isEmpty()) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }
    var index by remember { mutableIntStateOf(0) }
    LaunchedEffect(pool) {
        while (true) {
            delay(6_000)
            index = (index + 1) % pool.size
        }
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val item = pool[index % pool.size]
        val cloudId = (item as? GalleryItem.CloudOnly)?.cloud?.linkId
            ?: (item as? GalleryItem.Synced)?.cloud?.linkId
        val inputs = remember(item, data.thumbnailUrls.value) {
            photoCellInputsFor(item, cloudThumbnailUrl = cloudId?.let { data.thumbnailUrls.value[it] })
        }
        Box(
            modifier = Modifier.fillMaxSize().background(Color.Black).clickable(onClick = onDismiss),
        ) {
            AsyncImage(
                model = inputs.imageData,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/**
 * Album theme: the average colour of the album cover, loaded through Coil at a
 * tiny size and averaged off the main thread. Null while loading, when the
 * cover is missing, or when the switch is off, so the album keeps its plain
 * background in every failure mode.
 */
@Composable
internal fun rememberAlbumCoverTint(coverThumbnailUrl: String?): Color? {
    val prefs = rememberDesignPrefs()
    val context = LocalContext.current
    var tint by remember(coverThumbnailUrl, prefs.albumTheme) { mutableStateOf<Color?>(null) }
    LaunchedEffect(coverThumbnailUrl, prefs.albumTheme) {
        tint = null
        if (!prefs.albumTheme || coverThumbnailUrl.isNullOrBlank()) return@LaunchedEffect
        tint = withContext(Dispatchers.IO) {
            runCatching {
                val request = ImageRequest.Builder(context)
                    .data(coverThumbnailUrl)
                    .size(48)
                    .allowHardware(false)
                    .build()
                val result = context.imageLoader.execute(request)
                val bitmap = (result.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap
                    ?: return@runCatching null
                var r = 0L; var g = 0L; var b = 0L; var n = 0L
                var y = 0
                while (y < bitmap.height) {
                    var x = 0
                    while (x < bitmap.width) {
                        val pixel = bitmap.getPixel(x, y)
                        r += android.graphics.Color.red(pixel)
                        g += android.graphics.Color.green(pixel)
                        b += android.graphics.Color.blue(pixel)
                        n++
                        x += 4
                    }
                    y += 4
                }
                if (n == 0L) null else Color(
                    red = (r / n).toInt(), green = (g / n).toInt(), blue = (b / n).toInt(),
                )
            }.getOrNull()
        }
    }
    return tint
}
