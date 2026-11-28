package com.coolclock.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.coolclock.app.ui.UiState

@Composable
fun AudioSdScreen(
    state: UiState,
    onPlay: (sourceType: String, source: String, volume: Int, sleepTimerMin: Int) -> Unit,
    onStopPlayer: () -> Unit,
    onDeleteSdFile: (String) -> Unit,
    onUploadMp3: (Uri) -> Unit,
    onRemountSd: () -> Unit,
    onRefreshSd: () -> Unit,
    onAddRadio: (String, String) -> Unit,
    onDeleteRadio: (Long) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var sleepTimerMin by remember { mutableIntStateOf(0) }
    var showAddRadio by remember { mutableStateOf(false) }

    val mp3Picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onUploadMp3(uri)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Sleep timer selector bar
        Card(modifier = Modifier.padding(12.dp)) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Sleep Timer: ${if (sleepTimerMin == 0) "Off" else "$sleepTimerMin min"}", style = MaterialTheme.typography.titleSmall)
                    if (state.status.playing) {
                        FilledTonalButton(onClick = onStopPlayer) {
                            Icon(Icons.Default.Stop, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Stop")
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0, 15, 30, 45, 60).forEach { min ->
                        FilterChip(
                            selected = sleepTimerMin == min,
                            onClick = { sleepTimerMin = min },
                            label = { Text(if (min == 0) "Off" else "${min}m") }
                        )
                    }
                }
            }
        }

        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("SD Card (${state.sdFiles.size})") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Web Radio (${state.radios.size})") })
        }

        if (selectedTab == 0) {
            Column(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // SD status diagnostic banner
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (state.status.sdMounted)
                            MaterialTheme.colorScheme.secondaryContainer
                        else
                            MaterialTheme.colorScheme.errorContainer
                    )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (state.status.sdMounted) "SD rilevata" else "SD NON rilevata",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = state.status.sdStatus.ifBlank {
                                    if (state.status.sdMounted) "${state.status.sdSizeMB} MB" else "Controlla scheda/cablaggio"
                                },
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (state.status.sdMounted) {
                            IconButton(onClick = onRefreshSd) {
                                Icon(Icons.Default.Refresh, contentDescription = "Aggiorna")
                            }
                        } else {
                            FilledTonalButton(onClick = onRemountSd, enabled = state.connected) {
                                Text("Riprova")
                            }
                        }
                    }
                }

                Button(
                    onClick = { mp3Picker.launch("audio/*") },
                    enabled = !state.uploadingMp3 && state.connected && state.status.sdMounted,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (state.uploadingMp3) "Caricamento in corso..." else "Carica MP3 su SD")
                }

                if (state.status.sdMounted && state.sdFiles.isEmpty()) {
                    Text(
                        "SD rilevata, ma non ci sono file .mp3/.wav/.aac.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(8.dp)
                    )
                }

                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.sdFiles, key = { it.name }) { file ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(file.name.removePrefix("/"), style = MaterialTheme.typography.titleSmall)
                                    Text("${file.size / 1024} KB", style = MaterialTheme.typography.bodySmall)
                                }
                                IconButton(onClick = {
                                    onPlay("sd", file.name, state.status.volume, sleepTimerMin)
                                }) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = "Play")
                                }
                                IconButton(onClick = { onDeleteSdFile(file.name) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Elimina")
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                Button(
                    onClick = { showAddRadio = true },
                    enabled = state.connected,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Aggiungi Stazione Web Radio")
                }
                Spacer(Modifier.height(8.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.radios, key = { it.id }) { radio ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(radio.name, style = MaterialTheme.typography.titleSmall)
                                    Text(radio.url, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                                }
                                IconButton(onClick = {
                                    onPlay("radio", radio.url, state.status.volume, sleepTimerMin)
                                }) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = "Play")
                                }
                                IconButton(onClick = { onDeleteRadio(radio.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Elimina")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddRadio) {
        var rName by remember { mutableStateOf("") }
        var rUrl by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddRadio = false },
            title = { Text("Nuova Web Radio") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = rName, onValueChange = { rName = it }, label = { Text("Nome") }, singleLine = true)
                    OutlinedTextField(value = rUrl, onValueChange = { rUrl = it }, label = { Text("URL Stream (http://...)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (rUrl.isNotBlank()) {
                            onAddRadio(rName.ifBlank { "Web Radio" }, rUrl)
                            showAddRadio = false
                        }
                    }
                ) { Text("Aggiungi") }
            },
            dismissButton = { TextButton(onClick = { showAddRadio = false }) { Text("Annulla") } }
        )
    }
}
