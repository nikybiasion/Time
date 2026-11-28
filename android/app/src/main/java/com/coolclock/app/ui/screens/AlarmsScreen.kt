package com.coolclock.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.coolclock.app.data.model.AlarmDto
import com.coolclock.app.data.model.RadioStationDto
import com.coolclock.app.data.model.SdFileDto
import com.coolclock.app.ui.UiState
import kotlin.math.roundToInt

private val DAY_LABELS = listOf("Dom", "Lun", "Mar", "Mer", "Gio", "Ven", "Sab")

fun formatDaysMask(mask: Int, date: String): String {
    if (date.isNotBlank()) return "Data: $date"
    if (mask == 0) return "Una volta"
    if (mask == 0b1111111) return "Tutti i giorni"
    if (mask == 0b0111110) return "Lun–Ven"
    return DAY_LABELS.indices.filter { (mask and (1 shl it)) != 0 }.joinToString(", ") { DAY_LABELS[it] }
}

@Composable
fun AlarmsScreen(
    state: UiState,
    onSaveAlarm: (AlarmDto) -> Unit,
    onToggleAlarm: (AlarmDto, Boolean) -> Unit,
    onDeleteAlarm: (Long) -> Unit
) {
    var editingAlarm by remember { mutableStateOf<AlarmDto?>(null) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = {
                editingAlarm = AlarmDto(
                    volume = state.settings.defaultVolume,
                    sourcePath = state.sdFiles.firstOrNull()?.name ?: "/alarm.mp3",
                    fallbackPath = state.sdFiles.firstOrNull()?.name ?: "/alarm.mp3"
                )
            }) {
                Icon(Icons.Default.Add, contentDescription = "Nuova sveglia")
            }
        }
    ) { padding ->
        if (state.alarms.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text("Nessuna sveglia configurata. Tocca + per aggiungerne una.")
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(state.alarms, key = { it.id }) { alarm ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { editingAlarm = alarm }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "%02d:%02d".format(alarm.hour, alarm.minute),
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                if (alarm.label.isNotBlank()) {
                                    Text(alarm.label, style = MaterialTheme.typography.titleSmall)
                                }
                                Text(
                                    text = formatDaysMask(alarm.daysMask, alarm.date),
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = "${if (alarm.sourceType == "radio") "Radio" else "SD"}: ${alarm.sourcePath} · Vol ${alarm.volume}",
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1
                                )
                            }
                            Switch(
                                checked = alarm.enabled,
                                onCheckedChange = { onToggleAlarm(alarm, it) }
                            )
                            IconButton(onClick = { onDeleteAlarm(alarm.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Elimina")
                            }
                        }
                    }
                }
            }
        }
    }

    editingAlarm?.let { initial ->
        AlarmEditorDialog(
            initial = initial,
            sdFiles = state.sdFiles,
            radios = state.radios,
            onDismiss = { editingAlarm = null },
            onSave = { updated ->
                onSaveAlarm(updated)
                editingAlarm = null
            }
        )
    }
}

