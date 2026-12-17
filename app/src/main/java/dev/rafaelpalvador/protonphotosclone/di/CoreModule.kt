package dev.rafaelpalvador.protonphotosclone.di

import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.rafaelpalvador.protonphotosclone.data.auth.ProtonPhotosApiClient
import me.proton.core.account.domain.entity.AccountType
import me.proton.core.domain.entity.AppStore
import me.proton.core.domain.entity.Product
import me.proton.core.humanverification.presentation.HumanVerificationApiHost
import me.proton.core.humanverification.presentation.utils.HumanVerificationVersion
import me.proton.core.network.data.client.ExtraHeaderProviderImpl
import me.proton.core.network.data.di.AlternativeApiPins
import me.proton.core.network.data.di.BaseProtonApiUrl
import me.proton.core.network.data.di.CertificatePins
import me.proton.core.network.data.di.DohProviderUrls
import me.proton.core.network.domain.ApiClient
import me.proton.core.network.domain.client.ExtraHeaderProvider
import me.proton.core.network.domain.serverconnection.DohAlternativesListener
import me.proton.core.payment.presentation.entity.SecureEndpoint
import me.proton.core.plan.domain.SupportSignupPaidPlans
import me.proton.core.plan.domain.SupportUpgradePaidPlans
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import javax.inject.Singleton

/**
 * Ligacoes que o Proton Core espera que o app forneca.
 * O resto (auth, conta, chaves, rede) vem dos modulos dagger oficiais.
 */
@Module
@InstallIn(SingletonComponent::class)
object CoreModule {

    @Provides
    @Singleton
    fun provideProduct(): Product = Product.Drive

    @Provides
    @Singleton
    @BaseProtonApiUrl
    fun provideBaseApiUrl(): HttpUrl = "https://drive-api.proton.me/".toHttpUrl()

    @Provides
    @Singleton
    @DohProviderUrls
    fun provideDohProviderUrls(): Array<String> = arrayOf(
        "https://dns11.quad9.net/dns-query/",
        "https://cloudflare-dns.com/dns-query/"
    )

    // Pins SPKI publicos de *.proton.me, os mesmos usados pelos apps oficiais.
    @Provides
    @Singleton
    @CertificatePins
    fun provideCertificatePins(): Array<String> = arrayOf(
        "drtmcR2kFkM8qJClsuWgUzxgBkePfRCkRpqUesyDmeE=",
        "YRGlaY0jyJ4Jw2/4M8FIftwbDIQfh8Sdro96CeEel54=",
        "AfMENBVvOS8MnISprtvyPsjKlPooqh8nMB/pvCrpJpw=",
        "CT56BhOTmj5ZIPgb/xD5mH8rY3BLo/MlhP7oPyJUEDo=",
        "35Dx28/uzN3LeltkCBQ8RHK0tlNSa2kCpCRGNp34Gxc=",
        "qYIukVc63DEITct8sFT7ebIq5qsWmuscaIKeJx+5J5A="
    )

    @Provides
    @Singleton
    @AlternativeApiPins
    fun provideAlternativeApiPins(): List<String> = listOf(
        "EU6TS9MO0L/GsDHvVc9D5fChYLNy5JdGYpJw0ccgetM=",
        "iKPIHPnDNqdkvOnTClQ8zQAIKG0XavaPkcEo0LBAABA=",
        "MSlVrBCdL0hKyczvgYVSRNm88RicyY04Q2y5qrBt0xA=",
        "C2UxW0T1Ckl9s+8cXfjXxlEqwAfPM4HiW2y3UdtBeCw="
    )

    @Provides
    @Singleton
    fun provideExtraHeaderProvider(): ExtraHeaderProvider = ExtraHeaderProviderImpl()

    @Provides
    @Singleton
    fun provideDohAlternativesListener(): DohAlternativesListener =
        object : DohAlternativesListener {
            override suspend fun onAlternativesUnblock(alternativesBlockCall: suspend () -> Unit) =
                alternativesBlockCall()

            override suspend fun onProxiesFailed() = Unit
        }

    // Pagamentos desligados: endpoint impossivel de resolver, falha rapido se algo tentar.
    @Provides
    @Singleton
    fun provideSecureEndpoint(): SecureEndpoint = SecureEndpoint("localhost")

    @Provides
    @Singleton
    fun provideAppStore(): AppStore = AppStore.GooglePlay

    @Provides
    @Singleton
    fun provideAccountType(): AccountType = AccountType.External

    @Provides
    @Singleton
    @SupportSignupPaidPlans
    fun provideSupportSignupPaidPlans(): Boolean = false

    @Provides
    @Singleton
    @SupportUpgradePaidPlans
    fun provideSupportUpgradePaidPlans(): Boolean = false

    @Provides
    @Singleton
    @HumanVerificationApiHost
    fun provideHumanVerificationApiHost(): String = "https://verify.proton.me"

    @Provides
    @Singleton
    fun provideHumanVerificationVersion(): HumanVerificationVersion =
        HumanVerificationVersion.HV3
}

@Module
@InstallIn(SingletonComponent::class)
abstract class NetworkModule {

    @Binds
    @Singleton
    abstract fun bindApiClient(impl: ProtonPhotosApiClient): ApiClient
}
