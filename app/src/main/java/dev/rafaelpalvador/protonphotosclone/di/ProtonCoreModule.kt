package dev.rafaelpalvador.protonphotosclone.di

import android.content.Context
import androidx.room.Room
import androidx.work.WorkManager
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.Multibinds
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import me.proton.core.account.data.db.AccountDatabase
import me.proton.core.accountmanager.presentation.AccountManagerOrchestrator
import me.proton.core.auth.data.db.AuthDatabase
import me.proton.core.auth.domain.usecase.PostLoginAccountSetup
import me.proton.core.auth.presentation.HelpOptionHandler
import me.proton.core.biometric.domain.AuthenticatorsResolver
import me.proton.core.biometric.domain.BiometricAuthenticator
import me.proton.core.biometric.domain.CheckBiometricAuthAvailability
import me.proton.core.challenge.data.ChallengeManagerImpl
import me.proton.core.challenge.data.repository.ChallengeRepositoryImpl
import me.proton.core.challenge.domain.repository.ChallengeRepository
import me.proton.core.challenge.data.db.ChallengeDatabase
import me.proton.core.challenge.domain.ChallengeManager
import me.proton.core.compose.theme.AppTheme
import me.proton.core.domain.entity.AppStore
import me.proton.core.domain.entity.UserId
import me.proton.core.eventmanager.data.db.EventMetadataDatabase
import me.proton.core.eventmanager.domain.EventListener
import me.proton.core.featureflag.data.db.FeatureFlagDatabase
import me.proton.core.humanverification.data.db.HumanVerificationDatabase
import me.proton.core.key.data.db.KeySaltDatabase
import me.proton.core.key.data.db.PublicAddressDatabase
import me.proton.core.notification.data.local.db.NotificationDatabase
import me.proton.core.observability.data.db.ObservabilityDatabase
import me.proton.core.payment.domain.PurchaseManager
import me.proton.core.payment.domain.entity.GooglePurchaseToken
import me.proton.core.payment.domain.entity.ProtonPaymentToken
import me.proton.core.payment.domain.entity.Purchase
import me.proton.core.payment.domain.features.IsMobileUpgradesEnabled
import me.proton.core.payment.domain.features.IsPaymentsV5Enabled
import me.proton.core.payment.domain.repository.GooglePurchaseRepository
import me.proton.core.payment.domain.repository.PaymentsRepository
import me.proton.core.payment.domain.repository.PurchaseRepository
import me.proton.core.payment.domain.usecase.AcknowledgeGooglePlayPurchase
import me.proton.core.payment.domain.usecase.ConvertToObservabilityGiapStatus
import me.proton.core.payment.domain.usecase.FindUnacknowledgedGooglePurchase
import me.proton.core.payment.domain.usecase.GetStorePrice
import me.proton.core.payment.domain.usecase.GoogleServicesUtils
import me.proton.core.payment.domain.usecase.PaymentProvider
import me.proton.core.payment.domain.usecase.ProtonIAPBillingLibrary
import me.proton.core.payment.presentation.ActivePaymentProvider
import me.proton.core.push.domain.entity.Push
import me.proton.core.push.domain.entity.PushId
import me.proton.core.push.domain.entity.PushObjectType
import me.proton.core.push.domain.remote.PushRemoteDataSource
import me.proton.core.push.domain.repository.PushRepository
import me.proton.core.telemetry.data.db.TelemetryDatabase
import me.proton.core.user.data.db.AddressDatabase
import me.proton.core.user.data.db.UserDatabase
import me.proton.core.user.domain.entity.User
import me.proton.core.usersettings.data.api.UserSettingsRemoteDataSourceImpl
import me.proton.core.usersettings.data.db.UserSettingsLocalDataSourceImpl
import me.proton.core.usersettings.domain.repository.UserSettingsLocalDataSource
import me.proton.core.usersettings.data.db.OrganizationDatabase
import me.proton.core.usersettings.data.db.UserSettingsDatabase
import me.proton.core.usersettings.data.repository.UserSettingsRepositoryImpl
import me.proton.core.usersettings.domain.repository.UserSettingsRemoteDataSource
import me.proton.core.usersettings.domain.repository.UserSettingsRepository
import java.util.Optional
import javax.inject.Singleton

