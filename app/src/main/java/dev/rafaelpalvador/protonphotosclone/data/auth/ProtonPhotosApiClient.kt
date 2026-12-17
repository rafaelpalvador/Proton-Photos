package dev.rafaelpalvador.protonphotosclone.data.auth

import android.os.Build
import dev.rafaelpalvador.protonphotosclone.BuildConfig
import me.proton.core.network.domain.ApiClient
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Identidade do cliente perante a API do Proton.
 *
 * User-Agent proprio e transparente: diz o nome real deste app e que ele
 * nao e oficial. Nada de fingir ser o Proton Drive.
 */
@Singleton
class ProtonPhotosApiClient @Inject constructor() : ApiClient {

    // Formato aceito pelo validador do Proton Core, roteado pelo produto Drive.
    override val appVersionHeader: String =
        "external-drive-rafaelpalvador_proton_photos_clone@${BuildConfig.VERSION_NAME}-stable"

    override val userAgent: String = buildString {
        append("ProtonPhotosClone/").append(BuildConfig.VERSION_NAME)
        append(" (Android ").append(Build.VERSION.RELEASE)
        append("; ").append(Build.BRAND).append(' ').append(Build.MODEL)
        append("; cliente nao oficial, sem afiliacao com a Proton AG)")
    }

    override val enableDebugLogging: Boolean = false

    override suspend fun shouldUseDoh(): Boolean = true

    override fun forceUpdate(errorMessage: String) {
        // Sem telemetria: apenas registramos localmente via log do sistema.
        android.util.Log.w("ProtonPhotosClone", "API pediu atualizacao: $errorMessage")
    }
}
