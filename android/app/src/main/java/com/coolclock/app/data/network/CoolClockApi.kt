package com.coolclock.app.data.network

import com.coolclock.app.data.model.*
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.*
import java.util.concurrent.TimeUnit

interface CoolClockApi {
    @GET("api/status")
    suspend fun getStatus(): DeviceStatus

    @GET("api/settings")
    suspend fun getSettings(): DeviceSettingsDto

    @PUT("api/settings")
    suspend fun updateSettings(@Body settings: DeviceSettingsDto): ApiResponseDto

    @GET("api/alarms")
    suspend fun getAlarms(): List<AlarmDto>

    @POST("api/alarms")
    suspend fun createAlarm(@Body alarm: AlarmDto): AlarmDto

    @PUT("api/alarms/{id}")
    suspend fun updateAlarm(@Path("id") id: Long, @Body alarm: AlarmDto): AlarmDto

    @DELETE("api/alarms/{id}")
    suspend fun deleteAlarm(@Path("id") id: Long): ApiResponseDto

    @POST("api/alarm/stop")
    suspend fun stopAlarm(): ApiResponseDto

    @POST("api/alarm/snooze")
    suspend fun snoozeAlarm(): ApiResponseDto

    @GET("api/sd/files")
    suspend fun getSdFiles(): List<SdFileDto>

    @POST("api/sd/remount")
    suspend fun remountSd(): ApiResponseDto

    @DELETE("api/sd/files")
    suspend fun deleteSdFile(@Query("name") name: String): ApiResponseDto

    @Multipart
    @POST("api/sd/upload")
    suspend fun uploadSdFile(@Part file: MultipartBody.Part): ApiResponseDto

    @GET("api/radios")
    suspend fun getRadios(): List<RadioStationDto>

    @POST("api/radios")
    suspend fun addRadio(@Body radio: RadioStationDto): RadioStationDto

    @DELETE("api/radios/{id}")
    suspend fun deleteRadio(@Path("id") id: Long): ApiResponseDto

    @POST("api/player/play")
    suspend fun play(@Body request: PlayRequestDto): ApiResponseDto

    @POST("api/player/stop")
    suspend fun stopPlayer(): ApiResponseDto

    @POST("api/player/volume")
    suspend fun setVolume(@Body request: VolumeRequestDto): ApiResponseDto

    @POST("api/time")
    suspend fun syncTime(@Body request: TimeSyncRequestDto): ApiResponseDto

    @GET("api/timezones")
    suspend fun getTimezones(): Map<String, String>

    @POST("api/system/ble-mode")
    suspend fun enterBleMode(): ApiResponseDto

    @POST("api/system/reboot")
    suspend fun reboot(): ApiResponseDto
}

object ApiClient {
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .build()

    fun normalizeBaseUrl(hostOrUrl: String): String {
        val trimmed = hostOrUrl.trim().removeSuffix("/")
        val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "http://$trimmed"
        }
        return "$withScheme/"
    }

    fun create(hostOrUrl: String): CoolClockApi {
        return Retrofit.Builder()
            .baseUrl(normalizeBaseUrl(hostOrUrl))
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(CoolClockApi::class.java)
    }
}
