package dev.rafaelpalvador.protonphotosclone.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * ÚNICA fonte de cores do app.
 *
 * Para trocar a identidade visual inteira no futuro, mexa só aqui
 * (e em Type.kt / Shape.kt). Nenhuma tela deve declarar Color(...) solto.
 *
 * Paleta Proton (Fase 1):
 *  - Roxo principal ........ #6D4AFF
 *  - Fundo escuro profundo . #1B1340
 *  - Fundo escuro base ..... #16141C
 *  - Superfícies ........... #252230
 *  - Texto sobre escuro .... #FFFFFF
 */
object ProtonPalette {
    // Marca
    val Primary = Color(0xFF6D4AFF)
    val PrimaryDark = Color(0xFF5837D6)
    val PrimaryLight = Color(0xFF8A6FFF)
    val OnPrimary = Color(0xFFFFFFFF)
    val PrimaryContainerDark = Color(0xFF2E1F66)
    val OnPrimaryContainerDark = Color(0xFFE3DBFF)
    val PrimaryContainerLight = Color(0xFFE7E0FF)
    val OnPrimaryContainerLight = Color(0xFF2A1470)

    // Escuro
    val BackgroundDeep = Color(0xFF1B1340)
    val BackgroundDark = Color(0xFF16141C)
    val SurfaceDark = Color(0xFF252230)
    val SurfaceVariantDark = Color(0xFF2E2A3D)
    val SurfaceContainerDark = Color(0xFF1E1B28)
    val OnBackgroundDark = Color(0xFFFFFFFF)
    val OnSurfaceDark = Color(0xFFF4F2FA)
    val OnSurfaceVariantDark = Color(0xFFC9C4D8)
    val OutlineDark = Color(0xFF4A445F)
    val OutlineVariantDark = Color(0xFF37324A)

    // Claro
    val BackgroundLight = Color(0xFFF7F5FC)
    val SurfaceLight = Color(0xFFFFFFFF)
    val SurfaceVariantLight = Color(0xFFEAE6F6)
    val SurfaceContainerLight = Color(0xFFF0ECFA)
    val OnBackgroundLight = Color(0xFF1B1340)
    val OnSurfaceLight = Color(0xFF201A33)
    val OnSurfaceVariantLight = Color(0xFF5B5470)
    val OutlineLight = Color(0xFF8B84A3)
    val OutlineVariantLight = Color(0xFFD8D2EA)

    // Estados / apoio
    val Error = Color(0xFFFF6B6B)
    val OnError = Color(0xFF2B0000)
    val ErrorContainerDark = Color(0xFF5C1A1A)
    val OnErrorContainerDark = Color(0xFFFFDAD6)
    val Success = Color(0xFF3DD68C)
    val Warning = Color(0xFFFFB648)

    // Sobre mídia (visualizador e selos na grade)
    val Scrim = Color(0x99000000)
    val OnMedia = Color(0xFFFFFFFF)
    val ViewerBackground = Color(0xFF000000)
}
