package dev.rafaelpalvador.protonphotosclone.data.settings

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class BackupPreferences(
    val autoBackupEnabled: Boolean = false,
    val wifiOnly: Boolean = true,
    val chargingOnly: Boolean = false,
    /** Pastas (buckets do MediaStore) incluidas; vazio = todas. */
    val includedBuckets: Set<String> = emptySet(),
    /** Usuario escolheu usar so offline, sem conta. */
    val offlineModeChosen: Boolean = false
)

/** Preferencias simples do backup, persistidas localmente. */
@Singleton
class BackupSettings @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs = context.getSharedPreferences("backup_settings", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(read())
    val state: StateFlow<BackupPreferences> = _state.asStateFlow()

    private fun read(): BackupPreferences = BackupPreferences(
        autoBackupEnabled = prefs.getBoolean(KEY_AUTO, false),
        wifiOnly = prefs.getBoolean(KEY_WIFI, true),
        chargingOnly = prefs.getBoolean(KEY_CHARGING, false),
        includedBuckets = prefs.getStringSet(KEY_BUCKETS, emptySet())?.toSet() ?: emptySet(),
        offlineModeChosen = prefs.getBoolean(KEY_OFFLINE, false)
    )

    fun update(transform: (BackupPreferences) -> BackupPreferences) {
        val next = transform(_state.value)
        prefs.edit()
            .putBoolean(KEY_AUTO, next.autoBackupEnabled)
            .putBoolean(KEY_WIFI, next.wifiOnly)
            .putBoolean(KEY_CHARGING, next.chargingOnly)
            .putStringSet(KEY_BUCKETS, next.includedBuckets)
            .putBoolean(KEY_OFFLINE, next.offlineModeChosen)
            .apply()
        _state.value = next
    }

    private companion object {
        const val KEY_AUTO = "auto_backup"
        const val KEY_WIFI = "wifi_only"
        const val KEY_CHARGING = "charging_only"
        const val KEY_BUCKETS = "included_buckets"
        const val KEY_OFFLINE = "offline_mode"
    }
}
