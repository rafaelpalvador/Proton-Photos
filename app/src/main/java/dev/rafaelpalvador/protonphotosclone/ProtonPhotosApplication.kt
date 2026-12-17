package dev.rafaelpalvador.protonphotosclone

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.HiltAndroidApp
import dagger.hilt.components.SingletonComponent
import dev.rafaelpalvador.protonphotosclone.di.AppContainer
import dev.rafaelpalvador.protonphotosclone.worker.PhotoBackupWorker
import javax.inject.Inject

/**
 * Acesso a fabrica de workers sem depender da injecao de campo.
 *
 * Os inicializadores androidx.startup do Proton Core (ex.: o de compras)
 * rodam no InitializationProvider, ANTES de Application.onCreate(), e
 * pedem WorkManager ao grafo do Hilt. WorkManager.getInstance() entao
 * chama workManagerConfiguration nesta classe, mas o campo injetado
 * workerFactory so e preenchido dentro de super.onCreate(). Ler o campo
 * nesse momento lancava UninitializedPropertyAccessException e o app
 * fechava antes de mostrar qualquer tela (crash da v0.4.1).
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface WorkerFactoryEntryPoint {
    fun hiltWorkerFactory(): HiltWorkerFactory
}

@HiltAndroidApp
class ProtonPhotosApplication : Application(), ImageLoaderFactory, Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    lateinit var container: AppContainer
        private set

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(resolveWorkerFactory())
            .build()

    /**
     * Pode ser chamado antes de onCreate() (ver WorkerFactoryEntryPoint):
     * nesse caso busca a fabrica direto no componente do Hilt, que ja
     * existe desde o construtor da Application, e guarda no campo.
     */
    private fun resolveWorkerFactory(): HiltWorkerFactory {
        if (::workerFactory.isInitialized) return workerFactory
        return EntryPointAccessors
            .fromApplication(this, WorkerFactoryEntryPoint::class.java)
            .hiltWorkerFactory()
            .also { workerFactory = it }
    }

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        createBackupNotificationChannel()
    }

    private fun createBackupNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            PhotoBackupWorker.CHANNEL_ID,
            "Backup de fotos",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Progresso do backup cifrado para o Proton Drive"
        }
        getSystemService(NotificationManager::class.java)
            ?.createNotificationChannel(channel)
    }

    /**
     * Coil otimizado para galeria: cache de memoria + disco e
     * decodificador de quadros para miniatura de video.
     */
    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .components { add(VideoFrameDecoder.Factory()) }
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizePercent(0.05)
                    .build()
            }
            .crossfade(true)
            .respectCacheHeaders(false)
            .build()
}
