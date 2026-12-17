package dev.rafaelpalvador.protonphotosclone.domain.usecase

import dev.rafaelpalvador.protonphotosclone.domain.model.MediaGroup
import dev.rafaelpalvador.protonphotosclone.domain.repository.MediaRepository
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Carrega a mídia e agrupa por dia (Hoje / Ontem / data completa),
 * mantendo a ordem cronológica decrescente vinda do repositório.
 */
class GetGalleryMediaUseCase(
    private val repository: MediaRepository
) {
    suspend operator fun invoke(): List<MediaGroup> = group(repository.loadGalleryMedia())

    /** Agrupa uma lista ja pronta (local + nuvem unificadas). */
    fun group(items: List<dev.rafaelpalvador.protonphotosclone.domain.model.MediaItem>): List<MediaGroup> {
        if (items.isEmpty()) return emptyList()

        val todayStart = startOfDay(System.currentTimeMillis())
        val yesterdayStart = todayStart - DAY_MILLIS
        val formatter = SimpleDateFormat("d 'de' MMMM 'de' yyyy", Locale("pt", "BR"))

        return items
            .groupBy { startOfDay(it.dateTakenMillis) }
            .entries
            .sortedByDescending { it.key }
            .map { (dayStart, dayItems) ->
                val title = when (dayStart) {
                    todayStart -> "Hoje"
                    yesterdayStart -> "Ontem"
                    else -> formatter.format(dayStart)
                        .replaceFirstChar { it.titlecase(Locale("pt", "BR")) }
                }
                MediaGroup(title = title, dayStartMillis = dayStart, items = dayItems.sortedByDescending { it.dateTakenMillis })
            }
    }

    private fun startOfDay(millis: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = millis
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    private companion object {
        const val DAY_MILLIS = 24L * 60L * 60L * 1000L
    }
}