@Composable
private fun AlarmEditorDialog(
    initial: AlarmDto,
    sdFiles: List<SdFileDto>,
    radios: List<RadioStationDto>,
    onDismiss: () -> Unit,
    onSave: (AlarmDto) -> Unit
) {
    var hourText by remember { mutableStateOf(initial.hour.toString().padStart(2, '0')) }
    var minuteText by remember { mutableStateOf(initial.minute.toString().padStart(2, '0')) }
    var label by remember { mutableStateOf(initial.label) }
    var date by remember { mutableStateOf(initial.date) }
    var daysMask by remember { mutableIntStateOf(initial.daysMask) }
    var sourceType by remember { mutableStateOf(initial.sourceType) }
    var sourcePath by remember { mutableStateOf(initial.sourcePath) }
    var fallbackPath by remember { mutableStateOf(initial.fallbackPath) }
    var volume by remember { mutableFloatStateOf(initial.volume.toFloat()) }
    var fadeInSec by remember { mutableFloatStateOf(initial.fadeInSec.toFloat()) }
    var pirMode by remember { mutableStateOf(initial.pirMode) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id == 0L) "Nuova Sveglia" else "Modifica Sveglia") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = hourText,
                        onValueChange = { if (it.length <= 2 && it.all(Char::isDigit)) hourText = it },
                        label = { Text("Ora (0-23)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = minuteText,
                        onValueChange = { if (it.length <= 2 && it.all(Char::isDigit)) minuteText = it },
                        label = { Text("Min (0-59)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Etichetta (opzionale)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Giorni settimana:", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    DAY_LABELS.forEachIndexed { idx, name ->
                        val selected = (daysMask and (1 shl idx)) != 0
                        FilterChip(
                            selected = selected,
                            onClick = { daysMask = daysMask xor (1 shl idx) },
                            label = { Text(name.take(1)) }
                        )
                    }
                }

                OutlinedTextField(
                    value = date,
                    onValueChange = { date = it },
                    label = { Text("Data singola YYYY-MM-DD (opz.)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Sorgente audio:", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = sourceType == "sd",
                        onClick = {
                            sourceType = "sd"
                            if (!sourcePath.startsWith("/")) {
                                sourcePath = sdFiles.firstOrNull()?.name ?: "/alarm.mp3"
                            }
                        },
                        label = { Text("MP3 da SD") }
                    )
                    FilterChip(
                        selected = sourceType == "radio",
                        onClick = {
                            sourceType = "radio"
                            if (!sourcePath.startsWith("http")) {
                                sourcePath = radios.firstOrNull()?.url ?: ""
                            }
                        },
                        label = { Text("Web Radio") }
                    )
                }

                if (sourceType == "sd") {
                    OutlinedTextField(
                        value = sourcePath,
                        onValueChange = { sourcePath = it },
                        label = { Text("File MP3 su SD") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (sdFiles.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            sdFiles.take(3).forEach { f ->
                                AssistChip(onClick = { sourcePath = f.name }, label = { Text(f.name.removePrefix("/")) })
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = sourcePath,
                        onValueChange = { sourcePath = it },
                        label = { Text("URL Stream Radio") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (radios.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            radios.take(3).forEach { r ->
                                AssistChip(onClick = { sourcePath = r.url }, label = { Text(r.name) })
                            }
                        }
                    }
                    OutlinedTextField(
                        value = fallbackPath,
                        onValueChange = { fallbackPath = it },
                        label = { Text("Fallback MP3 su SD") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text("Volume: ${volume.roundToInt()}/21", style = MaterialTheme.typography.labelMedium)
                Slider(value = volume, onValueChange = { volume = it }, valueRange = 1f..21f)

                Text("Fade-in: ${fadeInSec.roundToInt()} sec", style = MaterialTheme.typography.labelMedium)
                Slider(value = fadeInSec, onValueChange = { fadeInSec = it }, valueRange = 0f..60f)

                Text("Comportamento PIR:", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("default" to "Default", "snooze" to "Snooze", "stop" to "Stop").forEach { (k, v) ->
                        FilterChip(selected = pirMode == k, onClick = { pirMode = k }, label = { Text(v) })
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val h = (hourText.toIntOrNull() ?: 7).coerceIn(0, 23)
                val m = (minuteText.toIntOrNull() ?: 0).coerceIn(0, 59)
                onSave(
                    initial.copy(
                        hour = h,
                        minute = m,
                        label = label.trim(),
                        date = date.trim(),
                        daysMask = daysMask,
                        sourceType = sourceType,
                        sourcePath = sourcePath.trim(),
                        fallbackPath = fallbackPath.trim(),
                        volume = volume.roundToInt(),
                        fadeInSec = fadeInSec.roundToInt(),
                        pirMode = pirMode
                    )
                )
            }) {
                Text("Salva")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annulla") }
        }
    )
}
