package com.coolclock.app.ui

import android.app.Application
import android.bluetooth.BluetoothDevice
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.coolclock.app.BuildConfig
import com.coolclock.app.data.ble.BleProvisioningManager
import com.coolclock.app.data.ble.ScannedBleDevice
import com.coolclock.app.data.model.*
import com.coolclock.app.data.network.ApiClient
import com.coolclock.app.data.network.CoolClockApi
import com.coolclock.app.data.network.DiscoveredDevice
import com.coolclock.app.data.network.NsdDiscoveryManager
import com.coolclock.app.data.notification.AlarmNotificationManager
import com.coolclock.app.data.ota.AppUpdater
import com.coolclock.app.data.ota.OtaManager
import com.coolclock.app.data.prefs.AppPreferences
import com.coolclock.app.ui.screens.computeNextAlarm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.time.ZoneId

data class UiState(
    val host: String = "coolclock.local",
    val connected: Boolean = false,
    val status: DeviceStatus = DeviceStatus(),
    val settings: DeviceSettingsDto = DeviceSettingsDto(),
    val alarms: List<AlarmDto> = emptyList(),
    val sdFiles: List<SdFileDto> = emptyList(),
    val radios: List<RadioStationDto> = emptyList(),
    val discoveredDevices: List<DiscoveredDevice> = emptyList(),
    val bleDevices: List<ScannedBleDevice> = emptyList(),
    val bleScanning: Boolean = false,
    val bleBusy: Boolean = false,
    val githubRepo: String = "nikybiasion/Time",
    val releases: List<GithubReleaseDto> = emptyList(),
    val latestRelease: GithubReleaseDto? = null,
    val availableAppUpdate: GithubReleaseDto? = null,
    val availableFirmwareUpdate: GithubReleaseDto? = null,
    val checkingUpdates: Boolean = false,
    val otaProgress: Float? = null,
    val appUpdateProgress: Float? = null,
    val pendingInstallApk: File? = null,
    val uploadingMp3: Boolean = false,
    val alarmNotificationsEnabled: Boolean = true,
    val availableTimezones: List<String> = emptyList(),
    val snackbarMessage: String? = null
)

class CoolClockViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = AppPreferences(app)
    private val nsdManager = NsdDiscoveryManager(app)
    val bleManager = BleProvisioningManager(app)
    private val otaManager = OtaManager(app)
    private val appUpdater = AppUpdater(app)

    private val _ui = MutableStateFlow(UiState())
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    private var api: CoolClockApi = ApiClient.create("coolclock.local")
    private var bleScanJob: Job? = null
    private var nsdJob: Job? = null
    private var didAutoCheckUpdate = false
    private var didAutoSyncTime = false

    init {
        AlarmNotificationManager.ensureChannels(app)
        viewModelScope.launch {
            prefs.deviceHost.collect { host ->
                _ui.update { it.copy(host = host) }
                api = ApiClient.create(host)
                refreshAll()
            }
        }
        viewModelScope.launch {
            prefs.githubRepo.collect { repo ->
                _ui.update { it.copy(githubRepo = repo) }
                if (!didAutoCheckUpdate && repo.isNotBlank()) {
                    didAutoCheckUpdate = true
                    checkAppUpdateSilently(repo)
                }
            }
        }
        viewModelScope.launch {
            prefs.alarmNotificationsEnabled.collect { enabled ->
                _ui.update { it.copy(alarmNotificationsEnabled = enabled) }
                syncAlarmNotifications()
            }
        }
        startPolling()
        startMdnsDiscovery()
    }

    private fun startPolling() {
        viewModelScope.launch {
            while (true) {
                refreshStatus()
                delay(2500)
            }
        }
    }

    fun startMdnsDiscovery() {
        nsdJob?.cancel()
        nsdJob = viewModelScope.launch {
            nsdManager.discoverCoolClocks().collect { devices ->
                _ui.update { it.copy(discoveredDevices = devices) }
                if (!_ui.value.connected && devices.isNotEmpty()) {
                    setDeviceHost(devices.first().host)
                }
            }
        }
    }

    fun setDeviceHost(host: String) {
        viewModelScope.launch {
            prefs.setDeviceHost(host)
        }
    }

    fun setGithubRepo(repo: String) {
        viewModelScope.launch {
            prefs.setGithubRepo(repo)
        }
    }

    fun clearSnackbar() {
        _ui.update { it.copy(snackbarMessage = null) }
    }

    private fun showMsg(msg: String) {
        _ui.update { it.copy(snackbarMessage = msg) }
    }

    private fun recomputeAvailableUpdates(
        releases: List<GithubReleaseDto>,
        fwVersion: String
    ): Pair<GithubReleaseDto?, GithubReleaseDto?> {
        val newestApp = releases.firstOrNull { rel ->
            rel.assets.any { it.name.endsWith(".apk", ignoreCase = true) } &&
                AppUpdater.isNewerVersion(rel.tagName, BuildConfig.VERSION_NAME)
        }
        val newestFw = if (fwVersion.isNotBlank()) {
            releases.firstOrNull { rel ->
                rel.assets.any { it.name.endsWith(".bin", ignoreCase = true) } &&
                    AppUpdater.isNewerVersion(rel.tagName, fwVersion)
            }
        } else null
        return newestApp to newestFw
    }

    suspend fun refreshStatus() {
        try {
            val st = api.getStatus()
            val wasDisconnected = !_ui.value.connected
            _ui.update { cur ->
                val (appUpd, fwUpd) = recomputeAvailableUpdates(cur.releases, st.fwVersion)
                cur.copy(
                    status = st,
                    connected = true,
                    availableAppUpdate = appUpd,
                    availableFirmwareUpdate = fwUpd
                )
            }
            if (_ui.value.alarmNotificationsEnabled) {
                when (st.alarmState) {
                    "ringing", "snoozed" -> AlarmNotificationManager.showRingingNotification(
                        context = getApplication(),
                        label = st.activeAlarmLabel,
                        snoozed = st.alarmState == "snoozed",
                        snoozeRemainingSec = st.snoozeRemainingSec
                    )
                    else -> AlarmNotificationManager.cancelRingingNotification(getApplication())
                }
            } else {
                AlarmNotificationManager.cancelRingingNotification(getApplication())
            }
            if (!st.timeValid && !didAutoSyncTime) {
                didAutoSyncTime = true
                syncTimeFromPhone(silent = true)
            }
            if (wasDisconnected) {
                refreshAll()
            }
        } catch (_: Exception) {
            _ui.update { it.copy(connected = false) }
        }
    }

    fun refreshAll() {
        viewModelScope.launch {
            try {
                val st = api.getStatus()
                val settings = api.getSettings()
                val alarms = api.getAlarms()
                val files = api.getSdFiles()
                val radios = api.getRadios()
                val tzs = try {
                    api.getTimezones().keys.sorted()
                } catch (_: Exception) {
                    ZoneId.getAvailableZoneIds().sorted()
                }
                _ui.update {
                    it.copy(
                        connected = true,
                        status = st,
                        settings = settings,
                        alarms = alarms,
                        sdFiles = files,
                        radios = radios,
                        availableTimezones = tzs
                    )
                }
                syncAlarmNotifications()
            } catch (_: Exception) {
                _ui.update { it.copy(connected = false) }
            }
        }
    }

    fun syncAlarmNotifications() {
        val cur = _ui.value
        val next = computeNextAlarm(cur.alarms)
        AlarmNotificationManager.updateNextAlarmNotification(
            context = getApplication(),
            nextAlarm = next,
            enabled = cur.alarmNotificationsEnabled
        )
    }

    fun setAlarmNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setAlarmNotificationsEnabled(enabled)
            _ui.update { it.copy(alarmNotificationsEnabled = enabled) }
            syncAlarmNotifications()
            if (!enabled) {
                AlarmNotificationManager.cancelRingingNotification(getApplication())
            }
        }
    }

    fun syncTimeFromPhone(silent: Boolean = false) {
        viewModelScope.launch {
            try {
                val epoch = System.currentTimeMillis() / 1000L
                api.syncTime(TimeSyncRequestDto(epoch))
                refreshStatus()
                if (!silent) showMsg("Ora sincronizzata dal telefono!")
            } catch (e: Exception) {
                if (!silent) showMsg("Errore sincronizzazione ora: ${e.message}")
            }
        }
    }

    fun stopAlarm() = launchAction("Sveglia fermata") {
        api.stopAlarm()
        refreshStatus()
    }

    fun snoozeAlarm() = launchAction("Sveglia posticipata (Snooze)") {
        api.snoozeAlarm()
        refreshStatus()
    }

    fun saveAlarm(alarm: AlarmDto) = launchAction("Sveglia salvata") {
        if (alarm.id == 0L) {
            api.createAlarm(alarm)
        } else {
            api.updateAlarm(alarm.id, alarm)
        }
        val alarms = api.getAlarms()
        _ui.update { it.copy(alarms = alarms) }
        syncAlarmNotifications()
    }

    fun toggleAlarm(alarm: AlarmDto, enabled: Boolean) {
        saveAlarm(alarm.copy(enabled = enabled))
    }

    fun deleteAlarm(id: Long) = launchAction("Sveglia eliminata") {
        api.deleteAlarm(id)
        val alarms = api.getAlarms()
        _ui.update { it.copy(alarms = alarms) }
        syncAlarmNotifications()
    }

    fun playSource(sourceType: String, source: String, volume: Int, sleepTimerMin: Int) =
        launchAction("Riproduzione avviata") {
            api.play(PlayRequestDto(sourceType, source, volume, sleepTimerMin))
            refreshStatus()
        }

    fun stopPlayer() = launchAction("Riproduzione fermata") {
        api.stopPlayer()
        refreshStatus()
    }

    fun setVolume(vol: Int) {
        viewModelScope.launch {
            try {
                api.setVolume(VolumeRequestDto(vol.coerceIn(0, 21)))
                _ui.update { it.copy(status = it.status.copy(volume = vol)) }
            } catch (e: Exception) {
                showMsg("Errore volume: ${e.message}")
            }
        }
    }

    fun deleteSdFile(name: String) = launchAction("File eliminato") {
        api.deleteSdFile(name)
        val files = api.getSdFiles()
        _ui.update { it.copy(sdFiles = files) }
    }

    fun remountSd() {
        viewModelScope.launch {
            try {
                val res = api.remountSd()
                refreshAll()
                showMsg(res.message ?: if (res.ok) "SD rilevata" else "SD non rilevata")
            } catch (e: Exception) {
                refreshAll()
                showMsg("SD non rilevata: ${e.message}")
            }
        }
    }

    fun uploadMp3(uri: Uri) {
        viewModelScope.launch {
            _ui.update { it.copy(uploadingMp3 = true) }
            try {
                val app = getApplication<Application>()
                val filename = resolveFileName(app, uri) ?: "track.mp3"
                val bytes = withContext(Dispatchers.IO) {
                    app.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                } ?: throw IllegalStateException("Impossibile leggere il file")

                val body = bytes.toRequestBody("audio/mpeg".toMediaType())
                val part = MultipartBody.Part.createFormData("file", filename, body)
                val resp = api.uploadSdFile(part)
                if (!resp.ok) {
                    throw IllegalStateException(resp.error ?: "Errore scrittura SD")
                }
                val files = api.getSdFiles()
                _ui.update { it.copy(sdFiles = files) }
                showMsg("Caricato $filename su SD!")
            } catch (e: Exception) {
                showMsg("Errore upload MP3: ${e.message}")
            } finally {
                _ui.update { it.copy(uploadingMp3 = false) }
            }
        }
    }

    fun addRadio(name: String, url: String) = launchAction("Stazione radio aggiunta") {
        api.addRadio(RadioStationDto(name = name.trim(), url = url.trim()))
        val radios = api.getRadios()
        _ui.update { it.copy(radios = radios) }
    }

    fun deleteRadio(id: Long) = launchAction("Stazione rimossa") {
        api.deleteRadio(id)
        val radios = api.getRadios()
        _ui.update { it.copy(radios = radios) }
    }

    fun saveSettings(settings: DeviceSettingsDto) = launchAction("Impostazioni salvate") {
        api.updateSettings(settings)
        val updated = api.getSettings()
        _ui.update { it.copy(settings = updated) }
    }

    fun enterBleMode() = launchAction("Riavvio in modalità BLE...") {
        api.enterBleMode()
    }

    fun rebootDevice() = launchAction("Riavvio dispositivo...") {
        api.reboot()
    }

    // BLE Provisioning
    fun startBleScan() {
        bleScanJob?.cancel()
        _ui.update { it.copy(bleScanning = true, bleDevices = emptyList()) }
        bleScanJob = viewModelScope.launch {
            bleManager.scanForCoolClock().collect { list ->
                _ui.update { it.copy(bleDevices = list) }
            }
        }
    }

    fun stopBleScan() {
        bleScanJob?.cancel()
        bleScanJob = null
        _ui.update { it.copy(bleScanning = false) }
    }

    fun provisionBle(device: BluetoothDevice, ssid: String, pass: String, tz: String, onDone: () -> Unit) {
        viewModelScope.launch {
            stopBleScan()
            _ui.update { it.copy(bleBusy = true) }
            val res = bleManager.provisionDevice(device, ssid, pass, tz)
            _ui.update { it.copy(bleBusy = false) }
            res.onSuccess {
                showMsg("Credenziali inviate! CoolClock si sta riavviando sul WiFi...")
                onDone()
            }.onFailure { err ->
                showMsg("Errore BLE: ${err.message}")
            }
        }
    }

    // OTA
    fun uploadLocalOta(uri: Uri) {
        viewModelScope.launch {
            _ui.update { it.copy(otaProgress = 0.01f) }
            val res = otaManager.uploadLocalBin(_ui.value.host, uri) { p ->
                _ui.update { it.copy(otaProgress = p) }
            }
            _ui.update { it.copy(otaProgress = null) }
            res.onSuccess { showMsg(it) }.onFailure { showMsg("Errore OTA: ${it.message}") }
        }
    }

    fun checkGithubRelease(ownerRepo: String) {
        viewModelScope.launch {
            setGithubRepo(ownerRepo)
            _ui.update { it.copy(checkingUpdates = true) }
            val res = otaManager.fetchGithubReleases(ownerRepo, 10)
            _ui.update { it.copy(checkingUpdates = false) }
            res.onSuccess { list ->
                val fwVer = _ui.value.status.fwVersion
                val (appUpd, fwUpd) = recomputeAvailableUpdates(list, fwVer)
                _ui.update {
                    it.copy(
                        releases = list,
                        latestRelease = list.firstOrNull(),
                        availableAppUpdate = appUpd,
                        availableFirmwareUpdate = fwUpd
                    )
                }
                val msg = when {
                    appUpd != null && fwUpd != null -> "Nuovi aggiornamenti: App ${appUpd.tagName} e Firmware ${fwUpd.tagName}"
                    appUpd != null -> "Nuova versione App disponibile: ${appUpd.tagName}"
                    fwUpd != null -> "Nuovo Firmware disponibile: ${fwUpd.tagName}"
                    else -> "Tutto aggiornato!"
                }
                showMsg(msg)
            }.onFailure { err ->
                showMsg("Errore GitHub: ${err.message}")
            }
        }
    }

    private fun checkAppUpdateSilently(ownerRepo: String) {
        viewModelScope.launch {
            val res = otaManager.fetchGithubReleases(ownerRepo, 10)
            res.onSuccess { list ->
                val fwVer = _ui.value.status.fwVersion
                val (appUpd, fwUpd) = recomputeAvailableUpdates(list, fwVer)
                _ui.update {
                    it.copy(
                        releases = list,
                        latestRelease = list.firstOrNull(),
                        availableAppUpdate = appUpd,
                        availableFirmwareUpdate = fwUpd
                    )
                }
            }
        }
    }

    fun downloadAndInstallAppUpdate(asset: GithubAssetDto) {
        viewModelScope.launch {
            _ui.update { it.copy(appUpdateProgress = 0.01f) }
            val res = appUpdater.downloadApk(asset.downloadUrl, asset.name) { p ->
                _ui.update { it.copy(appUpdateProgress = p) }
            }
            _ui.update { it.copy(appUpdateProgress = null) }
            res.onSuccess { file ->
                _ui.update { it.copy(pendingInstallApk = file) }
            }.onFailure { err ->
                showMsg("Errore download APK: ${err.message}")
            }
        }
    }

    fun consumePendingInstallApk() {
        _ui.update { it.copy(pendingInstallApk = null) }
    }

    fun createInstallIntent(file: File) = appUpdater.createInstallIntent(file)

    fun flashGithubAsset(asset: GithubAssetDto) {
        viewModelScope.launch {
            _ui.update { it.copy(otaProgress = 0.01f) }
            val res = otaManager.downloadAndFlashGithubAsset(
                _ui.value.host,
                asset.downloadUrl,
                asset.name
            ) { p -> _ui.update { it.copy(otaProgress = p) } }
            _ui.update { it.copy(otaProgress = null) }
            res.onSuccess { showMsg(it) }.onFailure { showMsg("Errore OTA GitHub: ${it.message}") }
        }
    }

    private fun launchAction(successMsg: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
                showMsg(successMsg)
            } catch (e: Exception) {
                showMsg("Errore: ${e.message}")
            }
        }
    }

    private fun resolveFileName(app: Application, uri: Uri): String? {
        app.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) return cursor.getString(idx)
        }
        return uri.lastPathSegment
    }
}
