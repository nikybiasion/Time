package com.coolclock.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.coolclock.app.data.model.AlarmDto
import com.coolclock.app.data.model.RadioStationDto
import com.coolclock.app.data.model.SdFileDto
import java.time.Instant
import java.time.ZoneOffset
import kotlin.math.roundToInt

// Maps Italian display order (Mon..Sun) to firmware bitmask (0=Sun .. 6=Sat)
private val ITALIAN_DAY_BUTTONS = listOf(
    1 to "L",
    2 to "M",
    3 to "M",
    4 to "G",
    5 to "V",
    6 to "S",
    0 to "D"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlarmEditorScreen(
    initial: AlarmDto,
    sdFiles: List<SdFileDto>,
    radios: List<RadioStationDto>,
    isPlaying: Boolean,
    onPreviewPlay: (sourceType: String, source: String, volume: Int) -> Unit,
    onPreviewStop: () -> Unit,
    onCancel: () -> Unit,
    onSave: (AlarmDto) -> Unit
) {
    val timeState = rememberTimePickerState(
        initialHour = initial.hour.coerceIn(0, 23),
        initialMinute = initial.minute.coerceIn(0, 59),
        is24Hour = true
    )
    var useKeyboardTime by remember { mutableStateOf(false) }
    var label by remember { mutableStateOf(initial.label) }
    var date by remember { mutableStateOf(initial.date) }
    var daysMask by remember { mutableIntStateOf(initial.daysMask) }
    var sourceType by remember { mutableStateOf(initial.sourceType) }
    var sourcePath by remember { mutableStateOf(initial.sourcePath) }
    var fallbackPath by remember { mutableStateOf(initial.fallbackPath) }
    var volume by remember { mutableFloatStateOf(initial.volume.coerceIn(1, 21).toFloat()) }
    var fadeInSec by remember { mutableFloatStateOf(initial.fadeInSec.coerceIn(0, 60).toFloat()) }
    var pirMode by remember { mutableStateOf(initial.pirMode) }
    var showDatePicker by remember { mutableStateOf(false) }
    var didPreview by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            if (didPreview) onPreviewStop()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (initial.id == 0L) "Nuova Sveglia" else "Modifica Sveglia") },
                navigationIcon = {
                    IconButton(onClick = onCancel) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Indietro")
                    }
                },
                actions = {
                    TextButton(onClick = {
                        if (didPreview) onPreviewStop()
                        onSave(
                            initial.copy(
                                hour = timeState.hour,
                                minute = timeState.minute,
                                label = label.trim(),
                                date = date.trim(),
                                daysMask = if (date.isNotBlank()) 0 else daysMask,
                                sourceType = sourceType,
                                sourcePath = sourcePath.trim(),
                                fallbackPath = fallbackPath.trim(),
                                volume = volume.roundToInt(),
                                fadeInSec = fadeInSec.roundToInt(),
                                pirMode = pirMode
                            )
                        )
                    }) {
                        Text("Salva", fontWeight = FontWeight.Bold)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Time Picker Card
            Card {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Orario", style = MaterialTheme.typography.titleMedium)
                        IconButton(onClick = { useKeyboardTime = !useKeyboardTime }) {
                            Icon(
                                imageVector = if (useKeyboardTime) Icons.Default.Schedule else Icons.Default.Keyboard,
                                contentDescription = "Cambia modalità inserimento orario"
                            )
                        }
                    }
                    if (useKeyboardTime) {
                        TimeInput(state = timeState)
                    } else {
                        TimePicker(state = timeState)
                    }
                }
            }

            // 2. Days & Optional Single Date Card
            Card {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Ripetizione", style = MaterialTheme.typography.titleMedium)

                    // 7 circular Italian day buttons: L M M G V S D
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ITALIAN_DAY_BUTTONS.forEach { (bit, letter) ->
                            val selected = date.isBlank() && (daysMask and (1 shl bit)) != 0
                            Surface(
                                shape = CircleShape,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .size(40.dp)
                                    .clickable {
                                        date = ""
                                        daysMask = daysMask xor (1 shl bit)
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = letter,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // Quick presets
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val presets = listOf(
                            "Lun–Ven" to 0b0111110,
                            "Weekend" to 0b1000001,
                            "Tutti" to 0b1111111,
                            "Una volta" to 0
                        )
                        presets.forEach { (title, mask) ->
                            FilterChip(
                                selected = date.isBlank() && daysMask == mask,
                                onClick = {
                                    date = ""
                                    daysMask = mask
                                },
                                label = { Text(title, maxLines = 1) }
                            )
                        }
                    }

                    // Optional Single Date Picker
                    OutlinedCard(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Default.CalendarToday, contentDescription = null)
                                Text(
                                    text = if (date.isBlank()) "Data singola (opzionale)" else "Data: $date",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            if (date.isNotBlank()) {
                                IconButton(onClick = { date = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Rimuovi data")
                                }
                            }
                        }
                    }
                }
            }

            // 3. Label & Audio Source Card
            Card {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it },
                        label = { Text("Etichetta (opzionale)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Sorgente audio", style = MaterialTheme.typography.titleMedium)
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
                        SourceDropdownOrText(
                            label = "Brano MP3 su SD",
                            value = sourcePath,
                            options = sdFiles.map { it.name.removePrefix("/") to it.name },
                            onSelected = { sourcePath = it },
                            onTextChange = { sourcePath = it }
                        )
                    } else {
                        SourceDropdownOrText(
                            label = "Stazione Web Radio",
                            value = sourcePath,
                            options = radios.map { "${it.name} (${it.url})" to it.url },
                            onSelected = { sourcePath = it },
                            onTextChange = { sourcePath = it }
                        )
                        SourceDropdownOrText(
                            label = "Fallback MP3 su SD (se WiFi cade)",
                            value = fallbackPath,
                            options = sdFiles.map { it.name.removePrefix("/") to it.name },
                            onSelected = { fallbackPath = it },
                            onTextChange = { fallbackPath = it }
                        )
                    }

                    // Preview Play/Stop button
                    FilledTonalButton(
                        onClick = {
                            if (isPlaying && didPreview) {
                                onPreviewStop()
                                didPreview = false
                            } else {
                                didPreview = true
                                onPreviewPlay(sourceType, sourcePath.trim(), volume.roundToInt())
                            }
                        },
                        enabled = sourcePath.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = if (isPlaying && didPreview) Icons.Default.Stop else Icons.Default.PlayArrow,
                            contentDescription = null
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(if (isPlaying && didPreview) "Ferma anteprima" else "Prova suoneria sull'ESP32")
                    }
                }
            }

            // 4. Volume, Fade-in & PIR Card
            Card {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Comportamento", style = MaterialTheme.typography.titleMedium)

                    Text("Volume: ${volume.roundToInt()}/21", style = MaterialTheme.typography.labelMedium)
                    Slider(value = volume, onValueChange = { volume = it }, valueRange = 1f..21f)

                    Text("Fade-in progressivo: ${fadeInSec.roundToInt()} sec", style = MaterialTheme.typography.labelMedium)
                    Slider(value = fadeInSec, onValueChange = { fadeInSec = it }, valueRange = 0f..60f)

                    Text("Azione sensore PIR:", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("default" to "Default", "snooze" to "Snooze", "stop" to "Stop").forEach { (k, v) ->
                            FilterChip(selected = pirMode == k, onClick = { pirMode = k }, label = { Text(v) })
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        val localDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        date = localDate.toString()
                        daysMask = 0
                    }
                    showDatePicker = false
                }) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Annulla")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SourceDropdownOrText(
    label: String,
    value: String,
    options: List<Pair<String, String>>,
    onSelected: (String) -> Unit,
    onTextChange: (String) -> Unit
) {
    if (options.isEmpty()) {
        OutlinedTextField(
            value = value,
            onValueChange = onTextChange,
            label = { Text(label) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        return
    }

    var expanded by remember { mutableStateOf(false) }
    val displayValue = options.firstOrNull { it.second == value }?.first ?: value

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded }
    ) {
        OutlinedTextField(
            value = displayValue,
            onValueChange = onTextChange,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            singleLine = true,
            modifier = Modifier
                .menuAnchor()
                .fillMaxWidth()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { (title, rawValue) ->
                DropdownMenuItem(
                    text = { Text(title, maxLines = 1) },
                    onClick = {
                        onSelected(rawValue)
                        expanded = false
                    }
                )
            }
        }
    }
}
