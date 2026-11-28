package com.coolclock.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.coolclock.app.ui.CoolClockViewModel
import com.coolclock.app.ui.screens.*
import com.coolclock.app.ui.theme.CoolClockTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CoolClockTheme {
                CoolClockApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoolClockApp(vm: CoolClockViewModel = viewModel()) {
    val state by vm.ui.collectAsState()
    var currentTab by remember { mutableIntStateOf(0) }
    var showBleSetup by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.snackbarMessage) {
        state.snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            vm.clearSnackbar()
        }
    }

    if (showBleSetup) {
        BleSetupScreen(
            state = state,
            onBack = { showBleSetup = false },
            onStartScan = { vm.startBleScan() },
            onStopScan = { vm.stopBleScan() },
            onProvision = { dev, ssid, pass, tz ->
                vm.provisionBle(dev, ssid, pass, tz) { showBleSetup = false }
            }
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("CoolClock") })
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = currentTab == 0,
                    onClick = { currentTab = 0 },
                    icon = { Icon(Icons.Default.Home, contentDescription = null) },
                    label = { Text("Home") }
                )
                NavigationBarItem(
                    selected = currentTab == 1,
                    onClick = { currentTab = 1 },
                    icon = { Icon(Icons.Default.Alarm, contentDescription = null) },
                    label = { Text("Sveglie") }
                )
                NavigationBarItem(
                    selected = currentTab == 2,
                    onClick = { currentTab = 2 },
                    icon = { Icon(Icons.Default.LibraryMusic, contentDescription = null) },
                    label = { Text("Audio/SD") }
                )
                NavigationBarItem(
                    selected = currentTab == 3,
                    onClick = { currentTab = 3 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                    label = { Text("Impostazioni") }
                )
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
            when (currentTab) {
                0 -> DashboardScreen(
                    state = state,
                    onStopAlarm = { vm.stopAlarm() },
                    onSnoozeAlarm = { vm.snoozeAlarm() },
                    onStopPlayer = { vm.stopPlayer() },
                    onVolumeChange = { vm.setVolume(it) },
                    onRefresh = { vm.refreshAll() },
                    onOpenBleSetup = { showBleSetup = true },
                    onSelectHost = { vm.setDeviceHost(it) }
                )
                1 -> AlarmsScreen(
                    state = state,
                    onSaveAlarm = { vm.saveAlarm(it) },
                    onToggleAlarm = { a, en -> vm.toggleAlarm(a, en) },
                    onDeleteAlarm = { vm.deleteAlarm(it) }
                )
                2 -> AudioSdScreen(
                    state = state,
                    onPlay = { t, s, v, sl -> vm.playSource(t, s, v, sl) },
                    onStopPlayer = { vm.stopPlayer() },
                    onDeleteSdFile = { vm.deleteSdFile(it) },
                    onUploadMp3 = { vm.uploadMp3(it) },
                    onRemountSd = { vm.remountSd() },
                    onRefreshSd = { vm.refreshAll() },
                    onAddRadio = { n, u -> vm.addRadio(n, u) },
                    onDeleteRadio = { vm.deleteRadio(it) }
                )
                3 -> SettingsScreen(
                    state = state,
                    onSaveSettings = { vm.saveSettings(it) },
                    onEnterBleMode = { vm.enterBleMode() },
                    onReboot = { vm.rebootDevice() },
                    onUploadLocalOta = { vm.uploadLocalOta(it) },
                    onCheckGithub = { vm.checkGithubRelease(it) },
                    onFlashGithubAsset = { vm.flashGithubAsset(it) }
                )
            }
        }
    }
}
