package dev.rafaelpalvador.protonphotosclone.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.rafaelpalvador.protonphotosclone.data.settings.BackupPreferences

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    preferences: BackupPreferences,
    availableBuckets: List<String>,
    isLoggedIn: Boolean,
    onBack: () -> Unit,
    onPreferencesChange: (BackupPreferences) -> Unit,
    onBackupNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Configurações") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Backup para o Proton Drive", style = MaterialTheme.typography.titleMedium)
            if (!isLoggedIn) {
                Text(
                    "Entre com sua conta Proton para ativar o backup. " +
                        "Sem conta, o app continua 100% offline.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            SettingSwitch(
                title = "Backup automático",
                subtitle = "Envia fotos novas cifradas em segundo plano",
                checked = preferences.autoBackupEnabled,
                enabled = isLoggedIn,
                onCheckedChange = {
                    onPreferencesChange(preferences.copy(autoBackupEnabled = it))
                }
            )
            SettingSwitch(
                title = "Apenas no Wi-Fi",
                subtitle = "Não usa dados móveis para o backup",
                checked = preferences.wifiOnly,
                enabled = isLoggedIn,
                onCheckedChange = { onPreferencesChange(preferences.copy(wifiOnly = it)) }
            )
            SettingSwitch(
                title = "Apenas carregando",
                subtitle = "Espera o aparelho estar na tomada",
                checked = preferences.chargingOnly,
                enabled = isLoggedIn,
                onCheckedChange = { onPreferencesChange(preferences.copy(chargingOnly = it)) }
            )

            Text(
                "Pastas incluídas no backup",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 12.dp)
            )
            Text(
                if (preferences.includedBuckets.isEmpty()) {
                    "Nenhuma pasta marcada: todas entram no backup."
                } else {
                    "Só as pastas marcadas entram no backup."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            availableBuckets.forEach { bucket ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Checkbox(
                        checked = bucket in preferences.includedBuckets,
                        onCheckedChange = { checked ->
                            val next = if (checked) {
                                preferences.includedBuckets + bucket
                            } else {
                                preferences.includedBuckets - bucket
                            }
                            onPreferencesChange(preferences.copy(includedBuckets = next))
                        }
                    )
                    Text(bucket, style = MaterialTheme.typography.bodyLarge)
                }
            }

            Button(
                onClick = onBackupNow,
                enabled = isLoggedIn,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp)
            ) {
                Text("Fazer backup agora")
            }
        }
    }
}

@Composable
private fun SettingSwitch(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}
