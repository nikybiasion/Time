package com.coolclock.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class DeviceStatus(
    val fwVersion: String = "",
    val ip: String = "",
    val rssi: Int = -100,
    val freeHeap: Long = 0,
    val sdMounted: Boolean = false,
    val sdSizeMB: Long = 0,
    val sdStatus: String = "",
    val timeValid: Boolean = false,
    val pirMotion: Boolean = false,
    val pirLastMotionAgoSec: Long = -1,
    val localTime: String = "",
    val hour: Int = 0,
    val minute: Int = 0,
    val second: Int = 0,
    val alarmState: String = "idle", // "idle" | "ringing" | "snoozed"
    val activeAlarmId: Long? = null,
    val activeAlarmLabel: String? = null,
    val snoozeRemainingSec: Long = 0,
    val playing: Boolean = false,
    val volume: Int = 10,
    val currentSource: String = "",
    val currentSourceType: String = "sd",
    val sleepTimerRemainingSec: Long = 0
)

@Serializable
data class DeviceSettingsDto(
    val wifiSSID: String = "",
    val wifiPASS: String? = null,
    val timeZone: String = "Europe/Rome",
    val defaultPirMode: String = "snooze", // "stop" | "snooze"
    val snoozeMinutes: Int = 5,
    val autoStopMinutes: Int = 15,
    val defaultVolume: Int = 10,
    val displayBrightness: Int = 3,
    val blinkColon: Boolean = false
)

@Serializable
data class AlarmDto(
    val id: Long = 0,
    val hour: Int = 7,
    val minute: Int = 0,
    val daysMask: Int = 0, // bit 0=Dom .. bit 6=Sab
    val date: String = "", // YYYY-MM-DD optional
    val skipDate: String = "", // YYYY-MM-DD optional single occurrence skip
    val label: String = "",
    val enabled: Boolean = true,
    val sourceType: String = "sd", // "sd" | "radio"
    val sourcePath: String = "/alarm.mp3",
    val fallbackPath: String = "/alarm.mp3",
    val volume: Int = 12,
    val fadeInSec: Int = 15,
    val pirMode: String = "default" // "default" | "stop" | "snooze"
)

@Serializable
data class SdFileDto(
    val name: String,
    val size: Long
)

@Serializable
data class RadioStationDto(
    val id: Long = 0,
    val name: String,
    val url: String
)

@Serializable
data class PlayRequestDto(
    val sourceType: String,
    val source: String,
    val volume: Int,
    val sleepTimerMin: Int = 0
)

@Serializable
data class VolumeRequestDto(
    val volume: Int
)

@Serializable
data class TimeSyncRequestDto(
    val epoch: Long
)

@Serializable
data class ApiResponseDto(
    val ok: Boolean = true,
    val message: String? = null,
    val error: String? = null
)

@Serializable
data class GithubReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
    val assets: List<GithubAssetDto> = emptyList()
)

@Serializable
data class GithubAssetDto(
    val name: String = "",
    val size: Long = 0,
    @SerialName("browser_download_url") val downloadUrl: String = ""
)
