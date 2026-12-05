package com.coolclock.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.BluetoothSearching
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.coolclock.app.data.model.GithubAssetDto
import com.coolclock.app.ui.UiState
import kotlin.math.roundToInt

@Composable
fun DashboardScreen(
    state: UiState,
    onStopAlarm: () -> Unit,
    onSnoozeAlarm: () -> Unit,
    onStopPlayer: () -> Unit,
    onVolumeChange: (Int) -> Unit,
    onRefresh: () -> Unit,
    onOpenBleSetup: () -> Unit,
    onSelectHost: (String) -> Unit,
    onDownloadAppUpdate: (GithubAssetDto) -> Unit,
    onFlashFirmwareUpdate: (GithubAssetDto) -> Unit
) {
    var manualHost by remember(state.host) { mutableStateOf(state.host) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // App update banner (only when newer)
        val apkAsset = state.availableAppUpdate?.assets?.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
        if (state.availableAppUpdate != null && apkAsset != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Nuova versione App disponibile: ${state.availableAppUpdate.tagName}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    state.appUpdateProgress?.let { p ->
                        LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
                    }
                    Button(
                        onClick = { onDownloadAppUpdate(apkAsset) },
                        enabled = state.appUpdateProgress == null
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (state.appUpdateProgress == null) "Aggiorna App" else "Download ${(state.appUpdateProgress * 100).roundToInt()}%")
                    }
                }
            }
        }

        // Firmware update banner (only when connected and newer)
        val binAsset = state.availableFirmwareUpdate?.assets?.firstOrNull { it.name.endsWith(".bin", ignoreCase = true) }
        if (state.connected && state.availableFirmwareUpdate != null && binAsset != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Nuovo Firmware ESP32 disponibile: ${state.availableFirmwareUpdate.tagName}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    state.otaProgress?.let { p ->
                        LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
                    }
                    Button(
                        onClick = { onFlashFirmwareUpdate(binAsset) },
                        enabled = state.otaProgress == null
                    ) {
                        Icon(Icons.Default.SystemUpdate, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (state.otaProgress == null) "Aggiorna Firmware" else "OTA ${(state.otaProgress * 100).roundToInt()}%")
                    }
                }
            }
        }
        // Connection header card
        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (state.connected)
                    MaterialTheme.colorScheme.primaryContainer
                else
                    MaterialTheme.colorScheme.errorContainer
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (state.connected) "Connesso (${state.status.ip})" else "Disconnesso",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row {
                        IconButton(onClick = onOpenBleSetup) {
                            Icon(Icons.Default.Bluetooth, contentDescription = "Setup BLE")
                        }
                        IconButton(onClick = onRefresh) {
                            Icon(Icons.Default.Refresh, contentDescription = "Aggiorna")
                        }
                    }
                }

                val clockText = if (state.connected && state.status.timeValid) {
                    "%02d:%02d".format(state.status.hour, state.status.minute)
                } else {
                    "--:--"
                }
                Text(
                    text = clockText,
                    fontSize = 56.sp,
                    fontWeight = FontWeight.Bold
                )
                if (state.connected) {
                    Text(
                        text = "FW v${state.status.fwVersion} · WiFi ${state.status.rssi} dBm · SD ${if (state.status.sdMounted) "${state.status.sdSizeMB} MB" else "Assente"}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        // Disconnected quick connect card
        if (!state.connected) {
            Card {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Connetti a CoolClock", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = manualHost,
                        onValueChange = { manualHost = it },
                        label = { Text("Indirizzo IP o coolclock.local") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onSelectHost(manualHost) }) {
                            Text("Connetti")
                        }
                        OutlinedButton(onClick = onOpenBleSetup) {
                            Icon(Icons.AutoMirrored.Filled.BluetoothSearching, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Setup BLE")
                        }
                    }
                    if (state.discoveredDevices.isNotEmpty()) {
                        Text("Trovati in rete (mDNS):", style = MaterialTheme.typography.labelMedium)
                        state.discoveredDevices.forEach { dev ->
                            FilledTonalButton(onClick = { onSelectHost(dev.host) }) {
                                Text("${dev.name} (${dev.host})")
                            }
                        }
                    }
                }
            }
        }

        // Active Alarm Banner
        if (state.status.alarmState == "ringing" || state.status.alarmState == "snoozed") {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val title = if (state.status.alarmState == "ringing") {
                        "Sveglia attiva: ${state.status.activeAlarmLabel.orEmpty().ifBlank { "Sveglia" }}"
                    } else {
                        val min = state.status.snoozeRemainingSec / 60
                        val sec = state.status.snoozeRemainingSec % 60
                        "In Snooze (%02d:%02d)".format(min, sec)
                    }
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (state.status.alarmState == "ringing") {
                            FilledTonalButton(onClick = onSnoozeAlarm, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.Snooze, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Snooze")
                            }
                        }
                        Button(onClick = onStopAlarm, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.AlarmOff, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Stop")
                        }
                    }
                }
            }
        }

        // Active Audio Player card
        if (state.connected && state.status.playing) {
            var volSlider by remember(state.status.volume) { mutableFloatStateOf(state.status.volume.toFloat()) }
            Card {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("In riproduzione", style = MaterialTheme.typography.labelMedium)
                            Text(
                                text = state.status.currentSource.ifBlank { "Audio" },
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1
                            )
                            if (state.status.sleepTimerRemainingSec > 0) {
                                val m = state.status.sleepTimerRemainingSec / 60
                                val s = state.status.sleepTimerRemainingSec % 60
                                Text("Sleep timer: %02d:%02d".format(m, s), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        FilledTonalIconButton(onClick = onStopPlayer) {
                            Icon(Icons.Default.Stop, contentDescription = "Stop")
                        }
                    }
                    Text("Volume: ${volSlider.roundToInt()}/21", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = volSlider,
                        onValueChange = { volSlider = it },
                        onValueChangeFinished = { onVolumeChange(volSlider.roundToInt()) },
                        valueRange = 0f..21f,
                        steps = 20
                    )
                }
            }
        }

        // Next Alarm + Active Alarms summary
        val activeAlarms = state.alarms.filter { it.enabled }
        val nextAlarm = remember(state.alarms, state.status.minute) { computeNextAlarm(state.alarms) }
        Card {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Alarm, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Prossima sveglia", style = MaterialTheme.typography.titleMedium)
                }
                if (nextAlarm == null) {
                    Text("Nessuna sveglia attiva", style = MaterialTheme.typography.bodyMedium)
                } else {
                    Text(
                        text = formatNextAlarmSummary(nextAlarm),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (nextAlarm.alarm.label.isNotBlank()) {
                        Text(nextAlarm.alarm.label, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (activeAlarms.size > 1) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Text("Altre sveglie attive (${activeAlarms.size - 1}):", style = MaterialTheme.typography.labelMedium)
                        activeAlarms.filter { it.id != nextAlarm.alarm.id }.take(3).forEach { a ->
                            Text(
                                text = "%02d:%02d · %s".format(a.hour, a.minute, a.label.ifBlank { a.sourcePath }),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }
}
