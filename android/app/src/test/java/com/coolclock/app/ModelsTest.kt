package com.coolclock.app

import com.coolclock.app.data.model.AlarmDto
import com.coolclock.app.data.model.DeviceStatus
import com.coolclock.app.data.network.ApiClient
import com.coolclock.app.data.ota.AppUpdater
import com.coolclock.app.ui.screens.computeNextAlarm
import com.coolclock.app.ui.screens.formatDaysMask
import com.coolclock.app.ui.screens.formatNextAlarmStatic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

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
        assertEquals("Weekend", formatDaysMask(0b1000001, ""))
        assertEquals("Tutti i giorni", formatDaysMask(0b1111111, ""))
        assertEquals("Lun, Mer, Dom", formatDaysMask((1 shl 1) or (1 shl 3) or (1 shl 0), ""))
        assertEquals("Data: 2026-12-25", formatDaysMask(0, "2026-12-25"))
    }

    @Test
    fun statusDeserialization_ignoresUnknownFields() {
        val raw = """{"fwVersion":"2.0.0","ip":"192.168.1.20","playing":true,"extraField":123}"""
        val status = ApiClient.json.decodeFromString(DeviceStatus.serializer(), raw)
        assertEquals("2.0.0", status.fwVersion)
        assertTrue(status.playing)
    }

    @Test
    fun isNewerVersion_comparesSemverProperly() {
        assertTrue(AppUpdater.isNewerVersion("v2.1.0", "2.0.1"))
        assertTrue(AppUpdater.isNewerVersion("2.1.1", "2.1.0"))
        assertTrue(AppUpdater.isNewerVersion("v3.0.0", "2.9.9"))
        assertFalse(AppUpdater.isNewerVersion("v2.1.0", "2.1.0"))
        assertFalse(AppUpdater.isNewerVersion("v2.0.1", "2.1.0"))
    }

    @Test
    fun computeNextAlarm_picksEarliestEnabled() {
        // Saturday 2026-12-05 11:00
        val now = LocalDateTime.of(2026, 12, 5, 11, 0)
        val alarms = listOf(
            AlarmDto(id = 1, hour = 7, minute = 0, daysMask = 0b0111110, enabled = true), // Mon 07:00
            AlarmDto(id = 2, hour = 15, minute = 30, daysMask = 0, enabled = true),       // Today 15:30
            AlarmDto(id = 3, hour = 12, minute = 0, daysMask = 0, enabled = false)        // Disabled
        )
        val next = computeNextAlarm(alarms, now)
        assertNotNull(next)
        assertEquals(2L, next!!.alarm.id)
        assertEquals(LocalDateTime.of(2026, 12, 5, 15, 30), next.triggerAt)
        assertEquals("Oggi alle 15:30", formatNextAlarmStatic(next, now))
    }

    @Test
    fun computeNextAlarm_skipsMatchingSkipDate() {
        // Monday 2026-12-07 06:00
        val now = LocalDateTime.of(2026, 12, 7, 6, 0)
        val alarms = listOf(
            AlarmDto(
                id = 1,
                hour = 7,
                minute = 0,
                daysMask = 0b0111110, // Mon-Fri
                skipDate = "2026-12-07",
                enabled = true
            )
        )
        val next = computeNextAlarm(alarms, now)
        assertNotNull(next)
        // Should skip Monday 7th and pick Tuesday 8th
        assertEquals(LocalDateTime.of(2026, 12, 8, 7, 0), next!!.triggerAt)
    }
}
