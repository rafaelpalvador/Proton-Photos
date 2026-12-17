package dev.rafaelpalvador.protonphotosclone

import android.net.Uri
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.work.WorkInfo
import androidx.work.WorkManager
import dagger.hilt.android.AndroidEntryPoint
import dev.rafaelpalvador.protonphotosclone.data.drive.DriveRepository
import dev.rafaelpalvador.protonphotosclone.data.settings.BackupSettings
import dev.rafaelpalvador.protonphotosclone.ui.auth.ProfileScreen
import dev.rafaelpalvador.protonphotosclone.ui.gallery.GalleryScreen
import dev.rafaelpalvador.protonphotosclone.ui.gallery.GalleryViewModel
import dev.rafaelpalvador.protonphotosclone.ui.permissions.MediaPermissions
import dev.rafaelpalvador.protonphotosclone.ui.permissions.PermissionScreen
import dev.rafaelpalvador.protonphotosclone.ui.settings.SettingsScreen
import dev.rafaelpalvador.protonphotosclone.ui.theme.ProtonPhotosCloneTheme
import dev.rafaelpalvador.protonphotosclone.ui.viewer.ViewerScreen
import dev.rafaelpalvador.protonphotosclone.worker.PhotoBackupWorker
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import me.proton.core.accountmanager.domain.AccountManager
import me.proton.core.accountmanager.presentation.observe
import me.proton.core.accountmanager.presentation.onAccountCreateAddressFailed
import me.proton.core.accountmanager.presentation.onAccountCreateAddressNeeded
import me.proton.core.accountmanager.presentation.onAccountTwoPassModeFailed
import me.proton.core.accountmanager.presentation.onAccountTwoPassModeNeeded
import me.proton.core.accountmanager.presentation.onSessionForceLogout
import me.proton.core.accountmanager.presentation.onSessionSecondFactorFailed
import me.proton.core.accountmanager.presentation.onSessionSecondFactorNeeded
import me.proton.core.auth.presentation.AuthOrchestrator
import me.proton.core.domain.entity.UserId
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    @Inject
    lateinit var authOrchestrator: AuthOrchestrator

    @Inject
    lateinit var accountManager: AccountManager

    @Inject
    lateinit var driveRepository: DriveRepository

    @Inject
    lateinit var backupSettings: BackupSettings

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Fluxos oficiais do Proton Core: login, 2FA/TOTP e senha da caixa.
        authOrchestrator.register(this)
        accountManager.observe(this.lifecycle, Lifecycle.State.CREATED)
            .onAccountTwoPassModeNeeded { authOrchestrator.startTwoPassModeWorkflow(it) }
            .onAccountTwoPassModeFailed {
                lifecycleScope.launch { accountManager.disableAccount(it.userId) }
            }
            .onAccountCreateAddressNeeded { authOrchestrator.startChooseAddressWorkflow(it) }
            .onAccountCreateAddressFailed {
                lifecycleScope.launch { accountManager.disableAccount(it.userId) }
            }
            .onSessionSecondFactorNeeded { authOrchestrator.startSecondFactorWorkflow(it) }
            .onSessionSecondFactorFailed {
                lifecycleScope.launch { accountManager.disableAccount(it.userId) }
            }
            .onSessionForceLogout {
                lifecycleScope.launch { accountManager.disableAccount(it.userId) }
            }

        val container = (application as ProtonPhotosApplication).container
        setContent {
            ProtonPhotosCloneTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    ProtonPhotosApp(
                        galleryViewModel = viewModel(
                            factory = GalleryViewModel.factory(
                                container.getGalleryMedia, driveRepository
                            )
                        ),
                        accountManager = accountManager,
                        driveRepository = driveRepository,
                        backupSettings = backupSettings,
                        onLogin = { authOrchestrator.startLoginWorkflow(null) },
                        onLogout = { userId ->
                            lifecycleScope.launch {
                                driveRepository.clearKeyCache()
                                accountManager.disableAccount(userId)
                            }
                        }
                    )
                }
            }
        }
    }
}

private enum class AppScreen { GALLERY, PROFILE, SETTINGS }