/**
 * Bindings que os modulos dagger do Proton Core nao fornecem e que o app
 * precisa declarar: banco Room unico, WorkManager e stubs das funcoes que
 * este cliente nao usa (pagamentos Google, push, biometria).
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class ProtonCoreModule {

    @Multibinds
    abstract fun bindEventListeners(): Set<@JvmSuppressWildcards EventListener<*, *>>

    @Binds abstract fun bindAccountDatabase(db: ProtonCoreDatabase): AccountDatabase
    @Binds abstract fun bindUserDatabase(db: ProtonCoreDatabase): UserDatabase
    @Binds abstract fun bindAddressDatabase(db: ProtonCoreDatabase): AddressDatabase
    @Binds abstract fun bindKeySaltDatabase(db: ProtonCoreDatabase): KeySaltDatabase
    @Binds abstract fun bindPublicAddressDatabase(db: ProtonCoreDatabase): PublicAddressDatabase
    @Binds abstract fun bindHumanVerificationDatabase(db: ProtonCoreDatabase): HumanVerificationDatabase
    @Binds abstract fun bindFeatureFlagDatabase(db: ProtonCoreDatabase): FeatureFlagDatabase
    @Binds abstract fun bindAuthDatabase(db: ProtonCoreDatabase): AuthDatabase
    @Binds abstract fun bindChallengeDatabase(db: ProtonCoreDatabase): ChallengeDatabase
    @Binds abstract fun bindNotificationDatabase(db: ProtonCoreDatabase): NotificationDatabase
    @Binds abstract fun bindUserSettingsDatabase(db: ProtonCoreDatabase): UserSettingsDatabase
    @Binds abstract fun bindOrganizationDatabase(db: ProtonCoreDatabase): OrganizationDatabase
    @Binds abstract fun bindEventMetadataDatabase(db: ProtonCoreDatabase): EventMetadataDatabase
    @Binds abstract fun bindObservabilityDatabase(db: ProtonCoreDatabase): ObservabilityDatabase
    @Binds abstract fun bindTelemetryDatabase(db: ProtonCoreDatabase): TelemetryDatabase

    @Binds abstract fun bindChallengeManager(impl: ChallengeManagerImpl): ChallengeManager
    @Binds abstract fun bindChallengeRepository(impl: ChallengeRepositoryImpl): ChallengeRepository
    @Binds abstract fun bindUserSettingsLocalDataSource(
        impl: UserSettingsLocalDataSourceImpl
    ): UserSettingsLocalDataSource
    @Binds abstract fun bindUserSettingsRepository(impl: UserSettingsRepositoryImpl): UserSettingsRepository
    @Binds abstract fun bindUserSettingsRemoteDataSource(
        impl: UserSettingsRemoteDataSourceImpl
    ): UserSettingsRemoteDataSource

    companion object {

        @Provides
        @Singleton
        fun provideProtonCoreDatabase(@ApplicationContext context: Context): ProtonCoreDatabase =
            Room.databaseBuilder(context, ProtonCoreDatabase::class.java, "proton_core.db")
                .fallbackToDestructiveMigration()
                .build()

        @Provides
        @Singleton
        fun provideWorkManager(@ApplicationContext context: Context): WorkManager =
            WorkManager.getInstance(context)

        @Provides
        @Singleton
        fun provideAccountManagerOrchestrator(): AccountManagerOrchestrator =
            object : AccountManagerOrchestrator {
                override fun register(caller: androidx.activity.result.ActivityResultCaller) = Unit
                override fun unregister() = Unit
                override fun startPasswordManagementWorkflow(userId: UserId) = Unit
                override fun startUpdateRecoveryEmailWorkflow(userId: UserId) = Unit
                override fun startSecurityKeysWorkflow(userId: UserId) = Unit
            }

        @Provides
        @Singleton
        fun providePostLoginUserCheck(): PostLoginAccountSetup.UserCheck =
            object : PostLoginAccountSetup.UserCheck {
                override suspend fun invoke(user: User): PostLoginAccountSetup.UserCheckResult =
                    PostLoginAccountSetup.UserCheckResult.Success
            }

        @Provides
        @Singleton
        fun provideAppTheme(): AppTheme = AppTheme { content -> content() }

        @Provides
        @Singleton
        fun provideHelpOptionHandler(): HelpOptionHandler =
            object : HelpOptionHandler {
                override fun onForgotUsername(context: androidx.appcompat.app.AppCompatActivity) = Unit
                override fun onForgotPassword(context: androidx.appcompat.app.AppCompatActivity) = Unit
                override fun onCustomerSupport(context: androidx.appcompat.app.AppCompatActivity) = Unit
                override fun onOtherSignInIssues(context: androidx.appcompat.app.AppCompatActivity) = Unit
                override fun onTroubleshoot(context: androidx.appcompat.app.AppCompatActivity) = Unit
            }

        @Provides
        @Singleton
        fun provideCheckBiometricAuthAvailability(): CheckBiometricAuthAvailability =
            object : CheckBiometricAuthAvailability {
                override fun invoke(
                    allowedAuthenticators: Set<BiometricAuthenticator>,
                    authenticatorsResolver: AuthenticatorsResolver,
                ): CheckBiometricAuthAvailability.Result =
                    CheckBiometricAuthAvailability.Result.Failure.NoHardware
            }

        // Pagamentos: este cliente nao vende nada, tudo desligado.
        @Provides
        @Singleton
        fun provideProtonIAPBillingLibrary(): ProtonIAPBillingLibrary =
            object : ProtonIAPBillingLibrary {
                override fun isAvailable(): Boolean = false
            }

        @Provides
        @Singleton
        fun provideIsMobileUpgradesEnabled(): IsMobileUpgradesEnabled =
            object : IsMobileUpgradesEnabled {
                override fun isLocalEnabled(): Boolean = false
                override fun isRemoteEnabled(userId: UserId?): Boolean = false
                override fun invoke(userId: UserId?): Boolean = false
            }

        @Provides
        @Singleton
        fun provideIsPaymentsV5Enabled(): IsPaymentsV5Enabled =
            object : IsPaymentsV5Enabled {
                override fun isLocalEnabled(): Boolean = false
                override fun isRemoteEnabled(userId: UserId?): Boolean = false
                override fun invoke(userId: UserId?): Boolean = false
            }

        @Provides
        @Singleton
        fun providePaymentsRepository(): PaymentsRepository =
            object : PaymentsRepository {
                override suspend fun createPaymentToken(
                    sessionUserId: UserId?,
                    amount: Long,
                    currency: me.proton.core.payment.domain.entity.Currency,
                    paymentType: me.proton.core.payment.domain.entity.PaymentType,
                ) = error("Sem pagamentos neste cliente")

                override suspend fun getPaymentTokenStatus(
                    sessionUserId: UserId?,
                    paymentToken: ProtonPaymentToken,
                ) = error("Sem pagamentos neste cliente")

                override suspend fun getAvailablePaymentMethods(
                    sessionUserId: UserId,
                ): List<me.proton.core.payment.domain.entity.PaymentMethod> = emptyList()

                override suspend fun getPaymentStatus(sessionUserId: UserId?, appStore: AppStore) =
                    error("Sem pagamentos neste cliente")
            }

        @Provides
        @Singleton
        fun providePurchaseRepository(): PurchaseRepository =
            object : PurchaseRepository {
                override fun observePurchase(planName: String): Flow<Purchase?> = emptyFlow()
                override fun observePurchases(): Flow<List<Purchase>> = emptyFlow()
                override suspend fun getPurchase(planName: String): Purchase? = null
                override suspend fun getPurchases(): List<Purchase> = emptyList()
                override suspend fun upsertPurchase(purchase: Purchase) = Unit
                override suspend fun deletePurchase(planName: String) = Unit
                override fun onPurchaseStateChanged(initialState: Boolean): Flow<Purchase> = emptyFlow()
            }

        @Provides
        @Singleton
        fun providePurchaseManager(): PurchaseManager =
            object : PurchaseManager {
                override suspend fun addPurchase(purchase: Purchase) = Unit
                override suspend fun getPurchase(planName: String): Purchase? = null
                override suspend fun getPurchases(): List<Purchase> = emptyList()
                override fun observePurchase(planName: String): Flow<Purchase?> = emptyFlow()
                override fun observePurchases(): Flow<List<Purchase>> = emptyFlow()
                override fun onPurchaseStateChanged(initialState: Boolean): Flow<Purchase> = emptyFlow()
            }

        @Provides
        @Singleton
        fun provideGooglePurchaseRepository(): GooglePurchaseRepository =
            object : GooglePurchaseRepository {
                override suspend fun deleteByGooglePurchaseToken(
                    googlePurchaseToken: GooglePurchaseToken,
                ) = Unit

                override suspend fun deleteByProtonPaymentToken(
                    paymentToken: ProtonPaymentToken,
                ) = Unit

                override suspend fun findGooglePurchaseToken(
                    paymentToken: ProtonPaymentToken,
                ): GooglePurchaseToken? = null

                override suspend fun updateGooglePurchase(
                    googlePurchaseToken: GooglePurchaseToken,
                    paymentToken: ProtonPaymentToken,
                ) = Unit
            }

        @Provides
        @Singleton
        fun provideActivePaymentProvider(): ActivePaymentProvider =
            object : ActivePaymentProvider {
                override suspend fun getActivePaymentProvider(): PaymentProvider? = null
                override fun switchNextPaymentProvider(): PaymentProvider? = null
                override fun getNextPaymentProviderText(): Int? = null
            }

        // Push: sem notificacoes push neste cliente.
        @Provides
        @Singleton
        fun providePushRepository(): PushRepository =
            object : PushRepository {
                override suspend fun deletePush(userId: UserId, pushId: PushId) = Unit
                override suspend fun getAllPushes(
                    userId: UserId,
                    type: PushObjectType,
                    refresh: Boolean,
                ): List<Push> = emptyList()

                override fun observeAllPushes(
                    userId: UserId,
                    type: PushObjectType,
                    refresh: Boolean,
                ): Flow<List<Push>> = emptyFlow()

                override fun markAsStale(userId: UserId, type: PushObjectType) = Unit
            }

        @Provides
        @Singleton
        fun providePushRemoteDataSource(): PushRemoteDataSource =
            object : PushRemoteDataSource {
                override suspend fun getAllPushes(userId: UserId): List<Push> = emptyList()
                override suspend fun deletePush(userId: UserId, pushId: PushId) = Unit
            }


        @Provides
        @Singleton
        fun provideAcknowledgeGooglePlayPurchase(
        ): Optional<AcknowledgeGooglePlayPurchase> = Optional.empty()

        @Provides
        @Singleton
        fun provideFindUnacknowledgedGooglePurchase(
        ): Optional<FindUnacknowledgedGooglePurchase> = Optional.empty()

        @Provides
        @Singleton
        fun provideGetStorePrice(): Optional<GetStorePrice> = Optional.empty()

        @Provides
        @Singleton
        fun provideConvertToObservabilityGiapStatus(
        ): Optional<ConvertToObservabilityGiapStatus> = Optional.empty()

        @Provides
        @Singleton
        fun provideGoogleServicesUtils(): Optional<GoogleServicesUtils> = Optional.empty()
    }
}
