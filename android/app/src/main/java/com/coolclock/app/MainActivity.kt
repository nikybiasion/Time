package com.coolclock.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.coolclock.app.data.model.AlarmDto
import com.coolclock.app.data.notification.AlarmNotificationManager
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
    val context = LocalContext.current
    var currentTab by remember { mutableIntStateOf(0) }
    var showBleSetup by remember { mutableStateOf(false) }
    var editingAlarm by remember { mutableStateOf<AlarmDto?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) vm.syncAlarmNotifications()
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            state.alarmNotificationsEnabled &&
            !AlarmNotificationManager.hasNotificationPermission(context)
        ) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(state.snackbarMessage) {
        state.snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            vm.clearSnackbar()
        }
    }

    LaunchedEffect(state.pendingInstallApk) {
        state.pendingInstallApk?.let { apkFile ->
            context.startActivity(vm.createInstallIntent(apkFile))
            vm.consumePendingInstallApk()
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

    editingAlarm?.let { alarm ->
        AlarmEditorScreen(
            initial = alarm,
            sdFiles = state.sdFiles,
            radios = state.radios,
            isPlaying = state.status.playing,
            onPreviewPlay = { type, src, vol -> vm.playSource(type, src, vol, 0) },
            onPreviewStop = { vm.stopPlayer() },
            onCancel = { editingAlarm = null },
            onSave = { updated ->
                vm.saveAlarm(updated)
                editingAlarm = null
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
                    onSelectHost = { vm.setDeviceHost(it) },
                    onDownloadAppUpdate = { vm.downloadAndInstallAppUpdate(it) },
                    onFlashFirmwareUpdate = { vm.flashGithubAsset(it) }
                )
                1 -> AlarmsScreen(
                    state = state,
                    onEditAlarm = { editingAlarm = it },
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
                    onSyncTime = { vm.syncTimeFromPhone(silent = false) },
                    onSetAlarmNotifications = { vm.setAlarmNotificationsEnabled(it) },
                    onUploadLocalOta = { vm.uploadLocalOta(it) },
                    onCheckGithub = { vm.checkGithubRelease(it) },
                    onFlashGithubAsset = { vm.flashGithubAsset(it) },
                    onDownloadAppUpdate = { vm.downloadAndInstallAppUpdate(it) }
                )
            }
        }
    }
}