@Composable
private fun ProtonPhotosApp(
    galleryViewModel: GalleryViewModel,
    accountManager: AccountManager,
    driveRepository: DriveRepository,
    backupSettings: BackupSettings,
    onLogin: () -> Unit,
    onLogout: (UserId) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var access by remember { mutableStateOf(MediaPermissions.currentAccess(context)) }
    var viewerIndex by remember { mutableStateOf<Int?>(null) }
    var screen by remember { mutableStateOf(AppScreen.GALLERY) }
    var userId by remember { mutableStateOf<UserId?>(null) }
    var accountEmail by remember { mutableStateOf<String?>(null) }
    var availableBuckets by remember { mutableStateOf<List<String>>(emptyList()) }
    val galleryState by galleryViewModel.uiState.collectAsState()
    val backupPreferences by backupSettings.state.collectAsState()

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        access = MediaPermissions.currentAccess(context)
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        access = MediaPermissions.currentAccess(context)
    }

    // Sessao ativa: acompanha a conta primaria e o e-mail dela.
    LaunchedEffect(Unit) {
        accountManager.getPrimaryUserId().collect { primary ->
            userId = primary
            accountEmail = primary?.let { id ->
                runCatching { accountManager.getAccount(id).first()?.email }.getOrNull()
            }
            if (primary != null) {
                galleryViewModel.loadCloud(primary)
            } else {
                galleryViewModel.clearCloud()
            }
        }
    }

    LaunchedEffect(access) {
        if (access != MediaPermissions.Access.NONE) {
            galleryViewModel.load(userId)
            scope.launch {
                availableBuckets = galleryState.allItems
                    .mapNotNull { it.bucketName }
                    .distinct()
                    .sorted()
            }
        }
    }

    // Pastas conhecidas para a tela de configuracoes.
    LaunchedEffect(galleryState.allItems) {
        availableBuckets = galleryState.allItems
            .mapNotNull { it.bucketName }
            .distinct()
            .sorted()
    }

    // Progresso do backup em andamento, para a barra no topo da galeria.
    var backupProgress by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(Unit) {
        WorkManager.getInstance(context)
            .getWorkInfosByTagFlow("photo_backup")
            .collect { infos ->
                val running = infos.firstOrNull { it.state == WorkInfo.State.RUNNING }
                backupProgress = running?.let { info ->
                    val done = info.progress.getInt(PhotoBackupWorker.KEY_PROGRESS_DONE, 0)
                    val total = info.progress.getInt(PhotoBackupWorker.KEY_PROGRESS_TOTAL, 0)
                    if (total > 0) done.toFloat() / total.toFloat() else 0f
                }
            }
    }

    when {
        access == MediaPermissions.Access.NONE -> {
            PermissionScreen(
                onRequestPermission = {
                    permissionLauncher.launch(MediaPermissions.requiredPermissions())
                }
            )
        }
        viewerIndex != null -> {
            ViewerScreen(
                items = galleryState.allItems,
                initialIndex = viewerIndex ?: 0,
                onClose = { viewerIndex = null },
                resolveCloudUri = { item ->
                    val currentUser = userId
                    if (currentUser == null) null else {
                        driveRepository.downloadFullPhoto(currentUser, item)
                            ?.let { Uri.fromFile(it) }
                    }
                }
            )
        }
        screen == AppScreen.PROFILE -> {
            ProfileScreen(
                accountEmail = accountEmail,
                onBack = { screen = AppScreen.GALLERY },
                onLogin = onLogin,
                onLogout = {
                    userId?.let(onLogout)
                    screen = AppScreen.GALLERY
                },
                onContinueOffline = {
                    backupSettings.update { it.copy(offlineModeChosen = true) }
                    screen = AppScreen.GALLERY
                }
            )
        }
        screen == AppScreen.SETTINGS -> {
            SettingsScreen(
                preferences = backupPreferences,
                availableBuckets = availableBuckets,
                isLoggedIn = userId != null,
                onBack = { screen = AppScreen.GALLERY },
                onPreferencesChange = { next ->
                    backupSettings.update { next }
                    PhotoBackupWorker.applySchedule(context, next)
                },
                onBackupNow = {
                    PhotoBackupWorker.backupNow(context, backupPreferences)
                }
            )
        }
        else -> {
            GalleryScreen(
                state = galleryState,
                isPartialAccess = access == MediaPermissions.Access.PARTIAL,
                onRefresh = { galleryViewModel.load(userId) },
                onItemClick = { index -> viewerIndex = index },
                accountLabel = accountEmail,
                backupProgress = backupProgress,
                onProfileClick = { screen = AppScreen.PROFILE },
                onSettingsClick = { screen = AppScreen.SETTINGS }
            )
        }
    }
}
