package dev.rafaelpalvador.protonphotosclone.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * Cantos arredondados centralizados.
 * As telas usam MaterialTheme.shapes.* ou estes valores nomeados,
 * nunca RoundedCornerShape(...) solto com número mágico.
 */
object ProtonCorners {
    val Thumbnail = RoundedCornerShape(4.dp)
    val Card = RoundedCornerShape(16.dp)
    val Sheet = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    val Pill = RoundedCornerShape(percent = 50)
}

val ProtonShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)
