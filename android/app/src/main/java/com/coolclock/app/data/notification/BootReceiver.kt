package com.coolclock.app.data.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.coolclock.app.data.network.ApiClient
import com.coolclock.app.data.prefs.AppPreferences
import com.coolclock.app.ui.screens.computeNextAlarm
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = AppPreferences(context)
                val enabled = prefs.alarmNotificationsEnabled.first()
                if (!enabled) return@launch
                val host = prefs.getDeviceHostSync()
                val alarms = ApiClient.create(host).getAlarms()
                val next = computeNextAlarm(alarms)
                AlarmNotificationManager.updateNextAlarmNotification(context, next, true)
            } catch (_: Exception) {
                // ESP32 may not be reachable immediately on boot
            } finally {
                pending.finish()
            }
        }
    }
}
