package com.coolclock.app.ui.screens

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.BluetoothSearching
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.coolclock.app.ui.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BleSetupScreen(
    state: UiState,
    onBack: () -> Unit,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onProvision: (BluetoothDevice, String, String, String) -> Unit
) {
    var selectedDevice by remember { mutableStateOf<BluetoothDevice?>(null) }
    var ssid by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var timezone by remember { mutableStateOf("Europe/Rome") }

    val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
    } else {
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted.values.all { it }) onStartScan()
    }

    DisposableEffect(Unit) {
        onDispose { onStopScan() }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Configurazione BLE") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Indietro")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "Assicurati che il display di CoolClock mostri \"bLE\".",
                style = MaterialTheme.typography.bodyMedium
            )

            Button(
                onClick = { permLauncher.launch(perms) },
                enabled = !state.bleBusy,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.AutoMirrored.Filled.BluetoothSearching, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (state.bleScanning) "Scansione in corso..." else "Cerca CoolClock-Setup")
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(state.bleDevices, key = { it.address }) { dev ->
                    Card(
                        onClick = { selectedDevice = dev.device },
                        colors = CardDefaults.cardColors(
                            containerColor = if (selectedDevice?.address == dev.address)
                                MaterialTheme.colorScheme.primaryContainer
                            else
                                MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                            Text(dev.name, style = MaterialTheme.typography.titleSmall)
                            Text("${dev.address} · RSSI ${dev.rssi} dBm", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            if (selectedDevice != null) {
                OutlinedTextField(value = ssid, onValueChange = { ssid = it }, label = { Text("WiFi SSID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = pass, onValueChange = { pass = it }, label = { Text("WiFi Password") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = timezone, onValueChange = { timezone = it }, label = { Text("Timezone") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                Button(
                    onClick = {
                        selectedDevice?.let { onProvision(it, ssid.trim(), pass, timezone.trim()) }
                    },
                    enabled = ssid.isNotBlank() && !state.bleBusy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (state.bleBusy) "Invio in corso..." else "Salva e riavvia CoolClock")
                }
            }
        }
    }
}
