package com.coolclock.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.coolclock.app.BuildConfig
import com.coolclock.app.data.model.DeviceSettingsDto
import com.coolclock.app.data.model.GithubAssetDto
import com.coolclock.app.data.ota.AppUpdater
import com.coolclock.app.ui.UiState
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    state: UiState,
    onSaveSettings: (DeviceSettingsDto) -> Unit,
    onEnterBleMode: () -> Unit,
    onReboot: () -> Unit,
    onUploadLocalOta: (Uri) -> Unit,
    onCheckGithub: (String) -> Unit,
    onFlashGithubAsset: (GithubAssetDto) -> Unit,
    onDownloadAppUpdate: (GithubAssetDto) -> Unit
) {
    var timeZone by remember(state.settings) { mutableStateOf(state.settings.timeZone) }
    var pirMode by remember(state.settings) { mutableStateOf(state.settings.defaultPirMode) }
    var snoozeMin by remember(state.settings) { mutableFloatStateOf(state.settings.snoozeMinutes.toFloat()) }
    var autoStopMin by remember(state.settings) { mutableFloatStateOf(state.settings.autoStopMinutes.toFloat()) }
    var brightness by remember(state.settings) { mutableFloatStateOf(state.settings.displayBrightness.toFloat()) }
    var blinkColon by remember(state.settings) { mutableStateOf(state.settings.blinkColon) }
    var defVolume by remember(state.settings) { mutableFloatStateOf(state.settings.defaultVolume.toFloat()) }
    var ghRepo by remember(state.githubRepo) { mutableStateOf(state.githubRepo) }

    val binPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onUploadLocalOta(uri)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Device Settings Card
        Card {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Impostazioni Dispositivo", style = MaterialTheme.typography.titleMedium)

                OutlinedTextField(
                    value = timeZone,
                    onValueChange = { timeZone = it },
                    label = { Text("Timezone (es. Europe/Rome)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Azione PIR predefinita:", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = pirMode == "snooze", onClick = { pirMode = "snooze" }, label = { Text("Snooze") })
                    FilterChip(selected = pirMode == "stop", onClick = { pirMode = "stop" }, label = { Text("Stop definitivo") })
                }

                Text("Durata Snooze: ${snoozeMin.roundToInt()} min", style = MaterialTheme.typography.labelMedium)
                Slider(value = snoozeMin, onValueChange = { snoozeMin = it }, valueRange = 1f..30f)

                Text("Auto-stop sveglia: ${autoStopMin.roundToInt()} min", style = MaterialTheme.typography.labelMedium)
                Slider(value = autoStopMin, onValueChange = { autoStopMin = it }, valueRange = 1f..60f)

                Text("Luminosità display: ${brightness.roundToInt()}/7", style = MaterialTheme.typography.labelMedium)
                Slider(value = brightness, onValueChange = { brightness = it }, valueRange = 0f..7f, steps = 6)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                ) {
                    Text("Due punti lampeggianti", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = blinkColon, onCheckedChange = { blinkColon = it })
                }

                Text("Volume predefinito: ${defVolume.roundToInt()}/21", style = MaterialTheme.typography.labelMedium)
                Slider(value = defVolume, onValueChange = { defVolume = it }, valueRange = 1f..21f)

                Button(
                    onClick = {
                        onSaveSettings(
                            state.settings.copy(
                                timeZone = timeZone.trim(),
                                defaultPirMode = pirMode,
                                snoozeMinutes = snoozeMin.roundToInt(),
                                autoStopMinutes = autoStopMin.roundToInt(),
                                displayBrightness = brightness.roundToInt(),
                                blinkColon = blinkColon,
                                defaultVolume = defVolume.roundToInt()
                            )
                        )
                    },
                    enabled = state.connected,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Salva Impostazioni")
                }
            }
        }

        // Redesigned Updates Card (Firmware ESP32 + App Android + Collapsible Advanced/Versions)
        var showAdvancedUpdates by remember { mutableStateOf(false) }

        Card {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                ) {
                    Text("Aggiornamenti", style = MaterialTheme.typography.titleMedium)
                    TextButton(
                        onClick = { if (ghRepo.isNotBlank()) onCheckGithub(ghRepo) },
                        enabled = ghRepo.isNotBlank() && !state.checkingUpdates && state.otaProgress == null && state.appUpdateProgress == null
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(if (state.checkingUpdates) "Controllo..." else "Controlla")
                    }
                }

                // 1. Firmware ESP32 status block
                val fwUpdateRel = state.availableFirmwareUpdate
                val fwUpdateAsset = fwUpdateRel?.assets?.firstOrNull { it.name.endsWith(".bin", ignoreCase = true) }
                OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Firmware ESP32", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = if (state.connected) "Installato: v${state.status.fwVersion.ifBlank { "?" }}" else "ESP32 non connesso",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            AssistChip(
                                onClick = {},
                                label = {
                                    Text(
                                        when {
                                            !state.connected -> "Offline"
                                            fwUpdateRel != null -> "Nuova ${fwUpdateRel.tagName}"
                                            state.releases.isEmpty() -> "Non verificato"
                                            else -> "Aggiornato"
                                        }
                                    )
                                }
                            )
                        }
                        state.otaProgress?.let { p ->
                            LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
                            Text("Avanzamento OTA: ${(p * 100).roundToInt()}%", style = MaterialTheme.typography.bodySmall)
                        }
                        if (state.connected && fwUpdateRel != null && fwUpdateAsset != null) {
                            Button(
                                onClick = { onFlashGithubAsset(fwUpdateAsset) },
                                enabled = state.otaProgress == null,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.SystemUpdate, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Aggiorna Firmware a ${fwUpdateRel.tagName}")
                            }
                        }
                    }
                }

                // 2. App Android status block
                val appUpdateRel = state.availableAppUpdate
                val appUpdateAsset = appUpdateRel?.assets?.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
                OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                        ) {
                            Column {
                                Text("App Android", style = MaterialTheme.typography.titleSmall)
                                Text("Installata: v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodySmall)
                            }
                            AssistChip(
                                onClick = {},
                                label = {
                                    Text(
                                        when {
                                            appUpdateRel != null -> "Nuova ${appUpdateRel.tagName}"
                                            state.releases.isEmpty() -> "Non verificata"
                                            else -> "Aggiornata"
                                        }
                                    )
                                }
                            )
                        }
                        state.appUpdateProgress?.let { p ->
                            LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
                            Text("Download APK: ${(p * 100).roundToInt()}%", style = MaterialTheme.typography.bodySmall)
                        }
                        if (appUpdateRel != null && appUpdateAsset != null) {
                            Button(
                                onClick = { onDownloadAppUpdate(appUpdateAsset) },
                                enabled = state.appUpdateProgress == null,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Aggiorna App a ${appUpdateRel.tagName}")
                            }
                        }
                    }
                }

                // 3. Collapsible "Altre versioni / Avanzate" section
                TextButton(
                    onClick = { showAdvancedUpdates = !showAdvancedUpdates },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (showAdvancedUpdates) "Nascondi altre versioni e opzioni avanzate" else "Altre versioni / Reinstalla / Avanzate")
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = if (showAdvancedUpdates) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null
                    )
                }

                if (showAdvancedUpdates) {
                    HorizontalDivider()
                    OutlinedTextField(
                        value = ghRepo,
                        onValueChange = { ghRepo = it },
                        label = { Text("Repository GitHub (es. nikybiasion/Time)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedButton(
                        onClick = { binPicker.launch("application/octet-stream") },
                        enabled = state.connected && state.otaProgress == null,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Carica file .bin locale (ESP32)")
                    }

                    if (state.releases.isNotEmpty()) {
                        Text("Release disponibili su GitHub:", style = MaterialTheme.typography.labelLarge)
                        state.releases.forEach { rel ->
                            val relBin = rel.assets.firstOrNull { it.name.endsWith(".bin", ignoreCase = true) }
                            val relApk = rel.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
                            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(rel.tagName, style = MaterialTheme.typography.titleSmall)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (relBin != null) {
                                            OutlinedButton(
                                                onClick = { onFlashGithubAsset(relBin) },
                                                enabled = state.connected && state.otaProgress == null,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text("Firmware")
                                            }
                                        }
                                        if (relApk != null) {
                                            OutlinedButton(
                                                onClick = { onDownloadAppUpdate(relApk) },
                                                enabled = state.appUpdateProgress == null,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text("App APK")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // System Card
        Card {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Sistema", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onEnterBleMode, enabled = state.connected, modifier = Modifier.weight(1f)) {
                        Text("Modalità BLE")
                    }
                    OutlinedButton(onClick = onReboot, enabled = state.connected, modifier = Modifier.weight(1f)) {
                        Text("Riavvia")
                    }
                }
            }
        }
    }
}
