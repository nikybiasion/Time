package com.coolclock.app

import com.coolclock.app.data.model.AlarmDto
import com.coolclock.app.data.model.DeviceStatus
import com.coolclock.app.data.network.ApiClient
import com.coolclock.app.ui.screens.formatDaysMask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelsTest {
    @Test
    fun normalizeBaseUrl_handlesHostAndSchemes() {
        assertEquals("http://coolclock.local/", ApiClient.normalizeBaseUrl("coolclock.local"))
        assertEquals("http://192.168.1.50/", ApiClient.normalizeBaseUrl("http://192.168.1.50/"))
        assertEquals("https://example.com/", ApiClient.normalizeBaseUrl("https://example.com"))
    }

    @Test
    fun alarmSerialization_roundTrip() {
        val alarm = AlarmDto(
            id = 3,
            hour = 6,
            minute = 45,
            daysMask = 0b0111110,
            label = "Lavoro",
            enabled = true,
            sourceType = "radio",
            sourcePath = "http://icy.unitedradio.it/VirginRockClassics.mp3",
            fallbackPath = "/alarm.mp3",
            volume = 14,
            fadeInSec = 20,
            pirMode = "snooze"
        )
        val encoded = ApiClient.json.encodeToString(AlarmDto.serializer(), alarm)
        val decoded = ApiClient.json.decodeFromString(AlarmDto.serializer(), encoded)
        assertEquals(alarm, decoded)
    }

    @Test
    fun formatDaysMask_formatsCorrectly() {
        assertEquals("Una volta", formatDaysMask(0, ""))
        assertEquals("Lun–Ven", formatDaysMask(0b0111110, ""))
        assertEquals("Tutti i giorni", formatDaysMask(0b1111111, ""))
        assertEquals("Data: 2026-12-25", formatDaysMask(0, "2026-12-25"))
    }

    @Test
    fun statusDeserialization_ignoresUnknownFields() {
        val raw = """{"fwVersion":"2.0.0","ip":"192.168.1.20","playing":true,"extraField":123}"""
        val status = ApiClient.json.decodeFromString(DeviceStatus.serializer(), raw)
        assertEquals("2.0.0", status.fwVersion)
        assertTrue(status.playing)
    }
}
