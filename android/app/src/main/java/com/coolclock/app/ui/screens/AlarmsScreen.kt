package com.coolclock.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.coolclock.app.ui.UiState

// Italian display order (Mon..Sun) mapped to firmware bitmask (0=Sun..6=Sat)
private val ITALIAN_DAY_ORDER = listOf(
    1 to "Lun",
    2 to "Mar",
    3 to "Mer",
    4 to "Gio",
    5 to "Ven",
    6 to "Sab",
    0 to "Dom"
)

fun formatDaysMask(mask: Int, date: String): String {
    if (date.isNotBlank()) return "Data: $date"
    if (mask == 0) return "Una volta"
    if (mask == 0b1111111) return "Tutti i giorni"
    if (mask == 0b0111110) return "Lun–Ven"
    if (mask == 0b1000001) return "Weekend"
    return ITALIAN_DAY_ORDER
        .filter { (bit, _) -> (mask and (1 shl bit)) != 0 }
        .joinToString(", ") { (_, label) -> label }
}

@Composable
fun AlarmsScreen(
    state: UiState,
    onEditAlarm: (AlarmDto) -> Unit,
    onToggleAlarm: (AlarmDto, Boolean) -> Unit,
    onDeleteAlarm: (Long) -> Unit
) {
    var alarmToDelete by remember { mutableStateOf<AlarmDto?>(null) }
    val sortedAlarms = remember(state.alarms) {
        state.alarms.sortedWith(compareBy({ it.hour }, { it.minute }, { it.id }))
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = {
                onEditAlarm(
                    AlarmDto(
                        volume = state.settings.defaultVolume,
                        sourcePath = state.sdFiles.firstOrNull()?.name ?: "/alarm.mp3",
                        fallbackPath = state.sdFiles.firstOrNull()?.name ?: "/alarm.mp3"
                    )
                )
            }) {
                Icon(Icons.Default.Add, contentDescription = "Nuova sveglia")
            }
        }
    ) { padding ->
        if (sortedAlarms.isEmpty()) {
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
                items(sortedAlarms, key = { it.id }) { alarm ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onEditAlarm(alarm) }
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
                            IconButton(onClick = { alarmToDelete = alarm }) {
                                Icon(Icons.Default.Delete, contentDescription = "Elimina")
                            }
                        }
                    }
                }
            }
        }
    }

    alarmToDelete?.let { target ->
        val timeText = "%02d:%02d".format(target.hour, target.minute)
        val desc = if (target.label.isNotBlank()) "$timeText (${target.label})" else timeText
        AlertDialog(
            onDismissRequest = { alarmToDelete = null },
            title = { Text("Eliminare sveglia?") },
            text = { Text("Vuoi eliminare definitivamente la sveglia $desc?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteAlarm(target.id)
                        alarmToDelete = null
                    }
                ) {
                    Text("Elimina", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { alarmToDelete = null }) {
                    Text("Annulla")
                }
            }
        )
    }
}
