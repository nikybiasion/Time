package com.coolclock.app.data.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.coolclock.app.data.network.ApiClient
import com.coolclock.app.data.prefs.AppPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class AlarmTriggerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val host = AppPreferences(context).getDeviceHostSync()
                val api = ApiClient.create(host)
                // Retry briefly in case alarm starts a moment after trigger time
                repeat(3) { attempt ->
                    try {
                        val st = api.getStatus()
                        if (st.alarmState == "ringing" || st.alarmState == "snoozed") {
                            AlarmNotificationManager.showRingingNotification(
                                context = context,
                                label = st.activeAlarmLabel,
                                snoozed = st.alarmState == "snoozed",
                                snoozeRemainingSec = st.snoozeRemainingSec
                            )
                            return@launch
                        }
                    } catch (_: Exception) {
                        // ESP32 unreachable right now; retry
                    }
                    if (attempt < 2) delay(3000)
                }
            } finally {
                pending.finish()
            }
        }
    }
}
